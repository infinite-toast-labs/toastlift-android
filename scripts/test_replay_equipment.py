"""Run both production equipment queries on a throwaway copy of the bundled catalog."""
import sqlite3
import unittest
from pathlib import Path

from replay_input import candidate_sql

DATA = Path("app/src/main/java/dev/toastlabs/toastlift/data")


class EquipmentSelectionTest(unittest.TestCase):
    def test_all_equipment_slots_must_be_available(self):
        database = sqlite3.connect(":memory:")
        self.addCleanup(database.close)
        with sqlite3.connect("file:functional_fitness_workout_generator.sqlite?mode=ro", uri=True) as seed:
            seed.backup(database)
        database.execute("CREATE TABLE exercise_preferences (exercise_id, is_favorite, preference_score_delta, is_hidden, is_banned)")
        eid = database.execute("SELECT exercise_id FROM exercises WHERE primary_equipment='Dumbbell' "
                               "AND secondary_equipment='Bench (Flat)' LIMIT 1").fetchone()[0]
        database.execute("DELETE FROM exercise_equipment WHERE exercise_id=?", (eid,))
        database.execute("INSERT INTO exercise_equipment VALUES (?, 2, 'secondary', 'Cable', 1)", (eid,))
        for name, method in (("GeneratorRepository", "queryCandidateExercises"), ("ProgramEngine", "queryCandidatesForFocus")):
            with self.subTest(name=name):
                body = (DATA / f"{name}.kt").read_text().split("private fun " + method + "(", 1)[1]
                prefix = "templateIds.orEmpty().map { it.toString() } + " if name == "GeneratorRepository" else ""
                self.assertIn("(" + prefix + "availableEquipment.toList() + availableEquipment + availableEquipment).toTypedArray()", body)
                sql = body.split("return db.rawQuery(", 1)[1].split('"""')[1]
                sql = candidate_sql(sql).replace("$bodyRegionFilter", f"e.exercise_id={eid}").replace("$focusFilter", "")
                available = ["Dumbbell", "Bench (Flat)", "Cable"]
                for missing in [None] + available:
                    items = [item for item in available if item != missing]
                    query = sql.replace("$placeholders", ",".join("?" * len(items)))
                    rows = database.execute(query, items * 3).fetchall()
                    self.assertEqual(1 if missing is None else 0, len(rows))
