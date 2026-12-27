"""Tests for shared ToastLift export validation."""

from __future__ import annotations

import gzip
import json
import unittest

from tests.fixtures import make_export, to_json_bytes
from toastlift_sync.validation import ValidationError, validate_export_bytes


class ValidationTests(unittest.TestCase):
    def test_accepts_valid_schema_v10_json_and_gzip(self) -> None:
        raw = to_json_bytes(make_export())
        v1 = validate_export_bytes(raw)
        self.assertEqual(v1.schema_version, 10)
        self.assertEqual(v1.completed_workouts_count, 1)
        self.assertEqual(v1.completed_sets_count, 3)
        self.assertFalse(v1.exported_at_ambiguous)

        gz = gzip.compress(raw)
        v2 = validate_export_bytes(gz, content_encoding="gzip")
        self.assertEqual(v2.raw_bytes, raw)
        self.assertEqual(v2.completed_sets_count, 3)

    def test_set_effort_is_optional_and_bounded(self) -> None:
        doc = make_export()
        first = doc["personal_data"]["completed_workouts"][0]["exercises"][0]["sets"][0]
        for rating in (None, 0, 5):
            first["set_rir"] = rating
            validate_export_bytes(to_json_bytes(doc))
        for rating in (True, -1, 6, "0", 2.5):
            first["set_rir"] = rating
            with self.assertRaises(ValidationError):
                validate_export_bytes(to_json_bytes(doc))

    def test_rejects_wrong_app_kind_or_unsupported_schema(self) -> None:
        for mutator in (
            lambda d: d.update({"app": "OtherApp"}),
            lambda d: d.update({"backup_kind": "partial_backup"}),
            lambda d: d.update({"schema_version": 0}),
            lambda d: d.update({"schema_version": 11}),
            lambda d: d.update({"schema_version": True}),
            lambda d: d["personal_data"].update({"profile": None}),
        ):
            doc = make_export()
            mutator(doc)
            with self.assertRaises(ValidationError):
                validate_export_bytes(to_json_bytes(doc))

    def test_rejects_corrupt_json_corrupt_gzip_and_nan(self) -> None:
        with self.assertRaises(ValidationError):
            validate_export_bytes(b"{not-valid-json")
        with self.assertRaises(ValidationError):
            validate_export_bytes(b"\x1f\x8bcorrupt-gzip-bytes", content_encoding="gzip")
        with self.assertRaises(ValidationError):
            validate_export_bytes(b'{"app":"ToastLift","v":NaN}')

    def test_android_confirmed_search_alias_survives_gzip_upload(self) -> None:
        doc = make_export()
        alias = {
            "exercise_id": 1,
            "synonym_name": "Bench",
            "synonym_name_normalized": "bench",
            "synonym_type": "custom",
            "source": "user_confirmed_ai_search",
            "confidence_score": 1.0,
            "created_at_utc": "2026-12-01T12:34:56Z",
        }
        doc["personal_data"]["user_confirmed_exercise_aliases"] = [alias]
        for case in ("exported", "implicit"):
            with self.subTest(case=case):
                if case == "implicit":
                    del alias["source"]
                raw = to_json_bytes(doc)
                parsed = validate_export_bytes(gzip.compress(raw), content_encoding="gzip")
                self.assertEqual(parsed.raw_bytes, raw)

    def test_validates_aliases_and_exercise_template_scopes(self) -> None:
        bad_alias = make_export()
        bad_alias["personal_data"]["user_confirmed_exercise_aliases"] = [
            {
                "exercise_id": 1,
                "synonym_name": "Bench",
                "synonym_name_normalized": "bench",
                "source": "unknown_source",
            }
        ]
        with self.assertRaises(ValidationError):
            validate_export_bytes(to_json_bytes(bad_alias))

        bad_scope = make_export()
        bad_scope["personal_data"]["exercise_templates"]["not-a-valid-scope"] = {"lists": []}
        with self.assertRaises(ValidationError):
            validate_export_bytes(to_json_bytes(bad_scope))

    def test_flags_missing_or_ambiguous_exported_at(self) -> None:
        doc = make_export(exported_at_utc="2026-12-01T15:00:00")  # missing timezone -> ambiguous
        validated = validate_export_bytes(to_json_bytes(doc))
        self.assertTrue(validated.exported_at_ambiguous)
        self.assertIsNone(validated.exported_at_utc)



    def test_parses_nanosecond_java_instant_timestamps(self) -> None:
        doc = make_export(exported_at_utc="2026-12-17T00:08:55.123456789Z")
        validated = validate_export_bytes(to_json_bytes(doc))
        self.assertFalse(validated.exported_at_ambiguous)
        self.assertEqual(validated.exported_at_utc, "2026-12-17T00:08:55.123456Z")
        self.assertIsNotNone(validated.exported_at_epoch_us)


if __name__ == "__main__":
    unittest.main()
