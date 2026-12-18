package com.ironvellum.app.data

import android.content.Context
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.ironvellum.app.data.db.ExerciseEntity
import com.ironvellum.app.data.db.IdleStateEntity
import com.ironvellum.app.data.db.MeasurementEntity
import com.ironvellum.app.data.db.OwnedCrestFrameEntity
import com.ironvellum.app.data.db.OwnedRelicEntity
import com.ironvellum.app.data.db.PresetEntryEntity
import com.ironvellum.app.data.db.PresetEntity
import com.ironvellum.app.data.db.FavouriteExerciseEntity
import com.ironvellum.app.data.db.SyncStateEntity
import com.ironvellum.app.domain.Crests
import com.ironvellum.app.domain.ExportWriter
import com.ironvellum.app.domain.SetKind
import com.ironvellum.app.domain.Sex
import com.ironvellum.app.domain.SessionOverride
import com.ironvellum.app.domain.WeeklyPrescription
import com.ironvellum.app.domain.TrialDraft
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.json.JSONObject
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
 * Export then import must return the lifter's training intact.
 *
 * This is the recovery path: it is what the docs point at when a migration
 * fails, when a device is replaced, and when someone wants their data out. The
 * writer and reader have JVM tests for their JSON shape, but the round trip
 * that matters runs through Room — `importArchive` clears the user's rows and
 * rebuilds them inside one transaction — so only an instrumented test proves
 * the thing a lifter actually relies on.
 *
 * Runs against an isolated database file: deleting the live one underneath the
 * running app is the divergence trap documented on DbSnapshot.
 */
@RunWith(AndroidJUnit4::class)
class ExportRoundTripTest {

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
        // A fresh install no longer imposes a week, so the training these tests
        // export is written through the same path onboarding uses.
        repo.applyStarterTemplate()
    }

    @After
    fun tearDown() {
        db.close()
        context.deleteDatabase(TEST_DB)
    }

    @Test
    fun localArchivePreservesAnUnfinishedWorkout() = runTest {
        val preset = db.presetDao().observePresets().first().first().preset
        val liveId = repo.startSessionFromPreset(preset.id)
        val set = db.sessionDao().setsFor(liveId).first()
        repo.updateSet(set.id, reps = 7, weightKg = 47.5, done = false)

        val archive = repo.exportJson()
        db.sessionDao().clearAll()
        repo.importArchive(archive).getOrThrow()

        val restored = db.sessionDao().liveSession()!!
        val restoredSet = db.sessionDao().setsFor(restored.id).first()
        assertNull("the live workout must remain unfinished", restored.completedAtMs)
        assertEquals(7, restoredSet.reps)
        assertEquals(47.5, restoredSet.weightKg!!, 0.0)
        assertEquals(false, restoredSet.done)
    }

    @Test
    fun cloudArchiveOmitsButNeverDeletesLocalUnfinishedWork() = runTest {
        val preset = db.presetDao().observePresets().first().first().preset
        val liveId = repo.startSessionFromPreset(preset.id)
        val originalSet = db.sessionDao().setsFor(liveId).first()
        repo.updateSet(originalSet.id, reps = 6, weightKg = 45.0, done = false)

        val archive = repo.exportArchive(includeDeviceOnly = false).json
        repo.importArchive(archive).getOrThrow()

        val restored = db.sessionDao().liveSession()!!
        assertEquals(liveId, restored.id)
        assertEquals(6, db.sessionDao().setsFor(liveId).first().reps)
        assertEquals(45.0, db.sessionDao().setsFor(liveId).first().weightKg!!, 0.0)
        assertNull("cloud archive must omit live state", JSONObject(archive).getJSONArray("sessions").let { rows ->
            (0 until rows.length()).firstOrNull { rows.getJSONObject(it).getLong("id") == liveId }
        })
    }

    @Test
    fun anExportedArchiveRestoresTheTrainingItDescribes() = runTest {
        // A completed session with real set data, plus a body stat, because the
        // two travel through different parts of the archive.
        val preset = db.presetDao().observePresets().first().first().preset
        val sessionId = repo.startSessionFromPreset(preset.id)
        val sets = db.sessionDao().setsFor(sessionId)
        assertTrue("the preset must auto-fill sets to log", sets.isNotEmpty())
        repo.updateSet(sets.first().id, reps = 8, weightKg = 20.0, done = true)
        val warmup = repo.addExtraSet(sessionId, sets.first().exerciseId, reps = 5, weightKg = 10.0, modifiers = "")
        repo.setKind(warmup, SetKind.WARMUP)
        repo.setWarmupDone(sessionId, warmup, true)
        repo.completeSession(sessionId)
        repo.setSessionDurationOverride(sessionId, 125)
        repo.addStat(weightKg = 82.5, bodyFatPct = 14.0)

        val completedBefore = db.sessionDao().completedCount()
        val setsBefore = db.sessionDao().setsFor(sessionId).size
        val statsBefore = db.statDao().observeAll().first().size
        val xpBefore = repo.observeProfile().first()!!.totalXp
        assertTrue("the fixture must have produced XP to restore", xpBefore > 0)

        val archive = repo.exportJson()

        // Wipe the way a fresh install would, then restore from the archive.
        db.presetDao().clearAll()
        db.sessionDao().clearAll()
        db.statDao().clearAll()
        assertEquals("the wipe must actually clear the record", 0, db.sessionDao().completedCount())

        val result = repo.importArchive(archive)
        assertTrue("import failed: ${result.exceptionOrNull()?.message}", result.isSuccess)

        assertEquals("completed sessions", completedBefore, db.sessionDao().completedCount())
        assertEquals("body stats", statsBefore, db.statDao().observeAll().first().size)
        assertEquals("total XP", xpBefore, repo.observeProfile().first()!!.totalXp)

        // The sets are the part a lifter would actually miss: weight and reps
        // per set are the training record, not a derived number.
        val restored = db.sessionDao().observeCompletedWithSets().first().flatMap { it.sets }
        assertEquals("restored set rows", setsBefore, restored.size)
        // Which sets were LOGGED is the training record; an archive that
        // restores the rows but forgets the flag looks intact and is not.
        val loggedSets = restored.filter { it.done }
        assertEquals("the archive must remember which sets were logged", 1, loggedSets.size)
        val logged = loggedSets.single()
        assertEquals(8, logged.reps)
        assertEquals(20.0, logged.weightKg!!, 0.001)
        val checkedWarmup = restored.single { it.warmupDone }
        assertEquals(SetKind.WARMUP.name, checkedWarmup.kind)
        assertEquals(5, checkedWarmup.reps)
        assertEquals(10.0, checkedWarmup.weightKg!!, 0.001)
        assertEquals(125, db.sessionDao().observeCompletedWithSets().first().single().session.durationOverrideSec)
    }

    @Test
    fun multipleTrainingProgramsAndTheActiveChoiceSurviveRestore() = runTest {
        val original = repo.observePrograms().first().single()
        val strength = repo.createTrainingProgram("Strength block")
        repo.configureMesocycle(strength, 6, setOf(2, 6), listOf(WeeklyPrescription(1, 5, 6, 8, 2), WeeklyPrescription(2, rir = 4, loadPercent = 85)))
        val saved = repo.exportJson()
        repo.activateTrainingProgram(original.id)
        repo.importArchive(saved).getOrThrow()
        val programs = repo.observePrograms().first()
        assertEquals(2, programs.size)
        val active = programs.single { it.active }
        assertEquals("Strength block", active.name)
        assertEquals(6, active.mesocycle?.weeks)
        assertEquals(setOf(2, 6), active.mesocycle?.deloadWeeks)
        assertEquals(listOf(WeeklyPrescription(1, 5, 6, 8, 2), WeeklyPrescription(2, rir = 4, loadPercent = 85)), active.weeklyPrescriptions)
        assertTrue(repo.activateTrainingProgram(programs.single { it.name == original.name }.id))
        assertEquals(4, repo.observePresets().first().size)
    }

    @Test
    fun aPlannedDeloadWeekStartsSessionsAsDeloads() = runTest {
        val program = repo.observePrograms().first().single()
        assertTrue(repo.configureMesocycle(program.id, 1, setOf(1)))
        val preset = repo.observePresets().first().first()
        val session = repo.startSessionFromPreset(preset.id)
        assertTrue(db.sessionDao().byId(session)!!.deload)
    }

    @Test
    fun aDeloadWeekCanBeSetAsideForOneFullStrengthWorkout() = runTest {
        val program = repo.observePrograms().first().single()
        assertTrue(repo.configureMesocycle(program.id, 1, setOf(1), listOf(WeeklyPrescription(1, loadPercent = 80))))
        val preset = repo.observePresets().first().first()
        val session = repo.startSessionFromPreset(preset.id, SessionOverride(emptyMap(), fullStrength = true))
        assertFalse(db.sessionDao().byId(session)!!.deload)
    }

    @Test
    fun aPlannedWeekChangesTheStartedWorkoutPrescription() = runTest {
        val program = repo.observePrograms().first().single()
        assertTrue(repo.configureMesocycle(program.id, 1, emptySet(), listOf(WeeklyPrescription(1, 2, 6, 8, 2))))
        val preset = repo.observePresets().first().first()
        val session = repo.startSessionFromPreset(preset.id)
        val sets = db.sessionDao().setsFor(session)
        val prescribed = sets.filter { it.targetRir == 2 }
        assertTrue("prescribed=$prescribed all=$sets", prescribed.isNotEmpty())
        assertTrue("prescribed=$prescribed", prescribed.groupBy { it.exercisePosition }.values.all { it.size == 2 })
        assertTrue("prescribed=$prescribed", prescribed.all { it.reps == 6 && it.targetRepLow == 6 && it.targetRepHigh == 8 })
        assertTrue("timed targets must stay blank: $sets", sets.filter { it.targetRir == null }.isNotEmpty() || sets.all { it.durationSec == null && it.distanceM == null })
    }

    @Test
    fun restoringOnTheSameDatabasePreservesSessionIdsAndWatermarks() = runTest {
        val bench = db.exerciseDao().byName("Bench Press")!!.id
        val id = repo.startFreeformSession("Keep cloud identity")
        repo.addExtraSet(id, bench, reps = 8, weightKg = 60.0, modifiers = "")
        val set = db.sessionDao().setsFor(id).single()
        repo.updateSet(set.id, reps = 8, weightKg = 60.0, done = true)
        repo.completeSession(id)
        val watermark = SyncStateEntity(id, 1234)
        db.syncStateDao().upsertAll(listOf(watermark))

        repo.importArchive(repo.exportJson()).getOrThrow()

        assertEquals(listOf(id), db.sessionDao().observeCompletedWithSets().first().map { it.session.id })
        assertEquals(listOf(watermark), db.syncStateDao().all())
    }

    @Test
    fun restoringAnOlderArchiveTombstonesCompletedWorkoutsItRemoves() = runTest {
        val archive = repo.exportJson()
        val bench = db.exerciseDao().byName("Bench Press")!!.id
        val id = repo.startFreeformSession("Removed by restore")
        repo.addExtraSet(id, bench, reps = 8, weightKg = 60.0, modifiers = "")
        val set = db.sessionDao().setsFor(id).single()
        repo.updateSet(set.id, reps = 8, weightKg = 60.0, done = true)
        repo.completeSession(id)
        db.syncStateDao().upsertAll(listOf(SyncStateEntity(id, 1234)))

        repo.importArchive(archive).getOrThrow()

        assertEquals(0, db.sessionDao().completedCount())
        assertEquals(listOf(id), db.syncStateDao().tombstoned())
    }

    @Test
    fun missingAndDuplicateSessionIdsGetFreshIdsWithoutStealingArchivedIds() = runTest {
        val id = repo.startFreeformSession("Identity fixture")
        val bench = db.exerciseDao().byName("Bench Press")!!.id
        repo.addExtraSet(id, bench, reps = 8, weightKg = 60.0, modifiers = "")
        val set = db.sessionDao().setsFor(id).single()
        repo.updateSet(set.id, reps = 8, weightKg = 60.0, done = true)
        repo.completeSession(id)
        val archive = JSONObject(repo.exportJson())
        val original = archive.getJSONArray("sessions").getJSONObject(0).toString()
        val sessions = org.json.JSONArray()
        sessions.put(JSONObject(original).put("id", 0).put("startedAtMs", 1))
        sessions.put(JSONObject(original).put("id", 100).put("startedAtMs", 2).put("imported", true))
        sessions.put(JSONObject(original).put("id", 100).put("startedAtMs", 3))
        sessions.put(JSONObject(original).put("id", 101).put("startedAtMs", 4))
        archive.put("sessions", sessions)

        repo.importArchive(archive.toString()).getOrThrow()

        val restored = db.sessionDao().observeCompletedWithSets().first().associateBy { it.session.startedAtMs }
        assertEquals(4, restored.values.map { it.session.id }.distinct().size)
        assertTrue(restored.values.all { it.session.id > 0 && it.sets.size == 1 })
        assertEquals(100L, restored.getValue(2L).session.id)
        assertTrue(restored.getValue(2L).session.imported)
        assertEquals(101L, restored.getValue(4L).session.id)
    }

    @Test
    fun favouritesRoundTripByNameInLocalAndCloudArchives() = runTest {
        val bench = db.exerciseDao().byName("Bench Press")!!.id
        val deadlift = db.exerciseDao().byName("Deadlift")!!.id
        val favourites = listOf(FavouriteExerciseEntity(bench, 17L), FavouriteExerciseEntity(deadlift, 23L))
        favourites.forEach { db.favouriteExerciseDao().add(it) }
        val archives = listOf(repo.exportJson(), repo.exportArchive(includeDeviceOnly = false).json)

        archives.forEach { archive ->
            val section = JSONObject(archive).getJSONArray("favourites")
            assertEquals(setOf("Bench Press", "Deadlift"), (0 until section.length()).map {
                section.getJSONObject(it).getString("exerciseName")
            }.toSet())
            db.favouriteExerciseDao().clearAll()
            repo.importArchive(archive).getOrThrow()
            assertEquals(favourites.toSet(), db.favouriteExerciseDao().all().toSet())
        }
    }

    @Test
    fun archivesWithoutFavouritesKeepTheDevicesStarsButAnEmptySectionClearsThem() = runTest {
        val bench = db.exerciseDao().byName("Bench Press")!!.id
        repo.setFavourite(bench, true)
        val archive = JSONObject(repo.exportJson()).apply { remove("favourites") }

        repo.importArchive(archive.toString()).getOrThrow()
        assertEquals(listOf(bench), db.favouriteExerciseDao().observeIds().first())

        archive.put("favourites", org.json.JSONArray())
        repo.importArchive(archive.toString()).getOrThrow()
        assertTrue(db.favouriteExerciseDao().observeIds().first().isEmpty())
    }

    @Test
    fun aRejectedArchiveLeavesTheExistingTrainingAlone() = runTest {
        // Same fixture, smaller: one completed session is enough to notice loss.
        val preset = db.presetDao().observePresets().first().first().preset
        val sessionId = repo.startSessionFromPreset(preset.id)
        repo.updateSet(db.sessionDao().setsFor(sessionId).first().id, reps = 5, weightKg = 40.0, done = true)
        repo.completeSession(sessionId)
        val completedBefore = db.sessionDao().completedCount()
        val setsBefore = db.sessionDao().setsFor(sessionId).size
        assertTrue("the fixture must have training to lose", completedBefore > 0 && setsBefore > 0)

        // Anything a lifter could plausibly hand the importer: a foreign
        // document, a truncated archive, and one whose training mode this
        // build has never heard of.
        val hostile = listOf(
            "not json at all",
            "{\"formatVersion\":1,\"exportedAtMs\":1,\"profile\":{\"name\":\"x\"",
            "{\"formatVersion\":1,\"exportedAtMs\":1,\"profile\":{\"name\":\"x\",\"totalXp\":1}," +
                "\"trainingMode\":\"POWERBUILDING\",\"presets\":[],\"sessions\":[],\"stats\":[],\"titles\":[]}",
        )
        for (json in hostile) {
            val result = repo.importArchive(json)
            assertTrue("this must be refused, not applied: $json", result.isFailure)
            // A rejected file must cost the lifter nothing. Two independent
            // things guarantee that — validation runs before the clears, and
            // the clears run inside a transaction — so mutating either one
            // alone still passes here (measured). This fails when BOTH are
            // gone, which is the only state where training is actually lost.
            assertEquals(
                "a refused import must not touch the completed sessions",
                completedBefore,
                db.sessionDao().completedCount(),
            )
            assertEquals(
                "a refused import must not touch the logged sets",
                setsBefore,
                db.sessionDao().setsFor(sessionId).size,
            )
        }
    }

    @Test
    fun anArchiveFromAnotherInstallBringsItsMovementsWithoutDuplicatingOurs() = runTest {
        val preset = db.presetDao().observePresets().first().first().preset
        val sessionId = repo.startSessionFromPreset(preset.id)
        val firstSet = db.sessionDao().setsFor(sessionId).first()
        val movement = db.exerciseDao().byId(firstSet.exerciseId)!!.name
        repo.updateSet(firstSet.id, reps = 6, weightKg = 30.0, done = true)
        repo.completeSession(sessionId)
        val archive = repo.exportJson()
        val catalogueBefore = db.exerciseDao().count()

        // Exercise ids differ between installs, so the importer matches on NAME
        // and creates what it cannot find. The premise is asserted against the
        // database, not assumed: the catalogue is seeded from two places
        // (Seed.kt and the skill tree), so "surely absent" guesses are wrong.
        val foreign = "Sandbag Zercher Carry"
        assertEquals("the fixture name must be unknown here", null, db.exerciseDao().byName(foreign))
        val fromElsewhere = archive.replace(movement, foreign)
        assertTrue("the rename must have taken", fromElsewhere.contains(foreign))

        val imported = repo.importArchive(fromElsewhere)
        assertTrue("import failed: ${imported.exceptionOrNull()?.message}", imported.isSuccess)
        assertEquals(
            "the foreign movement must be created, exactly once",
            catalogueBefore + 1,
            db.exerciseDao().count(),
        )
        val restoredNames = db.sessionDao().observeCompletedWithSets().first()
            .flatMap { it.sets }.map { it.exerciseId }.distinct()
            .mapNotNull { db.exerciseDao().byId(it)?.name }
        assertTrue("the restored sets must reference it: $restoredNames", restoredNames.contains(foreign))

        // Now the trap: the same archive SHOUTED is still our own movement.
        // Matching case-sensitively would mint a duplicate catalogue row on
        // every restore — which is how a catalogue silently fills with
        // near-identical movements.
        val shouted = archive.replace(movement, movement.uppercase())
        assertTrue(repo.importArchive(shouted).isSuccess)
        assertEquals(
            "a case variant of a known movement must not create a second row",
            catalogueBefore + 1,
            db.exerciseDao().count(),
        )
    }

    @Test
    fun aV5ArchiveRestoresIdleGachaCosmeticsProfileAndMovementMetadata() = runTest {
        // A user-created movement with real attributes: this is the row the
        // importer used to rebuild as a guessed PULL/weighted default.
        val custom = "Nordic Curl Progression"
        assertEquals(null, db.exerciseDao().byName(custom))
        val customId = db.exerciseDao().insertAll(
            listOf(
                ExerciseEntity(name = custom, muscleGroup = "LEGS", isWeighted = false, metric = "DURATION", category = ""),
            ),
        ).single()
        val presetId = db.presetDao().insertPreset(PresetEntity(name = "Hinges", note = "", scheduledDay = null))
        db.presetDao().insertEntries(
            listOf(
                PresetEntryEntity(presetId = presetId, exerciseId = customId, targetSets = 3, targetReps = 30, targetWeightKg = null, modifiers = "", position = 0),
            ),
        )
        val sessionId = repo.startSessionFromPreset(presetId)
        repo.updateSet(db.sessionDao().setsFor(sessionId).first().id, reps = 1, weightKg = null, done = true)
        repo.completeSession(sessionId)

        // Idle/gacha/profile state is written last so completing the session
        // (which banks rolls and shadows itself) cannot perturb the values the
        // assertions below pin.
        repo.setHeight(181.5)
        repo.setSex(Sex.FEMALE)
        repo.grantRoll(3)
        val savedRolls = checkNotNull(db.gachaDao().get()).rolls
        db.gachaDao().insertFrame(OwnedCrestFrameEntity(frameId = "ember", ownedAtMs = 10))
        db.gachaDao().insertFrame(OwnedCrestFrameEntity(frameId = "verdant", ownedAtMs = 20))
        assertEquals(Crests.Equip.Worn, repo.equipFrame("ember"))
        // After the equip: wearing a crest first collects what the bank is owed.
        db.idleDao().upsert(
            IdleStateEntity(essence = 777, shadows = 4, relicMultiplier = 1.31, lastCollectedAtMs = 123),
        )
        db.gachaDao().insertRelic(OwnedRelicEntity(name = "Chain of Iron", multiplier = 1.31, drawnAtMs = 30, relicId = "iron.chain", refinements = 2))

        val export = repo.exportArchive()
        assertTrue("export reported problems: ${export.problems}", export.problems.isEmpty())

        // The writer is hand-rolled and its own reader is tolerant, so a
        // malformed archive can round-trip inside this app and still be
        // unreadable by anything else the owner points at the file. A strict
        // parser is the only thing that catches a stray comma.
        val parsed = JSONObject(export.json)
        assertEquals(ExportWriter.FORMAT_VERSION, parsed.getInt("formatVersion"))
        assertTrue("the v5 sections must be present", parsed.has("idle") && parsed.has("gacha") && parsed.has("exercises"))

        // Target: a genuinely empty install.
        context.deleteDatabase(DEST_DB)
        val freshDb = IronvellumDatabase.create(context, DEST_DB)
        val freshRepo = Repository(freshDb)
        try {
            freshRepo.ensureSeeded()
            assertTrue("the fresh install must start without the custom movement", freshDb.exerciseDao().byName(custom) == null)

            val result = freshRepo.importArchive(export.json)
            assertTrue("import failed: ${result.exceptionOrNull()?.message}", result.isSuccess)

            val profile = freshDb.profileDao().get()!!
            assertEquals(181.5, profile.heightCm!!, 0.001)
            assertEquals("FEMALE", profile.sex)

            // Named: an unrestored bank otherwise reads as a bare NPE.
            val idle = freshDb.idleDao().get()
            assertNotNull("the archive must restore the idle bank", idle)
            idle!!
            assertEquals(777L, idle.essence)
            assertEquals(4, idle.shadows)
            assertEquals(1.31, idle.relicMultiplier, 0.0001)
            assertEquals(123L, idle.lastCollectedAtMs)
            assertEquals(savedRolls, freshDb.gachaDao().get()!!.rolls)
            assertEquals("ember", freshDb.gachaDao().get()!!.equippedFrame)
            assertEquals(setOf("ember", "verdant"), freshDb.gachaDao().ownedFrameIds().toSet())
            val relic = freshDb.gachaDao().observeRelics().first().single()
            assertEquals("Chain of Iron", relic.name)
            assertEquals("iron.chain", relic.relicId)
            assertEquals(2, relic.refinements)
            assertEquals(1.31, relic.multiplier, 0.0001)

            val restored = freshDb.exerciseDao().byName(custom)!!
            assertEquals("LEGS", restored.muscleGroup)
            assertFalse(restored.isWeighted)
            assertEquals("DURATION", restored.metric)
        } finally {
            freshDb.close()
            context.deleteDatabase(DEST_DB)
        }
    }

    @Test
    fun aV4ArchiveLeavesTheLocalIdleRowsUntouched() = runTest {
        // The v4 archive carries none of the idle/gacha/cosmetic keys, so
        // absence must read as "no information" — never as an empty set that
        // wipes banked essence, rolls and relics on a legitimate old backup.
        db.idleDao().upsert(
            IdleStateEntity(essence = 5_000, shadows = 2, relicMultiplier = 1.1, lastCollectedAtMs = 999),
        )
        repo.grantRoll(2)
        db.gachaDao().insertRelic(OwnedRelicEntity(name = "Local Relic", multiplier = 1.2, drawnAtMs = 5, relicId = "return.gate"))
        db.gachaDao().insertFrame(OwnedCrestFrameEntity(frameId = "local", ownedAtMs = 6))

        val v4 = """
            {"formatVersion":4,"exportedAtMs":42,
             "profile":{"name":"Old Lifter","totalXp":55,"currentTitleId":null},
             "trainingMode":"STRENGTH",
             "presets":[],"sessions":[],"stats":[],"titles":[],"skills":[],"healthDays":[],
             "measurements":[]}
        """.trimIndent()

        val result = repo.importArchive(v4)
        assertTrue("import failed: ${result.exceptionOrNull()?.message}", result.isSuccess)

        // Named, because a wiped row otherwise fails as a bare NPE that reads
        // like a broken test rather than a destroyed idle bank.
        val idle = db.idleDao().get()
        assertNotNull("a v4 import must not delete the idle row", idle)
        idle!!
        assertEquals(5_000L, idle.essence)
        assertEquals(2, idle.shadows)
        assertEquals(1.1, idle.relicMultiplier, 0.0001)
        assertEquals(999L, idle.lastCollectedAtMs)
        assertEquals(2, db.gachaDao().get()!!.rolls)
        assertEquals(listOf("Local Relic"), db.gachaDao().observeRelics().first().map { it.name })
        assertEquals(listOf("local"), db.gachaDao().ownedFrameIds())
    }

    @Test
    fun aV7ArchiveWithOldRelicNamesRestoresEachRelicIntoAHouse() = runTest {
        val v7 = """
            {"formatVersion":7,"exportedAtMs":42,
             "profile":{"name":"Old Lifter","totalXp":55,"currentTitleId":null},
             "trainingMode":"STRENGTH",
             "presets":[],"sessions":[],"stats":[],"titles":[],"skills":[],"healthDays":[],
             "idle":{"essence":900,"shadows":3,"relicMultiplier":1.5,"lastCollectedAtMs":5},
             "gacha":{"rolls":2,"equippedFrame":"iron"},
             "relics":[{"name":"Fang of the Mark","multiplier":1.2,"drawnAtMs":1},
                       {"name":"Greater Crown of the Abyss","multiplier":1.5,"drawnAtMs":2}]}
        """.trimIndent()

        val result = repo.importArchive(v7)
        assertTrue("import failed: ${result.exceptionOrNull()?.message}", result.isSuccess)

        val relics = db.gachaDao().relics()
        assertEquals("no relic is lost", 2, relics.size)
        assertEquals(setOf(1.2, 1.5), relics.map { it.multiplier }.toSet())
        assertTrue(relics.all { it.relicId.isNotBlank() })
        assertEquals("the stored relic number is the vault stacked", com.ironvellum.app.domain.Relics.effectiveMultiplier(listOf(1.2, 1.5)), db.idleDao().get()!!.relicMultiplier, 0.0001)
    }

    @Test
    fun anUnparseableMeasurementSiteIsReportedNotSilentlyDropped() = runTest {
        // A site this build no longer parses must show up in the export's
        // problem list — a restore that loses rows without a word is the exact
        // failure mode this archive exists to prevent.
        db.measurementDao().insert(MeasurementEntity(site = "OBSOLETE_SITE", valueCm = 33.0, takenAtMs = 7))

        val export = repo.exportArchive()

        assertTrue(export.problems.any { it.contains("OBSOLETE_SITE") })
        assertFalse("the unparseable row must not travel as data", export.json.contains("OBSOLETE_SITE"))
    }

    /**
     * The CLOUD archive, not the local one. `BACK UP NOW` uploads
     * `exportArchive(includeDeviceOnly = false)`, so that exact shape is what
     * a lifter restores from onto a new phone — and nothing else tests it.
     * The private note, body readings, measurements, height, sex and Health
     * Connect days are promised never to leave the device (PRIVACY.md), so
     * the upload must carry none of them, and a restore must keep the
     * device's own copies rather than wiping them.
     */
    @Test
    fun theCloudArchiveRestoresTrainingWithoutCarryingDeviceOnlyData() = runTest {
        val preset = db.presetDao().observePresets().first().first().preset
        val sessionId = repo.startSessionFromPreset(preset.id)
        val sets = db.sessionDao().setsFor(sessionId)
        repo.updateSet(sets.first().id, reps = 9, weightKg = 22.5, done = true)
        // A static hold: its figure lives in durationSec, and a backup that
        // restored it as reps would resurrect the bug schema 24 fixed.
        repo.updateHoldSet(sets[1].id, seconds = 45, weightKg = null, done = true)
        repo.setSessionNote(sessionId, "public: felt strong")
        repo.setSessionPrivateNote(sessionId, "SECRET-SORE-ELBOW")
        repo.setExerciseNote(sessionId, sets.first().exerciseId, "LOCAL-FORM-CUE")
        repo.completeSession(sessionId)
        repo.addStat(weightKg = 79.1, bodyFatPct = 13.5)
        db.measurementDao().insert(MeasurementEntity(site = "WAIST", valueCm = 81.7, takenAtMs = 11))

        val completedBefore = db.sessionDao().completedCount()
        val setsBefore = db.sessionDao().setsFor(sessionId).size
        val statsBefore = db.statDao().observeAll().first().size
        val xpBefore = repo.observeProfile().first()!!.totalXp
        assertTrue("the fixture must have training to lose", completedBefore > 0 && setsBefore > 0)

        val cloud = repo.exportArchive(includeDeviceOnly = false)
        listOf(
            "SECRET-SORE-ELBOW", "\"privateNote\"", "79.1", "81.7", "\"stats\"", "\"measurements\"",
            "\"healthDays\"", "\"heightCm\"", "\"sex\"",
        ).forEach { trace ->
            assertFalse("the uploaded archive must carry no trace of $trace", cloud.json.contains(trace))
        }
        assertFalse(cloud.json.contains("LOCAL-FORM-CUE"))
        assertTrue("the public note is not private and must travel", cloud.json.contains("public: felt strong"))

        // Restore on the same phone first: the private note is never in the archive.
        repo.importArchive(cloud.json).getOrThrow()
        assertEquals("SECRET-SORE-ELBOW", db.sessionDao().byId(sessionId)?.privateNote)
        assertEquals("LOCAL-FORM-CUE", db.sessionDao().allExerciseNotes().single().note)

        // An archive from a different workout can reuse the same local numeric ID.
        val differentWorkout = JSONObject(cloud.json)
        val other = differentWorkout.getJSONArray("sessions").getJSONObject(0)
        other.put("startedAtMs", other.getLong("startedAtMs") - 86_400_000)
        repo.importArchive(differentWorkout.toString()).getOrThrow()
        assertEquals("", db.sessionDao().byId(sessionId)?.privateNote)
        assertTrue(db.sessionDao().allExerciseNotes().isEmpty())

        // Training is lost (a new phone); the body history stays on this one.
        db.presetDao().clearAll()
        db.sessionDao().clearAll()
        assertEquals("the wipe must actually clear the record", 0, db.sessionDao().completedCount())

        val result = repo.importArchive(cloud.json)
        assertTrue("restore failed: ${result.exceptionOrNull()?.message}", result.isSuccess)

        assertEquals("completed sessions", completedBefore, db.sessionDao().completedCount())
        assertEquals("total XP", xpBefore, repo.observeProfile().first()!!.totalXp)
        // Kept, not cleared: the backup never held them, so a restore must not
        // wipe the device's own copies.
        assertEquals("body readings on this device", statsBefore, db.statDao().observeAll().first().size)
        assertEquals("measurements on this device", 1, db.measurementDao().observeAll().first().size)

        val restoredSession = db.sessionDao().observeCompletedWithSets().first().single()
        assertEquals("restored set rows", setsBefore, restoredSession.sets.size)
        assertTrue("the fixture must restore nonzero strength", restoredSession.session.strengthScore > 0)
        assertEquals("cloud restore rebuilds lifetime strength", db.sessionDao().lifetimeStrength(), db.profileDao().get()!!.lifetimeStrength)
        assertEquals("the public note must survive the round trip", "public: felt strong", restoredSession.session.note)
        // Empty, not the original: the cloud copy never held it.
        assertEquals("a restored cloud archive must not resurrect the note", "", restoredSession.session.privateNote)

        // The preset prescribes its own unlogged hold sets, so identify the
        // one this test actually logged.
        val hold = restoredSession.sets.single { it.done && it.durationSec != null }
        assertEquals("a hold must come back as seconds", 45, hold.durationSec)
        assertEquals("a hold must not come back as repetitions", 0, hold.reps)
        val lifted = restoredSession.sets.single { it.done && it.durationSec == null }
        assertEquals(9, lifted.reps)
        assertEquals(22.5, lifted.weightKg!!, 0.001)
    }

    /**
     * Each movement of a trial is its own block, keyed by exercisePosition.
     * The export used to drop it, so a restored two-movement trial came back
     * as one block, and amending it then rewrote the sets in the wrong order.
     */
    @Test
    fun aRestoredTrialKeepsItsMovementBlocksAndCanBeAmended() = runTest {
        val bench = db.exerciseDao().observeAll().first().first { it.name == "Bench Press" }.id
        val deadlift = db.exerciseDao().observeAll().first().first { it.name == "Deadlift" }.id
        val sessionId = repo.startFreeformSession("Two blocks")
        repeat(2) { repo.addExtraSet(sessionId, bench, reps = 8, weightKg = 60.0, modifiers = "") }
        repeat(2) { repo.addExtraSet(sessionId, deadlift, reps = 5, weightKg = 100.0, modifiers = "") }
        db.sessionDao().setsFor(sessionId).forEach { repo.updateSet(it.id, reps = it.reps, weightKg = it.weightKg, done = true) }
        repo.completeSession(sessionId)
        val before = db.sessionDao().setsFor(sessionId).map { it.exerciseId to it.exercisePosition }
        assertEquals("the fixture must have two blocks", 2, before.map { it.second }.distinct().size)

        val archive = repo.exportJson()
        db.presetDao().clearAll()
        db.sessionDao().clearAll()
        val result = repo.importArchive(archive)
        assertTrue("import failed: ${result.exceptionOrNull()?.message}", result.isSuccess)

        val restoredSession = db.sessionDao().observeCompletedWithSets().first().single()
        assertEquals(before, restoredSession.sets.sortedWith(compareBy({ it.exercisePosition }, { it.setIndex }))
            .map { it.exerciseId to it.exercisePosition })

        val id = restoredSession.session.id
        val draft = TrialDraft.of(repo.observeHistory().first().first { it.first.id == id }.second)
        assertEquals("two blocks after restore", 2, draft.blocks.size)
        repo.editSealedTrial(id, draft.updateSet(1, 0) { it.copy(reps = 4) })
        val after = db.sessionDao().setsFor(id)
        assertEquals(listOf(8, 8, 4, 5), after.sortedWith(compareBy({ it.exercisePosition }, { it.setIndex })).map { it.reps })
    }

    private companion object {
        /** Never the app's live database. */
        const val TEST_DB = "ironvellum-export-roundtrip-test.db"

        /** Second install inside the same test process. */
        const val DEST_DB = "ironvellum-export-roundtrip-dest.db"
    }
}
