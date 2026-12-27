"""Configuration for the ToastLift host data layer and versioned backup store."""

from __future__ import annotations

from dataclasses import dataclass
import os
from pathlib import Path
from typing import Optional


DEFAULT_HOST = "127.0.0.1"
DEFAULT_PORT = 8390
DEFAULT_STATE_DIR = Path.home() / ".local" / "state" / "toastlift-sync"
DEFAULT_CONFIG_DIR = Path.home() / ".config" / "toastlift-sync"


@dataclass(frozen=True)
class RetentionPolicy:
    """Bounded backup retention rules. The latest good snapshot is always preserved."""

    keep_latest: int = 20
    keep_daily: int = 30
    keep_weekly: int = 12
    max_total_bytes: Optional[int] = 512 * 1024 * 1024  # 512 MiB

    def validate(self) -> None:
        if self.keep_latest < 1:
            raise ValueError("keep_latest must be at least 1")
        if self.keep_daily < 0:
            raise ValueError("keep_daily must be >= 0")
        if self.keep_weekly < 0:
            raise ValueError("keep_weekly must be >= 0")
        if self.max_total_bytes is not None and self.max_total_bytes < 0:
            raise ValueError("max_total_bytes must be >= 0")


@dataclass(frozen=True)
class SyncHostConfig:
    """Runtime paths and settings for the host data layer."""

    state_dir: Path
    key_file: Path
    mirror_dir: Optional[Path] = None
    catalog_db_path: Optional[Path] = None
    retention: RetentionPolicy = RetentionPolicy()
    host: str = DEFAULT_HOST
    port: int = DEFAULT_PORT
    allowed_tailscale_users: tuple[str, ...] = ()
    verify_interval_seconds: int = 3600
    live_ttl_seconds: int = 64800  # 18 hours
    live_stale_seconds: int = 900  # 15 minutes

    @property
    def db_path(self) -> Path:
        return self.state_dir / "sync.db"

    @property
    def blobs_dir(self) -> Path:
        return self.state_dir / "blobs"

    @property
    def tokens_dir(self) -> Path:
        return self.key_file.parent / "tokens"

    @property
    def pid_file(self) -> Path:
        return self.state_dir / "sync-host.pid"

    @property
    def log_file(self) -> Path:
        return self.state_dir / "sync-host.log"

    @classmethod
    def from_env(
        cls,
        state_dir: Optional[str | Path] = None,
        key_file: Optional[str | Path] = None,
        mirror_dir: Optional[str | Path] = None,
        catalog_db_path: Optional[str | Path] = None,
        host: Optional[str] = None,
        port: Optional[int] = None,
    ) -> "SyncHostConfig":
        resolved_state = Path(
            state_dir
            or os.environ.get("TOASTLIFT_SYNC_STATE_DIR")
            or DEFAULT_STATE_DIR
        ).expanduser()
        resolved_key = Path(
            key_file
            or os.environ.get("TOASTLIFT_SYNC_KEY_FILE")
            or (DEFAULT_CONFIG_DIR / "master.key")
        ).expanduser()
        raw_mirror = (
            mirror_dir
            if mirror_dir is not None
            else os.environ.get("TOASTLIFT_SYNC_MIRROR_DIR", "").strip()
        )
        resolved_mirror = Path(raw_mirror).expanduser() if raw_mirror else None

        raw_catalog = (
            catalog_db_path
            if catalog_db_path is not None
            else os.environ.get("TOASTLIFT_SYNC_CATALOG_DB", "").strip()
        )
        resolved_catalog: Optional[Path]
        if raw_catalog:
            resolved_catalog = Path(raw_catalog).expanduser()
        else:
            repo_catalog = (
                Path(__file__).resolve().parents[2]
                / "functional_fitness_workout_generator.sqlite"
            )
            resolved_catalog = repo_catalog if repo_catalog.is_file() else None

        keep_latest = int(os.environ.get("TOASTLIFT_SYNC_KEEP_LATEST", "20"))
        keep_daily = int(os.environ.get("TOASTLIFT_SYNC_KEEP_DAILY", "30"))
        keep_weekly = int(os.environ.get("TOASTLIFT_SYNC_KEEP_WEEKLY", "12"))
        raw_max_bytes = os.environ.get("TOASTLIFT_SYNC_MAX_BYTES", "").strip()
        max_bytes = int(raw_max_bytes) if raw_max_bytes else 512 * 1024 * 1024

        retention = RetentionPolicy(
            keep_latest=keep_latest,
            keep_daily=keep_daily,
            keep_weekly=keep_weekly,
            max_total_bytes=max_bytes,
        )
        retention.validate()

        raw_users = os.environ.get("TOASTLIFT_SYNC_ALLOWED_TAILSCALE_USERS", "").strip()
        allowed_users = tuple(
            u.strip().lower() for u in raw_users.split(",") if u.strip()
        )

        return cls(
            state_dir=resolved_state,
            key_file=resolved_key,
            mirror_dir=resolved_mirror,
            catalog_db_path=resolved_catalog,
            retention=retention,
            host=host or os.environ.get("TOASTLIFT_SYNC_HOST", DEFAULT_HOST),
            port=int(port or os.environ.get("TOASTLIFT_SYNC_PORT", str(DEFAULT_PORT))),
            allowed_tailscale_users=allowed_users,
            verify_interval_seconds=int(
                os.environ.get("TOASTLIFT_SYNC_VERIFY_INTERVAL_SECONDS", "3600")
            ),
            live_ttl_seconds=max(
                60, int(os.environ.get("TOASTLIFT_SYNC_LIVE_TTL_SECONDS", "64800"))
            ),
            live_stale_seconds=max(
                30, int(os.environ.get("TOASTLIFT_SYNC_LIVE_STALE_SECONDS", "900"))
            ),
        )
