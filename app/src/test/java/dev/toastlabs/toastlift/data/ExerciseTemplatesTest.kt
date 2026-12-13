package dev.toastlabs.toastlift.data

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class ExerciseTemplatesTest {

    // ── Acceptance 1: Sibling splits, day divergence, Gym/Home example, rotation ──

    @Test
    fun siblingDaysMatchRealSplitSequencesAndHideSingleDayAndAdaptive() {
        assertEquals(
            listOf("upper_body", "upper_body_2"),
            siblingDaysForScope("Upper/Lower", "upper_body"),
        )
        assertEquals(
            listOf("lower_body", "lower_body_2"),
            siblingDaysForScope("Upper/Lower", "lower_body"),
        )
        assertEquals(
            listOf("full_body"),
            siblingDaysForScope("Upper/Lower", "full_body"),
        )
        assertEquals(
            listOf(FORMULA_A_UPPER_PUSH_STRENGTH_FOCUS_KEY, FORMULA_A_UPPER_PUSH_HIGH_REPS_FOCUS_KEY),
            siblingDaysForScope(FORMULA_A_SPLIT_PROGRAM_NAME, "push_day"),
        )
        assertEquals(
            listOf(FORMULA_A_UPPER_PULL_STRENGTH_FOCUS_KEY, FORMULA_A_UPPER_PULL_HIGH_REPS_FOCUS_KEY),
            siblingDaysForScope(FORMULA_A_SPLIT_PROGRAM_NAME, "pull_day"),
        )
        assertEquals(
            listOf(FORMULA_B_GLUTES_HAMSTRINGS_STRENGTH_FOCUS_KEY, FORMULA_B_GLUTES_HAMSTRINGS_HIGH_REPS_FOCUS_KEY),
            siblingDaysForScope(FORMULA_B_SPLIT_PROGRAM_NAME, FORMULA_B_GLUTES_HAMSTRINGS_DAY_FOCUS_KEY),
        )
        assertEquals(
            listOf(FORMULA_B_UPPER_CHEST_HIGH_REPS_FOCUS_KEY, FORMULA_B_UPPER_CHEST_STRENGTH_FOCUS_KEY),
            siblingDaysForScope(FORMULA_B_SPLIT_PROGRAM_NAME, FORMULA_B_UPPER_CHEST_DAY_FOCUS_KEY),
        )
        assertTrue(siblingDaysForScope("Adaptive", "full_body").isEmpty())
        assertEquals(listOf("push_day"), siblingDaysForScope("Push Pull Legs", "push_day"))
    }

    @Test
    fun gymUpperPushDivergenceLeavesHeavyAndHomeIntactAndOneTimeSelectionDoesNotOverwriteAssignment() {
        val gymScope = TemplateScope(4, 1, "push_day")
        val homeScope = gymScope.copy(location = 2)
        assertNotEquals(gymScope.key, homeScope.key)
        assertNotEquals(gymScope.key, gymScope.copy(focus = "pull_day").key)

        val (homeShelf, homeMain) = TemplateShelf().save(TemplateDraft("Main", listOf(10L, 11L), focus = FORMULA_A_UPPER_PUSH_STRENGTH_FOCUS_KEY))
        val (gym1, gymMain) = TemplateShelf().save(TemplateDraft("Main", listOf(1L, 2L, 3L), focus = FORMULA_A_UPPER_PUSH_STRENGTH_FOCUS_KEY))

        val siblings = siblingDaysForScope(FORMULA_A_SPLIT_PROGRAM_NAME, "push_day")
        assertEquals(siblings, gym1.affectedDays(gymMain.id, siblings))

        // Duplicate Main as Volume and assign to High Reps on confirmation.
        val (gym2, volume) = gym1.save(
            TemplateDraft(
                name = "Volume",
                ids = listOf(1L, 2L, 4L),
                focus = FORMULA_A_UPPER_PUSH_HIGH_REPS_FOCUS_KEY,
                assignToDay = FORMULA_A_UPPER_PUSH_HIGH_REPS_FOCUS_KEY,
            ),
        )
        assertEquals(1, volume.revision)
        assertNotEquals(gymMain.id, volume.id)
        assertEquals(gymMain, gym2.resolve(FORMULA_A_UPPER_PUSH_STRENGTH_FOCUS_KEY))
        assertEquals(volume, gym2.resolve(FORMULA_A_UPPER_PUSH_HIGH_REPS_FOCUS_KEY))
        assertEquals(listOf(FORMULA_A_UPPER_PUSH_STRENGTH_FOCUS_KEY), gym2.affectedDays(gymMain.id, siblings))
        assertEquals(listOf(FORMULA_A_UPPER_PUSH_HIGH_REPS_FOCUS_KEY), gym2.affectedDays(volume.id, siblings))

        // Choosing Main once on High Reps leaves Volume assigned next time.
        assertEquals(gymMain, gym2.resolve(FORMULA_A_UPPER_PUSH_HIGH_REPS_FOCUS_KEY, oneSessionSelectionId = gymMain.id))
        assertEquals(volume, gym2.resolve(FORMULA_A_UPPER_PUSH_HIGH_REPS_FOCUS_KEY, oneSessionSelectionId = null))

        // Changing shared default leaves explicit day assignment intact.
        val (gym3, alt) = gym2.save(TemplateDraft("Alt", listOf(5L, 6L), focus = FORMULA_A_UPPER_PUSH_STRENGTH_FOCUS_KEY))
        val gym4 = gym3.makeDefault(alt.id)
        assertEquals(alt, gym4.sharedDefault)
        assertEquals(alt, gym4.resolve(FORMULA_A_UPPER_PUSH_STRENGTH_FOCUS_KEY))
        assertEquals(volume, gym4.resolve(FORMULA_A_UPPER_PUSH_HIGH_REPS_FOCUS_KEY))

        // Returning High Reps to shared default removes only the assignment and keeps Volume available.
        val gym5 = gym4.clearDayAssignment(FORMULA_A_UPPER_PUSH_HIGH_REPS_FOCUS_KEY)
        assertEquals(alt, gym5.resolve(FORMULA_A_UPPER_PUSH_HIGH_REPS_FOCUS_KEY))
        assertTrue(gym5.lists.any { it.id == volume.id })

        // Home remained untouched throughout.
        assertEquals(homeMain, homeShelf.resolve(FORMULA_A_UPPER_PUSH_HIGH_REPS_FOCUS_KEY))
    }

    @Test
    fun upperLowerDay2AdvancesToLowerDay2() {
        val sequence = splitSequenceForName("Upper/Lower")
        val idx = sequence.indexOf("upper_body_2")
        assertTrue(idx >= 0)
        assertEquals("lower_body_2", sequence[(idx + 1) % sequence.size])
    }

    // ── Acceptance 2: Independent drafts, default resolution, orphaned assignment recovery ──

    @Test
    fun independentDraftsSurviveRoundTripAndDoNotHijackSiblingDay() {
        val (s1, main) = TemplateShelf().save(TemplateDraft("Main", listOf(1L, 2L), focus = "upper_body"))
        val (s2, alt) = s1.save(TemplateDraft("Alt", listOf(3L, 4L), focus = "upper_body_2", assignToDay = "upper_body_2"))

        val todayUpper1 = TemplateDraft("Main", listOf(1L, 9L), editing = main.id, today = true, focus = "upper_body", baseRevision = main.revision)
        val editAlt = TemplateDraft("Alt Edited", listOf(3L, 5L), editing = alt.id, today = false, focus = "upper_body_2")
        val newOnUpper2 = TemplateDraft("Fresh", listOf(7L), editing = null, today = false, focus = "upper_body_2")

        val withDrafts = s2
            .putDraft(todayUpper1)
            .putDraft(editAlt)
            .putDraft(newOnUpper2)

        // Simulate kill and reopen via JSON round-trip.
        val restored = TemplateShelf.read(JSONObject(withDrafts.json().toString()))
        assertEquals(withDrafts, restored)

        // Upper Day 1 resolves Main with its own today draft, unaffected by Upper Day 2 drafts.
        val resolvedDay1 = restored.resolve("upper_body")
        assertEquals(main, resolvedDay1)
        assertEquals(todayUpper1, restored.activeDraft("upper_body", resolvedDay1))

        // Upper Day 2 resolves Alt and sees its own new draft; discarding new draft reveals edit draft on Alt.
        val resolvedDay2 = restored.resolve("upper_body_2")
        assertEquals(alt, resolvedDay2)
        assertEquals(newOnUpper2, restored.activeDraft("upper_body_2", resolvedDay2))
        val afterDiscardNew = restored.removeDraft(newOnUpper2)
        assertEquals(editAlt, afterDiscardNew.activeDraft("upper_body_2", resolvedDay2))
        // Upper Day 1 draft is still untouched!
        assertEquals(todayUpper1, afterDiscardNew.activeDraft("upper_body", resolvedDay1))
    }

    @Test
    fun orphanedAssignmentDetectsAndFallsBackSafelyToSharedDefaultUntilRepaired() {
        val (s1, main) = TemplateShelf().save(TemplateDraft("Main", listOf(1L, 2L), focus = "upper_body"))
        val broken = s1.copy(dayAssignments = mapOf("upper_body_2" to "missing-template-id"))
        val roundTripped = TemplateShelf.read(JSONObject(broken.json().toString()))

        assertTrue(roundTripped.isOrphanedAssignment("upper_body_2"))
        assertFalse(roundTripped.isOrphanedAssignment("upper_body"))
        assertEquals(main, roundTripped.resolve("upper_body_2"))

        val repaired = roundTripped.clearDayAssignment("upper_body_2")
        assertFalse(repaired.isOrphanedAssignment("upper_body_2"))
        assertEquals(main, repaired.resolve("upper_body_2"))
    }

    // ── Acceptance 3: Archive, unarchive, revisions, restore, permanent delete ──

    @Test
    fun saveValidationRejectsBlankEmptyDuplicatesAndCaseInsensitiveCollisionsAndSkipsNoOpRevision() {
        val (s1, main) = TemplateShelf().save(TemplateDraft("  Main  ", listOf(3L, 2L), focus = "push_day"), nowUtc = "2026-01-01T10:00:00Z")
        assertEquals("Main", main.name)
        assertEquals(1, main.revision)
        assertEquals(1, main.revisions.size)

        // Reject duplicates, empty, blank, case-insensitive collision.
        assertThrows(IllegalArgumentException::class.java) { s1.save(TemplateDraft("Dupes", listOf(3L, 2L, 3L), focus = "push_day")) }
        assertThrows(IllegalArgumentException::class.java) { s1.save(TemplateDraft("Empty", emptyList(), focus = "push_day")) }
        assertThrows(IllegalArgumentException::class.java) { s1.save(TemplateDraft("   ", listOf(1L), focus = "push_day")) }
        assertThrows(IllegalArgumentException::class.java) { s1.save(TemplateDraft("main", listOf(4L), focus = "push_day")) }

        // Saving identical name and ordered IDs does NOT increment revision.
        val (sNoOp, unchanged) = s1.save(TemplateDraft(" Main ", listOf(3L, 2L), editing = main.id, focus = "push_day"), nowUtc = "2026-01-02T10:00:00Z")
        assertEquals(1, unchanged.revision)
        assertEquals(1, unchanged.revisions.size)
        assertEquals(s1.lists, sNoOp.lists)

        // Changing order DOES increment revision and appends immutable revision.
        val (s2, rev2) = s1.save(TemplateDraft("Main", listOf(2L, 3L), editing = main.id, focus = "push_day"), nowUtc = "2026-01-03T10:00:00Z")
        assertEquals(2, rev2.revision)
        assertEquals(2, rev2.revisions.size)
        assertEquals(listOf(3L, 2L), rev2.revisions[0].ids)
        assertEquals(listOf(2L, 3L), rev2.revisions[1].ids)
        assertEquals(main.id, rev2.id)
        assertEquals(1, s2.lists.size)
    }

    @Test
    fun archiveUnarchiveCollisionAndRevisionRestorePreserveHistoryAndNeverRewindCounter() {
        val (s1, main) = TemplateShelf().save(TemplateDraft("Main", listOf(1L, 2L, 3L), focus = "upper_body"), nowUtc = "2026-01-01T10:00:00Z")
        val snapshotRev1 = TemplateSessionSnapshot(
            id = main.id,
            revision = main.revision,
            name = main.name,
            ids = main.ids,
            scope = "1/1/upper_body",
            focus = "upper_body",
            startedIds = main.ids,
            loadUnit = "imperial",
        ).json()
        val (s2, mainRev2) = s1.save(TemplateDraft("Main Pro", listOf(1L, 3L, 4L), editing = main.id, focus = "upper_body"), nowUtc = "2026-01-02T10:00:00Z")
        val (s3, alt) = s2.save(TemplateDraft("Alt", listOf(5L, 6L), focus = "upper_body_2", assignToDay = "upper_body_2"), nowUtc = "2026-01-03T10:00:00Z")

        // Archiving shared default requires choosing replacement when others remain.
        assertThrows(IllegalArgumentException::class.java) { s3.archive(mainRev2.id, replacementSharedDefaultId = null) }
        val sArchivedDefault = s3.archive(mainRev2.id, replacementSharedDefaultId = alt.id, nowUtc = "2026-01-04T10:00:00Z")
        assertEquals(listOf(alt), sArchivedDefault.lists)
        assertEquals(1, sArchivedDefault.archived.size)
        // Archiving does NOT increment revision.
        assertEquals(2, sArchivedDefault.archived.single().revision)

        // Create a new active list colliding with the archived template's name.
        val (sCollision, _) = sArchivedDefault.save(TemplateDraft("Main Pro", listOf(9L), focus = "upper_body"), nowUtc = "2026-01-05T10:00:00Z")
        assertThrows(IllegalArgumentException::class.java) { sCollision.unarchive(mainRev2.id) }

        // Resolve collision explicitly on unarchive -> restores same ID and history without replacing shared default.
        val (sUnarchived, restored) = sCollision.unarchive(mainRev2.id, newName = "Main Classic", nowUtc = "2026-01-06T10:00:00Z")
        assertEquals(main.id, restored.id)
        assertEquals(3, restored.revision) // Renamed on unarchive -> rev 3
        assertEquals(3, restored.revisions.size)
        assertEquals(alt, sUnarchived.sharedDefault) // Did not hijack shared default

        // Archive ALL lists, then unarchive one into empty scope -> becomes shared default, prior overrides stay cleared.
        val sOne = s3.archive(alt.id, nowUtc = "2026-01-04T10:00:00Z")
        assertFalse(sOne.dayAssignments.containsKey("upper_body_2"))
        val sEmpty = sOne.archive(mainRev2.id, nowUtc = "2026-01-04T11:00:00Z")
        assertTrue(sEmpty.lists.isEmpty())
        val (sBack, altBack) = sEmpty.unarchive(alt.id, nowUtc = "2026-01-05T10:00:00Z")
        assertEquals(alt.id, altBack.id)
        assertEquals(1, altBack.revision) // Same name -> no revision increment
        assertEquals(altBack, sBack.sharedDefault)
        assertFalse(sBack.dayAssignments.containsKey("upper_body_2"))

        // Diff & restore revision 1 on restored template (currently rev 3 -> becomes rev 4, never rewinds!).
        val diff = computeTemplateDiff(restored.name, restored.ids, main.name, main.ids)
        assertTrue(diff.nameChanged)
        assertEquals(listOf(2L), diff.addedIds)
        assertEquals(listOf(4L), diff.removedIds)
        val (sRolledForward, rev4) = sUnarchived.restoreRevision(restored.id, revisionNumber = 1, nowUtc = "2026-01-07T10:00:00Z")
        assertEquals(4, rev4.revision)
        assertEquals("Main", rev4.name)
        assertEquals(listOf(1L, 2L, 3L), rev4.ids)
        assertEquals(4, rev4.revisions.size)
        // Historical session snapshot untouched.
        assertEquals(1, TemplateSessionSnapshot.read(snapshotRev1).revision)
        assertEquals(listOf(1L, 2L, 3L), TemplateSessionSnapshot.read(snapshotRev1).ids)

        // Permanent delete blocks when pending draft exists.
        val withDraft = sRolledForward.putDraft(TemplateDraft("Main", listOf(1L, 2L), editing = rev4.id, today = true, focus = "upper_body"))
        assertThrows(IllegalArgumentException::class.java) { withDraft.delete(rev4.id) }
        val deleted = sRolledForward.delete(rev4.id)
        assertTrue(deleted.lists.none { it.id == rev4.id })
        assertEquals(1, TemplateSessionSnapshot.read(snapshotRev1).revision)
    }

    // ── Acceptance 4: Explicit save of temporary changes, stale/archived/deleted, no leakage ──

    @Test
    fun saveChangesToTemplateValidatesStaleArchivedDeletedUnavailableAndPreservesDefaults() {
        val (s1, main) = TemplateShelf().save(TemplateDraft("Main", listOf(1L, 2L, 3L), focus = "upper_body"), nowUtc = "2026-01-01T10:00:00Z")
        val (s2, alt) = s1.save(TemplateDraft("Alt", listOf(7L, 8L), focus = "upper_body_2", assignToDay = "upper_body_2"), nowUtc = "2026-01-01T11:00:00Z")
        val withTodayDraft = s2.putDraft(
            TemplateDraft("Main", listOf(1L, 99L, 3L), editing = main.id, today = true, focus = "upper_body", baseRevision = 1),
        )

        // Fresh check with unavailable ID 99 preserved.
        val freshCheck = withTodayDraft.inspectSaveBack(
            sourceId = main.id,
            baseRevision = 1,
            candidateIds = listOf(1L, 99L, 3L),
            fallbackBeforeIds = main.ids,
            fallbackName = main.name,
            siblingDays = listOf("upper_body", "upper_body_2"),
            unavailableIds = listOf(99L),
        )
        assertEquals(TemplateSaveSourceStatus.FRESH, freshCheck.status)
        assertEquals(listOf(99L), freshCheck.unavailableIds)
        assertEquals(listOf(99L), freshCheck.diff.addedIds)
        assertEquals(listOf(2L), freshCheck.diff.removedIds)
        assertEquals(listOf("upper_body"), freshCheck.affectedDays)

        // Update template consumes ONLY today's draft, keeps defaults/assignments, appends rev 2.
        val (updatedShelf, updatedMain) = withTodayDraft.updateFromChanges(
            sourceId = main.id,
            baseRevision = 1,
            candidateIds = listOf(1L, 99L, 3L),
            consumeTodayDraftFocus = "upper_body",
            nowUtc = "2026-01-02T10:00:00Z",
        )
        assertEquals(2, updatedMain.revision)
        assertEquals(listOf(1L, 99L, 3L), updatedMain.ids)
        assertNull(updatedShelf.todayDrafts["upper_body"])
        assertEquals(alt.id, updatedShelf.dayAssignments["upper_body_2"])
        // Single-save idempotency: repeating update with identical IDs does not increment revision.
        val (_, repeatMain) = updatedShelf.updateFromChanges(
            sourceId = main.id,
            baseRevision = 2,
            candidateIds = listOf(1L, 99L, 3L),
            nowUtc = "2026-01-02T10:01:00Z",
        )
        assertEquals(2, repeatMain.revision)

        // Stale revision rejected without allowStale=true, accepted with allowStale=true.
        val staleCheck = updatedShelf.inspectSaveBack(
            sourceId = main.id,
            baseRevision = 1, // stale! current is 2
            candidateIds = listOf(1L, 4L, 3L),
            fallbackBeforeIds = main.ids,
            fallbackName = main.name,
            siblingDays = listOf("upper_body", "upper_body_2"),
        )
        assertEquals(TemplateSaveSourceStatus.STALE, staleCheck.status)
        assertThrows(IllegalStateException::class.java) {
            updatedShelf.updateFromChanges(main.id, baseRevision = 1, candidateIds = listOf(1L, 4L, 3L), allowStale = false)
        }
        val (_, afterStaleReview) = updatedShelf.updateFromChanges(main.id, baseRevision = 1, candidateIds = listOf(1L, 4L, 3L), allowStale = true)
        assertEquals(3, afterStaleReview.revision)

        // Archived source requires allowArchived=true.
        val archivedShelf = updatedShelf.archive(main.id, replacementSharedDefaultId = alt.id)
        val archCheck = archivedShelf.inspectSaveBack(main.id, 2, listOf(1L, 5L), main.ids, main.name, emptyList())
        assertEquals(TemplateSaveSourceStatus.ARCHIVED, archCheck.status)
        assertThrows(IllegalArgumentException::class.java) {
            archivedShelf.updateFromChanges(main.id, 2, listOf(1L, 5L), allowArchived = false)
        }
        val (unarchivedUpdated, restoredMain) = archivedShelf.updateFromChanges(main.id, 2, listOf(1L, 5L), allowArchived = true)
        assertEquals(alt, unarchivedUpdated.sharedDefault) // Did not change shared default implicitly!
        assertEquals(listOf(1L, 5L), restoredMain.ids)

        // Deleted source permits ONLY saveChangesAsNew.
        val deletedShelf = updatedShelf.delete(main.id, replacementSharedDefaultId = alt.id)
        val delCheck = deletedShelf.inspectSaveBack(main.id, 2, listOf(1L, 6L), main.ids, main.name, emptyList())
        assertEquals(TemplateSaveSourceStatus.DELETED, delCheck.status)
        assertThrows(IllegalStateException::class.java) {
            deletedShelf.updateFromChanges(main.id, 2, listOf(1L, 6L), allowStale = true, allowArchived = true)
        }
        val (savedNewShelf, savedNew) = deletedShelf.saveChangesAsNew("Main New", listOf(1L, 6L))
        assertEquals(1, savedNew.revision)
        assertEquals(alt, savedNewShelf.sharedDefault) // Default unchanged!

        // Empty or duplicate candidates rejected.
        assertThrows(IllegalArgumentException::class.java) { deletedShelf.saveChangesAsNew("Bad", emptyList()) }
        assertThrows(IllegalArgumentException::class.java) { deletedShelf.saveChangesAsNew("Bad", listOf(1L, 1L)) }
    }

    // ── Acceptance 5: Last similar session matching & row classification ──

    @Test
    fun lastSimilarSessionSelectsOnlyMatchingHeavyWorkoutAndClassifiesAllRowTypes() {
        val scope = TemplateScope(4, 1, "push_day")
        val heavyDay = FORMULA_A_UPPER_PUSH_STRENGTH_FOCUS_KEY
        val highRepsDay = FORMULA_A_UPPER_PUSH_HIGH_REPS_FOCUS_KEY
        val template = ExerciseTemplate(
            name = "Push Main",
            ids = listOf(1L, 2L, 3L, 4L, 5L),
            id = "tpl-push",
            revision = 3,
            revisions = listOf(
                TemplateRevision(1, "Push Main", listOf(1L, 2L, 3L, 4L, 6L)),
                TemplateRevision(3, "Push Main", listOf(1L, 2L, 3L, 4L, 5L)),
            ),
        )

        val timedUnits = listOf(WorkUnitDefinition("duration_sec", "Duration", "integer", "sec", "45", null, null, null, true, true, true))

        // 1. Newer High Reps workout on same template/scope -> MUST NOT qualify!
        val newerHighReps = ComparableWorkoutCandidate(
            workoutId = 100L,
            origin = "exercise_template",
            locationModeId = 1L,
            focusKey = highRepsDay,
            startedAtUtc = "2026-02-10T10:00:00Z",
            completedAtUtc = "2026-02-10T10:50:00Z",
            snapshot = TemplateSessionSnapshot("tpl-push", 3, "Push Main", listOf(1L, 2L, 3L, 4L, 5L), scope.key, highRepsDay, listOf(1L, 2L, 3L, 4L, 5L), "imperial"),
            exercises = listOf(
                ComparableExerciseRecord(0, 1L, "Bench Press", ExerciseIntensityCategory.HIGH_REPS, false, emptyList(), listOf(ComparableSetRecord(1, 15, 135.0, true))),
            ),
        )
        // 2. Ambiguously linked workout (duplicateStartedAtCount = 2) -> MUST NOT qualify!
        val ambiguousHeavy = ComparableWorkoutCandidate(
            workoutId = 99L,
            origin = "exercise_template",
            locationModeId = 1L,
            focusKey = heavyDay,
            startedAtUtc = "2026-02-09T10:00:00Z",
            completedAtUtc = "2026-02-09T10:50:00Z",
            duplicateStartedAtCount = 2,
            snapshot = TemplateSessionSnapshot("tpl-push", 3, "Push Main", listOf(1L, 2L, 3L, 4L, 5L), scope.key, heavyDay, listOf(1L, 2L, 3L, 4L, 5L), "imperial"),
            exercises = listOf(
                ComparableExerciseRecord(0, 1L, "Bench Press", ExerciseIntensityCategory.HEAVY, false, emptyList(), listOf(ComparableSetRecord(1, 5, 225.0, true))),
            ),
        )
        // 3. Empty completed workout (0 completed sets) -> MUST NOT qualify!
        val emptyHeavy = ComparableWorkoutCandidate(
            workoutId = 98L,
            origin = "exercise_template",
            locationModeId = 1L,
            focusKey = heavyDay,
            startedAtUtc = "2026-02-08T10:00:00Z",
            completedAtUtc = "2026-02-08T10:15:00Z",
            snapshot = TemplateSessionSnapshot("tpl-push", 3, "Push Main", listOf(1L, 2L, 3L, 4L, 5L), scope.key, heavyDay, listOf(1L, 2L, 3L, 4L, 5L), "imperial"),
            exercises = listOf(
                ComparableExerciseRecord(0, 1L, "Bench Press", ExerciseIntensityCategory.HEAVY, false, emptyList(), listOf(ComparableSetRecord(1, 5, 200.0, false))),
            ),
        )
        // 4. Older matching Heavy workout at revision 1:
        //    - id 1: timed exercise completed (45 sec, 50 sec)
        //    - id 2: assisted dip completed (8 reps · 30 lb assistance, 8 reps · 0 lb assistance)
        //    - id 3: skipped (0 completed sets, target must NOT be treated as achieved!)
        //    - id 4: substituted at slot 3 with id 77 (Incline DB Press)
        //    - id 6: performed in rev 1, removed in rev 3 (now replaced by new id 5)
        val olderMatchingHeavy = ComparableWorkoutCandidate(
            workoutId = 90L,
            origin = "exercise_template",
            locationModeId = 1L,
            focusKey = heavyDay,
            startedAtUtc = "2026-02-01T10:00:00Z",
            completedAtUtc = "2026-02-01T10:45:00Z",
            snapshot = TemplateSessionSnapshot(
                id = "tpl-push",
                revision = 1,
                name = "Push Main",
                ids = listOf(1L, 2L, 3L, 4L, 6L),
                scope = scope.key,
                focus = heavyDay,
                startedIds = listOf(1L, 2L, 3L, 77L, 6L),
                loadUnit = "imperial",
            ),
            exercises = listOf(
                ComparableExerciseRecord(0, 1L, "Plank Hold", ExerciseIntensityCategory.HEAVY, false, timedUnits, listOf(
                    ComparableSetRecord(1, null, null, true, mapOf("duration_sec" to "45")),
                    ComparableSetRecord(2, null, null, true, mapOf("duration_sec" to "50")),
                )),
                ComparableExerciseRecord(1, 2L, "Assisted Dip Machine", ExerciseIntensityCategory.HEAVY, true, emptyList(), listOf(
                    ComparableSetRecord(1, 8, 30.0, true),
                    ComparableSetRecord(2, 8, 0.0, true),
                )),
                ComparableExerciseRecord(2, 3L, "Overhead Press", ExerciseIntensityCategory.HEAVY, false, emptyList(), listOf(
                    ComparableSetRecord(1, null, null, false),
                )),
                ComparableExerciseRecord(3, 77L, "Incline Dumbbell Press", ExerciseIntensityCategory.HEAVY, false, emptyList(), listOf(
                    ComparableSetRecord(1, 6, 70.0, true),
                )),
                ComparableExerciseRecord(4, 6L, "Cable Fly", ExerciseIntensityCategory.HEAVY, false, emptyList(), listOf(
                    ComparableSetRecord(1, 10, 35.0, true),
                )),
            ),
        )

        val candidates = listOf(newerHighReps, ambiguousHeavy, emptyHeavy, olderMatchingHeavy)
        val match = findLastSimilarSessionCandidate(candidates, "tpl-push", scope, heavyDay)
        assertNotNull(match)
        assertEquals(90L, match!!.workoutId)

        // Different location or template returns null ("First comparable session").
        assertNull(findLastSimilarSessionCandidate(candidates, "tpl-push", scope.copy(location = 2L), heavyDay))
        assertNull(findLastSimilarSessionCandidate(candidates, "other-tpl", scope, heavyDay))

        val rowsMap = mapOf(
            1L to ExerciseSummary(1L, "Plank Hold", "Easy", "Core", "Abs", "Bodyweight", null, null, false),
            2L to ExerciseSummary(2L, "Assisted Dip Machine", "Easy", "Upper Body", "Chest", "Machine", null, null, false),
            3L to ExerciseSummary(3L, "Overhead Press", "Medium", "Upper Body", "Shoulders", "Barbell", null, null, false),
            4L to ExerciseSummary(4L, "Barbell Bench Press", "Medium", "Upper Body", "Chest", "Barbell", null, null, false),
            5L to ExerciseSummary(5L, "Lateral Raise", "Easy", "Upper Body", "Shoulders", "Dumbbell", null, null, false),
        )
        val comparison = buildLastSimilarSessionComparison(
            candidate = match,
            currentTemplate = template,
            todayIds = template.ids,
            rawDay = heavyDay,
            todayPlan = null,
            todayRows = rowsMap,
            profileUnits = "imperial",
        )
        assertTrue(comparison.isOlderRevision)
        assertEquals(1, comparison.previousRevision)
        assertEquals(3, comparison.currentRevision)

        val byId = comparison.rows.associateBy { it.exerciseId }
        assertEquals(ComparisonRowStatus.MATCHED, byId[1L]!!.status)
        assertEquals(listOf("45 sec", "50 sec"), byId[1L]!!.previousActualSets)

        assertEquals(ComparisonRowStatus.MATCHED, byId[2L]!!.status)
        assertEquals(listOf("8 reps · 30 lb assistance", "8 reps · 0 lb assistance"), byId[2L]!!.previousActualSets)

        assertEquals(ComparisonRowStatus.SKIPPED, byId[3L]!!.status)
        assertTrue(byId[3L]!!.previousActualSets.isEmpty())

        assertEquals(ComparisonRowStatus.SUBSTITUTED, byId[4L]!!.status)
        assertEquals("Incline Dumbbell Press", byId[4L]!!.substitutedWithName)
        assertEquals(listOf("6 reps @ 70 lb"), byId[4L]!!.previousActualSets)

        assertEquals(ComparisonRowStatus.NEW, byId[5L]!!.status)

        assertEquals(1, comparison.removedRows.size)
        assertEquals(6L, comparison.removedRows.single().exerciseId)
        assertEquals(ComparisonRowStatus.REMOVED, comparison.removedRows.single().status)
        assertEquals(listOf("10 reps @ 35 lb"), comparison.removedRows.single().previousActualSets)
    }

    @Test
    fun unknownLoadUnitNeverAssumesProfileUnitsAndUnknownPairingShowsAdditionsAndOmissions() {
        val set = ComparableSetRecord(1, 8, 135.0, true)
        val formattedUnknown = formatComparableSet(set, isAssisted = false, workUnits = emptyList(), loadUnit = null)
        assertFalse(formattedUnknown.contains("lb"))
        assertFalse(formattedUnknown.contains("kg"))
        assertEquals("8 reps @ 135", formattedUnknown)

        // Unknown pairing: snapshot had 3 exercises, performed had 4 -> do not invent a substitution!
        val scope = TemplateScope(1, 1, "upper_body")
        val template = ExerciseTemplate("Upper", listOf(1L, 2L, 3L), id = "u1", revision = 1)
        val candidate = ComparableWorkoutCandidate(
            workoutId = 50L,
            origin = "exercise_template",
            locationModeId = 1L,
            focusKey = "upper_body",
            startedAtUtc = "2026-01-10T10:00:00Z",
            completedAtUtc = "2026-01-10T10:40:00Z",
            snapshot = TemplateSessionSnapshot("u1", 1, "Upper", listOf(1L, 2L, 3L), scope.key, "upper_body", listOf(1L, 8L, 9L, 3L), null),
            exercises = listOf(
                ComparableExerciseRecord(0, 1L, "Row", ExerciseIntensityCategory.STANDARD, false, emptyList(), listOf(ComparableSetRecord(1, 10, 100.0, true))),
                ComparableExerciseRecord(1, 8L, "Extra A", ExerciseIntensityCategory.STANDARD, false, emptyList(), listOf(ComparableSetRecord(1, 10, 50.0, true))),
                ComparableExerciseRecord(2, 9L, "Extra B", ExerciseIntensityCategory.STANDARD, false, emptyList(), listOf(ComparableSetRecord(1, 10, 50.0, true))),
                ComparableExerciseRecord(3, 3L, "Press", ExerciseIntensityCategory.STANDARD, false, emptyList(), listOf(ComparableSetRecord(1, 10, 80.0, true))),
            ),
        )
        val comp = buildLastSimilarSessionComparison(candidate, template, listOf(1L, 2L, 3L), "upper_body", null, emptyMap(), "metric")
        assertNull(comp.loadUnit)
        assertEquals(ComparisonRowStatus.SKIPPED, comp.rows.first { it.exerciseId == 2L }.status)
        assertEquals(listOf(8L, 9L), comp.removedRows.map { it.exerciseId })
    }

    // ── Acceptance 6: v9 migration & trustworthy snapshot revision seeding ──

    @Test
    fun v9LegacyDraftAndRevisionSeedingMigrateSafelyWithExplicitGapsAndUnknownDates() {
        val v9ShelfJson = JSONObject()
            .put("lists", JSONArray().put(
                JSONObject()
                    .put("id", "legacy-1")
                    .put("revision", 4)
                    .put("name", "Main v4")
                    .put("ids", JSONArray(listOf(1L, 4L))),
            ))
            .put("draft", JSONObject()
                .put("name", "Main v4")
                .put("ids", JSONArray(listOf(1L, 5L)))
                .put("editing", "legacy-1")
                .put("today", true)
                .put("focus", "upper_body_2"),
            )

        val migrated = TemplateShelf.read(v9ShelfJson)
        assertEquals(1, migrated.todayDrafts.size)
        assertEquals(listOf(1L, 5L), migrated.todayDrafts["upper_body_2"]?.ids)
        assertTrue(migrated.editDrafts.isEmpty())
        assertTrue(migrated.newDrafts.isEmpty())

        val legacyItem = migrated.lists.single()
        assertEquals(1, legacyItem.revisions.size)
        assertNull(legacyItem.revisions.single().savedAtUtc)

        // Seed from trustworthy snapshots: rev 2 agrees, rev 3 has conflicting payloads (excluded!), other scope excluded!
        val observations = listOf(
            TrustworthySessionObservation(
                startedAtUtc = "2026-01-05T10:00:00Z",
                snapshot = TemplateSessionSnapshot("legacy-1", 2, "Main v2", listOf(1L, 2L), "1/1/upper_body", "upper_body", listOf(1L, 2L)),
            ),
            TrustworthySessionObservation(
                startedAtUtc = "2026-01-06T10:00:00Z",
                snapshot = TemplateSessionSnapshot("legacy-1", 3, "Main v3A", listOf(1L, 3L), "1/1/upper_body", "upper_body", listOf(1L, 3L)),
            ),
            TrustworthySessionObservation(
                startedAtUtc = "2026-01-07T10:00:00Z",
                snapshot = TemplateSessionSnapshot("legacy-1", 3, "Main v3B", listOf(1L, 9L), "1/1/upper_body", "upper_body", listOf(1L, 9L)),
            ),
            TrustworthySessionObservation(
                startedAtUtc = "2026-01-01T10:00:00Z",
                snapshot = TemplateSessionSnapshot("legacy-1", 1, "Wrong Scope", listOf(1L), "1/2/upper_body", "upper_body", listOf(1L)),
            ),
        )
        val seeded = seedTemplateRevisionsFromSnapshots(legacyItem, "1/1/upper_body", observations)
        val history = seeded.revisionHistory()
        assertEquals(listOf(4, 3, 2, 1), history.map { it.revisionNumber })
        assertNotNull(history[0].entry) // rev 4 current
        assertNull(history[0].entry!!.savedAtUtc)
        assertNull(history[1].entry) // rev 3 conflict -> unavailable gap
        assertNotNull(history[2].entry) // rev 2 seeded
        assertNull(history[2].entry!!.savedAtUtc) // never invent edit date!
        assertEquals("2026-01-05T10:00:00Z", history[2].entry!!.observedAtUtc)
        assertNull(history[3].entry) // rev 1 wrong scope -> unavailable gap
    }

    @Test
    fun coverageRespectsWorkoutFocus() {
        val press = ExerciseSummary(1L, "Press", "Easy", "Upper Body", "Chest", "Cable", null, null, false)
        val upper = templateCoverage("upper_body", listOf(press))
        assertTrue(upper.any { it.contains("row or pulldown") })
        assertFalse(templateCoverage("push_day", listOf(press)).any { it.contains("row or pulldown") })
        assertTrue(templateCoverage("full_body", listOf(press)).any { it.contains("lower-body") })
        assertTrue(templateCoverage("full_body", emptyList()).isEmpty())
    }
}
