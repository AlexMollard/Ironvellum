package com.ironvellum.app.ui.social

import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.ironvellum.app.IronvellumApp
import com.ironvellum.app.data.Words
import com.ironvellum.app.data.cloud.LeaderboardRow
import com.ironvellum.app.data.cloud.ShadowBoardRow
import com.ironvellum.app.ui.ShotRecorder
import com.ironvellum.app.ui.theme.IronvellumTheme
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** The Boards tab is one screen: a pill per board, and the chosen board's plain ranked rows under it. */
@RunWith(AndroidJUnit4::class)
class BoardCardsTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val rows = listOf(
        LeaderboardRow("a", "Ada", 12, 5_000, 4, 3, 900, 3, null),
        LeaderboardRow("me", "Sam", 9, 3_200, 2, 1, 700, 2, null),
        LeaderboardRow("c", "Cy", 4, 800, 1, 0, 100, 1, null),
    )
    private val weekly = rows.mapIndexed { i, row -> row.copy(workoutXpLast7d = 300L - i * 100L) }
    private val veilRows = listOf(
        ShadowBoardRow("v", "Vera", null, 4, 9_000, 2, 12.0),
        ShadowBoardRow("me", "Sam", null, 9, 4_000, 1, 6.0),
    )

    @Before
    fun plainWords() {
        Words.setThemed(InstrumentationRegistry.getInstrumentation().targetContext.applicationContext as IronvellumApp, false)
    }

    private fun gateway(training: List<LeaderboardRow>, muster: List<ShadowBoardRow>) = object : LeaderboardGateway {
        override val owners = kotlinx.coroutines.flow.MutableStateFlow(SocialOwner("me", Any()))
        override fun owner() = owners.value
        override val frames = kotlinx.coroutines.flow.MutableStateFlow<String?>(null)
        override suspend fun training(recentWorkoutXp: Boolean, force: Boolean) = Result.success(training)
        override suspend fun muster(force: Boolean) = Result.success(muster)
        override suspend fun lifts(force: Boolean) = Result.success(emptyList<com.ironvellum.app.data.cloud.LiftBoardRow>())
    }

    private fun show(gateway: LeaderboardGateway, light: Boolean = false) {
        lateinit var model: LeaderboardViewModel
        compose.activityRule.scenario.onActivity {
            ShotRecorder.darkWindow(it)
            model = LeaderboardViewModel(gateway, com.ironvellum.app.data.cloud.AccountRepository())
            it.setContent {
                IronvellumTheme(light = light) {
                    Box(Modifier.fillMaxSize().statusBarsPadding().padding(16.dp)) { LeaderboardScreen(onOpenFriend = { _, _ -> }, viewModel = model) }
                }
            }
        }
        compose.waitForIdle()
    }

    @Test
    fun oneScreenSwitchesBoardsWithPillsAndListsPlainRankedRows() {
        show(gateway(weekly, veilRows))
        compose.onNodeWithText("Training").assertIsDisplayed()
        compose.onNodeWithText("Lifts").assertIsDisplayed()
        compose.onNodeWithText("The Veil").assertIsDisplayed()
        compose.onNodeWithText("Ada").assertIsDisplayed()
        ShotRecorder.take(compose, "boards-pills-dark")
        compose.mainClock.autoAdvance = true
        compose.onNodeWithText("The Veil").performClick()
        compose.waitUntil(5_000) { compose.onAllNodesWithText("Vera").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("Vera").assertIsDisplayed()
        compose.onAllNodesWithText("Ada").assertCountEquals(0)
    }

    @Test
    fun theLightThemeShowsTheSameRows() {
        show(gateway(weekly, emptyList()), light = true)
        compose.onNodeWithText("Ada").assertIsDisplayed()
        ShotRecorder.take(compose, "boards-pills-light")
    }

    @Test
    fun changingMetricReplacesThePopulationAndCanReturnToRecentWorkouts() {
        val newcomer = rows[1].copy(userId = "new", displayName = "Newcomer", workoutXpLast7d = 900)
        val veteran = rows[0].copy(displayName = "Veteran", totalXp = 100_000)
        val gateway = object : LeaderboardGateway {
            override val owners = kotlinx.coroutines.flow.MutableStateFlow(SocialOwner("me", Any()))
            override fun owner() = owners.value
            override val frames = kotlinx.coroutines.flow.MutableStateFlow<String?>(null)
            override suspend fun training(recentWorkoutXp: Boolean, force: Boolean) =
                Result.success(if (recentWorkoutXp) listOf(newcomer) else listOf(veteran))
            override suspend fun muster(force: Boolean) = Result.success(emptyList<ShadowBoardRow>())
            override suspend fun lifts(force: Boolean) = Result.success(emptyList<com.ironvellum.app.data.cloud.LiftBoardRow>())
        }
        lateinit var model: LeaderboardViewModel
        compose.activityRule.scenario.onActivity {
            ShotRecorder.darkWindow(it)
            model = LeaderboardViewModel(gateway, com.ironvellum.app.data.cloud.AccountRepository())
        }
        val restoration = StateRestorationTester(compose)
        restoration.setContent {
            IronvellumTheme {
                Box(Modifier.fillMaxSize().statusBarsPadding()) {
                    LeaderboardScreen(onOpenFriend = { _, _ -> }, viewModel = model)
                }
            }
        }
        compose.onNodeWithText("Newcomer").assertIsDisplayed()
        compose.onAllNodesWithText("Veteran").assertCountEquals(0)
        compose.onAllNodesWithText(compose.activity.getString(com.ironvellum.app.R.string.acct_board_alone)).assertCountEquals(0)
        ShotRecorder.take(compose, "rolling-workout-xp-board")
        compose.mainClock.autoAdvance = true
        compose.onNodeWithText("Ranked by").performClick()
        compose.onNodeWithText("Lifetime XP").assertIsDisplayed()
        compose.waitForIdle()
        ShotRecorder.take(compose, "rolling-workout-xp-metric-picker")
        compose.mainClock.autoAdvance = true
        compose.onNodeWithText("Lifetime XP").performClick()
        compose.onNodeWithText("Veteran").assertIsDisplayed()
        compose.onAllNodesWithText("Newcomer").assertCountEquals(0)
        restoration.emulateSavedInstanceStateRestore()
        compose.onNodeWithText("Veteran").assertIsDisplayed()
        compose.onAllNodesWithText("Newcomer").assertCountEquals(0)
        ShotRecorder.take(compose, "lifetime-xp-board")
        compose.mainClock.autoAdvance = true
        compose.onNodeWithText("Ranked by").performClick()
        compose.onNodeWithText("Workout XP").performClick()
        compose.onNodeWithText("Newcomer").assertIsDisplayed()
        compose.onAllNodesWithText("Veteran").assertCountEquals(0)
    }
}
