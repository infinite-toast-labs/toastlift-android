"""Scoped bearer token authentication and Tailscale peer verification."""

from __future__ import annotations

from dataclasses import dataclass
from datetime import datetime, timezone
import hashlib
import hmac
from pathlib import Path
import secrets
from typing import Iterable, Optional

from .crypto import atomic_write_bytes, ensure_owner_dir
from .store import SyncStore


VALID_SCOPES = frozenset({"upload", "analytics_read", "backup_admin"})
TOKEN_PREFIX = "tlsync_"


@dataclass(frozen=True)
class AuthPrincipal:
    token_id: str
    label: str
    scopes: frozenset[str]
    device_id: Optional[str]
    tailscale_user: Optional[str] = None

    def has_scope(self, required: str) -> bool:
        return required in self.scopes


def _utc_now_iso() -> str:
    return datetime.now(timezone.utc).isoformat().replace("+00:00", "Z")


def _hash_secret(salt: str, secret: str) -> str:
    return hashlib.sha256(f"{salt}:{secret}".encode("utf-8")).hexdigest()


def normalize_scopes(scopes: Iterable[str]) -> list[str]:
    expanded: set[str] = set()
    for raw in scopes:
        for part in str(raw).split(","):
            s = part.strip().lower()
            if not s:
                continue
            if s == "all":
                expanded.update(VALID_SCOPES)
            elif s in VALID_SCOPES:
                expanded.add(s)
            else:
                raise ValueError(f"Unsupported token scope: {s!r} (valid: {sorted(VALID_SCOPES)} or 'all')")
    if not expanded:
        raise ValueError("At least one token scope is required")
    return sorted(expanded)


class TokenManager:
    """Manages salted-hash scoped bearer tokens in the host SQLite store."""

    def __init__(self, store: SyncStore) -> None:
        self.store = store

    def create_token(
        self,
        label: str,
        scopes: Iterable[str],
        *,
        device_id: Optional[str] = None,
        write_to_file: Optional[Path] = None,
    ) -> dict[str, object]:
        normalized = normalize_scopes(scopes)
        token_id = secrets.token_hex(6)
        secret = secrets.token_urlsafe(32)
        salt = secrets.token_hex(16)
        digest = _hash_secret(salt, secret)
        raw_token = f"{TOKEN_PREFIX}{token_id}.{secret}"
        created_at = _utc_now_iso()

        with self.store._lock:
            conn = self.store.connect()
            try:
                conn.execute("BEGIN IMMEDIATE")
                conn.execute(
                    """
                    INSERT INTO api_tokens(
                        token_id, label, scopes, token_salt, token_hash, device_id, created_at_utc
                    ) VALUES (?, ?, ?, ?, ?, ?, ?)
                    """,
                    (
                        token_id,
                        label.strip(),
                        ",".join(normalized),
                        salt,
                        digest,
                        device_id.strip() if device_id else None,
                        created_at,
                    ),
                )
                self.store._log_audit(
                    conn,
                    actor="owner",
                    action="create_token",
                    target=token_id,
                    outcome="ok",
                    detail=f"label={label.strip()} scopes={','.join(normalized)}",
                )
                conn.execute("COMMIT")
            finally:
                conn.close()

        if write_to_file is not None:
            ensure_owner_dir(write_to_file.parent)
            atomic_write_bytes(write_to_file, (raw_token + "\n").encode("utf-8"), mode=0o600)

        return {
            "token_id": token_id,
            "label": label.strip(),
            "scopes": normalized,
            "device_id": device_id.strip() if device_id else None,
            "created_at_utc": created_at,
            "token": raw_token,
            "token_file": str(write_to_file) if write_to_file else None,
        }

    def list_tokens(self) -> list[dict[str, object]]:
        conn = self.store.connect()
        try:
            rows = conn.execute(
                """
                SELECT token_id, label, scopes, device_id, created_at_utc, last_used_at_utc, revoked_at_utc
                FROM api_tokens
                ORDER BY created_at_utc DESC
                """
            ).fetchall()
            return [
                {
                    "token_id": r["token_id"],
                    "label": r["label"],
                    "scopes": [s for s in r["scopes"].split(",") if s],
                    "device_id": r["device_id"],
                    "created_at_utc": r["created_at_utc"],
                    "last_used_at_utc": r["last_used_at_utc"],
                    "revoked_at_utc": r["revoked_at_utc"],
                }
                for r in rows
            ]
        finally:
            conn.close()

    def revoke_token(self, token_id: str) -> bool:
        with self.store._lock:
            conn = self.store.connect()
            try:
                conn.execute("BEGIN IMMEDIATE")
                cur = conn.execute(
                    "UPDATE api_tokens SET revoked_at_utc = ? WHERE token_id = ? AND revoked_at_utc IS NULL",
                    (_utc_now_iso(), token_id),
                )
                changed = cur.rowcount > 0
                if changed:
                    self.store._log_audit(
                        conn,
                        actor="owner",
                        action="revoke_token",
                        target=token_id,
                        outcome="revoked",
                    )
                conn.execute("COMMIT")
                return changed
            finally:
                conn.close()

    def authenticate(
        self,
        authorization_header: Optional[str],
        *,
        tailscale_user_header: Optional[str] = None,
    ) -> Optional[AuthPrincipal]:
        """Validate Bearer token and optional Tailscale peer identity allowlist."""
        allowed_ts = self.store.config.allowed_tailscale_users
        ts_user = (tailscale_user_header or "").strip().lower() or None
        if allowed_ts:
            if ts_user is None or ts_user not in allowed_ts:
                return None

        if not authorization_header:
            return None
        parts = authorization_header.strip().split(" ", 1)
        if len(parts) != 2 or parts[0].lower() != "bearer":
            return None
        raw = parts[1].strip()
        if not raw.startswith(TOKEN_PREFIX) or "." not in raw:
            return None
        token_id, secret = raw[len(TOKEN_PREFIX) :].split(".", 1)
        if not token_id or not secret:
            return None

        conn = self.store.connect()
        try:
            row = conn.execute(
                """
                SELECT token_id, label, scopes, token_salt, token_hash, device_id, revoked_at_utc
                FROM api_tokens
                WHERE token_id = ?
                """,
                (token_id,),
            ).fetchone()
            if row is None or row["revoked_at_utc"] is not None:
                return None
            expected = _hash_secret(row["token_salt"], secret)
            if not hmac.compare_digest(expected, row["token_hash"]):
                return None
            with self.store._lock:
                conn.execute(
                    "UPDATE api_tokens SET last_used_at_utc = ? WHERE token_id = ?",
                    (_utc_now_iso(), token_id),
                )
            scopes = frozenset(s for s in row["scopes"].split(",") if s)
            return AuthPrincipal(
                token_id=row["token_id"],
                label=row["label"],
                scopes=scopes,
                device_id=row["device_id"],
                tailscale_user=ts_user,
            )
        finally:
            conn.close()

    def ensure_default_tokens(self) -> dict[str, str]:
        """Ensure operator, upload, and analytics_read token files exist under tokens_dir (0600)."""
        tokens_dir = self.store.config.tokens_dir
        ensure_owner_dir(tokens_dir)
        defaults = [
            ("operator", ("all",), tokens_dir / "operator.token"),
            ("phone-upload", ("upload",), tokens_dir / "upload.token"),
            ("analytics-read", ("analytics_read",), tokens_dir / "analytics.token"),
        ]
        existing = self.list_tokens()
        active_labels = {t["label"] for t in existing if t["revoked_at_utc"] is None}
        created_paths: dict[str, str] = {}
        for label, scopes, path in defaults:
            if label in active_labels and path.is_file():
                created_paths[label] = str(path)
                continue
            self.create_token(label=label, scopes=scopes, write_to_file=path)
            created_paths[label] = str(path)
        return created_paths
