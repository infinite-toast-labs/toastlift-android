# Exercise Templates

In the Zstore or debug build, open **Generate → Template**. Choose the workout with **Swap**, then add exercises or copy a workout from history. A generated workout also has **Use these exercises as a template**. Each copy starts with exercise IDs in order and gets a fresh prescription.

**Profile → Developer Settings → Prefer Templates** selects the resolved default list for the current location, split and scheduled day. The app falls back to generation when there is no active list. An unresolved equipment or movement conflict leaves the list visible for review. An orphaned day assignment surfaces a repair action with the shared default available. The initial preference is Generated.

## Terminology

| Term | Definition |
| --- | --- |
| **Split Program** | Overarching training structure (e.g., Upper/Lower, 6-Day PPL Intensity). |
| **Workout Type** | Individual workout category within a split program (e.g., Upper Body, Push). |
| **Exercise Template** | Named, reusable, user-defined ordered list of exercises (without fixed sets, reps, or loads). |
| **Default Template** | Primary exercise template resolved for a workout type within a split program and location. |
| **Exercise Prescription** | Dynamically calculated sets, reps, load, and rest for an exercise. |
| **Generated Mode** | Engine selects both the exercises and their prescriptions. |
| **Template Mode** | User defines the exercises; the engine dynamically calculates their prescriptions. |

## Which changes last?

- **Edit today's workout** lets you replace, reorder, skip or add exercises for this session. Start consumes that day's draft. Changes made during the active workout also stay local to that session.
- **Edit or rename template** changes future sessions after you save. When a template is shared across sibling days (for example Heavy and High Reps, or Upper Day 1 and Day 2), the editor lists which days will change. Saving appends an immutable revision only when the name or ordered exercise list changes.
- **Day settings** (shown in the template overflow menu on multi-day scopes; hidden on Adaptive and single-day scopes) lets a single scheduled day use a separate active template or duplicate the current list into an independent template, or return to the shared default without deleting the list.
- **Switch or manage templates** keeps **Use today** (one-session selection), **Set shared default** (leaves explicit day assignments intact), **Set default for this day**, **Archive**, **Archived** (with **Unarchive**), **Revision history** (with diff-confirmed **Restore** that appends a new revision), and permanent **Delete** distinct.
- **Save changes to template** (in the overflow menu of **Edit today's workout** and completed template workout details) presents a before/after diff, affected days, unavailable-exercise guidance, and explicit source verification (fresh, stale, archived, or deleted) with **Update template**, **Save as new**, and **Cancel**. No loads, reps, rest, timestamps, or set counts are written to the template.
- **Last similar session** (collapsed by default in template preview) compares today's targets against actual completed sets from the newest matching completed workout for the exact template ID, split, location, and raw scheduled day without regenerating prescriptions. It labels older revisions, native time/distance units, assistance, new, skipped, removed, and unambiguously substituted movements, and never assumes older workouts without recorded load units used today's profile units.
- **Muscle coverage & tips** is collapsed in the editor. It counts primary targets and offers suggestions for the current list. It does not assess your entire week.

The separate legacy Saved Templates feature keeps its existing behavior. The Exercise Templates feature flag is enabled for debug and Zstore and disabled in the Play configuration. Turning it off preserves the saved lists.

## Progress

Open **View progress** in the template menu or **Progress** in management, including Archived. The menu starts on the current day. Management starts on the last completed day for the list. Switch to **All days** to count every use of a shared list. Exercise charts always separate exact days and recorded intensities. A list with no remaining saved copy appears under its last recorded name as Deleted. Its recorded order is historical.

- All time includes every linked completed workout with a logged set. Four and twelve weeks include this partial Monday-based week in your current time zone. Active weeks start at first use or the filter boundary, whichever is later. They do not imply a prescribed frequency.
- Completion counts distinct logged saved exercises against each session’s original list length. Exact sessions require the same set of IDs regardless of order. Temporary exercises are separate. A missing or ambiguous link never counts. A missing saved order excludes that workout from list matching.
- The chart runs from oldest to newest observation. Tap a dated result for the workout. Since adoption includes only saved appearances across all revisions, even with a narrower period selected. A rename keeps the same history. Restoring a removed movement brings back its own series.
- A loaded result uses the highest working-set estimated one-rep max, with actual reps and no assumed reps in reserve. Assistance uses the least counterweight at the highest shared rep count. Unloaded reps, loaded sets, time and distance have separate series. Loads stay in their recorded units. An unknown unit cannot support a load change.
- Compare templates uses a common period across all days. Overlap refers to the current lists or last recorded orders. A direct comparison requires matching movement, location, day, intensity, equipment and measurement, plus two sessions on each side. Equipment comes from the exercise catalog. A difference does not establish cause.
- Split coverage uses the active location and split, even when browsing another list. Each scheduled occurrence contributes once, with its day assignment ahead of the shared default. Logged sets come only from workouts linked to that split and location. There is no reliable split ID on unrelated workouts. Secondary targets are shown separately. Unresolved days or unknown mappings prevent movement-gap suggestions. Adaptive has only logged coverage.

Progress is calculated on demand on the device from the existing schema-v10 backup data. There is no separate analytics store to sync or clear.

## Verification

Run `make verify-templates` for debug and Zstore unit tests, local Robolectric database and Compose checks, lint and compilation of device tests. The Android backup round-trip test requires the permitted Zstore emulator (`emulator-5580`) to execute.

1. Test intensity splits (Formula A and Formula B), Upper/Lower Day 2, Adaptive, and independent Home/Gym defaults. Verify completing Upper Day 2 advances to Lower Day 2 and abandoning leaves rotation unchanged.
2. Switch modes, swap days, and reopen during editing. Verify independent drafts (today keyed by raw day, durable edits keyed by template ID, new drafts keyed by creating day), default resolution order, and safe recovery for orphaned assignments.
3. Archive the shared default and the last active list, unarchive with collision resolution, restore an earlier revision, and permanently delete. Verify historical session snapshots remain unchanged.
4. Make temporary changes in Edit today's workout or a completed template workout, save explicitly, and verify stale revision, archived/deleted source handling, unavailable ID preservation, and no prescription leakage.
5. Compare a Heavy session against a newer High Reps session and an older matching Heavy session. Verify only the older Heavy qualifies and check timed, assisted, skipped, new, removed, and substituted rows.
6. Export a full schema-v10 backup, restore on an isolated database, verify custom exercise IDs, independent drafts, archived lists, assignments, revisions, snapshots with load units, preference, v9/v8 backward compatibility, and delete-all.

Session snapshots use the workout start timestamp to associate a template ID, revision, saved order, starting order, scope, raw scheduled day, and starting load unit with the workout. Logged set timestamps can establish first logged exercise when unambiguous. Neither list order nor a timestamp proves physical execution order.

## Native ADB Template API (Zstore & Debug only)

Zstore and debug builds expose a zero-battery, on-demand `ContentProvider` (`content://<applicationId>.template_api`) via Android Binder IPC (`adb shell content call`). There is no background service, socket listener, or polling loop, and callers other than `adb shell` (UID 2000), root, or the app itself are rejected with `SecurityException`. Play release builds do not declare the provider.

Supported methods: `ping`, `list_scopes`, `search_exercises`, `list_templates`, `upsert_template`, `set_default`, `archive_template`, and `delete_template`. Use `scripts/toastlift-template-api.py` to invoke it cleanly with Base64-encoded JSON over wireless ADB or Tailscale. See [ADB_TEMPLATE_API.md](ADB_TEMPLATE_API.md) for full method reference, security details, and CLI examples.
