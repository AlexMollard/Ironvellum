package com.ironvellum.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SetRecordsTest {
    @Test
    fun `assisted records improve with less assistance and remain separate`() {
        val history = listOf(
            session(1, 1000) to listOf(set("Assisted Pull-up", 1, 5, 70.0), set("Pull-up", 1, 5)),
            session(2, 2000) to listOf(set("Assisted Pull-up", 1, 5, 60.0)),
        )
        val records = records(history, bwAt)
        assertEquals(60.0, records["assisted pull-up" to 1]!!.weightKg!!, 0.0)
        assertNull(records["pull-up" to 1]!!.weightKg)
        assertTrue(delta(records, "Assisted Pull-up", 1, 5, 50.0, bw).isRecord)
        assertNull(records(history, { 0.0 })["assisted pull-up" to 1])
    }

    @Test
    fun `manual deload workouts never replace records`() {
        val normal = session(1, 1000) to listOf(set(setIndex = 1, reps = 5, weightKg = 100.0))
        val deload = session(2, 2000).copy(deload = true) to listOf(set(setIndex = 1, reps = 20, weightKg = 100.0))
        val records = records(listOf(normal, deload), bwAt)
        assertEquals(5, records["pull-up" to 1]!!.reps)
    }

    private val bw = 80.0
    private val sex = Sex.MALE

    // Constant time-aware lookup: every session scored with `bw`.
    private val bwAt: (Long) -> Double = { _ -> bw }

    private fun records(
        history: List<Pair<WorkoutSession, List<SessionSet>>>,
        bodyweightAt: (Long) -> Double,
        excludeSessionId: Long? = null,
        exerciseOf: (SessionSet) -> Exercise? = CatalogueFixture.ofSet,
    ) = SetRecords.records(history, bodyweightAt, sex, excludeSessionId, exerciseOf = exerciseOf)

    private fun delta(
        records: Map<Pair<String, Int>, SetRecords.Record>,
        name: String,
        setIndex: Int,
        reps: Int,
        weightKg: Double?,
        bodyweightKg: Double,
        bestEarlierThisWorkout: Double? = null,
    ) = SetRecords.delta(
        records, CatalogueFixture.exercise(name), name, setIndex, reps, weightKg, bodyweightKg, sex,
        bestEarlierThisWorkout = bestEarlierThisWorkout,
    )

    private fun score(name: String, reps: Int, weightKg: Double?, bodyweightKg: Double) =
        SetRecords.score(CatalogueFixture.exercise(name), name, reps, weightKg, bodyweightKg, isHold = false, sex = sex)

    private fun session(id: Long, startedAtMs: Long) = WorkoutSession(
        id = id,
        label = "s$id",
        startedAtMs = startedAtMs,
        completedAtMs = startedAtMs + 3_600_000,
    )

    private fun set(
        name: String = "Pull-up",
        setIndex: Int,
        reps: Int,
        weightKg: Double? = null,
        done: Boolean = true,
    ) = SessionSet(
        exerciseId = 1L,
        exerciseName = name,
        setIndex = setIndex,
        reps = reps,
        weightKg = weightKg,
        done = done,
    )

    @Test
    fun set3IsJudgedAgainstSet3RecordNotSet1() {
        // Set 1 history is far stronger; set 3 history is weak.
        val history = listOf(
            session(1, 1_000) to listOf(
                set(setIndex = 1, reps = 12),
                set(setIndex = 3, reps = 4),
            ),
        )
        val records = records(history, bwAt)
        val delta = delta(records, "Pull-up", setIndex = 3, reps = 5, weightKg = null, bodyweightKg = bw)
        // 5 bodyweight reps beats the 4-rep set-3 record even though set 1 did 12.
        assertTrue("5 reps should beat the 4-rep set-3 record", delta.isRecord)
        assertEquals(records[("pull-up" to 3)]!!.score, delta.record!!.score, 1e-9)
        assertTrue(delta.deltaScore > 0.0)
    }

    @Test
    fun untickedSetsNeverBecomeRecords() {
        val history = listOf(
            session(1, 1_000) to listOf(set(setIndex = 1, reps = 20, done = false)),
        )
        val records = records(history, bwAt)
        assertNull("done=false sets must not count", records["pull-up" to 1])
        val delta = delta(records, "pull-up", setIndex = 1, reps = 1, weightKg = null, bodyweightKg = bw)
        assertFalse("nothing on record, so nothing to beat", delta.isRecord)
        assertNull(delta.record)
    }

    @Test
    fun excludeSessionIdDropsThatSessionBeforeComputing() {
        val history = listOf(
            session(1, 1_000) to listOf(set(setIndex = 1, reps = 10)),
        )
        val records = records(history, bwAt, excludeSessionId = 1L)
        assertNull(records["pull-up" to 1])
        // The session being logged is not the record it is judged against.
        val delta = delta(records, "pull-up", setIndex = 1, reps = 10, weightKg = null, bodyweightKg = bw)
        assertFalse(delta.isRecord)
        assertNull(delta.record)
    }

    @Test
    fun firstEverAttemptAtSetPositionIsNotAPrItStartsTheRecord() {
        val delta = delta(emptyMap(), "Deadlift", setIndex = 3, reps = 5, weightKg = 100.0, bodyweightKg = bw)
        assertNull(delta.record)
        assertEquals(0.0, delta.deltaScore, 1e-9)
        assertEquals(0.0, delta.deltaFraction, 1e-9)
        assertFalse("a first-ever set has no prior record to beat", delta.isRecord)
        assertTrue(delta.score > 0.0)
    }

    @Test
    fun aSetThatOnlyMatchesAnEarlierSetOfThisWorkoutIsNotAPr() {
        // Set 2 and set 3 each have a weak history; today set 2 did 10 at +12.5.
        val history = listOf(
            session(1, 1_000) to listOf(
                set(setIndex = 2, reps = 6, weightKg = 12.5),
                set(setIndex = 3, reps = 6, weightKg = 12.5),
            ),
        )
        val records = records(history, bwAt)
        val set2Today = score("Pull-up", 10, 12.5, bw)
        val set2 = delta(records, "Pull-up", setIndex = 2, reps = 10, weightKg = 12.5, bodyweightKg = bw)
        assertTrue("set 2 beats its record and nothing came before it today", set2.isRecord)
        val repeat = delta(records, "Pull-up", setIndex = 3, reps = 10, weightKg = 12.5, bodyweightKg = bw, bestEarlierThisWorkout = set2Today)
        assertTrue("the repeat still beats its own set-3 record", repeat.deltaScore > 0.0)
        assertFalse("a repeat of set 2 must not be a second PR", repeat.isRecord)
        val better = delta(records, "Pull-up", setIndex = 3, reps = 11, weightKg = 12.5, bodyweightKg = bw, bestEarlierThisWorkout = set2Today)
        assertTrue("beating both history and set 2 is a PR", better.isRecord)
    }

    @Test
    fun exactTieIsNotANewRecord() {
        val history = listOf(
            session(1, 1_000) to listOf(set(setIndex = 2, reps = 8)),
        )
        val records = records(history, bwAt)
        val delta = delta(records, "pull-up", setIndex = 2, reps = 8, weightKg = null, bodyweightKg = bw)
        assertFalse("exact tie must not be a record", delta.isRecord)
        assertEquals(0.0, delta.deltaScore, 1e-9)
        assertEquals(0.0, delta.deltaFraction, 1e-9)
    }

    @Test
    fun caseAndWhitespaceInExerciseNameResolveToSameRecord() {
        val history = listOf(
            session(1, 1_000) to listOf(set(name = "  PULL-UP ", setIndex = 1, reps = 10)),
        )
        val records = records(history, bwAt)
        // Attempt uses different casing/whitespace; must still hit the record.
        val delta = delta(records, "pull-Up", setIndex = 1, reps = 9, weightKg = null, bodyweightKg = bw)
        assertEquals(records["pull-up" to 1]!!.score, delta.record!!.score, 1e-9)
        assertFalse(delta.isRecord)
    }

    @Test
    fun earlierSessionWinsAScoreTie() {
        val history = listOf(
            session(1, 1_000) to listOf(set(setIndex = 1, reps = 10)),
            session(2, 2_000) to listOf(set(setIndex = 1, reps = 10)),
        )
        val records = records(history, bwAt)
        val record = records["pull-up" to 1]!!
        assertEquals("tie on score keeps the earlier session", 1L, record.sessionId)
        assertEquals(1_000, record.achievedAtMs)
    }

    @Test
    fun bodyweightSetCanOutscoreLightlyWeightedSet() {
        // Heavier weighted set with fewer reps vs a bodyweight set with more reps.
        val history = listOf(
            session(1, 1_000) to listOf(set(setIndex = 1, reps = 3, weightKg = 2.5)),
        )
        val records = records(history, bwAt)
        // 10 strict pull-ups stand higher than 3 at +2.5 kg and carry more volume.
        val delta = delta(records, "pull-up", setIndex = 1, reps = 10, weightKg = null, bodyweightKg = bw)
        assertTrue("10 bodyweight reps must outscore 3 reps at +2.5kg", delta.isRecord)
        assertTrue(delta.deltaScore > 0.0)
        assertTrue(delta.deltaFraction > 0.0)
    }

    @Test
    fun zeroRecordScoreYieldsZeroFractionWithoutNaN() {
        // A record with score 0 can only come from a degenerate bodyweight; force
        // it via the map directly — deltaFraction must be 0.0, never NaN.
        val record = SetRecords.Record(
            exerciseName = "pull-up",
            setIndex = 1,
            score = 0.0,
            reps = 5,
            weightKg = null,
            achievedAtMs = 1_000,
            sessionId = 1L,
        )
        val delta = delta(mapOf(("pull-up" to 1) to record), "pull-up", setIndex = 1, reps = 5, weightKg = null, bodyweightKg = bw)
        assertEquals(0.0, delta.deltaFraction, 1e-9)
        assertFalse(delta.deltaFraction.isNaN())
    }

    @Test
    fun outOfOrderHistoryStillKeepsEarliestTie() {
        // History list given newest-first must not flip which tie wins.
        val history = listOf(
            session(2, 2_000) to listOf(set(setIndex = 1, reps = 10)),
            session(1, 1_000) to listOf(set(setIndex = 1, reps = 10)),
        )
        val records = records(history, bwAt)
        assertEquals(1L, records["pull-up" to 1]!!.sessionId)
    }

    private fun stat(takenAtMs: Long, weightKg: Double) =
        StatEntry(id = 0, takenAtMs = takenAtMs, weightKg = weightKg, heightCm = 175.0, bodyFatPct = null)

    @Test
    fun recordKeepsItsEarnedScoreAfterLaterWeightLoss() {
        // A 60 kg bench earned at 80 kg; the lifter then drops to 70 kg, where the same bar stands higher. The
        // record keeps the 80 kg score, or every weigh-in would restate what was earned.
        val earned = score("Bench Press", 5, 60.0, 80.0)
        val stats = listOf(stat(500, 80.0), stat(5_000, 70.0))
        val history = listOf(
            session(1, 1_000) to listOf(set(name = "Bench Press", setIndex = 1, reps = 5, weightKg = 60.0)),
        )
        val records = records(history, SetRecords.bodyweightLookup(stats))
        assertEquals(earned, records["bench press" to 1]!!.score, 1e-9)
        assertNotEquals(earned, score("Bench Press", 5, 60.0, 70.0), 1e-6)
        val delta = delta(records, "Bench Press", setIndex = 1, reps = 5, weightKg = 60.0, bodyweightKg = 70.0)
        assertEquals(earned, delta.record!!.score, 1e-9)
    }

    @Test
    fun setBeforeAnyWeighInUsesEarliestReading() {
        val stats = listOf(stat(1_000, 75.0), stat(2_000, 80.0))
        val lookup = SetRecords.bodyweightLookup(stats)
        assertEquals(75.0, lookup(500), 1e-9)
        val history = listOf(session(1, 500) to listOf(set(name = "Bench Press", setIndex = 1, reps = 10, weightKg = 60.0)))
        val records = records(history, SetRecords.bodyweightLookup(stats))
        assertEquals(score("Bench Press", 10, 60.0, 75.0), records["bench press" to 1]!!.score, 1e-9)
    }

    @Test
    fun noStatReadingsFallsBackWithoutThrowing() {
        val lookup = SetRecords.bodyweightLookup(emptyList(), fallbackKg = 80.0)
        assertEquals(80.0, lookup(1_000), 1e-9)
        val history = listOf(session(1, 1_000) to listOf(set(setIndex = 1, reps = 10)))
        val records = records(history, lookup)
        assertEquals(score("pull-up", 10, null, 80.0), records["pull-up" to 1]!!.score, 1e-9)
        // Default fallback 0.0 must not throw either (score is 0, delta pins fraction).
        val zero = records(history, SetRecords.bodyweightLookup(emptyList()))
        val delta = delta(zero, "pull-up", setIndex = 1, reps = 10, weightKg = null, bodyweightKg = bw)
        assertEquals(0.0, delta.deltaFraction, 1e-9)
        assertFalse(delta.deltaFraction.isNaN())
    }

    @Test
    fun unsortedStatsStillResolveCorrectReading() {
        val stats = listOf(stat(4_000, 70.0), stat(1_000, 85.0), stat(2_500, 80.0))
        val lookup = SetRecords.bodyweightLookup(stats)
        assertEquals(85.0, lookup(1_000), 1e-9)
        assertEquals(80.0, lookup(2_500), 1e-9)
        assertEquals(80.0, lookup(3_999), 1e-9)
        assertEquals(70.0, lookup(9_999), 1e-9)
    }

    @Test
    fun liveAttemptIsScoredWithTodaysBodyweight() {
        // Documented asymmetry: delta() takes the concrete current bodyweight,
        // so an attempt today at 70 kg scores at 70 kg even though the
        // record was earned at 80 kg.
        val stats = listOf(stat(1_000, 80.0), stat(5_000, 70.0))
        val history = listOf(
            session(1, 1_000) to listOf(set(name = "Bench Press", setIndex = 1, reps = 5, weightKg = 60.0)),
        )
        val records = records(history, SetRecords.bodyweightLookup(stats))
        val delta = delta(records, "Bench Press", setIndex = 1, reps = 5, weightKg = 60.0, bodyweightKg = 70.0)
        assertEquals(score("Bench Press", 5, 60.0, 70.0), delta.score, 1e-9)
    }

    /**
     * A climbing set carries its ATTEMPT COUNT in the reps column, so scoring
     * it through the strength path minted a bodyweight-rep record: seven
     * attempts read as seven pull-ups. Lifting in the same history must still
     * record normally, or the guard has simply turned records off.
     */
    @Test
    fun `an activity set sets no strength record while lifting in the same history still does`() {
        val history = listOf(
            session(1, 1_000) to listOf(
                set(name = "Bouldering", setIndex = 0, reps = 7),
                set(name = "Pull-up", setIndex = 0, reps = 5),
            ),
        )
        val records = records(history, bwAt) { s ->
            CatalogueFixture.exercise(
                s.exerciseName,
                if (s.exerciseName == "Bouldering") ExerciseMetric.ATTEMPTS_GRADE else ExerciseMetric.REPS,
            )
        }
        assertNull("attempts are not a strength record", records["bouldering" to 0])
        assertEquals(score("pull-up", 5, null, bw), records.getValue("pull-up" to 0).score, 1e-9)
    }

    @Test
    fun `a set whose catalogue row is unknown sets no record`() {
        val history = listOf(session(1, 1_000) to listOf(set(setIndex = 0, reps = 5)))
        assertTrue(records(history, bwAt) { null }.isEmpty())
    }

    @Test
    fun recordsOfOneMovementAreTheFullHistorysRecordsForThatMovement() {
        fun lift(exerciseId: Long, name: String, index: Int, reps: Int, kg: Double?, modifiers: String = "") = SessionSet(
            exerciseId = exerciseId, exerciseName = name, setIndex = index, reps = reps, weightKg = kg,
            modifiers = modifiers, done = true,
        )
        val history = listOf(
            session(1, 1_000) to listOf(
                lift(1, "Bench Press", 0, 8, 60.0), lift(1, "Bench Press", 1, 6, 65.0),
                lift(2, "Back Squat", 0, 5, 100.0), lift(3, "Pull-up", 0, 8, null),
            ),
            // Another casing of the same name, a variation, and a trailing space: one movement as the keys see it.
            session(2, 2_000) to listOf(
                lift(1, "bench press", 0, 8, 62.5), lift(1, "Bench Press ", 1, 6, 67.5),
                lift(1, "Bench Press", 0, 8, 50.0, "Incline"), lift(2, "Back Squat", 0, 5, 110.0),
            ),
            session(3, 3_000) to listOf(lift(2, "Back Squat", 0, 5, 120.0)),
        )
        val full = records(history, bwAt)
        val own = SetRecords.recordsOf("Bench Press", history, bwAt, sex, CatalogueFixture.ofSet)
        val expected = full.filterKeys { it.first.startsWith("bench press") }
        assertTrue("the fixture must have bench records", expected.isNotEmpty())
        assertEquals(expected, own)
        assertTrue("no other lift is scored", own.keys.none { it.first.startsWith("back squat") || it.first.startsWith("pull-up") })
    }
}
