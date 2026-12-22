package com.ironvellum.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LiftSearchTest {
    private fun lift(id: Long, name: String) = Exercise(id = id, name = name, muscleGroup = MuscleGroup.LEGS, isWeighted = true)

    private val catalogue = listOf(
        lift(1, "Back Squat"),
        lift(2, "Front Squat"),
        lift(3, "Squat"),
        lift(4, "Goblet Squat"),
        lift(5, "Bench Press"),
    )

    @Test
    fun `a blank query finds nothing so the screen keeps its layout`() {
        assertTrue(LiftSearch.find("  ", catalogue, setOf(1)).isEmpty)
    }

    @Test
    fun `logged lifts lead the rest of the catalogue and the rest still appear`() {
        val result = LiftSearch.find("squat", catalogue, loggedIds = setOf(1L, 2L))
        assertEquals(listOf("Back Squat", "Front Squat"), result.logged.map { it.name })
        assertEquals(listOf("Squat", "Goblet Squat"), result.rest.map { it.name })
    }

    @Test
    fun `every word must match, in any order and case`() {
        val result = LiftSearch.find("SQUAT back", catalogue, loggedIds = emptySet())
        assertEquals(listOf("Back Squat"), result.rest.map { it.name })
        assertTrue(result.logged.isEmpty())
    }

    @Test
    fun `a name that starts with the query beats one that only contains it`() {
        val result = LiftSearch.find("sq", catalogue, loggedIds = emptySet())
        assertEquals("Squat", result.rest.first().name)
    }

    @Test
    fun `each list is capped`() {
        val many = (1L..20L).map { lift(it, "Curl $it") }
        val result = LiftSearch.find("curl", many, loggedIds = (1L..10L).toSet(), limit = 4)
        assertEquals(4, result.logged.size)
        assertEquals(4, result.rest.size)
    }
}
