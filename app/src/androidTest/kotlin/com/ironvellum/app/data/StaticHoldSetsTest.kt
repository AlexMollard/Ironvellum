package com.ironvellum.app.data

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.ironvellum.app.data.db.SessionEntity
import com.ironvellum.app.domain.ExerciseMetric
import com.ironvellum.app.domain.StrengthIndex
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Static holds are measured in seconds, and those seconds live in
 * `durationSec`. Two failures this pins, both of which silently destroyed
 * data before:
 *
 *  1. `updateSet` took `durationSec`/`distanceM`/`grade` as parameters
 *     defaulting to null and wrote them, while its only caller passed four
 *     arguments — so ticking a set's checkbox erased its seconds, distance
 *     and climbing grade.
 *  2. A hold catalogued as REPS put its seconds in the reps column, where
 *     XP, the strength score, personal records and rep-count titles all read
 *     them as repetitions.
 */
@RunWith(AndroidJUnit4::class)
class StaticHoldSetsTest {

    private lateinit var db: IronvellumDatabase
    private lateinit var repo: Repository

    @Before
    fun setUp() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        SeededDb.fresh(context, TEST_DB)
        db = IronvellumDatabase.create(context, TEST_DB)
        repo = Repository(db)
        repo.ensureSeeded()
    }

    @After
    fun tearDown() {
        db.close()
        InstrumentationRegistry.getInstrumentation().targetContext.deleteDatabase(TEST_DB)
    }

    private suspend fun newSession(): Long = db.sessionDao().insertSession(
        SessionEntity(
            presetId = null,
            label = "Holds",
            startedAtMs = System.currentTimeMillis() - 600_000L,
            completedAtMs = null,
            xpAwarded = 0,
            strengthScore = 0,
            title = "",
            note = "",
            privateNote = "",
        ),
    )

    private suspend fun holdExercise() =
        db.exerciseDao().observeAll().first().first { it.name == "Hollow Hold" }

    private suspend fun repExercise() =
        db.exerciseDao().observeAll().first().first { it.name == "Handstand Push-up" }

    /** The catalogue itself must state that a hold is timed. */
    @Test
    fun seedMarksStaticHoldsAsHoldMetric() = runBlocking {
        assertEquals(ExerciseMetric.HOLD.name, holdExercise().metric)
        assertEquals(ExerciseMetric.HOLD.name, db.exerciseDao().observeAll().first()
            .first { it.name == "L-sit" }.metric)
        assertEquals(ExerciseMetric.REPS.name, repExercise().metric)
    }

    /**
     * The clobber. Ticking a hold's checkbox goes through the counted path,
     * which must leave the seconds alone.
     */
    @Test
    fun tickingASetDoesNotEraseItsSeconds() = runBlocking {
        val sessionId = newSession()
        repo.addExtraSet(sessionId, holdExercise().id, reps = 0, weightKg = null, modifiers = "", durationSec = 45)
        val set = db.sessionDao().setsFor(sessionId).first()
        assertEquals(45, set.durationSec)

        repo.updateSet(set.id, reps = set.reps, weightKg = null, done = true)

        val after = db.sessionDao().setById(set.id)!!
        assertTrue("the tick must land", after.done)
        assertNotNull("ticking must not erase the seconds", after.durationSec)
        assertEquals(45, after.durationSec)
    }

    /** Editing a hold writes seconds, and never puts them back in reps. */
    @Test
    fun editingAHoldWritesSecondsAndLeavesRepsAtZero() = runBlocking {
        val sessionId = newSession()
        repo.addExtraSet(sessionId, holdExercise().id, reps = 0, weightKg = null, modifiers = "", durationSec = 30)
        val set = db.sessionDao().setsFor(sessionId).first()

        repo.updateHoldSet(set.id, seconds = 75, weightKg = 5.0, done = true)

        val after = db.sessionDao().setById(set.id)!!
        assertEquals(75, after.durationSec)
        assertEquals("a hold has no repetitions", 0, after.reps)
        assertEquals(5.0, after.weightKg!!, 0.001)
    }

    /**
     * The headline bug, end to end: 60 seconds of a tier-I hold must not
     * out-earn a hard set, in XP or in strength score. Before the fix the
     * hold was the most lucrative thing in the app.
     */
    @Test
    fun aMinuteOfHoldingScoresFarUnderAHardSet() = runBlocking {
        repo.addStat(weightKg = 80.0, bodyFatPct = null)

        val holdSession = newSession()
        repo.addExtraSet(holdSession, holdExercise().id, reps = 0, weightKg = null, modifiers = "", durationSec = 60)
        db.sessionDao().setsFor(holdSession).forEach {
            repo.updateHoldSet(it.id, seconds = 60, weightKg = null, done = true)
        }
        val holdResult = repo.completeSession(holdSession)

        val repSession = newSession()
        repo.addExtraSet(repSession, repExercise().id, reps = 5, weightKg = null, modifiers = "")
        db.sessionDao().setsFor(repSession).forEach {
            repo.updateSet(it.id, reps = 5, weightKg = null, done = true)
        }
        val repResult = repo.completeSession(repSession)
        assertTrue(
            "60s hold paid ${holdResult.xpAwarded} XP; 5 HSPU paid ${repResult.xpAwarded}",
            holdResult.xpAwarded < repResult.xpAwarded,
        )
        // The claim is about the unit: the hold is scored on its seconds, with a minute
        // counted as twelve rep-equivalents of volume, never as sixty repetitions.
        val row = holdExercise()
        fun scored(reps: Int, seconds: Int?) = StrengthIndex.sessionScore(
            listOf(StrengthIndex.Effort(row.name, reps, seconds, null, com.ironvellum.app.domain.MuscleGroup.valueOf(row.muscleGroup), row.isWeighted)),
            80.0,
            com.ironvellum.app.domain.Sex.MALE,
        )!!
        assertEquals("a minute must score on its seconds", scored(0, 60), holdResult.strengthScore)
        assertTrue(
            "and below the ${scored(60, null)} the reps column used to give it",
            holdResult.strengthScore < scored(60, null),
        )
        assertTrue("a hold must still be worth something", holdResult.xpAwarded > 0)
    }

    /** A hold contributes seconds, never reps, to what the app reports. */
    @Test
    fun aCompletedHoldReportsNoRepetitions() = runBlocking {
        val sessionId = newSession()
        repo.addExtraSet(sessionId, holdExercise().id, reps = 0, weightKg = null, modifiers = "", durationSec = 45)
        db.sessionDao().setsFor(sessionId).forEach {
            repo.updateHoldSet(it.id, seconds = 45, weightKg = null, done = true)
        }
        repo.completeSession(sessionId)

        val sets = repo.observeHistory().first().first { it.first.id == sessionId }.second
        assertEquals(1, sets.size)
        assertEquals("its figure is seconds", 45, sets.first().durationSec)
        assertEquals("and not repetitions", 0, sets.first().reps)
    }

    /** A counted movement must be untouched by any of this. */
    @Test
    fun countedSetsStillStoreRepsAndNoDuration() = runBlocking {
        val sessionId = newSession()
        repo.addExtraSet(sessionId, repExercise().id, reps = 6, weightKg = null, modifiers = "")
        val set = db.sessionDao().setsFor(sessionId).first()
        repo.updateSet(set.id, reps = 7, weightKg = null, done = true)

        val after = db.sessionDao().setById(set.id)!!
        assertEquals(7, after.reps)
        assertNull("a counted set gains no duration", after.durationSec)
    }

    private companion object {
        const val TEST_DB = "ironvellum-static-hold-test.db"
    }
}
