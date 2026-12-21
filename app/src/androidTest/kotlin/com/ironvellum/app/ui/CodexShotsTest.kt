package com.ironvellum.app.ui

import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.ironvellum.app.IronvellumApp
import com.ironvellum.app.MainActivity
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The Codex in each of its states, photographed with `-Pandroid.testInstrumentationRunnerArguments.shots=true`
 * (see [ShotRecorder]) for a design pass: DEEDS, a deed category and its sheet, the PATHS grid, a path's tree, a
 * technique's sheet on both pages, the rite picker and the journal empty and filled. Nothing asserts, so without the
 * flag the test does nothing (the gate's time budget).
 */
@RunWith(AndroidJUnit4::class)
class CodexShotsTest {

    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    private val driver by lazy { FlowDriver(compose) }
    private val app get() = InstrumentationRegistry.getInstrumentation().targetContext.applicationContext as IronvellumApp
    private val db get() = app.database.openHelper.writableDatabase

    @Before
    fun setUp() {
        TestProfile.ensureSetUp()
        db.execSQL("DELETE FROM skill_practices")
    }

    @After
    fun clear() = db.execSQL("DELETE FROM skill_practices")

    private fun shoot(name: String, scroll: Boolean = false) {
        ShotRecorder.take(compose, name)
        if (scroll) {
            shell("input swipe 540 1900 540 700 250")
            Thread.sleep(700)
            ShotRecorder.take(compose, name + "_b")
        }
        compose.mainClock.autoAdvance = false
    }

    private fun shell(command: String) {
        val pfd = InstrumentationRegistry.getInstrumentation().uiAutomation.executeShellCommand(command)
        java.io.FileInputStream(pfd.fileDescriptor).use { it.readBytes() }
    }

    private fun tap(label: String) = driver.click(driver.awaitAnyText { it.equals(label, ignoreCase = true) })

    private fun back() {
        // A real key: it reaches the sheet's own window, where the activity's dispatcher would close the path under it.
        compose.mainClock.autoAdvance = true
        shell("input keyevent KEYCODE_BACK")
        Thread.sleep(800)
        compose.mainClock.autoAdvance = false
        driver.settle()
    }

    private fun seedPractice() {
        val day = 86_400_000L
        val now = System.currentTimeMillis()
        // Dead Hang and Scapular Pull mastered, practice toward the next rungs: a tree with every node state.
        db.execSQL("INSERT INTO skill_practices (skillName, practicedAtMs, claimed, value, passed) VALUES ('Dead Hang', ${now - 9 * day}, 1, 60, 0)")
        db.execSQL("INSERT INTO skill_practices (skillName, practicedAtMs, claimed, value, passed) VALUES ('Scapular Pull', ${now - 6 * day}, 1, 12, 0)")
        for ((i, reps) in listOf(4, 6, 7).withIndex()) {
            db.execSQL("INSERT INTO skill_practices (skillName, practicedAtMs, claimed, value, passed) VALUES ('Australian Pull-up', ${now - (4 - i) * day}, 0, $reps, 0)")
        }
        db.execSQL("INSERT INTO skill_practices (skillName, practicedAtMs, claimed, value, passed) VALUES ('Push-up', ${now - day}, 0, 14, 0)")
    }

    private fun whenCapturing(block: () -> Unit) {
        if (InstrumentationRegistry.getArguments().getString("shots") == "true") {
            driver.takeTheClock()
            block()
        }
    }

    @Test
    fun emptyCodex() = whenCapturing {
        driver.tab("Codex")
        tap("Journal")
        shoot("codex_journal_empty")
        tap("Paths")
        shoot("codex_paths_empty", scroll = true)
    }

    @Test
    fun practisedCodex() = whenCapturing {
        seedPractice()
        driver.tab("Codex")
        tap("Paths")
        driver.awaitAnyText { it == "Pull" }
        shoot("codex_paths", scroll = true)
        tap("Pull")
        driver.awaitAnyText { it == "Dead Hang" }
        shoot("codex_tree_pull", scroll = true)
        tap("Australian Pull-up")
        shoot("codex_skill_about")
        tap("Log")
        shoot("codex_skill_log")
        back()
        tap("Negative Pull-up")
        shoot("codex_skill_locked")
        back()
        tap("Dead Hang")
        shoot("codex_skill_mastered")
        runCatching {
            tap("Train it")
            shoot("codex_rite_choice")
            back()
        }
        back()
        tap("Journal")
        shoot("codex_journal", scroll = true)
        tap("Deeds")
        shoot("codex_deeds", scroll = true)
        println("CODEX deeds text: ${driver.allText()}")
    }
}
