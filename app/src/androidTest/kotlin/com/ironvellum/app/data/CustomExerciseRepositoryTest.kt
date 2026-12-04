package com.ironvellum.app.data

import android.content.Context
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.ironvellum.app.data.db.SessionEntity
import com.ironvellum.app.data.db.SetLogEntity
import com.ironvellum.app.domain.CustomExercises
import com.ironvellum.app.domain.CustomLogged
import com.ironvellum.app.domain.CustomNeed
import com.ironvellum.app.domain.CustomSave
import com.ironvellum.app.domain.CustomSpec
import com.ironvellum.app.domain.CustomType
import com.ironvellum.app.domain.Exercise
import com.ironvellum.app.domain.MovementDifficulty
import com.ironvellum.app.domain.Muscle
import com.ironvellum.app.domain.MuscleMap
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The lifter's own exercises through Room: created with a derived weighted flag and their own muscles, a duplicate
 * name refused, deleted only when nothing holds them, restored from an export even when unused, and priced at the
 * custom tier once the catalogue has been read.
 */
@RunWith(AndroidJUnit4::class)
class CustomExerciseRepositoryTest {

    private lateinit var context: Context
    private lateinit var db: IronvellumDatabase
    private lateinit var repo: Repository

    @Before
    fun setUp() = runTest {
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
        CustomExercises.reset()
    }

    private fun spec(
        name: String = "Reverse hyper",
        needs: Set<CustomNeed> = setOf(CustomNeed.MACHINE),
        logged: CustomLogged = CustomLogged.REPS,
        type: CustomType = CustomType.LEGS,
    ) = CustomSpec(
        name = name,
        type = type,
        logged = logged,
        needs = needs,
        shares = CustomExercises.shares(listOf(Muscle.GLUTES, Muscle.HAMSTRINGS), listOf(Muscle.LOWER_BACK)),
    )
    private suspend fun create(spec: CustomSpec = spec()): Exercise =
        (repo.createCustomExercise(spec) as CustomSave.Saved).exercise

    private suspend fun logSet(exerciseId: Long) {
        val sessionId = db.sessionDao().insertSession(
            SessionEntity(presetId = null, label = "custom", startedAtMs = 1L, completedAtMs = 2L, xpAwarded = 0),
        )
        db.sessionDao().insertSets(
            listOf(
                SetLogEntity(
                    sessionId = sessionId,
                    exerciseId = exerciseId,
                    setIndex = 0,
                    reps = 5,
                    weightKg = 10.0,
                    modifiers = "",
                    done = true,
                ),
            ),
        )
    }

    @Test
    fun aCreatedExerciseIsWeightedByItsGearAndProfiledByItsMuscles() = runTest {
        val made = create()
        assertTrue(made.custom)
        assertTrue("a machine means kilos", made.isWeighted)
        assertEquals("LEGS", made.muscleGroup.name)
        assertEquals(setOf(CustomNeed.MACHINE), made.needs)
        assertEquals(1.0, MuscleMap.profile("reverse hyper")!!.muscles.getValue(Muscle.GLUTES), 0.0)
        assertEquals(CustomExercises.TIER, MovementDifficulty.tier("Reverse hyper"))
        assertFalse(create(spec("Floor reach", needs = emptySet())).isWeighted)
    }

    @Test
    fun aDuplicateNameIsRefusedAgainstTheCatalogueAndYourOwn() = runTest {
        assertTrue(repo.createCustomExercise(spec("back squat")) is CustomSave.Rejected)
        assertTrue(repo.createCustomExercise(spec("Pull Up (Weighted)")) is CustomSave.Rejected)
        create()
        val own = repo.createCustomExercise(spec("REVERSE HYPER"))
        assertTrue((own as CustomSave.Rejected).message.contains("already in the Ledger"))
    }

    @Test
    fun customSportClimbingAndWaterRowsKeepCategoryAndAttemptsMetric() = runTest {
        listOf(CustomType.SPORT, CustomType.CLIMBING, CustomType.WATER).forEachIndexed { index, type ->
            val made = create(spec("Custom activity $index", needs = emptySet(), logged = CustomLogged.ATTEMPTS_GRADE, type = type))
            assertEquals(type.group, made.muscleGroup)
            assertEquals(type.category, made.category)
            assertEquals(com.ironvellum.app.domain.ExerciseMetric.ATTEMPTS_GRADE, made.metric)
        }
    }

    @Test
    fun anEditKeepsItsOwnNameButItsMeasureIsLockedOnceSetsAreLogged() = runTest {
        val made = create()
        val renamedGear = repo.updateCustomExercise(made.id, spec(needs = setOf(CustomNeed.BARBELL)))
        assertFalse("same name is fine on the row itself", renamedGear is CustomSave.Rejected)
        assertFalse((repo.observeExercises().first().first { it.id == made.id }).needs.contains(CustomNeed.MACHINE))
        logSet(made.id)
        val measure = repo.updateCustomExercise(made.id, spec(logged = CustomLogged.TIME))
        assertTrue("sets exist, so the metric cannot change", measure is CustomSave.Rejected)
    }

    @Test
    fun deleteIsRefusedWhileAnythingHoldsTheExercise() = runTest {
        val unused = create(spec("Unused one"))
        assertEquals(0, repo.customExerciseUsage(unused.id))
        assertTrue(repo.deleteCustomExercise(unused.id))
        assertNull(db.exerciseDao().byId(unused.id))

        val used = create()
        logSet(used.id)
        assertTrue(repo.customExerciseUsage(used.id) > 0)
        assertFalse(repo.deleteCustomExercise(used.id))
        assertNotNull("history is never orphaned", db.exerciseDao().byId(used.id))
        assertFalse("a catalogue row is never deleted", db.exerciseDao().deleteCustom(db.exerciseDao().byName("Back Squat")!!.id) > 0)
    }

    @Test
    fun customRestFollowsSuccessfulRenameAndDeleteOnly() = runTest {
        val storage = context.getSharedPreferences("custom_rest_lifecycle_test", Context.MODE_PRIVATE)
        storage.edit().clear().commit()
        val prefs = TrialPrefs(storage)
        repo = Repository(db, trialPrefs = prefs)
        try {
            val used = create(spec("Rest lifecycle used"))
            val unused = create(spec("Rest lifecycle unused"))
            prefs.compoundRest = 105
            prefs.setExerciseRest(used.name, 135)
            prefs.setExerciseRest(unused.name, 75)
            prefs.setExerciseRest("Rest lifecycle renamed", 45)

            assertTrue(repo.updateCustomExercise(used.id, spec("Back Squat")) is CustomSave.Rejected)
            assertEquals(135, prefs.exerciseRest(used.name))
            assertTrue(repo.updateCustomExercise(used.id, spec("Rest lifecycle renamed")) is CustomSave.Saved)
            assertNull(prefs.exerciseRest(used.name))
            assertEquals(135, TrialPrefs(storage).exerciseRest("REST LIFECYCLE RENAMED"))
            assertTrue(repo.updateCustomExercise(used.id, spec("REST LIFECYCLE RENAMED")) is CustomSave.Saved)
            assertEquals(135, prefs.exerciseRest("Rest lifecycle renamed"))

            logSet(used.id)
            assertFalse(repo.deleteCustomExercise(used.id))
            assertEquals(135, prefs.exerciseRest("Rest lifecycle renamed"))
            assertTrue(repo.deleteCustomExercise(unused.id))
            assertNull(TrialPrefs(storage).exerciseRest(unused.name))
            assertEquals(105, prefs.compoundRest)
        } finally {
            storage.edit().clear().commit()
        }
    }

    @Test
    fun anExportRestoresAnUnusedCustomExerciseWithItsMusclesAndGear() = runTest {
        val made = create()
        val archive = repo.exportJson()
        db.exerciseDao().deleteCustom(made.id)
        assertNull(db.exerciseDao().byName("Reverse hyper"))

        assertTrue(repo.importArchive(archive).isSuccess)
        val back = db.exerciseDao().byName("Reverse hyper")!!
        assertTrue(back.custom)
        assertEquals(CustomExercises.encodeNeeds(setOf(CustomNeed.MACHINE)), back.gear)
        assertEquals(
            CustomExercises.encodeShares(spec().shares),
            back.muscles,
        )
        assertNotNull(MuscleMap.profile("Reverse hyper"))
    }

    @Test
    fun archiveRestoresItsDistanceMetricOverASameNamedCustomExercise() = runTest {
        val movement = create(spec(logged = CustomLogged.DISTANCE))
        val session = db.sessionDao().insertSession(
            SessionEntity(presetId = null, label = "Distance", startedAtMs = 1, completedAtMs = 2, xpAwarded = 0),
        )
        val set = SetLogEntity(sessionId = session, exerciseId = movement.id, setIndex = 0, reps = 0,
            weightKg = null, modifiers = "", done = true, distanceM = 5000.0)
        db.sessionDao().insertSets(listOf(set))
        val archive = repo.exportJson()
        val original = db.exerciseDao().byId(movement.id)!!
        db.exerciseDao().update(original.copy(metric = "REPS", isWeighted = true))

        repo.importArchive(archive).getOrThrow()

        assertEquals(original, db.exerciseDao().byId(movement.id))
        assertEquals(5000.0, db.sessionDao().setsFor(session).single().distanceM!!, 0.0)
    }

    @Test
    fun keepAsNewMovementFromACsvImportMakesTheSameKindOfRow() = runTest {
        val id = repo.ensureImportMovement("Imported Thing", com.ironvellum.app.domain.ExerciseMetric.DURATION)
        val row = db.exerciseDao().byId(id)!!
        assertTrue(row.custom)
        assertEquals("", row.muscles)
        assertEquals("DURATION", row.metric)
        assertNull("no muscles chosen yet, so unprofiled as before", MuscleMap.profile("Imported Thing"))
    }

    private companion object {
        const val TEST_DB = "ironvellum-custom-exercise-test.db"
    }
}
