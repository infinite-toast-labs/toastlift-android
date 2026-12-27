"""Tests for queryable training history and ToastLift progress rules."""

from __future__ import annotations

from datetime import date
from pathlib import Path
import shutil
import tempfile
import unittest

from tests.fixtures import make_custom_exercise, make_export, make_workout, to_json_bytes
from toastlift_sync.analytics import TrainingQueryService, estimated_one_rep_max
from toastlift_sync.config import SyncHostConfig
from toastlift_sync.store import SyncStore


class AnalyticsTests(unittest.TestCase):
    def setUp(self) -> None:
        self.tmp = Path(tempfile.mkdtemp(prefix="toastlift-analytics-test-"))
        cfg = SyncHostConfig(
            state_dir=self.tmp / "state",
            key_file=self.tmp / "config" / "master.key",
            mirror_dir=None,
            catalog_db_path=None,
        )
        self.store = SyncStore(cfg)
        self.queries = TrainingQueryService(self.store)

    def tearDown(self) -> None:
        shutil.rmtree(self.tmp, ignore_errors=True)

    def test_weekly_summary_gap_weeks_partial_week_and_previous_period(self) -> None:
        # 2 workouts in current 4-week window (with a zero-activity gap week between them)
        # and 1 workout in the previous 4-week period.
        w_prev = make_workout(
            1,
            title="Prev Period Push",
            started_at_utc="2026-11-10T14:00:00Z",
            completed_at_utc="2026-11-10T14:40:00Z",
            actual_duration_seconds=2400,
        )
        w_cur1 = make_workout(
            2,
            title="Week 1 Push",
            started_at_utc="2026-11-25T14:00:00Z",
            completed_at_utc="2026-11-25T14:50:00Z",
            actual_duration_seconds=3000,
        )
        w_cur2 = make_workout(
            3,
            title="Current Week Push",
            started_at_utc="2026-12-15T14:00:00Z",
            completed_at_utc="2026-12-15T14:55:00Z",
            actual_duration_seconds=3300,
        )
        exp = make_export(
            exported_at_utc="2026-12-16T12:00:00Z",
            workouts=[w_prev, w_cur1, w_cur2],
        )
        self.store.ingest_bytes(to_json_bytes(exp))

        # Anchor today on Wed 2026-12-16 -> 4 Monday-based weeks starting 2026-11-23.
        summary = self.queries.get_summary(weeks=4, tz_name="UTC", anchor_today=date(2026, 12, 16))
        self.assertEqual(summary["totals"]["completed_workouts"], 2)
        self.assertEqual(summary["totals"]["completed_sets"], 6)
        self.assertTrue(summary["period"]["current_week_partial"])
        self.assertEqual(summary["previous_period"]["totals"]["completed_workouts"], 1)
        self.assertEqual(summary["previous_period"]["delta"]["completed_workouts"], 1)

        weeks = summary["weekly_breakdown"]
        self.assertEqual(len(weeks), 4)
        self.assertEqual([w["completed_workouts"] for w in weeks], [1, 0, 0, 1])
        self.assertFalse(weeks[0]["is_partial"])
        self.assertTrue(weeks[-1]["is_partial"])

    def test_progress_rules_e1rm_assistance_bodyweight_work_units_and_session_detail(self) -> None:
        custom_exercises = [
            make_custom_exercise(900001, name="Incline Dumbbell Press", primary_equipment="Dumbbell"),
            make_custom_exercise(900002, name="Assisted Dip Machine", primary_equipment="Machine"),
            make_custom_exercise(900003, name="Pull Up", primary_equipment="Pull Up Bar"),
            make_custom_exercise(
                900004,
                name="Plank Hold",
                primary_equipment="Bodyweight",
                work_units=[{"key": "hold_sec", "label": "Hold", "unit_label": "sec", "value_type": "duration", "is_primary": True}],
            ),
        ]

        w1 = make_workout(
            1,
            started_at_utc="2026-12-01T14:00:00Z",
            completed_at_utc="2026-12-01T14:50:00Z",
            exercises=[
                {
                    "performed_exercise_id": 11,
                    "sort_order": 0,
                    "exercise_id": 900001,
                    "exercise_name": "Incline Dumbbell Press",
                    "last_set_reps_in_reserve": 2,
                    "last_set_rpe": 8.0,
                    "intensity_category": "HEAVY",
                    "sets": [
                        {"set_number": 1, "target_reps": "6-8", "actual_reps": 15, "weight_value": 40.0, "is_completed": True},  # warmup filtered out (< 80% of 60)
                        {"set_number": 2, "target_reps": "6-8", "actual_reps": 8, "weight_value": 60.0, "set_rir": 0, "is_completed": True},
                    ],
                },
                {
                    "performed_exercise_id": 12,
                    "sort_order": 1,
                    "exercise_id": 900002,
                    "exercise_name": "Assisted Dip Machine",
                    "intensity_category": "STANDARD",
                    "sets": [
                        {"set_number": 1, "target_reps": "8-10", "actual_reps": 10, "weight_value": 50.0, "is_completed": True},
                        {"set_number": 2, "target_reps": "8-10", "actual_reps": 8, "weight_value": 40.0, "is_completed": True},
                    ],
                },
                {
                    "performed_exercise_id": 13,
                    "sort_order": 2,
                    "exercise_id": 900003,
                    "exercise_name": "Pull Up",
                    "intensity_category": "STANDARD",
                    "sets": [
                        {"set_number": 1, "target_reps": "AMRAP", "actual_reps": 9, "weight_value": None, "is_completed": True},
                    ],
                },
                {
                    "performed_exercise_id": 14,
                    "sort_order": 3,
                    "exercise_id": 900004,
                    "exercise_name": "Plank Hold",
                    "intensity_category": "STANDARD",
                    "sets": [
                        {"set_number": 1, "target_reps": "60s", "actual_reps": None, "weight_value": None, "is_completed": True, "work_unit_values_json": '{"hold_sec": "45"}'},
                        {"set_number": 2, "target_reps": "60s", "actual_reps": None, "weight_value": None, "is_completed": True, "work_unit_values_json": '{"hold_sec": "50"}'},
                    ],
                },
            ],
        )
        w2 = make_workout(
            2,
            started_at_utc="2026-12-08T14:00:00Z",
            completed_at_utc="2026-12-08T14:50:00Z",
            exercises=[
                {
                    "performed_exercise_id": 21,
                    "sort_order": 0,
                    "exercise_id": 900001,
                    "exercise_name": "Incline Dumbbell Press",
                    "last_set_reps_in_reserve": 1,
                    "last_set_rpe": 9.0,
                    "intensity_category": "HEAVY",
                    "sets": [
                        {"set_number": 1, "target_reps": "6-8", "actual_reps": 8, "weight_value": 65.0, "is_completed": True},
                    ],
                },
                {
                    "performed_exercise_id": 22,
                    "sort_order": 1,
                    "exercise_id": 900002,
                    "exercise_name": "Assisted Dip Machine",
                    "intensity_category": "STANDARD",
                    "sets": [
                        {"set_number": 1, "target_reps": "8-10", "actual_reps": 10, "weight_value": 40.0, "is_completed": True},
                    ],
                },
                {
                    "performed_exercise_id": 23,
                    "sort_order": 2,
                    "exercise_id": 900003,
                    "exercise_name": "Pull Up",
                    "intensity_category": "STANDARD",
                    "sets": [
                        {"set_number": 1, "target_reps": "AMRAP", "actual_reps": 12, "weight_value": None, "is_completed": True},
                    ],
                },
                {
                    "performed_exercise_id": 24,
                    "sort_order": 3,
                    "exercise_id": 900004,
                    "exercise_name": "Plank Hold",
                    "intensity_category": "STANDARD",
                    "sets": [
                        {"set_number": 1, "target_reps": "60s", "actual_reps": None, "weight_value": None, "is_completed": True, "work_unit_values_json": '{"hold_sec": "60"}'},
                        {"set_number": 2, "target_reps": "60s", "actual_reps": None, "weight_value": None, "is_completed": True, "work_unit_values_json": '{"hold_sec": "60"}'},
                    ],
                },
            ],
        )

        exp = make_export(
            exported_at_utc="2026-12-08T15:00:00Z",
            custom_exercises=custom_exercises,
            workouts=[w1, w2],
        )
        self.store.ingest_bytes(to_json_bytes(exp))

        # 1. Loaded exercise -> estimated_max (warmup filtered out, lb unit preserved)
        t_press = self.queries.get_exercise_trends(900001)
        self.assertEqual(len(t_press["series"]), 1)
        s_press = t_press["series"][0]
        self.assertEqual(s_press["key"]["measure"], "estimated_max")
        self.assertEqual(s_press["key"]["unit"], "lb")
        self.assertAlmostEqual(s_press["points"][0]["value"], round(estimated_one_rep_max(60.0, 8), 2))
        self.assertAlmostEqual(s_press["points"][1]["value"], round(estimated_one_rep_max(65.0, 8), 2))
        self.assertGreater(s_press["delta"]["difference"], 0)

        # 2. Assisted dip machine -> assistance measure, common_reps=10, counterweight dropped from 50 -> 40 (-10 lb)
        t_dip = self.queries.get_exercise_trends(900002)
        s_dip = t_dip["series"][0]
        self.assertEqual(s_dip["key"]["measure"], "assistance")
        self.assertEqual(s_dip["common_reps"], 10)
        self.assertEqual(s_dip["delta"]["difference"], -10.0)

        # 3. Bodyweight pull-ups -> reps measure (9 -> 12)
        t_pull = self.queries.get_exercise_trends(900003)
        s_pull = t_pull["series"][0]
        self.assertEqual(s_pull["key"]["measure"], "reps")
        self.assertEqual(s_pull["delta"]["difference"], 3.0)

        # 4. Work unit duration -> additive sum per session (95s -> 120s)
        t_plank = self.queries.get_exercise_trends(900004)
        s_plank = t_plank["series"][0]
        self.assertEqual(s_plank["key"]["measure"], "work")
        self.assertEqual(s_plank["key"]["unit"], "sec")
        self.assertEqual(s_plank["points"][0]["value"], 95.0)
        self.assertEqual(s_plank["points"][1]["value"], 120.0)

        # 5. Session detail includes template snapshot and full set details.
        detail = self.queries.get_session_detail(1)
        self.assertEqual(detail["session"]["template_snapshot"]["template_id"], "tpl-push-main")
        self.assertEqual(detail["session"]["template_snapshot"]["revision"], 2)
        self.assertEqual(len(detail["session"]["exercises"]), 4)
        self.assertEqual(detail["session"]["exercises"][0]["last_set_rpe"], 8.0)
        sets = detail["session"]["exercises"][0]["sets"]
        self.assertIsNone(sets[0]["set_rir"])
        self.assertEqual(sets[1]["set_rir"], 0)


if __name__ == "__main__":
    unittest.main()
