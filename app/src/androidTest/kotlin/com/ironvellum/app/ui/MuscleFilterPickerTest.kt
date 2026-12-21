package com.ironvellum.app.ui

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.ironvellum.app.R
import com.ironvellum.app.domain.Exercise
import com.ironvellum.app.domain.Muscle
import com.ironvellum.app.domain.MuscleGroup
import com.ironvellum.app.ui.components.ExercisePickerSheet
import com.ironvellum.app.ui.theme.IronvellumTheme
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Issue 18: choose a muscle in the picker and get every movement that works it, main work first. */
@RunWith(AndroidJUnit4::class)
class MuscleFilterPickerTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
    private val driver by lazy { FlowDriver(compose) }
    private val context get() = InstrumentationRegistry.getInstrumentation().targetContext
    private fun text(id: Int, vararg args: Any) = context.getString(id, *args)
    private fun shot(name: String) {
        ShotRecorder.take(compose, "muscle-filter-$name")
        compose.mainClock.autoAdvance = true
    }

    private val exercises = listOf(
        Exercise(1, "Cable Curl", MuscleGroup.PULL, true),
        Exercise(2, "Pull-up", MuscleGroup.PULL, false),
        Exercise(3, "Barbell Row", MuscleGroup.PULL, true),
        Exercise(4, "Bench Press", MuscleGroup.PUSH, true),
    )

    @Before fun setUp() {
        driver.takeTheClock()
        compose.activityRule.scenario.onActivity { ShotRecorder.darkWindow(it) }
        compose.setContent {
            IronvellumTheme { ExercisePickerSheet(exercises = exercises, onPick = {}, onDismiss = {}, defaultMyGear = false) }
        }
        driver.awaitText("Bench Press")
    }

    @Test fun choosingAMuscleKeepsEveryMovementThatWorksItAndSaysHow() {
        driver.click(text(R.string.picker_filters_label))
        compose.onNodeWithText(text(R.string.picker_muscles_choose)).assertIsDisplayed()
        shot("filters")

        driver.click(text(R.string.picker_muscles_choose))
        driver.awaitText(text(R.string.picker_muscles_hint))
        shot("chooser-empty")
        driver.click(Muscle.BICEPS.label)
        driver.click(Muscle.LATS.label)
        shot("chooser-chosen")
        // The chooser's Close sits over the picker's own.
        compose.onAllNodesWithText(text(R.string.inkpicker_close_button)).onLast().performClick()
        driver.settle()

        driver.awaitText(text(R.string.picker_muscle_role_main, Muscle.BICEPS.label))
        compose.onNodeWithText("Cable Curl").assertIsDisplayed()
        compose.onNodeWithText(text(R.string.picker_muscle_role_main, Muscle.LATS.label)).assertIsDisplayed()
        // Biceps only assist a pull-up and a row: both rows say so.
        val assists = compose.onAllNodesWithText(text(R.string.picker_muscle_role_assist, Muscle.BICEPS.label))
        check(assists.fetchSemanticsNodes().size == 2) { "Pull-up and Barbell Row each name biceps as assisting" }
        compose.onNodeWithText("Barbell Row").assertExists()
        check(compose.onAllNodesWithText("Bench Press").fetchSemanticsNodes().isEmpty()) { "a pressing movement must drop out" }
        shot("results")

        // Clearing a muscle from the filter bar's own chip brings its movements back without the chooser.
        compose.onAllNodesWithText(Muscle.LATS.label).onLast().performClick()
        driver.click(Muscle.BICEPS.label)
        driver.awaitText("Bench Press")
    }
}
