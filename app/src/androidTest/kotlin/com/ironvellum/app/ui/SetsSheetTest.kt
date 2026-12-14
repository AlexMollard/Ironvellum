package com.ironvellum.app.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.ironvellum.app.data.Units
import com.ironvellum.app.domain.LiftLoading
import com.ironvellum.app.domain.LoadKit
import com.ironvellum.app.domain.LoadUnit
import com.ironvellum.app.domain.Loads
import com.ironvellum.app.domain.SchemeType
import com.ironvellum.app.domain.SetScheme
import com.ironvellum.app.ui.theme.IronvellumTheme
import com.ironvellum.app.ui.train.EditorEntry
import com.ironvellum.app.ui.train.LoadTargetStepper
import com.ironvellum.app.ui.train.SetsSheet
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The rite editor's "Sets for <lift>" sheet: choosing a scheme previews the sets the trial will make and Done hands back
 * the entry with the scheme and the set count and reps it implies; a drop scheme is refused inside a superset.
 */
@RunWith(AndroidJUnit4::class)
class SetsSheetTest {

    @get:Rule
    val compose = createComposeRule()

    private var done: EditorEntry? = null

    private val entry = EditorEntry(1, "Weighted Pull-Up", sets = "3", reps = "8", weight = "22", modifiers = "")
    private val lift = LiftLoading(stepKg = 2.5, bodyweightKg = 80.0, bodyweightLift = true)

    private fun show(entry: EditorEntry, inSuperset: Boolean = false, loading: LiftLoading = lift) {
        done = null
        compose.setContent {
            IronvellumTheme {
                SetsSheet(entry = entry, lift = loading, worn = null, inSuperset = inSuperset, onDone = { done = it }, onDismiss = {})
            }
        }
    }

    @Test
    fun choosingTopAndBackoffsPreviewsThemAndDoneSavesTheScheme() {
        show(entry)
        compose.onNodeWithText("Sets for Weighted Pull-Up").assertExists()
        compose.onNodeWithText("Top + back-offs").performScrollTo().performClick()
        compose.onNodeWithText("YOU'LL DO", substring = true).performScrollTo().assertExists()
        compose.onNodeWithText("Done").performClick()

        val saved = done
        assertNotNull("Done must hand the entry back", saved)
        assertEquals(SchemeType.TOP_BACKOFF, saved!!.scheme.type)
        // One top set and two back-offs: three working sets, the entry's reps the top set's floor.
        assertEquals("3", saved.sets)
        assertEquals(saved.scheme.topReps.first.toString(), saved.reps)
    }

    @Test
    fun choosingReversePyramidSavesDescendingSteps() {
        show(entry)
        compose.onNodeWithText("Reverse pyramid").performScrollTo().performClick()
        compose.onNodeWithText("YOU'LL DO", substring = true).performScrollTo().assertExists()
        compose.onNodeWithText("Done").performClick()
        assertEquals(SchemeType.REVERSE_PYRAMID, done!!.scheme.type)
        assertEquals(2, done!!.scheme.pyramidSets)
        assertEquals(10, done!!.scheme.pyramidPercent)
        assertEquals(2, done!!.scheme.pyramidRepStep)
    }

    @Test
    fun theOwnersPullUpPlanReadsBackExactly() {
        val owner = entry.copy(
            sets = "4",
            reps = "2",
            scheme = SetScheme(
                type = SchemeType.TOP_BACKOFF, topReps = 2..4, backoffSets = 3, backoffFixedKg = 15.0, backoffReps = 4..5,
            ),
        )
        show(owner)
        // The back-offs' own load is shown as given, not worked out from the top set.
        compose.onNodeWithText("× +" + Units.format(15.0), substring = true).performScrollTo().assertExists()
        compose.onNodeWithText("Done").performClick()
        assertEquals(15.0, done!!.scheme.backoffFixedKg!!, 0.0)
        assertEquals("4", done!!.sets)
    }

    @Test
    fun switchingBackoffsToFixedStartsOnTheLoadThePercentGaveAndDoneStaysOn() {
        // +22 kg on an 80 kg body, 10% lighter: 11.8 kg added, down to the 2.5 kg step is 10.
        show(entry.copy(sets = "3", reps = "4", scheme = SetScheme(type = SchemeType.TOP_BACKOFF, backoffPercent = 10)))
        compose.onNodeWithText("Fixed").performScrollTo().performClick()
        compose.onNodeWithText("Done").assertIsEnabled().performClick()
        assertEquals(10.0, done!!.scheme.backoffFixedKg!!, 1e-9)
    }

    @Test
    fun explicitZeroAssistanceReopensAsFixedAndCanBeSaved() {
        val assisted = entry.copy(exerciseName = "Assisted Pull-up", weight = "20", scheme = SetScheme(type = SchemeType.TOP_BACKOFF, backoffFixedKg = 0.0))
        show(assisted, loading = LiftLoading(stepKg = 2.5, assisted = true))
        compose.onNodeWithText("Fixed").performScrollTo().assertExists()
        ShotRecorder.take(compose, "assisted_fixed_zero")
        compose.onNodeWithText("Done").assertIsEnabled().performClick()
        assertEquals(0.0, done!!.scheme.backoffFixedKg!!, 0.0)
    }

    @Test
    fun ordinaryBodyweightFixedZeroReopensAndSaves() {
        val copied = entry.copy(exerciseName = "Pull-up", weight = "", scheme = SetScheme(
            type = SchemeType.TOP_BACKOFF, backoffFixedKg = 0.0, backoffReps = 8..8,
        ))
        show(copied)
        compose.onNodeWithText("Fixed").performScrollTo().assertExists()
        compose.onNodeWithText("Done").assertIsEnabled().performClick()
        assertEquals(0.0, done!!.scheme.backoffFixedKg!!, 0.0)
        assertEquals(8..8, done!!.scheme.backoffReps)
    }

    @Test
    fun externalLoadFixedZeroCannotBeSaved() {
        val invalid = entry.copy(exerciseName = "Bench Press", scheme = SetScheme(
            type = SchemeType.TOP_BACKOFF, backoffFixedKg = 0.0,
        ))
        show(invalid, loading = LiftLoading(stepKg = 2.5))
        compose.onNodeWithText("Fixed").performScrollTo().assertExists()
        compose.onNodeWithText("Done").assertIsNotEnabled()
    }

    @Test
    fun missingBodyweightLeavesTheFixedAssistanceSeedUnset() {
        val assisted = entry.copy(exerciseName = "Assisted Pull-up", weight = "20", scheme = SetScheme(type = SchemeType.TOP_BACKOFF))
        show(assisted, loading = LiftLoading(stepKg = 2.5, assisted = true))
        compose.onNodeWithText("Fixed").performScrollTo().performClick()
        compose.onNodeWithText("Done").assertIsNotEnabled()
        ShotRecorder.take(compose, "assisted_fixed_unknown")
    }

    @Test
    fun straightSetsTakeARepRangeAndDoneSavesItFromTheEntrysReps() {
        show(entry.copy(sets = "3", reps = "8", scheme = SetScheme()))
        // No range yet: "Add range" opens one two reps wide (10), three more taps take the top to 13.
        compose.onNodeWithText("Add range").performScrollTo().performClick()
        repeat(3) { compose.onNodeWithContentDescription("Higher reps range top").performScrollTo().performClick() }
        compose.onNodeWithText("Done").performClick()
        assertEquals(8..13, done!!.scheme.workingReps)
        assertEquals("8", done!!.reps)
    }

    @Test
    fun dropSetsAreRefusedInsideASuperset() {
        show(entry.copy(supersetGroup = 1), inSuperset = true)
        compose.onNodeWithText("Not inside a superset").performScrollTo().assertExists()
        compose.onNodeWithText("Drops").assertIsNotEnabled()
    }
    @Test
    fun wornPoundsRejectOutOfRangePasteAndAcceptValidReplacement() {
        var kg by mutableStateOf("9.072")
        compose.setContent {
            IronvellumTheme {
                LoadTargetStepper(kg, 5.0, false, LoadKit(vestMaxKg = 20.0), unit = LoadUnit.LB) { kg = it }
            }
        }
        compose.onNodeWithText("20").performTextReplacement("2000")
        compose.onNodeWithText("20").assertExists()
        assertEquals(9.072, kg.toDouble(), 0.001)
        compose.onNodeWithText("20").performTextReplacement("30.")
        compose.onNodeWithText("30.").assertExists()
        assertEquals(Loads.parse("30", LoadUnit.LB, 500.0).getOrThrow(), kg.toDouble(), 0.001)
        ShotRecorder.take(compose, "worn_lb_valid_replacement")
    }
}
