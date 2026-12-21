package com.ironvellum.app.ui.program

import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.ironvellum.app.IronvellumApp
import com.ironvellum.app.data.ProgramAnswersStore
import com.ironvellum.app.domain.Equipment
import com.ironvellum.app.ui.FlowDriver
import com.ironvellum.app.ui.ShotRecorder
import com.ironvellum.app.ui.TestProfile
import com.ironvellum.app.ui.theme.IronvellumTheme
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The routine builders with no gear, photographed for a design pass with `shots=true` (see [ShotRecorder]): the one
 * workout page top and scrolled, and the weekly plan's form. Nothing asserts, so without the flag it does nothing.
 */
@RunWith(AndroidJUnit4::class)
class RoutineBuilderShotsTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val driver by lazy { FlowDriver(compose) }
    private val app get() = InstrumentationRegistry.getInstrumentation().targetContext.applicationContext as IronvellumApp

    @Before
    fun setUp() {
        TestProfile.ensureSetUp()
        ProgramAnswersStore.saveEquipment(app, Equipment.NOTHING)
        // The themed wording, as the owner reads it; the other builder tests match it too.
        com.ironvellum.app.data.Words.setThemed(app, true)
    }

    private fun capturing(): Boolean = InstrumentationRegistry.getArguments().getString("shots") == "true"

    private fun show(mode: String) {
        compose.activityRule.scenario.onActivity {
            ShotRecorder.darkWindow(it)
            it.setContent { IronvellumTheme { ProgramBuilderScreen(mode, null, onDone = {}) } }
        }
        driver.takeTheClock()
        driver.settle(8)
    }

    private fun shell(command: String) {
        val pfd = InstrumentationRegistry.getInstrumentation().uiAutomation.executeShellCommand(command)
        java.io.FileInputStream(pfd.fileDescriptor).use { it.readBytes() }
    }

    private fun shoot(name: String, scrolls: Int = 0) {
        ShotRecorder.take(compose, name)
        repeat(scrolls) { i ->
            shell("input swipe 540 1800 540 600 300")
            Thread.sleep(700)
            ShotRecorder.take(compose, "${name}_${i + 1}")
        }
    }

    private fun closeSheet() {
        shell("input keyevent KEYCODE_BACK")
        Thread.sleep(800)
        driver.settle()
    }

    @Test
    fun oneWorkout() {
        if (!capturing()) return
        show("session")
        driver.awaitText("Add this rite")
        shoot("rb-session", scrolls = 2)
        driver.click("Day")
        shoot("rb-session-day")
        closeSheet()
        driver.click(driver.awaitAnyText { it == "Priorities" })
        shoot("rb-session-priorities")
        closeSheet()
        driver.click(driver.awaitAnyText { it == "Armoury" })
        shoot("rb-session-armoury")
    }

    @Test
    fun weeklyPlan() {
        if (!capturing()) return
        show("week")
        shoot("rb-week")
        driver.click("Goal")
        shoot("rb-week-goal")
    }
}
