"""Tests for delayed AWS SNS workout-completion trigger notifications."""

from __future__ import annotations

from datetime import datetime, timedelta, timezone
from http.server import BaseHTTPRequestHandler, HTTPServer
import json
from pathlib import Path
import tempfile
import threading
import unittest
from urllib.parse import parse_qs

from toastlift_sync.config import SyncHostConfig
from toastlift_sync.sns_notifier import (
    NotifyConfig,
    SnsClient,
    SnsPublishError,
    WorkoutNotificationService,
    _sanitize_sns_subject,
    sign_aws_v4_post,
)
from toastlift_sync.store import SyncStore

from tests.fixtures import make_export, make_workout


class SnsNotifierTests(unittest.TestCase):
    def setUp(self) -> None:
        self.tmp = tempfile.TemporaryDirectory()
        root = Path(self.tmp.name)
        self.cfg = SyncHostConfig(
            state_dir=root / "state",
            key_file=root / "config" / "master.key",
        )
        self.store = SyncStore(self.cfg)
        self.notify_cfg = NotifyConfig(
            enabled=True,
            aws_region="us-east-1",
            sns_topic_arn="arn:aws:sns:us-east-1:123456789012:toastlift-workout-notify",
            aws_access_key_id="AKIAEXAMPLEKEY000001",
            aws_secret_access_key="example-secret-key-for-unit-tests-only",
            delay_minutes=12,
            max_age_minutes=180,
            subject_prefix="[ToastLift] Workout Completed",
        )

    def tearDown(self) -> None:
        self.tmp.cleanup()

    def _ingest(self, workouts: list[dict], exported_at: str) -> int:
        payload = make_export(workouts=workouts, exported_at_utc=exported_at)
        res = self.store.ingest_bytes(
            json.dumps(payload).encode("utf-8"),
            source_device="pixel-test",
            event_type="workout_finished",
            actor="test",
        )
        assert res.snapshot_version is not None
        return res.snapshot_version

    def test_sigv4_headers_and_subject_sanitization(self) -> None:
        dt = datetime(2026, 12, 29, 18, 0, 0, tzinfo=timezone.utc)
        headers = sign_aws_v4_post(
            service="sns",
            region="us-east-1",
            endpoint_url="https://sns.us-east-1.amazonaws.com/",
            body_bytes=b"Action=Publish&Version=2010-03-31",
            content_type="application/x-www-form-urlencoded; charset=utf-8",
            access_key_id="AKIAEXAMPLEKEY000001",
            secret_access_key="example-secret-key-for-unit-tests-only",
            now_utc=dt,
        )
        self.assertEqual(headers["Host"], "sns.us-east-1.amazonaws.com")
        self.assertEqual(headers["X-Amz-Date"], "20261229T180000Z")
        self.assertTrue(
            headers["Authorization"].startswith(
                "AWS4-HMAC-SHA256 Credential=AKIAEXAMPLEKEY000001/20261229/us-east-1/sns/aws4_request, "
                "SignedHeaders=content-type;host;x-amz-date, Signature="
            )
        )
        subj = _sanitize_sns_subject("[ToastLift] Workout Completed", 88, "Gym · " + ("A" * 120))
        self.assertLessEqual(len(subj), 100)
        self.assertTrue(subj.isascii())
        self.assertTrue(subj.endswith("..."))

    def test_baseline_delay_offline_catchup_and_stale_suppression(self) -> None:
        base_time = datetime(2026, 12, 29, 18, 0, 0, tzinfo=timezone.utc)
        w1 = make_workout(1, started_at_utc="2026-12-28T17:00:00Z", completed_at_utc="2026-12-28T17:45:00Z")
        self._ingest([w1], exported_at="2026-12-28T17:46:00Z")

        sent: list[tuple[str, str]] = []
        svc = WorkoutNotificationService(
            self.store,
            notify_config=self.notify_cfg,
            publisher=lambda subj, msg: (sent.append((subj, msg)), f"msg-{len(sent)}")[1],
        )
        self.assertEqual(svc.get_status()["high_water_workout_id"], 1)

        # Online finish at T+0 -> scheduled for T+12m
        w2 = make_workout(2, started_at_utc="2026-12-29T17:15:00Z", completed_at_utc="2026-12-29T18:00:00Z")
        ver2 = self._ingest([w1, w2], exported_at="2026-12-29T18:00:05Z")
        enq2 = svc.on_snapshot_ingested(ver2, now_utc=base_time + timedelta(seconds=5))
        self.assertEqual(len(enq2), 1)
        self.assertEqual(enq2[0]["status"], "pending")
        self.assertEqual(enq2[0]["scheduled_send_at_utc"], "2026-12-29T18:12:00Z")

        # Not due at T+11m
        self.assertEqual(svc.process_due(now_utc=base_time + timedelta(minutes=11)), [])
        self.assertEqual(len(sent), 0)

        # Due at T+12m -> sends once
        res = svc.process_due(now_utc=base_time + timedelta(minutes=12))
        self.assertEqual(len(res), 1)
        self.assertEqual(res[0]["status"], "sent")
        self.assertEqual(len(sent), 1)
        self.assertIn("#2", sent[0][0])
        self.assertIn("workout_id: 2", sent[0][1])

        # Duplicate snapshot ingest does not re-send
        self.assertEqual(svc.on_snapshot_ingested(ver2, now_utc=base_time + timedelta(minutes=13)), [])
        self.assertEqual(svc.process_due(now_utc=base_time + timedelta(minutes=14)), [])
        self.assertEqual(len(sent), 1)

        # Offline finish at T+0, reconnected at T+10m -> only waits 2 more minutes (scheduled T+12m)
        w3 = make_workout(3, started_at_utc="2026-12-29T18:20:00Z", completed_at_utc="2026-12-29T19:00:00Z")
        ver3 = self._ingest([w1, w2, w3], exported_at="2026-12-29T19:10:00Z")
        enq3 = svc.on_snapshot_ingested(ver3, now_utc=datetime(2026, 12, 29, 19, 10, 0, tzinfo=timezone.utc))
        self.assertEqual(enq3[0]["scheduled_send_at_utc"], "2026-12-29T19:12:00Z")

        # Stale workout (> 180 min old) -> skipped_stale, never published
        w4 = make_workout(4, started_at_utc="2026-12-29T12:00:00Z", completed_at_utc="2026-12-29T12:45:00Z")
        ver4 = self._ingest([w1, w2, w3, w4], exported_at="2026-12-29T19:15:00Z")
        enq4 = svc.on_snapshot_ingested(ver4, now_utc=datetime(2026, 12, 29, 19, 15, 0, tzinfo=timezone.utc))
        self.assertEqual(enq4[0]["status"], "skipped_stale")

    def test_retry_backoff_and_mock_sns_http_endpoint(self) -> None:
        received_requests: list[dict] = []
        fail_first = {"flag": True}

        class MockSnsHandler(BaseHTTPRequestHandler):
            def log_message(self, format: str, *args: object) -> None:
                return

            def do_POST(self) -> None:
                length = int(self.headers.get("Content-Length", "0"))
                raw = self.rfile.read(length).decode("utf-8")
                received_requests.append(
                    {
                        "auth": self.headers.get("Authorization", ""),
                        "params": parse_qs(raw),
                    }
                )
                if fail_first["flag"]:
                    fail_first["flag"] = False
                    self.send_response(503)
                    self.end_headers()
                    self.wfile.write(b"ServiceUnavailable")
                    return
                body = (
                    "<PublishResponse><PublishResult>"
                    "<MessageId>sns-msg-abc-123</MessageId>"
                    "</PublishResult></PublishResponse>"
                ).encode("utf-8")
                self.send_response(200)
                self.send_header("Content-Type", "text/xml")
                self.send_header("Content-Length", str(len(body)))
                self.end_headers()
                self.wfile.write(body)

        httpd = HTTPServer(("127.0.0.1", 0), MockSnsHandler)
        t = threading.Thread(target=httpd.serve_forever, daemon=True)
        t.start()
        try:
            port = httpd.server_address[1]
            http_cfg = NotifyConfig(
                enabled=True,
                aws_region="us-east-1",
                sns_topic_arn=self.notify_cfg.sns_topic_arn,
                aws_access_key_id=self.notify_cfg.aws_access_key_id,
                aws_secret_access_key=self.notify_cfg.aws_secret_access_key,
                delay_minutes=12,
                max_age_minutes=180,
                endpoint_url=f"http://127.0.0.1:{port}/",
            )
            svc = WorkoutNotificationService(self.store, notify_config=http_cfg)
            w1 = make_workout(10, started_at_utc="2026-12-29T17:15:00Z", completed_at_utc="2026-12-29T18:00:00Z")
            ver = self._ingest([w1], exported_at="2026-12-29T18:00:00Z")
            svc.on_snapshot_ingested(ver, now_utc=datetime(2026, 12, 29, 18, 0, 0, tzinfo=timezone.utc))

            # First attempt at T+12m hits 503 -> stays pending with 30s backoff
            r1 = svc.process_due(now_utc=datetime(2026, 12, 29, 18, 12, 0, tzinfo=timezone.utc))
            self.assertEqual(r1[0]["status"], "pending")

            # Too early at +10s
            self.assertEqual(svc.process_due(now_utc=datetime(2026, 12, 29, 18, 12, 10, tzinfo=timezone.utc)), [])

            # Retry at +35s succeeds and parses SNS XML MessageId
            r2 = svc.process_due(now_utc=datetime(2026, 12, 29, 18, 12, 35, tzinfo=timezone.utc))
            self.assertEqual(r2[0]["status"], "sent")
            self.assertEqual(r2[0]["sns_message_id"], "sns-msg-abc-123")
            self.assertEqual(len(received_requests), 2)
            self.assertIn("AWS4-HMAC-SHA256", received_requests[1]["auth"])
            self.assertEqual(received_requests[1]["params"]["Action"], ["Publish"])
            self.assertEqual(received_requests[1]["params"]["TopicArn"], [http_cfg.sns_topic_arn])
        finally:
            httpd.shutdown()
            httpd.server_close()

    def test_env_file_loading(self) -> None:
        env_path = self.cfg.key_file.parent / "notify.env"
        env_path.parent.mkdir(parents=True, exist_ok=True)
        env_path.write_text(
            "TOASTLIFT_NOTIFY_ENABLED=true\n"
            "TOASTLIFT_NOTIFY_AWS_REGION=us-east-1\n"
            "TOASTLIFT_NOTIFY_SNS_TOPIC_ARN=arn:aws:sns:us-east-1:123456789012:test\n"
            "TOASTLIFT_NOTIFY_AWS_ACCESS_KEY_ID=AKIA123\n"
            "TOASTLIFT_NOTIFY_AWS_SECRET_ACCESS_KEY=SECRET456\n"
            "TOASTLIFT_NOTIFY_DELAY_MINUTES=15\n"
            'TOASTLIFT_NOTIFY_SUBJECT_PREFIX="[ToastLift] Done"\n',
            encoding="utf-8",
        )
        loaded = NotifyConfig.from_env(self.cfg.key_file.parent)
        self.assertTrue(loaded.is_configured)
        self.assertEqual(loaded.delay_minutes, 15)
        self.assertEqual(loaded.subject_prefix, "[ToastLift] Done")


if __name__ == "__main__":
    unittest.main()
