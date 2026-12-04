package com.ironvellum.app.domain

import kotlin.math.roundToInt

import com.ironvellum.app.R
import com.ironvellum.app.data.Words

/**
 * Clock arithmetic for a workout: the live elapsed figure on the session
 * screen, and the estimate shown before and during it. A set costs the
 * lifter's own measured pace once he has one ([pace]); until then it costs
 * [ProgramRules.setSeconds] - the figure the generator budgets with - so a
 * card, the Today panel and the running session never disagree about what a
 * set costs.
 */
object SessionClock {

    data class Prescription(val reps: Int, val durationSec: Int?, val distanceM: Double?, val weightKg: Double?)

    /** Convert the editor's minutes and kilometres to the units stored on a live set. */
    fun prescription(metric: ExerciseMetric?, target: Int, weightKg: Double?, weighted: Boolean = false): Prescription = when (metric) {
        ExerciseMetric.HOLD -> Prescription(0, target, null, weightKg)
        ExerciseMetric.DURATION -> Prescription(0, target * 60, null, weightKg.takeIf { weighted })
        ExerciseMetric.DISTANCE_TIME -> Prescription(0, null, weightKg?.times(1000.0), null)
        else -> Prescription(target, null, null, weightKg)
    }

    /**
     * The focus rest and timing are judged at. The lifter's own training mode
     * decides when there is one: STRENGTH rests on the strength column,
     * HYPERTROPHY on the muscle column, whatever the generator was last
     * asked for (a hypertrophy lifter whose last program was a strength one
     * still rests like a hypertrophy lifter). Only without a mode does the
     * focus the lifter last told the generator decide, else MUSCLE
     * ([RestRules.window] reads GENERAL and SKILL).
     */
    fun focusFor(saved: TrainingFocus?, mode: TrainingMode?): TrainingFocus = when (mode) {
        TrainingMode.STRENGTH -> TrainingFocus.STRENGTH
        TrainingMode.HYPERTROPHY -> TrainingFocus.MUSCLE
        null -> saved ?: TrainingFocus.MUSCLE
    }

    /** Most recent usable sessions a pace is read from: it tracks the lifter as he gets faster. */
    const val PACE_WINDOW = 5

    /**
     * A session counts towards a routine's own pace only when its done exercises
     * cover this share of the routine's current exercises (2/3, as a fraction so
     * the comparison stays in integers): a rebuilt routine keeps its id, and the
     * sessions of what it used to be say nothing about what it is now.
     */
    private const val COVER_NUM = 2
    private const val COVER_DEN = 3

    /** Fewer usable sessions than this and the pace falls back a level. */
    const val PACE_MIN_SESSIONS = 2

    /**
     * Plausible seconds per done set. Below, sets were ticked off after the
     * fact; above, the session was left open (overnight, forgotten).
     */
    val PLAUSIBLE_SET_SECONDS = 60..600

    /**
     * One completed session's exact seconds per done set, or null for live,
     * imported, activity-bearing, empty or implausible sessions.
     */
    fun sessionPace(
        session: WorkoutSession,
        sets: List<SessionSet>,
        metricOf: (SessionSet) -> ExerciseMetric? = { null },
    ): Int? {
        val seconds = session.elapsedSeconds() ?: return null
        if (session.imported || sets.any { set -> metricOf(set)?.isStrength == false }) return null
        val done = sets.count { it.done }
        if (done == 0) return null
        val perSet = seconds / done
        return perSet.takeIf { it in PLAUSIBLE_SET_SECONDS }
    }

    /**
     * Median seconds per set over the newest [PACE_WINDOW] usable sessions, or
     * null below [PACE_MIN_SESSIONS]. The median, so one slow day (a long
     * chat between sets) does not drag every estimate.
     */
    fun medianPace(
        history: List<Pair<WorkoutSession, List<SessionSet>>>,
        metricOf: (SessionSet) -> ExerciseMetric? = { null },
    ): Int? {
        val paces = history
            .sortedByDescending { it.first.startedAtMs }
            .mapNotNull { (session, sets) -> sessionPace(session, sets, metricOf) }
            .take(PACE_WINDOW)
        if (paces.size < PACE_MIN_SESSIONS) return null
        val sorted = paces.sorted()
        val mid = sorted.size / 2
        return if (sorted.size % 2 == 1) sorted[mid] else (sorted[mid - 1] + sorted[mid]) / 2
    }

    /** Whether [sets] did at least 2/3 of the exercises in [exerciseIds] (by exercise id). */
    private fun covers(sets: List<SessionSet>, exerciseIds: Set<Long>): Boolean {
        if (exerciseIds.isEmpty()) return false
        val done = sets.filter { it.done }.mapTo(HashSet()) { it.exerciseId }
        return exerciseIds.count { it in done } * COVER_DEN >= exerciseIds.size * COVER_NUM
    }

    /**
     * The lifter's measured pace: overall, and the sessions of each routine so
     * a routine's own pace can be read against what it holds now.
     */
    data class Pace(
        val overall: Int? = null,
        val byPreset: Map<Long, List<Pair<WorkoutSession, List<SessionSet>>>> = emptyMap(),
    ) {
        /**
         * Seconds per set for a session of [presetId], a routine that now holds
         * [exerciseIds]: the median of its own sessions that cover at least 2/3 of
         * those exercises, when [PACE_MIN_SESSIONS] or more do; else the lifter's
         * overall pace; else null (the caller's rule-based figure). Every caller
         * reads it through here, so the plan line, Today, Train, the widget and
         * the live trial agree.
         */
        fun secondsPerSet(presetId: Long?, exerciseIds: Set<Long>): Int? {
            val own = presetId?.let { byPreset[it] }
                ?.filter { covers(it.second, exerciseIds) }
                ?.let { medianPace(it) }
            return own ?: overall
        }

        /** [secondsPerSet] for a routine as it stands now (warm-ups are not part of it). */
        fun secondsPerSet(preset: WorkoutPreset?): Int? =
            secondsPerSet(preset?.id, preset?.working.orEmpty().mapTo(HashSet()) { it.exerciseId })
    }

    fun pace(
        history: List<Pair<WorkoutSession, List<SessionSet>>>,
        metricOf: (SessionSet) -> ExerciseMetric? = { null },
    ): Pace {
        val strengthOnly = history.filterNot { (_, sets) -> sets.any { metricOf(it)?.isStrength == false } }
        return Pace(
            overall = medianPace(strengthOnly, metricOf),
            byPreset = strengthOnly
                .filter { it.first.presetId != null }
                .groupBy { it.first.presetId!! },
        )
    }

    /**
     * Clock time one session set costs. With a measured [paceSeconds] a
     * counted set costs exactly that. A hold costs its own seconds plus the
     * rest after it - the lifter's rest (his pace less [ProgramRules.SET_WORK_SECONDS])
     * when measured, the prescribed rest otherwise. A timed activity (a run, a
     * row) costs its logged duration plus that same rest: a 45-minute run is
     * not one pace set. A prescribed rest is the READY end of the movement's
     * [RestRules] window, as [ProgramRules.sessionSeconds] prices it.
     */
    fun setSeconds(set: SessionSet, metric: ExerciseMetric?, focus: TrainingFocus, paceSeconds: Int? = null, restPreferences: RestRules.Preferences = RestRules.EMPTY_PREFERENCES, topRestSeconds: Int? = null): Int {
        val timedActivity = (metric == ExerciseMetric.DURATION || metric == ExerciseMetric.DISTANCE_TIME) &&
            (set.durationSec ?: 0) > 0
        val hold = MovementDifficulty.isHoldSet(metric, set.exerciseName, set.modifiers)
        val weighted = set.weightKg != null
        if (!hold && !timedActivity && paceSeconds != null) return paceSeconds
        val rest = paceSeconds?.let { (it - ProgramRules.SET_WORK_SECONDS).coerceAtLeast(0) }
            ?: topRestSeconds ?: RestRules.resolved(set.exerciseName, focus, metric, weighted, restPreferences).ready
        if (!hold && !timedActivity) {
            val sides = if (MuscleMap.profile(set.exerciseName)?.unilateral == true) 2 else 1
            return rest + sides * ProgramRules.SET_WORK_SECONDS
        }
        return rest + (set.durationSec ?: set.reps).coerceAtLeast(0)
    }

    /** Estimated clock time of every set in the session, done or not. */
    fun totalSeconds(
        sets: List<SessionSet>,
        metricOf: (Long) -> ExerciseMetric?,
        focus: TrainingFocus,
        paceSeconds: Int? = null,
    ): Int = sets.sumOf { setSeconds(it, metricOf(it.exerciseId), focus, paceSeconds) }

    /** Estimated clock time still ahead: only the sets not yet done (a warm-up is never waiting). */
    fun remainingSeconds(
        sets: List<SessionSet>,
        metricOf: (Long) -> ExerciseMetric?,
        focus: TrainingFocus,
        paceSeconds: Int? = null,
        restPreferences: (String) -> RestRules.Preferences = { RestRules.EMPTY_PREFERENCES },
        topRest: (BlockKey) -> Int = { SchemePlan.restAfterTop(null) },
    ): Int = sets.filter { it.isPending }.sumOf {
        setSeconds(it, metricOf(it.exerciseId), focus, paceSeconds, restPreferences(it.exerciseName), if (it.kind == SetKind.TOP) topRest(it.blockKey) else null)
    }

    /** Whole minutes, rounded up: a set still ahead never reads as zero. */
    fun minutes(seconds: Int): Int = (seconds.coerceAtLeast(0) + 59) / 60

    /** "EST 58 MIN · ~31 LEFT"; the tail drops once nothing is left. */
    fun estimateLine(totalSeconds: Int, remainingSeconds: Int): String = Words.text(
        if (remainingSeconds <= 0) UiText.res(R.string.session_estimate, minutes(totalSeconds))
        else UiText.res(R.string.session_estimate_left, minutes(totalSeconds), minutes(remainingSeconds)),
    )

    /** Estimated clock seconds of a preset's entries before it starts; [planLine] and the home-screen widget read it. */
    fun planSeconds(
        entries: List<PlannedEntry>,
        focus: TrainingFocus,
        paceSeconds: Int? = null,
        restPreferences: (String) -> RestRules.Preferences = { RestRules.EMPTY_PREFERENCES },
        metricOf: (PlannedEntry) -> ExerciseMetric? = { null },
    ): Int = entries.sumOf { entry ->
        val metric = metricOf(entry)
        val figures = prescription(metric, entry.reps, entry.targetWeightKg)
        val set = SessionSet(
            exerciseId = 0,
            exerciseName = entry.exerciseName,
            setIndex = 0,
            reps = figures.reps,
            durationSec = figures.durationSec,
            distanceM = figures.distanceM,
            weightKg = figures.weightKg,
            modifiers = entry.modifiers,
        )
        entry.sets * setSeconds(set, metric, focus, paceSeconds, restPreferences(entry.exerciseName))
    }

    /**
     * "5 EXERCISES · 20 SETS · ~55 MIN" for a preset before it starts; [paceSeconds] as in [setSeconds].
     * Each entry is priced by [setSeconds], so a hold entry (its seconds kept in
     * [PlannedEntry.reps]) costs its seconds plus rest, not a pace set.
     * [metricOf] names an entry's catalogue metric; unknown falls back to the name rule.
     */
    fun planLine(
        entries: List<PlannedEntry>,
        focus: TrainingFocus,
        paceSeconds: Int? = null,
        restPreferences: (String) -> RestRules.Preferences = { RestRules.EMPTY_PREFERENCES },
        metricOf: (PlannedEntry) -> ExerciseMetric? = { null },
    ): String {
        val sets = entries.sumOf { it.sets }
        val seconds = planSeconds(entries, focus, paceSeconds, restPreferences, metricOf)
        return Words.text(
            UiText.res(
                R.string.session_plan_line,
                UiText.plural(R.plurals.session_plan_exercises, entries.size),
                UiText.plural(R.plurals.session_plan_sets, sets),
                minutes(seconds),
            ),
        )
    }

    /** [planLine] read as a sentence for Today's card: "5 exercises · 19 sets · ~54 min", each language's own. */
    fun planSentence(
        entries: List<PlannedEntry>,
        focus: TrainingFocus,
        paceSeconds: Int? = null,
        restPreferences: (String) -> RestRules.Preferences = { RestRules.EMPTY_PREFERENCES },
        metricOf: (PlannedEntry) -> ExerciseMetric? = { null },
    ): String = Words.text(
        UiText.res(
            R.string.session_plan_line_sentence,
            UiText.plural(R.plurals.session_plan_exercises_sentence, entries.size),
            UiText.plural(R.plurals.session_plan_sets_sentence, entries.sumOf { it.sets }),
            minutes(planSeconds(entries, focus, paceSeconds, restPreferences, metricOf)),
        ),
    )

    /** Average pace for distance work, at the unit the result is displayed in. */
    fun activityPace(exerciseName: String, distanceM: Double?, durationSec: Int?, imperial: Boolean = false): String? {
        val distance = distanceM?.takeIf { it > 0.0 } ?: return null
        val seconds = durationSec?.takeIf { it > 0 } ?: return null
        val name = exerciseName.lowercase()
        val (unitM, suffix) = when {
            "swim" in name -> 100.0 to "/100m"
            "run" in name || "jog" in name || "sprint" in name || "cycl" in name || "bike" in name ->
                (if (imperial) 1609.344 else 1000.0) to if (imperial) "/mi" else "/km"
            else -> return null
        }
        return ClockText.minutesSeconds((seconds * unitM / distance).roundToInt().toLong()) + suffix
    }

    /** Exact elapsed activity time, without dropping seconds. */
    fun activityDuration(durationSec: Int): String = ClockText.elapsed(durationSec.coerceAtLeast(0).toLong())

    /** "4:07" under an hour, "1:04:07" past it. A clock set backwards reads 0:00. */
    fun elapsedLabel(elapsedMs: Long): String =
        ClockText.elapsed(elapsedMs.coerceAtLeast(0) / 1000)
}
