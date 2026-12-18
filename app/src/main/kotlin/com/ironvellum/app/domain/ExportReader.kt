package com.ironvellum.app.domain

import java.time.LocalDate

/**
 * Hand-rolled JSON reader for the data export. Pure Kotlin so it is
 * unit-testable on the JVM with no Android or org.json dependency.
 * Never throws: malformed input, missing sections and unknown format
 * versions surface as [Result.failure] with a readable message.
 */
object ExportReader {

    data class Archive(
        val formatVersion: Int,
        val exportedAtMs: Long,
        val profile: PlayerProfile,
        val trainingMode: TrainingMode,
        val presets: List<WorkoutPreset>,
        val programs: List<ExportWriter.ProgramSnapshot> = emptyList(),
        val sessions: List<Pair<WorkoutSession, List<SessionSet>>>,
        val stats: List<StatEntry>,
        val titles: List<UnlockedTitle>,
        val skills: List<SkillPractice>,
        val healthDays: List<HealthDay>,
        // Absent in v1-v3 archives, so this defaults to empty — an older
        // backup must still restore.
        val measurements: List<MeasurementEntry> = emptyList(),
        // --- v5 sections; every one is optional so a v4 archive still restores.
        // Device profile fields the archive never carried before: null means
        // "absent", and the importer falls back to the local value.
        val heightCm: Double? = null,
        val sex: String? = null,
        val inkStyle: Boolean? = null,
        /** Real catalogue attributes, matched by name on import. */
        val exercises: List<ExportWriter.ExerciseMeta> = emptyList(),
        val idle: ExportWriter.IdleSnapshot? = null,
        val gacha: ExportWriter.GachaSnapshot? = null,
        val crestFrames: List<ExportWriter.CrestFrameSnapshot> = emptyList(),
        val relics: List<ExportWriter.RelicSnapshot> = emptyList(),
        /**
         * True for the CLOUD copy, which leaves out stats, measurements,
         * Health Connect days, height and sex (device-only by promise). The
         * importer then keeps the restoring device's own copies instead of
         * clearing them.
         */
        val deviceDataOmitted: Boolean = false,
        val settings: Map<String, Map<String, String>>? = null,
        /** 0 when the archive predates the field. */
        val settingsVersion: Int = 0,
        /** v14. Null when the archive has no photos section (older, or the cloud copy): a restore then keeps this device's photos. */
        val photos: List<PhotoSnapshot>? = null,
        val preparationRoutines: List<PreparationRoutine> = emptyList(),
        val sessionPreparations: List<SessionPreparation> = emptyList(),
        val preparationProblems: List<String> = emptyList(),
        /** Null in older archives: keep the device's favourites. */
        val favourites: List<ExportWriter.FavouriteSnapshot>? = null,
    )

    fun read(json: String): Result<Archive> = runCatching {
        val p = Parser(json)
        val root = p.parseDocument()
        val profileObj = root.obj("profile") ?: fail("missing profile")
        val deviceDataOmitted = root.bool("deviceDataOmitted") ?: false
        val preparationProblems = mutableListOf<String>()
        // Count raw identities before malformed records are dropped: a valid survivor is still ambiguous.
        val ambiguousPreparationIds = root.arr("preparationRoutines").orEmpty().mapNotNull { (it as? Obj)?.long("id") }
            .groupingBy { it }.eachCount().filterValues { it > 1 }.keys
        fun <T> preparation(section: String, read: (Obj) -> T): List<T> = (root.arr(section) ?: emptyList()).mapNotNull { value ->
            runCatching { read(value as Obj) }.getOrElse { preparationProblems += "$section: ${it.message}"; null }
        }
        val routines = preparation("preparationRoutines") { o ->
            require(o.long("id") !in ambiguousPreparationIds) { "ambiguous preparation ID ${o.long("id")}" }
            PreparationRoutine(o.long("id") ?: error("missing routine ID"), PreparationKind.valueOf(o.str("kind") ?: error("missing kind")),
                o.str("name")?.takeIf { it.isNotBlank() } ?: error("missing routine name"), PreparationCodec.steps(o.arr("steps") ?: error("missing steps")))
                .also { require(it.id > 0 && it.steps.isNotEmpty()) }
        }
        val sessionPreparations = preparation("sessionPreparations") { o ->
            val snapshot = PreparationCodec.snapshot(o.obj("snapshot") ?: error("missing snapshot"))
            val progress = PreparationCodec.progress(o.obj("progress") ?: error("missing progress"))
            SessionPreparation(o.long("sessionId") ?: error("missing sessionId"), snapshot,
                progress.recovered(snapshot, root.long("exportedAtMs") ?: 0).advance(snapshot, PreparationAction.PAUSE, root.long("exportedAtMs") ?: 0))
        }
        Archive(
            formatVersion = root.int("formatVersion") ?: fail("missing formatVersion"),
            exportedAtMs = root.long("exportedAtMs") ?: fail("missing exportedAtMs"),
            profile = readProfile(profileObj),
            heightCm = profileObj.dbl("heightCm"),
            sex = profileObj.str("sex"),
            inkStyle = profileObj.bool("inkStyle"),
            trainingMode = root.str("trainingMode")?.let { mode ->
                runCatching { TrainingMode.valueOf(mode) }.getOrElse { fail("unknown trainingMode \"$mode\"") }
            } ?: TrainingMode.STRENGTH,
            presets = (root.arr("presets") ?: fail("missing presets")).map { readPreset(it as Obj, preparationProblems) },
            programs = (root.arr("programs") ?: emptyList()).map { o ->
                val value = o as Obj
                val startEpochDay = value.long("mesocycleStartEpochDay")
                val weeks = value.int("mesocycleWeeks") ?: 0
                val deloadWeeksMask = value.long("mesocycleDeloadWeeksMask") ?: 0
                if (startEpochDay == null) {
                    require(weeks == 0 && deloadWeeksMask == 0L) { "program mesocycle missing start" }
                } else {
                    Mesocycle(startEpochDay, weeks, deloadWeeksMask)
                }
                ExportWriter.ProgramSnapshot(
                    value.long("id") ?: fail("program missing id"),
                    value.str("name") ?: fail("program missing name"),
                    value.bool("active") ?: false,
                    (value.arr("presetIds") ?: emptyList()).map { (it as Number).toLong() },
                    startEpochDay,
                    weeks,
                    deloadWeeksMask,
                    (value.arr("weeklyPrescriptions") ?: emptyList()).map { raw ->
                        val plan = raw as Obj
                        WeeklyPrescription(
                            plan.int("week") ?: fail("weekly prescription missing week"),
                            plan.int("targetSets"),
                            plan.int("repLow"),
                            plan.int("repHigh"),
                            plan.int("rir"),
                            plan.int("loadPercent"),
                        )
                    },
                )
            },
            sessions = (root.arr("sessions") ?: fail("missing sessions")).map { readSession(it as Obj) },
            stats = (root.arr("stats") ?: if (deviceDataOmitted) emptyList() else fail("missing stats"))
                .map { readStat(it as Obj) },
            titles = (root.arr("titles") ?: fail("missing titles")).map { readTitle(it as Obj) },
            skills = (root.arr("skills") ?: emptyList()).map { readSkill(it as Obj) },
            healthDays = (root.arr("healthDays") ?: emptyList()).map { readHealthDay(it as Obj) },
            measurements = (root.arr("measurements") ?: emptyList()).map { readMeasurement(it as Obj) },
            exercises = (root.arr("exercises") ?: emptyList()).map { readExerciseMeta(it as Obj) },
            idle = root.obj("idle")?.let { readIdle(it) },
            gacha = root.obj("gacha")?.let { readGacha(it) },
            crestFrames = (root.arr("crestFrames") ?: emptyList()).map { readCrestFrame(it as Obj) },
            relics = (root.arr("relics") ?: emptyList()).map { readRelic(it as Obj) },
            deviceDataOmitted = deviceDataOmitted,
            settings = root.settings(),
            settingsVersion = root.int("settingsVersion") ?: 0,
            photos = root.arr("photos")?.mapNotNull { readPhoto(it as Obj) },
            preparationRoutines = routines,
            sessionPreparations = sessionPreparations,
            preparationProblems = preparationProblems,
            favourites = root.arr("favourites")?.map {
                val favourite = it as Obj
                ExportWriter.FavouriteSnapshot(
                    favourite.str("exerciseName") ?: fail("favourite missing exerciseName"),
                    favourite.long("addedAt") ?: fail("favourite missing addedAt"),
                )
            },
            // Legacy v4 archives may still carry a "measurementGoals" section;
            // the parser absorbs it and we deliberately ignore it — an old
            // backup must restore, not fail.
        ).also {
            // A newer archive may carry fields this build cannot understand.
            if (it.formatVersion > ExportWriter.FORMAT_VERSION) {
                fail("archive formatVersion ${it.formatVersion} is newer than supported ${ExportWriter.FORMAT_VERSION}")
            }
        }
    }.recoverCatching { e ->
        if (e is ReadException) throw e
        throw ReadException("malformed archive: ${e.message}")
    }

    private class ReadException(message: String) : IllegalStateException(message)

    private fun fail(message: String): Nothing = throw ReadException(message)

    private fun readProfile(o: Obj) = PlayerProfile(
        name = o.str("name") ?: fail("profile missing name"),
        totalXp = o.long("totalXp") ?: fail("profile missing totalXp"),
        currentTitleId = o.str("currentTitleId"),
        trainingMode = TrainingMode.STRENGTH,
    )

    private fun readPreset(o: Obj, preparationProblems: MutableList<String>): WorkoutPreset {
        val legacyDay = o.int("scheduledDay")
        val rawDays = o.arr("scheduledDays")
        val days = if (rawDays == null) setOfNotNull(legacyDay) else rawDays.map { raw ->
            when (raw) {
                is Long -> raw.toInt().takeIf { raw in 1..7L }
                is Double -> raw.toInt().takeIf { it.toDouble() == raw && it in 1..7 }
                else -> null
            } ?: fail("preset has invalid scheduled day")
        }.toSet()
        return WorkoutPreset(
            id = o.long("id") ?: 0,
            name = o.str("name") ?: fail("preset missing name"),
            note = o.str("note") ?: "",
            importKey = o.str("importKey"),
            entries = (o.arr("entries") ?: emptyList()).map { e ->
                val entry = e as Obj
                PresetEntry(
                    exerciseId = entry.long("exerciseId") ?: fail("preset entry missing exerciseId"),
                    exerciseName = entry.str("exerciseName") ?: "",
                    targetSets = entry.int("targetSets") ?: fail("preset entry missing targetSets"),
                    targetReps = entry.int("targetReps") ?: fail("preset entry missing targetReps"),
                    targetWeightKg = entry.dbl("targetWeightKg"),
                    modifiers = entry.str("modifiers") ?: "",
                    position = entry.int("position") ?: 0,
                    supersetGroup = entry.int("supersetGroup"),
                    scheme = SetScheme.decode(entry.str("setScheme")),
                    warmup = entry.bool("warmup") == true,
                )
            },
            scheduledDay = days.minOrNull(),
            scheduledDays = days,
            preparation = (o.arr("preparation") ?: emptyList()).mapNotNull { raw ->
                runCatching {
                    val value = raw as Obj
                    PreparationKind.valueOf(value.str("kind") ?: error("missing kind")) to
                        PreparationChoice(PreparationMode.valueOf(value.str("mode") ?: error("missing mode")), value.long("routineId"))
                }.getOrElse { preparationProblems += "preset preparation: ${it.message}"; null }
            }.toMap(),
        )
    }

    private fun readSession(o: Obj) = WorkoutSession(
        id = o.long("id") ?: 0,
        presetId = o.long("presetId"),
        label = o.str("label") ?: fail("session missing label"),
        startedAtMs = o.long("startedAtMs") ?: fail("session missing startedAtMs"),
        completedAtMs = o.long("completedAtMs"),
        durationOverrideSec = o.int("durationOverrideSec")?.takeIf { it > 0 },
        deload = o.bool("deload") ?: false,
        xpAwarded = o.int("xpAwarded") ?: 0,
        strengthScore = o.int("strengthScore") ?: 0,
        // Absent in v1/v2 archives, so default rather than fail — an older
        // backup must still restore.
        title = o.str("title") ?: "",
        note = o.str("note") ?: "",
        privateNote = o.str("privateNote") ?: "",
        // Absent in archives written before the CSV import existed, and absent
        // from every app-logged session's row: default false, never fail.
        imported = o.bool("imported") ?: false,
        // Absent from archives before 1.4 and for every PROFILE workout.
        audience = SessionAudience.fromWire(o.str("audience")),
        // Absent from archives before amending existed and for every
        // trial never amended.
        editedAtMs = o.long("editedAtMs"),
        sealedXp = o.int("sealedXp"),
        // v7, written only when a trial has any: an older archive has none.
        exerciseNotes = (o.arr("exerciseNotes") ?: emptyList()).mapNotNull { n ->
            val note = n as Obj
            val name = note.str("exerciseName")?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            val text = note.str("note")?.trim().orEmpty().take(EXERCISE_NOTE_MAX)
            if (text.isEmpty()) null else ExerciseNote(name, text)
        },
    ) to (o.arr("sets") ?: emptyList()).map { s ->
        val set = s as Obj
        SessionSet(
            id = set.long("id") ?: 0,
            exerciseId = set.long("exerciseId") ?: fail("set missing exerciseId"),
            exerciseName = set.str("exerciseName") ?: "",
            exercisePosition = set.int("exercisePosition") ?: 0,
            setIndex = set.int("setIndex") ?: fail("set missing setIndex"),
            reps = set.int("reps") ?: fail("set missing reps"),
            weightKg = set.dbl("weightKg"),
            // Absent in pre-v4 archives, so default to null — an older backup
            // must still restore.
            durationSec = set.int("durationSec"),
            distanceM = set.dbl("distanceM"),
            grade = set.str("grade"),
            modifiers = set.str("modifiers") ?: "",
            done = set.bool("done") ?: false,
            // v6 warmup and v9 kind, each written only when set: an older archive
            // reads as plain sets, and an unknown kind word reads as a working set.
            kind = if (set.bool("warmup") == true) SetKind.WARMUP else SetKind.fromWire(set.str("kind")),
            warmupDone = set.bool("warmupDone") == true &&
                (set.bool("warmup") == true || SetKind.fromWire(set.str("kind")) == SetKind.WARMUP),
            supersetGroup = set.int("supersetGroup"),
            // v11, only for a rated set: an older archive has none.
            rpe = set.int("rpe"),
            targetRepLow = set.int("targetRepLow"),
            targetRepHigh = set.int("targetRepHigh"),
            targetRir = set.int("targetRir"),
        )
    }

    private fun readStat(o: Obj) = StatEntry(
        takenAtMs = o.long("takenAtMs") ?: fail("stat missing takenAtMs"),
        weightKg = o.dbl("weightKg") ?: fail("stat missing weightKg"),
        heightCm = o.dbl("heightCm") ?: fail("stat missing heightCm"),
        bodyFatPct = o.dbl("bodyFatPct"),
    )

    private fun readTitle(o: Obj) = UnlockedTitle(
        titleId = o.str("titleId") ?: fail("title missing titleId"),
        unlockedAtMs = o.long("unlockedAtMs") ?: fail("title missing unlockedAtMs"),
    )

    private fun readSkill(o: Obj) = SkillPractice(
        skillName = o.str("skillName") ?: fail("skill missing skillName"),
        practicedAtMs = o.long("practicedAtMs") ?: fail("skill missing practicedAtMs"),
        claimed = o.bool("claimed") ?: false,
        value = o.int("value") ?: 0,
        weightKg = o.dbl("weightKg"),
        passed = o.bool("passed") ?: false,
    )

    private fun readHealthDay(o: Obj) = HealthDay(
        date = LocalDate.parse(o.str("date") ?: fail("healthDay missing date")),
        steps = o.int("steps") ?: 0,
        distanceKm = o.dbl("distanceKm") ?: 0.0,
        activeKcal = o.int("activeKcal") ?: 0,
        sleepMinutes = o.int("sleepMinutes") ?: 0,
        restingHr = o.int("restingHr"),
    )

    private fun readMeasurement(o: Obj) = MeasurementEntry(
        site = MeasurementSite.entries.firstOrNull { it.name == o.str("site") }
            ?: fail("measurement missing site"),
        valueCm = o.dbl("valueCm") ?: fail("measurement missing valueCm"),
        takenAtMs = o.long("takenAtMs") ?: fail("measurement missing takenAtMs"),
    )

    /** A photo row this build cannot make sense of (an unknown kind or pose, a name that is not ours) is dropped, never fatal. */
    private fun readPhoto(o: Obj): PhotoSnapshot? {
        val kind = PhotoKind.entries.firstOrNull { it.name == o.str("kind") } ?: return null
        val pose = o.str("pose")?.let { key -> Pose.fromKey(key) ?: return null }
        val file = o.str("file")?.takeIf(PhotoRules::isOurName) ?: return null
        if (kind == PhotoKind.POSE && pose == null) return null
        return PhotoSnapshot(
            kind = kind,
            day = o.long("day") ?: return null,
            sessionStartedAtMs = o.long("session"),
            pose = pose,
            fileName = file,
            takenAtMs = o.long("takenAtMs") ?: 0L,
        )
    }

    private fun readExerciseMeta(o: Obj) = ExportWriter.ExerciseMeta(
        name = o.str("name") ?: fail("exercise missing name"),
        muscleGroup = o.str("muscleGroup") ?: "PULL",
        isWeighted = o.bool("isWeighted") ?: true,
        metric = o.str("metric") ?: "REPS",
        category = o.str("category") ?: "",
        custom = o.bool("custom") ?: false,
        gear = o.str("gear") ?: "",
        muscles = o.str("muscles") ?: "",
    )

    // Tolerant defaults: a hand-edited archive missing one idle field must
    // restore the rest rather than fail outright.
    private fun readIdle(o: Obj) = ExportWriter.IdleSnapshot(
        essence = o.long("essence") ?: 0,
        shadows = o.int("shadows") ?: 0,
        relicMultiplier = o.dbl("relicMultiplier") ?: 1.0,
        lastCollectedAtMs = o.long("lastCollectedAtMs") ?: 0,
        // Before v8 nothing was ever spent, so what is held is what was earned.
        lifetimeEssence = o.long("lifetimeEssence") ?: o.long("essence") ?: 0,
    )

    private fun readGacha(o: Obj) = ExportWriter.GachaSnapshot(
        rolls = o.int("rolls") ?: 0,
        equippedFrame = legacyFrameId(o.str("equippedFrame")),
        figureStreak = o.int("figureStreak") ?: 0,
        rollLevelMark = o.int("rollLevelMark") ?: 0,
        relicPity = o.int("relicPity") ?: 0,
        drawsSpent = o.int("drawsSpent") ?: 0,
        offeringsMade = o.int("offeringsMade") ?: 0,
        veilGrantVersion = o.int("veilGrantVersion") ?: 0,
    )

    private fun readCrestFrame(o: Obj) = ExportWriter.CrestFrameSnapshot(
        frameId = legacyFrameId(o.str("frameId")) ?: fail("crestFrame missing frameId"),
        ownedAtMs = o.long("ownedAtMs") ?: 0,
        source = CrestSource.of(o.str("source")).id,
    )

    /**
     * The top crest frame's catalogue id was "monarch" before the rename; an
     * archive written by an older build still carries it. Mapping it here is
     * what stops a restored crest from pointing at a frame the catalogue no
     * longer answers to, which would silently draw nothing.
     */
    private fun legacyFrameId(id: String?): String? =
        if (id == "monarch") "masterwork" else id

    private fun readRelic(o: Obj) = ExportWriter.RelicSnapshot(
        name = o.str("name") ?: fail("relic missing name"),
        multiplier = o.dbl("multiplier") ?: 1.0,
        drawnAtMs = o.long("drawnAtMs") ?: 0,
        relicId = o.str("relicId") ?: "",
        refinements = o.int("refinements") ?: 0,
    )

    // --- JSON value model ---------------------------------------------------

    internal class Obj(private val map: Map<String, Any?>) {
        fun str(key: String): String? = map[key] as? String
        fun int(key: String): Int? = (map[key] as? Long)?.toInt() ?: (map[key] as? Double)?.toInt()
        fun long(key: String): Long? = (map[key] as? Long) ?: (map[key] as? Double)?.toLong()
        fun dbl(key: String): Double? = (map[key] as? Double) ?: (map[key] as? Long)?.toDouble()
        fun bool(key: String): Boolean? = map[key] as? Boolean
        fun obj(key: String): Obj? = map[key] as? Obj
        @Suppress("UNCHECKED_CAST")
        fun arr(key: String): List<Any?>? = map[key] as? List<Any?>

        fun settings(): Map<String, Map<String, String>>? {
            if (!map.containsKey("settings")) return null
            val section = map["settings"] as? Obj ?: fail("settings must be an object")
            return section.map.mapValues { (file, value) ->
                val entries = value as? Obj ?: fail("settings file \"$file\" must be an object")
                entries.map.mapValues { (key, entry) ->
                    entry as? String ?: fail("settings value \"$file\"/\"$key\" must be a string")
                }
            }
        }
    }

    /** Recursive-descent parser over the raw archive text. */
    internal class Parser(private val s: String) {
        private var i = 0

        fun parseDocument(): Obj {
            skipWs()
            val v = parseValue()
            skipWs()
            if (i < s.length) fail("trailing characters at offset $i")
            return v as? Obj ?: fail("top-level value is not an object")
        }

        private fun parseValue(): Any? {
            if (i >= s.length) fail("unexpected end of input")
            return when (s[i]) {
                '{' -> parseObj()
                '[' -> parseArr()
                '"' -> parseString()
                't' -> literal("true", true)
                'f' -> literal("false", false)
                'n' -> literal("null", null)
                else -> parseNumber()
            }
        }

        private fun parseObj(): Obj {
            expect('{')
            val map = mutableMapOf<String, Any?>()
            skipWs()
            if (peek('}')) return Obj(map)
            while (true) {
                skipWs()
                val key = parseString()
                skipWs()
                expect(':')
                skipWs()
                map[key] = parseValue()
                skipWs()
                when {
                    peek(',') -> {}
                    peek('}') -> return Obj(map)
                    else -> fail("expected ',' or '}' at offset $i")
                }
            }
        }

        private fun parseArr(): List<Any?> {
            expect('[')
            val list = mutableListOf<Any?>()
            skipWs()
            if (peek(']')) return list
            while (true) {
                skipWs()
                list.add(parseValue())
                skipWs()
                when {
                    peek(',') -> {}
                    peek(']') -> return list
                    else -> fail("expected ',' or ']' at offset $i")
                }
            }
        }

        private fun parseString(): String {
            expect('"')
            val sb = StringBuilder()
            while (true) {
                if (i >= s.length) fail("unterminated string")
                when (val c = s[i++]) {
                    '"' -> return sb.toString()
                    '\\' -> {
                        if (i >= s.length) fail("unterminated escape")
                        when (val e = s[i++]) {
                            '"' -> sb.append('"')
                            '\\' -> sb.append('\\')
                            '/' -> sb.append('/')
                            'n' -> sb.append('\n')
                            't' -> sb.append('\t')
                            'r' -> sb.append('\r')
                            'b' -> sb.append('\b')
                            'u' -> {
                                if (i + 4 > s.length) fail("truncated \\u escape")
                                val hex = s.substring(i, i + 4)
                                i += 4
                                val code = hex.toIntOrNull(16) ?: fail("bad \\u escape \"$hex\"")
                                sb.append(code.toChar())
                            }
                            else -> fail("bad escape '\\$e'")
                        }
                    }
                    else -> sb.append(c)
                }
            }
        }

        private fun parseNumber(): Any {
            val start = i
            if (i < s.length && (s[i] == '-' || s[i] == '+')) i++
            while (i < s.length && (s[i].isDigit() || s[i] in "eE.")) i++
            val text = s.substring(start, i)
            if (text.isEmpty()) fail("unexpected character '${s.getOrNull(start)}' at offset $start")
            // Whole numbers parse as Long so ids/timestamps keep full precision.
            text.toLongOrNull()?.let { return it }
            return text.toDoubleOrNull() ?: fail("bad number \"$text\"")
        }

        private fun literal(text: String, value: Any?): Any? {
            if (!s.startsWith(text, i)) fail("bad literal at offset $i")
            i += text.length
            return value
        }

        private fun skipWs() {
            while (i < s.length && s[i].isWhitespace()) i++
        }

        private fun peek(c: Char): Boolean {
            if (i < s.length && s[i] == c) {
                i++
                return true
            }
            return false
        }

        private fun expect(c: Char) {
            if (i >= s.length || s[i] != c) fail("expected '$c' at offset $i")
            i++
        }
    }
}
