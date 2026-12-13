# Exercise Templates

In the Zstore or debug build, open **Generate → Template**. Choose the workout with **Swap**, then add exercises or copy a workout from history. A generated workout also has **Use these exercises as a template**. Each copy starts with exercise IDs in order and gets a fresh prescription.

**Profile → Developer Settings → Prefer Templates** selects the resolved default list for the current location, split and scheduled day. The app falls back to generation when there is no active list. An unresolved equipment or movement conflict leaves the list visible for review. An orphaned day assignment surfaces a repair action with the shared default available. The initial preference is Generated.

## Which changes last?

- **Edit today's workout** lets you replace, reorder, skip or add exercises for this session. Start consumes that day's draft. Changes made during the active workout also stay local to that session.
- **Edit or rename template** changes future sessions after you save. When a template is shared across sibling days (for example Heavy and High Reps, or Upper Day 1 and Day 2), the editor lists which days will change. Saving appends an immutable revision only when the name or ordered exercise list changes.
- **Day settings** (shown in the template overflow menu on multi-day scopes; hidden on Adaptive and single-day scopes) lets a single scheduled day use a separate active template or duplicate the current list into an independent template, or return to the shared default without deleting the list.
- **Switch or manage templates** keeps **Use today** (one-session selection), **Set shared default** (leaves explicit day assignments intact), **Set default for this day**, **Archive**, **Archived** (with **Unarchive**), **Revision history** (with diff-confirmed **Restore** that appends a new revision), and permanent **Delete** distinct.
- **Save changes to template** (in the overflow menu of **Edit today's workout** and completed template workout details) presents a before/after diff, affected days, unavailable-exercise guidance, and explicit source verification (fresh, stale, archived, or deleted) with **Update template**, **Save as new**, and **Cancel**. No loads, reps, rest, timestamps, or set counts are written to the template.
- **Last similar session** (collapsed by default in template preview) compares today's targets against actual completed sets from the newest matching completed workout for the exact template ID, split, location, and raw scheduled day without regenerating prescriptions. It labels older revisions, native time/distance units, assistance, new, skipped, removed, and unambiguously substituted movements, and never assumes older workouts without recorded load units used today's profile units.
- **Muscle coverage & tips** is collapsed in the editor. It counts primary targets and offers suggestions for the current list. It does not assess your entire week.

The separate legacy Saved Templates feature keeps its existing behavior. The Exercise Templates feature flag is enabled for debug and Zstore and disabled in the Play configuration. Turning it off preserves the saved lists.

## Verification

Run `make verify-templates` for debug and Zstore unit tests, lint and compilation of device tests. The Android backup round-trip test requires the permitted Zstore emulator (`emulator-5580`) to execute.

1. Test intensity splits (Formula A and Formula B), Upper/Lower Day 2, Adaptive, and independent Home/Gym defaults. Verify completing Upper Day 2 advances to Lower Day 2 and abandoning leaves rotation unchanged.
2. Switch modes, swap days, and reopen during editing. Verify independent drafts (today keyed by raw day, durable edits keyed by template ID, new drafts keyed by creating day), default resolution order, and safe recovery for orphaned assignments.
3. Archive the shared default and the last active list, unarchive with collision resolution, restore an earlier revision, and permanently delete. Verify historical session snapshots remain unchanged.
4. Make temporary changes in Edit today's workout or a completed template workout, save explicitly, and verify stale revision, archived/deleted source handling, unavailable ID preservation, and no prescription leakage.
5. Compare a Heavy session against a newer High Reps session and an older matching Heavy session. Verify only the older Heavy qualifies and check timed, assisted, skipped, new, removed, and substituted rows.
6. Export a full schema-v10 backup, restore on an isolated database, verify custom exercise IDs, independent drafts, archived lists, assignments, revisions, snapshots with load units, preference, v9/v8 backward compatibility, and delete-all.

Session snapshots use the workout start timestamp to associate a template ID, revision, saved order, starting order, scope, raw scheduled day, and starting load unit with the workout. Logged set timestamps can establish first logged exercise when unambiguous. Neither list order nor a timestamp proves physical execution order.
