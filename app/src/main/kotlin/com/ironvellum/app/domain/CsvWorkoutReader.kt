package com.ironvellum.app.domain

import com.ironvellum.app.R
import com.ironvellum.app.data.Words
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/**
 * Reads a Strong, Hevy or FitNotes CSV export (one row per set) into
 * [ParsedImport]. Strong and Hevy repeat the workout fields on every row;
 * FitNotes has none, so a date is a workout.
 *
 * Formats are evidence-based, not guessed:
 * - Strong header `Date,Workout Name,Duration,Exercise Name,Set Order,Weight,
 *   Reps,Distance,Seconds,Notes[,Workout Notes][,RPE]`, Date
 *   `2020-12-30 18:51:52`, Duration `2h 38m` — as shipped by the app's own
 *   exporter (verified against a real export published in
 *   github.com/AlexandrosKyriakakis/StrongAppAnalytics). Strong's Weight has
 *   NO unit column: it follows the exporter's app setting, so the review step
 *   asks; [strongWeightIsLbs] converts on the way in and no guess is silent.
 *   Newer Strong 6.x exports may be semicolon-delimited and name units in the
 *   header: `Workout #,Date,...,Duration (sec),...,Weight (kg),...,
 *   Distance (meters),...`. That layout is self-describing, so no unit prompt is shown.
 * - Hevy header `"title","start_time","end_time","description","exercise_title",
 *   "superset_id","exercise_notes","set_index","set_type",
 *   "weight_kg"|"weight_lbs","reps","distance_km"|"distance_miles",
 *   "duration_seconds","rpe"`, timestamps like `"22 Dec 2025, 08:00"` —
 *   verified against github.com/matanabudy/workout-data-sync's sample export
 *   and the Hevy help centre. Hevy's paired kg/lb columns are BOTH parsed,
 *   preferring the kg one.
 * - FitNotes (Android) header `Date,Exercise,Category,Weight,Weight Unit,Reps,
 *   Distance,Distance Unit,Time[,Comment]`, built by the app's own exporter
 *   (decompiled FitNotes 25.1, class Z0.c, in github.com/stoyanov-x/fitnotes-research;
 *   real files: github.com/LiamMorrow/LiftLog tests/csv-import-test-files/
 *   fitnotes-android-export-{kgs,lbs-edge-cases}.csv, github.com/douglastkaiser/
 *   kaiserlift tests/example_use). `Comment` exists only when the lifter ticks
 *   "Include comments in export". Date is `2019-07-01` (no time of day); the
 *   weight unit rides on EVERY row (`kgs` / `lbs`) and is blank when the
 *   exercise has no weight; `Distance Unit` is m / km / ft / mi; `Time` is
 *   a duration, `H:MM:SS`, e.g. `0:00:30`. Cells a movement does not
 *   use are blank. There is no workout name, id or set number: all rows of one
 *   Date are one workout, sets in file order. Older files (pumpR's 2015
 *   exports, github.com/magnusnissel/pumpR) carry the unit in the header,
 *   `Weight (kgs)`, and the FitNotes iOS importer's documented spec
 *   (getfitnotes.com/docs/migrate-from-other-apps.html) uses `Weight (kg)` +
 *   `Weight (lbs)` columns, `Notes` for comments and yd/cm/in distance units;
 *   all three shapes are read. Self-describing like Hevy, so no unit question.
 *
 * Pure Kotlin: parsing runs off the main thread and must stay unit-testable.
 */
object CsvWorkoutReader {

    enum class Source { STRONG, HEVY, FITNOTES }

    enum class WeightUnit { KG, LB }

    /** A thing that went wrong the lifter can act on. Never a stack trace. */
    data class Problem(val message: String)

    data class ParsedSet(
        val exerciseName: String,
        /** Order within one exercise block, as the exporting app numbered it. */
        val setIndex: Int,
        val reps: Int,
        /** Already in kg; Strong rows converted when [ParsedImport] says so. */
        val weightKg: Double?,
        val distanceM: Double?,
        val durationSec: Int?,
        /** normal / warmup / dropset / failure; Strong exports carry none. */
        val setType: String,
        val rpe: Double?,
        /** Per-set note (Strong `Notes`, Hevy `exercise_notes`). */
        val notes: String,
        /** Hevy `superset_id`: shared by the adjacent exercises done as one superset. */
        val supersetGroup: Int? = null,
        /** The app's own export's `Modifiers` column ("deficit", "tempo, paused"); blank for every other source. */
        val modifiers: String = "",
    )

    data class ParsedWorkout(
        val label: String,
        val startedAtMs: Long,
        /** End time when the format carries one; start + Duration for Strong. */
        val completedAtMs: Long?,
        /** Workout-level notes (Strong `Workout Notes`, Hevy `description`). */
        val notes: String,
        val sets: List<ParsedSet>,
    )

    data class ParsedImport(
        val source: Source,
        val workouts: List<ParsedWorkout>,
        /**
         * Strong only: the unit the file's Weight column was read as. Null for
         * Hevy and FitNotes, whose files self-describe. The review step shows the guess.
         */
        val units: WeightUnit?,
        val problems: List<Problem>,
        /** True when the export names the unit instead of relying on a Strong app preference. */
        val weightUnitIsExplicit: Boolean = false,
    ) {
        val totalSets: Int get() = workouts.sumOf { it.sets.size }

        val dateRange: Pair<Long, Long>?
            get() = workouts.minOfOrNull { it.startedAtMs }?.let { min ->
                maxOf(workouts.maxOf { it.completedAtMs ?: it.startedAtMs }, min) to min
            }
    }

    /** A quoted field still open at the end of the file; [row] is the 1-based row it opened on. */
    class UnterminatedQuote(val row: Int) : IllegalArgumentException("Unterminated quoted field on row $row")

    /**
     * RFC 4180-style quoted fields, including embedded delimiters/newlines and doubled quotes.
     * The first record selects comma or semicolon as the delimiter. Hand-rolled.
     * Throws [UnterminatedQuote] when the file ends inside a quoted field.
     */
    fun parseCsv(text: String): List<List<String>> {
        val delimiter = csvDelimiter(text)
        val rows = mutableListOf<MutableList<String>>(mutableListOf())
        val field = StringBuilder()
        var inQuotes = false
        var quoteRow = 0
        var i = 0
        val n = text.length
        // A bare CR is a line terminator in classic Mac/Excel exports; CRLF and
        // LF are handled by the same branch below.
        while (i < n) {
            val c = text[i]
            when {
                inQuotes -> when (c) {
                    '"' -> if (i + 1 < n && text[i + 1] == '"') {
                        field.append('"'); i++
                    } else {
                        inQuotes = false
                    }
                    // A line break inside a quoted note is kept, but always as
                    // LF: a file re-saved on Windows would otherwise carry a
                    // stray CR into the lifter's note.
                    '\r' -> {
                        if (i + 1 < n && text[i + 1] == '\n') i++
                        field.append('\n')
                    }
                    else -> field.append(c)
                }
                // A quote opens a quoted field only at the field's start
                // (RFC 4180, and how Excel reads it). Mid-field it is a literal
                // character, so one stray quote in a note cannot swallow every
                // row after it.
                c == '"' && field.isEmpty() -> {
                    inQuotes = true
                    quoteRow = rows.size
                }
                c == delimiter -> {
                    rows.last().add(field.toString()); field.setLength(0)
                }
                c == '\r' || c == '\n' -> {
                    if (c == '\r' && i + 1 < n && text[i + 1] == '\n') i++
                    rows.last().add(field.toString()); field.setLength(0)
                    rows.add(mutableListOf())
                }
                else -> field.append(c)
            }
            i++
        }
        // A truncated export ending inside a quoted note would otherwise fold every
        // row after the quote into that note and drop those sets without a word.
        if (inQuotes) throw UnterminatedQuote(quoteRow)
        rows.last().add(field.toString())
        return rows.filter { it.any { f -> f.isNotBlank() } }
    }

    fun read(text: String, strongWeightIsLbs: Boolean = false): ParsedImport {
        // A BOM (Excel's "CSV UTF-8") is dropped once here: left in, it hid the
        // Date column from the per-format column lookup and every row was skipped.
        val rows = try {
            parseCsv(text.removePrefix("\uFEFF"))
        } catch (e: UnterminatedQuote) {
            return ParsedImport(
                Source.STRONG,
                emptyList(),
                null,
                listOf(unrelated(Words.text(UiText.res(R.string.settings_import_unterminated_quote_error, e.row)))),
            )
        }
        val header = rows.firstOrNull()?.map { it.trim() }
            ?: return ParsedImport(Source.STRONG, emptyList(), null, listOf(unrelated("The file is empty.")))
        return when (sourceForHeader(header)) {
            Source.STRONG -> readStrong(rows, strongWeightIsLbs)
            Source.HEVY -> readHevy(rows)
            Source.FITNOTES -> readFitNotes(rows)
            null -> ParsedImport(
                Source.STRONG,
                emptyList(),
                null,
                listOf(
                    unrelated(
                        "This file is not a Strong, Hevy or FitNotes export. Expected a Strong, Hevy or FitNotes header row - found " +
                            "\"${header.take(3).joinToString(", ")}\".",
                    ),
                ),
            )
        }
    }

    internal fun sourceForHeader(header: List<String>): Source? = when {
        header.any { it.equals("Date", true) } &&
            header.any { it.equals("Set Order", true) } -> Source.STRONG
        header.firstOrNull()?.equals("title", true) == true &&
            header.any { it.equals("exercise_title", true) } -> Source.HEVY
        header.firstOrNull()?.equals("Date", true) == true &&
            header.any { it.equals("Exercise", true) } &&
            header.any { it.equals("Category", true) } &&
            header.any { it.startsWith("Weight", true) } -> Source.FITNOTES
        else -> null
    }

    private fun unrelated(message: String) = Problem(message)

    private fun csvDelimiter(text: String): Char {
        var commas = 0
        var semicolons = 0
        var inQuotes = false
        var i = 0
        while (i < text.length) {
            val c = text[i]
            if (c == '"') {
                if (inQuotes && i + 1 < text.length && text[i + 1] == '"') {
                    i++
                } else {
                    inQuotes = !inQuotes
                }
            } else if (!inQuotes) {
                if (c == ',') commas++
                if (c == ';') semicolons++
                if (c == '\r' || c == '\n') break
            }
            i++
        }
        return if (semicolons > commas) ';' else ','
    }

    // ------------------------------------------------------------------ Strong

    private val STRONG_DURATION = Regex("(?:(\\d+)\\s*h)?\\s*(?:(\\d+)\\s*m)?\\s*(?:(\\d+)\\s*s)?\\s*")

    private fun readStrong(rows: List<List<String>>, lbs: Boolean): ParsedImport {
        val header = rows.first().map { it.trim() }
        val col = header.associate { it.lowercase() to header.indexOf(it) }
        val problems = mutableListOf<Problem>()
        val explicitUnit = when {
            col.containsKey("weight (lbs)") -> WeightUnit.LB
            col.containsKey("weight (kg)") -> WeightUnit.KG
            else -> null
        }
        val unit = explicitUnit ?: if (lbs) WeightUnit.LB else WeightUnit.KG
        val factor = if (unit == WeightUnit.LB) LB_TO_KG else 1.0

        val workouts = LinkedHashMap<String, MutableList<ParsedSet>>()
        val meta = LinkedHashMap<String, Pair<Long, Long?>>() // key -> (start, completed)
        val setNotes = LinkedHashMap<String, MutableMap<Int, String>>()
        val workoutNotes = LinkedHashMap<String, String>()
        val rpes = LinkedHashMap<String, MutableMap<Int, Double>>()

        rows.drop(1).forEachIndexed { rowNo, row ->
            fun str(name: String) = col[name.lowercase()]?.let { row.getOrNull(it) }?.trim() ?: ""
            val date = str("Date")
            val name = str("Workout Name")
            val start = parseStrongDate(date) ?: run {
                problems += Problem("Row ${rowNo + 2}: unreadable date \"$date\" — skipped.")
                return@forEachIndexed
            }
            val durationSec = parseStrongDuration(str("Duration"))
                ?: str("Duration (sec)").toDoubleOrNull()?.toLong()
            val key = "$date\u0000$name"
            val sets = workouts.getOrPut(key) { mutableListOf() }
            meta.putIfAbsent(key, start to durationSec?.let { start + it * 1000L })
            val idx = str("Set Order").toIntOrNull() ?: (sets.size + 1)
            // Notes and RPE key on the row's position in this workout's set
            // list, not Set Order: Strong restarts Set Order at 1 for every
            // exercise block, so two exercises' set 1 would overwrite each other.
            val position = sets.size
            str("Workout Notes").takeIf { it.isNotBlank() }?.let { workoutNotes.putIfAbsent(key, it) }
            str("Notes").takeIf { it.isNotBlank() }?.let { setNotes.getOrPut(key) { mutableMapOf() }[position] = it }
            str("RPE").toDoubleOrNull()?.let { rpes.getOrPut(key) { mutableMapOf() }[position] = it }
            sets += ParsedSet(
                exerciseName = str("Exercise Name"),
                setIndex = idx,
                reps = str("Reps").toDoubleOrNull()?.toInt() ?: 0,
                weightKg = (
                    str("Weight (kg)").toDoubleOrNull()
                        ?: str("Weight (lbs)").toDoubleOrNull()
                        ?: str("Weight").toDoubleOrNull()
                    )?.let { round3(it * factor) },
                distanceM = str("Distance (meters)").toDoubleOrNull()?.let(::round3)
                    ?: str("Distance (km)").toDoubleOrNull()?.let { round3(it * 1000.0) }
                    ?: str("Distance").toDoubleOrNull()?.let { round3(it * 1000.0) },
                durationSec = str("Seconds").toDoubleOrNull()?.toInt(),
                // Strong itself writes no set type; Ironvellum's own export adds
                // a trailing `Set Type` column so its warm-ups read back.
                setType = str("Set Type").lowercase().ifBlank { "normal" },
                rpe = null,
                notes = "",
                modifiers = str("Modifiers"),
            )
        }

        val parsed = workouts.map { (key, sets) ->
            val (start, completed) = meta.getValue(key)
            val label = key.substringAfter('\u0000')
            val notes = setNotes[key]
            val rpeMap = rpes[key]
            ParsedWorkout(
                label = label.ifBlank { "Imported workout" },
                startedAtMs = start,
                completedAtMs = completed,
                // Workout Notes is the workout-level column; it becomes the
                // session's PRIVATE note at merge time. Per-set Notes ride
                // their set.
                notes = workoutNotes[key] ?: "",
                sets = sets.mapIndexed { i, s ->
                    s.copy(rpe = rpeMap?.get(i), notes = notes?.get(i) ?: "")
                },
            )
        }
        return ParsedImport(Source.STRONG, parsed, unit, problems, explicitUnit != null)
    }

    /**
     * Evidence: `2020-12-30 18:51:52` (local wall clock, no zone — read in the
     * device zone per the plan). Some locale exports use `30/12/2020 18:51`;
     * both are accepted and the fallback is reported in the final report, not
     * silently.
     */
    fun parseStrongDate(raw: String): Long? {
        val s = raw.trim()
        return runCatching {
            LocalDateTime.parse(s).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        }.recoverCatching {
            val fmt = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")
            LocalDateTime.parse(s, fmt).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        }.recoverCatching {
            val fmt = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm")
            LocalDateTime.parse(s, fmt).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        }.getOrNull()
    }

    /** `2h 38m`, `1h 6m`, `45m`, `30s`. */
    fun parseStrongDuration(raw: String): Long? {
        val s = raw.trim()
        if (s.isEmpty()) return null
        val m = STRONG_DURATION.matchEntire(s) ?: return null
        val (h, min, sec) = m.destructured
        val total = (h.toIntOrNull() ?: 0) * 3600L + (min.toIntOrNull() ?: 0) * 60L + (sec.toIntOrNull() ?: 0)
        return if (total > 0) total else null
    }

    // -------------------------------------------------------------------- Hevy

    private val HEVY_MONTHS = mapOf(
        "jan" to 1, "feb" to 2, "mar" to 3, "apr" to 4, "may" to 5, "jun" to 6,
        "jul" to 7, "aug" to 8, "sep" to 9, "oct" to 10, "nov" to 11, "dec" to 12,
    )

    private fun readHevy(rows: List<List<String>>): ParsedImport {
        val header = rows.first().map { it.trim() }
        val col = header.associate { it.lowercase() to header.indexOf(it) }
        val problems = mutableListOf<Problem>()

        data class Row(val start: Long, val end: Long?, val title: String, val desc: String, val parsed: ParsedSet)

        val parsedRows = mutableListOf<Row>()
        rows.drop(1).forEachIndexed { rowNo, row ->
            fun str(name: String) = col[name.lowercase()]?.let { row.getOrNull(it) }?.trim() ?: ""
            fun dbl(name: String) = str(name).toDoubleOrNull()
            val startStr = str("start_time")
            val start = parseHevyDate(startStr) ?: run {
                problems += Problem("Row ${rowNo + 2}: unreadable start_time \"$startStr\" — skipped.")
                return@forEachIndexed
            }
            // Weight: prefer the kg column, fall back to lb.
            val weightKg = dbl("weight_kg") ?: dbl("weight_lbs")?.let { round3(it * LB_TO_KG) }
            val distanceM = dbl("distance_km")?.let { round3(it * 1000.0) }
                ?: dbl("distance_miles")?.let { round3(it * 1609.344) }
            parsedRows += Row(
                start = start,
                end = parseHevyDate(str("end_time")),
                title = str("title").ifBlank { "Imported workout" },
                desc = str("description"),
                parsed = ParsedSet(
                    exerciseName = str("exercise_title"),
                    setIndex = str("set_index").toIntOrNull() ?: 0,
                    reps = dbl("reps")?.toInt() ?: 0,
                    weightKg = weightKg,
                    distanceM = distanceM,
                    durationSec = dbl("duration_seconds")?.toInt(),
                    setType = str("set_type").lowercase().ifBlank { "normal" },
                    rpe = dbl("rpe"),
                    notes = str("exercise_notes"),
                    supersetGroup = str("superset_id").toDoubleOrNull()?.toInt(),
                ),
            )
        }

        val workouts = parsedRows
            .groupBy { it.start to it.title.lowercase().trim() }
            .map { (_, group) ->
                val first = group.first()
                ParsedWorkout(
                    label = first.title,
                    startedAtMs = first.start,
                    completedAtMs = group.mapNotNull { it.end }.maxOrNull(),
                    // Hevy's description is the workout-level note; PRIVATE only.
                    notes = first.desc,
                    sets = group.map { it.parsed },
                )
            }
        return ParsedImport(Source.HEVY, workouts, null, problems)
    }

    /**
     * Evidence: `"22 Dec 2025, 08:00"` (d MMM yyyy, HH:mm — note the comma
     * inside the quoted field). Older exports used ISO `2025-12-22 08:00`;
     * both are accepted.
     */
    fun parseHevyDate(raw: String): Long? {
        val s = raw.trim()
        runCatching { return OffsetDateTime.parse(s).toInstant().toEpochMilli() }
        runCatching {
            return LocalDateTime.parse(s).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        }
        val m = Regex("(\\d{1,2})\\s+([A-Za-z]{3,})\\s+(\\d{4}),\\s*(\\d{1,2}):(\\d{2})").matchEntire(s)
            ?: return null
        val (d, monName, y, hh, mm) = m.destructured
        val mon = HEVY_MONTHS[monName.take(3).lowercase()] ?: return null
        return LocalDateTime.of(y.toInt(), mon, d.toInt(), hh.toInt(), mm.toInt())
            .atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
    }

    // ---------------------------------------------------------------- FitNotes

    /** Metres per FitNotes distance unit; the first four are what the app writes, the rest the iOS spec. */
    private val FITNOTES_DISTANCE_M = mapOf(
        "m" to 1.0, "km" to 1000.0, "ft" to 0.3048, "mi" to 1609.344,
        "yd" to 0.9144, "cm" to 0.01, "in" to 0.0254,
    )

    private fun readFitNotes(rows: List<List<String>>): ParsedImport {
        val header = rows.first().map { it.trim() }
        val col = header.associate { it.lowercase() to header.indexOf(it) }
        val problems = mutableListOf<Problem>()
        // `Weight` / `Weight (kgs)` / iOS `Weight (kg)` + `Weight (lbs)`; never `Weight Unit`.
        val weightCols = header.indices.filter {
            val h = header[it].lowercase()
            h.startsWith("weight") && !h.contains("unit")
        }
        val commentCol = col["comment"] ?: col["notes"]
        var unreadableUnits = 0

        val days = LinkedHashMap<LocalDate, MutableList<ParsedSet>>()
        val setCount = HashMap<Pair<LocalDate, String>, Int>()
        rows.drop(1).forEachIndexed { rowNo, row ->
            fun str(name: String) = col[name.lowercase()]?.let { row.getOrNull(it) }?.trim() ?: ""
            val dateStr = str("Date")
            val date = runCatching { LocalDate.parse(dateStr) }.getOrNull() ?: run {
                problems += Problem("Row ${rowNo + 2}: unreadable date \"$dateStr\" — skipped.")
                return@forEachIndexed
            }
            val name = str("Exercise")
            if (name.isEmpty()) {
                problems += Problem("Row ${rowNo + 2}: no exercise name — skipped.")
                return@forEachIndexed
            }

            // The unit is the header's (`kgs`, `lbs`) or, in the current export, this row's own.
            val weightCol = weightCols.firstOrNull { row.getOrNull(it)?.trim()?.toDoubleOrNull() != null }
            val weightKg = weightCol?.let { c ->
                val factor = fitNotesWeightFactor(header[c]) ?: fitNotesWeightFactor(str("Weight Unit"))
                if (factor == null) unreadableUnits++
                factor?.let { round3(row[c].trim().toDouble() * it) }
            }
            val distance = str("Distance").toDoubleOrNull()?.takeIf { it > 0.0 }
            val distanceM = distance?.let { d ->
                val metres = FITNOTES_DISTANCE_M[str("Distance Unit").lowercase()]
                if (metres == null) unreadableUnits++
                metres?.let { round3(d * it) }
            }

            val index = (setCount[date to name] ?: 0) + 1
            setCount[date to name] = index
            days.getOrPut(date) { mutableListOf() } += ParsedSet(
                exerciseName = name,
                setIndex = index,
                reps = str("Reps").toDoubleOrNull()?.toInt() ?: 0,
                weightKg = weightKg,
                distanceM = distanceM,
                durationSec = parseFitNotesTime(str("Time")),
                setType = "normal",
                rpe = null,
                // A set's comment rides its set, as Strong's `Notes` do.
                notes = commentCol?.let { row.getOrNull(it) }?.trim() ?: "",
            )
        }
        if (unreadableUnits > 0) {
            problems += Problem("$unreadableUnits weight or distance values had no readable unit and were left out.")
        }

        val zone = ZoneId.systemDefault()
        val workouts = days.map { (date, sets) ->
            ParsedWorkout(
                label = "FitNotes workout",
                // The file has a date and no time of day; midday keeps it on that
                // date in the device zone and is stable across re-imports.
                startedAtMs = date.atTime(12, 0).atZone(zone).toInstant().toEpochMilli(),
                completedAtMs = null,
                notes = "",
                sets = sets,
            )
        }
        return ParsedImport(Source.FITNOTES, workouts, null, problems)
    }

    /** kg multiplier for a header or `Weight Unit` cell mentioning kgs or lbs, else null. */
    private fun fitNotesWeightFactor(label: String): Double? {
        val s = label.lowercase()
        return when {
            s.contains("kg") -> 1.0
            s.contains("lb") -> LB_TO_KG
            else -> null
        }
    }

    /** `0:00:30`, `25:30` or plain seconds; null when blank, malformed or zero. */
    fun parseFitNotesTime(raw: String): Int? {
        val s = raw.trim()
        if (s.isEmpty()) return null
        val parts = s.split(':').map { it.toIntOrNull() ?: return null }
        if (parts.size > 3) return null
        return parts.fold(0) { acc, p -> acc * 60 + p }.takeIf { it > 0 }
    }

    /**
     * Where each imported set lands, as (exercisePosition, setIndex), for the
     * movement ids of a workout's sets in file order. Each run of one movement
     * is its own block, so a movement done twice stays two blocks; its set
     * numbers count on across both, because the cloud keys a set on
     * (movement, setIndex) and two blocks numbered from 0 would collide. [variations] (a [Variation.key] per set,
     * when known) also starts a new block where it changes inside a run of one movement.
     */
    fun blockPlacements(exerciseIds: List<Long>, variations: List<String> = emptyList()): List<Pair<Int, Int>> {
        val nextIndex = HashMap<Long, Int>()
        var position = -1
        return exerciseIds.mapIndexed { i, id ->
            // A run of one movement splits where its variation changes: a deficit block is not the flat block.
            val moved = i == 0 || exerciseIds[i - 1] != id || variations.getOrNull(i) != variations.getOrNull(i - 1)
            if (moved) position++
            val index = nextIndex.getOrDefault(id, 0)
            nextIndex[id] = index + 1
            position to index
        }
    }

    const val LB_TO_KG = 0.45359237

    private fun round3(v: Double) = Math.round(v * 1000.0) / 1000.0
}
