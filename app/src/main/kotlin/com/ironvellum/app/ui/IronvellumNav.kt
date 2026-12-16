package com.ironvellum.app.ui

import com.ironvellum.app.R
import androidx.compose.ui.res.stringResource
import androidx.compose.runtime.SideEffect
import android.net.Uri

import androidx.compose.foundation.clickable
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.windowInsetsBottomHeight
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.PathParser
import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoStories
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.WorkspacePremium
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import com.ironvellum.app.data.Words
import com.ironvellum.app.data.cloud.McpRepository
import com.ironvellum.app.ui.ai.McpScreen
import com.ironvellum.app.ui.theme.InkPressIndication
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.lifecycle.withStarted
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.ironvellum.app.ui.components.ContentMaxWidth
import com.ironvellum.app.ui.components.LocalOpenWorkout
import com.ironvellum.app.ui.components.formatDate
import com.ironvellum.app.ui.onboarding.OnboardingScreen
import com.ironvellum.app.ui.onboarding.OnboardingViewModel
import com.ironvellum.app.ui.ironvellumRepository
import com.ironvellum.app.ui.dashboard.DashboardScreen
import com.ironvellum.app.ui.settings.SettingsScreen
import com.ironvellum.app.ui.settings.SettingsSection
import com.ironvellum.app.ui.settings.SettingsSectionScreen
import com.ironvellum.app.ui.settings.settingsViewModel
import com.ironvellum.app.ui.settings.SupportScreen
import com.ironvellum.app.ui.social.AccountScreen
import com.ironvellum.app.ui.social.AccountSettingsScreen
import com.ironvellum.app.ui.social.SocialScreen
import com.ironvellum.app.ui.social.LifterScreen
import com.ironvellum.app.ui.social.CommentsScreen
import com.ironvellum.app.ui.theme.DotShape
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.offset
import kotlinx.coroutines.flow.first
import com.ironvellum.app.ui.train.WorkoutLogScreen
import com.ironvellum.app.ui.train.WorkoutDetailScreen
import com.ironvellum.app.domain.MeasurementSite
import com.ironvellum.app.ui.stats.MeasurementDetailScreen
import com.ironvellum.app.ui.stats.ProgressPhotosScreen
import com.ironvellum.app.ui.stats.StatsScreen
import com.ironvellum.app.ui.titles.TitlesScreen
import androidx.compose.ui.draw.drawBehind
import com.ironvellum.app.ui.theme.inkBorder
import com.ironvellum.app.ui.theme.IronvellumColors
import com.ironvellum.app.ui.theme.CappedFontScale
import com.ironvellum.app.ui.theme.ChakraPetch
import com.ironvellum.app.ui.train.ExerciseExplorerScreen
import com.ironvellum.app.ui.train.TrainScreen
import com.ironvellum.app.ui.program.MusclesScreen
import com.ironvellum.app.ui.program.MusclesView
import com.ironvellum.app.ui.social.BoardKind
import com.ironvellum.app.ui.social.BoardScreen
import com.ironvellum.app.ui.train.RiteDetailScreen
import com.ironvellum.app.ui.train.PresetEditorScreen
import com.ironvellum.app.domain.PreparationKind
import com.ironvellum.app.domain.PreparationChoice
import com.ironvellum.app.domain.PreparationMode
import com.ironvellum.app.ui.preparation.PreparationLibraryScreen
import com.ironvellum.app.ui.preparation.PreparationEditorScreen
import com.ironvellum.app.ui.preparation.PreparationSelectorScreen
import com.ironvellum.app.ui.program.ProgramBuilderScreen
import com.ironvellum.app.ui.program.OptimiseScreen
import com.ironvellum.app.ui.train.SessionScreen
import com.ironvellum.app.domain.CollectionTab
import com.ironvellum.app.ui.idle.CollectionScreen
import com.ironvellum.app.ui.idle.IdleScreen
import com.ironvellum.app.ui.idle.RateScreen
import com.ironvellum.app.ui.recap.RecapScreen
import com.ironvellum.app.ui.recap.RecapShareScreen
import com.ironvellum.app.ui.recap.ReviewScreen
import com.ironvellum.app.ui.recap.ReviewShareScreen

/** Ledger back stack flag: open the weigh-in on arrival. */
private const val LOG_WEIGHT = "log_weight"

object Routes {
    const val DASHBOARD = "dashboard"
    const val PRESETS = "presets"
    const val EXERCISES = "exercises?name={name}&variation={variation}"
    const val STATS = "stats"
    const val PHOTOS = "photos"
    const val TITLES = "titles"
    const val IDLE = "idle"
    const val COLLECTION = "idle/collection/{tab}"
    const val RATE = "idle/rate"
    fun collection(tab: CollectionTab) = "idle/collection/${tab.name}"
    const val SETTINGS = "settings"
    const val SETTINGS_SECTION = "settings/{section}?sharedCsvUri={sharedCsvUri}"
    const val SHARED_CSV_URI = "sharedCsvUri"
    const val SUPPORT = "support"
    const val SOCIAL = "social"
    internal const val OWN_SOCIAL_PROFILE = "social/profile"
    internal const val FRIEND_PROFILE_PREVIEW = "social/profile/friend-preview"
    internal const val EDIT_SOCIAL_PROFILE = "social/profile/edit"
    const val ACCOUNT = "account"
    const val AI_CONNECTIONS = "account/ai-connections"
    const val WORKOUT_DRAFTS = "train/drafts"
    const val LOCAL_AI_TOOLS = "train/ai-tools"
    const val SIGN_IN = "sign_in"
    const val WORKOUT_LOG = "workout_log"
    const val RECAP = "recap/{week}"
    const val RECAP_SHARE = "recap_share/{week}"
    const val REVIEW = "review/{kind}/{start}"
    const val REVIEW_SHARE = "review_share/{kind}/{start}"
    const val MUSCLE_COVERAGE = "muscle_coverage"
    const val MUSCLES = "muscles?view={view}"
    const val BOARD = "board/{board}"
    const val OPTIMISE_RITES = "optimise_rites"
    const val WORKOUT_DETAIL = "workout/{sessionId}"
    const val LIFTER = "hunter/{userId}?name={name}"
    const val COMMENTS = "comments/{sessionId}?owner={ownerId}&headline={headline}"
    const val MEASUREMENT = "measurement/{site}"
    const val PRESET_EDITOR = "preset_editor?presetId={presetId}&sourceSessionId={sourceSessionId}"
    const val PREPARATION_LIBRARY = "preparation/library/{kind}"
    const val PREPARATION_EDITOR = "preparation/editor/{kind}?routineId={routineId}&starter={starter}"
    const val PREPARATION_SELECTOR = "preparation/select/{kind}?presetId={presetId}&sessionId={sessionId}"
    const val PREPARATION_RUNNER = "preparation/run/{kind}/{sessionId}?preview={preview}"
    fun preparationRunner(kind: PreparationKind, sessionId: Long, initialPreview: Boolean = false): String = PREPARATION_RUNNER.replace("{kind}", kind.name).replace("{sessionId}", sessionId.toString()).replace("{preview}", initialPreview.toString())
    fun preparationLibrary(kind: PreparationKind = PreparationKind.WARMUP) = "preparation/library/${kind.name}"
    fun preparationEditor(kind: PreparationKind, routineId: Long? = null, starter: Int? = null): String =
        PREPARATION_EDITOR.replace("{kind}", kind.name).replace("{routineId}", (routineId ?: -1).toString()).replace("{starter}", (starter ?: -1).toString())
    fun preparationSelector(kind: PreparationKind, presetId: Long? = null, sessionId: Long? = null): String =
        PREPARATION_SELECTOR.replace("{kind}", kind.name).replace("{presetId}", (presetId ?: -1).toString()).replace("{sessionId}", (sessionId ?: -1).toString())
    const val RITE_DETAIL = "rite/{presetId}"
    const val SESSION = "session/{sessionId}"
    const val PROGRAM_BUILDER = "program_builder?mode={mode}&presetId={presetId}"

    fun programBuilder(mode: String, presetId: Long? = null): String =
        if (presetId == null) "program_builder?mode=$mode" else "program_builder?mode=$mode&presetId=$presetId"

    fun muscles(view: MusclesView = MusclesView.FATIGUE): String = "muscles?view=${view.arg}"

    fun board(kind: BoardKind): String = "board/${kind.arg}"

    fun presetEditor(presetId: Long? = null, sourceSessionId: Long? = null): String = when {
        sourceSessionId != null -> "preset_editor?sourceSessionId=$sourceSessionId"
        presetId != null -> "preset_editor?presetId=$presetId"
        else -> "preset_editor"
    }

    fun session(sessionId: Long): String = "session/$sessionId"

    /** The weekly recap of the week whose Monday is the epoch day [week], and its share screen. */
    fun recap(week: Long): String = "recap/$week"

    fun recapShare(week: Long): String = "recap_share/$week"

    /** The review of the month or year ([kind] "month" or "year") that starts on the epoch day [start], and its share screen. */
    fun review(kind: String, start: Long): String = "review/$kind/$start"

    fun reviewShare(kind: String, start: Long): String = "review_share/$kind/$start"

    /** Exercises, opened on one lift when [name] is given. */
    /** The Explorer, on [name]'s page; [variation] (a [Variation.key], "" for the plain lift) opens it on that variation's chip. */
    fun exercises(name: String? = null, variation: String? = null): String =
        if (name == null) "exercises" else "exercises?name=${Uri.encode(name)}${variation?.let { "&variation=${Uri.encode(it)}" }.orEmpty()}"

    fun riteDetail(presetId: Long): String = "rite/$presetId"

    fun settingsSection(section: SettingsSection): String = "settings/${section.key}"

    fun sharedWorkoutImport(uri: String): String = "${settingsSection(SettingsSection.DATA)}?sharedCsvUri=${Uri.encode(uri)}"
    const val AI_WORKOUT_IMPORT = "ai-workout-import/{token}"
    fun aiWorkoutImport(uri: String): String = "ai-workout-import/${Uri.encode(uri)}"

    fun workoutDetail(sessionId: Long): String = "workout/$sessionId"

    /**
     * Display names only carry a length constraint server-side, so they can
     * hold spaces, '&' and '?' — raw interpolation would truncate or corrupt
     * the route. Navigation decodes the argument on the way out.
     */
    fun measurement(site: MeasurementSite): String = "measurement/${site.name}"

    fun lifter(userId: String, name: String): String =
        "hunter/${Uri.encode(userId)}?name=${Uri.encode(name)}"

    /** Same encoding rule as [lifter]: a workout title can hold '&', '?' and spaces. */
    fun comments(sessionId: String, ownerId: String, headline: String): String =
        "comments/${Uri.encode(sessionId)}?owner=${Uri.encode(ownerId)}&headline=${Uri.encode(headline)}"
}

/**
 * A tap on the live trial's notification. [serial] grows per tap so two taps
 * in a row both land; [seal] asks the trial to open with its seal prompt.
 */
data class TrialRequest(val serial: Int, val sessionId: Long, val seal: Boolean)

/** A home-screen widget's tap that lands on [route]: Today, or the plan builder. [serial] as in [TrialRequest]. */
data class RouteRequest(val serial: Int, val route: String)

private data class BottomDestination(
    val route: String,
    val label: String,
    val icon: ImageVector,
    val raised: Boolean = false,
)

@Composable
internal fun IronvellumRoot(
    inboxRequest: Int = 0,
    todayRequest: Int = 0,
    trialRequest: TrialRequest? = null,
    routeRequest: RouteRequest? = null,
    takeIncomingWorkout: (String) -> com.ironvellum.app.data.IncomingAiWorkout.Source? = { null },
) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route

    // First-run gate, driven by state the profile already stores: a null
    // height means the lifter has never set up. Completing the profile step
    // writes the height; the flow then holds the gate open for the rest of
    // that process (OnboardingViewModel._flowActive) so the training questions
    // and the proposed week still run, and accepting or skipping releases it.
    val appContext = androidx.compose.ui.platform.LocalContext.current
    val onboardingViewModel: OnboardingViewModel = viewModel(
        factory = viewModelFactory { initializer {
                        val app = appContext.applicationContext
                        OnboardingViewModel(ironvellumRepository(), app)
                    } },
    )
    val needsSetup by onboardingViewModel.needsSetup.collectAsStateWithLifecycle()
    // Drives the dot on the Allies slot; CloudSync keeps it at 0 when signed out.
    val ironvellumApp = appContext.applicationContext as com.ironvellum.app.IronvellumApp
    val inboxUnread by ironvellumApp.cloudSync.inboxUnread.collectAsStateWithLifecycle()

    val destinations = listOf(
        BottomDestination(Routes.DASHBOARD, stringResource(R.string.nav_tab_today), Icons.Outlined.Home),
        BottomDestination(Routes.STATS, Words.ledger.c, Icons.Outlined.BarChart),
        // Training is what the app is for, so its tab takes the middle slot,
        // under the thumb, and stands proud of the bar.
        BottomDestination(Routes.PRESETS, stringResource(R.string.nav_tab_train), DumbbellIcon, raised = true),
        BottomDestination(Routes.TITLES, Words.codex.c, Icons.Outlined.AutoStories),
        BottomDestination(Routes.SOCIAL, Words.ally.cpl, Icons.Outlined.Person),
        // The Garrison is reached from Today's footer, not a tab: five is the
        // most a bottom bar should carry, and it is a place visited now and then.
    )

    val windowWidth = with(LocalDensity.current) { LocalWindowInfo.current.containerSize.width.toDp() }
    val expandedRoute = needsSetup == false && windowWidth >= 840.dp && currentRoute in setOf(
        Routes.DASHBOARD, Routes.PRESETS, Routes.MUSCLES, Routes.WORKOUT_LOG, Routes.SESSION,
    )

    Box(Modifier.fillMaxSize().background(IronvellumColors.Abyss), contentAlignment = Alignment.TopCenter) {
        Box((if (expandedRoute) Modifier else Modifier.widthIn(max = ContentMaxWidth)).fillMaxSize().testTag("rootContent")) {
        // Gate render, not a route: onboarding has no back stack, no bottom
        // bar and nothing to navigate back to.
        if (needsSetup == true) {
            SideEffect { StartupGate.open() }
            OnboardingScreen(viewModel = onboardingViewModel)
        } else if (needsSetup != null) {
        // Leaving mid-workout (a stray back swipe, Android reclaiming the
        // process) used to land the lifter on Today with a Start button, as if
        // the trial were gone. Once per launch, a recent one reopens instead.
        // Saveable, so rotation or a restored task does not re-trigger it.
        val repo = (appContext.applicationContext as com.ironvellum.app.IronvellumApp).repository
        val lifecycle = androidx.lifecycle.compose.LocalLifecycleOwner.current.lifecycle
        var resumeChecked by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf(false) }
        androidx.compose.runtime.LaunchedEffect(Unit) {
            if (resumeChecked) return@LaunchedEffect
            if (routeRequest != null || trialRequest != null || inboxRequest > 0 || todayRequest > 0) {
                resumeChecked = true
                return@LaunchedEffect
            }
            val id = repo.resumableSessionId(System.currentTimeMillis())
            if (id == null) {
                resumeChecked = true
                return@LaunchedEffect
            }
            // Only on a started screen: navigating while the activity is being
            // torn down strands a back stack entry mid-lifecycle and crashes.
            navController.whenReady(lifecycle) {
                if (navController.currentDestination?.route != Routes.SESSION) navController.navigate(Routes.session(id))
                resumeChecked = true
            }
        }
        // One inbox read per launch once an account is live, so the Allies dot
        // is right before the tab is ever opened. The app restores the account
        // asynchronously, so wait for it rather than reading it once.
        androidx.compose.runtime.LaunchedEffect(Unit) {
            ironvellumApp.accountRepository.account.first { it != null }
            ironvellumApp.cloudSync.inbox()
        }
        // A tapped ally notification lands on Allies with INBOX selected. Held
        // until setup is done (this branch), and counted in saveable state so a
        // rotation does not replay a request that was already served.
        var servedInboxRequest by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableIntStateOf(0) }
        androidx.compose.runtime.LaunchedEffect(inboxRequest) {
            if (inboxRequest <= servedInboxRequest) return@LaunchedEffect
            servedInboxRequest = inboxRequest
            navController.whenReady(lifecycle) {
                navController.navigate(Routes.SOCIAL) {
                    popUpTo(Routes.DASHBOARD) { saveState = false }
                    launchSingleTop = true
                    // Fresh entry: a restored one would keep whichever tab was open.
                    restoreState = false
                }
            }
        }
        // A tapped Summons lands on Train, where the scheduled rite begins.
        var servedTodayRequest by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableIntStateOf(0) }
        androidx.compose.runtime.LaunchedEffect(todayRequest) {
            if (todayRequest <= servedTodayRequest) return@LaunchedEffect
            servedTodayRequest = todayRequest
            navController.whenReady(lifecycle) {
                // The same options as tapping the tab, so Back returns to Today.
                navController.navigate(Routes.PRESETS) {
                    popUpTo(Routes.DASHBOARD) { saveState = true }
                    launchSingleTop = true
                    restoreState = true
                }
            }
        }
        // A widget tap that opens a screen: the same options as tapping the tab, so Back returns to Today.
        var servedRouteRequest by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableIntStateOf(0) }
        androidx.compose.runtime.LaunchedEffect(routeRequest?.serial) {
            val request = routeRequest ?: return@LaunchedEffect
            if (request.serial <= servedRouteRequest) return@LaunchedEffect
            servedRouteRequest = request.serial
            navController.whenReady(lifecycle) {
                navController.navigate(request.route) {
                    popUpTo(Routes.DASHBOARD) { saveState = false }
                    launchSingleTop = true
                }
            }
        }
        // A tapped trial notification reopens the live trial; its Seal action
        // also asks the trial for its seal prompt. The serial the trial has
        // served is saveable, so a rotation does not reopen the prompt.
        var servedTrialRequest by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableIntStateOf(0) }
        var sealFor by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableLongStateOf(0L) }
        var sealSerial by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableIntStateOf(0) }
        androidx.compose.runtime.LaunchedEffect(trialRequest?.serial) {
            val request = trialRequest ?: return@LaunchedEffect
            if (request.serial <= servedTrialRequest) return@LaunchedEffect
            servedTrialRequest = request.serial
            if (request.seal) {
                sealFor = request.sessionId
                sealSerial++
            }
            navController.whenReady(lifecycle) {
                // Already on the trial (or the launch resume put it there): stay.
                if (navController.currentDestination?.route != Routes.SESSION) {
                    navController.navigate(Routes.session(request.sessionId)) { launchSingleTop = true }
                }
            }
        }
        val socialChild = currentRoute in setOf(
            Routes.BOARD, Routes.LIFTER, Routes.COMMENTS, Routes.OWN_SOCIAL_PROFILE,
            Routes.FRIEND_PROFILE_PREVIEW, Routes.EDIT_SOCIAL_PROFILE,
        ) || (currentRoute == Routes.ACCOUNT && navController.previousBackStackEntry?.destination?.route == Routes.OWN_SOCIAL_PROFILE)
        Scaffold(
            containerColor = Color.Transparent,
            bottomBar = {
                if (socialChild || destinations.any { it.route == currentRoute }) {
                    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
                        Box(Modifier.widthIn(max = ContentMaxWidth).fillMaxWidth()) {
                            IronvellumBottomBar(destinations, if (socialChild) Routes.SOCIAL else currentRoute, inboxUnread, navController)
                        }
                    }
                }
            },
        ) { padding ->
            androidx.compose.runtime.CompositionLocalProvider(LocalOpenWorkout provides androidx.compose.runtime.remember(navController) { { id: Long -> navController.navigate(Routes.workoutDetail(id)) } }) {
            NavHost(
                navController = navController,
                startDestination = Routes.DASHBOARD,
                modifier = Modifier.padding(padding).then(
                    if (currentRoute == Routes.COMMENTS) Modifier.consumeWindowInsets(padding) else Modifier,
                ),
                enterTransition = {
                    androidx.compose.animation.fadeIn(androidx.compose.animation.core.tween(220)) +
                        androidx.compose.animation.slideInHorizontally(androidx.compose.animation.core.tween(220)) { it / 8 }
                },
                exitTransition = {
                    androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(180))
                },
                popEnterTransition = {
                    androidx.compose.animation.fadeIn(androidx.compose.animation.core.tween(220))
                },
                popExitTransition = {
                    androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(180)) +
                        androidx.compose.animation.slideOutHorizontally(androidx.compose.animation.core.tween(220)) { it / 8 }
                },
            ) {
                composable(Routes.DASHBOARD) {
                    DashboardScreen(
                        onStartSession = { id -> navController.navigate(Routes.session(id)) },
                        onOpenPresets = { navController.navigate(Routes.PRESETS) { launchSingleTop = true } },
                        onOpenMuscles = { view -> navController.navigate(Routes.muscles(view)) },
                        onOpenRite = { id -> navController.navigate(Routes.riteDetail(id)) },
                        onOpenForge = { navController.navigate(Routes.programBuilder("week", null)) },
                        onOpenWorkout = { id -> navController.navigate(Routes.workoutDetail(id)) },
                        onOpenCodex = {
                            // Same semantics as tapping the Codex tab: keep home
                            // on the stack so system-back returns to Today.
                            navController.navigate(Routes.TITLES) {
                                popUpTo(Routes.DASHBOARD) { saveState = true }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        onOpenSettings = { navController.navigate(Routes.SETTINGS) },
                        onAddName = {
                            // Hub first, so BACK from Profile lands on Settings
                            // and the sub-screen finds the hub's view model.
                            navController.navigate(Routes.SETTINGS)
                            navController.navigate(Routes.settingsSection(SettingsSection.PROFILE))
                        },
                        onOpenLedger = {
                            navController.navigate(Routes.STATS) {
                                popUpTo(Routes.DASHBOARD) { saveState = true }
                                launchSingleTop = true
                                restoreState = true
                            }
                            // Today offers it to log a weight: open the weigh-in too.
                            navController.getBackStackEntry(Routes.STATS).savedStateHandle[LOG_WEIGHT] = true
                        },
                        onOpenGarrison = { navController.navigate(Routes.IDLE) { launchSingleTop = true } },
                        onOpenCrest = { navController.navigate(Routes.collection(CollectionTab.Crests)) { launchSingleTop = true } },
                        onOpenLift = { name, variation -> navController.navigate(Routes.exercises(name, variation)) },
                        onOpenRecap = { week -> navController.navigate(Routes.recap(week)) },
                        onOpenReview = { kind, start -> navController.navigate(Routes.review(kind, start)) },
                        onOpenPhotos = { navController.navigate(Routes.PHOTOS) },
                    )
                }
                composable(Routes.PRESETS) {
                    TrainScreen(
                        draftEntry = { com.ironvellum.app.ui.ai.DraftEntry { navController.navigate(Routes.LOCAL_AI_TOOLS) } },
                        onOpenRite = { id -> navController.navigate(Routes.riteDetail(id)) },
                        onNew = { navController.navigate(Routes.presetEditor()) },
                        onGenerate = { mode, presetId ->
                            navController.navigate(Routes.programBuilder(mode, presetId))
                        },
                        onStartSession = { id -> navController.navigate(Routes.session(id)) },
                        onQuickSession = { id -> navController.navigate(Routes.session(id)) },
                        onOpenExercises = { navController.navigate(Routes.exercises()) },
                        onOpenLog = { navController.navigate(Routes.WORKOUT_LOG) },
                        onOpenMuscles = { view -> navController.navigate(Routes.muscles(view)) },
                        onOpenWorkout = { id -> navController.navigate(Routes.workoutDetail(id)) },
                    )
                }
                composable(
                    Routes.MUSCLES,
                    arguments = listOf(navArgument("view") { type = NavType.StringType; defaultValue = MusclesView.FATIGUE.arg }),
                ) { entry ->
                    MusclesScreen(
                        initialView = MusclesView.of(entry.arguments?.getString("view")),
                        onBack = { navController.popBackStack() },
                        onGenerateSession = { navController.navigate(Routes.programBuilder("session")) },
                        onOpenRite = { id -> navController.navigate(Routes.riteDetail(id)) },
                        // The saved rites live on Train, which is underneath.
                        onOpenRites = { if (!navController.popBackStack(Routes.PRESETS, inclusive = false)) navController.navigate(Routes.PRESETS) },
                        onOptimise = { navController.navigate(Routes.OPTIMISE_RITES) },
                    )
                }
                composable(
                    Routes.RITE_DETAIL,
                    arguments = listOf(navArgument("presetId") { type = NavType.LongType }),
                ) { entry ->
                    RiteDetailScreen(
                        presetId = entry.arguments?.getLong("presetId") ?: 0L,
                        onBack = { navController.popBackStack() },
                        onEdit = { id -> navController.navigate(Routes.presetEditor(id)) },
                        onStartSession = { id -> navController.navigate(Routes.session(id)) },
                    )
                }
                // Coverage lives on the Muscles screen now; a stored link to the old screen lands there.
                composable(Routes.MUSCLE_COVERAGE) {
                    LaunchedEffect(Unit) {
                        navController.navigate(Routes.muscles(MusclesView.COVERAGE)) {
                            popUpTo(Routes.MUSCLE_COVERAGE) { inclusive = true }
                            launchSingleTop = true
                        }
                    }
                }
                composable(Routes.OPTIMISE_RITES) {
                    OptimiseScreen(
                        onBack = { navController.popBackStack() },
                        onForgeCycle = { navController.navigate(Routes.programBuilder("week")) },
                    )
                }
                composable(
                    Routes.PROGRAM_BUILDER,
                    arguments = listOf(
                        navArgument("mode") { type = NavType.StringType },
                        navArgument("presetId") { type = NavType.LongType; defaultValue = -1L },
                    ),
                ) { entry ->
                    ProgramBuilderScreen(
                        mode = entry.arguments?.getString("mode") ?: "week",
                        presetId = entry.arguments?.getLong("presetId")?.takeIf { it > 0 },
                        onDone = { navController.popBackStack() },
                        onOpenFatigue = { navController.navigate(Routes.muscles(MusclesView.FATIGUE)) },
                    )
                }
                composable(
                    Routes.EXERCISES,
                    arguments = listOf(
                        navArgument("name") { type = NavType.StringType; nullable = true; defaultValue = null },
                        navArgument("variation") { type = NavType.StringType; nullable = true; defaultValue = null },
                    ),
                ) { entry ->
                    ExerciseExplorerScreen(
                        onBack = { navController.popBackStack() },
                        initialName = entry.arguments?.getString("name"),
                        initialVariation = entry.arguments?.getString("variation"),
                        onOpenChronicle = { navController.navigate(Routes.WORKOUT_LOG) },
                    )
                }
                composable(
                    Routes.PRESET_EDITOR,
                    arguments = listOf(
                        navArgument("presetId") { type = NavType.LongType; defaultValue = -1L },
                        navArgument("sourceSessionId") { type = NavType.LongType; defaultValue = -1L },
                    ),
                ) { entry ->
                    val selection by entry.savedStateHandle.getStateFlow<android.os.Bundle?>("preparation_result", null).collectAsState()
                    PresetEditorScreen(
                        presetId = entry.arguments?.getLong("presetId")?.takeIf { it > 0 },
                        sourceSessionId = entry.arguments?.getLong("sourceSessionId")?.takeIf { it > 0 },
                        onDone = { navController.popBackStack() },
                        onPreparation = { kind, choice, ids ->
                            entry.savedStateHandle["preparation_working_ids"] = ids.toLongArray()
                            entry.savedStateHandle["preparation_initial_mode"] = choice.mode.name
                            entry.savedStateHandle["preparation_initial_routine"] = choice.routineId
                            navController.navigate(Routes.preparationSelector(kind, entry.arguments?.getLong("presetId")?.takeIf { it > 0 }))
                        },
                        returnedPreparation = selection?.let { bundle ->
                            PreparationKind.valueOf(bundle.getString("kind")!!) to PreparationChoice(
                                PreparationMode.valueOf(bundle.getString("mode")!!),
                                bundle.getLong("routine").takeIf { it > 0 },
                            )
                        },
                        onPreparationConsumed = { entry.savedStateHandle["preparation_result"] = null },
                    )
                }
                composable(Routes.PREPARATION_LIBRARY, arguments = listOf(navArgument("kind") { type = NavType.StringType })) { entry ->
                    val kind = PreparationKind.entries.firstOrNull { it.name == entry.arguments?.getString("kind") } ?: PreparationKind.WARMUP
                    PreparationLibraryScreen(kind,
                        onEdit = { id, k -> navController.navigate(Routes.preparationEditor(k, id)) },
                        onCopyStarter = { index, k -> navController.navigate(Routes.preparationEditor(k, starter = index)) },
                        onBack = { navController.popBackStack() },
                    )
                }
                composable(Routes.PREPARATION_EDITOR, arguments = listOf(
                    navArgument("kind") { type = NavType.StringType },
                    navArgument("routineId") { type = NavType.LongType; defaultValue = -1L },
                    navArgument("starter") { type = NavType.IntType; defaultValue = -1 },
                )) { entry ->
                    val kind = PreparationKind.entries.firstOrNull { it.name == entry.arguments?.getString("kind") } ?: PreparationKind.WARMUP
                    if (!entry.savedStateHandle.contains("preparation_copy_loaded")) {
                        entry.savedStateHandle["preparation_copy_snapshot"] = navController.previousBackStackEntry?.savedStateHandle?.remove<String>("preparation_copy_snapshot")
                        entry.savedStateHandle["preparation_copy_loaded"] = true
                    }
                    PreparationEditorScreen(entry.arguments?.getLong("routineId")?.takeIf { it > 0 }, kind,
                        entry.arguments?.getInt("starter")?.takeIf { it >= 0 }, onDone = { navController.popBackStack() },
                        copySnapshot = entry.savedStateHandle.get<String>("preparation_copy_snapshot")?.let { com.ironvellum.app.domain.PreparationCodec.decodeSnapshot(it).getOrNull() })
                }
                composable(Routes.PREPARATION_SELECTOR, arguments = listOf(
                    navArgument("kind") { type = NavType.StringType },
                    navArgument("presetId") { type = NavType.LongType; defaultValue = -1L },
                    navArgument("sessionId") { type = NavType.LongType; defaultValue = -1L },
                )) { entry ->
                    val kind = PreparationKind.entries.firstOrNull { it.name == entry.arguments?.getString("kind") } ?: PreparationKind.WARMUP
                    val owner = remember(entry) { navController.previousBackStackEntry }
                    // Freeze owner context in this route's handle: nested create/manage routes must not change the owner.
                    if (!entry.savedStateHandle.contains("preparation_context_loaded")) {
                        owner?.savedStateHandle?.get<LongArray>("preparation_working_ids")?.let { entry.savedStateHandle["preparation_working_ids"] = it }
                        entry.savedStateHandle["preparation_initial_mode"] = owner?.savedStateHandle?.get<String>("preparation_initial_mode")
                        entry.savedStateHandle["preparation_initial_routine"] = owner?.savedStateHandle?.get<Long>("preparation_initial_routine")
                        entry.savedStateHandle["preparation_context_loaded"] = true
                    }
                    PreparationSelectorScreen(kind, entry.arguments?.getLong("presetId")?.takeIf { it > 0 }, entry.arguments?.getLong("sessionId")?.takeIf { it > 0 },
                        onSelected = { choice ->
                            owner?.savedStateHandle?.set("preparation_result", android.os.Bundle().apply {
                                putString("kind", kind.name); putString("mode", choice.mode.name); choice.routineId?.let { putLong("routine", it) }
                            })
                            navController.popBackStack()
                        },
                        onBack = { navController.popBackStack() },
                        workingExerciseIds = entry.savedStateHandle.get<LongArray>("preparation_working_ids")?.toList(),
                        initialChoice = entry.savedStateHandle.get<String>("preparation_initial_mode")?.let { PreparationChoice(PreparationMode.valueOf(it), entry.savedStateHandle["preparation_initial_routine"]) },
                        onCreate = { index -> navController.navigate(Routes.preparationEditor(kind, starter = index)) },
                        onManage = { navController.navigate(Routes.preparationLibrary(kind)) },
                    )
                }
                composable(Routes.PREPARATION_RUNNER, arguments = listOf(
                    navArgument("kind") { type = NavType.StringType }, navArgument("sessionId") { type = NavType.LongType },
                    navArgument("preview") { type = NavType.BoolType; defaultValue = false },
                )) { entry ->
                    val kind = PreparationKind.valueOf(entry.arguments!!.getString("kind")!!)
                    val id = entry.arguments!!.getLong("sessionId")
                    com.ironvellum.app.ui.preparation.PreparationRunnerScreen(id, kind,
                        initialPreview = entry.arguments?.getBoolean("preview") ?: false,
                        onBack = { navController.popBackStack() }, onComplete = { navController.popBackStack() },
                        onChange = { choice ->
                            navController.popBackStack()
                            navController.currentBackStackEntry?.savedStateHandle?.set("preparation_initial_mode", choice.mode.name)
                            navController.currentBackStackEntry?.savedStateHandle?.set("preparation_initial_routine", choice.routineId)
                            navController.navigate(Routes.preparationSelector(kind, sessionId = id))
                        }, onCopy = { snapshot ->
                            entry.savedStateHandle["preparation_copy_snapshot"] = com.ironvellum.app.domain.PreparationCodec.encodeSnapshot(snapshot)
                            navController.navigate(Routes.preparationEditor(kind))
                        })
                }
                composable(
                    Routes.SESSION,
                    arguments = listOf(navArgument("sessionId") { type = NavType.LongType }),
                ) { entry ->
                    val id = entry.arguments?.getLong("sessionId") ?: 0L
                    val preparationResult by entry.savedStateHandle.getStateFlow<android.os.Bundle?>("preparation_result", null).collectAsState()
                    SessionScreen(
                        sessionId = id,
                        onExit = { navController.popBackStack() },
                        onSealed = {
                            // Opened from a notification, Today may not be under it.
                            if (!navController.popBackStack(Routes.DASHBOARD, inclusive = false)) {
                                navController.navigate(Routes.DASHBOARD) { popUpTo(0) }
                            }
                        },
                        sealRequest = if (sealFor == id) sealSerial else 0,
                        // Served once: leaving and reopening the trial (a new
                        // back stack entry, with its own served count) must
                        // not raise the prompt again.
                        onSealRequestServed = { sealFor = 0L },
                        preparationResult = preparationResult,
                        onPreparationResultConsumed = { entry.savedStateHandle["preparation_result"] = null },
                        onPreparation = { kind -> navController.navigate(Routes.preparationRunner(kind, id)) },
                        onViewPreparation = { kind -> navController.navigate(Routes.preparationRunner(kind, id, initialPreview = true)) },
                        onChangePreparation = { kind, choice ->
                            entry.savedStateHandle["preparation_initial_mode"] = choice.mode.name
                            entry.savedStateHandle["preparation_initial_routine"] = choice.routineId
                            navController.navigate(Routes.preparationSelector(kind, sessionId = id))
                        },
                    )
                }
                composable(Routes.STATS) { entry ->
                    val logWeight by entry.savedStateHandle.getStateFlow(LOG_WEIGHT, false).collectAsState()
                    StatsScreen(
                        logWeightRequested = logWeight,
                        onLogWeightServed = { entry.savedStateHandle[LOG_WEIGHT] = false },
                        onOpenMeasurement = { site -> navController.navigate(Routes.measurement(site)) },
                        onOpenWorkout = { id -> navController.navigate(Routes.workoutDetail(id)) },
                        onOpenLift = { name, variation -> navController.navigate(Routes.exercises(name, variation)) },
                        onOpenRecap = { week -> navController.navigate(Routes.recap(week)) },
                        onOpenReview = { kind, start -> navController.navigate(Routes.review(kind, start)) },
                        onOpenSettings = { navController.navigate(Routes.settingsSection(it)) },
                        onOpenPhotos = { navController.navigate(Routes.PHOTOS) },
                    )
                }
                composable(Routes.PHOTOS) { ProgressPhotosScreen(onBack = { navController.popBackStack() }) }
                composable(Routes.TITLES) { TitlesScreen() }
                composable(Routes.SETTINGS) { entry ->
                    SettingsScreen(
                        viewModel = settingsViewModel(entry),
                        onOpenSection = { navController.navigate(Routes.settingsSection(it)) },
                        onOpenAccount = { navController.navigate(Routes.ACCOUNT) },
                        // Signed out, the sign-in form is pushed over Settings so BACK returns here.
                        onOpenSignIn = { navController.navigate(Routes.SIGN_IN) },
                        onOpenSupport = { navController.navigate(Routes.SUPPORT) },
                        onBack = { navController.popBackStack() },
                    )
                }
                composable(
                    Routes.SETTINGS_SECTION,
                    arguments = listOf(
                        navArgument("section") { type = NavType.StringType },
                        navArgument(Routes.SHARED_CSV_URI) { type = NavType.StringType; nullable = true; defaultValue = null },
                    ),
                ) { entry ->
                    val section = SettingsSection.fromKey(entry.arguments?.getString("section"))
                    // Sub-screens share the hub's view model, so the hub is always
                    // pushed first (Today's SET HEIGHT does so too) and is on the stack.
                    val hub = remember(entry) {
                        runCatching { navController.getBackStackEntry(Routes.SETTINGS) }.getOrDefault(entry)
                    }
                    if (section == null) {
                        navController.popBackStack()
                    } else {
                        SettingsSectionScreen(
                            section = section,
                            onBack = { navController.popBackStack() },
                            viewModel = settingsViewModel(hub),
                            onOpenSection = { navController.navigate(Routes.settingsSection(it)) },
                            onOpenPreparation = { navController.navigate(Routes.preparationLibrary()) },
                            sharedCsvUri = entry.arguments?.getString(Routes.SHARED_CSV_URI),
                        )
                    }
                }
                composable(Routes.SUPPORT) { SupportScreen(onBack = { navController.popBackStack() }) }
                composable(
                    Routes.MEASUREMENT,
                    arguments = listOf(navArgument("site") { type = NavType.StringType }),
                ) { entry ->
                    val site = MeasurementSite.entries
                        .firstOrNull { it.name == entry.arguments?.getString("site") }
                    if (site == null) {
                        // Unknown site in a deep link: go back rather than crash.
                        navController.popBackStack()
                    } else {
                        MeasurementDetailScreen(site = site, onBack = { navController.popBackStack() })
                    }
                }
                composable(Routes.COLLECTION) { entry ->
                    val tab = CollectionTab.entries.firstOrNull { it.name == entry.arguments?.getString("tab") }
                        ?: CollectionTab.Relics
                    CollectionScreen(initialTab = tab, onBack = { navController.popBackStack() })
                }
                composable(Routes.RATE) {
                    RateScreen(
                        onBack = { navController.popBackStack() },
                        onOpenCollection = { navController.navigate(Routes.collection(CollectionTab.Relics)) { launchSingleTop = true } },
                    )
                }
                composable(Routes.IDLE) {
                    IdleScreen(
                        onBack = { navController.popBackStack() },
                        onOpenCollection = { tab -> navController.navigate(Routes.collection(tab)) { launchSingleTop = true } },
                        onOpenRate = { navController.navigate(Routes.RATE) { launchSingleTop = true } },
                        onOpenCircle = {
                            navController.navigate(Routes.SOCIAL) {
                                popUpTo(Routes.DASHBOARD) { saveState = false }
                                launchSingleTop = true
                                restoreState = false
                            }
                        },
                    )
                }
                composable(Routes.SOCIAL) {
                    SocialScreen(
                        onOpenLifter = { userId, name ->
                            navController.navigate(Routes.lifter(userId, name))
                        },
                        onOpenComments = { sessionId, ownerId, headline ->
                            navController.navigate(Routes.comments(sessionId, ownerId, headline))
                        },
                        onOpenProfile = { navController.navigate(Routes.OWN_SOCIAL_PROFILE) },
                        onOpenBoard = { kind -> navController.navigate(Routes.board(kind)) },
                        inboxRequest = inboxRequest,
                    )
                }
                composable(Routes.OWN_SOCIAL_PROFILE) {
                    com.ironvellum.app.ui.social.OwnSocialProfileScreen(
                        friendView = false,
                        onBack = { navController.popBackStack() },
                        onEdit = { navController.navigate(Routes.EDIT_SOCIAL_PROFILE) },
                        onSettings = { navController.navigate(Routes.ACCOUNT) },
                        onViewAsFriend = { navController.navigate(Routes.FRIEND_PROFILE_PREVIEW) },
                        onWorkout = { id -> navController.navigate(Routes.workoutDetail(id)) },
                    )
                }
                composable(Routes.FRIEND_PROFILE_PREVIEW) {
                    com.ironvellum.app.ui.social.OwnSocialProfileScreen(
                        friendView = true,
                        onBack = { navController.popBackStack() },
                        onEdit = {},
                        onSettings = {},
                        onViewAsFriend = {},
                        onWorkout = {},
                    )
                }
                composable(Routes.EDIT_SOCIAL_PROFILE) {
                    AccountSettingsScreen(onBack = { navController.popBackStack() }, profileOnly = true)
                }
                composable(
                    Routes.BOARD,
                    arguments = listOf(navArgument("board") { type = NavType.StringType; defaultValue = BoardKind.Training.arg }),
                ) { entry ->
                    BoardScreen(
                        kind = BoardKind.of(entry.arguments?.getString("board")),
                        onBack = { navController.popBackStack() },
                        onOpenFriend = { userId, name -> navController.navigate(Routes.lifter(userId, name)) },
                    )
                }
                composable(Routes.SIGN_IN) {
                    val signedIn by ironvellumApp.accountRepository.account.collectAsStateWithLifecycle()
                    // Signing in here lands on Allies, where the account now lives.
                    LaunchedEffect(signedIn != null) {
                        if (signedIn != null) {
                            navController.navigate(Routes.SOCIAL) {
                                popUpTo(Routes.DASHBOARD) { saveState = false }
                                launchSingleTop = true
                            }
                        }
                    }
                    AccountScreen(onBack = { navController.popBackStack() }, pushed = true)
                }
                composable(Routes.ACCOUNT) {
                    AccountSettingsScreen(onBack = { navController.popBackStack() },
                        onOpenConnections = { navController.navigate(Routes.AI_CONNECTIONS) })
                }
                composable(Routes.LOCAL_AI_TOOLS) {
                    com.ironvellum.app.ui.ai.LocalConnectorScreen(
                        ironvellumApp.repository.localConnector,
                        portableRepository = ironvellumApp.repository.portableWorkout,
                        exercises = ironvellumApp.repository.observeExercises(),
                        onBack = { navController.popBackStack() },
                        onConnections = { navController.navigate(Routes.AI_CONNECTIONS) },
                        onCloudDrafts = { navController.navigate(Routes.WORKOUT_DRAFTS) },
                        onOpenWorkout = { id -> navController.navigate(Routes.riteDetail(id)) { launchSingleTop = true } },
                    )
                }
                composable(Routes.AI_WORKOUT_IMPORT) { entry ->
                    val token = entry.arguments?.getString("token").orEmpty()
                    com.ironvellum.app.ui.ai.LocalConnectorScreen(
                        ironvellumApp.repository.localConnector,
                        portableRepository = ironvellumApp.repository.portableWorkout,
                        exercises = ironvellumApp.repository.observeExercises(),
                        receive = { takeIncomingWorkout(token) },
                        onOpenCsv = { uri ->
                            navController.navigate(Routes.sharedWorkoutImport(uri.toString())) {
                                popUpTo(entry.destination.id) { inclusive = true }
                            }
                        },
                        onBack = { navController.popBackStack() },
                        onConnections = { navController.navigate(Routes.AI_CONNECTIONS) },
                        onCloudDrafts = { navController.navigate(Routes.WORKOUT_DRAFTS) },
                        onOpenWorkout = { id -> navController.navigate(Routes.riteDetail(id)) { launchSingleTop = true } },
                    )
                }
                connectedAiDestinations(navController, ironvellumApp.mcpRepository) {
                    val backend by com.ironvellum.app.data.cloud.Cloud.config.collectAsStateWithLifecycle()
                    backend != null
                }
                composable(
                    Routes.RECAP,
                    arguments = listOf(navArgument("week") { type = NavType.LongType }),
                ) { entry ->
                    val week = entry.arguments?.getLong("week") ?: 0L
                    RecapScreen(
                        weekEpochDay = week,
                        onBack = { navController.popBackStack() },
                        onShare = { navController.navigate(Routes.recapShare(week)) },
                        onBegin = { id -> navController.navigate(Routes.session(id)) },
                    )
                }
                composable(
                    Routes.RECAP_SHARE,
                    arguments = listOf(navArgument("week") { type = NavType.LongType }),
                ) { entry ->
                    RecapShareScreen(
                        weekEpochDay = entry.arguments?.getLong("week") ?: 0L,
                        onBack = { navController.popBackStack() },
                    )
                }
                composable(
                    Routes.REVIEW,
                    arguments = listOf(navArgument("kind") { type = NavType.StringType }, navArgument("start") { type = NavType.LongType }),
                ) { entry ->
                    val kind = entry.arguments?.getString("kind") ?: "month"
                    val start = entry.arguments?.getLong("start") ?: 0L
                    ReviewScreen(
                        kind = kind,
                        startEpochDay = start,
                        onBack = { navController.popBackStack() },
                        onShare = { navController.navigate(Routes.reviewShare(kind, start)) },
                        onOpenWeek = { week -> navController.navigate(Routes.recap(week)) },
                    )
                }
                composable(
                    Routes.REVIEW_SHARE,
                    arguments = listOf(navArgument("kind") { type = NavType.StringType }, navArgument("start") { type = NavType.LongType }),
                ) { entry ->
                    ReviewShareScreen(
                        kind = entry.arguments?.getString("kind") ?: "month",
                        startEpochDay = entry.arguments?.getLong("start") ?: 0L,
                        onBack = { navController.popBackStack() },
                    )
                }
                composable(Routes.WORKOUT_LOG) {
                    WorkoutLogScreen(
                        onOpenWorkout = { id -> navController.navigate(Routes.workoutDetail(id)) },
                        onBack = { navController.popBackStack() },
                        onSaveWorkout = { id -> navController.navigate(Routes.presetEditor(sourceSessionId = id)) },
                    )
                }
                composable(
                    Routes.WORKOUT_DETAIL,
                    arguments = listOf(navArgument("sessionId") { type = NavType.LongType }),
                ) { entry ->
                    WorkoutDetailScreen(
                        sessionId = entry.arguments?.getLong("sessionId") ?: 0L,
                        onBack = { navController.popBackStack() },
                        onSaveWorkout = { id -> navController.navigate(Routes.presetEditor(sourceSessionId = id)) },
                    )
                }
                composable(
                    Routes.LIFTER,
                    arguments = listOf(
                        navArgument("userId") { type = NavType.StringType },
                        navArgument("name") { type = NavType.StringType; defaultValue = "" },
                    ),
                ) { entry ->
                    LifterScreen(
                        userId = entry.arguments?.getString("userId").orEmpty(),
                        displayName = entry.arguments?.getString("name").orEmpty(),
                        onBack = { navController.popBackStack() },
                        onOpenTrial = { sessionId, ownerId, headline ->
                            navController.navigate(Routes.comments(sessionId, ownerId, headline))
                        },
                    )
                }
                composable(
                    Routes.COMMENTS,
                    arguments = listOf(
                        navArgument("sessionId") { type = NavType.StringType },
                        navArgument("ownerId") { type = NavType.StringType; defaultValue = "" },
                        navArgument("headline") { type = NavType.StringType; defaultValue = "" },
                    ),
                ) { entry ->
                    CommentsScreen(
                        sessionId = entry.arguments?.getString("sessionId").orEmpty(),
                        ownerId = entry.arguments?.getString("ownerId").orEmpty(),
                        headline = entry.arguments?.getString("headline").orEmpty(),
                        onBack = { navController.popBackStack() },
                        onOpenLifter = { userId, name -> navController.navigate(Routes.lifter(userId, name)) },
                    )
                }
            }
            }
        }
        }
        }
    }
}

private val BarHeight = 64.dp

/** How far Train's round button stands above the bar's top rule. */
// 12dp with a 44dp plate puts the raised slot's label on the same line as the other four (20dp icon slots).
private val TrainRise = 12.dp

/**
 * The mockup's dumbbell: a 2dp round-capped stroke on a 24 grid, tinted by the
 * caller like the Material icons beside it.
 */
private val DumbbellIcon: ImageVector = ImageVector.Builder(
    name = "Dumbbell",
    defaultWidth = 24.dp,
    defaultHeight = 24.dp,
    viewportWidth = 24f,
    viewportHeight = 24f,
).addPath(
    pathData = PathParser().parsePathString("M6 8v8M18 8v8M3 10v4M21 10v4M6 12h12").toNodes(),
    stroke = SolidColor(Color.Black),
    strokeLineWidth = 2f,
    strokeLineCap = StrokeCap.Round,
).build()

internal fun NavGraphBuilder.connectedAiDestinations(
    navController: NavController,
    repository: McpRepository,
    configured: @Composable () -> Boolean,
) {
    listOf(Routes.AI_CONNECTIONS, Routes.WORKOUT_DRAFTS).forEach { route ->
        composable(route) {
            McpScreen(
                repository = repository,
                connections = route == Routes.AI_CONNECTIONS,
                configured = configured(),
                onBack = { navController.popBackStack() },
                onSignIn = { navController.navigate(Routes.SIGN_IN) },
                onOpenWorkout = { id -> navController.navigate(Routes.riteDetail(id)) { launchSingleTop = true } },
            )
        }
    }
}

/**
 * Five items spread evenly on a 64dp VaultHigh bar with a 1dp Rune rule. The
 * selected item is an Emerald icon over an Ink label; the rest are InkMuted.
 * Train, in the middle, sits in a round button raised above the bar. The
 * bar's own height includes that rise, so screens above it still clear the
 * button and nothing is clipped.
 */
@Composable
private fun IronvellumBottomBar(
    destinations: List<BottomDestination>,
    currentRoute: String?,
    inboxUnread: Int,
    navController: NavHostController,
) = CappedFontScale { // Five labels share one fixed-height bar the layout is built around: it cannot grow.
    Column(Modifier.fillMaxWidth()) {
        Box(Modifier.fillMaxWidth().height(BarHeight + TrainRise)) {
            Box(
                Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(BarHeight)
                    .background(IronvellumColors.VaultHigh)
                    .drawBehind {
                        drawRect(IronvellumColors.Rune, size = androidx.compose.ui.geometry.Size(size.width, 1.dp.toPx()))
                    },
            )
            Row(
                Modifier.fillMaxSize(),
                horizontalArrangement = Arrangement.SpaceAround,
                verticalAlignment = Alignment.Bottom,
            ) {
                destinations.forEach { destination ->
                    val selected = currentRoute == destination.route
                    val tint = if (selected) IronvellumColors.EmeraldText else IronvellumColors.InkMuted
                    // The dot is the whole signal, so the slot's description
                    // carries the count for a screen reader; with nothing
                    // unread it stays plain "Allies", which is how tests find
                    // the tab.
                    val unreadHere = destination.route == Routes.SOCIAL && inboxUnread > 0
                    val interaction = remember { MutableInteractionSource() }
                    Column(
                        modifier = Modifier
                            .width(64.dp)
                            .height(BarHeight)
                            .then(if (destination.raised) Modifier.offset(y = -TrainRise) else Modifier)
                            .clip(MaterialTheme.shapes.small)
                            .clickable(
                                interactionSource = interaction,
                                // The raised Train slot presses its round button,
                                // not the square slot around it.
                                indication = if (destination.raised) null else InkPressIndication,
                                onClick = {
                                    // Home is the graph start: saving and
                                    // restoring its state would restore the
                                    // stack pushed ON TOP of it (e.g. the
                                    // presets screen), stranding the user.
                                    val isHome = destination.route == Routes.DASHBOARD
                                    navController.navigate(destination.route) {
                                        popUpTo(Routes.DASHBOARD) {
                                            inclusive = isHome
                                            saveState = !isHome
                                        }
                                        launchSingleTop = true
                                        restoreState = !isHome
                                    }
                                },
                            )
                            // Selection is an Emerald icon and an Ink label,
                            // which says nothing to a screen reader.
                            .semantics {
                                role = Role.Tab
                                this.selected = selected
                            },
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        val glyph: @Composable () -> Unit = {
                            Box(Modifier.size(20.dp)) {
                                Icon(
                                    destination.icon,
                                    contentDescription = if (unreadHere) {
                                        com.ironvellum.app.domain.UiText.res(R.string.nav_tab_unread_description, destination.label, inboxUnread).asString()
                                    } else {
                                        destination.label
                                    },
                                    tint = tint,
                                    modifier = Modifier.fillMaxSize(),
                                )
                                if (unreadHere) {
                                    Box(
                                        Modifier
                                            .align(Alignment.TopEnd)
                                            .offset(x = 3.dp, y = (-3).dp)
                                            .size(8.dp)
                                            .clip(DotShape)
                                            .background(IronvellumColors.Ink),
                                    )
                                }
                            }
                        }
                        if (destination.raised) {
                            Box(
                                Modifier
                                    .size(44.dp)
                                    .clip(DotShape)
                                    .background(IronvellumColors.Vault)
                                    .indication(interaction, InkPressIndication)
                                    .inkBorder(IronvellumColors.Rune, DotShape),
                                contentAlignment = Alignment.Center,
                            ) { glyph() }
                        } else {
                            glyph()
                        }
                        Spacer(Modifier.height(3.dp))
                        Text(
                            destination.label,
                            style = MaterialTheme.typography.labelMedium,
                            fontFamily = ChakraPetch,
                            fontSize = 10.sp,
                            lineHeight = 12.sp,
                            color = if (selected) IronvellumColors.Ink else IronvellumColors.InkMuted,
                            // Five slots share one screen width, so the label
                            // never wraps and carries no tracking (labelMedium's
                            // 2sp once clipped the last glyph at 360dp).
                            letterSpacing = 0.sp,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                }
            }
        }
        // The system navigation bar's inset, in the bar's own colour.
        Spacer(
            Modifier
                .fillMaxWidth()
                .windowInsetsBottomHeight(WindowInsets.navigationBars)
                .background(IronvellumColors.VaultHigh),
        )
    }
}

/**
 * Runs [block] once the NavHost has set its graph and the screen is started.
 * The NavHost sits inside Scaffold's content, which is composed at layout time,
 * after the launch effects above have already started, so a quick database
 * answer used to navigate on a controller that had no graph yet. The back stack
 * flow replays its latest entry, so this returns at once on a later call.
 */
internal suspend fun NavController.whenReady(lifecycle: androidx.lifecycle.Lifecycle, block: () -> Unit) {
    currentBackStackEntryFlow.first()
    lifecycle.withStarted(block)
}
