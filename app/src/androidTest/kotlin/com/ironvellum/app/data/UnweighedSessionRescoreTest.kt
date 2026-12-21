package com.ironvellum.app.data

import android.content.Context
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.ironvellum.app.data.db.SessionEntity
import com.ironvellum.app.domain.MuscleGroup
import com.ironvellum.app.domain.Sex
import com.ironvellum.app.domain.StrengthIndex
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * `StrengthIndex.sessionScore` needs a bodyweight, so a session completed
 * before the lifter's FIRST-EVER weigh-in used to bank `strengthScore = 0`
 * permanently — the strength was lifted and the ledger never saw it.
 *
 * `rescoreUnweighedSessions` now fills those in (and only those) from the
 * `addStat` / `ensureSeeded` paths. These tests pin the behaviours that make
 * the repair honest: unweighed lifting gets scored late, activity work
 * stays at zero, banked XP is never restated, and already-scored sessions are
 * never touched again — plus the formula-change restatement, which rewrites
 * EVERY completed session exactly once under the profile.scoringVersion
 * marker, then never again.
 */
@RunWith(AndroidJUnit4::class)
class UnweighedSessionRescoreTest {

    private lateinit var context: Context
    private lateinit var db: IronvellumDatabase
    private lateinit var repo: Repository

    @Before
    fun setUp() = runBlocking {
        context = InstrumentationRegistry.getInstrumentation().targetContext
        SeededDb.fresh(context, TEST_DB)
        db = IronvellumDatabase.create(context, TEST_DB)
        repo = Repository(db)
        repo.ensureSeeded()
    }

    @After
    fun tearDown() {
        db.close()
        context.deleteDatabase(TEST_DB)
    }

    /**
     * A barbell lift, so 60 kg × 8 stands at a different level on the men's and women's tables. A bodyweight row
     * with that much added load reaches its tree ceiling, which is the same for both sexes.
     */
    private val FIXTURE_LIFT = "Bench Press"

    private suspend fun seedSessionWithOneDoneSet(): Long {
        val exercise = db.exerciseDao().observeAll().first().first { it.name == FIXTURE_LIFT }
        val id = db.sessionDao().insertSession(
            SessionEntity(
                presetId = null,
                label = "Lifted before any weigh-in",
                startedAtMs = System.currentTimeMillis() - 600_000L,
                completedAtMs = null,
                xpAwarded = 0,
                strengthScore = 0,
                title = "",
                note = "",
                privateNote = "",
            ),
        )
        repo.addExtraSet(id, exercise.id, 8, 60.0, "")
        val set = db.sessionDao().setsFor(id).first()
        repo.updateSet(set.id, reps = 8, weightKg = 60.0, done = true)
        return id
    }

    private suspend fun lifetimeStrengthSum() =
        db.sessionDao().observeCompletedWithSets().first().sumOf { it.session.strengthScore.toLong() }

    private suspend fun completedAssistedSession(assistanceKg: Double?, mixed: Boolean = false): Long {
        val exercise = db.exerciseDao().observeAll().first().first { it.name == "Assisted Pull-up" }
        val id = db.sessionDao().insertSession(
            SessionEntity(
                presetId = null, label = "Assisted history", startedAtMs = System.currentTimeMillis() - 600_000L,
                completedAtMs = null, xpAwarded = 0, strengthScore = 0, title = "", note = "", privateNote = "Keep this note",
            ),
        )
        val setId = repo.addExtraSet(id, exercise.id, 5, assistanceKg, "")
        repo.updateSet(setId, reps = 5, weightKg = assistanceKg, done = true)
        if (mixed) {
            val other = db.exerciseDao().observeAll().first().first { it.name == "Bodyweight Squat" }
            val otherSet = repo.addExtraSet(id, other.id, 8, null, "")
            repo.updateSet(otherSet, reps = 8, weightKg = null, done = true)
        }
        repo.completeSession(id)
        return id
    }

    @Test
    fun versionTwoAssistedScoresRestateIncludingZeroWithoutChangingRawHistoryOrXp() = runBlocking {
        repo.addStat(weightKg = 80.0, bodyFatPct = 14.0)
        val positive = completedAssistedSession(70.0)
        val zero = completedAssistedSession(90.0)
        val before = listOf(positive, zero).associateWith { db.sessionDao().byId(it)!! }
        val setsBefore = listOf(positive, zero).associateWith { db.sessionDao().setsFor(it) }
        val xpBefore = db.profileDao().get()!!.totalXp
        db.profileDao().upsert(db.profileDao().get()!!.copy(scoringVersion = 2, lifetimeStrength = 1_998))
        listOf(positive, zero).forEach { id ->
            db.sessionDao().updateSession(db.sessionDao().byId(id)!!.copy(strengthScore = 999))
        }

        repo.ensureSeeded()

        val expected = StrengthIndex.sessionScore(
            listOf(StrengthIndex.Effort("Assisted Pull-up", 5, null, 70.0, MuscleGroup.PULL, isWeighted = true)), 80.0, Sex.MALE,
        )!!
        assertTrue(expected > 0)
        assertEquals(expected, db.sessionDao().byId(positive)!!.strengthScore)
        assertEquals(0, db.sessionDao().byId(zero)!!.strengthScore)
        assertEquals(expected.toLong(), db.profileDao().get()!!.lifetimeStrength)
        assertEquals(StrengthIndex.SCORING_VERSION, db.profileDao().get()!!.scoringVersion)
        assertEquals(xpBefore, db.profileDao().get()!!.totalXp)
        before.forEach { (id, session) ->
            val after = db.sessionDao().byId(id)!!
            assertEquals(session.xpAwarded, after.xpAwarded)
            assertEquals(session.privateNote, after.privateNote)
            assertEquals(setsBefore.getValue(id), db.sessionDao().setsFor(id))
        }
    }

    @Test
    fun unknownBodyweightDefersTheFormulaStampAndRepairsAfterMeasurementArrives() = runBlocking {
        val id = completedAssistedSession(70.0)
        val bankedXp = db.profileDao().get()!!.totalXp
        val raw = db.sessionDao().setsFor(id)
        db.sessionDao().updateSession(db.sessionDao().byId(id)!!.copy(strengthScore = 999))
        db.profileDao().upsert(db.profileDao().get()!!.copy(scoringVersion = 2, lifetimeStrength = 999))

        repo.ensureSeeded()

        assertEquals(999, db.sessionDao().byId(id)!!.strengthScore)
        assertEquals(999L, db.profileDao().get()!!.lifetimeStrength)
        assertEquals(2, db.profileDao().get()!!.scoringVersion)
        repo.addStat(weightKg = 80.0, bodyFatPct = 14.0)
        val repaired = db.sessionDao().byId(id)!!.strengthScore
        assertTrue(repaired > 0 && repaired < 999)
        assertEquals(repaired.toLong(), db.profileDao().get()!!.lifetimeStrength)
        assertEquals(StrengthIndex.SCORING_VERSION, db.profileDao().get()!!.scoringVersion)
        assertEquals(bankedXp, db.profileDao().get()!!.totalXp)
        assertEquals(raw, db.sessionDao().setsFor(id))
    }

    @Test
    fun unknownAssistancePreservesWholeHistoricalScoreUntilItCanBeComputed() = runBlocking {
        repo.addStat(80.0, null)
        val unknown = completedAssistedSession(null)
        val mixed = completedAssistedSession(null, mixed = true)
        val zero = completedAssistedSession(90.0)
        val known = completedAssistedSession(70.0)
        val ids = listOf(unknown, mixed, zero, known)
        val raw = ids.associateWith { db.sessionDao().setsFor(it) }
        val sessions = ids.associateWith { db.sessionDao().byId(it)!! }
        val xp = db.profileDao().get()!!.totalXp
        ids.forEach { db.sessionDao().updateSession(db.sessionDao().byId(it)!!.copy(strengthScore = 999)) }
        db.profileDao().upsert(db.profileDao().get()!!.copy(scoringVersion = 2, lifetimeStrength = 3996))

        repo.ensureSeeded()

        assertEquals(999, db.sessionDao().byId(unknown)!!.strengthScore)
        assertEquals(999, db.sessionDao().byId(mixed)!!.strengthScore)
        assertEquals(0, db.sessionDao().byId(zero)!!.strengthScore)
        val knownScore = StrengthIndex.sessionScore(
            listOf(StrengthIndex.Effort("Assisted Pull-up", 5, null, 70.0, MuscleGroup.PULL, isWeighted = true)), 80.0, Sex.MALE,
        )!!
        assertEquals(knownScore, db.sessionDao().byId(known)!!.strengthScore)
        assertEquals(1998L + knownScore, db.profileDao().get()!!.lifetimeStrength)
        assertEquals(2, db.profileDao().get()!!.scoringVersion)
        assertEquals(xp, db.profileDao().get()!!.totalXp)
        ids.forEach {
            assertEquals(raw.getValue(it), db.sessionDao().setsFor(it))
            assertEquals(sessions.getValue(it).xpAwarded, db.sessionDao().byId(it)!!.xpAwarded)
        }
    }

    @Test
    fun aLiftingSessionCompletedBeforeTheFirstWeighInIsScoredWhenOneArrives() = runBlocking {
        val id = seedSessionWithOneDoneSet()
        repo.completeSession(id)
        assertEquals(
            "no bodyweight on record, so the session must bank zero",
            0,
            db.sessionDao().byId(id)!!.strengthScore,
        )

        repo.addStat(weightKg = 82.5, bodyFatPct = 14.0)

        val rescored = db.sessionDao().byId(id)!!.strengthScore
        assertTrue(
            "the first weigh-in must backfill the strength the session earned, got $rescored",
            rescored > 0,
        )
        // The lifetime figure is recomputed as the sum, not nudged by a delta.
        assertEquals(lifetimeStrengthSum(), db.profileDao().get()!!.lifetimeStrength)
    }

    @Test
    fun anActivityOnlySessionStillReadsZeroAfterAWeighIn() = runBlocking {
        val exercise = db.exerciseDao().observeAll().first()
            .first { it.metric == "ATTEMPTS_GRADE" || it.metric == "DISTANCE_TIME" }
        val id = db.sessionDao().insertSession(
            SessionEntity(
                presetId = null,
                label = "Climb, not a lift",
                startedAtMs = System.currentTimeMillis() - 600_000L,
                completedAtMs = null,
                xpAwarded = 0,
                strengthScore = 0,
                title = "",
                note = "",
                privateNote = "",
            ),
        )
        val setId = repo.addExtraSet(id, exercise.id, 3, null, "")
        repo.updateActivitySet(
            setId = setId,
            reps = 3,
            durationSec = null,
            distanceM = null,
            grade = "V5",
            weightKg = null,
            done = true,
        )
        repo.completeSession(id)
        assertEquals(0, db.sessionDao().byId(id)!!.strengthScore)

        // An unscored LIFTING session alongside it, or the repair's own guard
        // query short-circuits on a database with nothing to repair and this
        // test passes without the activity filter ever being exercised.
        val lift = seedSessionWithOneDoneSet()
        repo.completeSession(lift)

        repo.addStat(weightKg = 82.5, bodyFatPct = 14.0)

        assertTrue(
            "the repair must actually have run, or this test proves nothing",
            db.sessionDao().byId(lift)!!.strengthScore > 0,
        )
        assertEquals(
            "a climb or a run scores zero honestly; the repair must not fabricate strength",
            0,
            db.sessionDao().byId(id)!!.strengthScore,
        )
        assertEquals(lifetimeStrengthSum(), db.profileDao().get()!!.lifetimeStrength)
    }

    @Test
    fun theWeighInDoesNotRestateTheXpTheSessionWasAwarded() = runBlocking {
        val id = seedSessionWithOneDoneSet()
        val paid = repo.completeSession(id)
        assertTrue("the fixture must have banked XP", paid.xpAwarded > 0)
        val xpBefore = db.profileDao().get()!!.totalXp

        repo.addStat(weightKg = 82.5, bodyFatPct = 14.0)

        assertEquals(
            "the rescore fills in strength only; banked XP is never revisited",
            paid.xpAwarded,
            db.sessionDao().byId(id)!!.xpAwarded,
        )
        assertEquals(xpBefore, db.profileDao().get()!!.totalXp)
    }

    @Test
    fun aSessionScoredAtCompletionIsNotDisturbedByALaterWeighIn() = runBlocking {
        repo.addStat(weightKg = 80.0, bodyFatPct = 14.0)
        val id = seedSessionWithOneDoneSet()
        repo.completeSession(id)
        val banked = db.sessionDao().byId(id)!!.strengthScore
        assertTrue("a weighed session must score at completion", banked > 0)
        val lifetimeBefore = db.profileDao().get()!!.lifetimeStrength

        repo.addStat(weightKg = 85.0, bodyFatPct = 13.0)

        assertEquals(
            "only unscored sessions are in scope; a banked score must stay exactly as banked",
            banked,
            db.sessionDao().byId(id)!!.strengthScore,
        )
        assertEquals(lifetimeBefore, db.profileDao().get()!!.lifetimeStrength)
    }

    /**
     * The formula changed: EVERY completed session must be restated from its
     * stored sets, not just the zero-score ones, and the lifetime sum must
     * follow. Emulates the shipped state — scored under the old formula, the
     * marker never stamped — by resetting the profile marker and planting an
     * old-formula score the current formula would never pay.
     */
    @Test
    fun aFormulaChangeRestatesEveryScoredSessionAndStampsTheVersion() = runBlocking {
        repo.addStat(weightKg = 82.5, bodyFatPct = 14.0)
        val id = seedSessionWithOneDoneSet()
        repo.completeSession(id)
        val exercise = db.exerciseDao().observeAll().first().first { it.name == FIXTURE_LIFT }
        val fresh = StrengthIndex.sessionScore(
            listOf(
                StrengthIndex.Effort(
                    exercise.name,
                    8,
                    null,
                    60.0,
                    MuscleGroup.valueOf(exercise.muscleGroup),
                    exercise.isWeighted,
                ),
            ),
            82.5,
            Sex.MALE,
        )!!
        assertTrue("the fixture must score under the current formula", fresh > 0)

        // Shipped state: scores banked under the old formula, marker unstamped.
        db.profileDao().upsert(db.profileDao().get()!!.copy(scoringVersion = 0))
        db.sessionDao().updateSession(db.sessionDao().byId(id)!!.copy(strengthScore = 999_999))
        db.profileDao().setLifetimeStrength(999_999L)

        repo.ensureSeeded()

        assertEquals(
            "the old-formula score must be replaced by a freshly computed one",
            fresh,
            db.sessionDao().byId(id)!!.strengthScore,
        )
        assertEquals(
            "the lifetime figure must be the fresh sum, not the stale total",
            lifetimeStrengthSum(),
            db.profileDao().get()!!.lifetimeStrength,
        )
        assertEquals(
            "the marker must be stamped after the restatement",
            StrengthIndex.SCORING_VERSION,
            db.profileDao().get()!!.scoringVersion,
        )
    }

    /**
     * The marker is the whole point: with versions already matched, the
     * rescore-all must NOT run — a planted wrong score stays untouched,
     * proving no per-launch restatement is hiding behind ensureSeeded.
     */
    @Test
    fun theRescoreAllDoesNotRunAgainOnceVersionsMatch() = runBlocking {
        repo.addStat(weightKg = 82.5, bodyFatPct = 14.0)
        val id = seedSessionWithOneDoneSet()
        repo.completeSession(id)
        assertEquals(
            "setUp's ensureSeeded must already have stamped the marker",
            StrengthIndex.SCORING_VERSION,
            db.profileDao().get()!!.scoringVersion,
        )
        db.sessionDao().updateSession(db.sessionDao().byId(id)!!.copy(strengthScore = 555))
        db.profileDao().setLifetimeStrength(555L)

        repo.ensureSeeded()

        assertEquals(
            "a stamped marker means the stored scores are current; nothing may rewrite them",
            555,
            db.sessionDao().byId(id)!!.strengthScore,
        )
        assertEquals(555L, db.profileDao().get()!!.lifetimeStrength)
        assertEquals(StrengthIndex.SCORING_VERSION, db.profileDao().get()!!.scoringVersion)
    }

    private suspend fun scoreAs(sex: Sex, bodyweightKg: Double): Int {
        val exercise = db.exerciseDao().observeAll().first().first { it.name == FIXTURE_LIFT }
        return StrengthIndex.sessionScore(
            listOf(StrengthIndex.Effort(exercise.name, 8, null, 60.0, MuscleGroup.valueOf(exercise.muscleGroup), exercise.isWeighted)),
            bodyweightKg,
            sex,
        )!!
    }

    @Test
    fun changingSexRestatesHistoryOnTheNewScaleOnce() = runBlocking {
        repo.addStat(weightKg = 82.5, bodyFatPct = 14.0)
        val id = seedSessionWithOneDoneSet()
        repo.completeSession(id)
        assertEquals(scoreAs(Sex.MALE, 82.5), db.sessionDao().byId(id)!!.strengthScore)
        val xp = db.profileDao().get()!!.totalXp

        repo.setSex(Sex.FEMALE)

        val female = scoreAs(Sex.FEMALE, 82.5)
        assertTrue("the fixture must score differently by sex", female != scoreAs(Sex.MALE, 82.5))
        assertEquals(female, db.sessionDao().byId(id)!!.strengthScore)
        assertEquals(lifetimeStrengthSum(), db.profileDao().get()!!.lifetimeStrength)
        assertEquals(StrengthIndex.SCORING_VERSION, db.profileDao().get()!!.scoringVersion)
        assertEquals(xp, db.profileDao().get()!!.totalXp)

        // Saving the same sex again is not a change: nothing may be rewritten.
        db.sessionDao().updateSession(db.sessionDao().byId(id)!!.copy(strengthScore = 555))
        repo.setSex(Sex.FEMALE)
        assertEquals(555, db.sessionDao().byId(id)!!.strengthScore)
    }

    @Test
    fun aSexChangeWithoutAWeighInStaysPendingUntilOneArrives() = runBlocking {
        val id = seedSessionWithOneDoneSet()
        repo.completeSession(id)
        db.sessionDao().updateSession(db.sessionDao().byId(id)!!.copy(strengthScore = 999))

        repo.setSex(Sex.FEMALE)

        assertEquals(999, db.sessionDao().byId(id)!!.strengthScore)
        assertEquals(0, db.profileDao().get()!!.scoringVersion)
        repo.addStat(weightKg = 82.5, bodyFatPct = 14.0)
        assertEquals(scoreAs(Sex.FEMALE, 82.5), db.sessionDao().byId(id)!!.strengthScore)
        assertEquals(StrengthIndex.SCORING_VERSION, db.profileDao().get()!!.scoringVersion)
    }

    private companion object {
        const val TEST_DB = "unweighed_rescore_test.db"
    }
}
