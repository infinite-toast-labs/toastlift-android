#!/usr/bin/env python3
"""Verify that a preserved encrypted host backup restores cleanly in ToastLift's isolated DB."""

from __future__ import annotations

import argparse
import json
import os
from pathlib import Path
import shutil
import subprocess
import sys
import tempfile

REPO_ROOT = Path(__file__).resolve().parents[2]
sys.path.insert(0, str(REPO_ROOT / "sync-host"))

from toastlift_sync.analytics import TrainingQueryService
from toastlift_sync.config import SyncHostConfig
from toastlift_sync.store import SyncStore
from toastlift_sync.validation import ValidationError


def run_gradle_isolated_restore(
    decrypted_json: Path,
    *,
    expected_workouts: int,
    expected_sets: int,
    expected_custom_exercises: int,
) -> None:
    env = dict(os.environ)
    env["TOASTLIFT_VERIFY_RESTORE_JSON"] = str(decrypted_json)
    env["TOASTLIFT_VERIFY_EXPECTED_WORKOUTS"] = str(expected_workouts)
    env["TOASTLIFT_VERIFY_EXPECTED_SETS"] = str(expected_sets)
    env["TOASTLIFT_VERIFY_EXPECTED_CUSTOM_EXERCISES"] = str(expected_custom_exercises)
    cmd = [
        "./gradlew",
        "--no-daemon",
        "--console=plain",
        "--no-watch-fs",
        ":app:testDebugUnitTest",
        "--tests",
        "dev.toastlabs.toastlift.data.BackupRecoveryVerificationTest.verifyRecoveredHostBackupRestoresIntoIsolatedDatabase",
        "--rerun",
    ]
    proc = subprocess.run(cmd, cwd=str(REPO_ROOT), env=env, capture_output=True, text=True)
    if proc.returncode != 0:
        sys.stderr.write(proc.stdout[-4000:])
        sys.stderr.write(proc.stderr[-4000:])
        raise RuntimeError(f"ToastLift isolated DB restore test failed (exit {proc.returncode}).")


def verify_store_version(store: SyncStore, version: int | None) -> dict[str, object]:
    snapshots = store.list_snapshots()
    if not snapshots:
        raise RuntimeError("No retained backups exist in the host store. Import at least one export first.")

    if version is None:
        # Prefer testing an earlier non-latest snapshot when >= 2 exist (proves historical recovery).
        non_latest = [s for s in snapshots if not s["is_latest"]]
        target = non_latest[0] if non_latest else snapshots[0]
        target_version = int(target["snapshot_version"])
    else:
        target_version = int(version)

    verify_report = store.verify_backups(version=target_version, actor="verify-restore")
    if not verify_report["ok"]:
        raise RuntimeError(f"Integrity verification failed for v{target_version}: {verify_report}")

    raw_bytes, snap = store.download_backup_bytes(target_version, actor="verify-restore")
    queries = TrainingQueryService(store)
    summary = queries.get_summary(version=target_version)

    expected_workouts = int(summary["totals"]["completed_workouts"])
    expected_sets = int(summary["totals"]["completed_sets"])
    expected_custom = int(snap["counts"]["custom_exercises"])

    tmp_dir = Path(tempfile.mkdtemp(prefix="toastlift-restore-verify-"))
    os.chmod(tmp_dir, 0o700)
    try:
        out_json = tmp_dir / f"v{target_version}.json"
        fd = os.open(str(out_json), os.O_WRONLY | os.O_CREAT | os.O_EXCL, 0o600)
        with os.fdopen(fd, "wb") as handle:
            handle.write(raw_bytes)
        run_gradle_isolated_restore(
            out_json,
            expected_workouts=expected_workouts,
            expected_sets=expected_sets,
            expected_custom_exercises=expected_custom,
        )
    finally:
        shutil.rmtree(tmp_dir, ignore_errors=True)

    return {
        "ok": True,
        "verified_snapshot_version": target_version,
        "is_latest": snap["is_latest"],
        "exported_at_utc": snap["exported_at_utc"],
        "payload_sha256": snap["payload_sha256"],
        "restored_in_isolated_toastlift_db": True,
        "verified_counts": {
            "completed_workouts": expected_workouts,
            "completed_sets": expected_sets,
            "custom_exercises": expected_custom,
        },
    }


def run_self_test() -> dict[str, object]:
    """Run full Phase 1 end-to-end drill in a temporary isolated host + mirror + ToastLift DB."""
    sys.path.insert(0, str(REPO_ROOT / "sync-host"))
    from tests.fixtures import make_export, make_workout, to_json_bytes

    tmp = Path(tempfile.mkdtemp(prefix="toastlift-sync-selftest-"))
    os.chmod(tmp, 0o700)
    try:
        cfg = SyncHostConfig(
            state_dir=tmp / "state",
            key_file=tmp / "config" / "master.key",
            mirror_dir=tmp / "mirror",
            catalog_db_path=REPO_ROOT / "functional_fitness_workout_generator.sqlite",
        )
        store = SyncStore(cfg)

        w1 = make_workout(1, title="Push Day 1", started_at_utc="2026-12-01T14:00:00Z", completed_at_utc="2026-12-01T14:45:00Z")
        w2 = make_workout(2, title="Pull Day 2", started_at_utc="2026-12-03T14:00:00Z", completed_at_utc="2026-12-03T14:50:00Z")
        exp1 = to_json_bytes(make_export(exported_at_utc="2026-12-01T15:00:00Z", workouts=[w1]))
        exp2 = to_json_bytes(make_export(exported_at_utc="2026-12-03T15:00:00Z", workouts=[w1, w2]))
        older = to_json_bytes(make_export(exported_at_utc="2026-11-20T15:00:00Z", workouts=[w1]))

        r1 = store.ingest_bytes(exp1, source_device="selftest-phone", source_revision=1)
        r2 = store.ingest_bytes(exp2, source_device="selftest-phone", source_revision=2)
        dup = store.ingest_bytes(exp2, source_device="selftest-phone", source_revision=3)
        r_old = store.ingest_bytes(older, source_device="manual-import")

        damaged_rejected = False
        try:
            store.ingest_bytes(b'{"app":"ToastLift","broken":')
        except ValidationError:
            damaged_rejected = True

        assert r1.snapshot_version == 1 and r2.snapshot_version == 2 and r2.is_latest
        assert dup.disposition == "deduplicated"
        assert r_old.disposition == "stored_historical_older" and r_old.latest_snapshot_version == 2
        assert damaged_rejected

        # Verify earlier v1 restores cleanly into ToastLift's real isolated DB via PersonalDataImporter!
        restore_receipt = verify_store_version(store, version=1)
        assert restore_receipt["verified_counts"] == {
            "completed_workouts": 1,
            "completed_sets": 3,
            "custom_exercises": 1,
        }
        return {
            "mode": "self-test",
            "adversarial_checks": {
                "two_successive_exports_latest_version": 2,
                "duplicate_deduplicated": True,
                "delayed_older_kept_historical": True,
                "damaged_file_rejected": True,
            },
            "earlier_version_restore": restore_receipt,
        }
    finally:
        shutil.rmtree(tmp, ignore_errors=True)


def main() -> int:
    parser = argparse.ArgumentParser(description="Verify host backup recovery in an isolated ToastLift database.")
    parser.add_argument("--version", type=int, help="Specific snapshot_version to restore-test")
    parser.add_argument("--self-test", action="store_true", help="Run full isolated end-to-end recovery drill")
    parser.add_argument("--state-dir")
    parser.add_argument("--key-file")
    parser.add_argument("--mirror-dir")
    args = parser.parse_args()

    if args.self_test:
        receipt = run_self_test()
    else:
        cfg = SyncHostConfig.from_env(
            state_dir=args.state_dir,
            key_file=args.key_file,
            mirror_dir=args.mirror_dir,
        )
        store = SyncStore(cfg)
        receipt = verify_store_version(store, args.version)

    print(json.dumps(receipt, indent=2))
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
