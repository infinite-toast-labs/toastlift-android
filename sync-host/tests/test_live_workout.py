"""Lifecycle, isolation, resurrection-prevention, and HTTP tests for live workout sync."""

from __future__ import annotations

from datetime import datetime, timedelta, timezone
import gzip
import http.client
import json
from pathlib import Path
import tempfile
import threading
import unittest

from toastlift_sync.auth import TokenManager
from toastlift_sync.config import SyncHostConfig
from toastlift_sync.server import ToastLiftSyncServer
from toastlift_sync.store import SyncStore

from tests.fixtures import make_export, make_workout


def make_live_payload(
    *,
    session_id: str = "2026-12-27T14:00:00Z",
    client_sequence: int = 1,
    title: str = "Upper Pull Strength",
    is_paused: bool = False,
    completed_sets: int = 1,
    weight: float = 120.0,
) -> dict:
    sets = []
    for i in range(1, 4):
        done = i <= completed_sets
        sets.append(
            {
                "set_number": i,
                "target_reps": "6-8",
                "recommended_reps": 8,
                "recommended_weight_value": 120.0,
                "actual_reps": 8 if done else None,
                "weight_value": weight if done else None,
                "is_completed": done,
                "completed_at_utc": "2026-12-27T14:05:00Z" if done else None,
                "set_rir": 2 if done else None,
            }
        )
    return {
        "schema_version": 1,
        "session_id": session_id,
        "client_sequence": client_sequence,
        "title": title,
        "origin_type": "exercise_template",
        "location_mode_id": 1,
        "location_mode_name": "Gym",
        "focus_key": "upper_pull_strength",
        "intensity_category": "HEAVY",
        "load_unit": "imperial",
        "started_at_utc": session_id,
        "updated_at_utc": "2026-12-27T14:10:00Z",
        "is_paused": is_paused,
        "paused_at_utc": "2026-12-27T14:09:00Z" if is_paused else None,
        "accumulated_paused_seconds": 0,
        "elapsed_duration_seconds": 600,
        "estimated_minutes": 45,
        "exercises": [
            {
                "sort_order": 0,
                "exercise_id": 900001,
                "exercise_name": "Incline Dumbbell Press",
                "target_muscle_group": "Chest",
                "equipment": "Dumbbell",
                "intensity_category": "HEAVY",
                "rest_seconds": 90,
                "last_set_reps_in_reserve": 2,
                "sets": sets,
            }
        ],
    }


class LiveWorkoutLifecycleTest(unittest.TestCase):
    def setUp(self) -> None:
        self.tmp = tempfile.TemporaryDirectory()
        root = Path(self.tmp.name)
        self.cfg = SyncHostConfig(
            state_dir=root / "state",
            key_file=root / "config" / "master.key",
            live_ttl_seconds=3600,
            live_stale_seconds=600,
        )
        self.store = SyncStore(self.cfg)
        self.tokens = TokenManager(self.store)
        self.upload_tok = self.tokens.create_token("phone", ["upload"], device_id="pixel-9")["token"]
        self.read_tok = self.tokens.create_token("reader", ["analytics_read"])["token"]

        # Seed one historical snapshot so we verify isolation from permanent history.
        w1 = make_workout(1, started_at_utc="2026-12-20T14:00:00Z", completed_at_utc="2026-12-20T14:45:00Z")
        self.store.ingest_bytes(
            json.dumps(make_export(workouts=[w1], exported_at_utc="2026-12-20T14:46:00Z")).encode(),
            source_device="pixel-9",
            source_revision=1,
            event_type="workout_finished",
        )

    def tearDown(self) -> None:
        self.tmp.cleanup()

    def test_full_lifecycle_abandon_resurrection_guard_resume_and_atomic_finish(self) -> None:
        t0 = datetime(2026, 12, 27, 14, 10, 0, tzinfo=timezone.utc)

        # 1. Start live workout -> created, does NOT create permanent snapshots
        p1 = make_live_payload(client_sequence=1, completed_sets=0)
        res1 = self.store.upsert_live_workout(
            json.dumps(p1).encode(), device_id="pixel-9", client_sequence=1, now_utc=t0
        )
        self.assertEqual(res1["disposition"], "created")
        self.assertEqual(res1["state"], "active")
        self.assertEqual(len(self.store.list_snapshots()), 1)

        # 2. Log sets + gzip payload -> updated
        p2 = make_live_payload(client_sequence=2, completed_sets=2, weight=125.0)
        res2 = self.store.upsert_live_workout(
            gzip.compress(json.dumps(p2).encode()),
            device_id="pixel-9",
            client_sequence=2,
            content_encoding="gzip",
            now_utc=t0 + timedelta(minutes=2),
        )
        self.assertEqual(res2["disposition"], "updated")
        live = self.store.get_live_workout(now_utc=t0 + timedelta(minutes=3))
        self.assertIsNotNone(live)
        self.assertEqual(live["state"], "active")
        self.assertEqual(live["age_seconds"], 60)
        self.assertFalse(live["is_stale"])
        self.assertEqual(
            sum(1 for s in live["workout"]["exercises"][0]["sets"] if s["is_completed"]), 2
        )

        # 3. Pause workout -> state paused, retained
        p3 = make_live_payload(client_sequence=3, completed_sets=2, is_paused=True)
        res3 = self.store.upsert_live_workout(
            json.dumps(p3).encode(), device_id="pixel-9", client_sequence=3, now_utc=t0 + timedelta(minutes=4)
        )
        self.assertEqual(res3["state"], "paused")
        self.assertEqual(self.store.get_live_workout(now_utc=t0 + timedelta(minutes=5))["state"], "paused")

        # 4. Abandon workout -> cleared/tombstoned
        clr = self.store.clear_live_workout(
            device_id="pixel-9",
            session_id="2026-12-27T14:00:00Z",
            client_sequence=4,
            reason="abandoned",
            now_utc=t0 + timedelta(minutes=6),
        )
        self.assertEqual(clr["disposition"], "cleared")
        self.assertEqual(clr["state"], "abandoned")
        self.assertIsNone(self.store.get_live_workout(now_utc=t0 + timedelta(minutes=6)))
        # Permanent backup count untouched
        self.assertEqual(len(self.store.list_snapshots()), 1)

        # 5. Delayed stale upload from before abandon MUST NOT resurrect it
        stale = self.store.upsert_live_workout(
            json.dumps(p2).encode(),
            device_id="pixel-9",
            client_sequence=2,
            now_utc=t0 + timedelta(minutes=7),
        )
        self.assertEqual(stale["disposition"], "stale_ignored")
        self.assertIsNone(self.store.get_live_workout(now_utc=t0 + timedelta(minutes=7)))

        # 6. Resume abandoned workout with higher client_sequence -> resumed!
        p5 = make_live_payload(client_sequence=5, completed_sets=2, is_paused=False)
        res5 = self.store.upsert_live_workout(
            json.dumps(p5).encode(),
            device_id="pixel-9",
            client_sequence=5,
            now_utc=t0 + timedelta(minutes=8),
        )
        self.assertEqual(res5["disposition"], "resumed")
        self.assertEqual(res5["state"], "active")
        self.assertIsNotNone(self.store.get_live_workout(now_utc=t0 + timedelta(minutes=8)))

        # 7. Finish workout via permanent snapshot -> atomically removes live workout!
        w1 = make_workout(1, started_at_utc="2026-12-20T14:00:00Z", completed_at_utc="2026-12-20T14:45:00Z")
        w2 = make_workout(2, started_at_utc="2026-12-27T14:00:00Z", completed_at_utc="2026-12-27T14:45:00Z")
        self.store.ingest_bytes(
            json.dumps(make_export(workouts=[w1, w2], exported_at_utc="2026-12-27T14:46:00Z")).encode(),
            source_device="pixel-9",
            source_revision=2,
            event_type="workout_finished",
        )
        self.assertIsNone(self.store.get_live_workout(now_utc=t0 + timedelta(minutes=50)))
        self.assertEqual(len(self.store.list_snapshots()), 2)

        # Delayed pre-finish PUT cannot resurrect finished workout
        late = self.store.upsert_live_workout(
            json.dumps(p5).encode(),
            device_id="pixel-9",
            client_sequence=5,
            now_utc=t0 + timedelta(minutes=51),
        )
        self.assertEqual(late["disposition"], "stale_ignored")
        self.assertIsNone(self.store.get_live_workout(now_utc=t0 + timedelta(minutes=51)))

    def test_ttl_expiration_and_staleness(self) -> None:
        t0 = datetime(2026, 12, 27, 14, 0, 0, tzinfo=timezone.utc)
        p1 = make_live_payload(client_sequence=1, completed_sets=1)
        self.store.upsert_live_workout(json.dumps(p1).encode(), device_id="pixel-9", client_sequence=1, now_utc=t0)

        # After 15 minutes (> 600s stale threshold), still active but marked stale
        stale_view = self.store.get_live_workout(now_utc=t0 + timedelta(minutes=15))
        self.assertIsNotNone(stale_view)
        self.assertTrue(stale_view["is_stale"])

        # After 61 minutes (> 3600s TTL), expired -> None
        expired_view = self.store.get_live_workout(now_utc=t0 + timedelta(minutes=61))
        self.assertIsNone(expired_view)

    def test_http_endpoints_and_auth_boundaries(self) -> None:
        srv = ToastLiftSyncServer(("127.0.0.1", 0), self.store)
        port = srv.server_address[1]
        thread = threading.Thread(target=srv.serve_forever, daemon=True)
        thread.start()
        try:
            conn = http.client.HTTPConnection("127.0.0.1", port, timeout=5)

            # /v1/sync-ping rejects unauthenticated requests
            conn.request("GET", "/v1/sync-ping")
            self.assertEqual(conn.getresponse().status, 401)
            conn.close()

            # /v1/sync-ping accepts upload token
            conn = http.client.HTTPConnection("127.0.0.1", port, timeout=5)
            conn.request("GET", "/v1/sync-ping", headers={"Authorization": f"Bearer {self.upload_tok}"})
            r = conn.getresponse()
            self.assertEqual(r.status, 200)
            ping_body = json.loads(r.read().decode())
            self.assertTrue(ping_body["ok"])
            self.assertFalse(ping_body["live_workout_active"])

            # PUT /v1/live-workout rejects analytics_read token (wrong scope)
            body = json.dumps(make_live_payload(client_sequence=1)).encode()
            conn.request(
                "PUT",
                "/v1/live-workout",
                body=body,
                headers={"Authorization": f"Bearer {self.read_tok}", "Content-Type": "application/json"},
            )
            self.assertEqual(conn.getresponse().status, 403)

            # PUT /v1/live-workout succeeds with upload token
            conn.request(
                "PUT",
                "/v1/live-workout",
                body=body,
                headers={
                    "Authorization": f"Bearer {self.upload_tok}",
                    "Content-Type": "application/json",
                    "X-ToastLift-Device-Id": "pixel-9",
                    "X-ToastLift-Client-Sequence": "1",
                },
            )
            r = conn.getresponse()
            self.assertEqual(r.status, 200)
            self.assertEqual(json.loads(r.read().decode())["disposition"], "created")

            # GET /v1/live-workout succeeds with analytics_read token
            conn.request("GET", "/v1/live-workout", headers={"Authorization": f"Bearer {self.read_tok}"})
            r = conn.getresponse()
            self.assertEqual(r.status, 200)
            live_resp = json.loads(r.read().decode())
            self.assertTrue(live_resp["active"])
            self.assertEqual(live_resp["state"], "active")

            # DELETE /v1/live-workout clears it
            conn.request(
                "DELETE",
                "/v1/live-workout?reason=abandoned",
                headers={
                    "Authorization": f"Bearer {self.upload_tok}",
                    "X-ToastLift-Device-Id": "pixel-9",
                    "X-ToastLift-Client-Sequence": "2",
                },
            )
            r = conn.getresponse()
            self.assertEqual(r.status, 200)
            self.assertEqual(json.loads(r.read().decode())["disposition"], "cleared")

            conn.request("GET", "/v1/live-workout", headers={"Authorization": f"Bearer {self.read_tok}"})
            r = conn.getresponse()
            self.assertFalse(json.loads(r.read().decode())["active"])
            conn.close()
        finally:
            srv.shutdown()
            srv.server_close()


if __name__ == "__main__":
    unittest.main()
