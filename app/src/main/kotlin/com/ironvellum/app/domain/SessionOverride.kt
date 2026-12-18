package com.ironvellum.app.domain

/**
 * A manual deload: weighted movements lose 10%; unloaded movements lose one working set. Assisted movements
 * move one real load step toward easier work because assistance is harder when lower.
 */
object Deload {
    /** The share of the working load a deload keeps unless its week says otherwise. */
    const val STANDARD_LOAD_PERCENT = 100 - Progression.DELOAD_PERCENT

    fun apply(
        entry: PresetEntry,
        assisted: Boolean,
        stepKg: Double,
        unit: LoadUnit,
        kit: LoadKit?,
        loadPercent: Int = STANDARD_LOAD_PERCENT,
    ): PresetEntry {
        val load = entry.targetWeightKg
        val lighter = when {
            load != null && assisted -> Progression.nextLoadKg(load, stepKg, unit)
            load != null && load > 0.0 -> Progression.deloadLoadKg(load, stepKg, unit, kit, loadPercent)
            else -> null
        }
        if (lighter != null) {
            val fixed = entry.scheme.backoffFixedKg?.let {
                if (it <= 0.0) 0.0
                else if (assisted) Progression.nextLoadKg(it, stepKg, unit)
                else Progression.deloadLoadKg(it, stepKg, unit, kit, loadPercent)
            }
            return entry.copy(
                targetWeightKg = lighter,
                scheme = if (fixed == null) entry.scheme else entry.scheme.copy(backoffFixedKg = fixed),
            )
        }
        return Lighten.trimOneWorkingSet(entry)
    }
}

/**
 * "Lighten" for one routine entry: one working set fewer (never below one) and one more rep in reserve. The app
 * has no stored target effort, so a rep in reserve is a rep off the target at the same load.
 */
object Lighten {

    /** The working sets [entry] has, whatever its scheme. */
    fun workingSets(entry: PresetEntry): Int = entry.scheme.workingSets(entry.targetSets).coerceAtLeast(1)

    fun canTrim(entry: PresetEntry): Boolean = workingSets(entry) > 1

    /** [entry] lightened; unchanged when it has a single set and nothing to shift. [repsCounted] is false for a hold. */
    fun apply(entry: PresetEntry, repsCounted: Boolean): PresetEntry {
        val trimmed = trim(entry)
        return if (repsCounted) shiftReps(trimmed) else trimmed
    }

    internal fun trimOneWorkingSet(entry: PresetEntry): PresetEntry = trim(entry)

    private fun trim(entry: PresetEntry): PresetEntry {
        if (!canTrim(entry)) return entry
        val scheme = entry.scheme
        return when (scheme.type) {
            SchemeType.TOP_BACKOFF ->
                if (scheme.backoffSets > 1) entry.copy(scheme = scheme.copy(backoffSets = scheme.backoffSets - 1))
                else entry.copy(targetSets = 1, scheme = SetScheme(warmupRamp = scheme.warmupRamp))
            SchemeType.REVERSE_PYRAMID ->
                if (scheme.pyramidSets > 1) entry.copy(scheme = scheme.copy(pyramidSets = scheme.pyramidSets - 1))
                else entry.copy(targetSets = 1, scheme = SetScheme(warmupRamp = scheme.warmupRamp))
            SchemeType.CUSTOM -> {
                val kinds = scheme.custom
                val drop = kinds.indexOfLast { it == SetKind.BACKOFF }.takeIf { it >= 0 } ?: kinds.indexOfLast { it != SetKind.DROP }
                entry.copy(scheme = scheme.copy(custom = kinds.filterIndexed { i, _ -> i != drop }))
            }
            else -> entry.copy(targetSets = entry.targetSets - 1, scheme = scheme.fitTo(entry.targetSets - 1))
        }
    }

    private fun shiftReps(entry: PresetEntry): PresetEntry {
        val scheme = entry.scheme
        fun down(range: IntRange) = (range.first - 1).coerceAtLeast(1)..range.last.coerceAtLeast((range.first - 1).coerceAtLeast(1))
        return when (scheme.type) {
            SchemeType.TOP_BACKOFF -> entry.copy(
                scheme = scheme.copy(
                    topReps = down(scheme.topReps),
                    backoffReps = down(scheme.backoffReps),
                    topRir = (scheme.topRir.first + 1)..(scheme.topRir.last + 1),
                ),
            )
            SchemeType.REVERSE_PYRAMID -> entry.copy(
                scheme = scheme.copy(
                    topReps = down(scheme.topReps),
                    topRir = (scheme.topRir.first + 1)..(scheme.topRir.last + 1),
                ),
            )
            else -> entry.copy(targetReps = (entry.targetReps - 1).coerceAtLeast(1))
        }
    }
}

/** What one routine entry becomes for one workout: swapped for another lift, or lightened. */
data class EntryAdjust(val swap: Swap? = null, val lighten: Boolean = false) {
    /** The lift that stands in, with the reps and load it starts at (never the old lift's figures). */
    data class Swap(val exerciseId: Long, val exerciseName: String, val modifiers: String, val sets: Int, val reps: Int, val weightKg: Double?)

    val isEmpty: Boolean get() = swap == null && !lighten
}

/**
 * Changes to one workout begun from a routine, by routine entry id. The routine is never edited: the workout starts
 * from [applyTo] of each entry, and the same override read back later says what the routine's entries were for that
 * workout, so the end-of-workout "update the routine?" offer compares the workout with what it was meant to be
 * ([RiteSwap], [RoutineUpdate]) and stays quiet about these changes.
 */
class SessionOverride(
    val entries: Map<Long, EntryAdjust>,
    val deload: Boolean = false,
    val weeklyPrescription: WeeklyPrescription? = null,
    /** Only asked of a start: begin at full strength even in a deload week. Never stored with the workout. */
    val fullStrength: Boolean = false,
) {

    val isEmpty: Boolean get() = !deload && weeklyPrescription == null && entries.values.all { it.isEmpty }

    /** The share of the working load this workout keeps when it is a deload: its week's own, or the standard cut. */
    val deloadLoadPercent: Int get() = weeklyPrescription?.loadPercent ?: Deload.STANDARD_LOAD_PERCENT

    /** [entry] as the workout starts it. [repsCounted] says whether the lift (after any swap) is counted in reps. */
    fun applyTo(
        entry: PresetEntry,
        repsCounted: Boolean = true,
        assisted: Boolean = false,
        stepKg: Double = Progression.WEIGHT_STEP_KG,
        unit: LoadUnit = LoadUnit.KG,
        kit: LoadKit? = null,
    ): PresetEntry {
        var out = entry
        val adjust = entries[entry.id]
        adjust?.swap?.let {
            out = out.copy(
                exerciseId = it.exerciseId, exerciseName = it.exerciseName, modifiers = it.modifiers,
                targetSets = it.sets, targetReps = it.reps, targetWeightKg = it.weightKg, scheme = SetScheme(),
            )
        }
        weeklyPrescription?.let { prescription ->
            if (repsCounted && prescription.hasOverride) {
                val prescribed = prescription.targetSets
                val sets = prescribed ?: out.targetSets
                val repLow = prescription.repLow
                val repHigh = prescription.repHigh
                val scheme = when {
                    repLow == null -> out.scheme
                    out.scheme.type == SchemeType.STRAIGHT || out.scheme.type == SchemeType.DROPS -> out.scheme.copy(workingReps = repLow..repHigh!!)
                    out.scheme.type == SchemeType.TOP_BACKOFF -> out.scheme.copy(topReps = repLow..repHigh!!, backoffReps = repLow..repHigh)
                    out.scheme.type == SchemeType.REVERSE_PYRAMID -> out.scheme.copy(topReps = repLow..repHigh!!)
                    else -> SetScheme(warmupRamp = out.scheme.warmupRamp, workingReps = repLow..repHigh!!)
                // An absolute weekly target lays out exactly that many working sets; without one the routine's
                // own count keeps its saved fit.
                }.let { base -> if (prescribed == null) base.fitTo(sets) else base.fitToPrescription(sets) }
                out = out.copy(targetSets = sets, targetReps = repLow ?: out.targetReps, scheme = scheme)
            }
        }
        if (adjust?.lighten == true) out = Lighten.apply(out, repsCounted)
        return if (deload) Deload.apply(out, assisted, stepKg, unit, kit, deloadLoadPercent) else out
    }

    fun encode(): String = buildList {
        if (deload) add("D\t1")
        weeklyPrescription?.takeIf { it.isSet }?.let {
            add("P\t${it.week}\t${it.targetSets ?: ""}\t${it.repLow ?: ""}\t${it.repHigh ?: ""}\t${it.rir ?: ""}")
            // Its own line, so a reader that predates it skips the load and keeps the rest of the week.
            it.loadPercent?.let { percent -> add("L\t$percent") }
        }
        entries.filterValues { !it.isEmpty }.forEach { (id, a) ->
            val s = a.swap
            add(
                listOf(
                    id.toString(), if (a.lighten) "1" else "0",
                    s?.exerciseId?.toString().orEmpty(), s?.exerciseName?.clean().orEmpty(), s?.modifiers?.clean().orEmpty(),
                    s?.sets?.toString().orEmpty(), s?.reps?.toString().orEmpty(), s?.weightKg?.toString().orEmpty(),
                ).joinToString("\t"),
            )
        }
    }.joinToString("\n")

    private fun String.clean() = replace('\t', ' ').replace('\n', ' ')

    companion object {
        val NONE = SessionOverride(emptyMap())

        /** Anything unreadable reads as no override. */
        fun decode(text: String?): SessionOverride {
            if (text.isNullOrBlank()) return NONE
            var deload = false
            var prescription: WeeklyPrescription? = null
            var loadPercent: Int? = null
            val map = text.lines().mapNotNull { line ->
                val f = line.split('\t')
                if (f.size == 2 && f[0] == "D" && f[1] == "1") {
                    deload = true
                    return@mapNotNull null
                }
                if (f.size == 2 && f[0] == "L") {
                    loadPercent = f[1].toIntOrNull()
                    return@mapNotNull null
                }
                if (f.size == 6 && f[0] == "P") {
                    prescription = runCatching {
                        WeeklyPrescription(
                            f[1].toInt(),
                            f[2].toIntOrNull(),
                            f[3].toIntOrNull(),
                            f[4].toIntOrNull(),
                            f[5].toIntOrNull(),
                        )
                    }.getOrNull()
                    return@mapNotNull null
                }
                if (f.size < 8) return@mapNotNull null
                val id = f[0].toLongOrNull() ?: return@mapNotNull null
                val swap = f[2].toLongOrNull()?.let { exerciseId ->
                    EntryAdjust.Swap(
                        exerciseId, f[3], f[4], f[5].toIntOrNull() ?: return@mapNotNull null,
                        f[6].toIntOrNull() ?: return@mapNotNull null, f[7].toDoubleOrNull(),
                    )
                }
                id to EntryAdjust(swap, f[1] == "1")
            }.toMap()
            // An unreadable or out-of-range load falls back to the standard deload rather than losing the week.
            val withLoad = prescription?.let { week -> runCatching { week.copy(loadPercent = loadPercent) }.getOrDefault(week) }
            return SessionOverride(map, deload, withLoad)
        }
    }
}
