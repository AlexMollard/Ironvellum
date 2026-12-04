package com.ironvellum.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class TrialDraftTest {

    private val bench = Exercise(id = 1, name = "Bench Press", muscleGroup = MuscleGroup.PUSH, isWeighted = true)
    private val plank = Exercise(id = 2, name = "Plank", muscleGroup = MuscleGroup.CORE, isWeighted = false, metric = ExerciseMetric.HOLD)
    private val pushUp = Exercise(id = 3, name = "Push-up", muscleGroup = MuscleGroup.PUSH, isWeighted = false)

    private val draft = TrialDraft.of(
        listOf(
            SessionSet(exerciseId = 1, exerciseName = "Bench Press", exercisePosition = 0, setIndex = 1, reps = 6, weightKg = 70.0, modifiers = "paused", done = true),
            SessionSet(exerciseId = 1, exerciseName = "Bench Press", exercisePosition = 0, setIndex = 0, reps = 8, weightKg = 60.0, modifiers = "paused", done = true),
            SessionSet(exerciseId = 2, exerciseName = "Plank", exercisePosition = 1, setIndex = 0, reps = 0, durationSec = 45, done = false),
        ),
    )

    @Test
    fun `blocks come out in trial order with sets in set order`() {
        assertEquals(listOf(1L, 2L), draft.blocks.map { it.exerciseId })
        assertEquals(listOf(8, 6), draft.blocks[0].sets.map { it.reps })
        assertEquals(2, draft.tickedCount)
    }

    @Test
    fun `a swap across metrics gives every set the new movement's own figure`() {
        val swapped = draft.swapExercise(0, bench, plank).blocks[0]
        assertEquals(2L, swapped.exerciseId)
        assertEquals(listOf(0, 0), swapped.sets.map { it.reps })
        assertEquals(listOf(30, 30), swapped.sets.map { it.durationSec })
        assertEquals("ticks survive a swap", listOf(true, true), swapped.sets.map { it.done })
        val back = draft.swapExercise(1, plank, bench).blocks[1].sets.single()
        assertEquals(10, back.reps)
        assertEquals(null, back.durationSec)
    }

    @Test
    fun `a swap within a metric keeps the figures and only the modifiers that fit`() {
        val swapped = draft.swapExercise(0, bench, pushUp).blocks[0]
        assertEquals(listOf(8, 6), swapped.sets.map { it.reps })
        assertEquals("paused", swapped.modifiers)
        val toPlank = draft.swapExercise(0, bench, plank).blocks[0]
        assertEquals("a hold takes no rep modifiers", "", toPlank.modifiers)
    }

    @Test
    fun `an added set copies the last one unticked and removing a block's last set drops it`() {
        val added = draft.addSet(0).blocks[0].sets
        assertEquals(3, added.size)
        assertEquals(6, added.last().reps)
        assertFalse(added.last().done)
        val removed = draft.removeSet(1, 0)
        assertEquals(listOf(1L), removed.blocks.map { it.exerciseId })
    }

    @Test
    fun `sets of several movements stored at one position stay separate blocks`() {
        val restored = TrialDraft.of(
            listOf(
                SessionSet(exerciseId = 1, exerciseName = "Bench Press", exercisePosition = 0, setIndex = 0, reps = 8, done = true),
                SessionSet(exerciseId = 2, exerciseName = "Plank", exercisePosition = 0, setIndex = 0, reps = 0, durationSec = 40, done = true),
                SessionSet(exerciseId = 3, exerciseName = "Push-up", exercisePosition = 0, setIndex = 0, reps = 12, done = true),
                SessionSet(exerciseId = 1, exerciseName = "Bench Press", exercisePosition = 0, setIndex = 1, reps = 6, done = true),
            ),
        )
        assertEquals(listOf(1L, 2L, 3L), restored.blocks.map { it.exerciseId })
        assertEquals(listOf("Bench Press", "Plank", "Push-up"), restored.blocks.map { it.exerciseName })
        assertEquals(listOf(8, 6), restored.blocks[0].sets.map { it.reps })
        assertEquals(40, restored.blocks[1].sets.single().durationSec)
    }

    @Test
    fun `a movement listed twice in a rite stays two blocks, whether or not the entries are described alike`() {
        val twice = TrialDraft.of(
            listOf(
                SessionSet(exerciseId = 1, exerciseName = "Bench Press", exercisePosition = 0, setIndex = 0, reps = 8, done = true),
                SessionSet(exerciseId = 2, exerciseName = "Plank", exercisePosition = 1, setIndex = 0, reps = 0, durationSec = 40, done = true),
                SessionSet(exerciseId = 1, exerciseName = "Bench Press", exercisePosition = 2, setIndex = 0, reps = 5, done = true),
                SessionSet(exerciseId = 1, exerciseName = "Bench Press", exercisePosition = 3, setIndex = 0, reps = 4, modifiers = "paused", done = true),
            ),
        )
        assertEquals(listOf(1L, 2L, 1L, 1L), twice.blocks.map { it.exerciseId })
        assertEquals(listOf(8, 0, 5, 4), twice.blocks.map { it.sets.single().reps })
        assertEquals(listOf("", "", "", "paused"), twice.blocks.map { it.modifiers })
    }

    @Test
    fun `added activity and grade sets keep all metric figures`() {
        val activity = TrialDraft.of(listOf(SessionSet(
            exerciseId = 4, exerciseName = "Run", exercisePosition = 0, setIndex = 0,
            reps = 0, durationSec = 425, distanceM = 1_500.0, done = true,
        )))
        val grade = TrialDraft.of(listOf(SessionSet(
            exerciseId = 5, exerciseName = "Boulder", exercisePosition = 0, setIndex = 0,
            reps = 3, grade = "Blue 6B", done = true,
        )))

        assertEquals(425, activity.addSet(0).blocks.single().sets.last().durationSec)
        assertEquals(1_500.0, activity.addSet(0).blocks.single().sets.last().distanceM!!, 0.0)
        assertEquals("Blue 6B", grade.addSet(0).blocks.single().sets.last().grade)
    }

    @Test
    fun `swapping into an activity clears obsolete rep counts`() {
        val timed = Exercise(id = 4, name = "Yoga", muscleGroup = MuscleGroup.CORE, isWeighted = false, metric = ExerciseMetric.DURATION)
        val swapped = draft.swapExercise(0, bench, timed).blocks[0].sets
        assertEquals(listOf(0, 0), swapped.map { it.reps })
    }



}
