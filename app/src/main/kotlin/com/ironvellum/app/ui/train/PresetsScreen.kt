package com.ironvellum.app.ui.train

import com.ironvellum.app.domain.fmt
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.material.icons.filled.Remove
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.ui.graphics.compositeOver
import com.ironvellum.app.ui.theme.inkBorder
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.LiveRegionMode
import com.ironvellum.app.ui.components.InkIconButton
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.FitnessCenter
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.OutlinedTextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.foundation.layout.wrapContentHeight
import com.ironvellum.app.ui.components.SettingsSwitchRow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.ironvellum.app.R
import com.ironvellum.app.data.Repository
import com.ironvellum.app.data.Units
import com.ironvellum.app.data.Words
import com.ironvellum.app.domain.DayNames
import com.ironvellum.app.domain.PresetEntry
import com.ironvellum.app.domain.Muscle
import com.ironvellum.app.domain.PlannedPreset
import com.ironvellum.app.domain.MesocycleRules
import com.ironvellum.app.domain.Progression
import com.ironvellum.app.domain.MesocycleStatus
import com.ironvellum.app.domain.WeeklyPrescription
import com.ironvellum.app.domain.ProgramRules
import com.ironvellum.app.domain.RoutineCode
import com.ironvellum.app.domain.SessionClock
import com.ironvellum.app.domain.TrainFocus
import com.ironvellum.app.domain.TrainingFocus
import com.ironvellum.app.domain.UiText
import com.ironvellum.app.domain.VolumeLevel
import com.ironvellum.app.domain.TrainingProgram
import com.ironvellum.app.domain.WorkoutPreset
import com.ironvellum.app.ui.asString
import com.ironvellum.app.ui.components.InkChip
import com.ironvellum.app.ui.components.InkDivider
import com.ironvellum.app.ui.components.InkPanel
import com.ironvellum.app.ui.components.InkRowPanel
import com.ironvellum.app.ui.components.IronvellumButton
import com.ironvellum.app.ui.components.IronvellumDialog
import com.ironvellum.app.ui.components.ListRow
import com.ironvellum.app.ui.components.ListRowHeight
import com.ironvellum.app.ui.components.SectionHeader
import com.ironvellum.app.ui.components.formatDate
import com.ironvellum.app.ui.program.MusclesNowCard
import com.ironvellum.app.ui.program.MuscleCoverageViewModel
import com.ironvellum.app.ui.program.MuscleFatigueViewModel
import com.ironvellum.app.ui.program.rememberDismissedHeavy
import com.ironvellum.app.ui.program.weekLine
import com.ironvellum.app.ui.program.MusclesView
import com.ironvellum.app.ui.dashboard.trialLength
import com.ironvellum.app.ui.ironvellumRepository
import com.ironvellum.app.ui.launchGuarded
import com.ironvellum.app.domain.SessionOverride
import com.ironvellum.app.ui.program.toPlanned
import com.ironvellum.app.ui.theme.ChakraPetch
import com.ironvellum.app.ui.theme.IronvellumColors
import com.ironvellum.app.ui.theme.IronvellumTracking
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class TrainUi(
    val presets: List<WorkoutPreset> = emptyList(),
    val programs: List<TrainingProgram> = emptyList(),
    val history: List<Pair<com.ironvellum.app.domain.WorkoutSession, List<com.ironvellum.app.domain.SessionSet>>> = emptyList(),
    /** Scheduled presets (or all of them), in planned form, for the coverage card. */
    val plannedPresets: List<PlannedPreset> = emptyList(),
    val tier: VolumeLevel = VolumeLevel.LOW,
    val focus: TrainingFocus = TrainingFocus.MUSCLE,
    val priorities: Set<com.ironvellum.app.domain.Muscle> = emptySet(),
    /** The lifter's own seconds per set; times the card estimates. */
    val pace: SessionClock.Pace = SessionClock.Pace(),
    val exercises: List<com.ironvellum.app.domain.Exercise> = emptyList(),
)

class PresetsViewModel(
    private val repo: Repository,
    private val appContext: android.content.Context,
) : ViewModel() {

    /** What she last told the generator; when present it outranks the
     *  history/profile guesses, which said "beginner, strength" minutes
     *  after she accepted an INTERMEDIATE / MUSCLE week. */
    private val savedAnswers = com.ironvellum.app.data.ProgramAnswersStore.get(appContext)
    val deloadWeek = repo.deloadWeekEnabled

    init { repo.refreshDeloadWeek() }

    fun setDeloadWeek(enabled: Boolean) = repo.setDeloadWeek(enabled)

    fun refreshDeloadWeek() = repo.refreshDeloadWeek()

    /** Training age is derived once, not per emission; it only grows. */
    private val tierFlow = flow {
        emit(
            savedAnswers?.volume
                ?: ProgramRules.suggestVolume(repo.firstSessionEpochDay(), LocalDate.now().toEpochDay()),
        )
    }
    private val presetsAndPrograms = combine(repo.observePresets(), repo.observePrograms()) { presets, programs -> presets to programs }


    val ui: StateFlow<TrainUi> = combine(
        presetsAndPrograms, repo.observeHistory(), repo.observeProfile(), tierFlow, repo.observeExercises(),
    ) { (presets, programs), history, profile, tier, exercises ->
        val routine = presets.filter { it.weekdays.isNotEmpty() }.ifEmpty { presets }
        TrainUi(
            presets = weekOrder(presets),
            programs = programs,
            history = history,
            plannedPresets = routine.flatMap { preset ->
                preset.weekdays.ifEmpty { setOfNotNull(preset.scheduledDay) }.map { day -> preset.toPlanned().copy(scheduledDay = day) }
            },
            tier = tier,
            focus = SessionClock.focusFor(savedAnswers?.focus, profile?.trainingMode),
            priorities = savedAnswers?.priorities.orEmpty().flatMap { it.muscles }.toSet(),
            pace = SessionClock.pace(history) { exercises.firstOrNull { exercise -> exercise.id == it.exerciseId }?.metric },
            exercises = exercises,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), TrainUi())

    /** The catalogue, for the exercise sheet a rite's movement opens. */
    val exercises: StateFlow<List<com.ironvellum.app.domain.Exercise>> = repo.observeExercises()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** The unfinished session: its preset's button reads Continue. */
    val live: StateFlow<com.ironvellum.app.domain.WorkoutSession?> = repo.observeLiveSession()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun begin(presetId: Long, onStarted: (Long) -> Unit, deload: Boolean = false, fullStrength: Boolean = false) {
        viewModelScope.launchGuarded("begin ${Words.rite.s}") {
            onStarted(repo.startSessionFromPreset(presetId, SessionOverride(deload = deload, entries = emptyMap(), fullStrength = fullStrength)))
        }
    }

    /** What beginning [presetId] now would lighten, by entry id; null when it would begin at full strength. */
    suspend fun deloadPreview(presetId: Long): Map<Long, PresetEntry>? = repo.deloadPreview(presetId)

    fun beginQuick(onStarted: (Long) -> Unit) {
        viewModelScope.launch { onStarted(repo.startFreeformSession(Words.openTrial.c)) }
    }

    fun shareRoutine(onRefused: (String) -> Unit, onCode: (String) -> Unit) {
        viewModelScope.launchGuarded("share ${Words.cycle.s}") {
            val routine = repo.sharedRoutine()
            val refusal = RoutineCode.shareRefusal(routine)
            if (refusal != null) onRefused(refusal) else onCode(RoutineCode.encode(routine))
        }
    }

    /** The write is one transaction, so a failure leaves the routine as it was. */
    fun importRoutine(workouts: List<RoutineCode.SharedWorkout>, replace: Boolean, onDone: (String) -> Unit) {
        viewModelScope.launch {
            val summary = runCatching { importSummary(appContext, repo.importSharedRoutine(workouts, replace), replace) }
                .getOrElse { UiText.res(R.string.presets_import_failed).asString(appContext) }
            onDone(summary)
        }
    }

    fun activateProgram(id: Long) = viewModelScope.launchGuarded("activate program") { repo.activateTrainingProgram(id) }
    fun createProgram(name: String, onDone: () -> Unit) = viewModelScope.launchGuarded("create program") {
        repo.createTrainingProgram(name)
        onDone()
    }

    fun configureMesocycle(programId: Long, weeks: Int, deloadWeeks: Set<Int>, prescriptions: List<WeeklyPrescription>, onDone: () -> Unit) = viewModelScope.launchGuarded("configure mesocycle") {
        if (repo.configureMesocycle(programId, weeks, deloadWeeks, prescriptions)) onDone()
    }

    fun restartMesocycle(programId: Long, onDone: () -> Unit) = viewModelScope.launchGuarded("restart mesocycle") {
        if (repo.restartMesocycle(programId)) onDone()
    }

    fun clearMesocycle(programId: Long, onDone: () -> Unit) = viewModelScope.launchGuarded("clear mesocycle") {
        if (repo.clearMesocycle(programId)) onDone()
    }
}

/**
 * The board in week order: Mon..Sun by scheduled day, unscheduled workouts
 * last. Stable, so ties keep the incoming (by-name) order.
 */
internal fun weekOrder(presets: List<WorkoutPreset>): List<WorkoutPreset> =
    presets.sortedBy { it.weekdays.minOrNull() ?: Int.MAX_VALUE }

/** "MON": the weekday's short name in capitals, blank for a number that is no weekday. */
internal fun dayLabel(day: Int): String = DayNames.short(day)?.uppercase().orEmpty()
internal fun dayLabel(days: Set<Int>): String = days.sorted().joinToString(" · ") { dayLabel(it) }.ifEmpty { "—" }

/** "82.5 kg", or "BW" for no load (null or 0): the shared load formatter, so every caller spaces and words it alike. */
internal fun formatKg(kg: Double?): String = Units.label(kg)
internal fun formatKg(kg: Double?, exerciseName: String): String = Units.label(kg, exerciseName = exerciseName)

@Composable
fun PresetsScreen(
    onOpenRite: (Long) -> Unit,
    onNew: () -> Unit,
    onGenerate: (mode: String, presetId: Long?) -> Unit,
    onStartSession: (Long) -> Unit,
    onQuickSession: (Long) -> Unit,
    onOpenExercises: () -> Unit,
    onOpenLog: () -> Unit,
    onOpenMuscles: (MusclesView) -> Unit,
    onOpenWorkout: (Long) -> Unit = {},
    draftEntry: @Composable () -> Unit = {},
    // Each rise opens the programs sheet from Train's title row; null keeps the chip on this page instead.
    programsRequests: Int? = null,
    viewModel: PresetsViewModel =
        viewModel(factory = viewModelFactory {
            val appContext = androidx.compose.ui.platform.LocalContext.current.applicationContext
            initializer { PresetsViewModel(ironvellumRepository(), appContext) }
        }),
    fatigueModel: MuscleFatigueViewModel =
        viewModel(factory = viewModelFactory {
            initializer { MuscleFatigueViewModel(ironvellumRepository()) }
        }),
    coverageModel: MuscleCoverageViewModel =
        viewModel(factory = viewModelFactory {
            initializer { MuscleCoverageViewModel(ironvellumRepository()) }
        }),
) {
    val ui by viewModel.ui.collectAsStateWithLifecycle()
    val fatigue by fatigueModel.ui.collectAsStateWithLifecycle()
    val coverage by coverageModel.ui.collectAsStateWithLifecycle()
    val dismissedHeavy = rememberDismissedHeavy()
    val live by viewModel.live.collectAsStateWithLifecycle()
    val deloadWeek by viewModel.deloadWeek.collectAsStateWithLifecycle()
    androidx.lifecycle.compose.LifecycleEventEffect(androidx.lifecycle.Lifecycle.Event.ON_RESUME) {
        viewModel.refreshDeloadWeek()
    }
    var showNewChooser by rememberSaveable { mutableStateOf(false) }
    var showPrograms by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(programsRequests) { if ((programsRequests ?: 0) > 0) showPrograms = true }
    var showNewProgram by rememberSaveable { mutableStateOf(false) }
    var newProgramName by rememberSaveable { mutableStateOf("") }
    var showMesocycle by rememberSaveable { mutableStateOf(false) }
    var showImport by rememberSaveable { mutableStateOf(false) }
    // Survives only the composition: a stale "Added 3 workouts" after leaving
    // and returning to Train would read as a fresh import.
    var importResult by remember { mutableStateOf<String?>(null) }
    var shareRefusal by remember { mutableStateOf<String?>(null) }

    val zone = java.time.ZoneId.systemDefault()
    val coverageLine = remember(coverage.week, dismissedHeavy.value) { weekLine(coverage.week.tally(dismissedHeavy.value)) }
    val todayDate = LocalDate.now()
    val activeProgram = ui.programs.firstOrNull { it.active }
    val mesocycleDateFormat = remember { DateTimeFormatter.ofPattern("MMM d, yyyy") }
    val activeCycle = activeProgram?.mesocycle
    val activeCycleState = activeCycle?.state(todayDate.toEpochDay())
    val today = todayDate.dayOfWeek.value
    val todayStart = todayDate.atStartOfDay(zone).toInstant().toEpochMilli()
    val weekStart = todayDate.minusDays((today - 1).toLong()).atStartOfDay(zone).toInstant().toEpochMilli()
    val sessions = ui.history.map { it.first }
    val focus = TrainFocus.resolve(ui.presets, sessions, live, today, todayStart, weekStart)
    val expanded = with(LocalDensity.current) { LocalWindowInfo.current.containerSize.width.toDp() >= 840.dp }
    val musclesCard: @Composable () -> Unit = {
        MusclesNowCard(
            ui = fatigue,
            coverageLine = if (!coverage.week.hasAnything()) null else stringResource(R.string.muscles_now_week, coverageLine),
            zone = zone,
            onOpen = { onOpenMuscles(MusclesView.FATIGUE) },
            onOpenCoverage = { onOpenMuscles(MusclesView.COVERAGE) },
            modifier = Modifier.padding(top = SECTION_GAP),
        )
    }

    Row(Modifier.fillMaxSize()) {

    Column(
        Modifier
            .weight(1f)
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp),
    ) {
        // The title, the Begin chip and the tabs are TrainScreen's; this is the Plan tab under them.
        val context = androidx.compose.ui.platform.LocalContext.current
        val share = {
            shareRefusal = null
            viewModel.shareRoutine(onRefused = { shareRefusal = it }) { code -> shareRoutineCode(context, code) }
        }
        // The one home of the cycle and of deload: the program, where in its weeks today falls, which weeks are
        // planned deloads, and the switch for a deload this week. Today and the trial only reflect it.
        if (programsRequests == null) {
            Row(Modifier.fillMaxWidth().padding(bottom = 8.dp), horizontalArrangement = Arrangement.End) {
                InkChip(
                    stringResource(R.string.train_programs_chip),
                    clickLabel = stringResource(R.string.program_selector_description),
                    onClick = { showPrograms = true },
                )
            }
        }
        val cycleCard: @Composable () -> Unit = {
        InkRowPanel(Modifier.fillMaxWidth().padding(top = SECTION_GAP)) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    // The program's name opens its cycle: the weeks and which of them are planned deloads.
                    Text(
                        (activeProgram?.name ?: stringResource(R.string.program_selector)) + " ›",
                        style = MaterialTheme.typography.titleSmall,
                        color = IronvellumColors.Ink,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .clickable(
                                onClickLabel = stringResource(if (activeProgram != null) R.string.mesocycle_edit else R.string.program_selector_description),
                                role = Role.Button,
                            ) { if (activeProgram != null) showMesocycle = true else showPrograms = true }
                            .wrapContentHeight(Alignment.CenterVertically),
                    )
                    if (activeProgram != null) {
                        Text(
                            when (activeCycleState?.status) {
                                MesocycleStatus.ACTIVE -> stringResource(
                                    if (activeCycleState.deloadWeek || deloadWeek) R.string.mesocycle_active_deload else R.string.mesocycle_active,
                                    activeCycleState.currentWeek ?: 1,
                                    activeCycle.weeks,
                                )
                                MesocycleStatus.UPCOMING -> stringResource(R.string.mesocycle_starts, LocalDate.ofEpochDay(activeCycle.startEpochDay).format(mesocycleDateFormat))
                                MesocycleStatus.COMPLETE -> stringResource(R.string.mesocycle_complete)
                                null -> stringResource(R.string.mesocycle_repeating)
                            },
                            style = MaterialTheme.typography.labelMedium,
                            // Tinted only when the line itself names the deload week; "Repeating routine" stays muted.
                            color = if (activeCycleState?.status == MesocycleStatus.ACTIVE && (activeCycleState.deloadWeek || deloadWeek)) {
                                IronvellumColors.Lighter
                            } else {
                                IronvellumColors.InkMuted
                            },
                            maxLines = 2,
                            textAlign = TextAlign.End,
                            modifier = Modifier.padding(start = 12.dp),
                        )
                    }
                }
                if (activeCycle != null && activeCycleState?.status == MesocycleStatus.ACTIVE) {
                    CycleWeekStrip(activeCycle.weeks, activeCycle.deloadWeeks, activeCycleState.currentWeek ?: 1, deloadWeek)
                }
                InkDivider()
                SettingsSwitchRow(
                    label = UiText.themed(R.string.manual_deload_week_off, R.string.manual_deload_week_off__t).asString(),
                    caption = if (deloadWeek) {
                        UiText.themed(R.string.manual_deload_week_on_description, R.string.manual_deload_week_on_description__t).asString()
                    } else {
                        UiText.themed(R.string.manual_deload_week_description, R.string.manual_deload_week_description__t).asString()
                    },
                    checked = deloadWeek,
                    onCheckedChange = { viewModel.setDeloadWeek(it) },
                )
            }
        }
        }
        // The week's rites lead the page: they are what Train is opened for. The program and deload card, then the
        // body map, follow them.
        importResult?.let { line ->
            Text(line, style = MaterialTheme.typography.bodySmall, color = IronvellumColors.InkMuted, modifier = Modifier.padding(top = GROUP_GAP))
        }
        // The lead card: no cycle at all, or a trial under way (a rite's too, as Today shows it), so leaving
        // the trial with Back never loses the way back into it.
        if (focus is TrainFocus.NoCycle || focus is TrainFocus.Live) {
            Spacer(Modifier.height(GROUP_GAP))
            TrainLeadCard(
                focus = focus,
                onContinue = onStartSession,
                onForge = { showNewChooser = true },
            )
        }
        if (ui.presets.isNotEmpty()) {
        Spacer(Modifier.height(GROUP_GAP))
        val sealedThisWeek = { preset: WorkoutPreset -> sessions.any { it.presetId == preset.id && (it.completedAtMs ?: 0L) >= if (preset.weekdays.size > 1 && today in preset.weekdays) todayStart else weekStart } }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                UiText.themed(R.string.presets_cycle_header, R.string.presets_cycle_header__t).asString(),
                style = MaterialTheme.typography.labelSmall,
                fontFamily = ChakraPetch,
                color = IronvellumColors.InkMuted,
                letterSpacing = IronvellumTracking.SectionHeader,
                // Takes the room the chips leave and wraps, so the chips are never pushed off the screen.
                modifier = Modifier.weight(1f).semantics { heading() },
            )
            // Sit with the list they add to and export.
            InkChip(stringResource(R.string.presets_new_button), clickLabel = UiText.themed(R.string.presets_new_description, R.string.presets_new_description__t).asString(), icon = Icons.Outlined.Add) { showNewChooser = true }
            InkChip(stringResource(R.string.common_share), clickLabel = UiText.themed(R.string.routineshare_share_title, R.string.routineshare_share_title__t).asString(), icon = Icons.Outlined.Share, onClick = share)
        }
        shareRefusal?.let { line ->
            Text(line, style = MaterialTheme.typography.bodySmall, color = IronvellumColors.DangerRed, modifier = Modifier.padding(bottom = 8.dp))
        }
        WeekPlanRows(ui, today, focus is TrainFocus.Live, sealedThisWeek, onOpenRite, lighter = deloadWeek || activeCycleState?.deloadWeek == true)
        }
        cycleCard()
        if (!expanded) musclesCard()

        Spacer(Modifier.height(SECTION_GAP))
        // The page scrolls, so it always lists the latest few.
        val trials = ui.history.filter { it.first.completedAtMs != null }
            .sortedByDescending { it.first.completedAtMs }
            .take(RECENT_MAX)
        // The ways out: the catalogue and the record. Rows rather than buttons, so
        // nothing here competes with Begin. Coverage is on the Muscles card above.
        InkRowPanel(Modifier.fillMaxWidth()) {
            WayOutRow(icon = Icons.Outlined.FitnessCenter, label = stringResource(R.string.presets_exercises_label), onClick = onOpenExercises)
            // The recent trials card links the same chronicle from its header,
            // so the row only stands when that card does not.
            if (trials.isEmpty()) {
                InkDivider()
                WayOutRow(icon = Icons.Outlined.History, label = UiText.themed(R.string.explorer_full_history, R.string.explorer_full_history__t).asString(), onClick = onOpenLog)
            }
        }

        draftEntry()

        if (trials.isNotEmpty()) {
            Spacer(Modifier.height(SECTION_GAP))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    UiText.themed(R.string.presets_recent_header, R.string.presets_recent_header__t).asString(),
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = ChakraPetch,
                    color = IronvellumColors.InkMuted,
                    letterSpacing = IronvellumTracking.SectionHeader,
                    modifier = Modifier.weight(1f).semantics { heading() },
                )
                // Named for where it goes: "All" alone says nothing to a screen reader.
                InkChip(
                    stringResource(R.string.presets_recent_all_button),
                    clickLabel = stringResource(R.string.presets_recent_open_action),
                    description = UiText.themed(R.string.explorer_full_history, R.string.explorer_full_history__t).asString(),
                    onClick = onOpenLog,
                )
            }
            InkRowPanel(Modifier.fillMaxWidth()) {
                trials.forEach { (trial, sets) ->
                    if (trial != trials.first().first) InkDivider()
                    TrialRow(trial, sets) { onOpenWorkout(trial.id) }
                }
            }
        }
        Spacer(Modifier.height(END_GAP))
    }
        if (expanded) {
            Column(
                Modifier.weight(1f).fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
            ) {
                musclesCard()
                Spacer(Modifier.height(END_GAP))
            }
        }
    }

    if (showNewChooser) {
        IronvellumDialog(
            onDismissRequest = { showNewChooser = false },
            title = { Text(stringResource(R.string.presets_new_button)) },
            text = {
                Column {
                    SectionHeader(stringResource(R.string.new_group_week))
                    ListRow(
                        UiText.themed(R.string.presets_new_week_title, R.string.presets_new_week_title__t).asString(),
                        subline = stringResource(R.string.presets_new_week_subtitle),
                        contentPadding = PaddingValues(vertical = 8.dp),
                    ) { showNewChooser = false; onGenerate("week", null) }
                    InkDivider()
                    ListRow(
                        UiText.themed(R.string.presets_new_template_title, R.string.presets_new_template_title__t).asString(),
                        subline = UiText.themed(R.string.presets_new_template_subtitle, R.string.presets_new_template_subtitle__t).asString(),
                        contentPadding = PaddingValues(vertical = 8.dp),
                    ) { showNewChooser = false; onGenerate("template", null) }
                    SectionHeader(stringResource(R.string.new_group_workout))
                    listOf(
                        Triple(UiText.themed(R.string.presets_new_session_title, R.string.presets_new_session_title__t).asString(), UiText.themed(R.string.presets_new_session_subtitle, R.string.presets_new_session_subtitle__t).asString()) { showNewChooser = false; onGenerate("session", null) },
                        Triple(UiText.themed(R.string.presets_new_blank_title, R.string.presets_new_blank_title__t).asString(), stringResource(R.string.presets_new_blank_subtitle)) { showNewChooser = false; onNew() },
                    ).forEachIndexed { index, (label, detail, action) ->
                        if (index > 0) InkDivider()
                        ListRow(label, subline = detail, contentPadding = PaddingValues(vertical = 8.dp), onClick = action)
                    }
                    SectionHeader(stringResource(R.string.new_group_existing))
                    if (ui.presets.isNotEmpty()) {
                        ListRow(
                            UiText.themed(R.string.presets_new_improve_title, R.string.presets_new_improve_title__t).asString(),
                            subline = stringResource(R.string.presets_new_improve_subtitle),
                            contentPadding = PaddingValues(vertical = 8.dp),
                        ) { showNewChooser = false; onGenerate("improve", null) }
                        InkDivider()
                    }
                    ListRow(
                        stringResource(R.string.routineshare_import_title),
                        subline = UiText.themed(R.string.presets_new_import_subtitle, R.string.presets_new_import_subtitle__t).asString(),
                        contentPadding = PaddingValues(vertical = 8.dp),
                    ) { showNewChooser = false; showImport = true }
                }
            },
            confirmButton = {},
            dismissButton = {
                IronvellumButton(label = stringResource(R.string.common_cancel), onClick = { showNewChooser = false }, quiet = true)
            },
        )
    }

    if (showPrograms) {
        IronvellumDialog(
            onDismissRequest = { showPrograms = false },
            title = { Text(stringResource(R.string.program_selector)) },
            text = {
                Column {
                    ui.programs.forEachIndexed { index, program ->
                        if (index > 0) InkDivider()
                        ListRow(
                            program.name,
                            subline = if (program.active) stringResource(R.string.program_active) else UiText.plural(R.plurals.program_workouts_count, program.presetCount).asString(),
                            onClick = { viewModel.activateProgram(program.id); showPrograms = false },
                        )
                    }
                    if (ui.programs.isNotEmpty()) InkDivider()
                    ListRow(stringResource(R.string.program_new), onClick = { showPrograms = false; showNewProgram = true })
                }
            },
            confirmButton = {},
            dismissButton = { IronvellumButton(label = stringResource(R.string.common_cancel), onClick = { showPrograms = false }, quiet = true) },
        )
    }

    if (showNewProgram) {
        val cleaned = newProgramName.trim()
        IronvellumDialog(
            onDismissRequest = { showNewProgram = false },
            title = { Text(stringResource(R.string.program_new)) },
            text = {
                OutlinedTextField(
                    value = newProgramName,
                    onValueChange = { newProgramName = it.take(80) },
                    label = { Text(stringResource(R.string.program_name)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                IronvellumButton(label = stringResource(R.string.program_create), enabled = cleaned.isNotEmpty(), onClick = {
                    viewModel.createProgram(cleaned) { showNewProgram = false; newProgramName = "" }
                })
            },
            dismissButton = { IronvellumButton(label = stringResource(R.string.common_cancel), onClick = { showNewProgram = false }, quiet = true) },
        )
    }

    if (showMesocycle && activeProgram != null) {
        MesocycleEditorDialog(
            program = activeProgram,
            onSave = { weeks, deloadWeeks, prescriptions -> viewModel.configureMesocycle(activeProgram.id, weeks, deloadWeeks, prescriptions) { showMesocycle = false } },
            onRestart = { viewModel.restartMesocycle(activeProgram.id) { showMesocycle = false } },
            onClear = { viewModel.clearMesocycle(activeProgram.id) { showMesocycle = false } },
            onDismiss = { showMesocycle = false },
        )
    }
    if (showImport) {
        ImportRoutineDialog(
            currentWorkouts = ui.presets.size,
            onImport = { workouts, replace ->
                showImport = false
                viewModel.importRoutine(workouts, replace) { importResult = it }
            },
            onDismiss = { showImport = false },
        )
    }
}

private data class WeekPrescriptionDraft(
    val sets: String = "",
    val repLow: String = "",
    val repHigh: String = "",
    val rir: String = "",
    val load: String = "",
) {
    /** Whether the week's fields hold a plan that can be saved; a deload week reads only its effort and load. */
    fun valid(deload: Boolean): Boolean {
        val low = repLow.toIntOrNull()
        val high = repHigh.toIntOrNull()
        val effort = rir.isBlank() || rir.toIntOrNull() in 0..5
        if (deload) return effort && (load.isBlank() || load.toIntOrNull() in MesocycleRules.MIN_LOAD_PERCENT..MesocycleRules.MAX_LOAD_PERCENT)
        return (sets.isBlank() || sets.toIntOrNull() in 1..MesocycleRules.MAX_TARGET_SETS) &&
            ((repLow.isBlank() && repHigh.isBlank()) || (low != null && high != null && low in 1..200 && high in 1..200 && low <= high)) &&
            effort
    }

    /**
     * The week as it is kept: a deload week keeps only its effort and load (its sets and reps follow the deload rule),
     * any other week its sets, reps and effort. Null when nothing is set.
     */
    fun plan(week: Int, deload: Boolean): WeeklyPrescription? = (
        if (deload) WeeklyPrescription(week = week, rir = rir.toIntOrNull(), loadPercent = load.toIntOrNull())
        else WeeklyPrescription(week = week, targetSets = sets.toIntOrNull(), repLow = repLow.toIntOrNull(), repHigh = repHigh.toIntOrNull(), rir = rir.toIntOrNull())
        ).takeIf { it.isSet }
}

@Composable
internal fun MesocycleEditorDialog(
    program: TrainingProgram,
    onSave: (Int, Set<Int>, List<WeeklyPrescription>) -> Unit,
    onRestart: () -> Unit,
    onClear: () -> Unit,
    onDismiss: () -> Unit,
) {
    val cycle = program.mesocycle
    var weeksText by rememberSaveable(program.id) { mutableStateOf(cycle?.weeks?.toString() ?: "6") }
    var deloadWeeksMask by rememberSaveable(program.id) { mutableLongStateOf(cycle?.deloadWeeksMask ?: 0L) }
    var selectedWeek by rememberSaveable(program.id) { mutableIntStateOf(program.weeklyPrescriptions.firstOrNull()?.week ?: 1) }
    var drafts by remember(program.id) {
        mutableStateOf(program.weeklyPrescriptions.associate { plan ->
            plan.week to WeekPrescriptionDraft(
                plan.targetSets?.toString().orEmpty(), plan.repLow?.toString().orEmpty(), plan.repHigh?.toString().orEmpty(),
                plan.rir?.toString().orEmpty(), plan.loadPercent?.toString().orEmpty(),
            )
        })
    }
    fun isDeload(week: Int) = deloadWeeksMask and (1L shl (week - 1)) != 0L
    val weeks = weeksText.toIntOrNull()?.takeIf { it in MesocycleRules.MIN_WEEKS..MesocycleRules.MAX_WEEKS }
    val effectiveWeek = selectedWeek.coerceAtMost(weeks ?: 1)
    val selectedDraft = drafts[effectiveWeek] ?: WeekPrescriptionDraft()
    fun updateDraft(change: (WeekPrescriptionDraft) -> WeekPrescriptionDraft) {
        drafts = drafts + (effectiveWeek to change(selectedDraft))
    }
    val activeDrafts = weeks?.let { drafts.filterKeys { week -> week in 1..it } }.orEmpty()
    val plans = if (weeks == null || activeDrafts.any { (week, draft) -> !draft.valid(isDeload(week)) }) null else (1..weeks).mapNotNull { week ->
        activeDrafts[week]?.plan(week, isDeload(week))
    }
    val startEpochDay = cycle?.startEpochDay ?: MesocycleRules.thisMonday()
    val status = cycle?.state(LocalDate.now().toEpochDay())
    val dateFormat = remember { DateTimeFormatter.ofPattern("MMM d, yyyy") }
    val weekDateFormat = remember { DateTimeFormatter.ofPattern("d MMM") }

    IronvellumDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.mesocycle_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    stringResource(R.string.mesocycle_starts, LocalDate.ofEpochDay(startEpochDay).format(dateFormat)),
                    style = MaterialTheme.typography.bodySmall,
                    color = IronvellumColors.InkMuted,
                )
                // Length: a stepper, so the week count is never half-typed.
                val shownWeeks = weeks ?: MesocycleRules.MIN_WEEKS
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.mesocycle_weeks), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                    Row(Modifier.background(IronvellumColors.Raised), verticalAlignment = Alignment.CenterVertically) {
                        InkIconButton(onClick = { weeksText = (shownWeeks - 1).coerceAtLeast(MesocycleRules.MIN_WEEKS).toString() }, enabled = shownWeeks > MesocycleRules.MIN_WEEKS) {
                            Icon(Icons.Filled.Remove, contentDescription = stringResource(R.string.mesocycle_fewer_weeks), tint = IronvellumColors.InkMuted)
                        }
                        Text(
                            shownWeeks.toString(),
                            style = MaterialTheme.typography.titleMedium,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.widthIn(min = 40.dp).semantics { liveRegion = LiveRegionMode.Polite },
                        )
                        InkIconButton(onClick = { weeksText = (shownWeeks + 1).coerceAtMost(MesocycleRules.MAX_WEEKS).toString() }, enabled = shownWeeks < MesocycleRules.MAX_WEEKS) {
                            Icon(Icons.Outlined.Add, contentDescription = stringResource(R.string.mesocycle_more_weeks), tint = IronvellumColors.InkMuted)
                        }
                    }
                }
                if (weeks != null) {
                    Text(
                        UiText.themed(R.string.mesocycle_week_hint, R.string.mesocycle_week_hint__t).asString(),
                        style = MaterialTheme.typography.bodySmall,
                        color = IronvellumColors.InkMuted,
                    )
                    // One tile per week, six to a row: amber for a planned deload, an emerald edge for the one being set.
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        (1..weeks).chunked(6).forEach { row ->
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                row.forEach { week ->
                                    val deload = deloadWeeksMask and (1L shl (week - 1)) != 0L
                                    val spoken = stringResource(if (deload) R.string.mesocycle_week_deload_description else R.string.mesocycle_week, week)
                                    Column(
                                        Modifier
                                            .weight(1f)
                                            .height(56.dp)
                                            .clip(MaterialTheme.shapes.extraSmall)
                                            .background(if (deload) IronvellumColors.Lighter.copy(alpha = 0.18f).compositeOver(IronvellumColors.Raised) else IronvellumColors.Raised)
                                            .then(if (week == effectiveWeek) Modifier.inkBorder(IronvellumColors.Emerald, MaterialTheme.shapes.extraSmall, 2.dp) else Modifier)
                                            .selectable(selected = week == effectiveWeek, role = Role.Tab) { selectedWeek = week }
                                            .semantics { contentDescription = spoken },
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.Center,
                                    ) {
                                        Text(
                                            stringResource(R.string.mesocycle_week_short, week),
                                            style = MaterialTheme.typography.titleSmall,
                                            color = if (deload) IronvellumColors.Lighter else IronvellumColors.Ink,
                                        )
                                        // The week's Monday, so a week reads as a date and not only a number.
                                        Text(
                                            LocalDate.ofEpochDay(startEpochDay + (week - 1) * 7L).format(weekDateFormat),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = IronvellumColors.InkMuted,
                                            maxLines = 1,
                                        )
                                    }
                                }
                                // A short last row keeps the same tile width.
                                repeat(6 - row.size) { Spacer(Modifier.weight(1f)) }
                            }
                        }
                    }
                    // The chosen week: whether it is a deload, then its targets.
                    val weekBit = 1L shl (effectiveWeek - 1)
                    InkRowPanel(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(stringResource(R.string.mesocycle_week, effectiveWeek), style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                        val weekDeload = deloadWeeksMask and weekBit != 0L
                        Row(
                            Modifier
                                .heightIn(min = 48.dp)
                                .toggleable(value = weekDeload, role = Role.Switch) { deloadWeeksMask = deloadWeeksMask xor weekBit },
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Text(UiText.themed(R.string.mesocycle_deload_switch, R.string.mesocycle_deload_switch__t).asString(), style = MaterialTheme.typography.bodyMedium)
                            Switch(
                                checked = weekDeload,
                                onCheckedChange = null,
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = IronvellumColors.Abyss,
                                    checkedTrackColor = IronvellumColors.Lighter,
                                    checkedBorderColor = IronvellumColors.Lighter,
                                    uncheckedThumbColor = IronvellumColors.InkMuted,
                                    uncheckedTrackColor = IronvellumColors.Rune,
                                    uncheckedBorderColor = IronvellumColors.Rune,
                                ),
                            )
                        }
                    }
                    // One row per target: what it is and what blank means on the left, its value on the right.
                    val saved = stringResource(R.string.periodization_saved)
                    if (isDeload(effectiveWeek)) {
                        // A deload week's sets follow the deload rule; it sets only how light, and how hard.
                        WeekTargetRow(stringResource(R.string.periodization_sets), stringResource(R.string.periodization_deload_sets_hint)) {
                            Text("−1", style = MaterialTheme.typography.titleSmall, color = IronvellumColors.InkMuted, modifier = Modifier.padding(horizontal = 12.dp))
                        }
                        WeekTargetRow(stringResource(R.string.periodization_load), stringResource(R.string.periodization_load_hint)) {
                            TargetChip(
                                selectedDraft.load, { v -> updateDraft { it.copy(load = v) } }, 2,
                                (100 - Progression.DELOAD_PERCENT).toString(), stringResource(R.string.periodization_load),
                                suffix = stringResource(R.string.periodization_percent_sign),
                            )
                        }
                        WeekTargetRow(stringResource(R.string.periodization_rir), stringResource(R.string.periodization_deload_rir_hint)) {
                            TargetChip(selectedDraft.rir, { v -> updateDraft { it.copy(rir = v) } }, 1, saved, stringResource(R.string.periodization_rir))
                        }
                    } else {
                        val blank = stringResource(R.string.periodization_hint)
                        WeekTargetRow(stringResource(R.string.periodization_sets), blank) {
                            TargetChip(selectedDraft.sets, { v -> updateDraft { it.copy(sets = v) } }, 2, saved, stringResource(R.string.periodization_sets))
                        }
                        WeekTargetRow(stringResource(R.string.periodization_rep_range), blank) {
                            // One "Saved" chip until a low end is typed; then the high end joins it.
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                TargetChip(selectedDraft.repLow, { v -> updateDraft { it.copy(repLow = v) } }, 3, saved, stringResource(R.string.periodization_rep_low))
                                if (selectedDraft.repLow.isNotBlank() || selectedDraft.repHigh.isNotBlank()) {
                                    Text("–", color = IronvellumColors.InkMuted, modifier = Modifier.padding(horizontal = 4.dp))
                                    TargetChip(selectedDraft.repHigh, { v -> updateDraft { it.copy(repHigh = v) } }, 3, "", stringResource(R.string.periodization_rep_high))
                                }
                            }
                        }
                        WeekTargetRow(stringResource(R.string.periodization_rir), stringResource(R.string.periodization_rir_hint)) {
                            TargetChip(selectedDraft.rir, { v -> updateDraft { it.copy(rir = v) } }, 1, saved, stringResource(R.string.periodization_rir))
                        }
                    }
                        }
                    }
                }
                if (cycle != null) {
                    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        IronvellumButton(
                            label = stringResource(if (status?.status == MesocycleStatus.COMPLETE) R.string.mesocycle_repeat else R.string.mesocycle_restart),
                            onClick = onRestart,
                            modifier = Modifier.fillMaxWidth(),
                            quiet = true,
                        )
                        IronvellumButton(
                            label = stringResource(R.string.mesocycle_remove),
                            onClick = onClear,
                            modifier = Modifier.fillMaxWidth(),
                            quiet = true,
                        )
                    }
                }
            }
        },
        confirmButton = {
            IronvellumButton(label = stringResource(R.string.mesocycle_save), enabled = plans != null, onClick = {
                weeks?.let { validWeeks ->
                    onSave(
                        validWeeks,
                        (1..validWeeks).filterTo(linkedSetOf()) { week -> deloadWeeksMask and (1L shl (week - 1)) != 0L },
                        plans.orEmpty(),
                    )
                }
            })
        },
        dismissButton = { IronvellumButton(label = stringResource(R.string.common_cancel), onClick = onDismiss, quiet = true) },
    )
}

/** A week target: its name and what blank means on the left, its value at the right, above a rule. */
@Composable
private fun WeekTargetRow(name: String, hint: String, value: @Composable () -> Unit) {
    Column {
        InkDivider()
        Row(Modifier.fillMaxWidth().heightIn(min = 52.dp).padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f).padding(end = 8.dp)) {
                Text(name, style = MaterialTheme.typography.bodyMedium, color = IronvellumColors.Ink)
                Text(hint, style = MaterialTheme.typography.bodySmall, color = IronvellumColors.InkMuted)
            }
            value()
        }
    }
}

/**
 * A typed number in a filled chip: digits only, [placeholder] when blank, [suffix] after the digits. Typing keeps a
 * half-entered value from ever being saved, as the week's checks read it whole.
 */
@Composable
private fun TargetChip(value: String, onValue: (String) -> Unit, maxDigits: Int, placeholder: String, description: String, suffix: String = "") {
    androidx.compose.foundation.text.BasicTextField(
        value = value,
        onValueChange = { onValue(it.filter(Char::isDigit).take(maxDigits)) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        textStyle = MaterialTheme.typography.titleSmall.copy(color = IronvellumColors.Ink, textAlign = TextAlign.Center),
        cursorBrush = androidx.compose.ui.graphics.SolidColor(IronvellumColors.Emerald),
        modifier = Modifier.semantics { contentDescription = description },
        decorationBox = { field ->
            Row(
                Modifier.widthIn(min = 64.dp).heightIn(min = 44.dp).background(IronvellumColors.Raised).padding(horizontal = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
            ) {
                Box(contentAlignment = Alignment.Center) {
                    if (value.isEmpty()) Text(placeholder, style = MaterialTheme.typography.titleSmall, color = IronvellumColors.InkMuted)
                    field()
                }
                if (suffix.isNotEmpty()) Text(suffix, style = MaterialTheme.typography.titleSmall, color = IronvellumColors.Ink)
            }
        },
    )
}

@Composable
internal fun WeekPlanRows(
    ui: TrainUi,
    today: Int,
    live: Boolean,
    sealedThisWeek: (WorkoutPreset) -> Boolean,
    onOpenRite: (Long) -> Unit,
    /** A deload week: the rites still to do this week say so in the deload colour. */
    lighter: Boolean = false,
) {
        // Each rite is one line, the whole of it one tap away on its page,
        // where it is begun; today's is begun from Today.
        InkRowPanel(Modifier.fillMaxWidth()) {
            ui.presets.forEach { preset ->
                val sealed = sealedThisWeek(preset)
                val isToday = today in preset.weekdays
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clickable(onClickLabel = stringResource(R.string.presets_open_description, preset.name)) { onOpenRite(preset.id) }
                        .heightIn(min = ROW_HEIGHT)
                        .padding(end = 16.dp, top = 8.dp, bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    // Today is the thin emerald bar at the row's edge; the rest keep the gutter.
                    Box(
                        Modifier
                            .width(TODAY_BAR)
                            .height(28.dp)
                            .background(if (isToday) IronvellumColors.Emerald else Color.Transparent),
                    )
                    Text(
                        dayLabel(preset.weekdays),
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = ChakraPetch,
                        letterSpacing = IronvellumTracking.InlineLabel,
                        color = IronvellumColors.InkMuted,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.widthIn(min = DAY_COLUMN, max = 112.dp),
                    )
                    Text(
                        preset.name,
                        style = MaterialTheme.typography.bodyMedium,
                        color = IronvellumColors.Ink,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    if (sealed) {
                        Text(stringResource(R.string.presets_sealed_mark), style = MaterialTheme.typography.labelMedium, color = IronvellumColors.EmeraldText)
                    }
                    Text(
                        when {
                            sealed -> Words.sealed.c
                            isToday && live -> stringResource(R.string.presets_row_under_way)
                            isToday -> stringResource(R.string.presets_row_today)
                            // "~54 min": the tail of the rite's plan line.
                            else -> SessionClock.planLine(preset.toPlanned().entries, ui.focus, ui.pace.secondsPerSet(preset), com.ironvellum.app.data.TrialPrefs(androidx.compose.ui.platform.LocalContext.current)::restPreferences) { entry -> ui.exercises.firstOrNull { it.name == entry.exerciseName }?.metric }
                                .substringAfterLast(" · ").lowercase()
                        },
                        style = MaterialTheme.typography.bodySmall,
                        // Only today's row marks the lighter week: the other rows' durations are unchanged, so they stay muted.
                        color = if (lighter && isToday && !sealed) IronvellumColors.Lighter else IronvellumColors.InkMuted,
                        maxLines = 1,
                    )
                    // The row opens the rite, like the rows below it, so it says so.
                    Icon(
                        Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = null,
                        tint = IronvellumColors.InkMuted,
                    )
                }
                if (preset != ui.presets.last()) InkDivider()
            }
        }
}

@Composable
private fun TrialRow(
    trial: com.ironvellum.app.domain.WorkoutSession,
    sets: List<com.ironvellum.app.domain.SessionSet>,
    onOpen: () -> Unit,
) {
    val at = trial.completedAtMs ?: trial.startedAtMs
    val done = sets.filter { it.done }
    val volumeKg = done.sumOf { (it.weightKg ?: 0.0) * it.reps }
    val detail = listOfNotNull(
        trialLength(trial),
        done.size.takeIf { it > 0 }?.let { UiText.plural(R.plurals.common_sets_count, it).asString() },
        volumeKg.takeIf { it > 0.0 }?.let {
            if (Units.current == com.ironvellum.app.domain.LoadUnit.LB) Units.volume(it)
            else if (it < 1000) "${it.toInt()} kg" else "${"%.1f".fmt(it / 1000)} t"
        },
    ).joinToString(" · ")
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClickLabel = stringResource(R.string.presets_open_description, trial.label), onClick = onOpen)
            .heightIn(min = TRIAL_ROW_HEIGHT)
            .padding(horizontal = 16.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(Modifier.widthIn(min = DAY_TILE), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                formatDate(at, stringResource(R.string.presets_date_weekday)).uppercase(),
                style = MaterialTheme.typography.labelSmall,
                fontFamily = ChakraPetch,
                color = IronvellumColors.InkMuted,
                maxLines = 1,
                softWrap = false,
            )
            Text(formatDate(at, stringResource(R.string.presets_date_day)), style = MaterialTheme.typography.titleMedium, fontFamily = ChakraPetch, color = IronvellumColors.Ink)
        }
        Column(Modifier.weight(1f)) {
            Text(trial.label, style = MaterialTheme.typography.bodyMedium, color = IronvellumColors.Ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (detail.isNotEmpty()) {
                Text(detail, style = MaterialTheme.typography.labelSmall, fontFamily = ChakraPetch, color = IronvellumColors.InkMuted, maxLines = 2)
            }
        }
        Column(horizontalAlignment = Alignment.End) {
            Text(stringResource(R.string.presets_trial_xp, trial.xpAwarded), style = MaterialTheme.typography.labelMedium, fontFamily = ChakraPetch, color = IronvellumColors.SovereignGold)
            Text(stringResource(R.string.presets_trial_strength, trial.strengthScore), style = MaterialTheme.typography.labelSmall, fontFamily = ChakraPetch, color = IronvellumColors.InkMuted)
        }
    }
}

/**
 * Train's lead, for the two states the cycle cannot show: no cycle at all, and
 * an open trial under way, which belongs to no rite.
 */
@Composable
private fun TrainLeadCard(
    focus: TrainFocus,
    onContinue: (Long) -> Unit,
    onForge: () -> Unit,
) {
    InkPanel(Modifier.fillMaxWidth()) {
        when (focus) {
            is TrainFocus.Live -> {
                Text(
                    UiText.themed(R.string.presets_live_header, R.string.presets_live_header__t).asString(),
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = ChakraPetch,
                    color = IronvellumColors.InkMuted,
                    letterSpacing = IronvellumTracking.SectionHeader,
                    maxLines = 1,
                )
                LeadButton(stringResource(R.string.ritedetail_continue_button, focus.preset?.name ?: focus.session.label)) { onContinue(focus.session.id) }
            }
            else -> {
                Text(UiText.themed(R.string.presets_no_cycle_title, R.string.presets_no_cycle_title__t).asString(), style = MaterialTheme.typography.titleMedium, color = IronvellumColors.Ink)
                Text(
                    UiText.themed(R.string.presets_no_cycle_body, R.string.presets_no_cycle_body__t).asString(),
                    style = MaterialTheme.typography.bodySmall,
                    color = IronvellumColors.InkMuted,
                    modifier = Modifier.padding(top = 4.dp),
                )
                LeadButton(UiText.themed(R.string.presets_no_cycle_button, R.string.presets_no_cycle_button__t).asString()) { onForge() }
            }
        }
    }
}

@Composable
private fun LeadButton(label: String, onClick: () -> Unit) {
    Spacer(Modifier.height(12.dp))
    IronvellumButton(label = label, onClick = onClick, modifier = Modifier.fillMaxWidth())
}

/** One way out of Train: icon, label, an optional fact, and a chevron. */
@Composable
private fun WayOutRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onClick: () -> Unit,
    detail: String? = null,
    detailColor: androidx.compose.ui.graphics.Color = IronvellumColors.InkMuted,
) {
    ListRow(label, icon = icon, subline = detail, sublineColor = detailColor, onClickLabel = label, onClick = onClick)
}

/** Train's rhythm, shared with the rite page: panels sit a section apart; controls inside a group, a group gap. */
internal val SECTION_GAP = 16.dp
internal val GROUP_GAP = 12.dp

/** The page's end clears the raised Train plate, which overhangs the bar by 10dp, with room to spare. */
private val END_GAP = 24.dp

/** A list row: the shared 52dp row height, the same in both panels. */
internal val ROW_HEIGHT = ListRowHeight

/** The cycle list's weekday column. */
private val DAY_COLUMN = 36.dp

/** The thin emerald bar marking today's rite. */
private val TODAY_BAR = 2.dp

/** A recent trial's row, and the calendar tile that leads it. */
private val TRIAL_ROW_HEIGHT = ListRowHeight
private val DAY_TILE = 38.dp

/** The most completed trials Recent lists. */
private const val RECENT_MAX = 5

/**
 * The mesocycle's weeks as one strip: this week lit (emerald, or amber when it is a deload), planned deloads in
 * dim amber and labelled, the rest plain.
 */
@Composable
private fun CycleWeekStrip(weeks: Int, deloadWeeks: Set<Int>, current: Int, deloadNow: Boolean) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        for (week in 1..weeks) {
            val planned = week in deloadWeeks
            val now = week == current
            val deload = planned || (now && deloadNow)
            val spoken = stringResource(if (deload) R.string.mesocycle_week_deload_description else R.string.mesocycle_week, week)
            Column(
                Modifier.weight(1f).semantics(mergeDescendants = true) { contentDescription = spoken },
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(
                    Modifier.fillMaxWidth().height(6.dp).background(
                        when {
                            now && deload -> IronvellumColors.Lighter
                            now -> IronvellumColors.Emerald
                            planned -> IronvellumColors.Lighter.copy(alpha = 0.55f)
                            else -> IronvellumColors.Rune
                        },
                    ),
                )
                // Past eight weeks the labels no longer fit; the header already says which week this is.
                if (weeks <= 8) {
                    Text(
                        stringResource(R.string.mesocycle_week_short, week),
                        style = MaterialTheme.typography.labelSmall,
                        color = if (now) IronvellumColors.Ink else IronvellumColors.InkMuted,
                        maxLines = 1,
                        modifier = Modifier.padding(top = 5.dp).clearAndSetSemantics { },
                    )
                    // A planned deload says so under its week; this week's deload is already in the header.
                    if (planned && !now) {
                        Text(
                            UiText.themed(R.string.session_deload_tag, R.string.session_deload_tag__t).asString(),
                            style = MaterialTheme.typography.labelSmall,
                            color = IronvellumColors.Lighter,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.clearAndSetSemantics { },
                        )
                    }
                }
            }
        }
    }
}
