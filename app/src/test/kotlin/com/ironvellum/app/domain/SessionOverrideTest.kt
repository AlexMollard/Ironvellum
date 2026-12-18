package com.ironvellum.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** What "Lighten" and "Swap" make of a routine entry for one workout, and that the override reads back from its string. */
class SessionOverrideTest {

    private fun entry(id: Long = 1, sets: Int = 3, reps: Int = 8, scheme: SetScheme = SetScheme(), kg: Double? = 60.0) =
        PresetEntry(id = id, exerciseId = 10, exerciseName = "Weighted Dip", targetSets = sets, targetReps = reps, targetWeightKg = kg, modifiers = "weighted", scheme = scheme)

    // ------------------------------------------------------------------------------------- lighten

    @Test
    fun `lighten takes one set and one rep off at the same load, never below one set`() {
        val light = Lighten.apply(entry(), repsCounted = true)
        assertEquals(2, light.targetSets)
        assertEquals(7, light.targetReps)
        assertEquals(60.0, light.targetWeightKg!!, 0.0)

        val one = Lighten.apply(entry(sets = 1), repsCounted = true)
        assertEquals("a single set stays", 1, one.targetSets)
        assertEquals(7, one.targetReps)
        assertFalse(Lighten.canTrim(entry(sets = 1)))
        assertEquals(1, Lighten.apply(entry(sets = 1, reps = 1), repsCounted = true).targetReps)
    }

    @Test
    fun `a hold loses the set but not the clock`() {
        val held = Lighten.apply(entry(reps = 30), repsCounted = false)
        assertEquals(2, held.targetSets)
        assertEquals(30, held.targetReps)
    }

    @Test
    fun `a top set scheme loses its last back-off, and the top set asks for a rep less and a rep more in reserve`() {
        val scheme = SetScheme(type = SchemeType.TOP_BACKOFF, topReps = 4..6, topRir = 0..1, backoffSets = 2, backoffReps = 6..8)
        val light = Lighten.apply(entry(scheme = scheme), repsCounted = true)
        assertEquals(SchemeType.TOP_BACKOFF, light.scheme.type)
        assertEquals(1, light.scheme.backoffSets)
        assertEquals(2, Lighten.workingSets(light))
        assertEquals(3..6, light.scheme.topReps)
        assertEquals(5..8, light.scheme.backoffReps)
        assertEquals(1..2, light.scheme.topRir)
    }

    @Test
    fun `a top set with one back-off lightens to the top set alone`() {
        val scheme = SetScheme(type = SchemeType.TOP_BACKOFF, backoffSets = 1)
        val light = Lighten.apply(entry(scheme = scheme), repsCounted = true)
        assertEquals(1, Lighten.workingSets(light))
        assertEquals(1, light.targetSets)
    }

    @Test
    fun `a drop scheme and a custom one lose a working set, a custom one its last back-off first`() {
        val drops = SetScheme(type = SchemeType.DROPS, dropSets = 3)
        val lighterDrops = Lighten.apply(entry(scheme = drops), repsCounted = true)
        assertEquals(2, lighterDrops.targetSets)
        assertTrue(lighterDrops.scheme.dropSets <= 2)

        val custom = SetScheme(type = SchemeType.CUSTOM, custom = listOf(SetKind.TOP, SetKind.BACKOFF, SetKind.BACKOFF, SetKind.DROP))
        val lighterCustom = Lighten.apply(entry(scheme = custom), repsCounted = true)
        assertEquals(listOf(SetKind.TOP, SetKind.BACKOFF, SetKind.DROP), lighterCustom.scheme.custom)
    }

    // ---------------------------------------------------------------------------------- the override

    private val swap = EntryAdjust.Swap(exerciseId = 77, exerciseName = "Pike Push-up", modifiers = "", sets = 3, reps = 6, weightKg = null)

    @Test
    fun `a swap puts the stand-in in the entry with its own reps and load, never the old lift's`() {
        val out = SessionOverride(mapOf(1L to EntryAdjust(swap = swap))).applyTo(entry(scheme = SetScheme(type = SchemeType.TOP_BACKOFF)))
        assertEquals(77, out.exerciseId)
        assertEquals("Pike Push-up", out.exerciseName)
        assertEquals("", out.modifiers)
        assertEquals(6, out.targetReps)
        assertEquals(null, out.targetWeightKg)
        assertEquals(3, out.targetSets)
        assertTrue(out.scheme.isStraight)
    }

    @Test
    fun `an entry the override does not name is handed back as it is`() {
        val original = entry(id = 5)
        assertSame(original, SessionOverride(mapOf(1L to EntryAdjust(lighten = true))).applyTo(original))
        assertSame(original, SessionOverride.NONE.applyTo(original))
    }

    @Test
    fun `applying an override never touches the entry it was given`() {
        val original = entry()
        val before = original.copy()
        SessionOverride(mapOf(1L to EntryAdjust(swap = swap, lighten = true))).applyTo(original)
        assertEquals(before, original)
    }

    @Test
    fun `an override reads back from its string, and a bad one reads as none`() {
        val override = SessionOverride(
            mapOf(
                1L to EntryAdjust(lighten = true),
                2L to EntryAdjust(swap = swap.copy(weightKg = 12.5)),
                3L to EntryAdjust(),
            ),
        )
        val back = SessionOverride.decode(override.encode())
        assertEquals(mapOf(1L to EntryAdjust(lighten = true), 2L to EntryAdjust(swap = swap.copy(weightKg = 12.5))), back.entries)
        assertTrue(SessionOverride.decode(null).isEmpty)
        assertTrue(SessionOverride.decode("not an override").isEmpty)
        assertTrue(SessionOverride.NONE.isEmpty)
        assertFalse(back.isEmpty)
    }
    @Test
    fun `manual deload lowers loads and trims bodyweight volume`() {
        val weighted = SessionOverride(emptyMap(), deload = true).applyTo(entry(kg = 100.0), stepKg = 2.5)
        assertEquals(90.0, weighted.targetWeightKg!!, 0.0)
        assertEquals(3, weighted.targetSets)

        val bodyweight = SessionOverride(emptyMap(), deload = true).applyTo(entry(kg = null))
        assertEquals(2, bodyweight.targetSets)
        assertNull(bodyweight.targetWeightKg)
    }

    @Test
    fun `a planned deload week uses its own load percent and keeps it through encoding`() {
        val week = WeeklyPrescription(4, loadPercent = 80)
        val planned = SessionOverride(emptyMap(), deload = true, weeklyPrescription = week)
        assertEquals(80.0, planned.applyTo(entry(kg = 100.0), stepKg = 2.5).targetWeightKg!!, 0.0)
        assertEquals(80, SessionOverride.decode(planned.encode()).weeklyPrescription?.loadPercent)
        // Without its own percent a deload week keeps the standard cut.
        assertEquals(90, SessionOverride(emptyMap(), deload = true, weeklyPrescription = WeeklyPrescription(4, rir = 4)).deloadLoadPercent)
        // A percent only matters to a deload: a full-strength start keeps the working load.
        assertEquals(100.0, SessionOverride(emptyMap(), weeklyPrescription = week).applyTo(entry(kg = 100.0), stepKg = 2.5).targetWeightKg!!, 0.0)
    }

    @Test
    fun `an older reader's week survives an unreadable load line`() {
        val text = "D\t1\nP\t4\t\t\t\t4\nL\t7"
        val decoded = SessionOverride.decode(text)
        assertTrue(decoded.deload)
        assertEquals(4, decoded.weeklyPrescription?.rir)
        assertNull(decoded.weeklyPrescription?.loadPercent)
    }

    @Test
    fun `manual deload survives override encoding`() {
        val decoded = SessionOverride.decode(SessionOverride(emptyMap(), deload = true).encode())
        assertTrue(decoded.deload)
        assertFalse(decoded.isEmpty)
    }


    @Test
    fun `assisted and fixed backoff targets become easier too`() {
        val assisted = SessionOverride(emptyMap(), deload = true).applyTo(entry(kg = 45.0), assisted = true, stepKg = 5.0)
        assertEquals(50.0, assisted.targetWeightKg!!, 0.0)

        val fixed = entry(kg = 100.0, scheme = SetScheme(type = SchemeType.TOP_BACKOFF, backoffFixedKg = 80.0))
        val reduced = SessionOverride(emptyMap(), deload = true).applyTo(fixed, stepKg = 2.5)
        assertEquals(90.0, reduced.targetWeightKg!!, 0.0)
        assertEquals(72.5, reduced.scheme.backoffFixedKg!!, 0.0)
        val unloadedBackoff = fixed.copy(scheme = fixed.scheme.copy(backoffFixedKg = 0.0))
        assertEquals(0.0, SessionOverride(emptyMap(), deload = true).applyTo(unloadedBackoff, stepKg = 2.5).scheme.backoffFixedKg!!, 0.0)
    }

    // ---------------------------------------------------------------------------- the weekly prescription

    @Test
    fun `a weekly set target lays out exactly that many working sets, top or pyramid`() {
        for (sets in 1..20) {
            val prescription = WeeklyPrescription(week = 1, targetSets = sets)
            for (scheme in listOf(SetScheme(type = SchemeType.TOP_BACKOFF), SetScheme(type = SchemeType.REVERSE_PYRAMID))) {
                val out = SessionOverride(emptyMap(), weeklyPrescription = prescription).applyTo(entry(scheme = scheme))
                assertEquals(sets, out.targetSets)
                assertEquals("$sets rows of ${scheme.type}", sets, out.scheme.workingSets(out.targetSets))
                assertEquals("$sets rows of ${scheme.type}", sets, out.scheme.kinds(out.targetSets).size)
            }
        }
    }

    @Test
    fun `one weekly set target is the top set alone`() {
        val out = SessionOverride(emptyMap(), weeklyPrescription = WeeklyPrescription(week = 1, targetSets = 1))
            .applyTo(entry(scheme = SetScheme(type = SchemeType.TOP_BACKOFF, backoffSets = 3)))
        assertEquals(listOf(SetKind.TOP), out.scheme.kinds(out.targetSets))
    }

    @Test
    fun `a weekly prescription without its own set count keeps the routine's fit`() {
        val out = SessionOverride(emptyMap(), weeklyPrescription = WeeklyPrescription(week = 1, repLow = 4, repHigh = 6))
            .applyTo(entry(sets = 1, scheme = SetScheme(type = SchemeType.TOP_BACKOFF, backoffSets = 1)))
        assertEquals(2, out.scheme.workingSets(out.targetSets))
    }
}
