package com.ironvellum.app.ui.dashboard

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.ironvellum.app.domain.Mesocycle
import com.ironvellum.app.domain.PresetEntry
import com.ironvellum.app.domain.TrainingProgram
import com.ironvellum.app.domain.WeeklyPrescription
import com.ironvellum.app.domain.WorkoutPreset
import com.ironvellum.app.ui.ShotRecorder
import com.ironvellum.app.ui.theme.IronvellumTheme
import com.ironvellum.app.ui.train.EntryRows
import com.ironvellum.app.ui.train.MesocycleEditorDialog
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

/** A deload week as the boards drew it: Today strikes the figures it lightens, and the cycle editor sets its load. */
@RunWith(AndroidJUnit4::class)
class DeloadWeekScreensTest {

    @get:Rule
    val compose = createComposeRule()

    /** A Monday, with the rite on Mondays, so the card offers to begin it. */
    private val today = LocalDate.of(2026, 10, 5)

    @Test
    fun todayStrikesTheFiguresADeloadLightens() {
        val squat = PresetEntry(id = 1, exerciseId = 1, exerciseName = "Back Squat", targetSets = 3, targetReps = 10, targetWeightKg = 25.0, position = 0)
        val dip = PresetEntry(id = 2, exerciseId = 2, exerciseName = "Dip", targetSets = 4, targetReps = 6, position = 1)
        val rite = WorkoutPreset(id = 1, name = "Full Body A", scheduledDay = 1, entries = listOf(squat, dip))
        val lighter = mapOf(1L to squat.copy(targetWeightKg = 22.5), 2L to dip.copy(targetSets = 3))
        compose.setContent {
            IronvellumTheme {
                Box(Modifier.size(411.dp, 760.dp)) {
                    TodayContent(
                        ui = DashboardUi(presets = listOf(rite)), selectedDay = 1, today = today, live = null, liveSets = emptyList(),
                        bodyGap = null, strengthRank = "Iron", rankBreakdown = null, veil = null,
                        actions = TodayActions(deloadPreview = { lighter }), nowMs = System.currentTimeMillis(), motion = false,
                    )
                }
            }
        }
        compose.waitUntil(5_000) { runCatching { compose.onNodeWithText("22.5 kg", substring = true).assertExists() }.isSuccess }
        // The planned week marks itself even with the switch off.
        ShotRecorder.take(compose, "today_deload_rows")
        compose.onNodeWithText("ends", substring = true, ignoreCase = true).assertExists()
        compose.onNodeWithText("Dip").assertIsDisplayed()
        // The header counts the sets the deload start will hold: 3 + 3, not the rite's 3 + 4.
        compose.onNodeWithText("6 sets", substring = true).assertExists()
    }

    @Test
    fun theRitePageListsThisWeeksLighterFigures() {
        val squat = PresetEntry(id = 1, exerciseId = 1, exerciseName = "Back Squat", targetSets = 3, targetReps = 5, targetWeightKg = 40.0, position = 0)
        val curl = PresetEntry(id = 2, exerciseId = 2, exerciseName = "Seated Leg Curl", targetSets = 2, targetReps = 10, targetWeightKg = 10.0, position = 1)
        compose.setContent {
            IronvellumTheme {
                EntryRows(listOf(squat, curl), emptyMap(), lighter = mapOf(1L to squat.copy(targetWeightKg = 35.0), 2L to curl)) {}
            }
        }
        compose.onNodeWithText("35 kg", substring = true).assertIsDisplayed()
        compose.onNodeWithText("40 kg", substring = true).assertDoesNotExist()
        // An entry the deload leaves as it is keeps its figure.
        compose.onNodeWithText("10 kg", substring = true).assertIsDisplayed()
    }

    @Test
    fun aDeloadWeekSetsItsLoadAndEffortAndShowsItsSetsAreRuled() {
        var saved: List<WeeklyPrescription>? = null
        val program = TrainingProgram(
            id = 1, name = "Strength", active = true, presetCount = 3,
            mesocycle = Mesocycle(today.toEpochDay(), weeks = 4, deloadWeeksMask = 1L shl 3),
            weeklyPrescriptions = listOf(WeeklyPrescription(4, rir = 4, loadPercent = 80)),
        )
        compose.setContent {
            IronvellumTheme {
                MesocycleEditorDialog(program, onSave = { _, _, plans -> saved = plans }, onRestart = {}, onClear = {}, onDismiss = {})
            }
        }
        compose.onNodeWithContentDescription("Load").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("80").assertExists()
        compose.onNodeWithText("−1").assertExists()
        ShotRecorder.take(compose, "cycle_deload_week")
        compose.mainClock.autoAdvance = true
        compose.onNodeWithText("Save mesocycle").performClick()
        compose.waitUntil(5_000) { saved != null }
        check(saved == listOf(WeeklyPrescription(4, rir = 4, loadPercent = 80))) { "saved $saved" }
    }
}
