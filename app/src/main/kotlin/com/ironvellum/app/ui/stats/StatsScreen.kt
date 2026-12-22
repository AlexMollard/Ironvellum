package com.ironvellum.app.ui.stats

import com.ironvellum.app.ui.components.bodyFieldText
import androidx.annotation.StringRes
import androidx.compose.ui.res.stringResource
import com.ironvellum.app.data.Lines
import com.ironvellum.app.data.Units
import com.ironvellum.app.data.Words
import com.ironvellum.app.domain.LiftSearch
import com.ironvellum.app.domain.SetRecords
import com.ironvellum.app.domain.UiText
import com.ironvellum.app.ui.components.PickerSearchField
import com.ironvellum.app.ui.asString
import com.ironvellum.app.ui.settings.SettingsSection
import com.ironvellum.app.domain.fmt
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Delete
import androidx.activity.compose.BackHandler
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.foundation.layout.wrapContentHeight
import com.ironvellum.app.ui.components.LedgerContrast
import com.ironvellum.app.ui.components.LedgerSpace
import com.ironvellum.app.ui.components.rememberZoneId
import com.ironvellum.app.domain.MeasurementEntry
import com.ironvellum.app.domain.Measurements
import kotlinx.coroutines.flow.Flow
import com.ironvellum.app.ui.components.InkRowPanel
import com.ironvellum.app.ui.components.InkTextLink
import com.ironvellum.app.ui.components.TabTitle
import com.ironvellum.app.ui.components.IronvellumButton
import com.ironvellum.app.ui.components.IronvellumDialog
import com.ironvellum.app.ui.components.ListRow
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.produceState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.input.KeyboardType
import androidx.lifecycle.viewModelScope
import com.ironvellum.app.ui.components.SectionHeader
import com.ironvellum.app.ui.components.InkListRow
import com.ironvellum.app.ui.components.InkTabbedPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.rememberCoroutineScope
import com.ironvellum.app.ui.components.InkPanel
import com.ironvellum.app.ui.components.TrendChart
import com.ironvellum.app.ui.components.BarChart
import com.ironvellum.app.ui.components.PanelLabel
import com.ironvellum.app.ui.components.StatSize
import com.ironvellum.app.ui.components.StatValue
import com.ironvellum.app.domain.LedgerRange
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.lifecycle.viewmodel.initializer
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.text.style.TextOverflow
import com.ironvellum.app.ui.components.formatDate
import com.ironvellum.app.ui.components.formatBodyValue
import com.ironvellum.app.ui.ironvellumRepository
import com.ironvellum.app.data.Repository
import com.ironvellum.app.domain.BodyLimits
import com.ironvellum.app.domain.BodyStats
import com.ironvellum.app.domain.Loads
import com.ironvellum.app.domain.LoadUnit
import com.ironvellum.app.domain.StatEntry
import com.ironvellum.app.domain.WorkoutSession
import com.ironvellum.app.domain.HealthDay
import com.ironvellum.app.domain.Exercise
import com.ironvellum.app.domain.WeeklyRecap
import com.ironvellum.app.ui.recap.RecapText
import com.ironvellum.app.ui.recap.ReviewText
import com.ironvellum.app.ui.recap.routeKind
import com.ironvellum.app.domain.PeriodReview
import com.ironvellum.app.domain.ReviewSchedule
import com.ironvellum.app.domain.ReviewSummary
import com.ironvellum.app.domain.SessionSet
import com.ironvellum.app.domain.Energy
import com.ironvellum.app.domain.EnergyConfidence
import com.ironvellum.app.domain.EnergyEstimate
import com.ironvellum.app.domain.MeasurementSite
import com.ironvellum.app.domain.STEP_GOAL
import com.ironvellum.app.ui.theme.ChakraPetch
import com.ironvellum.app.ui.theme.inkBorder
import com.ironvellum.app.ui.theme.inkStroke
import com.ironvellum.app.ui.theme.IronvellumColors
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import com.ironvellum.app.ui.theme.IronvellumTracking
import com.ironvellum.app.ui.theme.ironvellumFieldColors
import kotlinx.coroutines.flow.stateIn
import com.ironvellum.app.ui.launchGuarded
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.map
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import com.ironvellum.app.domain.Sex
import com.ironvellum.app.domain.LiftRecord
import com.ironvellum.app.domain.LiftRecords
import androidx.compose.foundation.layout.width
import com.ironvellum.app.ui.components.InfoAction
import com.ironvellum.app.ui.components.InfoChip
import com.ironvellum.app.ui.components.InfoFigure
import com.ironvellum.app.ui.components.InfoFigures
import com.ironvellum.app.ui.components.InfoSheet
import com.ironvellum.app.ui.components.InkDivider
import com.ironvellum.app.domain.Band
import com.ironvellum.app.domain.BandTable
import com.ironvellum.app.domain.BandTone
import com.ironvellum.app.domain.Bands
import com.ironvellum.app.domain.Ledger
import com.ironvellum.app.domain.DecimalInput
import com.ironvellum.app.ui.dashboard.stepsAsOfCaption
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.res.painterResource
import com.ironvellum.app.R
import java.util.Locale
import com.ironvellum.app.ui.components.Term
import com.ironvellum.app.ui.components.TermInfo

/**
 * Bands read as a neutral InkMuted step ramp, low to high: the ink marker says where the reading
 * falls and the band names say what it means, so no band borrows a colour (or a red) for a verdict.
 */
private fun bandColor(index: Int, count: Int): Color =
    IronvellumColors.InkMuted.copy(alpha = if (count <= 1) 0.5f else 0.25f + 0.6f * index / (count - 1))

data class StatsUi(
    /** False until the first real emission: the screen draws nothing rather than flash its empty state. */
    val loaded: Boolean = false,
    val stats: List<StatEntry> = emptyList(),
    val completedDates: Set<LocalDate> = emptySet(),
    val scheduledDays: Set<Int> = emptySet(),
    val sessions: List<WorkoutSession> = emptyList(),
    val healthDays: List<HealthDay> = emptyList(),
    val exercises: Map<Long, Exercise> = emptyMap(),
    /** Sets per session id, so energy estimates can work the real logged work. */
    val sessionSets: Map<Long, List<SessionSet>> = emptyMap(),
    /** Profile-owned height (Settings); null until the lifter sets it once. */
    val profileHeight: Double? = null,
    /** Profile sex: picks the FFMI band table. */
    val sex: Sex = Sex.MALE,
    /** When Health Connect last returned days this process; null until it has. */
    val healthSyncedAtMs: Long? = null,
    val measurements: List<MeasurementEntry> = emptyList(),
)

class StatsViewModel(private val repo: Repository) : ViewModel() {
    // Not a StateFlow: a stateIn with an empty initial value made `ui` emit a
    // "loaded" empty screen before Room had answered.
    private val log: Flow<Triple<List<StatEntry>, List<Pair<WorkoutSession, List<SessionSet>>>, List<HealthDay>>> =
        combine(
            repo.observeStats(),
            repo.observeHistory(),
            repo.observeHealthDays(),
        ) { stats, history, healthDays ->
            Triple(stats, history, healthDays)
        }
    val ui: StateFlow<StatsUi> = combine(
        log,
        repo.observePresets(),
        repo.observeExercises(),
        repo.observeBodyProfile(),
        combine(repo.observeHealthSyncedAt(), repo.observeMeasurements()) { syncedAt, tape -> syncedAt to tape },
    ) { (stats, history, healthDays), presets, exercises, bodyProfile, (syncedAt, tape) ->
        StatsUi(
            loaded = true,
            stats = stats,
            scheduledDays = presets.flatMap { it.weekdays }.toSet(),
            sessions = history.map { it.first }.sortedBy { it.startedAtMs },
            healthDays = healthDays,
            exercises = exercises.associateBy { it.id },
            sessionSets = history.associate { it.first.id to it.second },
            profileHeight = bodyProfile.first,
            sex = bodyProfile.second,
            healthSyncedAtMs = syncedAt,
            measurements = tape,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), StatsUi())

    fun deleteStat(id: Long) {
        viewModelScope.launch { repo.deleteStat(id) }
    }

    fun restoreStat(stat: StatEntry) {
        viewModelScope.launchGuarded("restore ${Words.reading.s}") { repo.restoreStat(stat) }
    }

    fun addStat(weightKg: Double, bodyFatPct: Double?) {
        viewModelScope.launchGuarded("log ${Words.reading.s}") { repo.addStat(weightKg, bodyFatPct) }
    }

    fun syncHealthHistory(days: Int = 90) {
        viewModelScope.launch { repo.syncHealthHistory(days) }
    }
}

/**
 * BODY / TRAINING / DAILY. DAILY, not ACTIVITY: the Train screen's workout history
 * was called the "Activity Log", so one word named both a step count and a
 * training record. BODY, not FRAME: the tab holds the body.
 */
private enum class StatsTab(@StringRes val labelRes: Int) {
    BODY(R.string.stats_tab_body),
    TRAINING(R.string.stats_tab_training),
    DAILY(R.string.stats_tab_daily),
}

/** Panes inside the Ledger. They replace the tabs and answer to Back, so they need no routes. */
private enum class LedgerPage { MAIN, HISTORY, TAPE }

@Composable
fun StatsScreen(
    // No default: a defaulted no-op lets a forgotten nav wiring compile clean,
    // which is how five screens ended up unreachable earlier.
    onOpenMeasurement: (MeasurementSite) -> Unit,
    onOpenWorkout: (Long) -> Unit,
    // A null variation opens the lift on its default page, which is what the finder asks for.
    onOpenLift: (name: String, variation: String?) -> Unit,
    // A past week's recap: the Monday of the week, as an epoch day.
    onOpenRecap: (Long) -> Unit,
    // A month or year review: "month" or "year", and the epoch day its period starts on.
    onOpenReview: (String, Long) -> Unit,
    // Straight to the page that answers: Health Connect, or height on Profile.
    onOpenSettings: (SettingsSection) -> Unit,
    // Body's progress photos row: the pose photos and the week-to-week comparison.
    onOpenPhotos: () -> Unit,
    // Today's "Add reading" opens the weigh-in itself, not just the tab.
    logWeightRequested: Boolean = false,
    onLogWeightServed: () -> Unit = {},
    viewModel: StatsViewModel =
        viewModel(factory = viewModelFactory { initializer { StatsViewModel(ironvellumRepository()) } }),
) {
    val stream by viewModel.ui.collectAsStateWithLifecycle()
    val zone = rememberZoneId()
    val sexUnset by com.ironvellum.app.data.FirstRunPrefs.sexUnsetFlow(androidx.compose.ui.platform.LocalContext.current.applicationContext).collectAsStateWithLifecycle()
    // Sealed days are bucketed here, with the zone the screen is showing, not in
    // the ViewModel with whatever zone was current at the last Room emission.
    val ui = remember(stream, zone) {
        stream.copy(completedDates = stream.sessions.map { trialDay(it, zone) }.toSet())
    }
    val latest = ui.stats.firstOrNull()
    // Everything the lifter chose survives rotation and process death: the
    // dialog, the tab, the pane, the range, the month and each tab's scroll.
    var addBaseline by rememberSaveable { mutableStateOf<Pair<String, Double?>?>(null) }
    fun openAdd() {
        val kg = latest?.weightKg
        addBaseline = (kg?.let { bodyFieldText(Units.amount(it)) } ?: "") to kg
    }
    var drill by rememberSaveable { mutableStateOf<String?>(null) }
    // Saveable, so it carries the open tab through rotation and process death.
    val pager = rememberPagerState { StatsTab.entries.size }
    androidx.compose.runtime.LaunchedEffect(logWeightRequested) {
        if (logWeightRequested) {
            pager.scrollToPage(StatsTab.BODY.ordinal)
            openAdd()
            onLogWeightServed()
        }
    }
    val scope = rememberCoroutineScope()
    // Back walks a sub-tab home before it leaves the screen. Declared first,
    // so any deeper page's own handler below still wins.
    BackHandler(enabled = pager.currentPage != 0) { scope.launch { pager.animateScrollToPage(0) } }
    var pageIndex by rememberSaveable { mutableIntStateOf(0) }
    var rangeIndex by rememberSaveable { mutableIntStateOf(0) }
    var monthsBack by rememberSaveable { mutableIntStateOf(0) }
    var dailyRangeIndex by rememberSaveable { mutableIntStateOf(1) }
    val page = LedgerPage.entries[pageIndex]
    val range = LedgerRange.entries[rangeIndex]
    val bodyScroll = rememberScrollState()
    val trainingScroll = rememberScrollState()
    val dailyScroll = rememberScrollState()
    var lastDeleted by remember { mutableStateOf<StatEntry?>(null) }

    val today = rememberToday(zone)
    // Health Connect trails the watch: pull the last fortnight whenever the Ledger opens.
    androidx.compose.runtime.LaunchedEffect(Unit) { viewModel.syncHealthHistory(14) }

    val ffmiReading = remember(ui.stats, ui.profileHeight) { Ledger.latestFfmi(ui.stats, ui.profileHeight) }

    BackHandler(enabled = page != LedgerPage.MAIN) { pageIndex = 0 }

    when (page) {
        LedgerPage.HISTORY -> WeightHistoryPage(
            stats = ui.stats,
            profileHeight = ui.profileHeight,
            lastDeleted = lastDeleted,
            onDelete = {
                lastDeleted = it
                viewModel.deleteStat(it.id)
            },
            onUndo = {
                lastDeleted?.let(viewModel::restoreStat)
                lastDeleted = null
            },
            onUndoExpired = { lastDeleted = null },
            onBack = { pageIndex = 0 },
        )
        LedgerPage.TAPE -> TapePage(
            entries = ui.measurements,
            onOpenSite = onOpenMeasurement,
            onBack = { pageIndex = 0 },
        )
        LedgerPage.MAIN -> Column(Modifier.fillMaxSize()) {
            Spacer(Modifier.height(12.dp))
            // Only the title: weight is logged on its card, the chronicle lives on Train.
            TabTitle(Lines.ledgerTitle, Modifier.padding(horizontal = LedgerSpace.Gutter))
            Spacer(Modifier.height(8.dp))

            // Pages run edge to edge under the strip, each with its own hoisted scroll.
            InkTabbedPager(
                labels = StatsTab.entries.map { stringResource(it.labelRes) },
                state = pager,
                modifier = Modifier.weight(1f),
                tabsModifier = Modifier.padding(horizontal = LedgerSpace.Gutter),
            ) { index ->
                // Nothing is drawn until Room has answered: an empty state shown for
                // a frame reads as "you have no data".
                if (!ui.loaded) return@InkTabbedPager
                when (StatsTab.entries[index]) {
                    StatsTab.BODY -> BodyTab(
                        ui = ui,
                        today = today,
                        zone = zone,
                        scroll = bodyScroll,
                        range = range,
                        onRange = { rangeIndex = it.ordinal },
                        onDrill = { drill = it },
                        onLogWeight = ::openAdd,
                        onSetHeight = { onOpenSettings(SettingsSection.PROFILE) },
                        sexUnset = sexUnset,
                        onOpenTraining = {
                            scope.launch {
                                // The hoisted scroll is saveable: without this Training reopened mid-page.
                                trainingScroll.scrollTo(0)
                                pager.animateScrollToPage(StatsTab.TRAINING.ordinal)
                            }
                        },
                        onOpenTape = { pageIndex = LedgerPage.TAPE.ordinal },
                        onOpenPhotos = onOpenPhotos,
                        onOpenHistory = { pageIndex = LedgerPage.HISTORY.ordinal },
                    )
                    StatsTab.TRAINING -> TrainingTab(
                        ui = ui,
                        today = today,
                        month = YearMonth.from(today).minusMonths(monthsBack.toLong()),
                        onMonth = { monthsBack = (monthsBack - it).coerceAtLeast(0) },
                        scroll = trainingScroll,
                        onOpenWorkout = onOpenWorkout,
                        onOpenLift = onOpenLift,
                        onOpenRecap = onOpenRecap,
                        onOpenReview = onOpenReview,
                    )
                    StatsTab.DAILY -> ActivityTab(
                        days = ui.healthDays,
                        today = today,
                        syncedAtMs = ui.healthSyncedAtMs,
                        profileHeight = ui.profileHeight,
                        stats = ui.stats,
                        sessions = ui.sessions,
                        sessionSets = ui.sessionSets,
                        exercises = ui.exercises,
                        onOpenSettings = { onOpenSettings(SettingsSection.HEALTH_CONNECT) },
                        scroll = dailyScroll,
                        rangeIndex = dailyRangeIndex,
                        onRange = { dailyRangeIndex = it },
                    )
                }
            }
        }
    }

    addBaseline?.let { (initialWeight, initialWeightKg) ->
        AddStatDialog(
            initialWeight = initialWeight,
            initialWeightKg = initialWeightKg,
            heightCm = ui.profileHeight,
            sex = ui.sex,
            measurements = remember(ui.measurements) {
                Measurements.latest(ui.measurements).mapValues { it.value.valueCm }
            },
            onDismiss = { addBaseline = null },
            onOpenSettings = {
                addBaseline = null
                onOpenSettings(SettingsSection.PROFILE)
            },
            onConfirm = { weight, bf ->
                viewModel.addStat(weight, bf)
                addBaseline = null
            },
        )
    }

    drill?.let { metric ->
        // Kept as (reading, value) pairs so the scrub readout can name each day.
        val readings = ui.stats.sortedBy { it.takenAtMs }.mapNotNull {
            val v = when (metric) {
                "BMI" -> Ledger.bmiOf(it, ui.profileHeight)
                else -> Ledger.ffmiOf(it, ui.profileHeight)
            }
            v?.let { value -> it to value }
        }
        val series = readings.map { it.second }
        val current = series.lastOrNull()
        val isBmi = metric == "BMI"
        StatDrillSheet(
            metric = metric,
            table = if (isBmi) Bands.BMI else Bands.ffmi(ui.sex),
            series = series,
            seriesDates = readings.map { formatDate(it.first.takenAtMs, "d MMM") },
            seriesAtMs = readings.map { it.first.takenAtMs },
            current = current,
            asOf = if (isBmi) null else ffmiReading?.let { formatDate(it.takenAtMs, "d MMM yyyy") },
            onDismiss = { drill = null },
        )
    }
}

/**
 * Type a movement's name, tap it, land on its progress page. The PR board below is a glance at the eight lifts
 * trained most recently, so it cannot be the way to an older lift; this reaches every exercise.
 */
@Composable
private fun LiftFinder(ui: StatsUi, onOpenLift: (name: String, variation: String?) -> Unit) {
    var query by rememberSaveable { mutableStateOf("") }
    val loggedIds = remember(ui.sessionSets) { ui.sessionSets.values.flatten().filter { it.done }.map { it.exerciseId }.toSet() }
    val result = remember(query, ui.exercises, loggedIds) { LiftSearch.find(query, ui.exercises.values, loggedIds) }
    Column(verticalArrangement = Arrangement.spacedBy(LedgerSpace.Panel)) {
        PickerSearchField(query, { query = it }, stringResource(R.string.stats_lift_search_label))
        if (query.isNotBlank() && result.isEmpty) {
            Text(Lines.noExerciseMatching(query.trim()), style = MaterialTheme.typography.bodySmall, color = IronvellumColors.InkMuted)
        }
        LiftFinderRows(R.string.stats_lift_search_logged, result.logged, logged = true, onOpenLift)
        LiftFinderRows(R.string.stats_lift_search_all, result.rest, logged = false, onOpenLift)
    }
}

@Composable
private fun LiftFinderRows(
    @StringRes title: Int,
    rows: List<Exercise>,
    logged: Boolean,
    onOpenLift: (name: String, variation: String?) -> Unit,
) {
    if (rows.isEmpty()) return
    InkRowPanel(Modifier.fillMaxWidth()) {
        PanelLabel(stringResource(title), Modifier.padding(start = 16.dp, top = 8.dp))
        rows.forEachIndexed { i, exercise ->
            if (i > 0) InkDivider()
            val group = exercise.muscleGroup.displayName
            ListRow(
                label = exercise.name,
                subline = if (logged) group else stringResource(R.string.stats_lift_search_unlogged, group),
                onClickLabel = stringResource(R.string.stats_lift_open, exercise.name),
                onClick = { onOpenLift(exercise.name, null) },
            )
        }
    }
}

/**
 * Each lift's best estimated one-rep max, one row each. The number is the Epley estimate of the
 * marked load (a pull-up's ADDED kilos), so it is comparable with itself over time, not with a
 * bodyweight-inclusive table; the (i) explains it once instead of every visit repeating it.
 * Gold appears only on a row whose peak was set in the last fortnight.
 */
@Composable
private fun LiftRecordsPanel(records: List<LiftRecord>, nowMs: Long, onOpenLift: (name: String, variation: String) -> Unit) {
    InkRowPanel(Modifier.fillMaxWidth()) {
        Row(Modifier.padding(start = 16.dp, end = 4.dp, top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            PanelLabel(UiText.themed(R.string.stats_lift_peaks_label, R.string.stats_lift_peaks_label__t).asString(), Modifier.weight(1f))
            TermInfo(Term.ONE_REP_MAX)
        }
        if (records.isEmpty()) {
            Text(
                stringResource(R.string.stats_lift_board_empty),
                style = MaterialTheme.typography.bodySmall,
                color = IronvellumColors.InkMuted,
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
            )
        }
        records.forEachIndexed { i, record ->
            if (i > 0) InkDivider()
            // The board is a glance; the lift's whole history is on Exercises.
            val change = record.deltaKg?.let {
                val signed = Ledger.signed(Units.amount(it, record.name), Units.nameFor(record.name))
                val equivalent = Units.equivalent(it, Units.forExercise(record.name))?.let { text ->
                    when {
                        signed.startsWith("+") -> text.replaceFirst("(", "(+")
                        else -> text.replaceFirst("(-", "(\u2212")
                    }
                }
                stringResource(R.string.stats_change_90d, if (equivalent == null) signed else "$signed $equivalent")
            }
            val fresh = LiftRecords.isFresh(record, nowMs)
            ListRow(
                label = record.label,
                value = Units.fixed(record.bestE1rmKg, 1, record.name),
                subline = if (fresh) {
                    val newTag = UiText.themed(R.string.stats_lift_new_peak, R.string.stats_lift_new_peak__t).asString()
                    change?.let { stringResource(R.string.stats_join, newTag, it) } ?: newTag
                } else {
                    change
                },
                sublineColor = if (fresh) IronvellumColors.SovereignGold else IronvellumColors.InkMuted,
                onClickLabel = stringResource(R.string.stats_lift_open, record.label),
                onClick = { onOpenLift(record.name, record.variation) },
            )
        }
        // Said once for the board, not on every row that lacks a change.
        if (records.any { it.deltaKg == null }) {
            Text(
                stringResource(R.string.stats_lift_change_hint),
                style = MaterialTheme.typography.bodySmall,
                color = IronvellumColors.InkMuted,
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp, top = 4.dp),
            )
        }
    }
}

/** How many past weeks the Recaps list holds: enough to reach last week's and the ones before, short enough to leave the calendar on screen. */
private const val RECAP_WEEKS = 4

/** The recaps of the most recent finished weeks that had workouts, newest first. The plan does not change a week's figures, so none is read. */
private fun pastRecaps(ui: StatsUi, today: LocalDate): List<WeeklyRecap> {
    val zone = ZoneId.systemDefault()
    val thisWeek = WeeklyRecap.weekStartOf(today)
    val history = ui.sessions.map { it to ui.sessionSets[it.id].orEmpty() }
    return ui.completedDates
        .map { WeeklyRecap.weekStartOf(it) }
        .filter { it.isBefore(thisWeek) }
        .distinct()
        .sortedDescending()
        .take(RECAP_WEEKS)
        .map { WeeklyRecap.build(history, ui.exercises, SetRecords.bodyweightLookup(ui.stats), emptyList(), it, today, zone) }
}

/** The finished months and years with workouts, newest first, each with its three figures: the review rows of the Recaps list. */
private fun pastReviews(ui: StatsUi, today: LocalDate): List<ReviewSummary> {
    val zone = ZoneId.systemDefault()
    val history = ui.sessions.map { it to ui.sessionSets[it.id].orEmpty() }
    return ReviewSchedule.listed(ui.completedDates, today).map { PeriodReview.summary(history, ui.exercises, SetRecords.bodyweightLookup(ui.stats), it, zone) }
}

/** The latest finished weeks' recaps, so the Sunday notification is never the only way back to one, and the reviews of finished months and years above them. */
@Composable
internal fun RecapsPanel(reviews: List<ReviewSummary>, recaps: List<WeeklyRecap>, onOpenRecap: (Long) -> Unit, onOpenReview: (String, Long) -> Unit) {
    InkRowPanel(Modifier.fillMaxWidth()) {
        PanelLabel(stringResource(R.string.recap_list_title), Modifier.padding(start = 16.dp, top = 8.dp))
        reviews.forEachIndexed { i, review ->
            if (i > 0) InkDivider()
            ListRow(
                label = ReviewText.named(review.period),
                subline = ReviewText.listLine(review).asString(),
                onClickLabel = stringResource(R.string.review_open_description),
                onClick = { onOpenReview(review.period.routeKind, review.period.from.toEpochDay()) },
            )
        }
        if (reviews.isNotEmpty() && recaps.isNotEmpty()) InkDivider()
        recaps.forEachIndexed { i, recap ->
            if (i > 0) InkDivider()
            ListRow(
                label = stringResource(R.string.recap_week_of, RecapText.shortRange(recap.weekStart, recap.weekEnd)),
                subline = RecapText.summary(recap, withVolumeWord = true).asString(),
                onClickLabel = stringResource(R.string.recap_open_description),
                onClick = { onOpenRecap(recap.weekStart.toEpochDay()) },
            )
        }
    }
}

/**
 * TRAINING: the calendar leads (the owner opens this tab to see whether he
 * trained), then the records board, then the per-trial strength line, then the
 * door to the full chronicle. One column, panels [LedgerSpace.Panel] apart.
 */
@Composable
private fun TrainingTab(
    ui: StatsUi,
    today: LocalDate,
    month: YearMonth,
    onMonth: (Int) -> Unit,
    scroll: androidx.compose.foundation.ScrollState,
    onOpenWorkout: (Long) -> Unit,
    onOpenLift: (name: String, variation: String?) -> Unit,
    onOpenRecap: (Long) -> Unit,
    onOpenReview: (String, Long) -> Unit,
) {
    val nowMs = remember(today) { System.currentTimeMillis() }
    val recaps = remember(ui.sessions, ui.sessionSets, ui.exercises, ui.stats, today) { pastRecaps(ui, today) }
    // Whole months and years of history: read off the main thread, and the rows join the list when they land.
    val reviews by produceState(emptyList<ReviewSummary>(), ui.sessions, ui.sessionSets, ui.exercises, ui.stats, today) {
        value = withContext(Dispatchers.Default) { pastReviews(ui, today) }
    }
    val records = remember(ui.sessions, ui.sessionSets, ui.exercises, ui.stats, today) {
        LiftRecords.board(ui.sessions, ui.sessionSets, ui.exercises, SetRecords.bodyweightLookup(ui.stats), nowMs)
    }
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(scroll)
            .padding(horizontal = LedgerSpace.Gutter),
        verticalArrangement = Arrangement.spacedBy(LedgerSpace.Panel),
    ) {
        Spacer(Modifier.height(LedgerSpace.Panel))
        LiftFinder(ui, onOpenLift)
        if (recaps.isNotEmpty() || reviews.isNotEmpty()) RecapsPanel(reviews, recaps, onOpenRecap, onOpenReview)
        TrainingCalendar(
            sessions = ui.sessions,
            completedDates = ui.completedDates,
            scheduledDays = ui.scheduledDays,
            month = month,
            today = today,
            onMonth = onMonth,
            onOpenTrial = onOpenWorkout,
        )

        if (ui.sessions.isNotEmpty()) LiftRecordsPanel(records, nowMs, onOpenLift)

        InkPanel(Modifier.fillMaxWidth()) {
            PanelLabel(UiText.themed(R.string.stats_strength_label, R.string.stats_strength_label__t).asString())
            // 0 means "not scored" (no bodyweight existed yet), not a collapse
            // in strength - plotting it dropped the line to the floor.
            val scored = ui.sessions.filter { it.strengthScore > 0 }
            val scores = scored.map { it.strengthScore.toDouble() }
            if (scores.size >= 2) {
                Spacer(Modifier.height(8.dp))
                fun day(i: Int) = formatDate(scored[i].completedAtMs ?: scored[i].startedAtMs, "d MMM")
                TrendChart(
                    scores,
                    color = IronvellumColors.Emerald,
                    fromZero = false,
                    startLabel = day(0),
                    endLabel = day(scored.lastIndex),
                    valueText = { Words.text(UiText.res(R.string.stats_strength_value, "%.0f".fmt(it))) },
                    dateText = ::day,
                    atMs = scored.map { it.completedAtMs ?: it.startedAtMs },
                    averageText = { Math.round(it).toString() },
                    smooth = false,
                )
                ChartCaption(
                    UiText.themedPlural(
                        R.plurals.stats_strength_caption,
                        R.plurals.stats_strength_caption__t,
                        scores.size,
                        scores.max().toInt(),
                        scores.size,
                    ).asString(),
                )
            } else if (scores.size == 1) {
                ChartCaption(UiText.themed(R.string.stats_strength_one, R.string.stats_strength_one__t, scores.first().toInt()).asString())
            } else if (ui.sessions.isEmpty()) {
                ChartCaption(UiText.themed(R.string.stats_strength_none, R.string.stats_strength_none__t).asString())
            } else {
                ChartCaption(UiText.themed(R.string.stats_strength_unscored, R.string.stats_strength_unscored__t).asString())
            }
        }

        Spacer(Modifier.height(LedgerSpace.Section))
    }
}

@Composable
private fun StatDrillSheet(
    metric: String,
    table: BandTable,
    series: List<Double>,
    seriesDates: List<String>,
    seriesAtMs: List<Long>,
    current: Double?,
    asOf: String?,
    onDismiss: () -> Unit,
) {
    val bands = table.bands
    val category = current?.let { Bands.categoryOf(table, it) }

    InfoSheet(
        title = metric,
        onDismiss = onDismiss,
        chips = listOfNotNull(category?.let { InfoChip(it, IronvellumColors.Ink) }),
        summary = current?.let { value ->
            {
                StatValue(formatBodyValue(value), size = StatSize.Tile)
                Spacer(Modifier.height(10.dp))
                BandBar(
                    value = value,
                    bands = bands,
                    scaleMax = table.scaleMax,
                    description = stringResource(
                        R.string.stats_drill_description,
                        metric,
                        formatBodyValue(value),
                        category.orEmpty(),
                        bands.indices.joinToString("; ") { "${bands[it].label} ${Bands.rangeText(table, it)}" },
                    ),
                )
            }
        },
        actions = listOf(InfoAction(stringResource(R.string.stats_drill_close), onDismiss, quiet = true)),
    ) {
        if (current == null) {
            text(null, Words.text(UiText.themed(R.string.stats_drill_blank, R.string.stats_drill_blank__t)), IronvellumColors.InkMuted)
            return@InfoSheet
        }
        // One caps label for the sheet (BANDS); the chart and the note need none.
        section(null) {
            if (series.size >= 2) {
                TrendChart(
                    series,
                    color = IronvellumColors.Emerald,
                    fromZero = false,
                    recordMarker = false,
                    valueText = { "$metric ${formatBodyValue(it)}" },
                    dateText = { seriesDates[it] },
                    atMs = seriesAtMs,
                    surface = IronvellumColors.VaultHigh,
                )
                ChartCaption(
                    UiText.themedPlural(R.plurals.stats_drill_count, R.plurals.stats_drill_count__t, series.size).asString(),
                )
            } else {
                ChartCaption(UiText.themed(R.string.stats_chart_two_readings, R.string.stats_chart_two_readings__t).asString())
            }
        }
        rows(Words.text(UiText.res(R.string.stats_drill_bands_label)), bands.indices.map { i -> bands[i].label to Bands.rangeText(table, i) }, collapseAfter = 6)
        val about = listOfNotNull(
            asOf?.let { Words.text(UiText.themed(R.string.stats_drill_from_reading, R.string.stats_drill_from_reading__t, it)) },
            table.note,
        ).joinToString(" ")
        if (about.isNotEmpty()) text(null, about, IronvellumColors.InkMuted)
    }
}

@Composable
private fun BandBar(value: Double, bands: List<Band>, scaleMax: Double, description: String) {
    Canvas(Modifier.fillMaxWidth().height(18.dp).semantics { contentDescription = description }) {
        var low = 0.0
        bands.forEachIndexed { index, band ->
            val start = (low / scaleMax * size.width).toFloat()
            val end = (band.upTo.coerceAtMost(scaleMax) / scaleMax * size.width).toFloat()
            drawRect(color = bandColor(index, bands.size), topLeft = Offset(start, 0f), size = androidx.compose.ui.geometry.Size(end - start, size.height))
            low = band.upTo.coerceAtMost(scaleMax)
        }
        val markerX = (value / scaleMax * size.width).toFloat().coerceIn(0f, size.width)
        // Where the reading falls on the scale: struck by hand, not ruled.
        inkStroke(
            from = Offset(markerX, -6f),
            to = Offset(markerX, size.height + 6f),
            color = IronvellumColors.Ink,
            widthPx = 3.dp.toPx(),
        )
    }
}

@Composable
private fun ChartCaption(text: String) {
    Spacer(Modifier.height(4.dp))
    Text(text, style = MaterialTheme.typography.bodySmall, color = IronvellumColors.InkMuted)
}


/** Keep digits and one separator; a comma is accepted and read as a point. */
private fun decimalInput(raw: String): String = DecimalInput.sanitize(raw, maxDecimals = 1, maxLength = 6)

@Composable
private fun AddStatDialog(
    initialWeight: String,
    initialWeightKg: Double?,
    heightCm: Double?,
    sex: Sex,
    measurements: Map<MeasurementSite, Double>,
    onDismiss: () -> Unit,
    onOpenSettings: () -> Unit,
    onConfirm: (Double, Double?) -> Unit,
) {
    // Saveable so a half-entered weigh-in survives rotation/process death; the
    // prefills are initial values only — restored user input wins over them.
    val weight = rememberSaveable { mutableStateOf(initialWeight) }
    val bodyFat = rememberSaveable { mutableStateOf("") }
    val bfValue = Ledger.parseDecimal(bodyFat.value)
    // Bounded, not merely positive: a typo'd body fat of 500 used to reach
    // Katch-McArdle and show a negative resting burn as fact.
    val validWeight = BodyLimits.readWeight(weight.value, Units.current) == BodyLimits.Reading.VALID
    // Typed text that does not read as a number is invalid, never "no body fat".
    val validBodyFat = Ledger.bodyFatTextValid(bodyFat.value)
    fun loggedWeightKg(): Double = weightKgForLog(weight.value, initialWeight, initialWeightKg, Units.current)
    // Estimator state: prefill the tapes from the lifter's latest measurements.
    var showEstimator by rememberSaveable { mutableStateOf(false) }
    val neck = rememberSaveable { mutableStateOf(measurements[MeasurementSite.NECK]?.let { bodyFieldText(it) } ?: "") }
    val waist = rememberSaveable { mutableStateOf(measurements[MeasurementSite.WAIST]?.let { bodyFieldText(it) } ?: "") }
    val hips = rememberSaveable { mutableStateOf(measurements[MeasurementSite.HIPS]?.let { bodyFieldText(it) } ?: "") }
    val estimate = if (showEstimator) BodyStats.estimateBodyFatNavy(
        sex, heightCm ?: 0.0,
        Ledger.parseDecimal(neck.value) ?: 0.0,
        Ledger.parseDecimal(waist.value) ?: 0.0,
        Ledger.parseDecimal(hips.value),
    ) else null

    IronvellumDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.ledger_log_weight_button)) },
        text = {
            // The dialog body scrolls: with the estimator open and the keyboard up the
            // buttons used to sit below the fold. Never nest a second scroll in here.
            Column(
                Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                // A rejected figure used to do nothing at all: the primary greyed
                // out with no reason given, so a mistyped weight read as a
                // broken button. Say which bound was missed, and only once
                // something has actually been typed.
                OutlinedTextField(
                    shape = MaterialTheme.shapes.small,
                    colors = ironvellumFieldColors(),
                    value = weight.value,
                    onValueChange = { weight.value = decimalInput(it) },
                    label = { Text(stringResource(R.string.stats_add_weight_label, Units.name)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next),
                    isError = weight.value.isNotBlank() && !validWeight,
                    supportingText = if (weight.value.isNotBlank() && !validWeight) {
                        { Text(stringResource(R.string.stats_add_weight_error, *BodyLimits.weightEnds(Units.current).toTypedArray(), Units.name)) }
                    } else {
                        null
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    shape = MaterialTheme.shapes.small,
                    colors = ironvellumFieldColors(),
                    value = bodyFat.value,
                    onValueChange = { bodyFat.value = decimalInput(it) },
                    label = { Text(stringResource(R.string.stats_add_body_fat_label)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done),
                    // The buttons can sit under the keyboard: its own Done key logs the reading.
                    keyboardActions = KeyboardActions(
                        onDone = { if (validWeight && validBodyFat) onConfirm(loggedWeightKg(), bfValue) },
                    ),
                    isError = bodyFat.value.isNotBlank() && !validBodyFat,
                    supportingText = if (bodyFat.value.isNotBlank() && !validBodyFat) {
                        { Text(stringResource(R.string.stats_add_body_fat_error, BodyLimits.BODY_FAT_PCT.start.toInt(), BodyLimits.BODY_FAT_PCT.endInclusive.toInt())) }
                    } else {
                        null
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
                if (heightCm == null || heightCm <= 0.0) {
                    // BMI/FFMI need it, but logging must not demand it every
                    // time. The link opens Profile directly, which is otherwise
                    // two tabs and a gear away from this dialog.
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            stringResource(R.string.stats_add_height_hint),
                            style = MaterialTheme.typography.bodySmall,
                            color = IronvellumColors.InkMuted,
                            modifier = Modifier.weight(1f),
                        )
                        InkTextLink(stringResource(R.string.stats_add_set_height), onOpenSettings)
                    }
                }
                InkTextLink(
                    stringResource(if (showEstimator) R.string.stats_add_hide_estimator else R.string.stats_add_show_estimator),
                    { showEstimator = !showEstimator },
                )
                if (showEstimator) {
                    // US Navy circumference method, pre-filled from the latest
                    // measurements the lifter already logged.
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            stringResource(if (sex == Sex.FEMALE) R.string.stats_add_navy_female else R.string.stats_add_navy_male),
                            style = MaterialTheme.typography.bodySmall,
                            color = IronvellumColors.InkMuted,
                            modifier = Modifier.weight(1f),
                        )
                        TermInfo(Term.NAVY_TAPE)
                    }
                    listOf(stringResource(R.string.stats_add_neck_label) to neck, stringResource(R.string.stats_add_waist_label) to waist).forEach { (label, field) ->
                        OutlinedTextField(
                            shape = MaterialTheme.shapes.small,
                            colors = ironvellumFieldColors(),
                            value = field.value,
                            onValueChange = { field.value = decimalInput(it) },
                            label = { Text(label) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    if (sex == Sex.FEMALE) {
                        OutlinedTextField(
                            shape = MaterialTheme.shapes.small,
                            colors = ironvellumFieldColors(),
                            value = hips.value,
                            onValueChange = { hips.value = decimalInput(it) },
                            label = { Text(stringResource(R.string.stats_add_hips_label)) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    // An estimate outside the allowed range (Navy can go negative) cannot be used.
                    val usable = estimate != null && Ledger.bodyFatTextValid(estimate.toInt().toString())
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            estimate?.let {
                                if (usable) {
                                    stringResource(R.string.stats_add_estimate, it.toInt())
                                } else {
                                    stringResource(R.string.stats_add_estimate_out_of_range)
                                }
                            } ?: stringResource(R.string.stats_add_tapes_incomplete),
                            style = MaterialTheme.typography.bodySmall,
                            color = IronvellumColors.InkMuted,
                            modifier = Modifier.weight(1f),
                        )
                        InkTextLink(
                            stringResource(R.string.stats_add_use),
                            enabled = usable,
                            onClick = {
                                estimate?.let {
                                    bodyFat.value = it.toInt().toString()
                                    showEstimator = false
                                }
                            },
                        )
                    }
                }
            }
        },
        dismissButton = { IronvellumButton(label = stringResource(R.string.common_cancel), onClick = onDismiss, quiet = true) },
        // The dialog frame shows this as the green text button; it is still the one primary here.
        confirmButton = {
            IronvellumButton(
                label = stringResource(R.string.ledger_log_chip),
                onClick = { onConfirm(loggedWeightKg(), bfValue) },
                enabled = validWeight && validBodyFat,
            )
        },
    )
}
internal fun weightKgForLog(text: String, initialText: String, initialKg: Double?, unit: LoadUnit): Double =
    if (initialKg != null && text == initialText) initialKg
    else Loads.toKg(Ledger.parseDecimal(text) ?: 0.0, unit)

/** Today's date, refreshed on resume and at midnight so the windows below never go stale. */
@Composable
private fun rememberToday(zone: ZoneId): LocalDate {
    var today by remember { mutableStateOf(LocalDate.now(zone)) }
    androidx.compose.runtime.LaunchedEffect(today, zone) {
        today = LocalDate.now(zone)
        val untilMidnight = java.time.Duration.between(
            java.time.ZonedDateTime.now(zone),
            today.plusDays(1).atStartOfDay(zone),
        ).toMillis()
        kotlinx.coroutines.delay(untilMidnight.coerceAtLeast(1_000L) + 1_000L)
        today = LocalDate.now(zone)
    }
    val owner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    androidx.compose.runtime.DisposableEffect(owner, zone) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME) today = LocalDate.now(zone)
        }
        owner.lifecycle.addObserver(observer)
        onDispose { owner.lifecycle.removeObserver(observer) }
    }
    return today
}
