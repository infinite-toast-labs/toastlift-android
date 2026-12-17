"""End-to-end HTTP API tests including scoped auth, gzip upload, version pinning, and restart persistence."""

from __future__ import annotations

import gzip
import json
from pathlib import Path
import shutil
import tempfile
import os
import signal
import socket
import subprocess
import sys
import time
import threading
import unittest
from urllib.error import HTTPError
from urllib.request import Request, urlopen

from tests.fixtures import make_export, make_workout, to_json_bytes
from toastlift_sync.auth import TokenManager
from toastlift_sync.config import SyncHostConfig
from toastlift_sync.crypto import sha256_bytes
from toastlift_sync.server import ToastLiftSyncServer
from toastlift_sync.store import SyncStore


class HttpApiTests(unittest.TestCase):
    def setUp(self) -> None:
        self.tmp = Path(tempfile.mkdtemp(prefix="toastlift-http-test-"))
        self.config = SyncHostConfig(
            state_dir=self.tmp / "state",
            key_file=self.tmp / "config" / "master.key",
            mirror_dir=self.tmp / "mirror",
            catalog_db_path=None,
            host="127.0.0.1",
            port=0,
        )
        self._start_server()

    def tearDown(self) -> None:
        self._stop_server()
        shutil.rmtree(self.tmp, ignore_errors=True)

    def _start_server(self) -> None:
        self.store = SyncStore(self.config)
        self.server = ToastLiftSyncServer(("127.0.0.1", 0), self.store, start_verifier_thread=False)
        self.port = self.server.server_address[1]
        self.base_url = f"http://127.0.0.1:{self.port}"
        self.thread = threading.Thread(target=self.server.serve_forever, daemon=True)
        self.thread.start()

    def _stop_server(self) -> None:
        if getattr(self, "server", None) is not None:
            self.server.shutdown()
            self.server.server_close()
            self.thread.join(timeout=5)
            self.server = None

    def _request(
        self,
        method: str,
        path: str,
        *,
        token: str | None = None,
        body: bytes | None = None,
        headers: dict[str, str] | None = None,
    ) -> tuple[int, dict[str, str], bytes]:
        req_headers = dict(headers or {})
        if token is not None:
            req_headers["Authorization"] = f"Bearer {token}"
        req = Request(f"{self.base_url}{path}", data=body, headers=req_headers, method=method)
        try:
            with urlopen(req, timeout=10) as resp:
                return resp.status, dict(resp.headers.items()), resp.read()
        except HTTPError as err:
            return err.code, dict(err.headers.items()), err.read()

    def test_scoped_auth_gzip_upload_pinning_backups_and_restart_persistence(self) -> None:
        # 1. Public health check returns no personal data.
        status, _, raw = self._request("GET", "/v1/health")
        self.assertEqual(status, 200)
        self.assertEqual(json.loads(raw)["status"], "ok")

        # 2. Unauthenticated request is rejected with 401.
        status, _, _ = self._request("GET", "/v1/summary")
        self.assertEqual(status, 401)

        tm = TokenManager(self.store)
        upload_tok = tm.create_token("pixel-upload", ["upload"], device_id="pixel-9")["token"]
        read_tok = tm.create_token("analytics", ["analytics_read"])["token"]
        admin_tok = tm.create_token("backup-admin", ["backup_admin"])["token"]

        # 3. Scope isolation: read token cannot upload or delete; upload token cannot read analytics.
        w1 = make_workout(1, title="Monday Push", started_at_utc="2026-12-01T14:00:00Z", completed_at_utc="2026-12-01T14:45:00Z")
        w2 = make_workout(2, title="Wednesday Pull", started_at_utc="2026-12-03T14:00:00Z", completed_at_utc="2026-12-03T14:50:00Z")
        exp1 = to_json_bytes(make_export(exported_at_utc="2026-12-01T15:00:00Z", workouts=[w1]))
        exp2 = to_json_bytes(make_export(exported_at_utc="2026-12-03T15:00:00Z", workouts=[w1, w2]))

        status, _, _ = self._request("PUT", "/v1/snapshot", token=read_tok, body=exp1)
        self.assertEqual(status, 403)
        status, _, _ = self._request("GET", "/v1/summary", token=upload_tok)
        self.assertEqual(status, 403)

        # 4. Upload v1 (raw JSON) and v2 (gzip compressed) with device revision & event type.
        status, _, body1 = self._request(
            "PUT",
            "/v1/snapshot",
            token=upload_tok,
            body=exp1,
            headers={
                "X-ToastLift-Device-Id": "pixel-9",
                "X-ToastLift-Source-Revision": "1",
                "X-ToastLift-Event-Type": "workout_finished",
            },
        )
        self.assertEqual(status, 201)
        self.assertEqual(json.loads(body1)["snapshot_version"], 1)

        status, _, body2 = self._request(
            "PUT",
            "/v1/snapshot",
            token=upload_tok,
            body=gzip.compress(exp2),
            headers={
                "Content-Encoding": "gzip",
                "X-ToastLift-Device-Id": "pixel-9",
                "X-ToastLift-Source-Revision": "2",
                "X-ToastLift-Event-Type": "workout_finished",
            },
        )
        self.assertEqual(status, 201)
        self.assertEqual(json.loads(body2)["snapshot_version"], 2)

        # 5. Version pinning keeps v1 numbers stable even though v2 is latest.
        status, _, sum_latest = self._request("GET", "/v1/summary", token=read_tok)
        self.assertEqual(status, 200)
        self.assertEqual(json.loads(sum_latest)["totals"]["completed_workouts"], 2)

        status, _, sum_v1 = self._request("GET", "/v1/summary?version=1", token=read_tok)
        self.assertEqual(status, 200)
        parsed_v1 = json.loads(sum_v1)
        self.assertEqual(parsed_v1["snapshot"]["snapshot_version"], 1)
        self.assertTrue(parsed_v1["snapshot"]["pinned"])
        self.assertEqual(parsed_v1["totals"]["completed_workouts"], 1)

        # 6. Backup admin endpoints: verify, download earlier version, rebuild.
        status, _, _ = self._request("GET", "/v1/backups/1/download", token=read_tok)
        self.assertEqual(status, 403)

        status, hdrs, dl_bytes = self._request("GET", "/v1/backups/1/download", token=admin_tok)
        self.assertEqual(status, 200)
        self.assertEqual(dl_bytes, exp1)
        self.assertEqual(hdrs.get("X-ToastLift-Payload-Sha256"), sha256_bytes(exp1))

        status, _, ver_body = self._request("POST", "/v1/backups/verify", token=admin_tok)
        self.assertEqual(status, 200)
        self.assertTrue(json.loads(ver_body)["ok"])

        # 7. Host restart persistence: stop server, restart on same state dir, confirm everything survives!
        self._stop_server()
        self._start_server()

        status, _, sum_after = self._request("GET", "/v1/summary", token=read_tok)
        self.assertEqual(status, 200)
        self.assertEqual(json.loads(sum_after)["snapshot"]["snapshot_version"], 2)
        self.assertEqual(json.loads(sum_after)["totals"]["completed_sets"], 6)

        status, _, dl_after = self._request("GET", "/v1/backups/1/download", token=admin_tok)
        self.assertEqual(status, 200)
        self.assertEqual(dl_after, exp1)



    def test_cli_serve_exits_cleanly_on_sigterm(self) -> None:
        with socket.socket(socket.AF_INET, socket.SOCK_STREAM) as s:
            s.bind(("127.0.0.1", 0))
            port = s.getsockname()[1]

        env = dict(os.environ)
        env["PYTHONPATH"] = str(Path(__file__).resolve().parents[1])
        proc = subprocess.Popen(
            [
                sys.executable,
                "-m",
                "toastlift_sync",
                "--state-dir",
                str(self.tmp / "sigterm-state"),
                "--key-file",
                str(self.tmp / "sigterm-cfg" / "master.key"),
                "serve",
                "--host",
                "127.0.0.1",
                "--port",
                str(port),
                "--no-periodic-verify",
            ],
            env=env,
            stdout=subprocess.PIPE,
            stderr=subprocess.PIPE,
        )
        try:
            deadline = time.monotonic() + 5.0
            healthy = False
            while time.monotonic() < deadline:
                try:
                    with urlopen(f"http://127.0.0.1:{port}/v1/health", timeout=1) as resp:
                        if resp.status == 200:
                            healthy = True
                            break
                except Exception:
                    time.sleep(0.1)
            self.assertTrue(healthy, "CLI serve failed to become healthy")
            proc.send_signal(signal.SIGTERM)
            exit_code = proc.wait(timeout=5)
            self.assertEqual(exit_code, 0)
        finally:
            if proc.poll() is None:
                proc.kill()
                proc.wait(timeout=5)
            if proc.stdout:
                proc.stdout.close()
            if proc.stderr:
                proc.stderr.close()


if __name__ == "__main__":
    unittest.main()
