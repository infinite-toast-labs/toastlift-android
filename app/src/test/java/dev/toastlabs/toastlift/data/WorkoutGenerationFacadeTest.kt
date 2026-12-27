package dev.toastlabs.toastlift.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

class WorkoutGenerationFacadeTest {
    private val facade = WorkoutGenerationFacade()
    private val now = Instant.parse("2026-03-17T12:00:00Z")

    @Test
    fun resolveAdaptiveFocusPrefersUndertrainedLowerBody() {
        val profile = profile(splitProgramId = 5)
        val history = listOf(
            historySet(
                exerciseId = 11L,
                completedAtUtc = "2026-03-16T12:00:00Z",
                targetMuscle = "Chest",
                movementPatterns = listOf("Horizontal Push"),
                actualReps = 10,
                weight = 70.0,
            ),
            historySet(
                exerciseId = 12L,
                completedAtUtc = "2026-03-15T12:00:00Z",
                targetMuscle = "Back",
                movementPatterns = listOf("Horizontal Pull"),
                actualReps = 10,
                weight = 65.0,
            ),
        )

        val focus = facade.resolveAdaptiveFocus(
            profile = profile,
            history = history,
            nowUtc = now,
        )

        assertTrue(focus != "full_body")
    }

    @Test
    fun resolveAdaptiveFocusIgnoresFormulaSpecificFocusKeys() {
        val config = GeneratorAlgorithmConfig.default()
        val facade = WorkoutGenerationFacade(
            config.copy(
                focusTargets = linkedMapOf(
                    FORMULA_A_UPPER_PUSH_STRENGTH_FOCUS_KEY to listOf("Chest"),
                    FORMULA_B_UPPER_CHEST_HIGH_REPS_FOCUS_KEY to listOf("Chest"),
                ) + config.focusTargets,
            ),
        )

        val focus = facade.resolveAdaptiveFocus(
            profile = profile(splitProgramId = 5),
            history = emptyList(),
            nowUtc = now,
        )

        assertTrue(focus in ADAPTIVE_NO_PROGRAM_FOCUS_KEYS)
        assertEquals(IntensityPrescriptionIntent.STANDARD, intensityPrescriptionIntentForFocusKey(focus))
    }

    @Test
    fun generateRespectsHardMovementRestrictions() {
        val profile = profile(goal = "Strength", durationMinutes = 45)
        val restrictedPress = candidate(
            id = 1L,
            name = "Barbell Strict Press",
            targetMuscle = "Shoulders",
            equipment = "Barbell",
            classification = "Compound",
            movementPatterns = listOf("Vertical Push"),
        )
        val allowedBench = candidate(
            id = 2L,
            name = "Barbell Bench Press",
            targetMuscle = "Chest",
            equipment = "Barbell",
            classification = "Compound",
            movementPatterns = listOf("Horizontal Push"),
        )
        val allowedTriceps = candidate(
            id = 3L,
            name = "Cable Tricep Pressdown",
            targetMuscle = "Triceps",
            equipment = "Cable",
            classification = "Isolation",
            movementPatterns = listOf("Elbow Extension"),
        )

        val result = facade.generate(
            WorkoutGenerationRequest(
                profile = profile,
                splitProgramName = "Push Pull Legs",
                focus = "push_day",
                locationName = "Gym",
                availableEquipment = setOf("Barbell", "Cable", "Bodyweight"),
                candidates = listOf(restrictedPress, allowedBench, allowedTriceps),
                history = emptyList(),
                restrictions = listOf(
                    GeneratorRestriction(
                        scope = "movement_pattern",
                        value = "Vertical Push",
                        severity = "hard",
                        notes = "Shoulder irritation",
                    ),
                ),
                preferences = emptyMap(),
                previousExerciseIds = emptySet(),
                variationSeed = 7L,
                nowUtc = now,
            ),
        )

        assertFalse(result.exercises.any { it.exerciseId == restrictedPress.id })
        assertTrue(result.exercises.any { it.exerciseId == allowedBench.id })
    }

    @Test
    fun generateRejectsExerciseWhenSecondaryEquipmentIsUnavailable() {
        val profile = profile(goal = "Strength", durationMinutes = 30)
        val mixedEquipmentExercise = candidate(
            id = 21L,
            name = "Alternating Double Kettlebell Bottoms Up Cyclist Thruster",
            targetMuscle = "Quadriceps",
            equipment = "Kettlebell",
            secondaryEquipment = "Slant Board",
            movementPatterns = listOf("Knee Dominant", "Vertical Push"),
        )
        val allowedExercise = candidate(
            id = 22L,
            name = "Goblet Squat",
            targetMuscle = "Quadriceps",
            equipment = "Kettlebell",
            movementPatterns = listOf("Knee Dominant"),
        )

        val result = facade.generate(
            WorkoutGenerationRequest(
                profile = profile,
                splitProgramName = "Full Body",
                focus = "full_body",
                locationName = "Gym",
                availableEquipment = setOf("Kettlebell", "Bodyweight"),
                candidates = listOf(mixedEquipmentExercise, allowedExercise),
                history = emptyList(),
                restrictions = emptyList(),
                preferences = emptyMap(),
                previousExerciseIds = emptySet(),
                variationSeed = 17L,
                nowUtc = now,
            ),
        )

        assertFalse(result.exercises.any { it.exerciseId == mixedEquipmentExercise.id })
        assertTrue(result.exercises.any { it.exerciseId == allowedExercise.id })
    }

    @Test
    fun generateAllowsExerciseWhenAllRequiredEquipmentIsAvailable() {
        val profile = profile(goal = "Strength", durationMinutes = 20)
        val mixedEquipmentExercise = candidate(
            id = 31L,
            name = "Double Kettlebell Cyclist Thruster",
            targetMuscle = "Quadriceps",
            equipment = "Kettlebell",
            secondaryEquipment = "Slant Board",
            movementPatterns = listOf("Knee Dominant", "Vertical Push"),
        )

        val result = facade.generate(
            WorkoutGenerationRequest(
                profile = profile,
                splitProgramName = "Full Body",
                focus = "full_body",
                locationName = "Gym",
                availableEquipment = setOf("Kettlebell", "Slant Board", "Bodyweight"),
                candidates = listOf(mixedEquipmentExercise),
                history = emptyList(),
                restrictions = emptyList(),
                preferences = emptyMap(),
                previousExerciseIds = emptySet(),
                variationSeed = 19L,
                nowUtc = now,
            ),
        )

        assertTrue(result.exercises.any { it.exerciseId == mixedEquipmentExercise.id })
    }

    @Test
    fun generateProgressesSuccessfulLoadedLift() {
        val profile = profile(goal = "Strength", durationMinutes = 45, units = "metric")
        val bench = candidate(
            id = 8L,
            name = "Barbell Bench Press",
            targetMuscle = "Chest",
            equipment = "Barbell",
            classification = "Compound",
            movementPatterns = listOf("Horizontal Push"),
        )

        val result = facade.generate(
            WorkoutGenerationRequest(
                profile = profile,
                splitProgramName = "Full Body",
                focus = "full_body",
                locationName = "Gym",
                availableEquipment = setOf("Barbell", "Bodyweight"),
                candidates = listOf(bench),
                history = listOf(
                    historySet(
                        exerciseId = bench.id,
                        exerciseName = bench.name,
                        completedAtUtc = "2026-03-15T12:00:00Z",
                        targetMuscle = "Chest",
                        movementPatterns = listOf("Horizontal Push"),
                        actualReps = 8,
                        weight = 80.0,
                        targetReps = "6-8",
                        lastSetRir = 3,
                        equipmentClass = "Compound",
                    ),
                    historySet(
                        exerciseId = bench.id,
                        exerciseName = bench.name,
                        completedAtUtc = "2026-03-15T12:00:00Z",
                        targetMuscle = "Chest",
                        movementPatterns = listOf("Horizontal Push"),
                        actualReps = 8,
                        weight = 80.0,
                        targetReps = "6-8",
                        lastSetRir = 3,
                        equipmentClass = "Compound",
                    ),
                ),
                restrictions = emptyList(),
                preferences = emptyMap(),
                previousExerciseIds = emptySet(),
                variationSeed = 11L,
                nowUtc = now,
            ),
        )

        val exercise = result.exercises.single()
        assertEquals("INCREASE_LOAD", exercise.overloadStrategy)
        assertNotNull(exercise.suggestedWeight)
        assertTrue(exercise.suggestedWeight!! > 80.0)
    }

    @Test
    fun generateTrimsToShortTimeBudgetAndReturnsInsights() {
        val profile = profile(goal = "Strength", durationMinutes = 20)
        val candidates = listOf(
            candidate(1L, "Barbell Front Squat", "Quadriceps", "Barbell", movementPatterns = listOf("Knee Dominant")),
            candidate(2L, "Romanian Deadlift", "Hamstrings", "Barbell", movementPatterns = listOf("Hip Hinge")),
            candidate(3L, "Alternating Dumbbell Row", "Back", "Dumbbell", movementPatterns = listOf("Horizontal Pull"), laterality = "Unilateral"),
            candidate(4L, "Dumbbell Bench Press", "Chest", "Dumbbell", movementPatterns = listOf("Horizontal Push")),
            candidate(5L, "Cable Pallof Press", "Abdominals", "Cable", classification = "Isolation", movementPatterns = listOf("Anti-Rotational")),
            candidate(6L, "Farmer Carry", "Forearms", "Dumbbell", classification = "Carry", movementPatterns = listOf("Loaded Carry")),
        )

        val result = facade.generate(
            WorkoutGenerationRequest(
                profile = profile,
                splitProgramName = "Full Body",
                focus = "full_body",
                locationName = "Gym",
                availableEquipment = setOf("Barbell", "Dumbbell", "Cable", "Bodyweight"),
                candidates = candidates,
                history = emptyList(),
                restrictions = emptyList(),
                preferences = emptyMap(),
                previousExerciseIds = emptySet(),
                variationSeed = 3L,
                nowUtc = now,
            ),
        )

        assertTrue(result.estimatedMinutes <= 20)
        assertTrue(result.exercises.size <= 4)
        assertTrue(result.muscleInsights.isNotEmpty())
        assertTrue(result.movementInsights.any { it.label == "Unilateral balance" })
    }

    @Test
    fun generateScalesBeyondSevenExercisesForLongProfileDuration() {
        val result = facade.generate(
            WorkoutGenerationRequest(
                profile = profile(goal = "General Fitness", durationMinutes = 300),
                splitProgramName = "Full Body",
                focus = "full_body",
                locationName = "Gym",
                availableEquipment = setOf("Barbell", "Dumbbell", "Cable", "Machine", "Bodyweight"),
                candidates = longDurationCandidates(),
                history = emptyList(),
                restrictions = emptyList(),
                preferences = emptyMap(),
                previousExerciseIds = emptySet(),
                variationSeed = 5L,
                nowUtc = now,
            ),
        )

        assertTrue(result.exercises.size > 7)
        assertTrue(result.estimatedMinutes > 56)
    }

    @Test
    fun generateUsesProgramTimeBudgetWhenSelectingExerciseCount() {
        val result = facade.generate(
            WorkoutGenerationRequest(
                profile = profile(goal = "General Fitness", durationMinutes = 30),
                splitProgramName = "Full Body",
                focus = "full_body",
                locationName = "Gym",
                availableEquipment = setOf("Barbell", "Dumbbell", "Cable", "Machine", "Bodyweight"),
                candidates = longDurationCandidates(),
                history = emptyList(),
                restrictions = emptyList(),
                preferences = emptyMap(),
                previousExerciseIds = emptySet(),
                variationSeed = 7L,
                nowUtc = now,
                programContext = ProgramSessionContext(
                    forcedExerciseIds = emptyList(),
                    volumeTarget = 24,
                    loadMultiplier = 1.0,
                    elasticityMode = false,
                    timeBudgetMinutes = 120,
                ),
            ),
        )

        assertTrue(result.exercises.size > 4)
        assertTrue(result.estimatedMinutes > 30)
    }

    @Test
    fun generateAppliesHeavyAndHighRepIntentWithoutChangingNeutralSplitDefaults() {
        val profile = profile(goal = "General Fitness", durationMinutes = 30, units = "metric")
        val bench = candidate(
            id = 601L,
            name = "Barbell Bench Press",
            targetMuscle = "Chest",
            equipment = "Barbell",
            classification = "Compound",
            movementPatterns = listOf("Horizontal Push"),
        )
        val history = listOf(
            historySet(
                exerciseId = bench.id,
                exerciseName = bench.name,
                completedAtUtc = "2026-03-15T12:00:00Z",
                targetMuscle = "Chest",
                movementPatterns = listOf("Horizontal Push"),
                actualReps = 8,
                weight = 80.0,
                targetReps = "8-10",
                lastSetRir = 3,
                equipmentClass = "Compound",
            ),
            historySet(
                exerciseId = bench.id,
                exerciseName = bench.name,
                completedAtUtc = "2026-03-12T12:00:00Z",
                targetMuscle = "Chest",
                movementPatterns = listOf("Horizontal Push"),
                actualReps = 8,
                weight = 80.0,
                targetReps = "8-10",
                lastSetRir = 3,
                equipmentClass = "Compound",
            ),
        )

        fun generateForIntent(
            splitProgramName: String,
            rawFocusKey: String,
            intensityIntent: IntensityPrescriptionIntent,
        ) = facade.generate(
            WorkoutGenerationRequest(
                profile = profile,
                splitProgramName = splitProgramName,
                focus = "push_day",
                rawFocusKey = rawFocusKey,
                intensityIntent = intensityIntent,
                locationName = "Gym",
                availableEquipment = setOf("Barbell", "Bodyweight"),
                candidates = listOf(bench),
                history = history,
                restrictions = emptyList(),
                preferences = emptyMap(),
                previousExerciseIds = emptySet(),
                variationSeed = 211L,
                nowUtc = now,
            ),
        ).exercises.single()

        val heavy = generateForIntent(
            splitProgramName = FORMULA_A_SPLIT_PROGRAM_NAME,
            rawFocusKey = FORMULA_A_UPPER_PUSH_STRENGTH_FOCUS_KEY,
            intensityIntent = IntensityPrescriptionIntent.HEAVY,
        )
        val neutral = generateForIntent(
            splitProgramName = "Push Pull Legs",
            rawFocusKey = "push_day",
            intensityIntent = IntensityPrescriptionIntent.STANDARD,
        )
        val highReps = generateForIntent(
            splitProgramName = FORMULA_A_SPLIT_PROGRAM_NAME,
            rawFocusKey = FORMULA_A_UPPER_PUSH_HIGH_REPS_FOCUS_KEY,
            intensityIntent = IntensityPrescriptionIntent.HIGH_REPS,
        )

        assertTrue(repRangeStart(heavy.repRange) < repRangeStart(neutral.repRange))
        assertTrue(repRangeStart(highReps.repRange) > repRangeStart(neutral.repRange))
        assertTrue(heavy.restSeconds > neutral.restSeconds)
        assertTrue(highReps.restSeconds < neutral.restSeconds)
        assertNotNull(heavy.suggestedWeight)
        assertNotNull(neutral.suggestedWeight)
        assertNotNull(highReps.suggestedWeight)
        assertTrue(heavy.suggestedWeight!! >= neutral.suggestedWeight!!)
        assertTrue(neutral.suggestedWeight!! >= highReps.suggestedWeight!!)
        assertTrue(heavy.suggestedWeight!! > highReps.suggestedWeight!!)
    }

    @Test
    fun generatePrefersMoreOftenBiasOverNeutralPeer() {
        val favored = candidate(
            id = 41L,
            name = "Dumbbell Bench Press",
            targetMuscle = "Chest",
            equipment = "Dumbbell",
            movementPatterns = listOf("Horizontal Push"),
            preferenceScoreDelta = 1.0,
        )
        val neutral = candidate(
            id = 42L,
            name = "Machine Chest Press",
            targetMuscle = "Chest",
            equipment = "Machine",
            movementPatterns = listOf("Horizontal Push"),
        )

        val result = facade.generate(
            WorkoutGenerationRequest(
                profile = profile(durationMinutes = 15),
                splitProgramName = "Full Body",
                focus = "full_body",
                locationName = "Gym",
                availableEquipment = setOf("Dumbbell", "Machine", "Bodyweight"),
                candidates = listOf(favored, neutral),
                history = emptyList(),
                restrictions = emptyList(),
                preferences = emptyMap(),
                previousExerciseIds = emptySet(),
                variationSeed = 99L,
                nowUtc = now,
            ),
        )

        assertEquals(favored.id, result.exercises.first().exerciseId)
        assertTrue(result.exercises.first().decisionTrace.any { it == "preference_bias=moreoften" || it == "preference_bias=more_often" })
    }

    @Test
    fun generateDeprioritizesLessOftenBiasButKeepsExerciseEligible() {
        val discouraged = candidate(
            id = 51L,
            name = "Dumbbell Bench Press",
            targetMuscle = "Chest",
            equipment = "Dumbbell",
            movementPatterns = listOf("Horizontal Push"),
            preferenceScoreDelta = -1.0,
        )
        val neutral = candidate(
            id = 52L,
            name = "Machine Chest Press",
            targetMuscle = "Chest",
            equipment = "Machine",
            movementPatterns = listOf("Horizontal Push"),
        )

        val result = facade.generate(
            WorkoutGenerationRequest(
                profile = profile(durationMinutes = 25),
                splitProgramName = "Full Body",
                focus = "full_body",
                locationName = "Gym",
                availableEquipment = setOf("Dumbbell", "Machine", "Bodyweight"),
                candidates = listOf(discouraged, neutral),
                history = emptyList(),
                restrictions = emptyList(),
                preferences = emptyMap(),
                previousExerciseIds = emptySet(),
                variationSeed = 101L,
                nowUtc = now,
            ),
        )

        assertTrue(result.exercises.any { it.exerciseId == discouraged.id })
        assertEquals(neutral.id, result.exercises.first().exerciseId)
    }

    @Test
    fun generateLowerBodyDemotesLessOftenFullBodyCablePallofBelowNeutralAndFavoredPeers() {
        val discouragedPallof = candidate(
            id = 1739L,
            name = "Cable Isometric Split Squat Pallof Press",
            bodyRegion = "Full Body",
            targetMuscle = "Abdominals",
            equipment = "Cable",
            movementPatterns = listOf("Anti-Rotational", "Isometric Hold"),
            planesOfMotion = listOf("Transverse Plane"),
            laterality = "Unilateral",
            classification = "Balance",
            preferenceScoreDelta = -1.0,
        )
        val favoredCore = candidate(
            id = 1740L,
            name = "Cable Rotational Lift",
            bodyRegion = "Core",
            targetMuscle = "Abdominals",
            equipment = "Cable",
            movementPatterns = listOf("Rotational"),
            planesOfMotion = listOf("Transverse Plane"),
            laterality = "Unilateral",
            classification = "Balance",
            preferenceScoreDelta = 2.0,
        )
        val neutralCore = candidate(
            id = 1741L,
            name = "Cable Half Kneeling Pallof Press",
            bodyRegion = "Core",
            targetMuscle = "Abdominals",
            equipment = "Cable",
            movementPatterns = listOf("Anti-Rotational"),
            planesOfMotion = listOf("Transverse Plane"),
            laterality = "Unilateral",
            classification = "Balance",
            preferenceScoreDelta = 0.0,
        )
        val lowerCandidates = listOf(
            candidate(id = 1701L, name = "Prone Leg Curl", bodyRegion = "Lower Body", targetMuscle = "Hamstrings", equipment = "Machine", movementPatterns = listOf("Knee Dominant")),
            candidate(id = 1702L, name = "Hack Squat", bodyRegion = "Lower Body", targetMuscle = "Quadriceps", equipment = "Machine", movementPatterns = listOf("Knee Dominant")),
            candidate(id = 1703L, name = "Cable Fire Hydrant", bodyRegion = "Lower Body", targetMuscle = "Glutes", equipment = "Cable", movementPatterns = listOf("Hip Extension"), laterality = "Unilateral"),
            candidate(id = 1704L, name = "Hip Abductor Machine", bodyRegion = "Lower Body", targetMuscle = "Abductors", equipment = "Machine", movementPatterns = listOf("Hip Abduction")),
            candidate(id = 1705L, name = "Thigh Adductor Machine", bodyRegion = "Lower Body", targetMuscle = "Adductors", equipment = "Machine", movementPatterns = listOf("Hip Adduction")),
            candidate(id = 1706L, name = "Seated Calf Raise", bodyRegion = "Lower Body", targetMuscle = "Calves", equipment = "Machine", movementPatterns = listOf("Plantar Flexion")),
            discouragedPallof,
            favoredCore,
            neutralCore,
        )
        val priorHistory = listOf(
            historySet(
                exerciseId = discouragedPallof.id,
                completedAtUtc = now.minusSeconds(60L * 60L * 24L * 45L).toString(),
                targetMuscle = "Abdominals",
                movementPatterns = listOf("Anti-Rotational"),
                actualReps = 10,
                weight = 17.5,
            ),
            historySet(
                exerciseId = discouragedPallof.id,
                completedAtUtc = now.minusSeconds(60L * 60L * 24L * 90L).toString(),
                targetMuscle = "Abdominals",
                movementPatterns = listOf("Anti-Rotational"),
                actualReps = 10,
                weight = 10.5,
            ),
        )

        val result = facade.generate(
            WorkoutGenerationRequest(
                profile = profile(durationMinutes = 75).copy(
                    activeLocationModeId = GYM_LOCATION_MODE_ID,
                    gymMachineCableBiasEnabled = true,
                ),
                splitProgramName = "Upper/Lower",
                focus = "lower_body",
                locationName = "Gym",
                availableEquipment = setOf("Machine", "Cable", "Dumbbell", "Bodyweight"),
                candidates = lowerCandidates,
                history = priorHistory,
                restrictions = emptyList(),
                preferences = mapOf(
                    discouragedPallof.id to GeneratorPreferenceState(
                        exerciseId = discouragedPallof.id,
                        favorite = false,
                        hidden = false,
                        banned = false,
                        scoreDelta = -1.0,
                        notes = null,
                    ),
                ),
                previousExerciseIds = emptySet(),
                variationSeed = 2026L,
                nowUtc = now,
            ),
        )

        assertTrue(result.exercises.none { it.exerciseId == discouragedPallof.id })
        assertTrue(result.exercises.any { it.exerciseId == favoredCore.id || it.exerciseId == neutralCore.id })
    }

    @Test
    fun generateBiasesTowardMachineAndCableInGymMode() {
        val result = facade.generate(
            WorkoutGenerationRequest(
                profile = profile(durationMinutes = 30),
                splitProgramName = "Full Body",
                focus = "full_body",
                locationName = "Gym",
                availableEquipment = setOf("Machine", "Cable", "Dumbbell", "Barbell", "Bodyweight"),
                candidates = gymBiasCandidatePairs(),
                history = emptyList(),
                restrictions = emptyList(),
                preferences = emptyMap(),
                previousExerciseIds = emptySet(),
                variationSeed = 121L,
                nowUtc = now,
            ),
        )

        val preferredCount = result.exercises.count { isMachineOrCableEquipment(it.equipment) }
        assertTrue(preferredCount >= 3)
        assertTrue(result.decisionSummary.any { it.contains("Gym mode bias favored cable and machine work") })
    }

    @Test
    fun generateDoesNotApplyGymBiasWhenToggleIsOff() {
        val result = facade.generate(
            WorkoutGenerationRequest(
                profile = profile(durationMinutes = 30).copy(gymMachineCableBiasEnabled = false),
                splitProgramName = "Full Body",
                focus = "full_body",
                locationName = "Gym",
                availableEquipment = setOf("Machine", "Cable", "Dumbbell", "Barbell", "Bodyweight"),
                candidates = gymBiasCandidatePairs(),
                history = emptyList(),
                restrictions = emptyList(),
                preferences = emptyMap(),
                previousExerciseIds = emptySet(),
                variationSeed = 121L,
                nowUtc = now,
            ),
        )

        val preferredCount = result.exercises.count { isMachineOrCableEquipment(it.equipment) }
        assertTrue(preferredCount <= 1)
        assertTrue(result.decisionSummary.none { it.contains("Gym mode bias favored cable and machine work") })
    }

    @Test
    fun generateDoesNotApplyGymBiasOutsideGymMode() {
        val result = facade.generate(
            WorkoutGenerationRequest(
                profile = profile(durationMinutes = 30).copy(activeLocationModeId = 1L),
                splitProgramName = "Full Body",
                focus = "full_body",
                locationName = "Home",
                availableEquipment = setOf("Machine", "Cable", "Dumbbell", "Barbell", "Bodyweight"),
                candidates = gymBiasCandidatePairs(),
                history = emptyList(),
                restrictions = emptyList(),
                preferences = emptyMap(),
                previousExerciseIds = emptySet(),
                variationSeed = 121L,
                nowUtc = now,
            ),
        )

        val preferredCount = result.exercises.count { isMachineOrCableEquipment(it.equipment) }
        assertTrue(preferredCount <= 1)
    }

    @Test
    fun generateGymBiasKeepsWorkoutFreshOnImmediateRegeneration() {
        val first = facade.generate(
            WorkoutGenerationRequest(
                profile = profile(durationMinutes = 30),
                splitProgramName = "Upper/Lower",
                focus = "lower_body",
                locationName = "Gym",
                availableEquipment = setOf("Machine", "Cable", "Dumbbell", "Barbell", "Bodyweight"),
                candidates = lowerBodyGymBiasCandidates(),
                history = emptyList(),
                restrictions = emptyList(),
                preferences = emptyMap(),
                previousExerciseIds = emptySet(),
                variationSeed = 301L,
                nowUtc = now,
            ),
        )

        val second = facade.generate(
            WorkoutGenerationRequest(
                profile = profile(durationMinutes = 30),
                splitProgramName = "Upper/Lower",
                focus = "lower_body",
                locationName = "Gym",
                availableEquipment = setOf("Machine", "Cable", "Dumbbell", "Barbell", "Bodyweight"),
                candidates = lowerBodyGymBiasCandidates(),
                history = emptyList(),
                restrictions = emptyList(),
                preferences = emptyMap(),
                previousExerciseIds = first.exercises.map { it.exerciseId }.toSet(),
                variationSeed = 302L,
                nowUtc = now,
            ),
        )

        assertTrue(first.exercises.map { it.exerciseId } != second.exercises.map { it.exerciseId })
        assertTrue(second.exercises.count { isMachineOrCableEquipment(it.equipment) } >= 3)
    }

    @Test
    fun generateAdjustsPerSessionSetsForWeeklyFrequency() {
        val lowFrequency = facade.generate(
            WorkoutGenerationRequest(
                profile = profile(durationMinutes = 120, weeklyFrequency = 2),
                splitProgramName = "Full Body",
                focus = "full_body",
                locationName = "Gym",
                availableEquipment = setOf("Barbell", "Dumbbell", "Cable", "Machine", "Bodyweight"),
                candidates = longDurationCandidates(),
                history = emptyList(),
                restrictions = emptyList(),
                preferences = emptyMap(),
                previousExerciseIds = emptySet(),
                variationSeed = 411L,
                nowUtc = now,
            ),
        )
        val highFrequency = facade.generate(
            WorkoutGenerationRequest(
                profile = profile(durationMinutes = 120, weeklyFrequency = 6),
                splitProgramName = "Full Body",
                focus = "full_body",
                locationName = "Gym",
                availableEquipment = setOf("Barbell", "Dumbbell", "Cable", "Machine", "Bodyweight"),
                candidates = longDurationCandidates(),
                history = emptyList(),
                restrictions = emptyList(),
                preferences = emptyMap(),
                previousExerciseIds = emptySet(),
                variationSeed = 411L,
                nowUtc = now,
            ),
        )

        assertTrue(lowFrequency.exercises.sumOf { it.setCount } > highFrequency.exercises.sumOf { it.setCount })
    }

    @Test
    fun generateDecaysStaleMovementBalanceHistory() {
        fun generateForHistory(completedAtUtc: String) = facade.generate(
            WorkoutGenerationRequest(
                profile = profile(durationMinutes = 30),
                splitProgramName = "Full Body",
                focus = "full_body",
                locationName = "Gym",
                availableEquipment = setOf("Barbell"),
                candidates = emptyList(),
                history = listOf(
                    historySet(
                        exerciseId = 701L,
                        completedAtUtc = completedAtUtc,
                        targetMuscle = "Chest",
                        movementPatterns = listOf("Horizontal Push"),
                        actualReps = 10,
                        weight = 100.0,
                    ),
                ),
                restrictions = emptyList(),
                preferences = emptyMap(),
                previousExerciseIds = emptySet(),
                variationSeed = 421L,
                nowUtc = now,
            ),
        )

        val recent = generateForHistory("2026-03-16T12:00:00Z")
        val stale = generateForHistory("2025-09-01T12:00:00Z")

        assertFalse(recent.movementInsights.any { it.label == "Horizontal Push" })
        assertTrue(stale.movementInsights.any { it.label == "Horizontal Push" })
    }

    @Test
    fun generateAppliesLastSetEffortOnlyToLastHistoricalSetStimulus() {
        val result = facade.generate(
            WorkoutGenerationRequest(
                profile = profile(durationMinutes = 30),
                splitProgramName = "Full Body",
                focus = "full_body",
                locationName = "Gym",
                availableEquipment = setOf("Barbell"),
                candidates = emptyList(),
                history = listOf(
                    historySet(
                        exerciseId = 801L,
                        completedAtUtc = "2026-03-16T12:00:00Z",
                        targetMuscle = "Chest",
                        movementPatterns = listOf("Horizontal Push"),
                        actualReps = 10,
                        weight = 100.0,
                        lastSetRir = 5,
                        effortAppliesToSet = false,
                    ),
                    historySet(
                        exerciseId = 801L,
                        completedAtUtc = "2026-03-16T12:00:00Z",
                        targetMuscle = "Chest",
                        movementPatterns = listOf("Horizontal Push"),
                        actualReps = 10,
                        weight = 100.0,
                        lastSetRir = 5,
                        effortAppliesToSet = true,
                    ),
                ),
                restrictions = emptyList(),
                preferences = emptyMap(),
                previousExerciseIds = emptySet(),
                variationSeed = 431L,
                nowUtc = now,
            ),
        )

        val chestStimulus = result.muscleInsights.first { it.muscle == "Chest" }.weeklyStimulus
        assertTrue(chestStimulus > 1.3)
        assertTrue(chestStimulus < 1.5)
    }

    @Test
    fun generateUsesWorkUnitHistoryForMuscleReadinessAndMovementBalance() {
        val result = facade.generate(
            WorkoutGenerationRequest(
                profile = profile(goal = "Conditioning"),
                splitProgramName = "Full Body",
                focus = "full_body",
                locationName = "Gym",
                availableEquipment = setOf("Sled", "Cable"),
                candidates = listOf(
                    candidate(
                        id = 901L,
                        name = "Sled Push",
                        targetMuscle = "Glutes",
                        equipment = "Sled",
                        movementPatterns = listOf("Loaded Carry"),
                    ),
                    candidate(
                        id = 902L,
                        name = "Cable Row",
                        targetMuscle = "Back",
                        equipment = "Cable",
                        movementPatterns = listOf("Horizontal Pull"),
                    ),
                ),
                history = listOf(
                    HistoricalExerciseSet(
                        completedAtUtc = Instant.parse("2026-03-16T12:00:00Z"),
                        exerciseId = 901L,
                        exerciseName = "Sled Push",
                        targetReps = "",
                        actualReps = null,
                        weight = null,
                        completed = true,
                        lastSetRir = null,
                        lastSetRpe = null,
                        targetMuscleGroup = "Glutes",
                        primeMover = "Glutes",
                        secondaryMuscle = null,
                        tertiaryMuscle = null,
                        mechanics = "Conditioning",
                        laterality = "Bilateral",
                        classification = "Carry",
                        movementPatterns = listOf("Loaded Carry"),
                        planesOfMotion = listOf("Sagittal Plane"),
                        equipment = "Sled",
                        setNumber = 1,
                        workUnitValues = mapOf("distance" to "20", "seconds" to "45"),
                    ),
                ),
                restrictions = emptyList(),
                preferences = emptyMap(),
                previousExerciseIds = emptySet(),
                variationSeed = 901L,
                nowUtc = now,
            ),
        )

        val glutes = result.muscleInsights.first { it.muscle == "Glutes" }
        assertTrue(glutes.weeklyStimulus > 0.0)
        assertFalse(result.movementInsights.any { it.label == "Loaded Carry" })
    }

    @Test
    fun generateCarriesWorkUnitTargetsIntoTimeFitAndGeneratedSets() {
        val treadmill = candidate(
            id = 903L,
            name = "Running/Treadmill",
            targetMuscle = "Cardio",
            equipment = "Machine",
            classification = "Cardio",
            bodyRegion = "Full Body",
            movementPatterns = listOf("Locomotion"),
            workUnits = cardioWorkUnits(),
        )

        val result = facade.generate(
            WorkoutGenerationRequest(
                profile = profile(goal = "Conditioning", durationMinutes = 35),
                splitProgramName = "Full Body",
                focus = "full_body",
                locationName = "Gym",
                availableEquipment = setOf("Machine"),
                candidates = listOf(treadmill),
                history = listOf(
                    HistoricalExerciseSet(
                        completedAtUtc = Instant.parse("2026-03-16T12:00:00Z"),
                        exerciseId = treadmill.id,
                        exerciseName = treadmill.name,
                        targetReps = "",
                        actualReps = null,
                        weight = null,
                        completed = true,
                        lastSetRir = null,
                        lastSetRpe = null,
                        targetMuscleGroup = "Cardio",
                        primeMover = "Cardio",
                        secondaryMuscle = null,
                        tertiaryMuscle = null,
                        mechanics = "Cardio",
                        laterality = "Bilateral",
                        classification = "Cardio",
                        movementPatterns = listOf("Locomotion"),
                        planesOfMotion = listOf("Sagittal Plane"),
                        equipment = "Machine",
                        setNumber = 1,
                        workUnitValues = mapOf("duration_min" to "28", "speed_mph" to "6.5"),
                    ),
                ),
                restrictions = emptyList(),
                preferences = emptyMap(),
                previousExerciseIds = emptySet(),
                variationSeed = 903L,
                nowUtc = now,
            ),
        )

        val exercise = result.exercises.single()
        assertEquals(1, exercise.setCount)
        assertEquals("28 min", exercise.repRange)
        assertEquals(0, exercise.restSeconds)
        assertEquals("28", exercise.workUnitValuesBySet.single()["duration_min"])
        assertEquals("6.5", exercise.workUnitValuesBySet.single()["speed_mph"])
        assertTrue(result.estimatedMinutes >= 28)
        assertTrue(exercise.decisionTrace.contains("work_units=direct_history"))
    }

    @Test
    fun exploratoryHeavyRowUsesCorrectionsEvenWithoutPerSetRatings() {
        val row = candidate(2, "Seated Row", "Back", "Machine", movementPatterns = listOf("Horizontal Pull"))
        val request = templateRequest(listOf(1, 2)).copy(
            profile = profile(goal = "Hypertrophy", durationMinutes = 90),
            focus = "pull_day", intensityIntent = IntensityPrescriptionIntent.HEAVY,
            availableEquipment = setOf("Machine"),
            candidates = listOf(row.copy(id = 1, name = "Pulldown"), row),
        )
        fun set(n: Int, load: Double, reps: Int, rir: Int? = null) =
            historySet(2, "2026-03-10T12:00:00Z", "Back", row.movementPatterns, reps, load,
                targetReps = "6-10", lastSetRir = 1, effortAppliesToSet = n == 3 || rir != null)
                .copy(setNumber = n, setRir = rir, intensityCategory = ExerciseIntensityCategory.HEAVY)
        val history = listOf(set(1, 125.0, 3), set(2, 90.0, 4), set(3, 85.0, 4))
        fun next(sets: List<HistoricalExerciseSet>) = facade.generate(request.copy(history = sets)).exercises.last()
        for (sets in listOf(history, history.reversed(), listOf(set(1, 125.0, 3, 0)) + history.drop(1))) {
            val result = next(sets)
            assertEquals(85.0, result.suggestedWeight)
            assertTrue("corrected_load=true" in result.decisionTrace)
            assertEquals("REGRESS_LOAD", result.overloadStrategy)
        }
        val exercise = WorkoutExercise(2, row.name, row.bodyRegion, "Back", "Machine", 3, "6-10", 90, "")
        val direct = ExercisePrescriptionEngine().prescribe(ExercisePrescriptionRequest(
            exercise, null, request.profile, history, intensityCategory = ExerciseIntensityCategory.HEAVY))
        assertEquals(85.0, direct.recommendedWeight)
        assertEquals(6, direct.recommendedRepCount)
        val hard = listOf(set(1, 100.0, 6, 0), set(2, 95.0, 6), set(3, 95.0, 6, 2))
        assertEquals(95.0, next(hard).suggestedWeight)
        assertEquals(100.0, next(hard.map { it.copy(setRir = 2) }).suggestedWeight)
        assertEquals(100.0, next(hard.map { it.copy(weight = 100.0, setRir = 2) }).suggestedWeight)
        val lateFatigue = listOf(set(1, 100.0, 8, 2), set(2, 100.0, 7, 2), set(3, 100.0, 6, 0))
        assertEquals(100.0, next(lateFatigue).suggestedWeight)
        assertEquals("REPEAT_AT_FLOOR", next(lateFatigue).overloadStrategy)
        assertEquals(95.0, next(listOf(set(1, 100.0, 6, 0))).suggestedWeight)
        assertEquals(100.0, next(listOf(set(1, 100.0, 9, 0))).suggestedWeight)
        val ramp = listOf(set(1, 50.0, 6), set(2, 100.0, 6), set(3, 70.0, 6))
        assertEquals(listOf(100.0, 70.0), filterWorkingHistoricalSets(ramp).map { it.weight })
        assertFalse(prescriptionEvidence(ramp, 2).corrected)
        val assisted = history.map { it.copy(exerciseName = "Assisted Pull-up Machine", equipment = "Machine") }
        assertEquals(assisted, prescriptionEvidence(assisted, 2).sets)
    }

    private fun templateRequest(ids: List<Long>, minutes: Int = 45) = WorkoutGenerationRequest(
        profile = profile(goal = "Strength", durationMinutes = minutes),
        splitProgramName = "Upper/Lower", focus = "upper_body", locationName = "Gym",
        availableEquipment = setOf("Dumbbell"),
        candidates = (1L..10L).map {
            candidate(it, "Lift $it", if (it == 1L) "Biceps" else "Chest", "Dumbbell",
                classification = if (it == 1L) "Isolation" else "Compound",
                movementPatterns = listOf("Horizontal Push"))
        },
        history = emptyList(), restrictions = emptyList(), preferences = emptyMap(),
        previousExerciseIds = ids.toSet(), variationSeed = 3L, nowUtc = now, templateIds = ids,
    )

    @Test
    fun templatePreservesExactOrderBeyondTimeBudgetAndNeverFillsSmallLists() {
        val ids = listOf(7L, 5L, 3L, 8L, 2L, 1L, 4L, 6L)
        val long = facade.generate(templateRequest(ids, 15))
        assertEquals(ids, long.exercises.map { it.exerciseId })
        assertTrue(long.estimatedMinutes > 15)
        assertEquals(listOf(2L), facade.generate(templateRequest(listOf(2L), 90)).exercises.map { it.exerciseId })
    }

    @Test
    fun templateRetainsIntensityAndExerciseRolesWhenReordered() {
        val request = templateRequest(listOf(1L, 2L, 3L, 4L, 5L))
        val heavy = facade.generate(request.copy(intensityIntent = IntensityPrescriptionIntent.HEAVY))
        val high = facade.generate(request.copy(intensityIntent = IntensityPrescriptionIntent.HIGH_REPS))
        assertEquals(heavy.exercises.map { it.exerciseId }, high.exercises.map { it.exerciseId })
        assertTrue(heavy.exercises[1].repRange != high.exercises[1].repRange)
        assertTrue(heavy.exercises[0].restSeconds < heavy.exercises[1].restSeconds)
        assertEquals(heavy.exercises[3].restSeconds, heavy.exercises.last().restSeconds)
    }

    @Test
    fun templateReportsAllConflictsWithoutAutomaticReplacements() {
        val request = templateRequest(listOf(2L, 1L, 15L))
        val error = runCatching {
            facade.generate(request.copy(
                preferences = mapOf(1L to GeneratorPreferenceState(1L, false, false, true, 0.0, null)),
                restrictions = listOf(GeneratorRestriction("movement_pattern", "Horizontal Push", "hard", null)),
            ))
        }.exceptionOrNull() as TemplateConflict
        assertEquals(setOf(1L, 2L, 15L), error.reasons.keys)
        assertEquals("Banned exercise", error.reasons[1L])
    }

    @Test
    fun templatePreservesTimedExercisePrescription() {
        val req = templateRequest(listOf(2L))
        val row = req.candidates[1].copy(workUnits = cardioWorkUnits())
        val exercise = facade.generate(req.copy(candidates = listOf(row))).exercises.single()
        assertTrue(exercise.workUnitValuesBySet.isNotEmpty())
        assertEquals(0, exercise.restSeconds)
    }

    @Test
    fun templateDayDivergencePreservesDistinctListsAndIntensityTargetsAcrossIntensitySplits() {
        val heavyIds = listOf(2L, 3L, 4L)
        val volumeIds = listOf(5L, 6L, 1L)
        val formulaAHeavy = facade.generate(
            templateRequest(heavyIds).copy(
                splitProgramName = FORMULA_A_SPLIT_PROGRAM_NAME,
                focus = "push_day",
                intensityIntent = intensityPrescriptionIntentForFocusKey(FORMULA_A_UPPER_PUSH_STRENGTH_FOCUS_KEY),
            ),
        )
        val formulaAHighReps = facade.generate(
            templateRequest(volumeIds).copy(
                splitProgramName = FORMULA_A_SPLIT_PROGRAM_NAME,
                focus = "push_day",
                intensityIntent = intensityPrescriptionIntentForFocusKey(FORMULA_A_UPPER_PUSH_HIGH_REPS_FOCUS_KEY),
            ),
        )
        assertEquals(heavyIds, formulaAHeavy.exercises.map { it.exerciseId })
        assertEquals(volumeIds, formulaAHighReps.exercises.map { it.exerciseId })
        assertTrue(repRangeStart(formulaAHeavy.exercises.first().repRange) < repRangeStart(formulaAHighReps.exercises.first().repRange))

        val formulaBHeavy = facade.generate(
            templateRequest(heavyIds).copy(
                splitProgramName = FORMULA_B_SPLIT_PROGRAM_NAME,
                focus = FORMULA_B_UPPER_CHEST_DAY_FOCUS_KEY,
                intensityIntent = intensityPrescriptionIntentForFocusKey(FORMULA_B_UPPER_CHEST_STRENGTH_FOCUS_KEY),
            ),
        )
        val formulaBHighReps = facade.generate(
            templateRequest(volumeIds).copy(
                splitProgramName = FORMULA_B_SPLIT_PROGRAM_NAME,
                focus = FORMULA_B_UPPER_CHEST_DAY_FOCUS_KEY,
                intensityIntent = intensityPrescriptionIntentForFocusKey(FORMULA_B_UPPER_CHEST_HIGH_REPS_FOCUS_KEY),
            ),
        )
        assertEquals(heavyIds, formulaBHeavy.exercises.map { it.exerciseId })
        assertEquals(volumeIds, formulaBHighReps.exercises.map { it.exerciseId })
        assertTrue(repRangeStart(formulaBHeavy.exercises.first().repRange) < repRangeStart(formulaBHighReps.exercises.first().repRange))
    }

    private fun profile(
        goal: String = "General Fitness",
        durationMinutes: Int = 45,
        units: String = "imperial",
        splitProgramId: Long = 1L,
        weeklyFrequency: Int = 4,
    ): UserProfile {
        return UserProfile(
            goal = goal,
            experience = "Intermediate",
            durationMinutes = durationMinutes,
            weeklyFrequency = weeklyFrequency,
            splitProgramId = splitProgramId,
            units = units,
            activeLocationModeId = 2L,
            workoutStyle = "balanced",
            themePreference = ThemePreference.Dark,
        )
    }

    private fun candidate(
        id: Long,
        name: String,
        targetMuscle: String,
        equipment: String,
        secondaryEquipment: String? = null,
        classification: String = "Compound",
        movementPatterns: List<String> = emptyList(),
        planesOfMotion: List<String> = listOf("Sagittal Plane"),
        laterality: String = "Bilateral",
        favorite: Boolean = false,
        preferenceScoreDelta: Double = 0.0,
        bodyRegion: String? = null,
        workUnits: List<WorkUnitDefinition> = emptyList(),
    ): GeneratorCatalogExercise {
        return GeneratorCatalogExercise(
            id = id,
            name = name,
            difficulty = "Intermediate",
            bodyRegion = bodyRegion ?: when (targetMuscle) {
                "Quadriceps", "Hamstrings", "Glutes", "Calves" -> "Lower Body"
                "Abdominals" -> "Core"
                else -> "Upper Body"
            },
            targetMuscleGroup = targetMuscle,
            equipment = equipment,
            secondaryEquipment = secondaryEquipment,
            mechanics = classification,
            favorite = favorite,
            preferenceScoreDelta = preferenceScoreDelta,
            primeMover = targetMuscle,
            secondaryMuscle = null,
            tertiaryMuscle = null,
            posture = "Standing",
            laterality = laterality,
            classification = classification,
            movementPatterns = movementPatterns,
            planesOfMotion = planesOfMotion,
            workUnits = workUnits,
        )
    }

    private fun cardioWorkUnits(): List<WorkUnitDefinition> = listOf(
        WorkUnitDefinition(
            key = "duration_min",
            label = "Duration",
            valueType = "duration",
            unitLabel = "min",
            defaultValue = "20",
            minValue = 0.0,
            maxValue = 300.0,
            stepValue = 1.0,
            isPrimary = true,
            isRequired = true,
            tracksEffort = true,
        ),
        WorkUnitDefinition(
            key = "speed_mph",
            label = "Speed",
            valueType = "decimal",
            unitLabel = "mph",
            defaultValue = "5.0",
            minValue = 0.0,
            maxValue = 20.0,
            stepValue = 0.1,
            isPrimary = false,
            isRequired = false,
            tracksEffort = true,
        ),
    )

    private fun historySet(
        exerciseId: Long,
        completedAtUtc: String,
        targetMuscle: String,
        movementPatterns: List<String>,
        actualReps: Int,
        weight: Double,
        exerciseName: String = "Logged Exercise",
        targetReps: String = "8-12",
        lastSetRir: Int = 2,
        equipmentClass: String = "Compound",
        effortAppliesToSet: Boolean = true,
    ): HistoricalExerciseSet {
        return HistoricalExerciseSet(
            completedAtUtc = Instant.parse(completedAtUtc),
            exerciseId = exerciseId,
            exerciseName = exerciseName,
            targetReps = targetReps,
            actualReps = actualReps,
            weight = weight,
            completed = true,
            lastSetRir = lastSetRir,
            lastSetRpe = null,
            targetMuscleGroup = targetMuscle,
            primeMover = targetMuscle,
            secondaryMuscle = null,
            tertiaryMuscle = null,
            mechanics = equipmentClass,
            laterality = "Bilateral",
            classification = equipmentClass,
            movementPatterns = movementPatterns,
            planesOfMotion = listOf("Sagittal Plane"),
            effortAppliesToSet = effortAppliesToSet,
        )
    }

    private fun gymBiasCandidatePairs(): List<GeneratorCatalogExercise> {
        return listOf(
            candidate(
                id = 201L,
                name = "Machine Chest Press",
                targetMuscle = "Chest",
                equipment = "Machine",
                movementPatterns = listOf("Horizontal Push"),
            ),
            candidate(
                id = 202L,
                name = "Dumbbell Bench Press",
                targetMuscle = "Chest",
                equipment = "Dumbbell",
                favorite = true,
                movementPatterns = listOf("Horizontal Push"),
            ),
            candidate(
                id = 203L,
                name = "Cable Row",
                targetMuscle = "Back",
                equipment = "Cable",
                movementPatterns = listOf("Horizontal Pull"),
            ),
            candidate(
                id = 204L,
                name = "Dumbbell Row",
                targetMuscle = "Back",
                equipment = "Dumbbell",
                favorite = true,
                movementPatterns = listOf("Horizontal Pull"),
            ),
            candidate(
                id = 205L,
                name = "Machine Leg Press",
                targetMuscle = "Quadriceps",
                equipment = "Machine",
                movementPatterns = listOf("Knee Dominant"),
            ),
            candidate(
                id = 206L,
                name = "Barbell Back Squat",
                targetMuscle = "Quadriceps",
                equipment = "Barbell",
                favorite = true,
                movementPatterns = listOf("Knee Dominant"),
            ),
            candidate(
                id = 207L,
                name = "Machine Leg Curl",
                targetMuscle = "Hamstrings",
                equipment = "Machine",
                classification = "Isolation",
                movementPatterns = listOf("Knee Flexion"),
            ),
            candidate(
                id = 208L,
                name = "Dumbbell Romanian Deadlift",
                targetMuscle = "Hamstrings",
                equipment = "Dumbbell",
                favorite = true,
                movementPatterns = listOf("Hip Hinge"),
            ),
        )
    }

    private fun lowerBodyGymBiasCandidates(): List<GeneratorCatalogExercise> {
        return listOf(
            candidate(301L, "Machine Leg Press", "Quadriceps", equipment = "Machine", movementPatterns = listOf("Knee Dominant")),
            candidate(302L, "Machine Hack Squat", "Quadriceps", equipment = "Machine", movementPatterns = listOf("Knee Dominant")),
            candidate(303L, "Cable Belt Squat", "Quadriceps", equipment = "Cable", movementPatterns = listOf("Knee Dominant")),
            candidate(304L, "Machine Leg Curl", "Hamstrings", equipment = "Machine", classification = "Isolation", movementPatterns = listOf("Knee Flexion")),
            candidate(305L, "Cable Romanian Deadlift", "Hamstrings", equipment = "Cable", movementPatterns = listOf("Hip Hinge")),
            candidate(306L, "Machine Hip Thrust", "Glutes", equipment = "Machine", movementPatterns = listOf("Hip Hinge")),
            candidate(307L, "Cable Pull Through", "Glutes", equipment = "Cable", movementPatterns = listOf("Hip Hinge")),
            candidate(308L, "Machine Calf Raise", "Calves", equipment = "Machine", classification = "Isolation", movementPatterns = listOf("Plantar Flexion")),
            candidate(309L, "Barbell Back Squat", "Quadriceps", equipment = "Barbell", favorite = true, movementPatterns = listOf("Knee Dominant")),
            candidate(310L, "Dumbbell Romanian Deadlift", "Hamstrings", equipment = "Dumbbell", favorite = true, movementPatterns = listOf("Hip Hinge")),
            candidate(311L, "Barbell Hip Thrust", "Glutes", equipment = "Barbell", favorite = true, movementPatterns = listOf("Hip Hinge")),
            candidate(312L, "Dumbbell Standing Calf Raise", "Calves", equipment = "Dumbbell", favorite = true, classification = "Isolation", movementPatterns = listOf("Plantar Flexion")),
        )
    }

    private fun longDurationCandidates(): List<GeneratorCatalogExercise> {
        val targets = listOf(
            "Chest" to listOf("Horizontal Push"),
            "Back" to listOf("Horizontal Pull"),
            "Shoulders" to listOf("Vertical Push"),
            "Quadriceps" to listOf("Knee Dominant"),
            "Hamstrings" to listOf("Hip Hinge"),
            "Glutes" to listOf("Hip Hinge"),
            "Abdominals" to listOf("Anti-Extension"),
            "Biceps" to listOf("Elbow Flexion"),
            "Triceps" to listOf("Elbow Extension"),
            "Calves" to listOf("Plantar Flexion"),
            "Forearms" to listOf("Loaded Carry"),
            "Trapezius" to listOf("Vertical Pull"),
        )
        val equipments = listOf("Barbell", "Dumbbell", "Cable", "Machine", "Bodyweight")

        return (1L..30L).map { id ->
            val target = targets[((id - 1) % targets.size).toInt()]
            val equipment = equipments[((id - 1) % equipments.size).toInt()]
            candidate(
                id = 900L + id,
                name = "${equipment} ${target.first} Exercise $id",
                targetMuscle = target.first,
                equipment = equipment,
                classification = if (id % 4L == 0L) "Isolation" else "Compound",
                movementPatterns = target.second,
            )
        }
    }

    private fun repRangeStart(repRange: String): Int = repRange.substringBefore('-').trim().toInt()
}
