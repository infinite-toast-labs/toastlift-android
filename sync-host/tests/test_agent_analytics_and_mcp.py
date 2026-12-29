"""Tests for AgentAnalyticsService, /v1/agent/* endpoints, and stdio MCP server."""

from __future__ import annotations

import io
import json
from pathlib import Path
import tempfile
import threading
import time
import unittest

from toastlift_sync.auth import TokenManager
from toastlift_sync.config import SyncHostConfig
from toastlift_sync.mcp_server import LoopbackAnalyticsClient, ToastLiftMcpServer
from toastlift_sync.server import ToastLiftSyncServer
from toastlift_sync.store import SyncStore

from tests.fixtures import make_export, make_workout


def _assisted_exercise(wid: int, assistance: float, reps: int, ts: str) -> dict:
    return {
        "performed_exercise_id": wid * 10 + 2,
        "sort_order": 1,
        "exercise_id": 900002,
        "exercise_name": "Assisted Pull-Up Machine",
        "last_set_reps_in_reserve": 1,
        "last_set_rpe": 9.0,
        "intensity_category": "STANDARD",
        "sets": [
            {
                "performed_set_id": wid * 100 + 21,
                "set_number": 1,
                "target_reps": "6-8",
                "recommended_reps": 6,
                "recommended_weight_value": assistance,
                "actual_reps": reps,
                "weight_value": assistance,
                "is_completed": True,
                "completed_at_utc": ts,
                "set_rir": 1,
            }
        ],
    }


class AgentAnalyticsAndMcpTest(unittest.TestCase):
    def setUp(self) -> None:
        self.tmp = tempfile.TemporaryDirectory()
        root = Path(self.tmp.name)
        self.cfg = SyncHostConfig(
            state_dir=root / "state",
            key_file=root / "config" / "master.key",
        )
        self.store = SyncStore(self.cfg)
        self.tokens = TokenManager(self.store)
        self.read_tok = self.tokens.create_token("mcp-reader", ["analytics_read"])["token"]
        self.token_file = self.cfg.tokens_dir / "analytics.token"
        self.token_file.parent.mkdir(parents=True, exist_ok=True)
        self.token_file.write_text(self.read_tok + "\n", encoding="utf-8")

        custom_exercises = [
            {
                "exercise_id": 900001,
                "name": "Incline Dumbbell Press",
                "target_muscle_group": "Chest",
                "body_region": "Upper Body",
                "primary_equipment": "Dumbbell",
            },
            {
                "exercise_id": 900002,
                "name": "Assisted Pull-Up Machine",
                "target_muscle_group": "Back",
                "body_region": "Upper Body",
                "primary_equipment": "Machine",
            },
        ]

        # Build 3 historical workouts (flat Incline DB Press -> plateau; Assisted Pull-Up jumps 85 -> 140)
        workouts = []
        for idx, (day, assist) in enumerate([("2026-12-01", 90.0), ("2026-12-10", 85.0), ("2026-12-20", 140.0)], start=1):
            w = make_workout(
                idx,
                title=f"Upper Session #{idx}",
                focus_key="upper_strength",
                started_at_utc=f"{day}T14:00:00Z",
                completed_at_utc=f"{day}T14:50:00Z",
            )
            w["exercises"].append(_assisted_exercise(idx, assist, 6, f"{day}T14:35:00Z"))
            workouts.append(w)

        export = make_export(
            workouts=workouts,
            custom_exercises=custom_exercises,
            exported_at_utc="2026-12-20T14:55:00Z",
        )
        self.store.ingest_bytes(
            json.dumps(export).encode(),
            source_device="pixel-9",
            source_revision=1,
            event_type="workout_finished",
        )

        # Start a real loopback HTTP server for end-to-end MCP testing
        self.srv = ToastLiftSyncServer(("127.0.0.1", 0), self.store)
        self.port = self.srv.server_address[1]
        self.thread = threading.Thread(target=self.srv.serve_forever, daemon=True)
        self.thread.start()

        self.client = LoopbackAnalyticsClient("127.0.0.1", self.port, self.token_file, default_tz="America/Chicago")
        self.mcp = ToastLiftMcpServer(self.client.call_tool)

    def tearDown(self) -> None:
        self.srv.shutdown()
        self.srv.server_close()
        self.tmp.cleanup()

    def _call_mcp(self, method: str, params: dict, req_id: int = 1) -> dict:
        resp = self.mcp.handle_message({"jsonrpc": "2.0", "id": req_id, "method": method, "params": params})
        self.assertIsNotNone(resp)
        return resp

    def test_mcp_handshake_and_readonly_tool_list(self) -> None:
        init = self._call_mcp("initialize", {"protocolVersion": "2025-03-26", "clientInfo": {"name": "test"}})
        self.assertEqual(init["result"]["serverInfo"]["name"], "toastlift-analytics")

        listed = self._call_mcp("tools/list", {})
        tools = listed["result"]["tools"]
        names = {t["name"] for t in tools}
        self.assertEqual(
            names,
            {
                "get_workout_context",
                "get_live_workout",
                "get_exercise_progress",
                "get_training_summary",
                "get_muscle_volume",
                "compare_workouts",
                "query_training_data",
                "get_sync_status",
            },
        )
        for t in tools:
            self.assertTrue(t["annotations"]["readOnlyHint"])
            self.assertFalse(t["annotations"]["destructiveHint"])

    def test_all_eight_tools_and_token_latency_budgets(self) -> None:
        # 1. get_workout_context (one-call workout analysis)
        t0 = time.perf_counter()
        res = self._call_mcp("tools/call", {"name": "get_workout_context", "arguments": {"workout": "latest", "detail": "standard"}})
        elapsed_ms = (time.perf_counter() - t0) * 1000.0
        self.assertLess(elapsed_ms, 250.0)
        self.assertFalse(res["result"]["isError"])
        raw_text = res["result"]["content"][0]["text"]
        self.assertNotIn(self.read_tok, raw_text)
        # Rough token proxy: ~4 chars/token; standard context must be well under 2,000 tokens
        self.assertLess(len(raw_text) / 4.0, 2000)
        ctx = json.loads(raw_text)
        self.assertEqual(ctx["session"]["workout_id"], 3)
        self.assertEqual(ctx["session"]["days_since_prev_workout"], 10)
        assisted = next(e for e in ctx["exercises"] if e["exercise_id"] == 900002)
        self.assertEqual(assisted["metric"], "assistance_lower_is_better")
        self.assertIn("assisted_counterweight_lower_is_better", assisted["flags"])
        self.assertIn("large_load_change_check_equipment", assisted["flags"])
        self.assertFalse(assisted["delta_vs_previous"]["improved"])

        # Brief mode should be even smaller (< 600 tokens)
        brief_res = self._call_mcp("tools/call", {"name": "get_workout_context", "arguments": {"workout": "latest", "detail": "brief"}})
        self.assertLess(len(brief_res["result"]["content"][0]["text"]) / 4.0, 600)

        # 2. get_live_workout when inactive
        live_empty = json.loads(
            self._call_mcp("tools/call", {"name": "get_live_workout", "arguments": {}})["result"]["content"][0]["text"]
        )
        self.assertFalse(live_empty["active"])
        self.assertEqual(live_empty["last_completed_workout"]["workout_id"], 3)

        # Upsert live workout -> get_live_workout + get_muscle_volume separation + compare_workouts(live)
        live_payload = {
            "schema_version": 1,
            "session_id": "2026-12-27T15:00:00Z",
            "client_sequence": 1,
            "title": "Live Upper Push",
            "location_mode_id": 1,
            "location_mode_name": "Gym",
            "focus_key": "upper_strength",
            "started_at_utc": "2026-12-27T15:00:00Z",
            "updated_at_utc": "2026-12-27T15:10:00Z",
            "is_paused": False,
            "elapsed_duration_seconds": 600,
            "exercises": [
                {
                    "sort_order": 0,
                    "exercise_id": 900001,
                    "exercise_name": "Incline Dumbbell Press",
                    "target_muscle_group": "Chest",
                    "equipment": "Dumbbell",
                    "sets": [
                        {"set_number": 1, "actual_reps": 8, "weight_value": 65.0, "is_completed": True, "set_rir": 2},
                        {"set_number": 2, "target_reps": "6-8", "is_completed": False},
                    ],
                }
            ],
        }
        self.store.upsert_live_workout(json.dumps(live_payload).encode(), device_id="pixel-9", client_sequence=1)

        live_active = json.loads(
            self._call_mcp("tools/call", {"name": "get_live_workout", "arguments": {"detail": "standard"}})["result"]["content"][0]["text"]
        )
        self.assertTrue(live_active["active"])
        self.assertTrue(live_active["is_provisional"])
        self.assertTrue(live_active["excluded_from_history"])
        self.assertEqual(live_active["exercises"][0]["remaining_sets"], 1)
        self.assertEqual(live_active["exercises"][0]["previous_comparable"]["workout_id"], 3)

        # 3. get_exercise_progress
        prog = json.loads(
            self._call_mcp("tools/call", {"name": "get_exercise_progress", "arguments": {"exercise_name": "assisted pull-up"}})["result"]["content"][0]["text"]
        )
        self.assertEqual(prog["exercise"]["exercise_id"], 900002)
        self.assertEqual(prog["all_time_pr"]["value"], 85.0)  # lowest assistance is PR!

        # 4. get_training_summary
        summ = json.loads(
            self._call_mcp("tools/call", {"name": "get_training_summary", "arguments": {"weeks": 8}})["result"]["content"][0]["text"]
        )
        self.assertEqual(summ["totals"]["workouts"], 3)  # Live workout MUST NOT inflate completed count!

        # 5. get_muscle_volume (completed vs provisional live kept separate)
        vol = json.loads(
            self._call_mcp("tools/call", {"name": "get_muscle_volume", "arguments": {"weeks": 4, "include_live": True}})["result"]["content"][0]["text"]
        )
        self.assertEqual(vol["provisional_live_sets_by_muscle"]["Chest"], 1)

        # 6. compare_workouts (live vs previous_similar)
        cmp = json.loads(
            self._call_mcp("tools/call", {"name": "compare_workouts", "arguments": {"workout_a": "live", "workout_b": "previous_similar"}})["result"]["content"][0]["text"]
        )
        self.assertTrue(cmp["workout_a"]["is_live"])
        self.assertEqual(cmp["workout_b"]["id"], 3)
        self.assertEqual(len(cmp["shared_exercises"]), 1)

        # 7. query_training_data (plateaus mode finds flat Incline DB Press)
        plateaus = json.loads(
            self._call_mcp("tools/call", {"name": "query_training_data", "arguments": {"mode": "plateaus", "weeks": 8}})["result"]["content"][0]["text"]
        )
        plateau_names = [r["name"] for r in plateaus["results"]]
        self.assertIn("Incline Dumbbell Press", plateau_names)

        # 8. get_sync_status
        st = json.loads(
            self._call_mcp("tools/call", {"name": "get_sync_status", "arguments": {}})["result"]["content"][0]["text"]
        )
        self.assertTrue(st["live_workout"]["active"])
        self.assertEqual(st["permanent_history"]["completed_workouts_count"], 3)
        latest_done = st["latest_completed_workout"]
        self.assertIsNotNone(latest_done)
        self.assertEqual(latest_done["workout_id"], 3)
        self.assertEqual(latest_done["title"], "Upper Session #3")
        self.assertRegex(latest_done["date"], r"^\d{4}-\d{2}-\d{2}$")
        self.assertTrue(latest_done["completed_at_utc"])
        self.assertIsInstance(latest_done["minutes_since_completed"], (int, float))
        self.assertGreaterEqual(latest_done["minutes_since_completed"], 0)

    def test_stdio_stream_roundtrip(self) -> None:
        in_buf = io.StringIO(
            json.dumps({"jsonrpc": "2.0", "id": 1, "method": "initialize", "params": {"protocolVersion": "2025-03-26"}}) + "\n"
            + json.dumps({"jsonrpc": "2.0", "method": "notifications/initialized"}) + "\n"
            + json.dumps({"jsonrpc": "2.0", "id": 2, "method": "ping"}) + "\n"
            + json.dumps({"jsonrpc": "2.0", "id": 3, "method": "tools/call", "params": {"name": "get_sync_status", "arguments": {}}}) + "\n"
        )
        out_buf = io.StringIO()
        rc = self.mcp.serve_stdio(stdin=in_buf, stdout=out_buf)
        self.assertEqual(rc, 0)
        lines = [json.loads(line) for line in out_buf.getvalue().splitlines() if line.strip()]
        self.assertEqual([l["id"] for l in lines], [1, 2, 3])
        self.assertFalse(lines[2]["result"]["isError"])


if __name__ == "__main__":
    unittest.main()
