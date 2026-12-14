package com.ironvellum.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The per-exercise history screen reports these numbers back as a record of
 * training, so each one has to mean what it says: skipped sets must not inflate
 * a total, a bodyweight movement must be credited with the body it moved, and
 * "heaviest" must not be decided by rep count.
 */
class ExerciseHistoryCalculatorTest {
    @Test
    fun `assisted history uses net load and requires bodyweight`() {
        val exercise = Exercise(name = "Assisted Pull-up", muscleGroup = MuscleGroup.PULL, isWeighted = true)
        val rows = listOf(row(1, 1, reps = 5, weightKg = 70.0), row(2, 2, reps = 5, weightKg = 60.0))
        val history = ExerciseHistoryCalculator.build(exercise, rows, 80.0)
        assertEquals(150.0, history.totalVolumeKg!!, 0.0)
        assertTrue(history.entries[1].e1rmKg!! > history.entries[0].e1rmKg!!)
        assertEquals(60.0, history.heaviestWeightKg!!, 0.0)
        val zero = ExerciseHistoryCalculator.build(exercise, listOf(row(1, 1, reps = 5, weightKg = 0.0)), 80.0)
        assertEquals(400.0, zero.totalVolumeKg!!, 0.0)
        assertEquals(ProgramRules.e1rm(80.0, 5), zero.entries.single().e1rmKg!!, 0.0001)
        val unknown = ExerciseHistoryCalculator.build(exercise, rows, null)
        assertNull(unknown.totalVolumeKg)
        assertTrue(unknown.entries.all { it.e1rmKg == null })
        assertTrue(unknown.series.isEmpty())
        val partial = ExerciseHistoryCalculator.build(exercise, rows + row(3, 3, reps = 5, weightKg = null), 80.0)
        assertEquals(listOf(1L, 2L), partial.series.map { it.atMs })
        assertNull(partial.totalVolumeKg)
    }

    @Test
    fun `heaviest assisted setting and estimated peak can differ or coincide`() {
        val exercise = Exercise(name = "Assisted Pull-up", muscleGroup = MuscleGroup.PULL, isWeighted = true)
        val heavy = row(1, 1, setIndex = 0, reps = 1, weightKg = 60.0)
        val peak = row(1, 1, setIndex = 1, reps = 12, weightKg = 65.0)
        val different = ExerciseHistoryCalculator.build(exercise, listOf(heavy, peak), 80.0)
        assertEquals(60.0, different.heaviestWeightKg!!, 0.0)
        assertEquals(1, different.heaviestReps)
        assertEquals(65.0, different.peak!!.weightKg!!, 0.0)
        assertEquals(12, different.peak!!.reps)
        val same = ExerciseHistoryCalculator.build(exercise, listOf(heavy), 80.0)
        assertEquals(same.heaviestWeightKg, same.peak!!.weightKg)
        assertEquals(same.heaviestReps, same.peak!!.reps)
    }

    @Test
    fun `negative external load stays in history but cannot invent volume or a peak`() {
        val bench = Exercise(name = "Bench Press", muscleGroup = MuscleGroup.PUSH, isWeighted = true)
        val invalid = row(1, 1, reps = 5, weightKg = -20.0)
        val history = ExerciseHistoryCalculator.build(bench, listOf(invalid), 80.0)
        assertEquals(-20.0, history.entries.single().weightKg!!, 0.0)
        assertNull(history.totalVolumeKg)
        assertNull(history.entries.single().e1rmKg)
        assertNull(history.peak)
        assertNull(history.heaviestWeightKg)
        assertTrue(history.series.isEmpty())
        val valid = ExerciseHistoryCalculator.build(bench, listOf(row(2, 2, reps = 5, weightKg = 100.0)), 80.0)
        assertEquals(500.0, valid.totalVolumeKg!!, 0.0)
        assertTrue(valid.entries.single().e1rmKg!! > 0.0)
        assertNull(ExerciseHistoryCalculator.build(bench, listOf(invalid, row(2, 2, reps = 5, weightKg = 100.0)), 80.0).totalVolumeKg)
        val body = Exercise(name = "Pull-up", muscleGroup = MuscleGroup.PULL, isWeighted = false)
        val signed = ExerciseHistoryCalculator.build(body, listOf(invalid), 80.0)
        assertEquals(-20.0, signed.entries.single().weightKg!!, 0.0)
    }

    @Test
    fun `deload rows stay in history but cannot become the peak`() {
        val normal = row(1, 1, reps = 5, weightKg = 100.0)
        val deload = row(2, 2, reps = 12, weightKg = 100.0, deload = true)
        val history = ExerciseHistoryCalculator.build(pullUp, listOf(normal, deload), 80.0)
        assertEquals(2, history.completedSets)
        assertEquals(5, history.peak!!.reps)
    }

    private val pullUp = Exercise(id = 1, name = "Pull-up", muscleGroup = MuscleGroup.PULL, isWeighted = true)

    private fun row(
        sessionId: Long,
        atMs: Long,
        setIndex: Int = 1,
        reps: Int,
        weightKg: Double?,
        done: Boolean = true,
        deload: Boolean = false,
    ) = ExerciseSetRow(
        sessionId = sessionId,
        atMs = atMs,
        setIndex = setIndex,
        reps = reps,
        weightKg = weightKg,
        modifiers = "",
        done = done,
        deload = deload,
    )

    @Test
    fun `no logged sets reads as empty rather than zeroed history`() {
        val history = ExerciseHistoryCalculator.build(pullUp, emptyList(), bodyweightKg = 80.0)

        assertTrue(history.isEmpty)
        assertEquals(0, history.sessions)
        assertNull("nothing lifted is unknown volume, not a confident 0 kg", history.totalVolumeKg)
        assertNull("never trained is not 'last trained today'", history.daysSinceLast)
        assertNull(history.heaviestWeightKg)
    }

    @Test
    fun `skipped sets count towards nothing`() {
        val rows = listOf(
            row(sessionId = 1, atMs = DAY, reps = 10, weightKg = 20.0, done = true),
            // Planned but never performed: present in the log, absent from every total.
            row(sessionId = 1, atMs = DAY, setIndex = 2, reps = 99, weightKg = 100.0, done = false),
        )

        val history = ExerciseHistoryCalculator.build(pullUp, rows, bodyweightKg = 80.0)

        assertEquals(1, history.completedSets)
        assertEquals(10, history.totalReps)
        assertEquals(200.0, history.totalVolumeKg!!, 1e-9)
        assertEquals(20.0, history.heaviestWeightKg!!, 1e-9)
        // The skipped set is still visible in the log itself.
        assertEquals(2, history.entries.size)
    }

    @Test
    fun `a bodyweight set is credited with the body it moved`() {
        val rows = listOf(row(sessionId = 1, atMs = DAY, reps = 10, weightKg = null))

        val history = ExerciseHistoryCalculator.build(pullUp, rows, bodyweightKg = 80.0)

        // 10 reps of 80 kg is 800 kg moved, not 0.
        assertEquals(800.0, history.totalVolumeKg!!, 1e-9)
        // bestSetLoadKg is ADDED weight, not the resolved load: null says
        // "bodyweight" so the explorer prints BW instead of printing the
        // lifter's own mass as though he had hung it from a belt.
        assertNull(history.bestSetLoadKg)
        assertNull(history.heaviestWeightKg)
    }

    @Test
    fun `unknown bodyweight reports unknown volume rather than zero`() {
        val rows = listOf(row(sessionId = 1, atMs = DAY, reps = 10, weightKg = null))

        val history = ExerciseHistoryCalculator.build(pullUp, rows, bodyweightKg = null)

        // The set happened and the reps are real; only the load is unknown.
        // Reporting 0 kg claimed the lifter moved nothing.
        assertNull("no weigh-in means the load is unknown, not zero", history.totalVolumeKg)
        assertEquals(1, history.completedSets)
        assertEquals(10, history.totalReps)
    }

    @Test
    fun `heaviest is decided by load first and reps only to break a tie`() {
        val rows = listOf(
            // 30 x 10 kg = 300 kg of work: the biggest set, at the lightest load.
            row(sessionId = 1, atMs = DAY, reps = 30, weightKg = 10.0),
            row(sessionId = 1, atMs = DAY, setIndex = 2, reps = 3, weightKg = 25.0),
            row(sessionId = 1, atMs = DAY, setIndex = 3, reps = 5, weightKg = 25.0),
        )

        val history = ExerciseHistoryCalculator.build(pullUp, rows, bodyweightKg = 80.0)

        // 25 kg beats any amount of 10 kg, and among the 25s the 5-rep set wins.
        assertEquals(25.0, history.heaviestWeightKg!!, 1e-9)
        assertEquals(5, history.heaviestReps)
        // Best set asks a different question — most work in one set — so the
        // light high-rep set takes it. Conflating the two would make the
        // screen report the same set twice under different headings.
        assertEquals(30, history.bestSetReps)
        assertEquals(10.0, history.bestSetLoadKg!!, 1e-9)
    }

    @Test
    fun `sessions are counted once and charted in time order`() {
        val rows = listOf(
            row(sessionId = 2, atMs = 5 * DAY, reps = 6, weightKg = 15.0),
            row(sessionId = 1, atMs = DAY, reps = 5, weightKg = 10.0),
            row(sessionId = 1, atMs = DAY, setIndex = 2, reps = 4, weightKg = 10.0, done = false),
            row(sessionId = 2, atMs = 5 * DAY, setIndex = 2, reps = 6, weightKg = 15.0),
        )

        val history = ExerciseHistoryCalculator.build(pullUp, rows, bodyweightKg = 80.0)

        assertEquals(2, history.sessions)
        assertEquals(listOf(DAY, 5 * DAY), history.series.map { it.atMs })
        // Per point, only performed reps: session 1 logged 5, not 9.
        assertEquals(listOf(5, 12), history.series.map { it.totalReps })
        assertEquals(DAY, history.firstLoggedAtMs)
        assertEquals(5 * DAY, history.lastLoggedAtMs)
    }

    @Test
    fun `days since last training counts whole days from the newest set`() {
        val rows = listOf(row(sessionId = 1, atMs = 10 * DAY, reps = 5, weightKg = 10.0))

        val history = ExerciseHistoryCalculator.build(
            pullUp,
            rows,
            bodyweightKg = 80.0,
            nowMs = 10 * DAY + 3 * DAY + DAY / 2,
        )

        // Three and a half days away is three days, not four.
        assertEquals(3L, history.daysSinceLast)
    }

    private companion object {
        const val DAY = 86_400_000L
    }
}
