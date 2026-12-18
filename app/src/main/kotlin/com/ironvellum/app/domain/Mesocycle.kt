package com.ironvellum.app.domain

import java.time.DayOfWeek
import java.time.LocalDate

object MesocycleRules {
    const val MIN_WEEKS = 1
    /** The most working sets one week's prescription may target. */
    const val MAX_TARGET_SETS = 20
    const val MAX_WEEKS = 52
    /** A deload week's load bounds, as a percent of the working load. */
    const val MIN_LOAD_PERCENT = 50
    const val MAX_LOAD_PERCENT = 95

    fun thisMonday(today: LocalDate = LocalDate.now()): Long =
        today.with(DayOfWeek.MONDAY).toEpochDay()

    fun encodeDeloadWeeks(weeks: Collection<Int>): Long = weeks.fold(0L) { mask, week ->
        require(week in MIN_WEEKS..MAX_WEEKS) { "Invalid mesocycle week: $week" }
        mask or (1L shl (week - 1))
    }

    fun decodeDeloadWeeks(mask: Long, totalWeeks: Int): Set<Int> =
        (MIN_WEEKS..totalWeeks).filterTo(linkedSetOf()) { week -> mask and (1L shl (week - 1)) != 0L }
}

data class WeeklyPrescription(
    val week: Int,
    val targetSets: Int? = null,
    val repLow: Int? = null,
    val repHigh: Int? = null,
    val rir: Int? = null,
    /** A deload week's loads as a percent of the working load; null keeps the standard deload. */
    val loadPercent: Int? = null,
) {
    init {
        require(week in MesocycleRules.MIN_WEEKS..MesocycleRules.MAX_WEEKS) { "Invalid mesocycle week: $week" }
        require(loadPercent == null || loadPercent in MesocycleRules.MIN_LOAD_PERCENT..MesocycleRules.MAX_LOAD_PERCENT) { "Invalid load percent" }
    require(targetSets == null || targetSets in 1..MesocycleRules.MAX_TARGET_SETS) { "Invalid target sets" }
        require(repLow == null || repLow in 1..200) { "Invalid low rep target" }
        require(repHigh == null || repHigh in 1..200) { "Invalid high rep target" }
        require((repLow == null) == (repHigh == null)) { "Rep range needs both limits" }
        require(repLow == null || repLow <= repHigh!!) { "Rep range is reversed" }
        require(rir == null || rir in 0..5) { "Invalid RIR target" }
    }

    val hasOverride: Boolean get() = targetSets != null || repLow != null || rir != null

    /** Worth keeping: it changes sets, reps or effort, or sets a deload week's load. */
    val isSet: Boolean get() = hasOverride || loadPercent != null
}

data class Mesocycle(
    val startEpochDay: Long,
    val weeks: Int,
    val deloadWeeksMask: Long = 0,
) {
    init {
        require(weeks in MesocycleRules.MIN_WEEKS..MesocycleRules.MAX_WEEKS) { "Mesocycle weeks must be 1..52" }
        require(deloadWeeksMask >= 0 && deloadWeeksMask ushr weeks == 0L) { "Deload weeks exceed mesocycle length" }
        LocalDate.ofEpochDay(startEpochDay)
    }

    val endEpochDay: Long get() = startEpochDay + weeks * 7L - 1
    val deloadWeeks: Set<Int> get() = MesocycleRules.decodeDeloadWeeks(deloadWeeksMask, weeks)

    fun state(todayEpochDay: Long): MesocycleState = when {
        todayEpochDay < startEpochDay -> MesocycleState(
            status = MesocycleStatus.UPCOMING,
            currentWeek = null,
            deloadWeek = false,
        )
        todayEpochDay > endEpochDay -> MesocycleState(
            status = MesocycleStatus.COMPLETE,
            currentWeek = null,
            deloadWeek = false,
        )
        else -> {
            val week = ((todayEpochDay - startEpochDay) / 7L + 1).toInt()
            MesocycleState(MesocycleStatus.ACTIVE, week, deloadWeeksMask and (1L shl (week - 1)) != 0L)
        }
    }
}

enum class MesocycleStatus { UPCOMING, ACTIVE, COMPLETE }

data class MesocycleState(
    val status: MesocycleStatus,
    val currentWeek: Int?,
    val deloadWeek: Boolean,
)
