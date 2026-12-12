import unittest
from collections import defaultdict
from datetime import date, timedelta

from replay_report import instant, matched_reps, observations, paired, summarize


def workout(day, weight, rx, lane="HEAVY"):
    return dict(started_at_utc=f"2026-01-{day:02}T10:00:00Z", completed_at_utc=f"2026-01-{day:02}T11:00:00Z",
                focus_key="lower_strength", origin_type="generated",
                exercises=[dict(sort_order=0, exercise_id=91, intensity_category=lane, last_set_reps_in_reserve=2,
                                sets=[dict(is_completed=True, actual_reps=6, target_reps='4-8', set_number=1, weight_value=weight,
                                           recommended_weight_value=rx, recommendation_confidence=.92,
                                           recommendation_source="GENERATED_PLAN")])])


class ReplayTest(unittest.TestCase):
    def test_followup_uses_prior_only(self):
        data = dict(personal_data=dict(completed_workouts=[
            workout(5, 200, 200), workout(3, 105, 110), workout(2, 75, 80, "HIGH_REPS"), workout(1, 100, 90)
        ]))
        forecasts = [defaultdict(list, {(91, "HEAVY"): [v]}) for v in (90, 105, 140)]
        result = observations(data, [], instant("2026-01-02T12:00:00Z"), instant("2026-01-05T00:00:00Z"), forecasts)
        self.assertEqual(1, result["ppl"]["n"])
        self.assertEqual(5, result["ppl"]["prior_mae"])
        self.assertEqual(0, result["simulation_vs_followup"]["rx_mae"])
        self.assertNotIn("interval95", result["ppl"])

    def test_no_prior_or_cross_lane_leakage(self):
        data = dict(personal_data=dict(completed_workouts=[workout(2, 75, 80, "HIGH_REPS"), workout(1, 100, 90)]))
        self.assertEqual(0, observations(data, [])["all_sources"]["n"])
        self.assertEqual(0, observations(data, [91])["counts"]["logged_exercises"])

    def test_outcome_requires_same_load(self):
        workouts = [workout(1, 100, 90), workout(3, 105, 105)]
        data = dict(personal_data=dict(completed_workouts=workouts))
        cutoff, end = instant("2026-01-02T12:00:00Z"), instant("2026-01-05T00:00:00Z")
        self.assertEqual(0, matched_reps(data, [], cutoff, end)["matched_lanes"])
        workouts.append(workout(4, 100, 100))
        workouts[-1]["exercises"][0]["sets"][0]["actual_reps"] = 8
        self.assertEqual(2, matched_reps(data, [], cutoff, end)["median_rep_change"])

    def test_clustered_error_direction(self):
        rows = [(date(2026, 1, 1) + timedelta(weeks=i//3), 105, 100, 105) for i in range(36)]
        self.assertEqual([-5, -5], paired(rows)["interval95"])

    def test_rotation_and_noop_set(self):
        trace = []
        for i, focus in enumerate(("lower_strength", "upper_pull_high_reps", "upper_push_strength",
                                   "lower_high_reps", "upper_pull_strength")):
            trace.append(dict(day=i+1, focus=focus, lane="HIGH_REPS" if i % 2 else "HEAVY", minutes=48,
                              date=f"2026-01-{[5, 6, 7, 9, 10][i]:02}",
                              exercises=[dict(id=91, name="row", muscle="Back", equipment="Machine", anchored=True,
                                              strategy="ADD_SET", target=8, actual=[8, 8], load=50,
                                              source="GENERATED_PLAN", range="6-10")]))
        self.assertEqual(3, summarize(trace, 1, 4, 75)["counts"]["no_extra_set"])
        for session, load in zip(trace, (5, 10, 0, 15, 5)):
            session["exercises"][0].update(assisted=True, load=load, strategy="REDUCE_ASSISTANCE")
        counts = summarize(trace, 1, 4, 75)["counts"]
        self.assertEqual(3, counts["assistance_changes"])
        self.assertEqual(2, counts["wrong_assistance"])
        self.assertEqual(0, counts["loaded_repeat"])
        trace[1]["lane"] = "HEAVY"
        with self.assertRaises(ValueError):
            summarize(trace, 1, 4, 75)
