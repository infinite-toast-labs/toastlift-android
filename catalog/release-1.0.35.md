# ToastLift 1.0.35

- Added a Push / Pull / Legs vs. By Muscle view toggle on the Weekly Muscle Targets screen while keeping the existing Push/Pull/Legs view intact.
- By Muscle mode tracks each individual muscle group as a collective data point (unifying all three deltoid heads under Shoulders and lats/upper back/traps under Back without push/pull double-counting) against the literature hypertrophy target of 10–20 weighted sets per week (10-set high-efficiency baseline, diminishing returns above 20; direct = 1 set, synergist = 0.5 sets).
- Individual muscles are ordered by typical anatomical muscle mass descending within Upper Body (Back, Shoulders, Triceps, Chest, Biceps, Forearms) and Lower Body (Quadriceps, Glutes, Adductors, Hamstrings, Calves, Abductors), with a 0→20 progress bar and 10-set baseline tick, direct/synergist breakdown, and tap-to-filter Library links.

Device testing on the dedicated Zstore emulator (`emulator-5580`) was skipped because that emulator was offline; verified with full unit tests (`testDebugUnitTest`, `testZstoreUnitTest`) and lint (`lintDebug`, `lintZstore`).
