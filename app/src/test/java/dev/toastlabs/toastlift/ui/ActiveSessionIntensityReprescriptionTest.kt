package dev.toastlabs.toastlift.ui

import dev.toastlabs.toastlift.data.ActiveSession
import dev.toastlabs.toastlift.data.ExerciseDetail
import dev.toastlabs.toastlift.data.ExerciseIntensityCategory
import dev.toastlabs.toastlift.data.ExerciseSummary
import dev.toastlabs.toastlift.data.HistoricalExerciseSet
import dev.toastlabs.toastlift.data.SessionExercise
import dev.toastlabs.toastlift.data.SessionSet
import dev.toastlabs.toastlift.data.ThemePreference
import dev.toastlabs.toastlift.data.UserProfile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

class ActiveSessionIntensityReprescriptionTest {
    @Test
    fun switchingIntensityReprescribesUnstartedSetsAndPreservesCompletedAndEditedSets() {
        val exerciseId = 501L
        val session = ActiveSession(
            title = "Upper Push",
            origin = "generated",
            locationModeId = 2L,
            startedAtUtc = "2026-12-09T17:00:00Z",
            intensityCategory = ExerciseIntensityCategory.STANDARD,
            exercises = listOf(
                SessionExercise(
                    exerciseId = exerciseId,
                    name = "Barbell Bench Press",
                    bodyRegion = "Upper Body",
                    targetMuscleGroup = "Chest",
                    equipment = "Barbell",
                    restSeconds = 90,
                    intensityCategory = ExerciseIntensityCategory.STANDARD,
                    sets = listOf(
                        // Set 1: already completed -> must stay untouched
                        SessionSet(
                            setNumber = 1,
                            targetReps = "8-12",
                            recommendedReps = 10,
                            recommendedWeight = "155",
                            reps = "10",
                            weight = "155",
                            completed = true,
                        ),
                        // Set 2: unstarted, unedited -> must update to HEAVY lane (6-10, 185 lb from HEAVY history)
                        SessionSet(
                            setNumber = 2,
                            targetReps = "8-12",
                            recommendedReps = 10,
                            recommendedWeight = "155",
                            reps = "10",
                            weight = "155",
                            completed = false,
                        ),
                        // Set 3: unstarted, manually edited weight -> target/recommended updates, user weight preserved!
                        SessionSet(
                            setNumber = 3,
                            targetReps = "8-12",
                            recommendedReps = 10,
                            recommendedWeight = "155",
                            reps = "10",
                            weight = "175",
                            completed = false,
                        ),
                    ),
                ),
            ),
        )

        val history = listOf(
            HistoricalExerciseSet(
                completedAtUtc = Instant.parse("2026-12-03T18:00:00Z"),
                exerciseId = exerciseId,
                exerciseName = "Barbell Bench Press",
                targetReps = "6-10",
                actualReps = 7,
                weight = 185.0,
                completed = true,
                lastSetRir = 2,
                lastSetRpe = 8.0,
                targetMuscleGroup = "Chest",
                primeMover = "Chest",
                secondaryMuscle = null,
                tertiaryMuscle = null,
                mechanics = "Compound",
                laterality = "Bilateral",
                classification = "Compound",
                movementPatterns = listOf("Horizontal Push"),
                planesOfMotion = listOf("Sagittal Plane"),
                equipment = "Barbell",
                setNumber = 1,
                intensityCategory = ExerciseIntensityCategory.HEAVY,
            ),
        )

        val detail = ExerciseDetail(
            summary = ExerciseSummary(
                id = exerciseId,
                name = "Barbell Bench Press",
                difficulty = "Intermediate",
                bodyRegion = "Upper Body",
                targetMuscleGroup = "Chest",
                equipment = "Barbell",
                secondaryEquipment = null,
                mechanics = "Compound",
                favorite = false,
            ),
            notes = null,
            primeMover = "Chest",
            secondaryMuscle = null,
            tertiaryMuscle = null,
            posture = "Supine",
            laterality = "Bilateral",
            classification = "Compound",
            movementPatterns = listOf("Horizontal Push"),
            planesOfMotion = listOf("Sagittal Plane"),
            demoUrl = null,
            explanationUrl = null,
            synonyms = emptyList(),
        )

        val profile = UserProfile(
            goal = "Hypertrophy",
            experience = "Intermediate",
            durationMinutes = 45,
            weeklyFrequency = 6,
            splitProgramId = 6L,
            units = "imperial",
            activeLocationModeId = 2L,
            workoutStyle = "balanced",
            themePreference = ThemePreference.Dark,
        )

        val updated = represcribeActiveSessionForIntensityCategory(
            session = session,
            previousCategory = ExerciseIntensityCategory.STANDARD,
            targetCategory = ExerciseIntensityCategory.HEAVY,
            profile = profile,
            history = history,
            detailLookup = { detail },
        )

        val ex = updated.exercises.single()
        assertEquals(ExerciseIntensityCategory.HEAVY, updated.intensityCategory)
        assertEquals(ExerciseIntensityCategory.HEAVY, ex.intensityCategory)
        assertTrue(ex.restSeconds > 90)

        // Set 1 completed preserved
        assertEquals("8-12", ex.sets[0].targetReps)
        assertEquals("155", ex.sets[0].weight)
        assertEquals("10", ex.sets[0].reps)

        // Set 2 re-prescribed to HEAVY lane history (185 lb, 6-10)
        assertEquals("6-10", ex.sets[1].targetReps)
        assertEquals("185", ex.sets[1].recommendedWeight)
        assertEquals("185", ex.sets[1].weight)
        assertEquals("8", ex.sets[1].reps)

        // Set 3 keeps user's manual weight override (175) while updating target range & recommendation
        assertEquals("6-10", ex.sets[2].targetReps)
        assertEquals("185", ex.sets[2].recommendedWeight)
        assertEquals("175", ex.sets[2].weight)
    }
}
