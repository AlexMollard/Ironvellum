package com.ironvellum.app.ui

import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.ironvellum.app.IronvellumApp
import com.ironvellum.app.MainActivity
import com.ironvellum.app.data.Words
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** A session with no working sets docks one disabled finish bar; the list must not add a second above it. */
@RunWith(AndroidJUnit4::class)
class SessionFinishBarTest {

    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    private val driver by lazy { FlowDriver(compose) }

    @Before
    fun setUp() {
        Words.setThemed(InstrumentationRegistry.getInstrumentation().targetContext.applicationContext as IronvellumApp, false)
        TestProfile.ensureSetUp()
        driver.takeTheClock()
        driver.settle()
    }

    @Test
    fun anEmptyWorkoutShowsExactlyOneFinishBar() {
        driver.tab("Train")
        driver.awaitText("Empty workout")
        driver.click("Empty workout")
        driver.awaitText("Log a set to finish")
        driver.settle()
        assertEquals(1, driver.allText().count { it.contains("Log a set to finish") })
    }
}
