package com.ironvellum.app.domain

import androidx.annotation.StringRes
import com.ironvellum.app.R
import com.ironvellum.app.data.Words

/**
 * Lifting groups first, then the activity groups the seeded sports use.
 * Activity work has no single muscle group, so it gets its own bucket rather
 * than being mislabelled as PULL or LEGS.
 */
enum class MuscleGroup(@StringRes private val labelRes: Int) {
    PULL(R.string.musclegroup_pull),
    PUSH(R.string.musclegroup_push),
    LEGS(R.string.musclegroup_legs),
    CORE(R.string.musclegroup_core),
    CARDIO(R.string.musclegroup_cardio),
    SPORT(R.string.musclegroup_sport),
    CLIMBING(R.string.musclegroup_climbing),
    WATER(R.string.musclegroup_water),
    MOBILITY(R.string.musclegroup_mobility),
    ;

    /** The group's name as a chip or caption reads it, in sentence case. */
    val displayName: String get() = Words.text(UiText.res(labelRes))
}

/**
 * How a movement is measured. REPS is the lifting/calisthenics case.
 *
 * HOLD is a static hold — an L-sit, a plank, a front lever. Its figure is
 * SECONDS and lives in [SessionSet.durationSec], never in `reps`. Before it
 * existed, holds were catalogued as REPS and a 60-second hold was typed into
 * the reps box, so every rep-counting consumer in the app — XP, strength
 * score, personal records, rep-count titles, progressive overload, volume —
 * read it as sixty repetitions.
 *
 * HOLD is strength work, not an activity: code that separates lifting from
 * cardio must treat it with REPS, not with DURATION.
 */
enum class ExerciseMetric { REPS, HOLD, DURATION, DISTANCE_TIME, ATTEMPTS_GRADE }

/** True for the metrics that are strength training rather than activity. */
val ExerciseMetric.isStrength: Boolean
    get() = this == ExerciseMetric.REPS || this == ExerciseMetric.HOLD

data class Exercise(
    val id: Long = 0,
    val name: String,
    val muscleGroup: MuscleGroup,
    val isWeighted: Boolean,
    val metric: ExerciseMetric = ExerciseMetric.REPS,
    /** "" for lifting; otherwise e.g. "Cardio", "Sport", "Climbing", "Water", "Mobility". */
    val category: String = "",
    /** True for a movement the lifter made themselves; see [CustomExercises]. */
    val custom: Boolean = false,
    /** What a custom movement needs; empty for the catalogue (its gear lives in [GearRequirements]). */
    val needs: Set<CustomNeed> = emptySet(),
    /** A custom movement's own muscle shares, MAIN 1.0 and ASSIST 0.5; empty for the catalogue. */
    val shares: Map<Muscle, Double> = emptyMap(),
)

data class PresetEntry(
    val id: Long = 0,
    val exerciseId: Long,
    val exerciseName: String = "",
    val targetSets: Int,
    val targetReps: Int,
    val targetWeightKg: Double? = null,
    val modifiers: String = "",
    val position: Int = 0,
    /** Shared with the adjacent entries done as one superset; null when not in one. */
    val supersetGroup: Int? = null,
    /** How the lift's sets are laid out; Straight, the default, is the entry's own sets x reps. */
    val scheme: SetScheme = SetScheme(),
    /** A warm-up exercise: ticked in the trial's warm-up step, never worked, scored or counted. */
    val warmup: Boolean = false,
)

/** ISO weekdays encoded as one bit per day, so a routine's schedule is one scalar in Room. */
object ScheduleDays {
    fun encode(days: Collection<Int>): Int = days.fold(0) { mask, day ->
        require(day in 1..7) { "Invalid schedule day: $day" }
        mask or (1 shl (day - 1))
    }

    fun decode(mask: Int, legacy: Int? = null): Set<Int> {
        val days = (1..7).filterTo(mutableSetOf()) { day -> mask and (1 shl (day - 1)) != 0 }
        if (days.isEmpty() && legacy in 1..7) legacy?.let(days::add)
        return days
    }
}

data class TrainingProgram(
    val id: Long,
    val name: String,
    val active: Boolean,
    val presetCount: Int,
    val mesocycle: Mesocycle? = null,
    val weeklyPrescriptions: List<WeeklyPrescription> = emptyList(),
)

data class WorkoutPreset(
    val id: Long = 0,
    val name: String,
    val note: String = "",
    val entries: List<PresetEntry> = emptyList(),
    /** Earliest ISO weekday; kept for old callers and generated one-day plans. */
    val scheduledDay: Int? = null,
    /** ISO weekdays (1 = Monday .. 7 = Sunday); empty means unscheduled. */
    val scheduledDays: Set<Int> = setOfNotNull(scheduledDay),
    val preparation: Map<PreparationKind, PreparationChoice> = emptyMap(),
    val importKey: String? = null,
    val programId: Long = 1,
) {
    val weekdays: Set<Int> get() = if (scheduledDays.size == 1 && scheduledDay != null) {
        setOf(scheduledDay)
    } else {
        ScheduleDays.decode(ScheduleDays.encode(scheduledDays), scheduledDay)
    }

    /** The entries that are worked: what counts as the rite's exercises and sets, and all a trial logs. */
    val working: List<PresetEntry> get() = entries.filterNot { it.warmup }

    /** The warm-up exercises, in rite order. */
    val warmups: List<PresetEntry> get() = entries.filter { it.warmup }
}

data class SessionSet(
    val id: Long = 0,
    val exerciseId: Long,
    val exerciseName: String = "",
    val exercisePosition: Int = 0,
    val setIndex: Int,
    /** 0 for a HOLD set: its figure is seconds, in [durationSec]. */
    val reps: Int,
    val weightKg: Double? = null,
    val modifiers: String = "",
    val done: Boolean = false,
    /** Seconds held for HOLD; elapsed time for activities; null for REPS. */
    val durationSec: Int? = null,
    val distanceM: Double? = null,
    val grade: String? = null,
    /** Working unless marked as a warm-up or another set kind. */
    val kind: SetKind = SetKind.WORKING,
    /** Shared by the sets of adjacent blocks done as one superset; null when not in one. */
    val supersetGroup: Int? = null,
    /** How hard the set was, RPE 5 to 10 ([Effort]); null when never rated. */
    val rpe: Int? = null,
    /** A recorded warm-up checkoff; separate from [done], which counts working sets. */
    val warmupDone: Boolean = false,
    val targetRepLow: Int? = null,
    val targetRepHigh: Int? = null,
    val targetRir: Int? = null,
) {
    /** A warm-up: the one kind that never counts. */
    val warmup: Boolean get() = kind == SetKind.WARMUP

    /** Still waiting in the working-set queue. Warm-up checkoffs are independent. */
    val isPending: Boolean get() = !done && !warmup
}

/**
 * One block of a trial: the sets the lifter does of one rite entry, in one place of the order. A rite may name a movement
 * twice (two push-up entries, each with its own sets, load and modifiers), so the movement alone is not a block's
 * identity. The pair is: a position alone fails for archives written before positions were exported, which restore every
 * set at 0, and the movement alone merges the two entries.
 */
data class BlockKey(val position: Int, val exerciseId: Long)

val SessionSet.blockKey: BlockKey get() = BlockKey(exercisePosition, exerciseId)

/** The sets of [all] in the same block as this one. */
fun SessionSet.blockIn(all: List<SessionSet>): List<SessionSet> = all.filter { it.blockKey == blockKey }

/** This set's number among its block's working sets in [all]: warm-ups are not counted, as in the amend editor. */
fun SessionSet.workingNumber(all: List<SessionSet>): Int =
    all.count { it.blockKey == blockKey && !it.warmup && it.setIndex <= setIndex }

data class WorkoutSession(
    val id: Long = 0,
    val presetId: Long? = null,
    val label: String,
    val startedAtMs: Long,
    val completedAtMs: Long? = null,
    /** User-set elapsed duration for a completed workout logged after the fact; null keeps timestamp duration. */
    val durationOverrideSec: Int? = null,
    /** This workout was a manual or scheduled week deload. */
    val deload: Boolean = false,

    val xpAwarded: Int = 0,
    val strengthScore: Int = 0,
    /** User-authored title; syncs. "" when unset. */
    val title: String = "",
    /** PUBLIC note, visible in the feed; syncs. "" when unset. */
    val note: String = "",
    /** Device-only note, never leaves the app. "" when unset. */
    val privateNote: String = "",
    /** Merged in from a Strong/Hevy CSV import; excluded from the feed push. */
    val imported: Boolean = false,
    /** Who may see this workout in the cloud; the stricter of this and the profile visibility wins. */
    val audience: SessionAudience = SessionAudience.PROFILE,
    /** When the sealed trial was last amended; null when it never was. */
    val editedAtMs: Long? = null,
    /** What the trial paid when sealed; recorded by its first amendment, device-only. */
    val sealedXp: Int? = null,
    /** Per-exercise notes, carried only by the archive; the live screen reads them from Room. */
    val exerciseNotes: List<ExerciseNote> = emptyList(),
)


/** Canonical elapsed workout time; null until a live workout is complete. */
fun WorkoutSession.elapsedSeconds(): Int? {
    durationOverrideSec?.takeIf { it > 0 }?.let { return it }
    val completed = completedAtMs ?: return null
    return ((completed - startedAtMs).coerceAtLeast(0L) / 1000L).coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
}
/** What was written about one exercise in one trial; matched to the exercise by name on import. */
data class ExerciseNote(val exerciseName: String, val note: String)

/** A per-exercise note is a line or two; this is far past that and bounds what an archive can inject. */
const val EXERCISE_NOTE_MAX = 500

/**
 * Per-workout cloud audience. [wire] is the `sessions.audience` value in both
 * Room and Supabase (check in 'profile','friends','private').
 */
enum class SessionAudience(val wire: String) {
    PROFILE("profile"),
    FRIENDS("friends"),
    PRIVATE("private"),
    ;

    companion object {
        // Never a throw: an archive or row written by a newer build must still
        // load. Missing means PROFILE, which is what every workout meant before
        // the column existed. An UNKNOWN value fails closed to PRIVATE: a newer
        // build's stricter audience read as PROFILE would be re-pushed wider
        // than the lifter chose.
        fun fromWire(value: String?): SessionAudience =
            if (value == null) PROFILE else entries.firstOrNull { it.wire == value } ?: PRIVATE
    }
}

data class StatEntry(
    val id: Long = 0,
    val takenAtMs: Long,
    val weightKg: Double,
    val heightCm: Double,
    val bodyFatPct: Double? = null,
)

data class PlayerProfile(
    val name: String = "Ironbound",
    val totalXp: Long = 0,
    val currentTitleId: String? = null,
    val trainingMode: TrainingMode = TrainingMode.STRENGTH,
)

data class SkillPractice(
    val skillName: String,
    val practicedAtMs: Long,
    val claimed: Boolean = false,
    /** Seconds held, reps completed, or metres travelled. */
    val value: Int = 0,
    val weightKg: Double? = null,
    /**
     * A claim row the lifter did not make: a prerequisite of a harder claim, marked passed and paid its claim XP
     * ([claimed] is true too, so it stands as mastered for unlocking). A real claim of it clears the flag.
     */
    val passed: Boolean = false,
)

data class SkillClaimResult(
    val skill: Skills.SkillDef,
    val xpAwarded: Int,
    val levelBefore: Int,
    val levelAfter: Int,
    val totalXp: Long,
    val newTitles: List<TitleDef>,
    val unlockedNext: List<Skills.SkillDef>,
    /** The prerequisites this claim marked passed, each paid its claim XP inside [xpAwarded]. */
    val passed: List<Skills.SkillDef> = emptyList(),
)

data class UnlockedTitle(
    val titleId: String,
    val unlockedAtMs: Long,
)

/** Room projection: a done, loaded set of a completed session, by movement name - all the strength profile reads. */
data class LiftSetRow(
    val exerciseName: String,
    val weightKg: Double,
    val reps: Int,
    val modifiers: String,
)

/** Room projection: one logged set of one exercise with its session timestamp. */
data class ExerciseSetRow(
    val sessionId: Long,
    val atMs: Long,
    val setIndex: Int,
    val reps: Int,
    val weightKg: Double?,
    val modifiers: String,
    val done: Boolean,
    /** Seconds held; null unless the movement is [ExerciseMetric.HOLD]. */
    val durationSec: Int? = null,
    /** The set's [SetKind] by enum name, as stored; a top set is the one a lift's records and chart follow. */
    val kind: String = "WORKING",
    val deload: Boolean = false,
)

/** One session's contribution to an exercise's record. */
data class ExerciseSessionPoint(
    val atMs: Long,
    val bestSetScore: Double,
    val totalReps: Int,
    val sessionId: Long,
    /** The figure the page's chart plots: the top set's estimated 1RM, or [bestSetScore] when the movement has no loaded sets. */
    val peakValue: Double = bestSetScore,
)

/**
 * One logged set, ready for the history list. For a [ExerciseMetric.HOLD]
 * movement [reps] carries SECONDS — the figure the lifter entered — and the
 * screen labels it as such.
 */
data class ExerciseSetEntry(
    val sessionId: Long,
    val atMs: Long,
    val setIndex: Int,
    val reps: Int,
    val weightKg: Double?,
    val modifiers: String,
    val done: Boolean,
    val score: Double,
    val deload: Boolean = false,
    val kind: SetKind = SetKind.WORKING,
    /** Epley estimate of the marked load; null for a hold, or an unloaded set; reps past [ProgramRules.MAX_E1RM_REPS] count as 12. */
    val e1rmKg: Double? = null,
)

data class ExerciseHistory(
    val exercise: Exercise,
    val sessions: Int,
    val completedSets: Int,
    val totalReps: Int,
    /** Kilos lifted across completed sets; null when a set's load is unknown (no added weight and no weigh-in). */
    val totalVolumeKg: Double?,
    val heaviestWeightKg: Double?,
    val heaviestReps: Int,
    val heaviestAtMs: Long?,
    val bestSetReps: Int,
    /** Added weight on the best set — bodyweight only when null, NOT a resolved load. */
    val bestSetLoadKg: Double?,
    val bestSetAtMs: Long?,
    val bestScore: Double,
    val bestScoreAtMs: Long?,
    val firstLoggedAtMs: Long?,
    val lastLoggedAtMs: Long?,
    val daysSinceLast: Long?,
    val series: List<ExerciseSessionPoint>,
    val entries: List<ExerciseSetEntry>,
    /** Every [Variation.key] the movement was logged in: the plain one first, then the latest used. */
    val variations: List<String> = emptyList(),
    /** The [Variation.key] this history is of; "" for the plain movement. Everything above is of this variation alone. */
    val variation: String = "",
    /**
     * The set the page names as the peak: the best done set among those that count (a top set alone when the trial had one),
     * by estimated 1RM, or by score for a movement with no loaded sets. Null when none qualifies.
     */
    val peak: ExerciseSetEntry? = null,
    /** True when [peak] and the chart are judged by estimated 1RM, the measure the Stats records board uses. */
    val peakIsE1rm: Boolean = false,
) {
    val isEmpty: Boolean get() = entries.isEmpty()
}

object ExerciseHistoryCalculator {

    /**
     * Pure summary over one exercise's logged sets; bodyweight scores body-scaled load.
     *
     * The summary is of ONE [Variation] of the movement, so an assisted pull-up and a pull-up never share a
     * best, a chart or a total: [variation] when the rows hold it, else the plain movement, else the latest used.
     *
     * [bodyweightAt], when given, is the lifter's weight at a moment (0 when unknown) and sets each set's body weight;
     * [bodyweightTimeForSession] optionally selects the start time for named assisted machines without changing display dates.
     * otherwise [bodyweightKg] stands for every set. A bodyweight lift's estimated 1RM counts the body ([BodyShare]).
     */
    fun build(
        exercise: Exercise,
        allRows: List<ExerciseSetRow>,
        bodyweightKg: Double?,
        nowMs: Long = System.currentTimeMillis(),
        variation: String? = null,
        bodyweightAt: ((Long) -> Double)? = null,
        bodyweightTimeForSession: ((Long) -> Long)? = null,
        /** The lifter's, whose strength standards score each set. */
        sex: Sex = Sex.MALE,
    ): ExerciseHistory {
        val variations = allRows.groupBy { Variation.key(it.modifiers) }.entries
            .sortedWith(compareByDescending<Map.Entry<String, List<ExerciseSetRow>>> { it.key.isEmpty() }.thenByDescending { e -> e.value.maxOf { it.atMs } })
            .map { it.key }
        val shown = variation?.takeIf { it in variations } ?: variations.firstOrNull() ?: ""
        val rows = allRows.filter { Variation.key(it.modifiers) == shown }
        if (rows.isEmpty()) {
            return ExerciseHistory(
                exercise = exercise,
                sessions = 0,
                completedSets = 0,
                totalReps = 0,
                totalVolumeKg = null,
                heaviestWeightKg = null,
                heaviestReps = 0,
                heaviestAtMs = null,
                bestSetReps = 0,
                bestSetLoadKg = null,
                bestSetAtMs = null,
                bestScore = 0.0,
                bestScoreAtMs = null,
                firstLoggedAtMs = null,
                lastLoggedAtMs = null,
                daysSinceLast = null,
                series = emptyList(),
                entries = emptyList(),
                variations = variations,
                variation = shown,
            )
        }

        // A hold's figure is seconds. It is carried in `reps` from here on
        // because that is the column every list row and chart already reads —
        // but it is SCORED as rep-equivalents, never as repetitions, and the
        // screens label it "s".
        val isHold = exercise.metric == ExerciseMetric.HOLD
        fun figureOf(r: ExerciseSetRow): Int = if (isHold) (r.durationSec ?: r.reps) else r.reps

        // Loaded rep work is judged by estimated 1RM, the same measure as the Stats records board: a rep-volume score
        // ranks a 90 x 7 back-off above a 100 x 4 top set and sends the chart down the day a heavier top set lands.
        val assisted = BodyShare.isAssisted(exercise.name)
        val external = !assisted && !BodyShare.addsToBody(exercise)
        fun invalidExternalLoad(weightKg: Double?): Boolean = external && weightKg != null && weightKg < 0.0
        fun bodyAt(atMs: Long, sessionId: Long): Double? =
            bodyweightAt?.invoke(if (assisted) bodyweightTimeForSession?.invoke(sessionId) ?: atMs else atMs)
                ?.takeIf { it > 0.0 } ?: bodyweightKg?.takeIf { it > 0.0 }
        fun e1rmOf(r: ExerciseSetRow): Double? {
            if (r.reps < 1) return null
            if (assisted) return BodyShare.assistedE1rmKg(r.weightKg, bodyAt(r.atMs, r.sessionId), r.reps)
            val kg = r.weightKg ?: return null
            if (kg <= 0.0) return null
            return BodyShare.e1rmAddedKg(kg, r.reps, BodyShare.of(exercise, r.modifiers), bodyAt(r.atMs, r.sessionId))
        }
        val byE1rm = !isHold && exercise.metric.isStrength &&
            rows.any { it.done && if (assisted) e1rmOf(it) != null else (it.weightKg ?: 0.0) > 0.0 }
        val entries = rows.map { r ->
            val figure = figureOf(r)
            ExerciseSetEntry(
                sessionId = r.sessionId,
                atMs = r.atMs,
                setIndex = r.setIndex,
                reps = figure,
                weightKg = r.weightKg,
                modifiers = r.modifiers,
                done = r.done,
                deload = r.deload,
                kind = SetKind.fromName(r.kind),
                e1rmKg = if (byE1rm) e1rmOf(r) else null,
                // Same suppression as hold tonnage below: an activity metric's
                // figure is an attempt count or a distance, and the set score would
                // invent a bodyweight-rep number from it. 0.0 is the value the
                // calculator already uses for "no honest strength score".
                score = when {
                    invalidExternalLoad(r.weightKg) -> 0.0
                    isHold || exercise.metric.isStrength -> SetRecords.score(
                        exercise, exercise.name, figure, r.weightKg,
                        if (assisted) bodyAt(r.atMs, r.sessionId) ?: 0.0 else bodyweightKg ?: 0.0, isHold, sex, r.modifiers,
                    )
                    else -> 0.0
                },
            )
        }

        fun knownLoad(e: ExerciseSetEntry): Double? = if (assisted) {
            BodyShare.assistedLoadKg(e.weightKg, bodyAt(e.atMs, e.sessionId))
        } else if (invalidExternalLoad(e.weightKg)) null else e.weightKg ?: bodyweightKg
        fun loadOf(e: ExerciseSetEntry): Double = knownLoad(e) ?: 0.0
        val done = entries.filter { it.done }
        // Records and the chart follow a trial's top set alone when it had one: its back-offs are lighter by design.
        val counted = done.groupBy { it.sessionId }.values.flatMap { sets ->
            PeakSets.topOnlyOrElse(sets, { it.kind == SetKind.TOP }) { sets }
        }
        val knownCounted = counted.filter { !it.deload && !invalidExternalLoad(it.weightKg) && (!assisted || knownLoad(it) != null) }
        val heaviest = knownCounted.maxByOrNull { loadOf(it) * 1000 + it.reps }
        val bestSet = knownCounted.maxByOrNull { it.reps * loadOf(it) }
        val bestScored = knownCounted.maxByOrNull { it.score }
        // loadOf resolves to 0.0 when there is no weigh-in; a bodyweight set then
        // carries a load we do not know, and summing it claims "0 kg" — a confident
        // lie. Volume is only reported when every completed set has a known load.
        val unknownLoad = done.any { knownLoad(it) == null }

        // The sets that may name a peak, per trial: done working sets, a top set alone when the trial had one.
        fun counting(sets: List<ExerciseSetEntry>): List<ExerciseSetEntry> {
            val worked = sets.filter { it.done && it.kind != SetKind.WARMUP }
            return PeakSets.topOnlyOrElse(worked, { it.kind == SetKind.TOP }) { worked }
        }
        fun peakValue(e: ExerciseSetEntry): Double = if (byE1rm) e.e1rmKg ?: 0.0 else e.score
        val peakSets = entries.groupBy { it.sessionId }.values.flatMap { counting(it) }
        val peak = peakSets.filter { !it.deload && peakValue(it) > 0.0 }.maxByOrNull { peakValue(it) }

        val series = entries
            .groupBy { it.sessionId }
            .mapNotNull { (sessionId, sets) ->
                val countingSets = counting(sets)
                if (assisted && countingSets.none { knownLoad(it) != null }) return@mapNotNull null
                if (countingSets.isNotEmpty() && countingSets.all { invalidExternalLoad(it.weightKg) }) return@mapNotNull null
                ExerciseSessionPoint(
                    atMs = sets.minOf { it.atMs },
                    sessionId = sessionId,
                    bestSetScore = sets.filter { it.kind == SetKind.TOP && it.done }.ifEmpty { sets }.maxOf { it.score },
                    totalReps = sets.filter { it.done }.sumOf { it.reps },
                    peakValue = countingSets.maxOfOrNull { peakValue(it) } ?: 0.0,
                )
            }
            .sortedBy { it.atMs }

        val first = entries.minOf { it.atMs }
        val last = entries.maxOf { it.atMs }
        return ExerciseHistory(
            exercise = exercise,
            sessions = entries.groupBy { it.sessionId }.size,
            completedSets = done.size,
            totalReps = done.sumOf { it.reps },
            // reps x load is rep-volume. Seconds x kilos is not a tonnage,
            // so a hold reports none rather than a fabricated figure.
            totalVolumeKg = when {
                isHold -> 0.0
                unknownLoad -> null
                else -> done.sumOf { it.reps * loadOf(it) }
            },
            heaviestWeightKg = heaviest?.weightKg,
            heaviestReps = heaviest?.reps ?: 0,
            heaviestAtMs = heaviest?.atMs,
            bestSetReps = bestSet?.reps ?: 0,
            // The set's added weight, not loadOf's bodyweight fallback — the
            // grid decides how to label a bodyweight-only set.
            bestSetLoadKg = bestSet?.weightKg,
            bestSetAtMs = bestSet?.atMs,
            bestScore = bestScored?.score ?: 0.0,
            bestScoreAtMs = bestScored?.atMs,
            firstLoggedAtMs = first,
            lastLoggedAtMs = last,
            daysSinceLast = (nowMs - last) / 86_400_000L,
            series = series,
            entries = entries,
            variations = variations,
            variation = shown,
            peak = peak,
            peakIsE1rm = byE1rm,
        )
    }
}

data class HealthDay(
    val date: java.time.LocalDate,
    val steps: Int = 0,
    val distanceKm: Double = 0.0,
    val activeKcal: Int = 0,
    val sleepMinutes: Int = 0,
    val restingHr: Int? = null,
)
