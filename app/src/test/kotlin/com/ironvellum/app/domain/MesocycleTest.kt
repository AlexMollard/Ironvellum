package com.ironvellum.app.domain

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MesocycleTest {
    private val monday = LocalDate.of(2026, 1, 5).toEpochDay()

    @Test
    fun tracksWeeksAndEndsWithoutRollingOver() {
        val cycle = Mesocycle(monday, 6)

        assertEquals(MesocycleStatus.UPCOMING, cycle.state(monday - 1).status)
        assertEquals(1, cycle.state(monday).currentWeek)
        assertEquals(2, cycle.state(monday + 7).currentWeek)
        assertEquals(6, cycle.state(cycle.endEpochDay).currentWeek)
        assertEquals(MesocycleStatus.COMPLETE, cycle.state(cycle.endEpochDay + 1).status)
    }

    @Test
    fun marksOnlySelectedCalendarWeeksAsDeload() {
        val cycle = Mesocycle(monday, 6, MesocycleRules.encodeDeloadWeeks(setOf(2, 6)))

        assertFalse(cycle.state(monday).deloadWeek)
        assertTrue(cycle.state(monday + 7).deloadWeek)
        assertTrue(cycle.state(monday + 35).deloadWeek)
        assertFalse(cycle.state(cycle.endEpochDay + 1).deloadWeek)
    }

    @Test
    fun rejectsOutOfRangeDurationsAndDeloadWeeks() {
        assertTrue(runCatching { Mesocycle(monday, 0) }.isFailure)
        assertTrue(runCatching { Mesocycle(monday, 53) }.isFailure)
        assertTrue(runCatching { Mesocycle(monday, 4, MesocycleRules.encodeDeloadWeeks(setOf(5))) }.isFailure)
        assertNull(MesocycleRules.decodeDeloadWeeks(0, 6).singleOrNull())
    }

    @Test
    fun thisMondayUsesTheMondayOfAnyWeekday() {
        assertEquals(monday, MesocycleRules.thisMonday(LocalDate.of(2026, 1, 11)))
    }
}
