package com.ironvellum.app.domain

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ExportReaderTest {

    private fun fullArchiveJson(): String = ExportWriter.write(
        profile = PlayerProfile(
            name = "Mo\"narch \\ The Türkçe Æon",
            totalXp = 123_456_789_012,
            currentTitleId = "awakened",
        ),
        trainingMode = TrainingMode.HYPERTROPHY,
        presets = listOf(
            WorkoutPreset(
                id = 7,
                name = "Heavy Pull",
                note = "note with \"quote\" and \\ slash",
                scheduledDays = setOf(1, 3, 5),
                importKey = "csv:heavy pull",
                entries = listOf(
                    PresetEntry(exerciseId = 1, exerciseName = "Weighted Pull-up", targetSets = 5, targetReps = 5, targetWeightKg = 20.0, modifiers = "deficit", position = 0),
                    PresetEntry(exerciseId = 2, exerciseName = "Barbell Row", targetSets = 4, targetReps = 8, targetWeightKg = null, position = 1),
                ),
            ),
        ),
        sessions = listOf(
            WorkoutSession(id = 3, presetId = 7, label = "Heavy Pull", startedAtMs = 100, completedAtMs = 200, deload = true, xpAwarded = 85, strengthScore = 42) to
                listOf(
                    SessionSet(id = 9, exerciseId = 1, exerciseName = "Weighted Pull-up", setIndex = 0, reps = 5, weightKg = 20.5, modifiers = "deficit", done = true),
                    SessionSet(id = 10, exerciseId = 1, exerciseName = "Weighted Pull-up", setIndex = 1, reps = 4, weightKg = null, done = false),
                ),
            WorkoutSession(id = 4, presetId = null, label = "Freeform", startedAtMs = 300, completedAtMs = null) to emptyList(),
        ),
        stats = listOf(
            StatEntry(takenAtMs = 50, weightKg = 70.0, heightCm = 175.0, bodyFatPct = 15.0),
            StatEntry(takenAtMs = 60, weightKg = 70.5, heightCm = 175.0, bodyFatPct = null),
        ),
        titles = listOf(UnlockedTitle("awakened", 210), UnlockedTitle("monarch", 1000)),
        skills = listOf(
            SkillPractice(skillName = "handstand", practicedAtMs = 400, claimed = true, value = 30, weightKg = null),
            SkillPractice(skillName = "pistol squat", practicedAtMs = 500, claimed = false, value = 5, weightKg = 8.0),
            SkillPractice(skillName = "Pull-up", practicedAtMs = 600, claimed = true, value = 360, passed = true),
        ),
        healthDays = listOf(
            HealthDay(date = LocalDate.of(2026, 9, 10), steps = 9000, distanceKm = 6.5, activeKcal = 320, sleepMinutes = 460, restingHr = 58),
            HealthDay(date = LocalDate.of(2026, 9, 11), steps = 1200, distanceKm = 0.9, activeKcal = 40, sleepMinutes = 0, restingHr = null),
        ),
        measurements = listOf(
            MeasurementEntry(site = MeasurementSite.WAIST, valueCm = 82.5, takenAtMs = 100),
            MeasurementEntry(site = MeasurementSite.UPPER_ARM, valueCm = 36.0, takenAtMs = 200),
        ),
        exercises = listOf(
            ExportWriter.ExerciseMeta(name = "One-Arm Push-up", muscleGroup = "PUSH", isWeighted = false, metric = "REPS", category = ""),
            ExportWriter.ExerciseMeta(name = "Front Lever Hold", muscleGroup = "CORE", isWeighted = false, metric = "DURATION", category = ""),
        ),
        heightCm = 178.5,
        sex = "MALE",
        idle = ExportWriter.IdleSnapshot(essence = 12_345L, shadows = 7, relicMultiplier = 1.24, lastCollectedAtMs = 5_000, lifetimeEssence = 40_000L),
        gacha = ExportWriter.GachaSnapshot(
            rolls = 3,
            equippedFrame = "ember",
            figureStreak = 2,
            rollLevelMark = 15,
            relicPity = 3,
            drawsSpent = 11,
            offeringsMade = 4,
            veilGrantVersion = 1,
        ),
        crestFrames = listOf(
            ExportWriter.CrestFrameSnapshot(frameId = "ember", ownedAtMs = 100),
            ExportWriter.CrestFrameSnapshot(frameId = "verdant", ownedAtMs = 200),
        ),
        relics = listOf(ExportWriter.RelicSnapshot(name = "Gate of Return", multiplier = 1.31, drawnAtMs = 300, relicId = "return.gate", refinements = 2)),
        exportedAtMs = 999,
    )

    @Test
    fun `old archive without import provenance defaults to null`() {
        val old = fullArchiveJson().replace(",\"importKey\":\"csv:heavy pull\"", "")
        assertNull(ExportReader.read(old).getOrThrow().presets.single().importKey)
    }

    @Test
    fun `old archive with one scheduled day still reads`() {
        val old = fullArchiveJson().replace(",\"scheduledDays\":[1,3,5]", "")
        val preset = ExportReader.read(old).getOrThrow().presets.single()
        assertEquals(setOf(1), preset.weekdays)
    }

    @Test
    fun `round trip preserves every field of every section`() {
        val archive = ExportReader.read(fullArchiveJson()).getOrThrow()

        assertEquals(ExportWriter.FORMAT_VERSION, archive.formatVersion)
        assertEquals(999, archive.exportedAtMs)
        assertEquals("Mo\"narch \\ The Türkçe Æon", archive.profile.name)
        assertEquals(123_456_789_012L, archive.profile.totalXp)
        assertEquals("awakened", archive.profile.currentTitleId)
        assertEquals(TrainingMode.HYPERTROPHY, archive.trainingMode)
        assertEquals(178.5, archive.heightCm!!, 0.0)
        assertEquals("MALE", archive.sex)
        assertEquals(false, archive.inkStyle)

        val preset = archive.presets.single()
        assertEquals(7L, preset.id)
        assertEquals("Heavy Pull", preset.name)
        assertEquals("note with \"quote\" and \\ slash", preset.note)
        assertEquals("csv:heavy pull", preset.importKey)
        assertEquals(setOf(1, 3, 5), preset.weekdays)
        assertEquals(1, preset.scheduledDay)
        assertEquals(
            listOf(
                PresetEntry(exerciseId = 1, exerciseName = "Weighted Pull-up", targetSets = 5, targetReps = 5, targetWeightKg = 20.0, modifiers = "deficit", position = 0),
                PresetEntry(exerciseId = 2, exerciseName = "Barbell Row", targetSets = 4, targetReps = 8, targetWeightKg = null, position = 1),
            ),
            preset.entries,
        )

        assertEquals(2, archive.sessions.size)
        val (session, sets) = archive.sessions[0]
        assertEquals(WorkoutSession(id = 3, presetId = 7, label = "Heavy Pull", startedAtMs = 100, completedAtMs = 200, deload = true, xpAwarded = 85, strengthScore = 42), session)
        assertEquals(
            listOf(
                SessionSet(id = 9, exerciseId = 1, exerciseName = "Weighted Pull-up", setIndex = 0, reps = 5, weightKg = 20.5, modifiers = "deficit", done = true),
                SessionSet(id = 10, exerciseId = 1, exerciseName = "Weighted Pull-up", setIndex = 1, reps = 4, weightKg = null, done = false),
            ),
            sets,
        )
        assertEquals(
            WorkoutSession(id = 4, presetId = null, label = "Freeform", startedAtMs = 300, completedAtMs = null),
            archive.sessions[1].first,
        )
        assertTrue(archive.sessions[1].second.isEmpty())

        assertEquals(
            listOf(
                StatEntry(takenAtMs = 50, weightKg = 70.0, heightCm = 175.0, bodyFatPct = 15.0),
                StatEntry(takenAtMs = 60, weightKg = 70.5, heightCm = 175.0, bodyFatPct = null),
            ),
            archive.stats,
        )
        assertEquals(listOf(UnlockedTitle("awakened", 210), UnlockedTitle("monarch", 1000)), archive.titles)

        assertEquals(
            listOf(
                SkillPractice(skillName = "handstand", practicedAtMs = 400, claimed = true, value = 30, weightKg = null),
                SkillPractice(skillName = "pistol squat", practicedAtMs = 500, claimed = false, value = 5, weightKg = 8.0),
                // A passed row survives a backup and a restore: it is the one that says the XP was paid.
                SkillPractice(skillName = "Pull-up", practicedAtMs = 600, claimed = true, value = 360, passed = true),
            ),
            archive.skills,
        )

        assertEquals(
            listOf(
                HealthDay(date = LocalDate.of(2026, 9, 10), steps = 9000, distanceKm = 6.5, activeKcal = 320, sleepMinutes = 460, restingHr = 58),
                HealthDay(date = LocalDate.of(2026, 9, 11), steps = 1200, distanceKm = 0.9, activeKcal = 40, sleepMinutes = 0, restingHr = null),
            ),
            archive.healthDays,
        )

        assertEquals(
            listOf(
                MeasurementEntry(id = 0, site = MeasurementSite.WAIST, valueCm = 82.5, takenAtMs = 100),
                MeasurementEntry(id = 0, site = MeasurementSite.UPPER_ARM, valueCm = 36.0, takenAtMs = 200),
            ),
            archive.measurements,
        )

        assertEquals(
            listOf(
                ExportWriter.ExerciseMeta(name = "One-Arm Push-up", muscleGroup = "PUSH", isWeighted = false, metric = "REPS", category = ""),
                ExportWriter.ExerciseMeta(name = "Front Lever Hold", muscleGroup = "CORE", isWeighted = false, metric = "DURATION", category = ""),
            ),
            archive.exercises,
        )
        assertEquals(ExportWriter.IdleSnapshot(12_345L, 7, 1.24, 5_000, lifetimeEssence = 40_000L), archive.idle)
        assertEquals(
            ExportWriter.GachaSnapshot(3, "ember", figureStreak = 2, rollLevelMark = 15, relicPity = 3, drawsSpent = 11, offeringsMade = 4, veilGrantVersion = 1),
            archive.gacha,
        )
        assertEquals(
            listOf(
                ExportWriter.CrestFrameSnapshot("ember", 100),
                ExportWriter.CrestFrameSnapshot("verdant", 200),
            ),
            archive.crestFrames,
        )
        assertEquals(
            listOf(ExportWriter.RelicSnapshot("Gate of Return", 1.31, 300, "return.gate", 2)),
            archive.relics,
        )
    }

    @Test
    fun `v7 archive without the v8 Veil fields still reads, lifetime falling back to essence`() {
        val v7 = """
            {"formatVersion":7,"exportedAtMs":42,
             "profile":{"name":"Old Lifter","totalXp":55,"currentTitleId":null},
             "trainingMode":"STRENGTH",
             "presets":[],"sessions":[],"stats":[],"titles":[],"skills":[],"healthDays":[],
             "idle":{"essence":900,"shadows":3,"relicMultiplier":1.2,"lastCollectedAtMs":5},
             "gacha":{"rolls":2,"equippedFrame":"iron"}}
        """.trimIndent()

        val archive = ExportReader.read(v7).getOrThrow()

        assertEquals(900L, archive.idle!!.lifetimeEssence)
        assertEquals(ExportWriter.GachaSnapshot(rolls = 2, equippedFrame = "iron"), archive.gacha)
        assertEquals("no grant recorded, so the catch-up runs for it", 0, archive.gacha!!.veilGrantVersion)
    }

    @Test
    fun `v9 archive with set kinds and no custom exercises still reads`() {
        val v9 = """
            {"formatVersion":9,"exportedAtMs":42,
             "profile":{"name":"Old Lifter","totalXp":55,"currentTitleId":null},
             "trainingMode":"STRENGTH",
             "presets":[],"stats":[],"titles":[],"skills":[],"healthDays":[],
             "exercises":[{"name":"Back Squat","muscleGroup":"LEGS","isWeighted":true,"metric":"REPS","category":""}],
             "sessions":[{"label":"Legs","startedAtMs":1,"completedAtMs":2,"sets":[
               {"exerciseId":1,"exerciseName":"Back Squat","setIndex":0,"reps":8,"weightKg":60.0,"done":true,"warmup":true},
               {"exerciseId":1,"exerciseName":"Back Squat","setIndex":1,"reps":5,"weightKg":100.0,"done":true},
               {"exerciseId":1,"exerciseName":"Back Squat","setIndex":2,"reps":6,"weightKg":80.0,"done":true,"kind":"drop"}]}]}
        """.trimIndent()

        val archive = ExportReader.read(v9).getOrThrow()

        assertEquals(9, archive.formatVersion)
        assertEquals(
            listOf(SetKind.WARMUP, SetKind.WORKING, SetKind.DROP),
            archive.sessions.single().second.map { it.kind },
        )
        assertTrue("a v9 archive has no custom exercises", archive.exercises.none { it.custom })
        assertEquals("", archive.exercises.single().muscles)
    }

    @Test
    fun `v7 relics carry no house id and are placed in houses without losing one`() {
        val v7 = """
            {"formatVersion":7,"exportedAtMs":42,
             "profile":{"name":"Old Lifter","totalXp":55,"currentTitleId":null},
             "trainingMode":"STRENGTH",
             "presets":[],"sessions":[],"stats":[],"titles":[],"skills":[],"healthDays":[],
             "relics":[{"name":"Fang of the Mark","multiplier":1.2,"drawnAtMs":1},
                       {"name":"Greater Crown of the Abyss","multiplier":1.5,"drawnAtMs":2},
                       {"name":"Sigil of the Margin","multiplier":1.3,"drawnAtMs":3}]}
        """.trimIndent()

        val archive = ExportReader.read(v7).getOrThrow()

        assertEquals(listOf("", "", ""), archive.relics.map { it.relicId })
        val placed = RelicHouses.place(
            archive.relics.mapIndexed { i, r -> RelicRow(i.toLong(), r.relicId.ifBlank { null }, r.name, r.multiplier, r.drawnAtMs, r.refinements) },
        )
        assertEquals("every relic is kept", 3, placed.size)
        assertEquals(setOf(1.2, 1.5, 1.3), placed.map { it.multiplier }.toSet())
        assertTrue(placed.all { RelicHouses.byId(it.relicId) != null })
    }

    @Test
    fun `v4 archive without v5 sections restores with absent-marker defaults`() {
        // A v4 archive carries no idle/gacha/cosmetic state and no profile
        // device fields. Every v5 field must read as ABSENT (null/empty), not
        // as a zeroed value — the importer treats absence as "leave the local
        // rows alone", so a zeroed default here would wipe them.
        val v4 = """
            {"formatVersion":4,"exportedAtMs":42,
             "profile":{"name":"Old Lifter","totalXp":55,"currentTitleId":null},
             "trainingMode":"STRENGTH",
             "presets":[],"sessions":[],"stats":[],"titles":[],"skills":[],"healthDays":[],
             "measurements":[]}
        """.trimIndent()

        val archive = ExportReader.read(v4).getOrThrow()

        assertEquals(4, archive.formatVersion)
        assertNull(archive.heightCm)
        assertNull(archive.sex)
        assertNull(archive.inkStyle)
        assertNull(archive.idle)
        assertNull(archive.gacha)
        assertTrue(archive.exercises.isEmpty())
        assertTrue(archive.crestFrames.isEmpty())
        assertTrue(archive.relics.isEmpty())
    }

    @Test
    fun `v3 archive without measurement sections restores with empty defaults`() {
        val v3 = """
            {"formatVersion":3,"exportedAtMs":42,
             "profile":{"name":"Old Lifter","totalXp":55,"currentTitleId":null},
             "trainingMode":"STRENGTH",
             "presets":[],"sessions":[],"stats":[],"titles":[],"skills":[],"healthDays":[]}
        """.trimIndent()

        val archive = ExportReader.read(v3).getOrThrow()

        assertTrue(archive.measurements.isEmpty())
    }

    @Test
    fun `legacy archive with a measurementGoals section still restores`() {
        // Goals were removed from the app, but v4 archives written before the
        // removal carry the section. The reader must ignore it, never fail.
        val legacy = """
            {"formatVersion":4,"exportedAtMs":42,
             "profile":{"name":"Old Lifter","totalXp":55,"currentTitleId":null},
             "trainingMode":"STRENGTH",
             "presets":[],"sessions":[],"stats":[],"titles":[],"skills":[],"healthDays":[],
             "measurements":[{"site":"WAIST","valueCm":82.5,"takenAtMs":100}],
             "measurementGoals":[{"site":"WAIST","targetCm":80.0,"setAtMs":90,"startCm":85.0,"achievedAtMs":null}]}
        """.trimIndent()

        val archive = ExportReader.read(legacy).getOrThrow()

        assertEquals(
            listOf(MeasurementEntry(id = 0, site = MeasurementSite.WAIST, valueCm = 82.5, takenAtMs = 100)),
            archive.measurements,
        )
    }

    @Test
    fun `session title and both notes survive a real write then read`() {
        // Regression: the writer omitted these three keys entirely, so every
        // restore silently blanked the titles and public notes and DESTROYED
        // the private notes — the one thing in the archive with no other copy.
        val session = WorkoutSession(
            id = 4,
            presetId = null,
            label = "Push",
            startedAtMs = 1_000,
            completedAtMs = 2_000,
            xpAwarded = 120,
            strengthScore = 88,
            title = "Rainy morning \"grind\"",
            note = "Felt strong on dips.",
            privateNote = "Shoulder twinge \\ watch it",
        )
        val json = ExportWriter.write(
            profile = PlayerProfile(),
            trainingMode = TrainingMode.STRENGTH,
            presets = emptyList(),
            sessions = listOf(session to emptyList()),
            stats = emptyList(),
            titles = emptyList(),
            skills = emptyList(),
            healthDays = emptyList(),
            exportedAtMs = 1,
        )

        val restored = ExportReader.read(json).getOrThrow().sessions.single().first

        assertEquals("Rainy morning \"grind\"", restored.title)
        assertEquals("Felt strong on dips.", restored.note)
        assertEquals("Shoulder twinge \\ watch it", restored.privateNote)
    }

    @Test
    fun `v1 archive without new sections restores with defaults`() {
        // Hand-written v1-shaped archive: no trainingMode, skills or healthDays.
        val v1 = """
            {"formatVersion":1,"exportedAtMs":42,
             "profile":{"name":"Old Lifter","totalXp":55,"currentTitleId":null},
             "presets":[],"sessions":[],"stats":[],"titles":[]}
        """.trimIndent()

        val archive = ExportReader.read(v1).getOrThrow()

        assertEquals(1, archive.formatVersion)
        assertEquals("Old Lifter", archive.profile.name)
        assertEquals(TrainingMode.STRENGTH, archive.trainingMode)
        assertTrue(archive.skills.isEmpty())
        assertTrue(archive.healthDays.isEmpty())
        assertNull(archive.settings)
    }

    @Test
    fun `malformed json fails without throwing`() {
        listOf(
            "",
            "{not json",
            "{\"formatVersion\":2,",
            "{\"formatVersion\":2,\"exportedAtMs\":0}", // missing profile section
            "{\"formatVersion\":2,\"exportedAtMs\":0,\"profile\":{\"name\":\"x\"}}", // missing presets/sessions/stats/titles
            "[]", // wrong top-level type
            "{\"formatVersion\":true}",
        ).forEach { bad ->
            val result = ExportReader.read(bad)
            assertTrue("expected failure for <$bad>", result.isFailure)
            assertNotNull(result.exceptionOrNull()?.message)
        }
    }

    @Test
    fun `settings section must contain objects of string values`() {
        val archive = fullArchiveJson()
        val malformed = listOf(
            "null", "true", "[]", "\"text\"", "42",
            "{\"prefs\":null}", "{\"prefs\":[]}", "{\"prefs\":\"text\"}",
            "{\"prefs\":{\"key\":null}}", "{\"prefs\":{\"key\":true}}",
            "{\"prefs\":{\"key\":42}}", "{\"prefs\":{\"key\":[]}}",
            "{\"prefs\":{\"key\":{}}}",
        )
        malformed.forEach { section ->
            val json = archive.dropLast(1) + ",\"settings\":$section}"
            val result = ExportReader.read(json)
            assertTrue("expected failure for settings $section", result.isFailure)
            assertTrue(result.exceptionOrNull()?.message?.contains("settings") == true)
        }
        val empty = archive.dropLast(1) + ",\"settings\":{}}"
        assertEquals(emptyMap<String, Map<String, String>>(), ExportReader.read(empty).getOrThrow().settings)
    }

    @Test
    fun `future formatVersion fails`() {
        // Derived from the constant so the guard survives the next format bump.
        val future = fullArchiveJson().replace(
            "\"formatVersion\":${ExportWriter.FORMAT_VERSION}",
            "\"formatVersion\":${ExportWriter.FORMAT_VERSION + 1}",
        )
        val result = ExportReader.read(future)
        assertTrue(result.isFailure)
        assertTrue(result.exceptionOrNull()!!.message!!.contains("${ExportWriter.FORMAT_VERSION + 1}"))
    }
}
