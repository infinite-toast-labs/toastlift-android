# Exercise Templates

In the Zstore or debug build, open **Generate → Template**. Choose the workout with **Swap**, then add exercises or copy a workout from history. A generated workout also has **Use these exercises as a template**. Each copy starts with exercise IDs in order and gets a fresh prescription.

**Profile → Developer Settings → Prefer Templates** selects the first saved list for the current location, split and workout type. The app falls back to generation when there is no list. An unresolved equipment or movement conflict leaves the list visible for review. The initial preference is Generated.

## Which changes last?

- **Edit today's workout** lets you replace, reorder, skip or add exercises for this session. Start consumes those edits. Changes made during the active workout also stay local to that session.
- **Edit or rename template** changes future sessions after you save. Heavy and High Reps share a list. Upper/Lower days 1 and 2 share their corresponding list. The original scheduled day controls intensity and rotation.
- **Switch or manage templates → Use** selects a list for this workout. **Set default** changes which list appears first. Each location has independent lists and defaults.
- **Muscle coverage & tips** is collapsed in the editor. It counts primary targets and offers suggestions for the current list. It does not assess your entire week.

The separate legacy Saved Templates feature keeps its existing behavior. The Exercise Templates feature flag is enabled for debug and Zstore and disabled in the Play configuration. Turning it off preserves the saved lists.

## Verification

Run `make verify-templates` for debug and Zstore unit tests, lint and compilation of device tests. The Android backup round-trip test requires a device to execute.

1. Save different Main lists at Home and Gym. Switch location twice and confirm both defaults and equipment checks.
2. Create an alternative, use it once, and check that the next session returns to Main. Make it default and repeat.
3. Compare Heavy and High Reps for one push list. Confirm exercise order, different targets, and rotation from the exact completed day.
4. Leave a draft, reopen the app, switch modes, and switch back. Confirm the draft survives. Undo a temporary replacement and confirm the saved list is unchanged.
5. Check that an over-budget list offers the complete workout, and that an unavailable exercise requires an explicit choice. Compare the preview against the starting targets and resume the active session.
6. Export a full backup, restore on an isolated test database and check the defaults, revision metadata, custom exercises and any draft. Version 9 backups require a reader that supports version 9.

Session snapshots use the workout start timestamp to associate a template ID, revision, saved order, starting order and raw scheduled day with the workout. Logged set timestamps can establish first logged exercise when unambiguous. Neither list order nor a timestamp proves physical execution order.
