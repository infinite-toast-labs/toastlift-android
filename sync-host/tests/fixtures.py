"""Shared realistic schema-v10 ToastLift export builders for unit and recovery tests."""

from __future__ import annotations

import copy
import json
from typing import Any, Optional


def make_workout(
    workout_id: int,
    *,
    title: str = "Upper Push (Strength)",
    origin_type: str = "exercise_template",
    location_mode_id: int = 1,
    location_mode_key: str = "gym",
    location_mode_name: str = "Gym",
    focus_key: str = "upper_push_strength",
    started_at_utc: str = "2026-12-01T14:00:00Z",
    completed_at_utc: str = "2026-12-01T14:50:00Z",
    actual_duration_seconds: int = 3000,
    exercises: Optional[list[dict[str, Any]]] = None,
) -> dict[str, Any]:
    if exercises is None:
        exercises = [
            {
                "performed_exercise_id": workout_id * 10 + 1,
                "sort_order": 0,
                "exercise_id": 900001,
                "exercise_name": "Incline Dumbbell Press",
                "last_set_reps_in_reserve": 2,
                "last_set_rpe": 8.0,
                "intensity_category": "HEAVY",
                "sets": [
                    {
                        "performed_set_id": workout_id * 100 + 1,
                        "set_number": 1,
                        "target_reps": "6-8",
                        "recommended_reps": 8,
                        "recommended_weight_value": 50.0,
                        "actual_reps": 8,
                        "weight_value": 40.0,  # warmup (< 80% of 60)
                        "is_completed": True,
                        "recommendation_source": "history",
                        "recommendation_confidence": 0.9,
                        "completed_at_utc": completed_at_utc,
                        "work_unit_values_json": None,
                    },
                    {
                        "performed_set_id": workout_id * 100 + 2,
                        "set_number": 2,
                        "target_reps": "6-8",
                        "recommended_reps": 8,
                        "recommended_weight_value": 60.0,
                        "actual_reps": 8,
                        "weight_value": 60.0,
                        "is_completed": True,
                        "recommendation_source": "history",
                        "recommendation_confidence": 0.9,
                        "completed_at_utc": completed_at_utc,
                        "work_unit_values_json": None,
                    },
                    {
                        "performed_set_id": workout_id * 100 + 3,
                        "set_number": 3,
                        "target_reps": "6-8",
                        "recommended_reps": 8,
                        "recommended_weight_value": 60.0,
                        "actual_reps": 7,
                        "weight_value": 60.0,
                        "is_completed": True,
                        "recommendation_source": "history",
                        "recommendation_confidence": 0.9,
                        "completed_at_utc": completed_at_utc,
                        "work_unit_values_json": None,
                    },
                ],
            }
        ]
    return {
        "performed_workout_id": workout_id,
        "title": title,
        "origin_type": origin_type,
        "location_mode_id": location_mode_id,
        "location_mode_key": location_mode_key,
        "location_mode_name": location_mode_name,
        "focus_key": focus_key,
        "started_at_utc": started_at_utc,
        "completed_at_utc": completed_at_utc,
        "actual_duration_seconds": actual_duration_seconds,
        "ab_flags_snapshot_json": None,
        "completion_receipt_snapshot_json": None,
        "abFlags": None,
        "completionReceipt": None,
        "exercises": exercises,
    }


def make_custom_exercise(
    exercise_id: int,
    *,
    name: str,
    primary_equipment: str = "Dumbbell",
    target_muscle_group: str = "Chest",
    body_region: str = "Upper Body",
    work_units: Optional[list[dict[str, Any]]] = None,
) -> dict[str, Any]:
    slug = name.lower().replace(" ", "-")
    return {
        "exercise_id": exercise_id,
        "source_row": exercise_id,
        "slug": slug,
        "name": name,
        "short_demo_label": None,
        "short_demo_url": None,
        "in_depth_label": None,
        "in_depth_url": None,
        "difficulty_level": "Intermediate",
        "target_muscle_group": target_muscle_group,
        "prime_mover_muscle": target_muscle_group,
        "secondary_muscle": None,
        "tertiary_muscle": None,
        "primary_equipment": primary_equipment,
        "primary_item_count": 2,
        "secondary_equipment": None,
        "secondary_item_count": None,
        "posture": "Seated",
        "arm_usage": "Bilateral",
        "arm_pattern": "Alternating",
        "grip": "Neutral",
        "load_position_ending": "Above Chest",
        "leg_pattern": "Seated",
        "foot_elevation": "Flat",
        "combination_type": "Single",
        "movement_pattern_1": "Horizontal Push",
        "movement_pattern_2": None,
        "movement_pattern_3": None,
        "plane_of_motion_1": "Sagittal",
        "plane_of_motion_2": None,
        "plane_of_motion_3": None,
        "body_region": body_region,
        "force_type": "Push",
        "mechanics": "Compound",
        "laterality": "Bilateral",
        "primary_exercise_classification": "Bodybuilding",
        "equipment_slot_count": 1,
        "muscle_slot_count": 1,
        "has_short_demo": False,
        "has_in_depth_explanation": False,
        "is_post_install_llm_generated": True,
        "created_at_utc": "2026-11-01T00:00:00Z",
        "updated_at_utc": "2026-11-01T00:00:00Z",
        "generation_model": "test",
        "generation_prompt_version": "v1",
        "equipment": [{"sequence_no": 1, "equipment_name": primary_equipment, "equipment_role": "primary", "item_count": 2}],
        "movement_patterns": [{"sequence_no": 1, "movement_pattern": "Horizontal Push"}],
        "planes_of_motion": [{"sequence_no": 1, "plane_of_motion": "Sagittal"}],
        "muscles": [{"sequence_no": 1, "muscle_role": "prime_mover", "muscle_name": target_muscle_group}],
        "work_units": work_units or [],
    }


def make_export(
    *,
    exported_at_utc: Optional[str] = "2026-12-01T15:00:00Z",
    schema_version: int = 10,
    units: str = "imperial",
    workouts: Optional[list[dict[str, Any]]] = None,
    custom_exercises: Optional[list[dict[str, Any]]] = None,
    exercise_templates: Optional[dict[str, Any]] = None,
    workout_templates: Optional[list[dict[str, Any]]] = None,
) -> dict[str, Any]:
    if custom_exercises is None:
        custom_exercises = [
            make_custom_exercise(900001, name="Incline Dumbbell Press", primary_equipment="Dumbbell"),
        ]
    if workouts is None:
        workouts = [make_workout(1)]
    if exercise_templates is None:
        et: dict[str, Any] = {
            "settings": {"prefer": True},
            "4/1/push_day": {
                "lists": [
                    {
                        "id": "tpl-push-main",
                        "name": "Push Main",
                        "ids": [900001],
                        "revision": 2,
                        "revisions": [
                            {"revision": 1, "name": "Push Main", "ids": [900001], "savedAtUtc": "2026-11-15T10:00:00Z"},
                            {"revision": 2, "name": "Push Main", "ids": [900001], "savedAtUtc": "2026-12-01T10:00:00Z"},
                        ],
                    }
                ],
                "archived": [],
                "dayAssignments": {"upper_push_strength": "tpl-push-main"},
            },
        }
        for w in workouts:
            if w.get("origin_type") == "exercise_template":
                et[f"session/{w['started_at_utc']}"] = {
                    "id": "tpl-push-main",
                    "revision": 2,
                    "name": "Push Main",
                    "ids": [900001],
                    "scope": "4/1/push_day",
                    "focus": w.get("focus_key") or "upper_push_strength",
                    "startedIds": [900001],
                    "loadUnit": units,
                }
        exercise_templates = et

    personal_data = {
        "profile": {
            "user_id": 1,
            "goal_primary": "Hypertrophy",
            "experience_level": "Intermediate",
            "default_duration_minutes": 45,
            "weekly_frequency_target": 5,
            "preferred_split_program_id": 4,
            "preferred_split_program_name": "6-Day PPL Intensity",
            "units": units,
            "active_location_mode_id": 1,
            "active_location_mode_key": "gym",
            "active_location_mode_name": "Gym",
            "preferred_workout_style": "exercise_templates",
            "theme_preference": "system",
            "smart_picker_body_filter": "all",
            "smart_picker_target_muscle": None,
            "gym_machine_cable_bias_enabled": True,
            "history_workout_ab_flags_visible": False,
            "dev_pick_next_exercise_enabled": False,
            "dev_fruit_exercise_icons_enabled": False,
            "dev_exercise_detail_personal_note_visible": False,
            "dev_exercise_detail_learned_preference_visible": False,
            "dev_rest_timer_sound_disabled": False,
            "training_freshness_threshold_days": 14,
            "training_freshness_min_bucket_exercises": 2,
            "dev_session_set_swipe_complete_enabled": False,
            "dev_in_session_bounties_enabled": False,
            "custom_exercise_ai_model_id": "default",
            "next_focus": "upper_pull_strength",
            "created_at_utc": "2026-11-01T00:00:00Z",
            "updated_at_utc": exported_at_utc or "2026-12-01T15:00:00Z",
        },
        "equipment_inventory": [
            {
                "location_mode_id": 1,
                "location_mode_key": "gym",
                "location_mode_name": "Gym",
                "equipment_name": "Dumbbell",
                "is_available": True,
            }
        ],
        "experiment_assignments": [],
        "earned_bounty_cards": [],
        "exercise_preferences": [],
        "exercise_generated_descriptions": [],
        "exercise_user_video_links": [],
        "user_confirmed_exercise_aliases": [],
        "movement_restrictions": [],
        "custom_exercises": custom_exercises,
        "workout_templates": workout_templates or [],
        "exercise_templates": exercise_templates,
        "workout_feedback_signals": [],
        "completed_workouts": workouts,
        "active_workout": None,
        "abandoned_workout": None,
        "programs": [],
    }

    doc: dict[str, Any] = {
        "app": "ToastLift",
        "schema_version": schema_version,
        "backup_kind": "full_personal_data_backup",
        "exported_at_utc": exported_at_utc,
        "format": "application/json",
        "metadata": {
            "app_version_name": "0.14.0-test",
            "app_version_code": 14000,
            "database_version": 23,
            "system_references": {
                "location_modes": [
                    {"location_mode_id": 1, "name": "gym", "display_name": "Gym", "is_default": True},
                    {"location_mode_id": 2, "name": "home", "display_name": "Home", "is_default": False},
                ],
                "training_split_programs": [
                    {"split_program_id": 4, "name": "6-Day PPL Intensity"}
                ],
            },
        },
        "personal_data": personal_data,
    }
    return copy.deepcopy(doc)


def to_json_bytes(doc: dict[str, Any]) -> bytes:
    return json.dumps(doc, indent=2).encode("utf-8")
