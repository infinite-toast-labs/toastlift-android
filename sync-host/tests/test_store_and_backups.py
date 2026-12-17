"""Tests for host data layer, encrypted versioned backups, retention, integrity, and recovery."""

from __future__ import annotations

from datetime import datetime, timedelta, timezone
import os
from pathlib import Path
import shutil
import stat
import tempfile
import unittest

from tests.fixtures import make_export, make_workout, to_json_bytes
from toastlift_sync.analytics import TrainingQueryService
from toastlift_sync.config import RetentionPolicy, SyncHostConfig
from toastlift_sync.crypto import sha256_bytes
from toastlift_sync.store import IntegrityError, StoreError, SyncStore
from toastlift_sync.validation import ValidationError


class StoreAndBackupsTests(unittest.TestCase):
    def setUp(self) -> None:
        self.tmp = Path(tempfile.mkdtemp(prefix="toastlift-sync-test-"))
        self.state_dir = self.tmp / "state"
        self.key_file = self.tmp / "config" / "master.key"
        self.mirror_dir = self.tmp / "mirror"

    def tearDown(self) -> None:
        shutil.rmtree(self.tmp, ignore_errors=True)

    def _make_store(
        self,
        *,
        mirror: bool = True,
        retention: RetentionPolicy = RetentionPolicy(),
    ) -> SyncStore:
        cfg = SyncHostConfig(
            state_dir=self.state_dir,
            key_file=self.key_file,
            mirror_dir=self.mirror_dir if mirror else None,
            catalog_db_path=None,
            retention=retention,
        )
        return SyncStore(cfg)

    def test_successive_cumulative_exports_and_adversarial_resilience(self) -> None:
        """Covers Phase 1 milestone: two successive exports, duplicate, delayed older, ambiguous, damaged."""
        store = self._make_store()
        queries = TrainingQueryService(store)

        w1 = make_workout(1, title="Push Day 1", started_at_utc="2026-12-01T14:00:00Z", completed_at_utc="2026-12-01T14:45:00Z")
        w2 = make_workout(2, title="Pull Day 2", started_at_utc="2026-12-03T14:00:00Z", completed_at_utc="2026-12-03T14:50:00Z")

        exp1 = to_json_bytes(make_export(exported_at_utc="2026-12-01T15:00:00Z", workouts=[w1]))
        exp2 = to_json_bytes(make_export(exported_at_utc="2026-12-03T15:00:00Z", workouts=[w1, w2]))

        r1 = store.ingest_bytes(exp1, source_device="pixel-9", source_revision=1, event_type="workout_finished")
        self.assertEqual(r1.snapshot_version, 1)
        self.assertEqual(r1.disposition, "promoted_latest")
        self.assertTrue(r1.is_latest)

        r2 = store.ingest_bytes(exp2, source_device="pixel-9", source_revision=2, event_type="workout_finished")
        self.assertEqual(r2.snapshot_version, 2)
        self.assertEqual(r2.disposition, "promoted_latest")
        self.assertTrue(r2.is_latest)

        # Cumulative exports must NEVER double-count totals!
        latest_sum = queries.get_summary()
        self.assertEqual(latest_sum["snapshot"]["snapshot_version"], 2)
        self.assertEqual(latest_sum["totals"]["completed_workouts"], 2)
        self.assertEqual(latest_sum["totals"]["completed_sets"], 6)

        # Pinning v1 still returns exact v1 counts.
        pinned_v1 = queries.get_summary(version=1)
        self.assertEqual(pinned_v1["snapshot"]["snapshot_version"], 1)
        self.assertTrue(pinned_v1["snapshot"]["pinned"])
        self.assertEqual(pinned_v1["totals"]["completed_workouts"], 1)
        self.assertEqual(pinned_v1["totals"]["completed_sets"], 3)

        # 1. Duplicate upload -> deduplicated, no extra version, totals unchanged.
        dup = store.ingest_bytes(exp2, source_device="pixel-9", source_revision=3)
        self.assertEqual(dup.disposition, "deduplicated")
        self.assertEqual(dup.snapshot_version, 2)
        self.assertEqual(dup.latest_snapshot_version, 2)

        # 2. Delayed older export -> preserved as historical copy v3, latest stays v2!
        w0 = make_workout(99, title="Old November Session", started_at_utc="2026-11-20T14:00:00Z", completed_at_utc="2026-11-20T14:40:00Z")
        older = to_json_bytes(make_export(exported_at_utc="2026-11-20T15:00:00Z", workouts=[w0]))
        r_old = store.ingest_bytes(older, source_device="manual-import")
        self.assertEqual(r_old.snapshot_version, 3)
        self.assertEqual(r_old.disposition, "stored_historical_older")
        self.assertFalse(r_old.is_latest)
        self.assertEqual(r_old.latest_snapshot_version, 2)

        # 3. Stale source_revision from same device (even with newer clock) -> never replaces latest!
        clock_skew = to_json_bytes(make_export(exported_at_utc="2026-12-04T15:00:00Z", workouts=[w1]))
        r_stale = store.ingest_bytes(clock_skew, source_device="pixel-9", source_revision=2)
        self.assertEqual(r_stale.disposition, "stored_historical_stale_revision")
        self.assertFalse(r_stale.is_latest)
        self.assertEqual(r_stale.latest_snapshot_version, 2)

        # 4. Ambiguously dated export -> preserved historically, latest stays v2!
        ambig = to_json_bytes(make_export(exported_at_utc=None, workouts=[w1]))
        r_ambig = store.ingest_bytes(ambig, source_device="manual-import")
        self.assertEqual(r_ambig.disposition, "stored_historical_ambiguous_date")
        self.assertFalse(r_ambig.is_latest)
        self.assertEqual(r_ambig.latest_snapshot_version, 2)

        # 5. Damaged / corrupt file -> rejected cleanly, latest and totals untouched!
        blobs_before = sorted(p.name for p in (self.state_dir / "blobs").iterdir())
        with self.assertRaises(ValidationError):
            store.ingest_bytes(b'{"app": "ToastLift", "broken": true')
        blobs_after = sorted(p.name for p in (self.state_dir / "blobs").iterdir())
        self.assertEqual(blobs_before, blobs_after)

        # Latest good snapshot & totals survived all cases untouched.
        final_sum = queries.get_summary()
        self.assertEqual(final_sum["snapshot"]["snapshot_version"], 2)
        self.assertEqual(final_sum["totals"]["completed_workouts"], 2)
        self.assertEqual(final_sum["totals"]["completed_sets"], 6)

        # Downloading earlier v1 reproduces exact original bytes!
        restored_v1_bytes, restored_v1_meta = store.download_backup_bytes(1)
        self.assertEqual(restored_v1_bytes, exp1)
        self.assertEqual(sha256_bytes(restored_v1_bytes), restored_v1_meta["payload_sha256"])

    def test_encryption_at_rest_integrity_tamper_detection_and_rebuild(self) -> None:
        store = self._make_store(mirror=True)
        w1 = make_workout(1, title="Secret Shoulder Session")
        exp1 = to_json_bytes(make_export(exported_at_utc="2026-12-01T15:00:00Z", workouts=[w1]))
        store.ingest_bytes(exp1)

        # Check key file permissions are 0600 and encrypted blob contains NO plaintext.
        key_mode = stat.S_IMODE(os.stat(self.key_file).st_mode)
        self.assertEqual(key_mode, 0o600)

        blobs = list((self.state_dir / "blobs").glob("*.tlbak.enc"))
        self.assertEqual(len(blobs), 1)
        raw_blob = blobs[0].read_bytes()
        self.assertTrue(raw_blob.startswith(b"TLBK"))
        self.assertNotIn(b"Secret Shoulder Session", raw_blob)
        self.assertNotIn(b"ToastLift", raw_blob)

        # Full integrity check passes cleanly (primary + mirror + derived DB).
        report = store.verify_backups()
        self.assertTrue(report["ok"])
        self.assertEqual(report["checked_count"], 1)
        self.assertTrue(report["results"][0]["mirror_checked"])

        # Corrupt derived SQLite table -> verify_backups detects drift, rebuild fixes it!
        conn = store.connect()
        try:
            conn.execute("DELETE FROM snapshot_workouts WHERE snapshot_version = 1")
        finally:
            conn.close()
        drift_report = store.verify_backups()
        self.assertFalse(drift_report["ok"])
        self.assertTrue(any("Derived workouts drift" in e for e in drift_report["results"][0]["errors"]))

        rebuild_report = store.rebuild_derived_views()
        self.assertTrue(rebuild_report["ok"])
        self.assertEqual(rebuild_report["rebuilt_versions"], [1])
        self.assertTrue(store.verify_backups()["ok"])

        # Tamper with mirror blob -> verify_backups detects mirror corruption!
        mirror_blob = next((self.mirror_dir / "blobs").glob("*.tlbak.enc"))
        orig_mirror = mirror_blob.read_bytes()
        mirror_blob.write_bytes(orig_mirror[:-1] + bytes([orig_mirror[-1] ^ 0xFF]))
        mirror_report = store.verify_backups()
        self.assertFalse(mirror_report["ok"])
        self.assertTrue(any("Mirror backup blob SHA-256 mismatch" in e for e in mirror_report["results"][0]["errors"]))
        mirror_blob.write_bytes(orig_mirror)

        # Tamper with primary blob -> verify_backups & download detect corruption!
        orig_primary = blobs[0].read_bytes()
        blobs[0].write_bytes(orig_primary[:-1] + bytes([orig_primary[-1] ^ 0xFF]))
        tamper_report = store.verify_backups()
        self.assertFalse(tamper_report["ok"])
        with self.assertRaises(IntegrityError):
            store.download_backup_bytes(1)

    def test_recover_from_independent_mirror_after_primary_loss(self) -> None:
        store = self._make_store(mirror=True)
        w1 = make_workout(1, title="Session A", started_at_utc="2026-12-01T10:00:00Z", completed_at_utc="2026-12-01T10:40:00Z")
        w2 = make_workout(2, title="Session B", started_at_utc="2026-12-02T10:00:00Z", completed_at_utc="2026-12-02T10:40:00Z")
        store.ingest_bytes(to_json_bytes(make_export(exported_at_utc="2026-12-01T11:00:00Z", workouts=[w1])))
        store.ingest_bytes(to_json_bytes(make_export(exported_at_utc="2026-12-02T11:00:00Z", workouts=[w1, w2])))

        # Simulate total loss of primary state directory while master key + independent mirror survive.
        shutil.rmtree(self.state_dir)
        recovered_store = self._make_store(mirror=False)
        rec = recovered_store.recover_from_mirror(self.mirror_dir)
        self.assertTrue(rec["ok"])
        self.assertEqual(rec["recovered_count"], 2)

        queries = TrainingQueryService(recovered_store)
        summary = queries.get_summary()
        self.assertEqual(summary["totals"]["completed_workouts"], 2)
        self.assertEqual(summary["totals"]["completed_sets"], 6)
        self.assertTrue(recovered_store.verify_backups()["ok"])

    def test_bounded_retention_protection_and_explicit_delete(self) -> None:
        policy = RetentionPolicy(keep_latest=2, keep_daily=0, keep_weekly=0, max_total_bytes=None)
        store = self._make_store(mirror=True, retention=policy)

        base = datetime(2026, 12, 1, 12, 0, tzinfo=timezone.utc)
        for i in range(1, 6):
            ts = (base + timedelta(hours=i)).isoformat().replace("+00:00", "Z")
            w = make_workout(i, title=f"Workout {i}", started_at_utc=ts, completed_at_utc=ts)
            store.ingest_bytes(
                to_json_bytes(make_export(exported_at_utc=ts, workouts=[w])),
                auto_prune=False,
            )

        # Protect v1 explicitly so pruning keeps v1 + newest 2 (v4, v5), pruning v2 & v3.
        store.set_protected(1, True)
        report = store.prune_backups(now_utc=base + timedelta(days=1))
        self.assertEqual(sorted(report["pruned_versions"]), [2, 3])
        remaining = [s["snapshot_version"] for s in store.list_snapshots()]
        self.assertEqual(sorted(remaining), [1, 4, 5])
        # Verify pruned mirror blobs were also removed cleanly.
        self.assertEqual(len(list((self.mirror_dir / "blobs").glob("*.tlbak.enc"))), 3)

        # Explicit delete refuses deleting latest (v5) by default.
        with self.assertRaises(StoreError):
            store.delete_backup(5)

        # Deleting v4 succeeds and leaves latest=5.
        del4 = store.delete_backup(4)
        self.assertEqual(del4["latest_snapshot_version"], 5)

        # Deleting latest with allow_delete_latest=True re-points latest to v1.
        del5 = store.delete_backup(5, allow_delete_latest=True)
        self.assertEqual(del5["latest_snapshot_version"], 1)
        self.assertEqual(store.get_status()["latest_snapshot_version"], 1)


if __name__ == "__main__":
    unittest.main()
