"""Authenticated encryption at rest (AES-256-GCM) and checksum helpers."""

from __future__ import annotations

import base64
from dataclasses import dataclass
import hashlib
import json
import os
from pathlib import Path
import secrets

from cryptography.exceptions import InvalidTag
from cryptography.hazmat.primitives.ciphers.aead import AESGCM


BLOB_MAGIC = b"TLBK"
BLOB_FORMAT_VERSION = 1
NONCE_BYTES = 12
KEY_BYTES = 32


class CryptoError(Exception):
    """Raised when key material or encrypted backup verification fails."""


@dataclass(frozen=True)
class KeyMaterial:
    key_id: str
    key: bytes


def sha256_bytes(data: bytes) -> str:
    return hashlib.sha256(data).hexdigest()


def sha256_file(path: Path) -> str:
    digest = hashlib.sha256()
    with path.open("rb") as handle:
        for chunk in iter(lambda: handle.read(65536), b""):
            digest.update(chunk)
    return digest.hexdigest()


def ensure_owner_dir(path: Path) -> None:
    path.mkdir(parents=True, exist_ok=True)
    try:
        os.chmod(path, 0o700)
    except OSError:
        pass


def atomic_write_bytes(path: Path, data: bytes, mode: int = 0o600) -> None:
    """Atomically write bytes with fsync so partial files never appear on disk."""
    ensure_owner_dir(path.parent)
    tmp_path = path.parent / f".{path.name}.{secrets.token_hex(6)}.tmp"
    fd = os.open(str(tmp_path), os.O_WRONLY | os.O_CREAT | os.O_EXCL, mode)
    try:
        with os.fdopen(fd, "wb") as handle:
            handle.write(data)
            handle.flush()
            os.fsync(handle.fileno())
        os.chmod(tmp_path, mode)
        os.replace(tmp_path, path)
        # fsync parent directory for crash durability
        dir_fd = os.open(str(path.parent), os.O_RDONLY)
        try:
            os.fsync(dir_fd)
        finally:
            os.close(dir_fd)
    except Exception:
        try:
            tmp_path.unlink()
        except OSError:
            pass
        raise


def load_or_create_key(key_file: Path) -> KeyMaterial:
    """Load the 256-bit backup encryption key or generate one with 0600 permissions."""
    if key_file.is_file():
        return load_key(key_file)
    key_id = "k1"
    raw_key = AESGCM.generate_key(bit_length=256)
    doc = {
        "version": 1,
        "key_id": key_id,
        "algorithm": "AES-256-GCM",
        "key_b64": base64.b64encode(raw_key).decode("ascii"),
    }
    atomic_write_bytes(key_file, (json.dumps(doc, indent=2) + "\n").encode("utf-8"), mode=0o600)
    return KeyMaterial(key_id=key_id, key=raw_key)


def load_key(key_file: Path) -> KeyMaterial:
    if not key_file.is_file():
        raise CryptoError(f"Encryption key file does not exist: {key_file}")
    try:
        doc = json.loads(key_file.read_text(encoding="utf-8"))
        key_id = str(doc["key_id"])
        raw_key = base64.b64decode(doc["key_b64"], validate=True)
    except Exception as exc:
        raise CryptoError(f"Invalid encryption key file: {key_file}") from exc
    if not key_id or len(key_id.encode("utf-8")) > 64:
        raise CryptoError("Invalid key_id in encryption key file")
    if len(raw_key) != KEY_BYTES:
        raise CryptoError(f"Expected {KEY_BYTES}-byte AES-256 key, got {len(raw_key)} bytes")
    return KeyMaterial(key_id=key_id, key=raw_key)


def build_aad(snapshot_version: int, payload_sha256: str) -> bytes:
    return f"toastlift-backup:v1:ver={snapshot_version}:sha256={payload_sha256}".encode("utf-8")


def encrypt_blob(
    plaintext: bytes,
    key_material: KeyMaterial,
    snapshot_version: int,
    payload_sha256: str,
) -> bytes:
    """Encrypt compressed backup bytes with AES-256-GCM and authenticated metadata."""
    key_id_bytes = key_material.key_id.encode("utf-8")
    if not key_id_bytes or len(key_id_bytes) > 255:
        raise CryptoError("key_id must be 1..255 UTF-8 bytes")
    nonce = secrets.token_bytes(NONCE_BYTES)
    aad = build_aad(snapshot_version, payload_sha256)
    ciphertext = AESGCM(key_material.key).encrypt(nonce, plaintext, aad)
    return (
        BLOB_MAGIC
        + bytes([BLOB_FORMAT_VERSION, len(key_id_bytes)])
        + key_id_bytes
        + nonce
        + ciphertext
    )


def decrypt_blob(
    blob: bytes,
    key_material: KeyMaterial,
    snapshot_version: int,
    payload_sha256: str,
) -> bytes:
    """Authenticate and decrypt a TLBK encrypted backup blob."""
    min_len = len(BLOB_MAGIC) + 2 + NONCE_BYTES + 16
    if len(blob) < min_len:
        raise CryptoError("Encrypted backup blob is truncated")
    if blob[:4] != BLOB_MAGIC:
        raise CryptoError("Invalid backup blob magic header")
    fmt_version = blob[4]
    if fmt_version != BLOB_FORMAT_VERSION:
        raise CryptoError(f"Unsupported backup blob format version: {fmt_version}")
    key_id_len = blob[5]
    header_end = 6 + key_id_len
    if len(blob) < header_end + NONCE_BYTES + 16:
        raise CryptoError("Encrypted backup blob header is truncated")
    key_id = blob[6:header_end].decode("utf-8", errors="strict")
    if key_id != key_material.key_id:
        raise CryptoError(f"Backup blob key_id {key_id!r} does not match loaded key {key_material.key_id!r}")
    nonce = blob[header_end : header_end + NONCE_BYTES]
    ciphertext = blob[header_end + NONCE_BYTES :]
    aad = build_aad(snapshot_version, payload_sha256)
    try:
        return AESGCM(key_material.key).decrypt(nonce, ciphertext, aad)
    except InvalidTag as exc:
        raise CryptoError("Backup blob failed AES-256-GCM authentication (tampered or corrupted)") from exc
