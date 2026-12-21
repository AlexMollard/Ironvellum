package com.ironvellum.app.ui.train

import androidx.compose.ui.res.stringResource
import com.ironvellum.app.R
import com.ironvellum.app.data.FatigueAdviceSetting
import com.ironvellum.app.data.Words
import com.ironvellum.app.domain.Muscle
import com.ironvellum.app.domain.PreparationKind
import com.ironvellum.app.domain.PreparationChoice
import com.ironvellum.app.domain.PreparationMode
import com.ironvellum.app.domain.PreparationAction
import com.ironvellum.app.domain.forWarmupSetting
import com.ironvellum.app.ui.preparation.*
import com.ironvellum.app.domain.levelAt
import com.ironvellum.app.domain.UiText
import com.ironvellum.app.ui.asString
import com.ironvellum.app.domain.GearRequirements
import com.ironvellum.app.domain.BodyShare
import com.ironvellum.app.domain.MovementDifficulty
import com.ironvellum.app.domain.Progression
import com.ironvellum.app.domain.LoadKit
import com.ironvellum.app.domain.Loads
import com.ironvellum.app.domain.LoadUnit
import com.ironvellum.app.domain.Distances
import com.ironvellum.app.domain.NumberText
import java.util.Locale
import com.ironvellum.app.data.Units
import android.Manifest
import android.text.format.DateFormat
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import com.ironvellum.app.domain.PhotoRules
import java.time.LocalDate
import android.os.Bundle
import android.provider.Settings
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.createSavedStateHandle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.text.SpanStyle
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.zIndex
import androidx.compose.animation.animateContentSize
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.material3.HorizontalDivider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.runtime.key
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.KeyboardType
import com.ironvellum.app.ui.components.lastLoggedFigure
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.RowScope
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.core.content.ContextCompat
import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import com.ironvellum.app.WorkoutSessionService
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.ui.draw.alpha
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Public
import com.ironvellum.app.ui.components.IronvellumDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Icon
import com.ironvellum.app.ui.components.InkIconButton
import com.ironvellum.app.ui.components.ExerciseUnitPicker
import com.ironvellum.app.ui.components.HoldsCelebration
import com.ironvellum.app.ui.components.UndoBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.width
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.runtime.Composable
import com.ironvellum.app.ui.program.rememberFatigueReport
import com.ironvellum.app.ui.theme.InkPressIndication
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.keepScreenOn
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import android.os.SystemClock
import com.ironvellum.app.data.FirstRunPrefs
import com.ironvellum.app.data.LiveTrialActions
import com.ironvellum.app.data.Notifications
import com.ironvellum.app.data.TrialPrefs
import com.ironvellum.app.domain.ProgressionSuggestion
import com.ironvellum.app.data.SuggestionDismissals
import com.ironvellum.app.data.SuggestionUndos
import kotlinx.coroutines.flow.update
import com.ironvellum.app.domain.FirstRun
import com.ironvellum.app.data.RestClock
import com.ironvellum.app.ui.components.NotificationBlockedNotice
import com.ironvellum.app.ui.components.rememberNotificationAccess
import com.ironvellum.app.domain.RestTimer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.ironvellum.app.data.Repository
import com.ironvellum.app.data.cloud.CloudSyncWorker
import com.ironvellum.app.data.cloud.WireLimits
import com.ironvellum.app.domain.PlannedEntry
import com.ironvellum.app.domain.RestAlert
import com.ironvellum.app.domain.SetClock
import com.ironvellum.app.domain.LiftLoading
import com.ironvellum.app.domain.SchemeText
import com.ironvellum.app.domain.SchemePlan
import com.ironvellum.app.domain.SchemeType
import com.ironvellum.app.domain.SetScheme
import com.ironvellum.app.domain.TopMark
import com.ironvellum.app.domain.TrialHints
import android.widget.Toast
import com.ironvellum.app.domain.SetKind
import com.ironvellum.app.domain.Effort
import com.ironvellum.app.ui.components.animatorsOn
import com.ironvellum.app.domain.EffortScale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.Animatable
import com.ironvellum.app.domain.Supersets
import com.ironvellum.app.data.EffortSetting
import com.ironvellum.app.domain.WarmupRamp
import com.ironvellum.app.domain.Exercise
import com.ironvellum.app.domain.ExerciseGuides
import com.ironvellum.app.domain.ExerciseMetric
import com.ironvellum.app.domain.ExerciseTwins
import com.ironvellum.app.domain.LastLogged
import com.ironvellum.app.domain.LastLoggedIndex
import com.ironvellum.app.domain.isStrength
import com.ironvellum.app.domain.RiteSwap
import com.ironvellum.app.domain.RoutineUpdate
import com.ironvellum.app.domain.WarmupStep
import com.ironvellum.app.data.WarmupStore
import com.ironvellum.app.domain.SealedReopen
import com.ironvellum.app.domain.SessionSet
import com.ironvellum.app.domain.RepBook
import com.ironvellum.app.domain.RepMax
import com.ironvellum.app.domain.SessionPeaks
import com.ironvellum.app.domain.SessionXp
import com.ironvellum.app.domain.SetRecords
import com.ironvellum.app.domain.Sex
import com.ironvellum.app.domain.WornLoad
import com.ironvellum.app.domain.WorkoutSession
import com.ironvellum.app.domain.WorkoutShare
import com.ironvellum.app.domain.workingNumber
import com.ironvellum.app.domain.BlockKey
import com.ironvellum.app.domain.blockKey
import com.ironvellum.app.ui.components.ShareCardDialog
import com.ironvellum.app.ui.components.ExerciseInfoSheet
import com.ironvellum.app.ui.components.ExercisePickerSheet
import com.ironvellum.app.ui.components.lastLoggedLine
import com.ironvellum.app.ui.components.IronvellumButton
import com.ironvellum.app.ui.components.InkChip
import com.ironvellum.app.ui.components.NavChip
import com.ironvellum.app.ui.components.formatBodyValue
import com.ironvellum.app.ui.components.formatDate
import com.ironvellum.app.ui.components.decimalKeyboard
import com.ironvellum.app.ui.launchGuarded
import com.ironvellum.app.ui.ironvellumRepository
import com.ironvellum.app.ui.theme.ChakraPetch
import com.ironvellum.app.ui.theme.IronvellumTracking
import com.ironvellum.app.ui.theme.inkBorder
import com.ironvellum.app.ui.theme.IronvellumColors
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import kotlinx.coroutines.delay
import androidx.compose.runtime.produceState
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.ironvellum.app.data.ProgramAnswersStore
import com.ironvellum.app.domain.VolumeLevel
import com.ironvellum.app.domain.SessionClock
import com.ironvellum.app.domain.TrainingFocus
import com.ironvellum.app.domain.WEIGHTED_MODIFIER
import com.ironvellum.app.domain.Variation
import com.ironvellum.app.domain.modifierChips
import com.ironvellum.app.domain.modifierTokens
import com.ironvellum.app.domain.toggleModifier
import com.ironvellum.app.ui.components.ModifierChipGrid
import com.ironvellum.app.ui.components.TwinSwitchDialog
import com.ironvellum.app.domain.applicableModifiers
import com.ironvellum.app.domain.fmt
import com.ironvellum.app.domain.DecimalInput
import com.ironvellum.app.domain.EXERCISE_NOTE_MAX
import com.ironvellum.app.ui.program.RiteMusclesSheet

data class SessionUi(
    val session: WorkoutSession? = null,
    val sets: List<SessionSet> = emptyList(),
    val loaded: Boolean = false,
)

private const val TWIN_PROMPT_KEY = "twin_prompt"
private const val REST_TIMER_KEY = "live_rest_timer"
private const val SET_CLOCKS_KEY = "live_set_clocks"

private fun Context.bootCount(): Int = Settings.Global.getInt(contentResolver, Settings.Global.BOOT_COUNT, -1)

internal fun RestTimer.toBundle(bootCount: Int): Bundle = Bundle().apply {
    putLong("sessionId", sessionId)
    putLong("endsAtMs", endsAtMs)
    putLong("totalMs", totalMs)
    putInt("maxSeconds", maxSeconds)
    putInt("bootCount", bootCount)
    putLong("savedAtEpochMs", System.currentTimeMillis())
    putLong("savedAtElapsedMs", SystemClock.elapsedRealtime())
}

internal fun Bundle.restTimer(bootCount: Int): RestTimer? {
    val endsAtElapsed = getLong("endsAtMs")
    if (endsAtElapsed == 0L) return null
    val elapsed = SystemClock.elapsedRealtime()
    val savedAtElapsed = getLong("savedAtElapsedMs")
    val savedAtEpoch = getLong("savedAtEpochMs")
    val sameBoot = getInt("bootCount", -1) == bootCount
    val endsAt = if (sameBoot) endsAtElapsed else elapsed +
        (savedAtEpoch + (endsAtElapsed - savedAtElapsed) - System.currentTimeMillis()).coerceAtLeast(0L)
    return RestTimer(
        sessionId = getLong("sessionId"),
        endsAtMs = endsAt,
        totalMs = getLong("totalMs"),
        maxSeconds = getInt("maxSeconds"),
    ).takeIf { !it.isOver(elapsed) }
}

internal fun Map<Long, SetClock>.toClockBundle(bootCount: Int): Bundle = Bundle().apply {
    putInt("bootCount", bootCount)
    putLong("savedAtEpochMs", System.currentTimeMillis())
    putLong("savedAtElapsedMs", SystemClock.elapsedRealtime())
    forEach { (setId, clock) ->
        putBundle(setId.toString(), Bundle().apply {
            clock.targetSec?.let { putInt("targetSec", it) }
            clock.startedAtMs?.let { putLong("startedAtMs", it) }
            clock.stoppedSec?.let { putInt("stoppedSec", it) }
            putBoolean("goCued", clock.goCued)
            putBoolean("targetCued", clock.targetCued)
        })
    }
}

internal fun Bundle.setClocks(bootCount: Int): Map<Long, SetClock> {
    val elapsed = SystemClock.elapsedRealtime()
    val savedAtElapsed = getLong("savedAtElapsedMs")
    val savedAtEpoch = getLong("savedAtEpochMs")
    val sameBoot = getInt("bootCount", -1) == bootCount
    return keySet().filter { it != "bootCount" && it != "savedAtEpochMs" && it != "savedAtElapsedMs" }
        .mapNotNull { key ->
            val value = getBundle(key) ?: return@mapNotNull null
            val setId = key.toLongOrNull() ?: return@mapNotNull null
            val startedAt = value.takeIf { it.containsKey("startedAtMs") }?.getLong("startedAtMs")?.let { start ->
                if (sameBoot) start else elapsed + (savedAtEpoch + (start - savedAtElapsed) - System.currentTimeMillis())
            }
            setId to SetClock(
                targetSec = value.takeIf { it.containsKey("targetSec") }?.getInt("targetSec"),
                startedAtMs = startedAt,
                stoppedSec = value.takeIf { it.containsKey("stoppedSec") }?.getInt("stoppedSec"),
                goCued = value.getBoolean("goCued"),
                targetCued = value.getBoolean("targetCued"),
            )
        }.toMap()
}

class SessionViewModel(
    private val repo: Repository,
    private val appContext: Context,
    private val sessionId: Long,
    private val savedState: SavedStateHandle,
) : ViewModel() {
    // Keep both the outstanding decision and its observation baseline across recreation. The decision also
    // lives in the saved state, so a process death while Switch / Keep as is waits does not lose the question.
    private var openTwinPrompt by mutableStateOf(savedState.get<Bundle>(TWIN_PROMPT_KEY)?.let(TwinTrialPrompt::fromBundle))
    internal var twinPrompt: TwinTrialPrompt?
        get() = openTwinPrompt
        set(value) {
            openTwinPrompt = value
            savedState[TWIN_PROMPT_KEY] = value?.toBundle()
        }
    internal val seenTwinModifiers = mutableMapOf<BlockKey, String>()

    /** How much lighter this deload trial's loads are, in percent, as its week planned them. */
    internal val deloadCut: Int by lazy { repo.deloadCutPercent(sessionId) }

    internal fun takeTwinPrompt(): TwinTrialPrompt? {
        val prompt = twinPrompt
        twinPrompt = null
        return prompt
    }


    // Records exclude THIS session: a live set must never become its own benchmark.
    val records: StateFlow<Map<Pair<String, Int>, SetRecords.Record>> = combine(
        repo.observeHistory(),
        repo.observeStats().map { SetRecords.bodyweightLookup(it) },
        repo.observeExercises(),
        repo.observeSex(),
    ) { history, bodyweightAt, catalogue, sex ->
        // Without the catalogue row a hold scores on its (now zero) reps and can
        // never hold a record.
        val byId = catalogue.associateBy { it.id }
        SetRecords.records(history, bodyweightAt, sex, excludeSessionId = sessionId) { byId[it.exerciseId] }
    }
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyMap())

    /** What the lifter had lifted before this trial: the one [RepMax] peak rule's benchmark, for the badges and the victory panel. */
    val peakBook: StateFlow<RepBook> = combine(repo.observeHistory(), repo.observeExercises()) { history, catalogue ->
        val metrics = catalogue.associate { it.id to it.metric }
        RepMax.book(history, excludeSessionId = sessionId) { metrics[it.exerciseId] }
    }
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyMap())

    /**
     * The live tally's pricer: this trial judged against history as it stands before it,
     * the same [SessionXp] the seal prices with, so the running total is what the seal awards.
     */
    val xpBook: StateFlow<SessionXp?> = combine(
        repo.observeHistory(),
        repo.observeStats().map { SetRecords.bodyweightLookup(it) },
        repo.observeExercises(),
        repo.observeSession(sessionId).map { it?.startedAtMs },
    ) { history, bodyweightAt, catalogue, startedAtMs ->
        // Judged as the seal judges it: against the trials that began before this one.
        SessionXp(catalogue.associateBy { it.id }, history, bodyweightAt, excludeSessionId = sessionId, beforeMs = startedAtMs)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val ui: StateFlow<SessionUi> = combine(
        repo.observeSession(sessionId),
        repo.observeSessionSets(sessionId),
    ) { session, sets ->
        SessionUi(session, sets, loaded = true)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SessionUi())
    internal val recentGrades: StateFlow<Map<Long, List<String>>> = repo.observeHistory()
        .map { history ->
            history.flatMap { (_, sets) -> sets }
                .groupBy { it.exerciseId }
                .mapValues { (_, sets) -> sets.mapNotNull { it.grade?.takeIf(String::isNotBlank) }.distinct().take(5) }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyMap())

    val exercises: StateFlow<List<Exercise>> =
        repo.observeExercises().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val dismissals = SuggestionDismissals(appContext)
    private val dismissed = MutableStateFlow(dismissals.dismissed(sessionId))

    /** History stays fixed during a trial; a unit change can change the next plate-grid step offered. */
    private val engineSuggestions: StateFlow<Map<BlockKey, ProgressionSuggestion>> = Units.changes.map { repo.trialSuggestions(sessionId) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyMap())

    /**
     * The suggestions still on offer, by block. The trial starts on the routine's own figures and the engine only
     * suggests: a suggestion goes once it is accepted or dismissed, once the block's pending sets already carry its
     * figures, and once the block has nothing left to log.
     */
    val suggestions: StateFlow<Map<BlockKey, ProgressionSuggestion>> =
        combine(engineSuggestions, dismissed, repo.observeSessionSets(sessionId)) { all, gone, sets ->
            val byBlock = sets.groupBy { it.blockKey }
            all.filter { (block, suggestion) -> block !in gone && suggestion.stillOffered(byBlock[block].orEmpty()) }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyMap())

    /** What each accepted suggestion changed, by block: kept on the device so Undo outlives the screen. */
    private val undos = SuggestionUndos(appContext)
    private val applied = MutableStateFlow(undos.snapshots(sessionId))

    /**
     * The accepted suggestions still being confirmed, by block: until dismissed or undone, and only while a set the
     * accept changed is still to log (once they are all logged there is nothing left to undo).
     */
    val appliedSuggestions: StateFlow<Map<BlockKey, ProgressionSuggestion>> =
        combine(engineSuggestions, applied, dismissed, repo.observeSessionSets(sessionId)) { all, taken, gone, sets ->
            val pending = sets.filter { !it.done }.map { it.id }.toSet()
            all.filter { (block, _) -> block !in gone && taken[block].orEmpty().any { it.id in pending } }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyMap())

    /** Applies the block's suggestion to its sets still to log and remembers what they were, for [undoSuggestion]. */
    fun acceptSuggestion(block: BlockKey) {
        viewModelScope.launchGuarded("accept suggestion") {
            val before = repo.acceptSuggestion(sessionId, block) ?: return@launchGuarded
            undos.save(sessionId, block, before)
            applied.update { it + (block to before) }
        }
    }

    /** Hides the block's suggestion, or its confirmation after an accept (the accepted figures stay), for this trial. */
    fun dismissSuggestion(block: BlockKey) {
        dismissals.dismiss(sessionId, block)
        dismissed.update { it + block }
        undos.clear(sessionId, block)
        applied.update { it - block }
    }

    /** Puts the block's sets still to log back as they were before the accept; the suggestion is on offer again. */
    fun undoSuggestion(block: BlockKey) {
        val before = applied.value[block] ?: return
        viewModelScope.launchGuarded("undo suggestion") {
            withContext(NonCancellable) { repo.undoSuggestion(sessionId, before) }
            undos.clear(sessionId, block)
            applied.update { it - block }
        }
    }

    /** The rite's scheme of each lift in this trial that has one, for the set hints; re-read as lifts come and go. */
    val schemes: StateFlow<Map<BlockKey, SetScheme>> = repo.observeSessionSets(sessionId)
        .map { sets -> sets.map { it.blockKey }.distinct().sortedBy { it.position } }
        .distinctUntilChanged()
        .map { repo.trialSchemes(sessionId) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyMap())

    /** Each lift's last sealed top set: what a new top set is asked to beat. */
    val lastTops: StateFlow<Map<BlockKey, TopMark>> = repo.observeSessionSets(sessionId)
        .map { sets -> sets.groupBy { it.blockKey }.mapValues { (_, rows) -> rows.first().modifiers } }
        .distinctUntilChanged()
        .map { modifiers -> repo.lastTopMarks(modifiers) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyMap())

    /** "Make set 1 a top set": today only. [onRefused] when the lift cannot take one (see [Repository.makeTopSet]). */
    fun makeTopSet(block: BlockKey, onRefused: () -> Unit) {
        viewModelScope.launchGuarded("make top set") { if (!repo.makeTopSet(sessionId, block)) onRefused() }
    }

    /** "Add a drop to the last set": today only. [onRefused] in a superset or when there is no set to follow. */
    fun addDropAfter(setId: Long, onRefused: () -> Unit) {
        viewModelScope.launchGuarded("add drop") { if (!repo.addDropAfter(setId)) onRefused() }
    }

    /** "End drops" on a drop chain: the drops still to do are taken out. */
    fun endDropsAfter(setId: Long) {
        viewModelScope.launchGuarded("end drops") { repo.endDropsAfter(setId) }
    }

    /** This trial's own note on each exercise. */
    /** What each movement's rite prescribed, for the share card's squares; empty until loaded. */
    val shareTargets: StateFlow<Map<Long, Int>> =
        flow { emit(repo.exerciseTargets(sessionId)) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyMap())

    val exerciseNotes: StateFlow<Map<Long, String>> =
        repo.observeExerciseNotes(sessionId).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyMap())

    /** Each exercise's note from the last sealed trial that left one, re-read only when the exercises change. */
    val lastNotes: StateFlow<Map<Long, String>> = repo.observeSessionSets(sessionId)
        .map { sets -> sets.map { it.exerciseId }.distinct().sorted() }
        .distinctUntilChanged()
        .map { ids -> repo.lastExerciseNotes(sessionId, ids) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyMap())

    /** Each exercise's top set of its last sealed trial, for the info dialog. */
    val lastLogged: StateFlow<LastLoggedIndex> =
        repo.observeLastLogged().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), LastLoggedIndex.EMPTY)

    /**
     * The reader's own bar, for the deeds the victory overlay names: a woman
     * must not be congratulated in the wording of the men's standard.
     */
    val sex: StateFlow<Sex> = repo.observeBodyProfile()
        .map { it.second }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), Sex.MALE)

    val bodyweight: StateFlow<Double?> = repo.observeStats()
        .map { it.firstOrNull()?.weightKg }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** What the lifter last told the generator, else the profile mode; times the estimate. */
    private val savedFocus = ProgramAnswersStore.get(appContext)?.focus
    val focus: StateFlow<TrainingFocus> = repo.observeProfile()
        .map { SessionClock.focusFor(savedFocus, it?.trainingMode) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SessionClock.focusFor(savedFocus, null))

    /**
     * The lifter's own seconds per set for this session: this routine's pace
     * (its matching sessions, as it stands now), else his overall pace, else null
     * (the rule-based figure). The same [SessionClock.Pace.secondsPerSet] the plan
     * line reads, so the trial's estimate matches the card's.
     */
    val pace: StateFlow<Int?> = combine(repo.observeHistory(), repo.observeSession(sessionId), repo.observePresets(), repo.observeExercises()) { history, session, presets, exercises ->
        val metrics = exercises.associate { it.id to it.metric }
        SessionClock.pace(history) { metrics[it.exerciseId] }.secondsPerSet(presets.firstOrNull { it.id == session?.presetId })
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /**
     * How far the finish has got: the XP page (with the level-up inside it), the
     * level-up page of a seal that has no XP page, the deeds page and the summary
     * (each only when the seal earned it, see [CelebrationFlow]), then the question
     * about the routine, then leave. XP must stay first: it is where every seal starts.
     */
    enum class Finish { XP, LEVEL, DEEDS, SUMMARY, PHOTO, ROUTINE }

    /**
     * The completion result and the finish stage. Held here, not in the
     * screen, so a rotation keeps the victory; the session is completed and
     * paid before either is set.
     */
    private val _completion = MutableStateFlow<Repository.CompletionResult?>(null)
    val completion: StateFlow<Repository.CompletionResult?> = _completion
    private val _finish = MutableStateFlow(savedState.get<String>("finish_stage")?.let { runCatching { Finish.valueOf(it) }.getOrNull() } ?: Finish.XP)

    /**
     * Whether the optional "Add a photo?" step is offered: frozen at the seal (like [peaks]) from the photos kept then, so
     * it never appears for a second workout the same day, and saving one does not take the step back mid-page.
     */
    private val _photoOffered = MutableStateFlow(false)
    val photoOffered: StateFlow<Boolean> = _photoOffered
    private var photoDay = 0L
    var photoSaving by mutableStateOf(false)
        private set
    var photoFailed by mutableStateOf(false)
        private set

    /** Keeps [uri] as the day's photo and moves on; a failure says so and leaves Skip as the way forward. */
    fun savePhoto(uri: Uri, cleanup: () -> Unit) {
        if (photoSaving) {
            cleanup()
            return
        }
        photoSaving = true
        photoFailed = false
        val job = viewModelScope.launch {
            try {
                repo.photoLibrary.saveWorkout(appContext, uri, sessionId, photoDay)
                advanceFinish(Finish.ROUTINE)
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                photoFailed = true
            } finally {
                photoSaving = false
            }
        }
        job.invokeOnCompletion { cleanup() }
    }

    /** What the sealed trial set, frozen at the seal so a rotation keeps it. */
    private val _peaks = MutableStateFlow<List<SessionPeaks.Peak>>(emptyList())
    val peaks: StateFlow<List<SessionPeaks.Peak>> = _peaks
    val finish: StateFlow<Finish> = _finish

    fun advanceFinish(to: Finish) {
        savedState["finish_stage"] = to.name
        _finish.value = to
    }

    /**
     * The offer to bring the preset in line with what was just done, asked
     * once the celebrations are over. Computed after the session is
     * completed, so losing it loses nothing but the offer.
     */
    private val _routineUpdate = MutableStateFlow<Repository.RoutineUpdateOffer?>(null)
    val routineUpdate: StateFlow<Repository.RoutineUpdateOffer?> = _routineUpdate

    /**
     * Writes [accepted], each already narrowed to the fields the lifter ticked, and the [swaps], [additions] and
     * superset [links] they chose to keep.
     */
    fun applyRoutineUpdate(
        accepted: List<RoutineUpdate.Change>,
        swaps: List<RiteSwap.Swap>,
        additions: List<RoutineUpdate.Addition>,
        links: List<RoutineUpdate.Link>,
    ) {
        val offer = _routineUpdate.value ?: return
        _routineUpdate.value = null
        if (accepted.isEmpty() && swaps.isEmpty() && additions.isEmpty() && links.isEmpty()) return
        // The screen may leave straight after; the write must not die with it.
        viewModelScope.launchGuarded("update ${Words.rite.s}") {
            withContext(NonCancellable) { repo.applyRoutineUpdate(offer.presetId, accepted, swaps, additions, links) }
        }
    }

    private val warmupStore = WarmupStore(appContext)

    val warmupEnabled: Boolean get() = warmupStore.enabled
    val warmupPreparation = repo.preparations.observeSession(sessionId, PreparationKind.WARMUP)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)
    val cooldownPreparation = repo.preparations.observeSession(sessionId, PreparationKind.COOLDOWN)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)
    val sealedSummary = combine(repo.observeSession(sessionId), repo.observeSessionSets(sessionId), repo.observeExercises()) { session, sets, exercises ->
        session?.let { SealedSummary.from(it, sets, exercises) }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)
    private val _recoveryReady = MutableStateFlow(false)
    val recoveryReady: StateFlow<Boolean> = _recoveryReady

    init {
        viewModelScope.launch {
            repo.preparations.ensureSession(sessionId)
            val sealed = repo.observeSession(sessionId).first()?.takeIf { it.completedAtMs != null }
            if (sealed != null) {
                // These optional offers are read-only. At-seal XP/levels/deeds are never reconstructed.
                _routineUpdate.value = runCatching { repo.routineUpdateFor(sessionId) }.getOrNull()
                photoDay = java.time.Instant.ofEpochMilli(sealed.completedAtMs!!).atZone(java.time.ZoneId.systemDefault()).toLocalDate().toEpochDay()
                _photoOffered.value = runCatching { PhotoRules.workoutPhotoOffered(repo.photoLibrary.workoutPhotoDays(), photoDay) }.getOrDefault(false)
                if (_finish.value.ordinal < Finish.SUMMARY.ordinal) advanceFinish(Finish.SUMMARY)
            }
            _recoveryReady.value = true
        }
    }

    private var preparationEntryPending = false
    private val _preparationEntryFailure = MutableStateFlow<PreparationKind?>(null)
    val preparationEntryFailure: StateFlow<PreparationKind?> = _preparationEntryFailure

    fun beginPreparation(kind: PreparationKind, after: () -> Unit) {
        if (preparationEntryPending) return
        preparationEntryPending = true
        _preparationEntryFailure.value = null
        viewModelScope.launchGuarded("begin preparation") {
            try {
                withContext(NonCancellable) { repo.preparations.act(sessionId, kind, PreparationAction.START, System.currentTimeMillis()) }
                after()
            } catch (e: Exception) {
                if (e !is kotlinx.coroutines.CancellationException) _preparationEntryFailure.value = kind
                throw e
            } finally { preparationEntryPending = false }
        }
    }

    fun skipPreparation(kind: PreparationKind) {
        viewModelScope.launchGuarded("skip preparation") { repo.preparations.act(sessionId, kind, PreparationAction.SKIP_ROUTINE, System.currentTimeMillis()) }
    }

    fun changePreparation(kind: PreparationKind, choice: PreparationChoice, after: () -> Unit) {
        viewModelScope.launchGuarded("change preparation") {
            withContext(NonCancellable) { repo.preparations.changeSession(sessionId, kind, choice) }
            after()
        }
    }

    fun keepPlan() {
        _routineUpdate.value = null
    }

    /** The title worn now, so a deed the seal already dressed you in reads WORN. */
    val wornTitleId: StateFlow<String?> = repo.observeProfile()
        .map { it?.currentTitleId }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun wearTitle(titleId: String) {
        viewModelScope.launchGuarded("wear title") { repo.equipTitle(titleId) }
    }

    /** This trial's rest between sets, while one runs; shared with the trial service. */
    val rest: StateFlow<RestTimer?> = RestClock.timer
        .map { it?.takeIf { t -> t.sessionId == sessionId } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private val actions = LiveTrialActions(repo, appContext, sessionId)

    /** The clocks running on timed sets, by set id. Saved state preserves them across process death. */
    private val _clocks = MutableStateFlow(savedState.get<Bundle>(SET_CLOCKS_KEY)?.setClocks(appContext.bootCount()).orEmpty())
    val clocks: StateFlow<Map<Long, SetClock>> = _clocks

    init {
        savedState.get<Bundle>(REST_TIMER_KEY)?.restTimer(appContext.bootCount())?.takeIf { it.sessionId == sessionId }
            ?.let(RestClock::restore)
        viewModelScope.launch {
            RestClock.timer.collect { timer ->
                savedState[REST_TIMER_KEY] = timer?.takeIf { it.sessionId == sessionId }?.toBundle(appContext.bootCount())
            }
        }
    }

    fun setClock(setId: Long, clock: SetClock?) {
        val next = if (clock == null) _clocks.value - setId else _clocks.value + (setId to clock)
        _clocks.value = next
        savedState[SET_CLOCKS_KEY] = next.toClockBundle(appContext.bootCount())
    }

    fun extendRest() = RestClock.extend(sessionId)

    fun shortenRest() = RestClock.shorten(sessionId)

    fun skipRest() = RestClock.cancel(sessionId)

    /**
     * Every set write the screen makes: the steppers, the log button, Undo, un-log and the
     * typed entries. [LiveTrialActions] routes it by metric, passing the set's current values
     * for the columns its metric does not own, and starts the rest a tick earns, the same
     * path the lock-screen "Set done" takes.
     */
    fun commit(set: SessionSet, metric: ExerciseMetric) {
        viewModelScope.launch { actions.commit(set, metric) }
    }

    fun setWarmupDone(setId: Long, done: Boolean) {
        viewModelScope.launchGuarded("change warm-up completion") { repo.setWarmupDone(sessionId, setId, done) }
    }

    /** "Warm up" on an exercise's menu; [onAdded] gets the new sets' ids for the Undo bar, and is not called when none were added. */
    fun addWarmupRamp(block: BlockKey, onAdded: (List<Long>) -> Unit) {
        viewModelScope.launchGuarded("add warm-up ramp") { repo.addWarmupRamp(sessionId, block).takeIf { it.isNotEmpty() }?.let(onAdded) }
    }

    /** Undo for the ramp. */
    fun removeSets(setIds: List<Long>) {
        viewModelScope.launchGuarded("remove warm-up ramp") { repo.removeSets(setIds) }
    }

    fun addSet(
        block: BlockKey,
        reps: Int,
        weightKg: Double?,
        modifiers: String,
        durationSec: Int? = null,
        distanceM: Double? = null,
        grade: String? = null,
    ) {
        viewModelScope.launch {
            repo.addExtraSet(
                sessionId, block.exerciseId, reps, weightKg, modifiers, durationSec,
                atPosition = block.position, distanceM = distanceM, grade = grade,
            )
        }
    }

    /** [onRemoved] gets what went, for the Undo bar; it is not called when nothing was removed. */
    fun removeSet(setId: Long, onRemoved: (Repository.RemovedSets) -> Unit) {
        viewModelScope.launch { repo.removeSet(setId)?.let(onRemoved) }
    }

    /** Drops a whole exercise from the live trial: the ✕ on a block's only set. */
    fun removeExercise(block: BlockKey, onRemoved: (Repository.RemovedSets) -> Unit) {
        viewModelScope.launchGuarded("remove exercise") { repo.removeSessionExercise(sessionId, block)?.let(onRemoved) }
    }

    /** Undo for either removal above. */
    fun restoreSets(removed: Repository.RemovedSets) {
        viewModelScope.launchGuarded("restore sets") { repo.restoreSets(removed) }
    }

    /** The kind tag's menu, and "Mark as warm-up" / "Count as a working set" on a set's edit row. */
    fun setKind(setId: Long, kind: SetKind) {
        viewModelScope.launchGuarded("change set type") { repo.setKind(setId, kind) }
    }

    fun setModifiers(block: BlockKey, modifiers: String) {
        viewModelScope.launch { repo.setExerciseModifiers(sessionId, block, modifiers) }
    }
    fun swapExercise(block: BlockKey, exercise: Exercise) {
        viewModelScope.launchGuarded("swap exercise") { repo.swapSessionExercise(sessionId, block, exercise.id) }
    }

    /** "Switch" on the dedicated-exercise prompt: the block's unticked sets become [twinId], recorded with [modifiers]. */
    fun switchToTwin(block: BlockKey, twinId: Long, modifiers: String) {
        viewModelScope.launchGuarded("switch to the dedicated exercise") { repo.switchBlockToTwin(sessionId, block, twinId, modifiers) }
    }

    /** Starts a newly chosen movement with one set in the shape its metric records. */
    fun addExercise(exercise: Exercise) {
        viewModelScope.launch {
            val level = ProgramAnswersStore.get(appContext)?.volume ?: VolumeLevel.STANDARD
            val reps = if (exercise.metric == ExerciseMetric.ATTEMPTS_GRADE) 1 else if (exercise.metric == ExerciseMetric.REPS) 10 else 0
            val weightKg = if (exercise.isWeighted) repo.addedLoadKg(exercise.id, reps.coerceAtLeast(10), level) else null
            val durationSec = if (exercise.metric == ExerciseMetric.HOLD) DEFAULT_HOLD_SECONDS else null
            repo.addExtraSet(
                sessionId,
                exercise.id,
                reps,
                weightKg,
                "",
                durationSec,
                distanceM = null,
                grade = null,
            )
        }
    }

    fun moveExerciseTo(exercisePosition: Int, targetIndex: Int) {
        viewModelScope.launchGuarded("reorder exercise") { repo.moveSessionExerciseTo(sessionId, exercisePosition, targetIndex) }
    }

    fun moveExercise(exercisePosition: Int, up: Boolean) {
        viewModelScope.launchGuarded("move exercise") { repo.moveSessionExercise(sessionId, exercisePosition, up) }
    }

    /** "Superset with <next exercise>" on an exercise's menu. */
    fun linkWithNext(block: BlockKey) {
        viewModelScope.launchGuarded("link superset") { repo.linkSupersetWithNext(sessionId, block) }
    }

    /** A chip on the effort strip: rates a logged set, or clears its rating when [rpe] is null. */
    fun setRpe(setId: Long, rpe: Int?) {
        viewModelScope.launchGuarded("log effort") { repo.setRpe(setId, rpe) }
    }

    /** Unlink on a superset's strip. */
    fun unlink(block: BlockKey) {
        viewModelScope.launchGuarded("unlink superset") { repo.unlinkSuperset(sessionId, block) }
    }

    /**
     * True from the Claim Victory tap until the completion result lands (or
     * the claim fails). The session row reads completed a beat before the
     * result arrives; without this the screen would take that for a trial
     * finished in an earlier process and leave before the victory.
     */
    private val _claiming = MutableStateFlow(false)
    val claiming: StateFlow<Boolean> = _claiming

    fun complete() {
        // One completion per session, whatever the button does. The repository
        // already refuses a second one (a `check` inside the transaction, and
        // two concurrent callers pay exactly once — DoubleCompletionTest), but
        // it refuses by THROWING, and this launch has no catch: a second tap
        // landing before the victory overlay replaces the button would take the
        // exception straight into viewModelScope. So the second tap is dropped
        // here, and a genuine failure is surfaced rather than crashing.
        if (_claiming.value) return
        _claiming.value = true
        // Judged on the live trial's own figures, by the rule its badges used.
        val byId = exercises.value.associateBy { it.id }
        val peaks = SessionPeaks.of(ui.value.sets, peakBook.value, bodyweight.value, deload = ui.value.session?.deload == true) { byId[it.exerciseId] }
        viewModelScope.launch {
            runCatching { repo.completeSession(sessionId) }
                .onSuccess {
                    RestClock.cancel(sessionId)
                    // Completion is the moment a daily user's work becomes
                    // feed/leaderboard-visible; don't wait for a manual push.
                    CloudSyncWorker.pushNow(appContext)
                    // Asked after the XP is banked: the answer can never
                    // change what the session paid.
                    _routineUpdate.value = runCatching { repo.routineUpdateFor(sessionId) }.getOrNull()
                    photoDay = LocalDate.now().toEpochDay()
                    _photoOffered.value = runCatching { PhotoRules.workoutPhotoOffered(repo.photoLibrary.workoutPhotoDays(), photoDay) }.getOrDefault(false)
                    _peaks.value = peaks
                    _completion.value = it
                }
                .onFailure { _claiming.value = false }
        }
    }

    /**
     * "Sealed too soon? Keep going": takes the seal back (see
     * [Repository.reopenSealedTrial]) and puts the screen back to a live trial.
     * [claiming] stays up until the live row is back, so the "already sealed"
     * guard on the screen never sees a sealed trial with no result and leaves.
     */
    fun reopen(onReopened: () -> Unit, onRefused: (SealedReopen.Refusal) -> Unit) {
        viewModelScope.launchGuarded("reopen ${Words.trial.s}") {
            when (val decision = repo.reopenSealedTrial(sessionId)) {
                is SealedReopen.Decision.Refuse -> onRefused(decision.reason)
                is SealedReopen.Decision.Reopen -> {
                    ui.first { it.session?.completedAtMs == null }
                    _routineUpdate.value = null
                    _peaks.value = emptyList()
                    _photoOffered.value = false
                    advanceFinish(Finish.XP)
                    _completion.value = null
                    _claiming.value = false
                    // The seal stopped the trial notification; the live trial wants it back.
                    WorkoutSessionService.start(appContext, sessionId)
                    onReopened()
                }
            }
        }
    }

    // Save-on-blur handlers: one write per field edit, never per keystroke.
    fun setSessionTitle(title: String) {
        viewModelScope.launch { repo.setSessionTitle(sessionId, title) }
    }

    fun setSessionNote(note: String) {
        viewModelScope.launch { repo.setSessionNote(sessionId, note) }
    }

    fun setExerciseNote(exerciseId: Long, note: String) {
        viewModelScope.launch { repo.setExerciseNote(sessionId, exerciseId, note) }
    }

    fun setSessionPrivateNote(privateNote: String) {
        viewModelScope.launch { repo.setSessionPrivateNote(sessionId, privateNote) }
    }

    fun abandon(onDone: () -> Unit) {
        viewModelScope.launch {
            RestClock.cancel(sessionId)
            repo.abandonSession(sessionId)
            onDone()
        }
    }
}

/**
 * The factory needs a Context for the post-completion cloud push, and
 * `LocalContext` can only be read from a composable — not from inside the
 * `initializer` lambda, which runs later. Read it here and hand the
 * application context (never an Activity) to the view model.
 */
@Composable
private fun rememberSessionViewModel(sessionId: Long): SessionViewModel {
    // The repository provider is a CreationExtras extension, so it must stay
    // inside the initializer; only the Context has to be read out here.
    val appContext = LocalContext.current.applicationContext
    return viewModel(
        key = "session-$sessionId",
        factory = viewModelFactory { initializer { SessionViewModel(ironvellumRepository(), appContext, sessionId, createSavedStateHandle()) } },
    )
}

@Composable
fun SessionScreen(
    sessionId: Long,
    onExit: () -> Unit,
    // Where a sealed trial lands: Today, not the rite page that began it,
    // which would only offer the same Begin again.
    onSealed: () -> Unit,
    /** Bumped by the trial notification's Seal action: open with the seal prompt. */
    sealRequest: Int = 0,
    /** The request above was taken, shown or not: the next visit must not repeat it. */
    onSealRequestServed: () -> Unit = {},
    viewModel: SessionViewModel = rememberSessionViewModel(sessionId),
    onPreparation: (PreparationKind) -> Unit = {},
    onChangePreparation: (PreparationKind, PreparationChoice) -> Unit = { _, _ -> },
    preparationResult: Bundle? = null,
    onPreparationResultConsumed: () -> Unit = {},
    onViewPreparation: (PreparationKind) -> Unit = onPreparation,
) {
    val records by viewModel.records.collectAsStateWithLifecycle()
    val peakBook by viewModel.peakBook.collectAsStateWithLifecycle()
    val ui by viewModel.ui.collectAsStateWithLifecycle()
    val exercises by viewModel.exercises.collectAsStateWithLifecycle()
    val recentGrades by viewModel.recentGrades.collectAsStateWithLifecycle()
    val bodyweight by viewModel.bodyweight.collectAsStateWithLifecycle()
    val xpBook = if (ui.session?.let { it.completedAtMs == null } == true) viewModel.xpBook.collectAsStateWithLifecycle().value else null
    val sex by viewModel.sex.collectAsStateWithLifecycle()
    val focus by viewModel.focus.collectAsStateWithLifecycle()
    val pace by viewModel.pace.collectAsStateWithLifecycle()
    val routineUpdate by viewModel.routineUpdate.collectAsStateWithLifecycle()
    val warmupPreparation by viewModel.warmupPreparation.collectAsStateWithLifecycle()
    val cooldownPreparation by viewModel.cooldownPreparation.collectAsStateWithLifecycle()
    val preparationEntryFailure by viewModel.preparationEntryFailure.collectAsStateWithLifecycle()
    val sealedSummary by viewModel.sealedSummary.collectAsStateWithLifecycle()
    val recoveryReady by viewModel.recoveryReady.collectAsStateWithLifecycle()
    val completion by viewModel.completion.collectAsStateWithLifecycle()
    val finish by viewModel.finish.collectAsStateWithLifecycle()
    val photoOffered by viewModel.photoOffered.collectAsStateWithLifecycle()
    val peaks by viewModel.peaks.collectAsStateWithLifecycle()
    val wornTitleId by viewModel.wornTitleId.collectAsStateWithLifecycle()
    val claiming by viewModel.claiming.collectAsStateWithLifecycle()
    val lastLogged by viewModel.lastLogged.collectAsStateWithLifecycle()
    val exerciseNotes by viewModel.exerciseNotes.collectAsStateWithLifecycle()
    val shareTargets by viewModel.shareTargets.collectAsStateWithLifecycle()
    val lastNotes by viewModel.lastNotes.collectAsStateWithLifecycle()
    val suggestions by viewModel.suggestions.collectAsStateWithLifecycle()
    val appliedSuggestions by viewModel.appliedSuggestions.collectAsStateWithLifecycle()
    val schemes by viewModel.schemes.collectAsStateWithLifecycle()
    val lastTops by viewModel.lastTops.collectAsStateWithLifecycle()
    val rest by viewModel.rest.collectAsStateWithLifecycle()
    val clocks by viewModel.clocks.collectAsStateWithLifecycle()
    // Start observing before the picker opens, so its first frame already has fatigue marks. Only with advice on:
    // with it off nothing reads the report, so nothing should keep computing it all session.
    val pickerFatigueReport = if (FatigueAdviceSetting.enabled) rememberFatigueReport() else null
    var confirmAbandon by remember { mutableStateOf(false) }
    var confirmClaim by remember { mutableStateOf(false) }
    var confirmReopen by remember { mutableStateOf(false) }
    var reopenRefusal by remember { mutableStateOf<SealedReopen.Refusal?>(null) }
    var showExercisePicker by remember { mutableStateOf(false) }
    // The blocks the sheets below act on are named by their place in the trial: a rite may hold one movement twice.
    var swapExerciseFor by remember { mutableStateOf<BlockKey?>(null) }
    var editModifiersFor by remember { mutableStateOf<Int?>(null) }
    var showRiteMuscles by remember { mutableStateOf(false) }
    var infoFor by remember { mutableStateOf<Long?>(null) }
    var editLoadFor by remember { mutableStateOf<SessionSet?>(null) }
    var platesFor by remember { mutableStateOf<Int?>(null) }
    var typing by remember { mutableStateOf<Pair<SessionSet, FigureKind>?>(null) }
    var showDetails by rememberSaveable { mutableStateOf(false) }
    // The exercise whose own note is being written.
    var noteForExercise by rememberSaveable { mutableStateOf<Long?>(null) }
    // The block (its position) the lifter opened by hand; null follows the next unlogged set.
    var openOverride by rememberSaveable { mutableStateOf<Int?>(null) }
    // A logged set opened for editing or un-logging.
    var editingSetId by rememberSaveable { mutableStateOf<Long?>(null) }
    // The lifter folded the open exercise by its name; it reopens from its row, or when another exercise opens.
    var openFolded by rememberSaveable { mutableStateOf(false) }
    // Hold and drag: the held block's position, how far the finger has carried it, and the index it would land on.
    var draggedExercise by remember { mutableStateOf<Int?>(null) }
    var dragOffset by remember { mutableFloatStateOf(0f) }
    var dragTarget by remember { mutableIntStateOf(0) }
    // False until the fold at pick-up has been laid out and scrolled back.
    var dragSettled by remember { mutableStateOf(true) }
    var dragPad by remember { mutableFloatStateOf(0f) }
    // Each block's centre and height where layout put it, before any drag shift, in root pixels.
    val blockCenters = remember { mutableStateMapOf<Int, Float>() }
    val blockHeights = remember { mutableStateMapOf<Int, Float>() }
    // Each block's top: the finger holds the header at the top, so the held block is kept under it by its top, not its centre.
    val blockTops = remember { mutableStateMapOf<Int, Float>() }
    // Where the list's viewport sits on screen, for scrolling at its edges.
    var listTop by remember { mutableFloatStateOf(0f) }
    var listBottom by remember { mutableFloatStateOf(0f) }
    var undo by remember { mutableStateOf<UndoPrompt?>(null) }
    var undoSerial by remember { mutableIntStateOf(0) }
    // An exercise with logged sets asks before it goes; one with none just offers Undo.
    var confirmRemoveExercise by remember { mutableStateOf<Int?>(null) }
    // The set just logged, whose effort the strip asks for (when Settings turns that on); the next set logged takes it over.
    var effortFor by rememberSaveable { mutableStateOf<Long?>(null) }
    var gainSerial by rememberSaveable { mutableIntStateOf(0) }
    // Bumped when a seal is declined or fails, so the slider comes back to the start.
    var slideReset by remember { mutableIntStateOf(0) }

    fun metricOf(exerciseId: Long): ExerciseMetric =
        exercises.firstOrNull { it.id == exerciseId }?.metric ?: ExerciseMetric.REPS

    // Every write the screen makes goes through here: the steppers, the log
    // button, Undo, un-log and the typed entries. The view model routes it by
    // metric (LiveTrialActions), the way the lock-screen "Set done" does.
    val haptic = LocalHapticFeedback.current
    fun commit(set: SessionSet) {
        // A tick the lifter feels: only a set going from not logged to logged. The system's
        // own haptics setting decides whether it is felt at all.
        if (set.done && ui.sets.firstOrNull { it.id == set.id }?.done == false) {
            haptic.performHapticFeedback(HapticFeedbackType.Confirm)
        }
        viewModel.commit(set, metricOf(set.exerciseId))
    }

    fun applyLoad(set: SessionSet, kg: Double?) = commit(set.copy(weightKg = kg))

    // The lock-screen companion. The service watches the database and stops
    // itself when the session completes or is abandoned - the screen only
    // has to announce that the session is the live one.
    val screenContext = LocalContext.current
    // Android 13+ posts nothing without POST_NOTIFICATIONS, and before this
    // only the reminder toggle asked for it, so most lifters never saw the
    // trial notification. An in-app sheet says why, and only its Allow fires
    // the system prompt, which gets one chance: that is what the asked flag
    // spends. "Not now" spends nothing and asks again on the next trial, up to
    // FirstRun.MAX_NOTIFICATION_ASKS times in all (Settings can still grant it).
    val trialPrefs = remember { TrialPrefs(screenContext) }
    // The pocket lock: a dim cover that ignores touches until held. Survives rotation.
    var locked by rememberSaveable { mutableStateOf(false) }
    // A phone that sleeps between sets hides the rest timer; the setting defaults on.
    val keepAwake = remember { trialPrefs.keepScreenOn }
    if (keepAwake) Box(Modifier.keepScreenOn())
    var restOffMovements by remember { mutableStateOf(trialPrefs.restOffNames()) }
    var restSettingsRevision by remember { mutableIntStateOf(0) }
    val restAlert = trialPrefs.restAlert
    val restChannel = remember(restAlert, trialPrefs.useRestChime) {
        Notifications.restChannel(screenContext, restAlert)
    }
    val restAccess = rememberNotificationAccess(restChannel)
    val askNotifications = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        // Re-announce so the service posts now, not at the next ticked set.
        if (granted && ui.session?.let { it.completedAtMs == null } == true) WorkoutSessionService.start(screenContext, sessionId)
        if (granted) (screenContext.applicationContext as com.ironvellum.app.IronvellumApp).notificationsAllowed()
    }
    var notificationSheet by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(sessionId, ui.session?.completedAtMs, ui.loaded) {
        if (!ui.loaded || ui.session == null || ui.session?.completedAtMs != null) { notificationSheet = false; return@LaunchedEffect }
        WorkoutSessionService.start(screenContext, sessionId)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(screenContext, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED &&
            FirstRun.askForNotifications(
                asked = FirstRunPrefs.notificationsAsked(screenContext),
                notNowCount = FirstRunPrefs.notificationsNotNow(screenContext),
            )
        ) {
            notificationSheet = true
        }
    }
    if (notificationSheet && ui.session?.let { it.completedAtMs == null } == true) {
        NotificationAskSheet(
            onAllow = {
                notificationSheet = false
                FirstRunPrefs.setNotificationsAsked(screenContext)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    askNotifications.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
            },
            onNotNow = {
                notificationSheet = false
                FirstRunPrefs.addNotificationsNotNow(screenContext)
            },
        )
    }

    val session = ui.session
    if (session == null) {
        LaunchedEffect(ui.loaded) { if (ui.loaded) onExit() }
        Column(Modifier.fillMaxSize().padding(16.dp)) {
            Spacer(Modifier.height(20.dp))
            Text(
                UiText.themed(R.string.session_opening, R.string.session_opening__t).asString(),
                style = MaterialTheme.typography.bodySmall,
                color = IronvellumColors.InkMuted,
            )
        }
        return
    }

    fun preparationChoice(kind: PreparationKind): PreparationChoice {
        val snapshot = (if (kind == PreparationKind.WARMUP) warmupPreparation else cooldownPreparation)?.snapshot
        return when {
            snapshot?.sourceRoutineId != null -> PreparationChoice(PreparationMode.SAVED, snapshot.sourceRoutineId)
            snapshot != null && snapshot.steps.size == snapshot.legacyStepCount -> PreparationChoice(PreparationMode.NONE)
            else -> PreparationChoice()
        }
    }
    fun openPreparation(kind: PreparationKind, change: Boolean = false, preview: Boolean = false) {
        if (kind == PreparationKind.COOLDOWN) viewModel.advanceFinish(SessionViewModel.Finish.SUMMARY)
        when {
            change -> onChangePreparation(kind, preparationChoice(kind))
            preview -> onViewPreparation(kind)
            else -> viewModel.beginPreparation(kind) { onPreparation(kind) }
        }
    }
    var confirmPreparation by rememberSaveable { mutableStateOf(false) }
    val resultKind = preparationResult?.getString("kind")?.let { PreparationKind.valueOf(it) }
    val currentPreparation = if (resultKind == PreparationKind.WARMUP) warmupPreparation else cooldownPreparation
    fun applyPreparationResult() {
        val result = preparationResult ?: return
        val kind = resultKind ?: return
        viewModel.changePreparation(kind, PreparationChoice(PreparationMode.valueOf(result.getString("mode")!!),
            result.getLong("routine").takeIf { it > 0 })) {
            confirmPreparation = false
            onPreparationResultConsumed()
        }
    }
    LaunchedEffect(preparationResult, currentPreparation != null) {
        if (preparationResult != null && currentPreparation != null) {
            if (currentPreparation.progress.hasProgress) confirmPreparation = true else applyPreparationResult()
        }
    }
    if (confirmPreparation) PreparationConfirm(
        preparationText(R.string.preparation_change_title, R.string.preparation_change_title__t),
        preparationText(R.string.preparation_change_body, R.string.preparation_change_body__t),
        preparationText(R.string.preparation_change, R.string.preparation_change__t),
        ::applyPreparationResult, { confirmPreparation = false; onPreparationResultConsumed() },
        dismissText = stringResource(R.string.common_cancel),
    )
    @Composable fun CooldownCard() {
        cooldownPreparation?.let {
            if (preparationEntryFailure == PreparationKind.COOLDOWN) PreparationCaption(preparationText(R.string.preparation_error, R.string.preparation_error__t), error = true)
            PreparationSummaryCard(it,
                { openPreparation(PreparationKind.COOLDOWN) }, { openPreparation(PreparationKind.COOLDOWN, change = true) },
                { viewModel.skipPreparation(PreparationKind.COOLDOWN) },
                onView = { openPreparation(PreparationKind.COOLDOWN, preview = true) })
        }
    }

    // The notification's Seal action: the same confirmation the slider gives,
    // since sealing pays out and shows the victory here, not in the shade.
    // Waits for the sets, and only offers what the slider would allow.
    var servedSealRequest by rememberSaveable { mutableIntStateOf(0) }
    LaunchedEffect(sealRequest, ui.sets.isNotEmpty()) {
        if (sealRequest <= servedSealRequest || ui.sets.isEmpty()) return@LaunchedEffect
        servedSealRequest = sealRequest
        onSealRequestServed()
        if (session.completedAtMs == null && ui.sets.any { it.done } && completion == null && !claiming) confirmClaim = true
    }

    // Render blocks in the rite's saved exercise order: sort explicitly by
    // exercisePosition instead of trusting the query's emission order.
    val blocks = remember(ui.sets) {
        ui.sets.groupBy { it.blockKey }
            .map { (key, sets) -> TrialBlock(key.exerciseId, key.position, sets.sortedBy { it.setIndex }) }
            .sortedBy { it.position }
    }
    val doneCount = ui.sets.count { it.done }
    // A warm-up is stored unticked and never counts: it is neither to log nor logged.
    val workCount = ui.sets.count { !it.warmup }
    val unlogged = ui.sets.count { it.isPending }
    // Nothing logged is nothing to seal: finishing an empty trial is an
    // abandon, and it must never mint the completion bonus.
    val anyDone = doneCount > 0
    val allLogged = workCount > 0 && unlogged == 0
    // One exercise is open: the one holding the next unlogged set, unless the
    // lifter opened another. The footer logs the open card's next set.
    // The next set is the next in order, or inside a superset the next in the round; the lock-screen
    // "Set done" and the notification take it from the same rule.
    val nextSet = remember(ui.sets) { Supersets.nextSet(ui.sets) }
    val nextBlock = blocks.firstOrNull { it.key == nextSet?.blockKey }
    val openBlock = blocks.firstOrNull { it.position == openOverride } ?: nextBlock ?: blocks.lastOrNull()
    val activeSet = openBlock?.sets?.firstOrNull { it.isPending } ?: nextSet
    val fromIndex = draggedExercise?.let { held -> blocks.indexOfFirst { it.position == held } } ?: -1
    // The index the held block lands on: past every other block whose centre its own centre has crossed.
    fun retarget() {
        val held = draggedExercise ?: return
        val center = (blockCenters[held] ?: return) + dragOffset
        val target = blocks.count { it.position != held && (blockCenters[it.position] ?: Float.MAX_VALUE) < center }
        if (target != dragTarget) {
            dragTarget = target
            haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
        }
    }

    fun finishExerciseDrag() {
        val from = draggedExercise ?: return
        val fromAt = blocks.indexOfFirst { it.position == from }
        val to = dragTarget
        draggedExercise = null
        dragOffset = 0f
        dragPad = 0f
        if (fromAt < 0 || fromAt == to) return
        if (openBlock?.position == from) openOverride = to
        viewModel.moveExerciseTo(from, to)
    }

    val scroll = rememberScrollState()
    val edgeDensity = LocalDensity.current
    // Near the top or bottom of the list the held block scrolls it; the layout compensation in the block's
    // onGloballyPositioned keeps the block under the finger while the content moves.
    LaunchedEffect(draggedExercise) {
        val held = draggedExercise ?: return@LaunchedEffect
        val edge = with(edgeDensity) { 72.dp.toPx() }
        while (draggedExercise == held) {
            val center = (blockCenters[held] ?: 0f) + dragOffset
            val step = when {
                center < listTop + edge -> -((listTop + edge - center) / edge).coerceAtMost(1f) * 18f
                center > listBottom - edge -> ((center - (listBottom - edge)) / edge).coerceAtMost(1f) * 18f
                else -> 0f
            }
            if (step != 0f) scroll.scrollBy(step)
            withFrameMillis { }
        }
    }

    fun exerciseDragModifier(position: Int) = Modifier.pointerInput(position) {
        detectDragGesturesAfterLongPress(
            onDragStart = {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                draggedExercise = position
                dragSettled = false
                dragOffset = 0f
                dragTarget = blocks.indexOfFirst { it.position == position }
            },
            onDrag = { change, amount ->
                change.consume()
                dragOffset += amount.y
                retarget()
            },
            onDragEnd = ::finishExerciseDrag,
            onDragCancel = {
                draggedExercise = null
                dragOffset = 0f
                dragPad = 0f
            },
        )
    }
    val groups = remember(blocks) { blocks.map { b -> b.sets.firstNotNullOfOrNull { it.supersetGroup } } }
    val supersetRuns = remember(groups) { Supersets.runs(groups) }
    val openRun = supersetRuns.firstOrNull { run -> run.any { blocks[it].key == openBlock?.key } }
    val warmupAnchor = openRun?.takeIf { run ->
        run.any { index -> blocks[index].sets.any { it.warmup && !it.warmupDone } }
    }?.let { blocks[it.first].key }
    // A modifier or load just made a block a dedicated exercise ([ExerciseTwins]): Switch or Keep as is waits here.
    val twinPrompt = viewModel.twinPrompt
    val seenModifiers = viewModel.seenTwinModifiers
    LaunchedEffect(blocks, exercises) {
        // Do not consume a change before the catalogue has arrived after recreation.
        if (exercises.isEmpty()) return@LaunchedEffect
        val names = exercises.mapTo(HashSet()) { it.name.trim().lowercase() }
        blocks.forEachIndexed { at, block ->
            val now = block.first.modifiers
            // First sight of a block is no change: a rite that starts weighted is not asked about.
            val before = seenModifiers.put(block.key, now) ?: return@forEachIndexed
            if (before == now || viewModel.twinPrompt != null || block.sets.none { it.isPending }) return@forEachIndexed
            val base = exercises.firstOrNull { it.id == block.exerciseId } ?: return@forEachIndexed
            val res = ExerciseTwins.steer(base.name, before, now, !base.isWeighted, trialPrefs.twinKept) { it.trim().lowercase() in names }
                ?: return@forEachIndexed
            val twin = exercises.firstOrNull { it.name.equals(res.twin.dedicated, ignoreCase = true) } ?: return@forEachIndexed
            viewModel.twinPrompt = TwinTrialPrompt(
                block = block.key,
                baseName = base.name,
                twinId = twin.id,
                twinName = twin.name,
                modifiers = res.modifiers,
                keepKey = res.keepKey(base.name),
                split = block.sets.any { it.done && !it.warmup },
                fullSuperset = (Supersets.runAt(groups, at)?.count() ?: 0) >= Supersets.MAX_SIZE,
            )
        }
    }
    val supersetNumbers = remember(groups) { Supersets.numbers(groups) }
    // The logged set whose effort is being asked, while it is still logged and counted.
    val effortSet = effortFor?.let { id -> ui.sets.firstOrNull { it.id == id } }?.takeIf { it.done && !it.warmup }
    // shortcut: the rest-bar chips cover rep sets only (a hold falls back to the under-row strip); add a hold chip set if holds need rating from the rest bar.
    // Flips to false once when the rest runs out, so the effort question can move off the rest bar.
    // remember(rest), not produceState: a produceState keeps the old value for a frame after a new rest starts, so the footer drew once without the effort chips and then grew.
    val restRunningState = remember(rest) { mutableStateOf(rest?.let { !it.isOver(SystemClock.elapsedRealtime()) } ?: false) }
    LaunchedEffect(rest) {
        val left = rest?.let { it.endsAtMs - SystemClock.elapsedRealtime() } ?: 0L
        if (left > 0) {
            delay(left)
            restRunningState.value = false
        }
    }
    val restRunning = restRunningState.value
    // A set logged any other way (the lock screen, the notification) takes the question over; a set taken back loses it.
    val loggedIds = ui.sets.filter { it.done && !it.warmup }.map { it.id }
    var loggedSeen by remember { mutableStateOf<Set<Long>?>(null) }
    LaunchedEffect(loggedIds) {
        val now = loggedIds.toSet()
        val seen = loggedSeen
        loggedSeen = now
        val next = effortTarget(seen, now, effortFor, loggedIds)
        if (next != effortFor) effortFor = next
    }
    // Under the row (no rest bar) the question does not wait for ever: minutes later it is not about the set in hand.
    // Above slide to seal it waits: the last set is still the set in hand until the trial is sealed.
    LaunchedEffect(effortFor, restRunning, allLogged) {
        if (effortFor != null && !restRunning && !allLogged) {
            delay(EFFORT_ASK_MS)
            effortFor = null
        }
    }
    val effortAsk = effortSet?.let {
        effortAsk(restRunning, allLogged, metricOf(it.exerciseId) == ExerciseMetric.REPS, EffortSetting.enabled)
    } ?: EffortAsk.NONE
    val restChipsOn = effortAsk == EffortAsk.REST_BAR || effortAsk == EffortAsk.SEAL_BAR
    val underRowEffort = effortSet?.takeIf { effortAsk == EffortAsk.UNDER_ROW }
    // The live tally: what the ticked sets have earned, priced by the one function the seal uses.
    val doneForTally = remember(ui.sets) { ui.sets.filter { it.done && !it.warmup } }
    // Remembers what the last tick priced, so a tick that adds a set prices that set alone.
    val tallyMemo = remember { SessionXp.TallyMemo() }
    val tally = remember(xpBook, doneForTally, bodyweight) {
        xpBook?.tally(doneForTally, bodyweight, tallyMemo) ?: SessionXp.Tally.EMPTY
    }
    var gain by remember { mutableStateOf<LiveGain?>(null) }
    var gainSeen by remember { mutableStateOf<Set<Long>?>(null) }
    LaunchedEffect(tally) {
        val seen = gainSeen
        gainSeen = tally.gains.keys
        // The first read is a trial coming back, not a tick: nothing floats for it.
        if (seen == null) return@LaunchedEffect
        val fresh = tally.gains.keys - seen
        val id = fresh.lastOrNull() ?: return@LaunchedEffect
        val set = ui.sets.firstOrNull { it.id == id } ?: return@LaunchedEffect
        val amount = tally.gains.getValue(id)
        if (amount > 0) gain = LiveGain(++gainSerial, set.exerciseName, amount)
    }
    // In a superset the card follows the round, so ticking one movement opens its partner, whichever
    // door the tick came through.
    LaunchedEffect(nextSet?.id) {
        val at = blocks.indexOfFirst { it.key == nextSet?.blockKey }
        if (nextSet != null && Supersets.runAt(groups, at) != null) openOverride = null
    }
    LaunchedEffect(openBlock?.key) { editingSetId = null; openFolded = false }

    val seekOpen = remember { BringIntoViewRequester() }
    LaunchedEffect(warmupAnchor ?: openBlock?.key, warmupAnchor != null) {
        withFrameNanos { }
        seekOpen.bringIntoView()
    }
    LaunchedEffect(undo?.serial) {
        if (undo != null) {
            delay(UNDO_MS)
            undo = null
        }
    }
    LaunchedEffect(claiming) {
        // A claim that failed lets go; the slider has to come back to the start.
        if (!claiming && completion == null) slideReset++
    }

    // [seconds] is a timed set's figure when its clock logged it; otherwise the set's own.
    // Ticking the row (no [seconds]) logs a hold at the figure in its row with no timer needed; a
    // hold being counted stops into the adjust step first, and an open adjust step logs its figure.
    fun logActive(seconds: Int? = null) {
        val set = activeSet ?: return
        var logSeconds = seconds
        if (seconds == null) {
            val clock = viewModel.clocks.value[set.id]
            if (clock != null) {
                val tick = clock.onRowLog(SystemClock.elapsedRealtime())
                if (!tick.log) {
                    viewModel.setClock(set.id, tick.clock)
                    return
                }
                logSeconds = tick.seconds
            }
        }
        commit(set.copy(durationSec = logSeconds ?: set.durationSec, done = true))
        viewModel.setClock(set.id, null)
        effortFor = set.id
        undoSerial++
        undo = UndoPrompt.Logged(undoSerial, set.id, set.workingNumber(ui.sets))
        // In a superset the round moves to the partner whose turn it is; otherwise the card moves on once its last set is logged.
        val turn = Supersets.turnAfter(ui.sets, set.blockKey)
        if (turn != null) {
            openOverride = turn.position
        } else if (openBlock != null && openBlock.sets.none { it.isPending && it.id != set.id }) {
            openOverride = null
        }
    }

    fun offerRemovedUndo(message: UiText, removed: Repository.RemovedSets) {
        undoSerial++
        undo = UndoPrompt.Removed(undoSerial, message, removed)
    }

    fun offerRampUndo(setIds: List<Long>) {
        undoSerial++
        undo = UndoPrompt.Ramp(undoSerial, setIds)
    }

    fun undoLog(prompt: UndoPrompt.Logged) {
        ui.sets.firstOrNull { it.id == prompt.setId }?.let { commit(it.copy(done = false)) }
        if (effortFor == prompt.setId) effortFor = null
        // The rest belonged to the set that was just taken back.
        viewModel.skipRest()
        undo = null
    }

    // The slider is the only way to seal. Any unlogged set asks first.
    // Reads the live state, not this composition's snapshot: the slider holds
    // on to the reference it was first given, from before any set was logged.
    fun requestSeal() {
        val done = ui.sets.count { it.done }
        if (done == 0 || completion != null || claiming) return
        if (ui.sets.any { it.isPending }) confirmClaim = true else viewModel.complete()
    }

    val signedIn = (LocalContext.current.applicationContext as com.ironvellum.app.IronvellumApp)
        .accountRepository.account.collectAsStateWithLifecycle().value != null
    val secondsLeft = remember(ui.sets, exercises, focus, pace, restSettingsRevision, schemes) {
        val metrics = exercises.associate { it.id to it.metric }
        SessionClock.remainingSeconds(ui.sets, { metrics[it] }, focus, pace, trialPrefs::restPreferences) { block -> SchemePlan.restAfterTop(schemes[block]) }
    }
    val expanded = with(LocalDensity.current) { LocalWindowInfo.current.containerSize.width.toDp() >= 840.dp }

    /** The undo for the last log, removal, ramp or added exercise, while one is on offer. */
    @Composable
    fun SessionUndo(modifier: Modifier) {
        val prompt = undo ?: return
        UndoBar(
            message = prompt.message.asString(),
            onUndo = {
                when (prompt) {
                    is UndoPrompt.Logged -> undoLog(prompt)
                    is UndoPrompt.Removed -> {
                        viewModel.restoreSets(prompt.removed)
                        undo = null
                    }
                    is UndoPrompt.Ramp -> {
                        viewModel.removeSets(prompt.setIds)
                        undo = null
                    }
                    is UndoPrompt.Added -> {
                        // The movement just added is the last block holding it.
                        blocks.lastOrNull { it.exerciseId == prompt.exerciseId }?.let { viewModel.removeExercise(it.key) { } }
                        undo = null
                    }
                }
            },
            modifier = modifier,
        )
    }

    @Composable
    fun SessionFooter() {
        TrialFooter(
            allLogged = allLogged,
            rest = rest,
            nextSetNumber = activeSet?.workingNumber(ui.sets),
            nextLine = activeSet?.let { set ->
                val figure = setFigureText(set, metricOf(set.exerciseId), exercises.firstOrNull { it.id == set.exerciseId }?.isWeighted ?: false)
                val number = set.workingNumber(ui.sets)
                if (openRun != null || set.blockKey != openBlock?.key) {
                    stringResource(R.string.session_next_line_named, number, set.exerciseName, figure)
                } else {
                    stringResource(R.string.session_next_line, number, figure)
                }
            },
            noRestYet = activeSet?.let { Supersets.midRound(ui.sets, it) } == true,
            onLog = ::logActive,
            onExtend = viewModel::extendRest,
            onShorten = viewModel::shortenRest,
            onSkip = viewModel::skipRest,
            onSealed = ::requestSeal,
            slideReset = slideReset,
            effortSet = effortSet.takeIf { restChipsOn },
            effortLabel = effortSet?.let {
                if (it.kind == SetKind.TOP) {
                    stringResource(R.string.session_effort_label_top, it.exerciseName)
                } else {
                    stringResource(R.string.session_effort_label_set, it.exerciseName, it.workingNumber(ui.sets))
                }
            }.orEmpty(),
            onRate = { rpe -> effortSet?.let { viewModel.setRpe(it.id, rpe) } },
        )
    }

    // Once sealed the live trial is not drawn under the finish pages (the routine question opens over this screen,
    val displayTitle = session.title.ifBlank { session.label }.let { title ->
        if (session.deload) UiText.themed(R.string.manual_deload_session_title, R.string.manual_deload_session_title__t, title).asString() else title
    }
    // and it read "Trial in progress" behind a sealed trial).
    if (completion != null || session.completedAtMs != null) {
        Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
            Text(UiText.themed(R.string.session_sealed_placeholder_title, R.string.session_sealed_placeholder_title__t).asString(), style = MaterialTheme.typography.titleMedium, color = IronvellumColors.Ink)
            Text(displayTitle, style = MaterialTheme.typography.bodySmall, color = IronvellumColors.InkMuted)
        }
    } else Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            TrialHeader(
                title = session.title.ifBlank { session.label },
                deload = session.deload,
                deloadCut = viewModel.deloadCut,
                gain = gain,
                motion = animatorsOn(LocalContext.current),
                onGainGone = { id -> if (gain?.serial == id) gain = null },
                scrolled = scroll.canScrollBackward,
                done = doneCount,
                total = workCount,
                secondsLeft = secondsLeft,
                startedAtMs = session.startedAtMs,
                onBack = onExit,
                onMuscles = { showRiteMuscles = true },
                onLock = { locked = true },
                onAbandon = { confirmAbandon = true },
            )
            // Pinned under the header, not in the scrolling list: it is always there while blocked, so it must never
            // slide away under the header with the first exercise.
            Box(Modifier.padding(horizontal = 16.dp)) {
                NotificationBlockedNotice(
                    channelId = restChannel,
                    access = restAccess,
                    blockedText = stringResource(R.string.session_notifications_off_caption),
                    modifier = Modifier.padding(top = 8.dp, bottom = 4.dp),
                    compact = true,
                )
            }
            Row(Modifier.weight(1f).fillMaxWidth()) {
            Column(Modifier.weight(if (expanded) 1.4f else 1f).fillMaxHeight()) {
            Column(
                Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .onGloballyPositioned { bounds ->
                        bounds.boundsInRoot().let {
                            listTop = it.top
                            listBottom = it.bottom
                        }
                    }
                    .verticalScroll(scroll)
                    .padding(horizontal = 16.dp),
            ) {
                // A short trial keeps Add exercise, its name and the slider at the foot of the screen, over the log
                // bar, rather than floating under the last exercise; a long one scrolls them in after it.
                val viewport = with(LocalDensity.current) { (listBottom - listTop).coerceAtLeast(0f).toDp() }
                Column(Modifier.fillMaxWidth().heightIn(min = viewport), verticalArrangement = Arrangement.SpaceBetween) {
                Column(Modifier.fillMaxWidth()) {
                // A single Room-backed offer replaces the old reminder and legacy checklist.
                val preparation = warmupPreparation?.forWarmupSetting(viewModel.warmupEnabled)
                AnimatedVisibility(preparation != null && warmupOffered(preparation, viewModel.warmupEnabled) && doneCount == 0) {
                    preparation?.let {
                        Column {
                            if (preparationEntryFailure == PreparationKind.WARMUP) PreparationCaption(preparationText(R.string.preparation_error, R.string.preparation_error__t), error = true)
                            PreparationOfferCard(it,
                                { openPreparation(PreparationKind.WARMUP) }, { openPreparation(PreparationKind.WARMUP, change = true) },
                                { viewModel.skipPreparation(PreparationKind.WARMUP) },
                                onView = { openPreparation(PreparationKind.WARMUP, preview = true) })
                        }
                    }
                }
                var previousFolded = false

                fun removeSetFrom(block: TrialBlock, set: SessionSet) {
                    if (block.sets.size > 1) {
                        viewModel.removeSet(set.id) { offerRemovedUndo(UiText.res(R.string.session_undo_set_removed), it) }
                    } else {
                        viewModel.removeExercise(block.key) { offerRemovedUndo(UiText.res(R.string.session_undo_exercise_removed, block.first.exerciseName), it) }
                    }
                }

                @Composable
                fun BlockItem(blockIdx: Int, block: TrialBlock) {
                    val run = supersetRuns.firstOrNull { blockIdx in it }
                    if (run != null && blockIdx == run.first) {
                        val members = blocks.subList(run.first, run.last + 1)
                        key(block.key) {
                            val warmups = remember(members) { members.flatMap { member -> member.sets.filter { it.warmup } } }
                            if (warmups.isNotEmpty()) {
                                Spacer(Modifier.height(12.dp))
                                val shape = MaterialTheme.shapes.medium
                                Column(
                                    (if (block.key == warmupAnchor) Modifier.bringIntoViewRequester(seekOpen) else Modifier)
                                        .fillMaxWidth().clip(shape).background(IronvellumColors.Vault)
                                        .inkBorder(IronvellumColors.Rune, shape, 1.dp).padding(vertical = 8.dp),
                                ) {
                                    WarmupChecklist(warmups, editingSetId) {
                                        for (member in members) {
                                            val memberWarmups = warmups.filter { it.blockKey == member.key }
                                            if (memberWarmups.isEmpty()) continue
                                            val lift = member.first
                                            Text(
                                                Variation.label(lift.exerciseName, lift.modifiers),
                                                Modifier.padding(start = 20.dp, end = 16.dp, top = 8.dp),
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = FontWeight.SemiBold,
                                                color = IronvellumColors.Ink,
                                            )
                                            val weighted = exercises.firstOrNull { it.id == member.exerciseId }?.isWeighted == true
                                            memberWarmups.forEachIndexed { index, set ->
                                                key(set.id) {
                                                    TrialSetRow(
                                                        set = set,
                                                        metric = metricOf(member.exerciseId),
                                                        weighted = weighted,
                                                        state = if (editingSetId == set.id) RowState.EDITING else RowState.WARMUP,
                                                        label = stringResource(R.string.session_warmup_letter) + (index + 1),
                                                        newPeak = false,
                                                        onEdit = ::commit,
                                                        onTypeLoad = { editLoadFor = set },
                                                        onTypeFigure = { kind -> typing = set to kind },
                                                        onToggleEdit = { editingSetId = if (editingSetId == set.id) null else set.id },
                                                        onSetKind = { kind -> viewModel.setKind(set.id, kind) },
                                                        onWarmupDone = { done -> viewModel.setWarmupDone(set.id, done) },
                                                        warmupNumber = index + 1,
                                                        onUnlog = {},
                                                        onRemove = { removeSetFrom(member, set) },
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                                previousFolded = false
                            }
                        }
                    }
                    val rail = run?.let { RailPosition.of(blockIdx, it) }
                    val held = draggedExercise == block.position
                    // The blocks between where the held one was and where it would land step aside by its height.
                    val heldHeight = draggedExercise?.let { blockHeights[it] } ?: 0f
                    val shift by animateFloatAsState(
                        when {
                            held || fromIndex < 0 -> 0f
                            blockIdx in (fromIndex + 1)..dragTarget -> -heldHeight
                            blockIdx in dragTarget until fromIndex -> heldHeight
                            else -> 0f
                        },
                        label = "reorder shift",
                    )
                    // A superset's members share a thin rail in the left gutter, one segment per member.
                    Column(
                        (if (rail != null) Modifier.supersetRail(rail, if (block.key == openBlock?.key) OPEN_TITLE_CENTER else FOLDED_TITLE_CENTER) else Modifier)
                            // Before the layer, so these are layout positions without the drag shift.
                            .onGloballyPositioned {
                                // Unclipped, so a block partly scrolled out of the list still reports where it is.
                                val top = it.positionInRoot().y
                                val center = top + it.size.height / 2f
                                val before = blockTops[block.position]
                                // Folding at pick-up and scrolling move the held block's layout; the offset absorbs
                                // that move so the block stays under the finger. The fold itself is also scrolled
                                // back, so the rows around the finger stay where the lifter last saw them. An open
                                // card shrinks to its header at pick-up, so its top, not its centre, is what stays put.
                                if (held && before != null && top != before) {
                                    dragOffset -= top - before
                                    if (!dragSettled) {
                                        dragSettled = true
                                        // At the top of the list there is nothing to scroll back: a pad above the
                                        // first block takes up what the scroll could not.
                                        val delta = top - before
                                        dragPad = (-(delta - scroll.dispatchRawDelta(delta))).coerceAtLeast(0f)
                                    }
                                }
                                blockTops[block.position] = top
                                blockCenters[block.position] = center
                                blockHeights[block.position] = it.size.height.toFloat()
                                if (held) retarget()
                            }
                            .graphicsLayer {
                                translationY = if (held) dragOffset else shift
                                scaleX = if (held) 1.02f else 1f
                                scaleY = if (held) 1.02f else 1f
                                shadowElevation = if (held) 16.dp.toPx() else 0f
                            }
                            .then(
                                if (held) {
                                    Modifier.background(IronvellumColors.VaultHigh).inkBorder(IronvellumColors.Emerald, RectangleShape, 1.dp)
                                } else {
                                    Modifier
                                },
                            )
                            .zIndex(if (held) 1f else 0f),
                    ) {
                    key(block.key) {
                        val first = block.first
                        val metric = metricOf(block.exerciseId)
                        val exercise = exercises.firstOrNull { it.id == block.exerciseId }
                        val weighted = exercise?.isWeighted ?: false
                        if (block.key == openBlock?.key && !openFolded) {
                            Spacer(Modifier.height(12.dp))
                            val modifiersEditable = canEditModifiers(
                                exercise?.let(::applicableModifiers).orEmpty(),
                                first.modifiers,
                            )
                            val peak = remember(records, first.exerciseName, first.modifiers) {
                                // The peak of this lift in this variation: an assisted pull-up's peak is not the pull-up's.
                                val lift = Variation.liftKey(first.exerciseName, first.modifiers)
                                records.filterKeys { it.first == lift }.values.maxByOrNull { it.score }
                            }
                            OpenExerciseCard(
                                block = block,
                                metric = metric,
                                weighted = weighted,
                                gradeSuggestions = (block.sets.mapNotNull { it.grade?.takeIf(String::isNotBlank) } + recentGrades[block.exerciseId].orEmpty()).distinct(),
                                reference = referenceLine(exercise, metric, lastLogged[block.exerciseId, Variation.key(first.modifiers)], peak),
                                suggestion = suggestions[block.key]?.let { offered ->
                                    SuggestionOffer(
                                        suggestion = offered,
                                        onAccept = { viewModel.acceptSuggestion(block.key) },
                                        onDismiss = { viewModel.dismissSuggestion(block.key) },
                                    )
                                },
                                applied = appliedSuggestions[block.key]?.let { taken ->
                                    AppliedOffer(
                                        suggestion = taken,
                                        onUndo = { viewModel.undoSuggestion(block.key) },
                                        onDismiss = { viewModel.dismissSuggestion(block.key) },
                                    )
                                },
                                note = exerciseNotes[block.exerciseId],
                                lastNote = lastNotes[block.exerciseId].takeUnless { expanded },
                                onNote = if (expanded) null else { { noteForExercise = block.exerciseId } },
                                modifiersEditable = modifiersEditable,
                                activeSetId = if (activeSet?.blockKey == block.key) activeSet.id else null,
                                editingSetId = editingSetId,
                                newPeaks = newPeakSetIds(block.sets, metric, peakBook),
                                canMoveUp = blockIdx > 0,
                                canMoveDown = blockIdx < blocks.lastIndex,
                                onInfo = { infoFor = block.exerciseId },
                                onFold = { editingSetId = null; openFolded = true },
                                onEditModifiers = { editModifiersFor = block.position },
                                onMove = { up -> viewModel.moveExercise(first.exercisePosition, up) },
                                onChangeExercise = { swapExerciseFor = block.key },
                                onEditLoad = if (metric.isStrength || (metric == ExerciseMetric.DURATION && weighted)) {
                                    { editLoadFor = block.sets.firstOrNull { it.isPending } ?: block.sets.last() }
                                } else {
                                    null
                                },
                                // Before anything is logged, on a loaded movement with no warm-up yet.
                                onWarmup = if (
                                    exercise != null && block.sets.none { it.warmup || it.done } &&
                                    WarmupRamp.planFor(
                                        exercise.name, exercise.muscleGroup.name, metric, first.weightKg,
                                        kit = ProgramAnswersStore.kit, weighted = weighted, unit = Units.forExercise(first.exerciseName),
                                    ).isNotEmpty()
                                ) {
                                    { viewModel.addWarmupRamp(block.key, ::offerRampUndo) }
                                } else {
                                    null
                                },
                                restOff = if (metric == ExerciseMetric.REPS || metric == ExerciseMetric.HOLD) restOffMovements.contains(first.exerciseName.trim().lowercase()) else null,
                                onRestOff = { off ->
                                    trialPrefs.setRestOffFor(first.exerciseName, off)
                                    restOffMovements = trialPrefs.restOffNames()
                                    // Turning it off mid-rest ends the rest that is running.
                                    if (off) viewModel.skipRest()
                                },
                                onRestChanged = { restSettingsRevision++ },
                                onAddSet = {
                                    val base = block.sets.lastOrNull { !it.warmup } ?: first
                                    val copySeconds = when (metric) {
                                        ExerciseMetric.HOLD -> base.durationSec ?: DEFAULT_HOLD_SECONDS
                                        ExerciseMetric.DURATION, ExerciseMetric.DISTANCE_TIME -> base.durationSec
                                        ExerciseMetric.REPS, ExerciseMetric.ATTEMPTS_GRADE -> null
                                    }
                                    viewModel.addSet(
                                        block.key,
                                        base.reps,
                                        base.weightKg,
                                        base.modifiers,
                                        copySeconds,
                                        base.distanceM,
                                        base.grade,
                                    )
                                },
                                onRemoveSet = { set -> removeSetFrom(block, set) },
                                onRemoveExercise = {
                                    if (block.sets.any { it.done && !it.warmup }) {
                                        confirmRemoveExercise = block.position
                                    } else {
                                        viewModel.removeExercise(block.key) { offerRemovedUndo(UiText.res(R.string.session_undo_exercise_removed, first.exerciseName), it) }
                                    }
                                },
                                onPlates = if (GearRequirements.isBarbellLift(first.exerciseName)) ({ platesFor = block.position }) else null,
                                superset = supersetNumbers[blockIdx]?.let { number ->
                                    SupersetLine(number, Supersets.turnAfter(ui.sets, block.key)?.let { turn -> blocks.firstOrNull { it.key == turn }?.first?.exerciseName })
                                },
                                onUnlink = { viewModel.unlink(block.key) },
                                supersetWith = blocks.getOrNull(blockIdx + 1)?.takeIf { Supersets.canLink(groups, blockIdx, blockIdx + 1) }
                                    ?.first?.exerciseName,
                                onSuperset = { viewModel.linkWithNext(block.key) },
                                effortSetId = underRowEffort?.id,
                                dockEffortSetId = effortSet?.takeIf { restChipsOn }?.id,
                                onRpe = { set, rpe -> viewModel.setRpe(set.id, rpe) },
                                hints = if (metric == ExerciseMetric.REPS || metric == ExerciseMetric.HOLD) {
                                    val scheme = schemes[block.key]
                                        ?: if (block.sets.any { it.kind == SetKind.TOP }) SetScheme(type = SchemeType.TOP_BACKOFF) else SetScheme.DEFAULT
                                    val lift = LiftLoading(
                                        stepKg = Progression.weightStepKg(exercise?.muscleGroup?.name.orEmpty(), first.exerciseName),
                                        worn = WornLoad.forLift(ProgramAnswersStore.kit, first.exerciseName, weighted, metric),
                                        unit = Units.forExercise(first.exerciseName),
                                        bodyweightKg = bodyweight,
                                        bodyweightLift = !weighted,
                                        bodyShare = MovementDifficulty.bodyShare(first.exerciseName, first.modifiers),
                                        assisted = BodyShare.isAssisted(first.exerciseName),
                                    )
                                    val pendingTop = block.sets.firstOrNull { it.kind == SetKind.TOP && it.isPending }
                                    val wouldPeak = pendingTop != null && newPeakSetIds(listOf(pendingTop.copy(done = true)), metric, peakBook).isNotEmpty()
                                    TrialHints.forLift(block.sets, scheme, lastTops[block.key], wouldPeak, lift, { kg -> kgLabel(kg, weighted, first.exerciseName) }, hold = metric == ExerciseMetric.HOLD)
                                } else {
                                    emptyMap()
                                },
                                onMakeTopSet = run {
                                    val working = block.sets.filter { !it.warmup }
                                    if (metric == ExerciseMetric.REPS && first.supersetGroup == null && working.size >= 2 && working.none { it.kind == SetKind.TOP }) {
                                        { viewModel.makeTopSet(block.key) { Toast.makeText(screenContext, resText(R.string.session_top_set_refused), Toast.LENGTH_SHORT).show() } }
                                    } else {
                                        null
                                    }
                                },
                                onAddDrop = block.sets.lastOrNull { !it.warmup }?.takeIf { metric == ExerciseMetric.REPS && first.supersetGroup == null }?.let { last ->
                                    { viewModel.addDropAfter(last.id) { Toast.makeText(screenContext, resText(R.string.session_drop_refused), Toast.LENGTH_SHORT).show() } }
                                },
                                onEndDrops = viewModel::endDropsAfter,
                                xpBySet = tally.gains,
                                onEdit = ::commit,
                                timed = true,
                                clocks = clocks,
                                timedAlert = trialPrefs.restAlert,
                                onClock = viewModel::setClock,
                                onTimedLog = { seconds -> logActive(seconds) },
                                onTypeLoad = { editLoadFor = it },
                                onTypeFigure = { set, kind -> typing = set to kind },
                                // The set in hand stays open; any other set opens to edit and closes again.
                                onToggleEdit = { set -> editingSetId = if (editingSetId == set.id) null else set.id },
                                onSetKind = { set, kind -> viewModel.setKind(set.id, kind) },
                                onWarmupDone = { set, done -> viewModel.setWarmupDone(set.id, done) },
                                sharedWarmups = run != null,
                                onUnlog = { set ->
                                    commit(set.copy(done = false))
                                    editingSetId = null
                                },
                                modifier = if (warmupAnchor == null) Modifier.bringIntoViewRequester(seekOpen) else Modifier,
                                headerModifier = exerciseDragModifier(block.position),
                                // While any block is held every card shows only its header, so the whole trial is in reach.
                                compact = draggedExercise != null,
                                framed = false,
                            )
                            if (blockIdx < blocks.lastIndex && draggedExercise == null) {
                                FolderRuleFull()
                                Text(
                                    stringResource(R.string.session_up_next),
                                    style = MaterialTheme.typography.labelSmall,
                                    letterSpacing = 3.sp,
                                    color = IronvellumColors.InkMuted,
                                    modifier = Modifier.padding(start = 16.dp, top = 14.dp, bottom = 2.dp),
                                )
                            } else {
                                Spacer(Modifier.height(12.dp))
                            }
                            previousFolded = false
                        } else {
                            // The rule belongs to the gap above, not the row: a held row swaps it for a same-height gap, so
                            // nothing shifts and the rule doesn't ride over the row's highlighted edge.
                            if (previousFolded) if (held) Spacer(Modifier.height(1.dp)) else FolderRule()
                            FoldedExerciseRow(
                                name = first.exerciseName,
                                subline = foldedSubline(block, metric, weighted).let { progress ->
                                    supersetNumbers[blockIdx]?.let { stringResource(R.string.session_folded_superset, it, progress) } ?: progress
                                },
                                done = block.sets.count { it.done },
                                total = block.sets.count { !it.warmup },
                                hasNote = exerciseNotes[block.exerciseId] != null,
                                current = block.key == openBlock?.key,
                                onOpen = { openOverride = block.position; openFolded = false },
                                modifier = exerciseDragModifier(block.position),
                            )
                            previousFolded = true
                            // The card moved on (its last set, or a superset partner opening), so the question
                            // about the set just logged sits under that set's own exercise, never on another card.
                            if (underRowEffort != null && underRowEffort.blockKey == block.key) {
                                EffortStrip(
                                    setLabel = underRowEffort.workingNumber(ui.sets).toString(),
                                    rpe = underRowEffort.rpe,
                                    onPick = { viewModel.setRpe(underRowEffort.id, it) },
                                    modifier = Modifier.padding(top = 4.dp, bottom = 8.dp),
                                )
                                previousFolded = false
                            }
                        }
                    }
                    }
                }
                if (dragPad > 0f) Spacer(Modifier.height(with(LocalDensity.current) { dragPad.toDp() }))
                blocks.forEachIndexed { blockIdx, block -> BlockItem(blockIdx, block) }
                }
                Column(Modifier.fillMaxWidth()) {
                Spacer(Modifier.height(16.dp))
                TrialEndRows(
                    nameValue = session.title.ifBlank { null }
                        ?: stringResource(R.string.session_name_default, session.label, formatDate(session.startedAtMs, "d MMM")),
                    nameSet = session.title.isNotBlank(),
                    noteValue = session.note.lineSequence().firstOrNull { it.isNotBlank() }
                        ?: session.privateNote.lineSequence().firstOrNull { it.isNotBlank() },
                    onAddExercise = { showExercisePicker = true },
                    onDetails = { showDetails = true },
                )
                // With no working sets the footer already docks the disabled bar, so the list must not add a second.
                if (!allLogged && workCount > 0) {
                    // Sealing early: the same slider the footer shows once every set is logged.
                    Spacer(Modifier.height(32.dp))
                    SlideToSeal(
                        label = if (anyDone) {
                            UiText.themedPlural(R.plurals.session_slide_left, R.plurals.session_slide_left__t, unlogged).asString()
                        } else {
                            UiText.themed(R.string.session_slide_log_first, R.string.session_slide_log_first__t).asString()
                        },
                        enabled = anyDone && !claiming,
                        onSealed = ::requestSeal,
                        resetKey = slideReset,
                        trackColor = IronvellumColors.Vault,
                    )
                }
                Spacer(Modifier.height(24.dp))
                }
                }
            }
            if (!expanded) {
                // Above the dock, in the layout rather than over it: the list gives up the room for a moment
                // instead of having its last rows covered.
                SessionUndo(Modifier.padding(horizontal = 16.dp, vertical = 8.dp))
                SessionFooter()
            }
            }
            if (expanded) {
                Column(
                    Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberScrollState()).padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    SessionFooter()
                    val upcoming = blocks.dropWhile { it.key != openBlock?.key }
                        .drop(1).firstOrNull { block -> block.sets.any { it.isPending } }
                    upcoming?.sets?.firstOrNull { it.isPending }?.let { set ->
                        Text(
                            stringResource(R.string.session_next_line_named, set.workingNumber(ui.sets), set.exerciseName,
                                setFigureText(set, metricOf(set.exerciseId), exercises.firstOrNull { it.id == set.exerciseId }?.isWeighted ?: false)),
                            style = MaterialTheme.typography.bodyMedium,
                            color = IronvellumColors.Ink,
                        )
                    }
                    openBlock?.let { block ->
                        ExerciseGuides.forName(block.first.exerciseName)?.let { guide ->
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(stringResource(R.string.infosheet_page_form), style = MaterialTheme.typography.labelMedium, color = IronvellumColors.Ink)
                                if (guide.setup.isNotBlank()) {
                                    Text(guide.setup, style = MaterialTheme.typography.bodySmall, color = IronvellumColors.InkMuted)
                                }
                                guide.cues.forEach { cue ->
                                    Text(cue, style = MaterialTheme.typography.bodySmall, color = IronvellumColors.InkMuted)
                                }
                            }
                        }
                        ExerciseNoteRow(block.first.exerciseName, exerciseNotes[block.exerciseId]) {
                            noteForExercise = block.exerciseId
                        }
                        lastNotes[block.exerciseId]?.let { note ->
                            Text(stringResource(R.string.session_last_note, note), style = MaterialTheme.typography.bodySmall, color = IronvellumColors.InkMuted)
                        }
                    }
                }
            }
            }
        }
        // Wide screens float it over the list's foot; the phone layout sets it above the dock instead.
        if (expanded) SessionUndo(Modifier.align(Alignment.BottomCenter).padding(horizontal = 16.dp).padding(bottom = 8.dp))
        // Last child, so nothing above it (the Undo bar included) can take a touch while locked.
        if (locked) {
            PocketLockOverlay(
                rest = rest,
                nextLine = activeSet?.let { set ->
                    stringResource(
                        R.string.session_next_line_named,
                        set.workingNumber(ui.sets),
                        set.exerciseName,
                        setFigureText(set, metricOf(set.exerciseId), exercises.firstOrNull { it.id == set.exerciseId }?.isWeighted ?: false),
                    )
                },
                onUnlock = { locked = false },
            )
        }
    }

    if (confirmAbandon) {
        IronvellumDialog(
            onDismissRequest = { confirmAbandon = false },
            title = { Text(UiText.themed(R.string.session_abandon_title, R.string.session_abandon_title__t).asString()) },
            text = { Text(UiText.themed(R.string.session_abandon_text, R.string.session_abandon_text__t).asString()) },
            // Staying is the filled action; abandoning wears the danger style, so a
            // reflex tap on the bright button never erases the trial.
            confirmButton = {
                IronvellumButton(
                    stringResource(R.string.session_abandon_button),
                    danger = true,
                    onClick = {
                        confirmAbandon = false
                        viewModel.abandon(onExit)
                    },
                )
            },
            dismissButton = {
                IronvellumButton(stringResource(R.string.session_keep_going_button), onClick = { confirmAbandon = false })
            },
        )
    }

    confirmRemoveExercise?.let { position ->
        val rows = blocks.firstOrNull { it.position == position }?.sets.orEmpty()
        val name = rows.firstOrNull()?.exerciseName
        if (name == null) {
            confirmRemoveExercise = null
        } else {
            val logged = rows.count { it.done && !it.warmup }
            IronvellumDialog(
                onDismissRequest = { confirmRemoveExercise = null },
                title = { Text(stringResource(R.string.session_remove_title, name)) },
                text = { Text(UiText.plural(R.plurals.session_remove_text, logged).asString()) },
                // Keeping it is the filled action: a reflex tap removes nothing.
                confirmButton = { IronvellumButton(stringResource(R.string.session_keep_it_button), onClick = { confirmRemoveExercise = null }) },
                dismissButton = {
                    IronvellumButton(
                        stringResource(R.string.session_remove_button),
                        danger = true,
                        onClick = {
                            confirmRemoveExercise = null
                            blocks.firstOrNull { it.position == position }?.let { b ->
                                viewModel.removeExercise(b.key) { offerRemovedUndo(UiText.res(R.string.session_undo_exercise_removed, name), it) }
                            }
                        },
                    )
                },
            )
        }
    }

    if (confirmClaim) {
        val declined: () -> Unit = {
            confirmClaim = false
            slideReset++
        }
        IronvellumDialog(
            onDismissRequest = declined,
            title = {
                Text(
                    if (unlogged == 0) {
                        UiText.themed(R.string.session_seal_title, R.string.session_seal_title__t).asString()
                    } else {
                        UiText.themedPlural(R.plurals.session_seal_unlogged_title, R.plurals.session_seal_unlogged_title__t, unlogged).asString()
                    },
                )
            },
            text = {
                Text(
                    if (unlogged == 0) {
                        UiText.themed(R.string.session_seal_confirm_text, R.string.session_seal_confirm_text__t).asString()
                    } else {
                        UiText.plural(R.plurals.session_seal_unlogged_text, unlogged).asString()
                    },
                )
            },
            // Sealing is the deliberate action here, so it takes the confirm
            // slot; KEEP GOING is the safe default.
            confirmButton = {
                IronvellumButton(
                    if (unlogged == 0) Words.seal.c else UiText.themed(R.string.session_seal_anyway_button, R.string.session_seal_anyway_button__t).asString(),
                    onClick = {
                        confirmClaim = false
                        viewModel.complete()
                    },
                )
            },
            dismissButton = {
                IronvellumButton(stringResource(R.string.session_keep_going_button), quiet = true, onClick = declined)
            },
        )
    }

    platesFor?.let { position ->
        val sets = blocks.firstOrNull { it.position == position }?.sets.orEmpty().filter { !it.warmup }
        val set = sets.firstOrNull { it.isPending } ?: sets.lastOrNull()
        if (set != null) {
            PlateSheet(
                exerciseName = set.exerciseName,
                setLabel = stringResource(R.string.session_plate_set_label, set.workingNumber(ui.sets)),
                loadKg = set.weightKg,
                onUse = { kg ->
                    commit(set.copy(weightKg = kg))
                    platesFor = null
                },
                onDismiss = { platesFor = null },
            )
        }
    }

    editLoadFor?.let { target ->
        val unit = remember(target.id) { Units.forExercise(target.exerciseName) }
        val initial = target.weightKg?.let { loadText(it, unit) }.orEmpty()
        var field by remember(target.id) { mutableStateOf(TextFieldValue(initial, TextRange(0, initial.length))) }
        val parsed = parseLoadKg(field.text, unit)
        // This set, every later set of the exercise not yet ticked off (a
        // working weight usually holds for the rest of the exercise), and every
        // later TICKED set logged at this set's old load: correcting a load
        // typed wrong on all five ticked sets was five dialogs. A ticked set at
        // a different load was a deliberate change and is left alone.
        val following = ui.sets.filter {
            it.blockKey == target.blockKey && it.setIndex >= target.setIndex &&
                // A top set's load is not the back-offs' (nor a drop's): the sets that follow are the ones of its own kind.
                (it.id == target.id || (!it.warmup && it.kind == target.kind && (!it.done || it.weightKg == target.weightKg)))
        }
        val focus = remember { FocusRequester() }
        LaunchedEffect(target.id) { focus.requestFocus() }
        fun apply(sets: List<SessionSet>) {
            val kg = parsed.getOrNull() ?: return
            sets.forEach { applyLoad(it, enteredLoadKg(field.text, kg, it.exerciseName)) }
            editLoadFor = null
        }
        IronvellumDialog(
            // No Cancel: back and an outside tap already dismiss, and a third
            // button wrapped the row into a ragged stack at 360dp.
            onDismissRequest = { editLoadFor = null },
            title = {
                Column {
                    Text(
                        target.exerciseName,
                        style = MaterialTheme.typography.titleMedium,
                        color = IronvellumColors.Ink,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        stringResource(R.string.session_load_dialog_set, target.workingNumber(ui.sets)),
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = ChakraPetch,
                        color = IronvellumColors.InkMuted,
                        letterSpacing = 2.sp,
                    )
                }
            },
            text = {
                OutlinedTextField(
                    shape = MaterialTheme.shapes.small,
                    value = field,
                    onValueChange = { field = cleanLoadInput(it) },
                    singleLine = true,
                    label = {
                        val each = GearRequirements.loadIsEach(target.exerciseName)
                        Text(stringResource(if (each) R.string.session_load_field_label_each else R.string.session_load_field_label, unit.label))
                    },
                    placeholder = { Text(stringResource(R.string.session_load_placeholder)) },
                    isError = parsed.isFailure,
                    supportingText = if (parsed.isFailure) {
                        { Text(stringResource(R.string.session_load_error, Loads.ceilingText(MAX_LOAD_KG, unit), unit.label)) }
                    } else {
                        parsed.getOrNull()?.takeIf { field.text.isNotBlank() }?.let { kg ->
                            Units.equivalent(kg, unit)?.let { equivalent -> { Text(equivalent) } }
                        }
                    },
                    keyboardOptions = decimalKeyboard(),
                    colors = fieldColors(accent = IronvellumColors.SystemGreen),
                    modifier = Modifier.fillMaxWidth().focusRequester(focus),
                )
            },
            confirmButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    val many = following.size > 1
                    IronvellumButton(
                        stringResource(R.string.session_load_this_set),
                        quiet = many,
                        enabled = parsed.isSuccess,
                        onClick = { apply(listOf(target)) },
                    )
                    if (many) {
                        IronvellumButton(
                            UiText.plural(R.plurals.session_load_all_sets, following.size).asString(),
                            enabled = parsed.isSuccess,
                            onClick = { apply(following) },
                        )
                    }
                }
            },
        )
    }

    typing?.let { (target, kind) ->
        FigureEntryDialog(
            set = target,
            number = target.workingNumber(ui.sets),
            kind = kind,
            onApply = { n ->
                // The set as it stands now, not as it stood when the dialog opened.
                val current = ui.sets.firstOrNull { it.id == target.id } ?: target
                commit(current.withTypedFigure(kind, n))
                typing = null
            },
            onDismiss = { typing = null },
        )
    }

    if (showDetails) {
        TrialDetailsDialog(
            name = session.title,
            nameHint = stringResource(R.string.session_name_default, session.label, formatDate(session.startedAtMs, "d MMM")),
            publicNote = session.note,
            privateNote = session.privateNote,
            signedIn = signedIn,
            onSave = { name, publicNote, privateNote ->
                viewModel.setSessionTitle(name)
                viewModel.setSessionNote(publicNote)
                viewModel.setSessionPrivateNote(privateNote)
                showDetails = false
            },
            onDismiss = { showDetails = false },
        )
    }

    noteForExercise?.let { exerciseId ->
        val name = ui.sets.firstOrNull { it.exerciseId == exerciseId }?.exerciseName
        if (name == null) {
            noteForExercise = null
        } else {
            ExerciseNoteDialog(
                name = name,
                current = exerciseNotes[exerciseId].orEmpty(),
                lastNote = lastNotes[exerciseId],
                onSave = {
                    viewModel.setExerciseNote(exerciseId, it)
                    noteForExercise = null
                },
                onDismiss = { noteForExercise = null },
            )
        }
    }

    if (showRiteMuscles) {
        RiteMusclesSheet(
            title = session.label,
            entries = ui.sets.groupBy { it.exercisePosition }.toSortedMap().values.map { rows ->
                val first = rows.first()
                PlannedEntry(first.exerciseName, sets = rows.size, reps = first.reps, targetWeightKg = null, modifiers = first.modifiers)
            },
            onDismiss = { showRiteMuscles = false },
        )
    }
    twinPrompt?.let { prompt ->
        TwinSwitchDialog(
            twinName = prompt.twinName,
            // After a restore the catalogue may no longer hold it: Keep as is still answers, Switch cannot.
            canSwitch = exercises.any { it.id == prompt.twinId },
            notes = buildList {
                if (prompt.split) add(stringResource(R.string.twin_switch_split_note, prompt.baseName))
                if (prompt.split && prompt.fullSuperset) add(stringResource(R.string.twin_switch_unlink_note))
            },
            onSwitch = {
                viewModel.takeTwinPrompt()?.let {
                    viewModel.switchToTwin(it.block, it.twinId, it.modifiers)
                }
            },
            onKeep = {
                viewModel.takeTwinPrompt()?.let { trialPrefs.keepTwin(it.keepKey) }
            },
            onDismiss = { viewModel.takeTwinPrompt() },
        )
    }
    editModifiersFor?.let { position ->
        val block = blocks.firstOrNull { it.position == position }
        val current = block?.sets?.firstOrNull()
        ModifierPickerDialog(
            exerciseName = current?.exerciseName ?: stringResource(R.string.session_exercise_fallback),
            applicable = exercises.firstOrNull { it.id == block?.exerciseId }?.let(::applicableModifiers).orEmpty(),
            current = current?.modifiers.orEmpty(),
            onConfirm = { picked ->
                block?.let { viewModel.setModifiers(it.key, picked) }
                editModifiersFor = null
            },
            onDismiss = { editModifiersFor = null },
        )
    }

    infoFor?.let { exerciseId ->
        val exercise = exercises.firstOrNull { it.id == exerciseId }
        val current = ui.sets.firstOrNull { it.exerciseId == exerciseId }
        // The block can vanish under an open dialog (last set deleted); then
        // there is nothing to show and the dialog simply does not draw.
        if (exercise != null && current != null) {
            ExerciseInfoSheet(
                exercise = exercise,
                // Sealed trials only: the live one is never its own "last".
                lastLine = lastLogged[exerciseId, Variation.key(current.modifiers)]?.let { lastLoggedLine(it, exercise, System.currentTimeMillis()) },
                onDismiss = { infoFor = null },
                onPick = null,
                modifiers = current.modifiers,
            )
        } else {
            // Forget the block, or re-adding it later would reopen the sheet unasked.
            LaunchedEffect(exerciseId) { infoFor = null }
        }
    }

    swapExerciseFor?.let { block ->
        ExercisePickerSheet(
            exercises = exercises,
            onPick = { exercise ->
                viewModel.swapExercise(block, exercise)
                swapExerciseFor = null
                openOverride = block.position
            },
            onDismiss = { swapExerciseFor = null },
            title = stringResource(R.string.amend_change_exercise_title),
        )
    }
    if (showExercisePicker) {
        // Opens at once; while the first report is still loading the list has no marks, and they appear when it lands.
        val fatigue = remember(pickerFatigueReport, FatigueAdviceSetting.enabled) {
            if (FatigueAdviceSetting.enabled && pickerFatigueReport != null) {
                Muscle.entries.associateWith { pickerFatigueReport.levelAt(it, pickerFatigueReport.nowMs) }
            } else {
                emptyMap()
            }
        }
        ExercisePickerSheet(
            exercises = exercises,
            fatigue = fatigue,
            onPick = { exercise ->
                viewModel.addExercise(exercise)
                openOverride = blocks.maxOfOrNull { it.position }?.plus(1) ?: 0
                showExercisePicker = false
                undoSerial++
                undo = UndoPrompt.Added(undoSerial, exercise.id, exercise.name)
            },
            onDismiss = { showExercisePicker = false },
        )
    }

    var shareRender by remember { mutableStateOf<((Boolean, Boolean) -> String)?>(null) }

    // Celebrate first, then ask about the routine, then leave. The stage lives
    // in the view model, so a rotation resumes where the lifter was; the
    // session is already completed and paid, whatever the answer.
    val result = completion
    if (result != null || sealedSummary != null && !claiming && recoveryReady) {
        // Today's own deed and crest pages wait until this story, routine question included, is over.
        HoldsCelebration()
        val hasXp = result?.let(CelebrationFlow::hasXpPage) == true
        val hasLevel = result?.let(CelebrationFlow::hasLevelUp) == true
        val hasDeeds = result?.let { CelebrationFlow.deedsOf(it).isNotEmpty() } == true
        when (val stage = CelebrationFlow.resolve(finish, hasXp, hasLevel, hasDeeds)) {
            SessionViewModel.Finish.ROUTINE -> {
                val offer = routineUpdate
                if (offer != null) {
                    // A set left unticked still counts as a row, so it never
                    // lowers the set count (RoutineUpdate.propose); the title
                    // says so whenever an offered movement has one.
                    val offered = offer.changes.map { it.before.exerciseId }.toSet()
                    val shortDay = ui.sets.any { it.isPending && it.exerciseId in offered }
                    RoutineUpdateDialog(
                        offer = offer,
                        shortDay = shortDay,
                        weightedOf = { id -> exercises.firstOrNull { it.id == id }?.isWeighted ?: false },
                        onUpdate = viewModel::applyRoutineUpdate,
                        onKeep = viewModel::keepPlan,
                    )
                } else {
                    // Answered, or nothing to ask: the finished session is done.
                    LaunchedEffect(result) { onSealed() }
                }
            }
            SessionViewModel.Finish.PHOTO -> if (photoOffered) {
                PhotoOfferPage(
                    saving = viewModel.photoSaving,
                    failed = viewModel.photoFailed,
                    onPicked = viewModel::savePhoto,
                    onSkip = { viewModel.advanceFinish(SessionViewModel.Finish.ROUTINE) },
                )
            } else {
                // Nothing to offer (a photo is already kept for today): straight on to the routine question.
                LaunchedEffect(result) { viewModel.advanceFinish(SessionViewModel.Finish.ROUTINE) }
            }
            else -> if (result == null) {
                sealedSummary?.let { summary -> RecoveredSessionSummary(summary, preparationContent = { CooldownCard() },
                    onDone = { viewModel.advanceFinish(SessionViewModel.Finish.PHOTO) },
                    onShare = {
                        shareRender = { notes, effort -> WorkoutShare.format(summary.session, ui.sets, exercises.associateBy { it.id },
                            targets = shareTargets, exerciseNotes = exerciseNotes, includeNotes = notes, unit = Units.current,
                            includeEffort = effort, effortScale = EffortSetting.scale, exerciseUnits = Units.exerciseOverrides) }
                    }) }
            } else TrialCelebration(
                stage = stage,
                result = result,
                title = session.title.ifBlank { session.label },
                peaks = peaks,
                totals = remember(ui.sets, exercises) { WorkoutShare.totals(ui.sets, exercises.associateBy { it.id }) },
                sex = sex,
                wornTitleId = wornTitleId,
                reopenUntilMs = session.completedAtMs?.let { it + SealedReopen.WINDOW_MS },
                onContinue = { viewModel.advanceFinish(CelebrationFlow.after(stage, hasXp, hasLevel, hasDeeds)) },
                onSkipToSummary = { viewModel.advanceFinish(SessionViewModel.Finish.SUMMARY) },
                onWear = viewModel::wearTitle,
                onShare = {
                    // The session row in the flow may not have refreshed yet;
                    // the completion result carries the authoritative figures.
                    val sealed = session.copy(
                        completedAtMs = session.completedAtMs ?: System.currentTimeMillis(),
                        xpAwarded = result.xpAwarded,
                        strengthScore = result.strengthScore,
                    )
                    val sets = ui.sets
                    val catalogue = exercises.associateBy { it.id }
                    val notes = exerciseNotes
                    val targets = shareTargets
                    shareRender = { includeNotes, includeEffort ->
                        WorkoutShare.format(
                            sealed,
                            sets,
                            catalogue,
                            peaks = peaks,
                            targets = targets,
                            exerciseNotes = notes,
                            includeNotes = includeNotes,
                            unit = Units.current,
                            includeEffort = includeEffort,
                            effortScale = EffortSetting.scale,
                            exerciseUnits = Units.exerciseOverrides,
                        )
                    }
                },
                onReopen = { confirmReopen = true },
                preparationContent = { CooldownCard() },
            )
        }
    }

    if (confirmReopen) {
        IronvellumDialog(
            onDismissRequest = { confirmReopen = false },
            title = { Text(UiText.themed(R.string.session_reopen_title, R.string.session_reopen_title__t).asString()) },
            text = { Text(UiText.themed(R.string.session_reopen_text, R.string.session_reopen_text__t).asString()) },
            // Keeping it sealed is the filled action: a reflex tap changes nothing.
            confirmButton = {
                IronvellumButton(
                    UiText.themed(R.string.session_reopen_keep_button, R.string.session_reopen_keep_button__t).asString(),
                    onClick = { confirmReopen = false },
                )
            },
            dismissButton = {
                IronvellumButton(
                    stringResource(R.string.session_reopen_button),
                    quiet = true,
                    onClick = {
                        confirmReopen = false
                        viewModel.reopen(
                            onReopened = { slideReset++ },
                            onRefused = { reopenRefusal = it },
                        )
                    },
                )
            },
        )
    }

    reopenRefusal?.let { reason ->
        IronvellumDialog(
            onDismissRequest = { reopenRefusal = null },
            title = { Text(UiText.themed(R.string.session_reopen_refused_title, R.string.session_reopen_refused_title__t).asString()) },
            text = { Text(reopenRefusalText(reason).asString()) },
            confirmButton = { IronvellumButton(stringResource(R.string.session_ok_button), onClick = { reopenRefusal = null }) },
        )
    }

    shareRender?.let { render ->
        ShareCardDialog(
            render = render,
            hasNotes = exerciseNotes.isNotEmpty(),
            hasEffort = ui.sets.any { it.rpe != null },
            onDismiss = { shareRender = null },
        )
    }
}

/** Why a trial cannot be reopened, in the words the dialog shows. */
private fun reopenRefusalText(reason: SealedReopen.Refusal): UiText = when (reason) {
    SealedReopen.Refusal.NOT_SEALED -> UiText.themed(R.string.session_reopen_refused_open, R.string.session_reopen_refused_open__t)
    SealedReopen.Refusal.WINDOW_CLOSED -> UiText.themed(R.string.session_reopen_refused_window, R.string.session_reopen_refused_window__t)
    SealedReopen.Refusal.ANOTHER_LIVE -> UiText.themed(R.string.session_reopen_refused_another, R.string.session_reopen_refused_another__t)
    SealedReopen.Refusal.AMENDED -> UiText.themed(R.string.session_reopen_refused_amended, R.string.session_reopen_refused_amended__t)
    SealedReopen.Refusal.LEDGER_SHORT -> UiText.res(R.string.session_reopen_refused_spent)
}

/** The ± buttons walk the plate grid, so 15.2 kg steps to 17.5 or 15, never 17.7 or 12.7. */
internal const val LOAD_STEP_KG = 2.5

/** Heavier than any lift on record; a guard against a stray extra digit. */
internal const val MAX_LOAD_KG = 500.0

internal const val LOAD_INPUT_MAX_CHARS = 7

/** Loads are kept to the gram, see [parseLoadKg]. */
internal const val LOAD_INPUT_DECIMALS = 3

internal fun cleanLoadInput(typed: TextFieldValue): TextFieldValue =
    typed.copy(text = DecimalInput.sanitize(typed.text, LOAD_INPUT_DECIMALS, LOAD_INPUT_MAX_CHARS))

/**
 * One step down the load. A [worn] kit (the vest on a bodyweight lift, see [WornLoad.forLift]) steps in its
 * own blocks and belt plates; without one it is the movement's grid, as ever.
 */
internal fun stepDownKg(kg: Double?, unit: LoadUnit = Units.current, gridLb: Double = LOAD_STEP_LB, worn: LoadKit? = null): Double? =
    if (worn != null) {
        if (kg == null) null else worn.previousKg(kg, unit)
    } else {
        Loads.stepDown(kg, unit, gridLb, LOAD_STEP_KG)
    }

/**
 * One step up the load. At a full vest with no belt the kit has no next load, and a button that does nothing
 * reads as broken: the lifter is overriding the plan by hand, so the movement's own grid takes over there.
 */
internal fun stepUpKg(kg: Double?, unit: LoadUnit = Units.current, gridLb: Double = LOAD_STEP_LB, worn: LoadKit? = null): Double =
    worn?.nextKg(kg ?: 0.0, unit) ?: Loads.stepUp(kg, unit, gridLb, LOAD_STEP_KG)

/** In lb the ± buttons walk 5 lb on compounds and 2.5 lb on small work, from the movement's kg progression step. */
internal const val LOAD_STEP_LB = 5.0

internal fun loadGridLb(exerciseName: String): Double = Loads.lbGrid(Progression.weightStepKg("", exerciseName))

/**
 * A typed load: blank is bodyweight (0.0), a comma is a decimal point, and
 * the value is kept to the gram. Anything else, or out of range, fails.
 */
internal fun parseLoadKg(text: String, unit: LoadUnit = Units.current): Result<Double> =
    Loads.parse(text, unit, MAX_LOAD_KG)

internal fun enteredLoadKg(text: String, kg: Double, exerciseName: String): Double? =
    if (BodyShare.isAssisted(exerciseName)) kg.takeIf { text.isNotBlank() } else kg.takeIf { it > 0.0 }

internal fun stepDownLoad(kg: Double?, exerciseName: String, unit: LoadUnit = Units.current, worn: LoadKit? = null): Double? =
    stepDownKg(kg, unit, loadGridLb(exerciseName), worn)
        ?: if (BodyShare.isAssisted(exerciseName) && kg != null) 0.0 else null

/** A load as the dialog shows it for editing: no unit, no trailing ".0". */
internal fun loadText(kg: Double, unit: LoadUnit = Units.current): String =
    if (unit == LoadUnit.LB) Loads.fieldText(kg, unit)
    else if (kg == kg.toLong().toDouble()) kg.toLong().toString() else kg.toString()


private const val TITLE_CAP = 80

private const val PUBLIC_NOTE_CAP = 500


/** The prompt owed after a modifier or load made [block] a dedicated exercise; [split] when ticked sets stay behind. */
internal class TwinTrialPrompt(
    val block: BlockKey,
    val baseName: String,
    val twinId: Long,
    val twinName: String,
    val modifiers: String,
    val keepKey: String,
    val split: Boolean,
    val fullSuperset: Boolean,
) {
    /** What the saved state keeps: a [Bundle] of primitives, so it survives process death. */
    fun toBundle(): Bundle = Bundle().apply {
        putInt("position", block.position)
        putLong("exerciseId", block.exerciseId)
        putString("baseName", baseName)
        putLong("twinId", twinId)
        putString("twinName", twinName)
        putString("modifiers", modifiers)
        putString("keepKey", keepKey)
        putBoolean("split", split)
        putBoolean("fullSuperset", fullSuperset)
    }

    companion object {
        fun fromBundle(b: Bundle): TwinTrialPrompt? = runCatching {
            TwinTrialPrompt(
                block = BlockKey(b.getInt("position"), b.getLong("exerciseId")),
                baseName = b.getString("baseName")!!,
                twinId = b.getLong("twinId"),
                twinName = b.getString("twinName")!!,
                modifiers = b.getString("modifiers")!!,
                keepKey = b.getString("keepKey")!!,
                split = b.getBoolean("split"),
                fullSuperset = b.getBoolean("fullSuperset"),
            )
        }.getOrNull()
    }
}

/** One block of the live trial (one rite entry): its sets in order, and where the rite put it. */
internal class TrialBlock(val exerciseId: Long, val position: Int, val sets: List<SessionSet>) {
    val key: BlockKey get() = BlockKey(position, exerciseId)
    val first: SessionSet get() = sets.first()
}

/**
 * What the one Undo bar offers: "Set n logged", "Set removed" or "Back squat
 * removed". [serial] tells two offers apart, so each gets its own timeout.
 */
private sealed interface UndoPrompt {
    val serial: Int
    val message: UiText

    data class Logged(override val serial: Int, val setId: Long, val setNumber: Int) : UndoPrompt {
        override val message: UiText get() = UiText.res(R.string.session_undo_set_logged, setNumber)
    }

    data class Removed(override val serial: Int, override val message: UiText, val removed: Repository.RemovedSets) : UndoPrompt

    /** "Plank added at the end": an exercise added mid-trial lands last, and Undo takes it back out. */
    data class Added(override val serial: Int, val exerciseId: Long, val name: String) : UndoPrompt {
        override val message: UiText get() = UiText.res(R.string.session_undo_exercise_added, name)
    }

    /** "Warm-up added": Undo takes the ramp's sets back out. */
    data class Ramp(override val serial: Int, val setIds: List<Long>) : UndoPrompt {
        override val message: UiText get() = UiText.res(R.string.session_undo_warmup_added)
    }
}

/** What a stepper moves. LOAD has its own entry dialog; the others share one. */
internal enum class FigureKind { LOAD, REPS, SECONDS, MINUTES, KM, ATTEMPTS }

/** A stepper's figure, with the set as it would stand after a − or a +. */
private class Figure(
    val kind: FigureKind,
    val value: String,
    val unit: String,
    val minus: SessionSet,
    val plus: SessionSet,
    /** A load held as a dumbbell in each hand: the figure is per dumbbell. */
    val each: Boolean = false,
    val equivalent: String? = null,
)

private enum class RowState { DONE, WARMUP, EDITING, ACTIVE, UPCOMING }

/** How long Undo stays up after a set is logged or removed: long enough to read it and reach for it between sets. */
private const val UNDO_MS = 8_000L

/** How long the question about a logged set waits, once no rest bar is asking it, before it is dropped as stale. */
private const val EFFORT_ASK_MS = 90_000L

/** Four digits is more than any reps, seconds, minutes or attempts figure needs. */
private const val FIGURE_INPUT_MAX = 9_999

/** A stepper's figure: room for "102.5" between its glyphs, and no more. */
private val FIGURE_WIDTH = 56.dp

/** Every footer state is this tall, so the bar never shifts as its slot changes. */
private val FOOTER_HEIGHT = 76.dp

/** The rest's own row: the footer less its 12dp padding, the 6dp gap and the 3dp sweep. */
private val REST_ROW_HEIGHT = 43.dp

/** The same row while the effort chips show: the soft-ceiling line needs the room the sweep gap borrows otherwise. */
private val REST_ROW_HEIGHT_WITH_EFFORT = 52.dp

/** What the rest bar's effort question adds to the footer: its title line and 44dp chips. */
private val EFFORT_BLOCK_HEIGHT = 68.dp

/** The collapsed "rated" line keeps a full touch target for Change. */
private val EFFORT_DONE_HEIGHT = 44.dp

/** The room the log button takes at the end of the footer: the rest bar's chips stop short of it so a tap there can never rate a set. */
private val LOG_BUTTON_SLOT = 60.dp

/** A plain-only string for a helper that is not composable; the composables read `stringResource` directly. */
private fun resText(id: Int, vararg args: Any): String = Words.text(UiText.res(id, *args))

private fun figuresFor(set: SessionSet, metric: ExerciseMetric, weighted: Boolean): List<Figure> {
    val worn = WornLoad.forLift(ProgramAnswersStore.kit, set.exerciseName, weighted, metric)
    val unit = Units.forExercise(set.exerciseName)
    fun load(): Figure {
        val assisted = BodyShare.isAssisted(set.exerciseName)
        val kg = if (assisted) set.weightKg else set.weightKg?.takeIf { it > 0.0 }
        val each = GearRequirements.loadIsEach(set.exerciseName)
        return Figure(
            kind = FigureKind.LOAD,
            // A bodyweight movement reads BW; a weighted one with no load yet reads 0.
            value = kg?.let { Loads.format(it, unit) } ?: if (assisted) resText(R.string.assistance_unknown) else if (weighted) "0" else resText(R.string.session_figure_bodyweight),
            // A loaded lift with nothing on it says so, where the unit would sit.
            unit = when {
                kg == null -> if (assisted) "" else if (weighted) resText(R.string.session_unit_set_load) else ""
                each -> resText(R.string.session_unit_load_each, unit.label)
                else -> unit.label
            },
            minus = set.copy(weightKg = stepDownLoad(set.weightKg, set.exerciseName, unit, worn)),
            plus = set.copy(weightKg = stepUpKg(set.weightKg, unit, gridLb = loadGridLb(set.exerciseName), worn = worn)),
            each = each,
            equivalent = kg?.let { Units.equivalent(it, unit) },
        )
    }
    fun minutes(): Figure {
        val seconds = set.durationSec ?: 0
        return Figure(
            FigureKind.MINUTES, SetClock.face(seconds), "m:ss",
            set.copy(durationSec = (seconds - DURATION_STEP_MINUTES * 60).coerceAtLeast(0)),
            set.copy(durationSec = seconds + DURATION_STEP_MINUTES * 60),
        )
    }
    return when (metric) {
        ExerciseMetric.REPS -> listOf(
            load(),
            Figure(
                FigureKind.REPS, set.reps.toString(), resText(R.string.session_unit_reps),
                set.copy(reps = (set.reps - 1).coerceAtLeast(0)),
                set.copy(reps = set.reps + 1),
            ),
        )
        // A hold steps in 5s: tapping + fifty-nine times to reach a minute is
        // not an input method. Its figure is seconds, kept in durationSec.
        ExerciseMetric.HOLD -> {
            val seconds = set.durationSec ?: 0
            listOf(
                load(),
                Figure(
                    FigureKind.SECONDS, seconds.toString(), resText(R.string.session_unit_seconds),
                    set.copy(durationSec = (seconds - HOLD_STEP_SECONDS).coerceAtLeast(0)),
                    set.copy(durationSec = seconds + HOLD_STEP_SECONDS),
                ),
            )
        }
        // ActivityScore pays a load bonus here, so Weighted Skipping keeps its
        // load; plain Yoga does not.
        ExerciseMetric.DURATION -> listOfNotNull(if (weighted) load() else null, minutes())
        // ActivityScore ignores weight for this metric, so no load sits there dead.
        ExerciseMetric.DISTANCE_TIME -> {
            val metres = set.distanceM ?: 0.0
            listOf(
                Figure(
                    FigureKind.KM, Distances.format(metres, Units.current), Distances.label(metres, Units.current),
                    set.copy(distanceM = stepSessionDistanceMetres(metres, -1, Units.current)),
                    set.copy(distanceM = stepSessionDistanceMetres(metres, 1, Units.current)),
                ),
                minutes(),
            )
        }
        // The attempt count rides the reps column, as ActivityScore reads it;
        // the grade is typed in its own field beside it.
        ExerciseMetric.ATTEMPTS_GRADE -> listOf(
            Figure(
                FigureKind.ATTEMPTS, set.reps.toString(), resText(R.string.session_unit_attempts),
                set.copy(reps = (set.reps - 1).coerceAtLeast(0)),
                set.copy(reps = set.reps + 1),
            ),
        )
    }
}

private fun SessionSet.typedFigure(kind: FigureKind): Double = when (kind) {
    FigureKind.REPS, FigureKind.ATTEMPTS -> reps.toDouble()
    FigureKind.SECONDS, FigureKind.MINUTES -> (durationSec ?: 0).toDouble()
    FigureKind.KM -> Distances.toUnit(distanceM ?: 0.0, Units.current)
    FigureKind.LOAD -> 0.0
}
internal fun validSessionDistance(text: String, unit: LoadUnit): Double? =
    DecimalInput.parse(text)?.takeIf { Distances.toMetres(it, unit) <= Distances.MAX_METRES }

internal fun stepSessionDistanceMetres(current: Double, delta: Int, unit: LoadUnit): Double =
    Distances.toMetres((Distances.toUnit(current, unit) + delta * 0.5).coerceAtLeast(0.0), unit)
        .coerceAtMost(Distances.MAX_METRES)

internal fun SessionSet.withTypedFigure(kind: FigureKind, n: Double): SessionSet = when (kind) {
    FigureKind.REPS, FigureKind.ATTEMPTS -> copy(reps = n.toInt())
    FigureKind.SECONDS, FigureKind.MINUTES -> copy(durationSec = n.toInt())
    FigureKind.KM -> copy(distanceM = Distances.toMetres(n, Units.current))
    FigureKind.LOAD -> this
}


internal fun SessionSet.withTypedFigure(kind: FigureKind, n: Int): SessionSet = withTypedFigure(kind, n.toDouble())

private fun FigureKind.typable(): Boolean = true

/** The spoken labels of a figure's minus button, plus button and typed entry. */
private fun FigureKind.stepperRes(each: Boolean = false): Triple<Int, Int, Int> = when (this) {
    FigureKind.LOAD -> if (each) {
        Triple(R.string.session_stepper_load_each_decrease, R.string.session_stepper_load_each_increase, R.string.session_stepper_load_each_type)
    } else {
        Triple(R.string.session_stepper_load_decrease, R.string.session_stepper_load_increase, R.string.session_stepper_load_type)
    }
    FigureKind.REPS -> Triple(R.string.session_stepper_reps_decrease, R.string.session_stepper_reps_increase, R.string.session_stepper_reps_type)
    FigureKind.SECONDS -> Triple(R.string.session_stepper_seconds_decrease, R.string.session_stepper_seconds_increase, R.string.session_stepper_seconds_type)
    FigureKind.MINUTES -> Triple(R.string.session_stepper_minutes_decrease, R.string.session_stepper_minutes_increase, R.string.session_stepper_minutes_type)
    FigureKind.KM -> Triple(R.string.session_stepper_distance_decrease, R.string.session_stepper_distance_increase, R.string.session_stepper_distance_type)
    FigureKind.ATTEMPTS -> Triple(R.string.session_stepper_attempts_decrease, R.string.session_stepper_attempts_increase, R.string.session_stepper_attempts_type)
}

/** "10 kg", or "BW" for a bodyweight set. */
internal fun kgLabel(kg: Double?, weighted: Boolean = false, exerciseName: String? = null): String = Units.label(kg, weighted, exerciseName)

/** A set as its row reads: "10 kg × 6". */
internal fun setFigureText(set: SessionSet, metric: ExerciseMetric, weighted: Boolean): String = when (metric) {
    ExerciseMetric.REPS -> "${setLoadLabel(set, weighted)} × ${set.reps}"
    ExerciseMetric.HOLD -> "${setLoadLabel(set, weighted)} × ${SetClock.face(set.durationSec ?: 0)}"
    ExerciseMetric.DURATION ->
        SetClock.face(set.durationSec ?: 0) +
            if (weighted && (set.weightKg ?: 0.0) > 0.0) " · ${kgLabel(set.weightKg, exerciseName = set.exerciseName)}" else ""
    ExerciseMetric.DISTANCE_TIME ->
        "${Distances.withUnit(set.distanceM ?: 0.0, Units.current)} · ${SetClock.face(set.durationSec ?: 0)}"
    ExerciseMetric.ATTEMPTS_GRADE ->
        Words.text(UiText.plural(R.plurals.session_figure_attempts, set.reps)) +
            (set.grade?.takeIf { it.isNotBlank() }?.let { " · $it" } ?: "")
}

private fun setLoadLabel(set: SessionSet, weighted: Boolean): String =
    if (BodyShare.isAssisted(set.exerciseName)) set.weightKg?.let { Units.withUnit(it, set.exerciseName) } ?: resText(R.string.assistance_unknown)
    else kgLabel(set.weightKg, weighted, set.exerciseName)

/** The reference line's figure: "6 × 7.5 kg". */
private fun repsAtLoad(figure: Int, kg: Double?, hold: Boolean, weighted: Boolean, assisted: Boolean, exerciseName: String?): String =
    "$figure${if (hold) "s" else ""} × ${if (assisted) kg?.let { Units.withUnit(it, exerciseName) } ?: resText(R.string.assistance_unknown) else kgLabel(kg, weighted, exerciseName)}"

/**
 * "Last 6 × 7.5 kg · Peak 6 × 10 kg", the peak in gold. Last is the top set of
 * the last sealed trial, Peak the best set at any position; both are known
 * before the set is logged, which is when they are useful.
 */
private fun referenceLine(
    exercise: Exercise?,
    metric: ExerciseMetric,
    last: LastLogged?,
    peak: SetRecords.Record?,
): AnnotatedString? {
    val hold = metric == ExerciseMetric.HOLD
    val assisted = exercise?.name?.let(BodyShare::isAssisted) == true
    val lastText = last?.let {
        (if (metric.isStrength) repsAtLoad(if (hold) it.durationSec ?: it.reps else it.reps, it.weightKg, hold, exercise?.isWeighted == true, assisted, exercise?.name)
        else exercise?.let { e -> lastLoggedFigure(it, e) })
            ?.let { figure -> figure + (it.rpe?.let { rpe -> " · ${Effort.value(rpe, EffortSetting.scale)}" } ?: "") }
    }
    val peakText = peak?.takeIf { metric.isStrength }?.let { repsAtLoad(it.reps, it.weightKg, hold, exercise?.isWeighted == true, assisted, exercise?.name) }
    if (lastText == null && peakText == null) return null
    return buildAnnotatedString {
        if (lastText != null) append(resText(R.string.session_reference_last, lastText))
        if (lastText != null && peakText != null) append(" · ")
        if (peakText != null) {
            append("${Words.peak.c} ")
            withStyle(SpanStyle(color = IronvellumColors.SovereignGold)) { append(peakText) }
        }
    }
}

/**
 * The logged sets that are a peak by [RepMax], the one rule the victory panel and the XP bonus also use: a set
 * must beat history and this exercise's earlier done sets today, so a repeat of set 2 as set 3 reads NEW PEAK
 * once. Activity work never scores strength.
 */
private fun newPeakSetIds(
    sets: List<SessionSet>,
    metric: ExerciseMetric,
    book: RepBook,
): Set<Long> {
    if (!metric.isStrength || sets.isEmpty()) return emptySet()
    return RepMax.blocks(sets).flatMap { block ->
        RepMax.hits(block, book[RepMax.key(block.first())].orEmpty(), metric == ExerciseMetric.HOLD)
    }.map { it.set.id }.toSet()
}

/** A folded exercise's second line, by how far along it is. */
internal fun foldedSubline(block: TrialBlock, metric: ExerciseMetric, weighted: Boolean): String {
    val done = block.sets.filter { it.done }
    val total = block.sets.count { !it.warmup }
    val first = block.sets.firstOrNull { !it.warmup } ?: block.first
    return when {
        total == 0 -> Words.text(UiText.plural(R.plurals.common_sets_count, 0))
        done.isNotEmpty() && done.size == total -> {
            // Machine support runs opposite to added load; a missing assistance value is not zero support.
            val assisted = BodyShare.isAssisted(first.exerciseName)
            val best = if (metric.isStrength) {
                done.maxWith(compareBy<SessionSet>(
                    { set -> if (assisted) set.weightKg?.let { -it } ?: Double.NEGATIVE_INFINITY else set.weightKg ?: 0.0 },
                    { if (metric == ExerciseMetric.HOLD) it.durationSec ?: 0 else it.reps },
                ))
            } else {
                done.maxBy { (it.durationSec ?: 0) + it.reps }
            }
            resText(R.string.session_folded_best, total, total, setFigureText(best, metric, weighted)) + (best.rpe?.let { " · ${Effort.value(it, EffortSetting.scale)}" } ?: "")
        }
        done.isNotEmpty() -> Words.text(UiText.plural(R.plurals.session_folded_progress, total, done.size, total))
        else -> when (metric) {
            ExerciseMetric.REPS -> if (BodyShare.isAssisted(first.exerciseName)) "$total × ${first.reps} · ${setLoadLabel(first, weighted)}"
                else first.weightKg?.takeIf { it > 0.0 }?.let { "$total × ${first.reps} · ${Units.withUnit(it, first.exerciseName)}" }
                    ?: if (weighted) resText(R.string.session_folded_set_a_load, total, first.reps) else "$total × ${first.reps}"
            ExerciseMetric.HOLD -> "$total × ${first.durationSec ?: 0}s" + if (BodyShare.isAssisted(first.exerciseName)) " · ${setLoadLabel(first, weighted)}"
                else (first.weightKg?.takeIf { it > 0.0 }?.let { " · ${Units.withUnit(it, first.exerciseName)}" } ?: "")
            ExerciseMetric.DURATION -> "$total × ${SetClock.face(first.durationSec ?: 0)}"
            ExerciseMetric.DISTANCE_TIME -> "$total × ${Distances.withUnit(first.distanceM ?: 0.0, Units.current)} · ${SetClock.face(first.durationSec ?: 0)}"
            ExerciseMetric.ATTEMPTS_GRADE -> Words.text(UiText.plural(R.plurals.common_sets_count, total))
        }
    }
}

/**
 * Title, the segmented progress and the clock. Leaving is free: the trial
 * stays live, and Today / Train offer Resume. Abandon, and the trial's muscles,
 * wait behind the overflow menu.
 */
@Composable
private fun TrialHeader(
    /** The rite's name (or the trial's own): the page's identity, so it leads. */
    title: String,
    /** A deload trial: a tag beside the title and one line on what got lighter, and nothing else says so. */
    deload: Boolean,
    /** How much lighter a deload trial's loads are, in percent. */
    deloadCut: Int,
    /** What the tick just earned, shown in the stats line for a moment: a slot of its own, so it never sits over anything. */
    gain: LiveGain?,
    motion: Boolean,
    onGainGone: (serial: Int) -> Unit,
    /** The list has scrolled under the header: a rule says where the header ends. */
    scrolled: Boolean,
    done: Int,
    total: Int,
    secondsLeft: Int,
    startedAtMs: Long,
    onBack: () -> Unit,
    onMuscles: () -> Unit,
    onLock: () -> Unit,
    onAbandon: () -> Unit,
) {
    val backAction = UiText.themed(R.string.session_back_action, R.string.session_back_action__t).asString()
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(top = 12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    UiText.themed(R.string.session_header_label, R.string.session_header_label__t).asString(),
                    style = MaterialTheme.typography.labelSmall,
                    color = IronvellumColors.InkMuted,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                // The title alone: XP shows on the set that earned it, so a tick never reflows the header.
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        title,
                        style = MaterialTheme.typography.titleMedium,
                        color = IronvellumColors.Ink,
                        // One line, cut with an ellipsis, when the title alone is wider than the header.
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (deload) {
                        Text(
                            UiText.themed(R.string.session_deload_tag, R.string.session_deload_tag__t).asString().uppercase(),
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = ChakraPetch,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = IronvellumTracking.InlineLabel,
                            color = IronvellumColors.Abyss,
                            maxLines = 1,
                            modifier = Modifier
                                .padding(start = 8.dp)
                                .background(IronvellumColors.Lighter)
                                .padding(horizontal = 6.dp, vertical = 2.dp),
                        )
                    }
                }
            }
            NavChip(
                stringResource(R.string.session_back_label),
                Icons.AutoMirrored.Filled.ArrowBack,
                onClick = onBack,
                modifier = Modifier.semantics { onClick(label = backAction, action = null) },
            )
            InkIconButton(onClick = onLock, modifier = Modifier.size(48.dp)) {
                Icon(Icons.Outlined.Lock, contentDescription = stringResource(R.string.session_lock_description), tint = IronvellumColors.InkMuted)
            }
            var menuOpen by remember { mutableStateOf(false) }
            Box {
                InkIconButton(onClick = { menuOpen = true }, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.Filled.MoreVert, contentDescription = stringResource(R.string.session_more_description), tint = IronvellumColors.InkMuted)
                }
                DropdownMenu(
                    expanded = menuOpen,
                    onDismissRequest = { menuOpen = false },
                    shape = MaterialTheme.shapes.small,
                    containerColor = IronvellumColors.VaultHigh,
                ) {
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.session_muscles_item), color = IronvellumColors.Ink) },
                        onClick = {
                            menuOpen = false
                            onMuscles()
                        },
                    )
                    DropdownMenuItem(
                        text = { Text(UiText.themed(R.string.session_abandon_item, R.string.session_abandon_item__t).asString(), color = IronvellumColors.DangerRed) },
                        onClick = {
                            menuOpen = false
                            onAbandon()
                        },
                    )
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        // One straight segment per set, a 3dp gap between; logged ones are emerald.
        Row(
            Modifier.fillMaxWidth().height(3.dp).clearAndSetSemantics {},
            horizontalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            if (total == 0) Box(Modifier.weight(1f).fillMaxHeight().background(IronvellumColors.Rune))
            repeat(total) { index ->
                Box(
                    Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .background(if (index < done) IronvellumColors.Emerald else IronvellumColors.Rune),
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                UiText.plural(R.plurals.session_progress, total, done, total).asString(),
                style = MaterialTheme.typography.labelMedium,
                color = IronvellumColors.InkMuted,
            )
            // One slot takes all the room the clock leaves, so a long lift name gives way, never the XP.
            Box(Modifier.weight(1f).padding(end = 8.dp)) {
                if (gain != null) {
                    LiveGainTag(gain, motion, onGainGone)
                } else if (secondsLeft > 0) {
                    SessionFinishEstimate(secondsLeft)
                }
            }
            SessionElapsed(startedAtMs)
        }
        if (deload) {
            Text(
                stringResource(R.string.session_deload_line, deloadCut),
                style = MaterialTheme.typography.labelMedium,
                color = IronvellumColors.Lighter,
                modifier = Modifier.padding(top = 4.dp),
            )
        }
        Spacer(Modifier.height(8.dp))
        Box(Modifier.fillMaxWidth().height(1.dp).background(if (scrolled) IronvellumColors.Rune else Color.Transparent))
    }
}

/** The one exercise being worked: its figures, then its sets. The only boxed thing on the screen. */
@Composable
internal fun OpenExerciseCard(
    block: TrialBlock,
    metric: ExerciseMetric,
    weighted: Boolean,
    modifier: Modifier = Modifier,
    gradeSuggestions: List<String> = emptyList(),
    reference: AnnotatedString?,
    /** The live trial only: what the progression engine would change about this exercise, to accept or dismiss. */
    suggestion: SuggestionOffer?,
    /** The live trial only: after an accept, what it applied, with Undo. */
    applied: AppliedOffer?,
    note: String?,
    lastNote: String?,
    onNote: (() -> Unit)?,
    modifiersEditable: Boolean,
    activeSetId: Long?,
    editingSetId: Long?,
    newPeaks: Set<Long>,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    onInfo: () -> Unit,
    onEditModifiers: () -> Unit,
    onMove: (up: Boolean) -> Unit,
    onEditLoad: (() -> Unit)?,
    // The live trial folds the open exercise by its name; the amend editor has nothing to fold into.
    onFold: (() -> Unit)? = null,
    onWarmup: (() -> Unit)?,
    /** This movement's rest switch (null where none applies, as in an amendment or for an activity). */
    restOff: Boolean?,
    onRestOff: (Boolean) -> Unit,
    onAddSet: () -> Unit,
    onRemoveSet: (SessionSet) -> Unit,
    onRemoveExercise: () -> Unit,
    onEdit: (SessionSet) -> Unit,
    onTypeLoad: (SessionSet) -> Unit,
    onTypeFigure: (SessionSet, FigureKind) -> Unit,
    onToggleEdit: (SessionSet) -> Unit,
    onSetKind: (SessionSet, SetKind) -> Unit,
    onUnlog: (SessionSet) -> Unit,
    onWarmupDone: (SessionSet, Boolean) -> Unit = { _, _ -> },
    sharedWarmups: Boolean = false,
    onRestChanged: () -> Unit = {},
    /** The sealed trial's amend mode: any set can open for editing, and there is no live-only chrome. */
    amend: Boolean = false,
    headerModifier: Modifier = Modifier,
    onChangeExercise: (() -> Unit)? = null,
    onLog: (SessionSet) -> Unit = {},
    footer: (@Composable () -> Unit)? = null,
    onPlates: (() -> Unit)? = null,
    /** The logged set the effort strip sits under (live trial, right after a tick); null when none is being asked. */
    effortSetId: Long? = null,
    /** The logged set the rest or seal bar is asking about: its opened editor leaves the question to the bar. */
    dockEffortSetId: Long? = null,
    /** A pick on an effort strip, here or on an opened logged set: the rating, or null to clear it. */
    onRpe: (SessionSet, Int?) -> Unit = { _, _ -> },
    /** The live trial only: what each ticked set added to the XP tally, by set id. */
    xpBySet: Map<Long, Int> = emptyMap(),
    /** The live trial only: this exercise's superset (its number and the partner whose turn follows), and Unlink. */
    superset: SupersetLine? = null,
    onUnlink: () -> Unit = {},
    /** The live trial only: the next exercise, when "Superset with" it is on offer, and the link. */
    supersetWith: String? = null,
    onSuperset: (() -> Unit)? = null,
    /** The live trial only: the active timed set gets a countdown or a stopwatch. An amendment has none. */
    timed: Boolean = false,
    clocks: Map<Long, SetClock> = emptyMap(),
    timedAlert: RestAlert = RestAlert.DEFAULT,
    onClock: (setId: Long, SetClock?) -> Unit = { _, _ -> },
    /** Logs the active set with the seconds its countdown ended on. */
    onTimedLog: (seconds: Int) -> Unit = {},
    /** The live trial only: a muted line under a set still to log saying what it is for, by set id. */
    hints: Map<Long, String> = emptyMap(),
    /** "Make set 1 a top set", today only; null in an amendment, in a superset, with fewer than two sets or when the lift has a top set. */
    onMakeTopSet: (() -> Unit)? = null,
    /** "Add a drop to the last set", today only; null in an amendment or a superset. */
    onAddDrop: (() -> Unit)? = null,
    /** "End drops": takes out the drops still to do after the given set; null in an amendment. */
    onEndDrops: ((afterSetId: Long) -> Unit)? = null,
    /** The header alone, while a block is being dragged; the header stays so the drag gesture on it lives on. */
    compact: Boolean = false,
    /** False in the live trial: no card, the current exercise is marked by an emerald bar at the screen's edge. */
    framed: Boolean = true,
) {
    val first = block.first
    val shape = MaterialTheme.shapes.medium
    var choosingUnit by remember(block.key) { mutableStateOf(false) }
    if (choosingUnit) ExerciseUnitPicker(first.exerciseName) { choosingUnit = false }
    Column(
        modifier
            .fillMaxWidth()
            .then(
                if (framed) {
                    Modifier.clip(shape).background(IronvellumColors.Vault).inkBorder(IronvellumColors.Rune, shape, 1.dp)
                } else {
                    // The list sits 16dp in from the screen; the bar reaches out to the edge.
                    Modifier.drawBehind {
                        drawRect(IronvellumColors.Emerald, Offset(-16.dp.toPx(), 0f), Size(3.dp.toPx(), size.height))
                    }
                },
            )
            .padding(vertical = 8.dp),
    ) {
        Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            // The name and a small (i) are one 44dp target opening the
            // exercise's info. The glyph sits inline, not in a 48dp
            // IconButton, so the name keeps its width at 360dp.
            // In the live trial the name folds the exercise and the (i) alone opens the info.
            val infoLabel = stringResource(R.string.session_info_description, first.exerciseName)
            val foldLabel = stringResource(R.string.session_fold_description, first.exerciseName)
            Row(
                headerModifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .then(
                        if (onFold != null) {
                            Modifier.clickable(onClickLabel = foldLabel, role = Role.Button, onClick = onFold)
                        } else {
                            Modifier.clickable(onClickLabel = infoLabel, onClick = onInfo).semantics {
                                contentDescription = infoLabel
                                role = Role.Button
                            }
                        },
                    ),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    first.exerciseName,
                    style = if (framed) MaterialTheme.typography.titleMedium else MaterialTheme.typography.titleLarge,
                    fontWeight = if (framed) null else FontWeight.Bold,
                    color = IronvellumColors.Ink,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (onFold != null) {
                    Box(
                        Modifier.size(48.dp).clickable(onClickLabel = infoLabel, role = Role.Button, onClick = onInfo)
                            .semantics { contentDescription = infoLabel },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Outlined.Info, contentDescription = null, tint = IronvellumColors.InkMuted, modifier = Modifier.size(18.dp))
                    }
                } else {
                    Icon(
                        Icons.Outlined.Info,
                        contentDescription = null,
                        tint = IronvellumColors.InkMuted,
                        modifier = Modifier.padding(start = 4.dp).size(18.dp),
                    )
                }
            }
            // The name keeps the header to itself: Change, Plates and the unit live in the menu sheet's top row.
            ExerciseMenu(
                name = first.exerciseName,
                summary = foldedSubline(block, metric, weighted),
                onChange = onChangeExercise,
                onPlates = onPlates,
                unit = Units.nameFor(first.exerciseName).takeIf { metric.isStrength || (metric == ExerciseMetric.DURATION && weighted) },
                onUnit = { choosingUnit = true },
                onInfo = onInfo,
                onMoveUp = if (canMoveUp) ({ onMove(true) }) else null,
                onMoveDown = if (canMoveDown) ({ onMove(false) }) else null,
                onModifiers = if (modifiersEditable) onEditModifiers else null,
                onEditLoad = onEditLoad,
                // Amending has its own Add set row under the sets.
                onWarmup = if (amend) null else onWarmup,
                onAddSet = if (amend) null else onAddSet,
                // Only a set not yet logged: removing a logged one loses its log.
                // An amendment may drop any set; Save is the commit.
                onRemoveLastSet = block.sets.last().takeIf { block.sets.size > 1 && (amend || !it.done) }?.let { last -> { onRemoveSet(last) } },
                onRemoveExercise = onRemoveExercise,
                restOff = restOff.takeIf { !amend },
                onRestOff = onRestOff,
                onRestChanged = onRestChanged,
                supersetWith = supersetWith.takeIf { !amend },
                onSuperset = onSuperset.takeIf { !amend },
                onMakeTopSet = onMakeTopSet.takeIf { !amend },
                onAddDrop = onAddDrop.takeIf { !amend },
            )
        }
        if (compact) return@Column
        superset?.let { SupersetStrip(it, first.exerciseName, onUnlink) }
        Column(Modifier.padding(horizontal = 16.dp)) {
            if (reference != null) {
                Text(
                    reference,
                    style = MaterialTheme.typography.bodySmall,
                    color = IronvellumColors.InkMuted,
                )
            }
            // Only the previous completed workout of this exercise supplies a note.
            if (lastNote != null) {
                Text(
                    stringResource(R.string.session_last_note, lastNote),
                    style = MaterialTheme.typography.bodySmall,
                    color = IronvellumColors.InkMuted,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 2.dp),
                )
            }
            // Only real modifiers get a line.
            if (first.modifiers.isNotBlank()) {
                Text(
                    first.modifiers.split(",").joinToString(" · ") { it.trim() },
                    style = MaterialTheme.typography.labelSmall,
                    color = IronvellumColors.SystemGreen,
                    modifier = Modifier
                        .clickable(enabled = modifiersEditable, onClick = onEditModifiers)
                        .padding(vertical = 2.dp),
                )
            }
            if (metric == ExerciseMetric.ATTEMPTS_GRADE) {
                Text(
                    stringResource(R.string.session_grade_block_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = IronvellumColors.InkMuted,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
            // The workout starts on the routine's figures; the engine only describes changes before acceptance.
            if (suggestion != null) SuggestionCard(suggestion, block.first.exerciseName, weighted)
            if (applied != null) AppliedCard(applied, block.first.exerciseName, weighted)
        }
        // The superset strip's own height already sits above the first row.
        Spacer(Modifier.height(if (superset != null) 0.dp else 8.dp))
        @Composable
        fun SetRow(set: SessionSet, warmupNumber: Int = 0) {
            key(set.id) {
                val state = when {
                    set.id == editingSetId -> RowState.EDITING
                    set.warmup -> RowState.WARMUP
                    set.done -> RowState.DONE
                    set.id == activeSetId && editingSetId == null -> RowState.ACTIVE
                    else -> RowState.UPCOMING
                }
                TrialSetRow(
                    set = set,
                    metric = metric,
                    weighted = weighted,
                    gradeSuggestions = gradeSuggestions,
                    state = state,
                    // Warm-ups read W and the working sets count from 1 after them, as in the amend editor.
                    label = if (set.warmup) stringResource(R.string.session_warmup_letter) + warmupNumber else "${set.workingNumber(block.sets)}",
                    newPeak = set.id in newPeaks,
                    onEdit = onEdit,
                    onTypeLoad = { onTypeLoad(set) },
                    onTypeFigure = { kind -> onTypeFigure(set, kind) },
                    onToggleEdit = { onToggleEdit(set) },
                    onSetKind = { kind -> onSetKind(set, kind) },
                    onWarmupDone = { done -> onWarmupDone(set, done) },
                    warmupNumber = warmupNumber,
                    onUnlog = { onUnlog(set) },
                    onRemove = { onRemoveSet(set) },
                    amend = amend,
                    onLog = if (amend || state == RowState.ACTIVE) ({ onLog(set) }) else null,
                    timed = timed,
                    clock = clocks[set.id],
                    timedAlert = timedAlert,
                    onClock = { onClock(set.id, it) },
                    onTimedLog = onTimedLog,
                    onRpe = { onRpe(set, it) },
                    dockAsks = set.id == dockEffortSetId,
                    xpGain = xpBySet[set.id]?.takeIf { it > 0 },
                )
                hints[set.id]?.takeIf { state == RowState.ACTIVE || state == RowState.UPCOMING }?.let { hint ->
                    Text(
                        hint,
                        style = MaterialTheme.typography.labelSmall,
                        color = IronvellumColors.InkMuted,
                        modifier = Modifier.fillMaxWidth().padding(start = 44.dp, end = 16.dp, bottom = 4.dp),
                    )
                }
                if (set.id == effortSetId && state == RowState.DONE) {
                    EffortStrip(
                        setLabel = set.workingNumber(block.sets).toString(),
                        rpe = set.rpe,
                        onPick = { onRpe(set, it) },
                    )
                }
            }
        }
        val warmups = remember(block.sets) { block.sets.filter { it.warmup } }
        if (amend) {
            var number = 0
            block.sets.forEach { SetRow(it, if (it.warmup) ++number else 0) }
        } else {
            if (!sharedWarmups && warmups.isNotEmpty()) {
                WarmupChecklist(warmups, editingSetId) {
                    warmups.forEachIndexed { index, set -> SetRow(set, index + 1) }
                }
                HorizontalDivider(
                    Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                    color = IronvellumColors.Rune,
                )
            }
            block.sets.forEach { if (!it.warmup) SetRow(it) }
        }
        // A drop chain in hand: the drops follow straight on, and a tap ends them.
        val nextPending = block.sets.firstOrNull { it.isPending }
        if (onEndDrops != null && nextPending?.kind == SetKind.DROP) {
            block.sets.lastOrNull { it.setIndex < nextPending.setIndex && it.done }?.let { anchor ->
                DropStrip(first.exerciseName) { onEndDrops(anchor.id) }
            }
        }
        footer?.invoke()
        if (onNote != null) ExerciseNoteRow(first.exerciseName, note, onNote)
    }
}

@Composable
private fun WarmupChecklist(warmups: List<SessionSet>, editingSetId: Long?, rows: @Composable () -> Unit) {
    val done = warmups.count { it.warmupDone }
    val allDone = done == warmups.size
    var reopened by rememberSaveable(allDone) { mutableStateOf(false) }
    val toggle = allDone && warmups.none { it.id == editingSetId }
    val collapsed = toggle && !reopened
    val showLabel = stringResource(R.string.session_warmup_show_label)
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp)
            .then(if (toggle) Modifier.clickable(
                onClickLabel = if (collapsed) showLabel else null,
                role = Role.Button,
            ) { reopened = collapsed } else Modifier)
            .padding(start = 20.dp, end = 16.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            stringResource(R.string.session_warmup_checklist_title),
            Modifier.weight(1f),
            style = MaterialTheme.typography.titleSmall,
            color = IronvellumColors.Ink,
        )
        Text(
            stringResource(R.string.session_warmup_checklist_progress, done, warmups.size),
            Modifier.weight(1f),
            style = MaterialTheme.typography.bodySmall,
            color = if (allDone) IronvellumColors.Emerald else IronvellumColors.InkMuted,
            textAlign = TextAlign.End,
        )
        if (toggle) {
            Icon(
                Icons.Filled.KeyboardArrowDown, contentDescription = null,
                tint = IronvellumColors.InkMuted,
                modifier = Modifier.size(20.dp).rotate(if (collapsed) 0f else 180f),
            )
        }
    }
    if (!collapsed) rows()
}

/** What the engine suggests for an exercise, and what accepting or dismissing it does. */
internal class SuggestionOffer(val suggestion: ProgressionSuggestion, val onAccept: () -> Unit, val onDismiss: () -> Unit)

/** An accepted suggestion, confirmed on the block until it is undone or dismissed. */
internal class AppliedOffer(val suggestion: ProgressionSuggestion, val onUndo: () -> Unit, val onDismiss: () -> Unit)

/** The headline of a suggestion ("Ready for more: 12.5 kg × 8"); null for a cue, whose line is the engine's own advice. */
@Composable
private fun suggestionHeadline(suggestion: ProgressionSuggestion, weighted: Boolean, name: String): String? {
    val load = kgLabel(suggestion.weightKg, weighted, name)
    return when (suggestion.kind) {
        ProgressionSuggestion.Kind.MORE_LOAD ->
            stringResource(if (suggestion.hold) R.string.session_suggestion_more_load_hold else R.string.session_suggestion_more_load, load, suggestion.reps)
        ProgressionSuggestion.Kind.LESS_ASSISTANCE ->
            stringResource(R.string.session_suggestion_less_assistance, load, suggestion.reps)
        ProgressionSuggestion.Kind.DELOAD ->
            stringResource(
                when {
                    suggestion.assisted -> R.string.session_suggestion_more_assistance
                    suggestion.hold -> R.string.session_suggestion_deload_hold
                    else -> R.string.session_suggestion_deload
                },
                load, suggestion.reps,
            )
        ProgressionSuggestion.Kind.MORE_REPS -> UiText.plural(R.plurals.session_suggestion_more_reps, suggestion.reps, suggestion.reps).asString()
        ProgressionSuggestion.Kind.LONGER_HOLD -> stringResource(R.string.session_suggestion_longer_hold, suggestion.reps)
        ProgressionSuggestion.Kind.CUE -> null
    }
}

/** The line confirming an accepted suggestion ("Applied: 12.5 kg × 8 for the rest of today"). */
@Composable
private fun appliedHeadline(suggestion: ProgressionSuggestion, weighted: Boolean, name: String): String {
    val load = kgLabel(suggestion.weightKg, weighted, name)
    return when (suggestion.kind) {
        ProgressionSuggestion.Kind.MORE_REPS -> UiText.plural(R.plurals.session_suggestion_applied_reps, suggestion.reps, suggestion.reps).asString()
        ProgressionSuggestion.Kind.LONGER_HOLD -> stringResource(R.string.session_suggestion_applied_longer_hold, suggestion.reps)
        else -> stringResource(if (suggestion.hold) R.string.session_suggestion_applied_load_hold else R.string.session_suggestion_applied_load, load, suggestion.reps)
    }
}

/** A small text action in a card: 48dp tall, announced with [description]. */
@Composable
private fun CardAction(text: String, description: String, color: Color, onClick: () -> Unit) {
    Box(
        Modifier
            .heightIn(min = 48.dp)
            .clickable(onClickLabel = description, role = Role.Button, onClick = onClick)
            .padding(horizontal = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, style = MaterialTheme.typography.labelLarge, color = color)
    }
}

/** The engine's suggestion for an exercise: what it would change, why, and Accept / Dismiss. A cue has Dismiss only. */
@Composable
private fun SuggestionCard(offer: SuggestionOffer, name: String, weighted: Boolean) {
    val suggestion = offer.suggestion
    val headline = suggestionHeadline(suggestion, weighted, name)
    val shape = MaterialTheme.shapes.small
    Column(
        Modifier
            .fillMaxWidth()
            .padding(top = 8.dp)
            .clip(shape)
            .background(IronvellumColors.AccentTint)
            .inkBorder(IronvellumColors.AccentTintBorder, shape, 1.dp)
            .padding(start = 12.dp, top = 8.dp, end = 4.dp),
    ) {
        if (headline != null) {
            Text(headline, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = IronvellumColors.Ink)
        }
        if (suggestion.reason.isNotBlank()) {
            Text(
                suggestion.reason,
                style = MaterialTheme.typography.bodySmall,
                color = IronvellumColors.InkMuted,
                modifier = Modifier.padding(top = 2.dp, end = 8.dp),
            )
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            if (suggestion.movesFigures) {
                CardAction(
                    stringResource(R.string.session_suggestion_accept_button),
                    stringResource(R.string.session_suggestion_accept_description, name),
                    IronvellumColors.EmeraldBright,
                    offer.onAccept,
                )
            }
            CardAction(
                stringResource(R.string.session_suggestion_dismiss_button),
                stringResource(R.string.session_suggestion_dismiss_description, name),
                IronvellumColors.InkMuted,
                offer.onDismiss,
            )
        }
    }
}

/** After an accept: what was applied, with Undo and Dismiss. Inline, never a dialog; Dismiss keeps the figures. */
@Composable
private fun AppliedCard(offer: AppliedOffer, name: String, weighted: Boolean) {
    val shape = MaterialTheme.shapes.small
    Column(
        Modifier
            .fillMaxWidth()
            .padding(top = 8.dp)
            .clip(shape)
            .background(IronvellumColors.AccentTint)
            .inkBorder(IronvellumColors.AccentTintBorder, shape, 1.dp)
            .padding(start = 12.dp, top = 8.dp, end = 4.dp),
    ) {
        Text(
            appliedHeadline(offer.suggestion, weighted, name),
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
            color = IronvellumColors.Ink,
            modifier = Modifier.padding(end = 8.dp),
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            CardAction(
                stringResource(R.string.session_suggestion_undo_button),
                stringResource(R.string.session_suggestion_undo_description, name),
                IronvellumColors.EmeraldBright,
                offer.onUndo,
            )
            CardAction(
                stringResource(R.string.session_suggestion_dismiss_button),
                stringResource(R.string.session_suggestion_dismiss_description, name),
                IronvellumColors.InkMuted,
                offer.onDismiss,
            )
        }
    }
}

/** "Drops follow straight on" with End drops: the chain after a set, which asks no rest between its sets. */
@Composable
private fun DropStrip(name: String, onEnd: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(
            stringResource(R.string.session_drops_note),
            style = MaterialTheme.typography.labelSmall,
            color = SetKind.DROP.tint(),
            modifier = Modifier.weight(1f),
        )
        Box(
            Modifier
                .heightIn(min = 48.dp)
                .clickable(onClickLabel = stringResource(R.string.session_drops_end_label, name), role = Role.Button, onClick = onEnd)
                .padding(horizontal = 12.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(stringResource(R.string.session_drops_end_button), style = MaterialTheme.typography.labelMedium, color = IronvellumColors.InkMuted)
        }
    }
}

/** This exercise's own note for the trial: one muted line, or a quiet invitation to write one. */
@Composable
private fun ExerciseNoteRow(name: String, note: String?, onClick: () -> Unit) {
    val label = stringResource(if (note == null) R.string.session_note_add_description else R.string.session_note_edit_description, name)
    Row(
        Modifier
            .fillMaxWidth()
            .padding(top = 4.dp)
            .heightIn(min = 48.dp)
            .clickable(onClick = onClick)
            .semantics {
                contentDescription = label
                role = Role.Button
            }
            .padding(horizontal = 16.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(Icons.Outlined.EditNote, contentDescription = null, tint = IronvellumColors.InkMuted, modifier = Modifier.size(16.dp))
        Text(
            note ?: stringResource(R.string.session_add_note),
            style = MaterialTheme.typography.bodySmall,
            color = IronvellumColors.InkMuted,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
    }
}

/** What an open card says of its superset: which one it is, and the partner whose turn follows. */
internal class SupersetLine(val number: Int, val next: String?)

/** "Superset 1 · Barbell row next" under the exercise's name, with Unlink, which ends the whole group. */
@Composable
private fun SupersetStrip(line: SupersetLine, name: String, onUnlink: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp).offset(y = (-4).dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(Icons.Filled.Link, contentDescription = null, tint = IronvellumColors.SystemGreen, modifier = Modifier.size(14.dp))
        Text(
            line.next?.let { stringResource(R.string.session_superset_strip_next, line.number, it) }
                ?: stringResource(R.string.session_superset_strip, line.number),
            style = MaterialTheme.typography.labelSmall,
            color = IronvellumColors.InkMuted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Box(
            Modifier
                .heightIn(min = 36.dp)
                .clickable(onClickLabel = stringResource(R.string.session_unlink_description, name), role = Role.Button, onClick = onUnlink)
                .padding(horizontal = 12.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(stringResource(R.string.session_unlink_button), style = MaterialTheme.typography.labelSmall, color = IronvellumColors.InkMuted)
        }
    }
}

/** Reorder, tune, add and remove: the exercise's own actions, behind one small menu. */
@Composable
private fun ExerciseMenu(
    name: String,
    /** The card's sets at a glance, beside the name at the top of the sheet. */
    summary: String,
    onChange: (() -> Unit)?,
    onPlates: (() -> Unit)?,
    /** The unit this lift is weighed in ("kg"), or null where no unit applies. */
    unit: String?,
    onUnit: () -> Unit,
    onInfo: () -> Unit,
    onMoveUp: (() -> Unit)?,
    onMoveDown: (() -> Unit)?,
    onModifiers: (() -> Unit)?,
    onEditLoad: (() -> Unit)?,
    onWarmup: (() -> Unit)?,
    onAddSet: (() -> Unit)?,
    onRemoveLastSet: (() -> Unit)?,
    onRemoveExercise: () -> Unit,
    /** The movement's own rest switch: whether its rest is off, and flipping it; null for an activity. */
    restOff: Boolean? = null,
    onRestOff: (Boolean) -> Unit = {},
    onRestChanged: () -> Unit = {},
    /** "Superset with <supersetWith>", when the next exercise can be linked. */
    supersetWith: String? = null,
    onSuperset: (() -> Unit)? = null,
    /** Today-only set shapes: "Make set 1 a top set" and "Add a drop to the last set". */
    onMakeTopSet: (() -> Unit)? = null,
    onAddDrop: (() -> Unit)? = null,
) {
    var open by remember { mutableStateOf(false) }
    var editingRest by remember { mutableStateOf(false) }
    val restContext = LocalContext.current
    val restPrefs = remember(restContext) { TrialPrefs(restContext) }
    var customRest by remember(name) { mutableStateOf(restPrefs.exerciseRest(name)) }
    Box {
        InkIconButton(onClick = { open = true }, modifier = Modifier.size(48.dp)) {
            Icon(Icons.Filled.MoreVert, contentDescription = stringResource(R.string.session_menu_description, name), tint = IronvellumColors.InkMuted)
        }
    }
    // A sheet, not a dropdown: the lift's most used moves as tiles on top, the rest under a heading each.
    if (open) IronvellumDialog(
        onDismissRequest = { open = false },
        title = {
            Row(verticalAlignment = Alignment.Bottom) {
                Text(name, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                Text(
                    summary,
                    style = MaterialTheme.typography.labelMedium,
                    color = IronvellumColors.InkMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(start = 12.dp),
                )
            }
        },
        text = {
            fun run(action: () -> Unit): () -> Unit = {
                open = false
                action()
            }
            Column {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    onChange?.let { MenuTile(Icons.Filled.SwapHoriz, stringResource(R.string.session_change_chip), stringResource(R.string.session_change_exercise_description), run(it)) }
                    onPlates?.let { MenuTile(null, stringResource(R.string.session_plates_chip), stringResource(R.string.session_plates_description), run(it)) }
                    unit?.let { MenuTile(null, it, stringResource(R.string.exercise_unit_choose_description, name), run(onUnit), face = it) }
                    MenuTile(Icons.Outlined.Info, stringResource(R.string.session_menu_how_to), stringResource(R.string.session_info_description, name), run(onInfo))
                }
                @Composable
                fun item(label: String, color: Color = IronvellumColors.Ink, action: () -> Unit) {
                    Text(
                        label,
                        style = MaterialTheme.typography.bodyLarge,
                        color = color,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .clickable(role = Role.Button, onClick = run(action))
                            .wrapContentHeight(Alignment.CenterVertically),
                    )
                }
                @Composable
                fun group(title: String, content: @Composable () -> Unit) {
                    Text(
                        title.uppercase(),
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = ChakraPetch,
                        color = IronvellumColors.InkMuted,
                        letterSpacing = IronvellumTracking.InlineLabel,
                        modifier = Modifier.padding(top = 16.dp, bottom = 2.dp).semantics { heading() },
                    )
                    content()
                }
                // The set shapes say "today" in their names: they change this trial, never the rite.
                if (listOf(onAddSet, onRemoveLastSet, onWarmup, onMakeTopSet, onAddDrop).any { it != null }) group(stringResource(R.string.session_menu_group_sets)) {
                    onAddSet?.let { item(stringResource(R.string.session_menu_add_set), action = it) }
                    onRemoveLastSet?.let { item(stringResource(R.string.session_menu_remove_last_set), action = it) }
                    onWarmup?.let { item(stringResource(R.string.session_menu_warmup), action = it) }
                    onMakeTopSet?.let { item(stringResource(R.string.session_menu_make_top_set), action = it) }
                    onAddDrop?.let { item(stringResource(R.string.session_menu_add_drop), action = it) }
                }
                if (listOf(onEditLoad, onModifiers, restOff).any { it != null }) group(stringResource(R.string.session_menu_group_lift)) {
                    onEditLoad?.let { item(stringResource(R.string.session_menu_edit_load), action = it) }
                    onModifiers?.let { item(stringResource(R.string.session_menu_edit_modifiers), action = it) }
                    restOff?.let { off ->
                        item(stringResource(if (off) R.string.session_menu_rest_on else R.string.session_menu_rest_off)) { onRestOff(!off) }
                    }
                    restOff?.let { item(stringResource(R.string.rest_exercise_label)) { editingRest = true } }
                }
                if (onMoveUp != null || onMoveDown != null || (supersetWith != null && onSuperset != null)) group(stringResource(R.string.session_menu_group_order)) {
                    onMoveUp?.let { item(stringResource(R.string.session_menu_move_up), action = it) }
                    onMoveDown?.let { item(stringResource(R.string.session_menu_move_down), action = it) }
                    if (supersetWith != null && onSuperset != null) {
                        item(stringResource(R.string.session_menu_superset_with, supersetWith), action = onSuperset)
                    }
                }
                HorizontalDivider(Modifier.padding(top = 12.dp), color = IronvellumColors.Rune)
                item(stringResource(R.string.session_menu_remove_exercise), IronvellumColors.DangerRed, onRemoveExercise)
            }
        },
        confirmButton = { IronvellumButton(stringResource(R.string.common_done), onClick = { open = false }) },
    )
    if (editingRest) {
        IronvellumDialog(
            onDismissRequest = { editingRest = false },
            title = { Text(stringResource(R.string.rest_exercise_label)) },
            text = {
                com.ironvellum.app.ui.components.RestDurationControl(stringResource(R.string.rest_exercise_label), customRest) {
                    customRest = it
                    restPrefs.setExerciseRest(name, it)
                    onRestChanged()
                }
            },
            confirmButton = { IronvellumButton(stringResource(R.string.common_done), onClick = { editingRest = false }) },
        )
    }
}

/** A top-row tile of the exercise sheet: an icon (or a short [face] such as "kg") over its label. */
@Composable
private fun RowScope.MenuTile(icon: ImageVector?, label: String, description: String, onClick: () -> Unit, face: String? = null) {
    val shape = MaterialTheme.shapes.small
    Column(
        Modifier
            .weight(1f)
            .heightIn(min = 64.dp)
            .clip(shape)
            .background(IronvellumColors.Vault)
            .inkBorder(IronvellumColors.Rune, shape, 1.dp)
            .clickable(onClickLabel = description, role = Role.Button, onClick = onClick)
            .padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = IronvellumColors.Emerald, modifier = Modifier.size(20.dp))
        } else if (face != null) {
            Text(face, style = MaterialTheme.typography.titleSmall, fontFamily = ChakraPetch, color = IronvellumColors.Emerald)
        }
        if (face == null || icon != null) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = IronvellumColors.Ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
        } else {
            Text(stringResource(R.string.session_menu_unit), style = MaterialTheme.typography.labelMedium, color = IronvellumColors.Ink, maxLines = 1)
        }
    }
}

/**
 * One set of the open card. A logged set is a muted line (tap it to edit or
 * un-log); the next set is the active row, with its steppers on one line and a
 * thin emerald bar; the rest wait, dimmer. Nothing here is boxed.
 */

@Composable
private fun weeklyTargetLine(set: SessionSet): String? {
    if (set.warmup) return null
    val parts = buildList {
        val low = set.targetRepLow
        val high = set.targetRepHigh
        if (low != null && high != null) {
            add(if (low == high) stringResource(R.string.periodization_session_reps, low) else stringResource(R.string.periodization_session_rep_range, low, high))
        }
        set.targetRir?.let { add(stringResource(R.string.periodization_session_rir, it)) }
    }
    return parts.takeIf { it.isNotEmpty() }?.joinToString(" · ")
}
@Composable
private fun TrialSetRow(
    set: SessionSet,
    metric: ExerciseMetric,
    weighted: Boolean,
    gradeSuggestions: List<String> = emptyList(),
    state: RowState,
    label: String,
    newPeak: Boolean,
    onEdit: (SessionSet) -> Unit,
    onTypeLoad: () -> Unit,
    onTypeFigure: (FigureKind) -> Unit,
    onToggleEdit: () -> Unit,
    onSetKind: (SetKind) -> Unit,
    onWarmupDone: (Boolean) -> Unit,
    warmupNumber: Int,
    onUnlog: () -> Unit,
    onRemove: () -> Unit,
    amend: Boolean = false,
    onLog: (() -> Unit)? = null,
    timed: Boolean = false,
    clock: SetClock? = null,
    timedAlert: RestAlert = RestAlert.DEFAULT,
    onClock: (SetClock?) -> Unit = {},
    onTimedLog: (seconds: Int) -> Unit = {},
    onRpe: (Int?) -> Unit = {},
    dockAsks: Boolean = false,
    xpGain: Int? = null,
) {
    if (state == RowState.ACTIVE || state == RowState.EDITING) {
        val figures = figuresFor(set, metric, weighted)
        Column(
            Modifier
                .fillMaxWidth()
                // The set being worked is the one boxed thing in the list.
                .padding(horizontal = 16.dp)
                .background(IronvellumColors.Vault)
                // An opened logged set wears the accent edge, so it never reads as the next set's input.
                .inkBorder(if (state == RowState.EDITING) IronvellumColors.Emerald else IronvellumColors.Rune, RectangleShape, if (state == RowState.EDITING) 2.dp else 1.dp)
                .padding(vertical = 4.dp),
        ) {
            if (state == RowState.EDITING) {
                Row(Modifier.fillMaxWidth().padding(start = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        stringResource(R.string.session_set_editing_label, label).uppercase(),
                        style = MaterialTheme.typography.labelSmall,
                        letterSpacing = IronvellumTracking.InlineLabel,
                        color = IronvellumColors.EmeraldText,
                        modifier = Modifier.weight(1f).semantics { heading() },
                    )
                    InkIconButton(onClick = onToggleEdit) {
                        Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.session_close_button), tint = IronvellumColors.InkMuted)
                    }
                }
            }
            Row(
                Modifier.fillMaxWidth().padding(start = 12.dp, end = 4.dp),
                verticalAlignment = if (figures.any { it.equivalent != null }) Alignment.Top else Alignment.CenterVertically,
            ) {
                SetNumberCell(
                    label = label,
                    kind = set.kind,
                    onKind = onSetKind,
                    tone = IronvellumColors.Ink,
                    showHint = true,
                    numberStyle = MaterialTheme.typography.titleSmall,
                    modifier = Modifier.width(24.dp),
                )
                figures.forEach { figure ->
                    FigureStepper(
                        figure = figure,
                        onEdit = onEdit,
                        onType = when {
                            figure.kind == FigureKind.LOAD -> onTypeLoad
                            figure.kind.typable() -> ({ onTypeFigure(figure.kind) })
                            else -> null
                        },
                        modifier = Modifier.weight(1f),
                    )
                }
                if (metric == ExerciseMetric.ATTEMPTS_GRADE) {
                    GradeField(
                        value = set.grade.orEmpty(),
                        suggestions = gradeSuggestions,
                        onChange = { onEdit(set.copy(grade = it.take(WireLimits.GRADE_MAX))) },
                        modifier = Modifier.weight(1.35f),
                    )
                }
                if (set.warmup) WarmupCompletion(set, warmupNumber, amend, onWarmupDone)
            }
            weeklyTargetLine(set)?.let { target ->
                Text(
                    stringResource(R.string.periodization_session_target, target),
                    style = MaterialTheme.typography.labelSmall,
                    color = IronvellumColors.InkMuted,
                    modifier = Modifier.padding(start = 36.dp, top = 2.dp, bottom = 2.dp),
                )
            }
            // A hold or duration counts down to its figure and a distance run has a stopwatch;
            // only on the set in hand, and only in the live trial.
            if (timed && state == RowState.ACTIVE && (SetClock.countsDown(metric) || SetClock.countsUp(metric))) {
                TimedSetControl(
                    metric = metric,
                    targetSec = set.durationSec ?: 0,
                    clock = clock,
                    alert = timedAlert,
                    onClock = onClock,
                    onLog = onTimedLog,
                    onFill = { seconds -> onEdit(set.copy(durationSec = seconds)) },
                    modifier = Modifier.padding(start = 36.dp, end = 4.dp),
                )
            }
            if (state == RowState.EDITING) {
                // The set's own changes as buttons; Remove, the one that loses data, stands apart at the end.
                Row(
                    Modifier.fillMaxWidth().padding(start = 12.dp, end = 4.dp, top = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    IronvellumButton(
                        stringResource(if (set.warmup) R.string.session_set_count_as_working else R.string.session_set_mark_warmup),
                        onClick = { onSetKind(if (set.warmup) SetKind.WORKING else SetKind.WARMUP) },
                        quiet = true,
                    )
                    // Warm-up completion is separate from working-set logging.
                    if (!set.warmup) {
                        if (set.done) {
                            IronvellumButton(stringResource(R.string.session_set_unlog_button), onClick = onUnlog, quiet = true)
                        } else if (onLog != null) {
                            IronvellumButton(stringResource(R.string.session_set_log_button), onClick = onLog, quiet = true)
                        }
                    }
                    Spacer(Modifier.weight(1f))
                    IronvellumButton(stringResource(R.string.session_remove_button), onClick = onRemove, danger = true)
                }
                // A logged set can be rated, or re-rated, here: a rep set always (the rest bar asks those
                // by default), anything else while Settings asks for effort or the set already has one.
                // Not while the rest or seal bar is asking about this same set: one question on screen, not two.
                if (!dockAsks && set.done && !set.warmup && (metric == ExerciseMetric.REPS || EffortSetting.enabled || set.rpe != null)) {
                    EffortStrip(setLabel = label, rpe = set.rpe, onPick = onRpe)
                }
            }
        }
        return
    }
    val done = state == RowState.DONE
    val tone = if (state == RowState.UPCOMING) IronvellumColors.InkMuted.copy(alpha = 0.7f) else IronvellumColors.InkMuted
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(
                onClickLabel = if (set.warmup) {
                    stringResource(R.string.session_edit_warmup_label)
                } else {
                    stringResource(R.string.session_edit_set_label, label)
                },
                onClick = onToggleEdit,
            )
            .heightIn(min = 48.dp)
            .padding(start = 12.dp, end = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SetNumberCell(
            label = label,
            kind = set.kind,
            onKind = onSetKind,
            tone = tone,
            modifier = Modifier.width(24.dp),
        )
        // The tags after the figures: a new peak, how hard it was, what it earned. At a large text size they drop
        // under the figures instead of squeezing "10 kg x 5" into a column of its own.
        val tags: @Composable () -> Unit = {
            if (newPeak) {
                // A tag, not a control: small gold text, never boxed, never tappable.
                Icon(
                    Icons.Filled.Bolt,
                    contentDescription = null,
                    tint = IronvellumColors.SovereignGold,
                    modifier = Modifier.size(11.dp),
                )
                Spacer(Modifier.width(3.dp))
                Text(
                    UiText.themed(R.string.session_new_peak_tag, R.string.session_new_peak_tag__t).asString(),
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = ChakraPetch,
                    fontWeight = FontWeight.SemiBold,
                    color = IronvellumColors.SovereignGold,
                )
            }
            // How hard it was, muted at the right: "RPE 7" or "2 RIR". Shown even with the question off.
            if (done) {
                set.rpe?.let {
                    Text(
                        Effort.value(it, EffortSetting.scale),
                        style = MaterialTheme.typography.labelSmall,
                        color = tone,
                        maxLines = 1,
                        modifier = Modifier.padding(start = 8.dp),
                    )
                }
                // What this set added to the trial's XP: the one place XP shows mid-trial, announced as it appears.
                if (xpGain != null) {
                    val xpDescription = stringResource(R.string.session_xp_description, xpGain)
                    Text(
                        stringResource(R.string.session_xp_gain, xpGain),
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = ChakraPetch,
                        fontWeight = FontWeight.SemiBold,
                        color = IronvellumColors.EmeraldDeep,
                        maxLines = 1,
                        modifier = Modifier
                            .padding(start = 10.dp)
                            .semantics {
                                contentDescription = xpDescription
                                liveRegion = LiveRegionMode.Polite
                            },
                    )
                }
            }
        }
        val stackTags = LocalDensity.current.fontScale > 1.3f
        Column(Modifier.weight(1f).padding(start = 8.dp)) {
            Text(
                setFigureText(set, metric, weighted),
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.SemiBold,
                color = tone,
            )
            if (stackTags) Row(verticalAlignment = Alignment.CenterVertically) { tags() }
        }
        if (!stackTags) tags()
        if (set.warmup) WarmupCompletion(set, warmupNumber, amend, onWarmupDone)
        if (done) {
            // The tick closes the row, as it does a folded exercise's.
            Icon(
                Icons.Filled.Check,
                contentDescription = stringResource(R.string.session_logged_description),
                tint = IronvellumColors.Emerald,
                modifier = Modifier.padding(start = 10.dp).size(16.dp),
            )
        }
    }
}

@Composable
private fun WarmupCompletion(set: SessionSet, number: Int, amend: Boolean, onDone: (Boolean) -> Unit) {
    if (amend) {
        Text(
            stringResource(if (set.warmupDone) R.string.session_warmup_completed else R.string.session_warmup_planned),
            style = MaterialTheme.typography.labelSmall,
            color = IronvellumColors.InkMuted,
        )
    } else {
        val label = stringResource(R.string.session_warmup_completion_description, set.exerciseName, number)
        Checkbox(
            checked = set.warmupDone,
            onCheckedChange = onDone,
            modifier = Modifier.size(48.dp).semantics { contentDescription = label },
        )
    }
}

/**
 * "How hard was set 2?" with the scale's chips under it: ≤5 6 7 8 9 10 on RPE, 5+ 4 3 2 1 0 on RIR, one
 * tap. Skipping costs nothing: nothing here blocks the next set, and tapping the chosen chip again clears
 * it. The line beneath reads the chosen chip ("RPE 8: about two reps left"), or what the scale means.
 */
@Composable
internal fun EffortStrip(setLabel: String, rpe: Int?, onPick: (Int?) -> Unit, modifier: Modifier = Modifier) {
    val scale = EffortSetting.scale
    val title = stringResource(R.string.session_effort_title, setLabel)
    val scaleDescription = stringResource(R.string.session_effort_scale_description, scale.label, setLabel)
    Column(
        modifier
            .fillMaxWidth()
            .background(IronvellumColors.Ink.copy(alpha = 0.04f))
            .padding(start = 44.dp, end = 16.dp, bottom = 8.dp),
    ) {
        Row(Modifier.fillMaxWidth().heightIn(min = 24.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(title, style = MaterialTheme.typography.bodySmall, color = IronvellumColors.InkMuted, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
            Text(scale.label, style = MaterialTheme.typography.labelSmall, color = IronvellumColors.InkMuted, letterSpacing = 2.sp)
        }
        val shape = MaterialTheme.shapes.small
        Row(Modifier.fillMaxWidth().selectableGroup().semantics { contentDescription = scaleDescription }) {
            Effort.CHIPS.forEach { value ->
                val chosen = rpe == value
                Box(
                    Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .selectable(selected = chosen, role = Role.RadioButton, onClick = { onPick(if (chosen) null else value) })
                        .padding(horizontal = 2.dp, vertical = 4.dp)
                        .effortChipFace(chosen, shape),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        Effort.chip(value, scale),
                        style = MaterialTheme.typography.bodyMedium,
                        fontFamily = ChakraPetch,
                        fontWeight = if (chosen) FontWeight.Bold else FontWeight.Normal,
                        color = if (chosen) IronvellumColors.Ink else IronvellumColors.InkMuted,
                    )
                }
            }
        }
        Text(
            rpe?.let { Effort.caption(it, scale) } ?: Effort.hint(scale),
            style = MaterialTheme.typography.labelSmall,
            color = IronvellumColors.InkMuted,
            modifier = Modifier.padding(top = 2.dp),
        )
    }
}

/** An effort chip's face: the app's raised neutral fill, the chosen one tinted and outlined in the accent. */
private fun Modifier.effortChipFace(chosen: Boolean, shape: androidx.compose.ui.graphics.Shape): Modifier = this
    .clip(shape)
    .background(if (chosen) IronvellumColors.Emerald.copy(alpha = 0.28f).compositeOver(IronvellumColors.Raised) else IronvellumColors.Raised)
    .then(if (chosen) Modifier.inkBorder(IronvellumColors.Emerald, shape, 1.dp) else Modifier)

/** − number +, plain glyphs on 48dp-high targets; tapping the number types it. */
@Composable
private fun FigureStepper(
    figure: Figure,
    onEdit: (SessionSet) -> Unit,
    onType: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    // Keep the equivalent outside the digit column so it cannot push the ± targets apart.
    val (decrease, increase, type) = figure.kind.stepperRes(figure.each)
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
            StepButton("−", stringResource(decrease)) { onEdit(figure.minus) }
            Column(
                Modifier
                    .widthIn(min = FIGURE_WIDTH)
                    .heightIn(min = 48.dp)
                    .then(if (onType != null) Modifier.clickable(onClickLabel = stringResource(type), role = Role.Button, onClick = onType) else Modifier),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Column(Modifier.width(IntrinsicSize.Min), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        figure.value,
                        style = MaterialTheme.typography.titleLarge,
                        fontFamily = ChakraPetch,
                        fontWeight = FontWeight.Bold,
                        fontSize = if (figure.value.length >= 5) 18.sp else 22.sp,
                        color = IronvellumColors.Ink,
                        maxLines = 1,
                        softWrap = false,
                    )
                    if (onType != null) {
                        Box(Modifier.fillMaxWidth().height(1.dp).background(IronvellumColors.InkMuted.copy(alpha = 0.55f)))
                    }
                }
                if (figure.unit.isNotEmpty()) {
                    Text(figure.unit, style = MaterialTheme.typography.labelSmall, fontSize = 10.sp, color = IronvellumColors.InkMuted, modifier = Modifier.padding(top = 2.dp))
                }
            }
            StepButton("+", stringResource(increase)) { onEdit(figure.plus) }
        }
        figure.equivalent?.let {
            Text(it, style = MaterialTheme.typography.labelSmall, color = IronvellumColors.InkMuted, textAlign = TextAlign.Center)
        }
    }
}

@Composable
private fun StepButton(symbol: String, description: String, onClick: () -> Unit) {
    val haptic = LocalHapticFeedback.current
    Box(
        Modifier
            .size(width = 44.dp, height = 48.dp)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = InkPressIndication,
                role = Role.Button,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
                    onClick()
                },
            )
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            symbol,
            style = MaterialTheme.typography.titleLarge,
            fontFamily = ChakraPetch,
            color = IronvellumColors.InkMuted,
            modifier = Modifier.clearAndSetSemantics {},
        )
    }
}

/** A grade is the gym's own label; never coerce it into a named grading system. */
@Composable
private fun GradeField(
    value: String,
    suggestions: List<String>,
    onChange: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val gradeDescription = stringResource(R.string.session_grade_description)
    Column(modifier.padding(start = 8.dp, end = 4.dp)) {
        Text(stringResource(R.string.session_grade_gym_label), style = MaterialTheme.typography.labelMedium, color = IronvellumColors.InkMuted)
        BasicTextField(
            value = value,
            onValueChange = { entered -> entered.take(WireLimits.GRADE_MAX).takeIf { it != value }?.let(onChange) },
            singleLine = true,
            textStyle = MaterialTheme.typography.titleMedium.copy(
                fontFamily = ChakraPetch,
                fontWeight = FontWeight.Bold,
                color = IronvellumColors.Ink,
            ),
            cursorBrush = SolidColor(IronvellumColors.Ink),
            modifier = Modifier.fillMaxWidth().semantics { contentDescription = gradeDescription },
            decorationBox = { field ->
                Box(Modifier.heightIn(min = 48.dp), contentAlignment = Alignment.CenterStart) {
                    if (value.isEmpty()) {
                        Text(stringResource(R.string.session_grade_gym_hint), style = MaterialTheme.typography.labelSmall, color = IronvellumColors.InkMuted)
                    }
                    field()
                }
            },
        )
        Box(Modifier.fillMaxWidth().height(1.dp).background(IronvellumColors.Rune))
        if (suggestions.isNotEmpty()) {
            FlowRow(
                Modifier.padding(top = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                suggestions.take(5).forEach { suggestion ->
                    InkChip(suggestion, onClick = { if (suggestion != value) onChange(suggestion.take(WireLimits.GRADE_MAX)) })
                }
            }
        }
    }
}

@Composable
internal fun RowAction(label: String, color: Color, onClick: () -> Unit) {
    Box(
        Modifier
            .heightIn(min = 48.dp)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, style = MaterialTheme.typography.labelLarge, color = color)
    }
}

/**
 * An exercise that is not open, on one line: how far along it is says it all.
 * Not started shows its prescription, partly done "1/3 sets" and a tiny bar,
 * complete a small emerald tick and its best set. Tapping opens it.
 */
@Composable
internal fun FoldedExerciseRow(
    name: String,
    subline: String,
    done: Int,
    total: Int,
    hasNote: Boolean,
    onOpen: () -> Unit,
    modifier: Modifier = Modifier,
    // The folded exercise still holds the next set: it keeps the open card's emerald bar in the gutter.
    current: Boolean = false,
) {
    val complete = total > 0 && done == total
    Row(
        modifier
            .fillMaxWidth()
            .heightIn(min = 60.dp)
            .then(
                if (current) {
                    Modifier.drawBehind { drawRect(IronvellumColors.Emerald, Offset(-16.dp.toPx(), 0f), Size(3.dp.toPx(), size.height)) }
                } else {
                    Modifier
                },
            )
            .clickable(
                onClickLabel = stringResource(
                    if (hasNote) R.string.session_folded_open_note_description else R.string.session_folded_open_description,
                    name,
                ),
                onClick = onOpen,
            )
            // Starts where an open card's title does (the card's own 16dp inside the screen's), not further in.
            .padding(start = 16.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f).padding(vertical = 8.dp)) {
            Text(
                name,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                color = if (complete) IronvellumColors.InkMuted else IronvellumColors.Ink,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                subline,
                style = MaterialTheme.typography.bodySmall,
                color = IronvellumColors.InkMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (done in 1 until total) {
            Row(Modifier.padding(end = 12.dp), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                repeat(total.coerceAtMost(MINI_BAR_SEGMENTS)) { index ->
                    Box(
                        Modifier
                            .size(width = 10.dp, height = 3.dp)
                            .background(if (index < done) IronvellumColors.Emerald else IronvellumColors.Rune),
                    )
                }
            }
        }
        if (hasNote) {
            Icon(
                Icons.Outlined.EditNote,
                contentDescription = stringResource(R.string.session_folded_note_description),
                tint = IronvellumColors.InkMuted,
                modifier = Modifier.padding(end = 10.dp).size(14.dp),
            )
        }
        if (complete) {
            Icon(
                Icons.Filled.Check,
                contentDescription = stringResource(R.string.common_done),
                tint = IronvellumColors.Emerald,
                modifier = Modifier.padding(end = 6.dp).size(16.dp),
            )
        }
        Icon(
            Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = IronvellumColors.InkMuted,
            modifier = Modifier.size(20.dp),
        )
    }
}

/** A folded exercise's bar stops growing here; a long block just reads as a long bar. */
private const val MINI_BAR_SEGMENTS = 8

/** A straight 1dp rule between folded rows, inset to the text. */
@Composable
internal fun FolderRule() {
    Box(Modifier.fillMaxWidth().padding(start = 16.dp).height(1.dp).background(IronvellumColors.Rune))
}

/**
 * The ways to add to the trial: another exercise, a name, a note. Rows, not
 * fields: each opens its own entry, and shows what is set.
 */
@Composable
private fun TrialEndRows(
    nameValue: String,
    nameSet: Boolean,
    noteValue: String?,
    onAddExercise: () -> Unit,
    onDetails: () -> Unit,
) {
    Column(Modifier.fillMaxWidth()) {
        FolderRuleFull()
        EndRow(Icons.Filled.Add, stringResource(R.string.session_end_add_exercise), null, false, onAddExercise)
        FolderRuleFull()
        // The name and the notes are one row and one sheet: two rows here read as two chores at the end of a trial.
        EndRow(
            Icons.Outlined.Edit,
            UiText.themed(R.string.session_end_details_title, R.string.session_end_details_title__t).asString(),
            listOfNotNull(nameValue, noteValue).joinToString(" · "),
            nameSet || noteValue != null,
            onDetails,
        )
        FolderRuleFull()
    }
}

@Composable
private fun FolderRuleFull() {
    Box(Modifier.fillMaxWidth().height(1.dp).background(IronvellumColors.Rune))
}

@Composable
private fun EndRow(icon: ImageVector, label: String, value: String?, valueSet: Boolean, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(icon, contentDescription = null, tint = IronvellumColors.InkMuted, modifier = Modifier.size(18.dp))
        Text(label, style = MaterialTheme.typography.bodyMedium, color = IronvellumColors.Ink)
        if (value != null) {
            Text(
                value,
                style = MaterialTheme.typography.bodySmall,
                color = if (valueSet) IronvellumColors.Ink else IronvellumColors.InkMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.End,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

/**
 * The docked bar, on raised paper with a top rule. One slot, three states, all
 * the same height so nothing moves when it changes: the rest while one runs,
 * the next set when ready, slide to seal once every set is logged.
 */
@Composable
private fun TrialFooter(
    modifier: Modifier = Modifier,
    allLogged: Boolean,
    rest: RestTimer?,
    nextSetNumber: Int?,
    nextLine: String?,
    /** Mid-round in a superset: this set does not start a rest, and the next one is not waiting on one. */
    noRestYet: Boolean,
    onLog: () -> Unit,
    onExtend: () -> Unit,
    onShorten: () -> Unit,
    onSkip: () -> Unit,
    onSealed: () -> Unit,
    slideReset: Int,
    /** The set just logged, whose effort the rest bar (or, after the last set, the seal bar) asks; null when it is not asking. */
    effortSet: SessionSet? = null,
    effortLabel: String = "",
    onRate: (Int?) -> Unit = {},
) {
    val now = restNow(rest)
    Box(
        modifier
            .fillMaxWidth()
            // Every state is at least this tall; the rest grows only while its effort chips show.
            .heightIn(min = FOOTER_HEIGHT)
            .background(IronvellumColors.VaultHigh)
            .drawBehind { drawRect(IronvellumColors.Rune, size = Size(size.width, 1.dp.toPx())) }
            .padding(horizontal = 16.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        when {
            allLogged -> Column(Modifier.fillMaxWidth()) {
                if (effortSet != null) {
                    RestEffort(effortSet, effortLabel, onRate)
                    Spacer(Modifier.height(8.dp))
                }
                SlideToSeal(
                    label = UiText.themed(R.string.session_slide_to_seal, R.string.session_slide_to_seal__t).asString(),
                    onSealed = onSealed,
                    resetKey = slideReset,
                )
            }
            rest != null && !rest.isOver(now) -> RestStrip(rest, now, nextSetNumber, onExtend, onShorten, onSkip, effortSet, effortLabel, onRate)
            nextLine != null && nextSetNumber != null -> NextSetStrip(nextSetNumber, nextLine, noRestYet, onLog)
            // No sets at all: an open trial that has not begun. Nothing to log or seal yet.
            else -> SlideToSeal(
                label = UiText.themed(R.string.session_slide_log_first, R.string.session_slide_log_first__t).asString(),
                onSealed = onSealed,
                enabled = false,
            )
        }
    }
}

/** The rest between sets, counting down, with its moves: a little less, a little more, or none at all. */
@Composable
private fun RestStrip(
    timer: RestTimer,
    now: Long,
    nextSetNumber: Int?,
    onExtend: () -> Unit,
    onShorten: () -> Unit,
    onSkip: () -> Unit,
    effortSet: SessionSet? = null,
    effortLabel: String = "",
    onRate: (Int?) -> Unit = {},
) {
    Column(Modifier.fillMaxWidth()) {
        // A minimum height, not a fixed one: the clock, the label and the three actions grow with the text size.
        val rowHeight = if (effortSet != null) REST_ROW_HEIGHT_WITH_EFFORT else REST_ROW_HEIGHT
        Row(Modifier.fillMaxWidth().heightIn(min = rowHeight), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.Center) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        timer.label(now),
                        fontFamily = ChakraPetch,
                        fontWeight = FontWeight.Bold,
                        fontSize = 28.sp,
                        lineHeight = 28.sp,
                        color = IronvellumColors.Ink,
                        maxLines = 1,
                    )
                    Text(
                        if (nextSetNumber != null) {
                            stringResource(R.string.session_rest_next_label, nextSetNumber)
                        } else {
                            stringResource(R.string.session_rest_label)
                        },
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = ChakraPetch,
                        color = IronvellumColors.InkMuted,
                        letterSpacing = IronvellumTracking.InlineLabel,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f).padding(start = 12.dp),
                    )
                }
                // The soft ceiling: past it more rest adds nothing; +15 still extends.
                if (timer.maxSeconds > 0) {
                    Text(
                        stringResource(R.string.session_rest_max, RestTimer.clock(timer.maxSeconds)),
                        style = MaterialTheme.typography.labelSmall,
                        color = IronvellumColors.InkMuted,
                        lineHeight = 12.sp,
                        maxLines = 2,
                    )
                }
            }
            FooterAction(stringResource(R.string.session_rest_shorten_button, RestTimer.SHORTEN_SECONDS), IronvellumColors.Ink, rowHeight, onShorten)
            FooterAction(stringResource(R.string.session_rest_extend_button, RestTimer.EXTEND_SECONDS), IronvellumColors.Ink, rowHeight, onExtend)
            FooterAction(stringResource(R.string.session_skip_button), IronvellumColors.InkMuted, rowHeight, onSkip)
        }
        if (effortSet != null) RestEffort(effortSet, effortLabel, onRate)
        // The gap above the sweep keeps the soft ceiling's line off the bar.
        Spacer(Modifier.height(6.dp))
        // The sweep: what is left of the rest.
        val left = (timer.remainingMs(now).toFloat() / timer.totalMs.coerceAtLeast(1L)).coerceIn(0f, 1f)
        Box(Modifier.fillMaxWidth().height(3.dp).background(IronvellumColors.Rune)) {
            Box(Modifier.fillMaxWidth(left).fillMaxHeight().background(IronvellumColors.InkMuted))
        }
    }
}

/**
 * The rest bar's effort question: "Set 2: reps left?" with one-tap chips on the lifter's own scale
 * (RIR 0 1 2 3 4+, or RPE ≤6 7 8 9 10). A tap rates the set just logged and the chips collapse to a quiet
 * "RIR 2 ✓" with Change; the block keeps its height either way and the rest keeps counting.
 */
@Composable
private fun RestEffort(set: SessionSet, label: String, onRate: (Int?) -> Unit) {
    val scale = EffortSetting.scale
    var reopened by remember(set.id) { mutableStateOf(false) }
    val rpe = set.rpe
    // Grows and shrinks in place between the question and the quiet "rated" line: no empty band left behind.
    Box(Modifier.fillMaxWidth().animateContentSize()) {
        if (rpe != null && !reopened) {
            val ratedDescription = stringResource(R.string.session_effort_rated_description, label, Effort.caption(rpe, scale))
            Row(
                Modifier.fillMaxWidth().heightIn(min = EFFORT_DONE_HEIGHT),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    stringResource(R.string.session_effort_rated, label, Effort.value(rpe, scale)),
                    style = MaterialTheme.typography.bodySmall,
                    color = IronvellumColors.InkMuted,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .weight(1f)
                        .semantics { contentDescription = ratedDescription },
                )
                Text(
                    stringResource(R.string.session_effort_change_button),
                    style = MaterialTheme.typography.labelMedium,
                    color = IronvellumColors.InkMuted,
                    modifier = Modifier
                        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                        .clickable(onClickLabel = stringResource(R.string.session_effort_change_description), role = Role.Button) { reopened = true }
                        .padding(horizontal = 8.dp)
                        .wrapContentHeight(Alignment.CenterVertically),
                )
            }
        } else {
            Column(Modifier.fillMaxWidth().heightIn(min = EFFORT_BLOCK_HEIGHT)) {
                Row(Modifier.fillMaxWidth().heightIn(min = 24.dp).padding(end = LOG_BUTTON_SLOT), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        stringResource(
                            if (scale == EffortScale.RIR) R.string.session_effort_ask_reps else R.string.session_effort_ask_hard,
                            label,
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = IronvellumColors.Ink,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                }
                val shape = MaterialTheme.shapes.small
                // Stops short of the end of the bar, where the log button sits between sets: a tap meant to log
                // the next set must never land on a chip and rate the one before. The scale's name holds that slot.
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Row(Modifier.weight(1f).selectableGroup()) {
                    restEffortChips(scale).forEach { (value, face) ->
                        val chosen = rpe == value
                        Box(
                            Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .selectable(
                                    selected = chosen,
                                    role = Role.RadioButton,
                                    onClick = {
                                        reopened = false
                                        onRate(if (chosen) null else value)
                                    },
                                )
                                .semantics { contentDescription = restEffortSpoken(value, scale) }
                                .padding(horizontal = 2.dp, vertical = 4.dp)
                                .effortChipFace(chosen, shape),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                face,
                                style = MaterialTheme.typography.bodyMedium,
                                fontFamily = ChakraPetch,
                                fontWeight = if (chosen) FontWeight.Bold else FontWeight.Normal,
                                color = if (chosen) IronvellumColors.Ink else IronvellumColors.InkMuted,
                            )
                        }
                    }
                }
                Text(
                    scale.label,
                    style = MaterialTheme.typography.labelSmall,
                    color = IronvellumColors.InkMuted,
                    letterSpacing = 2.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.width(LOG_BUTTON_SLOT),
                )
                }
            }
        }
    }
}

/** The rest bar's chips, left to right: the stored RPE and what the chip says. The same six as the strip under a row, [Effort.CHIPS], so one range reads everywhere. */
internal fun restEffortChips(scale: EffortScale): List<Pair<Int, String>> = Effort.CHIPS.map { it to Effort.chip(it, scale) }

/**
 * The set the effort question is about: the one just logged. A set logged some other way than the log button (the
 * lock screen, the notification) takes the question over from the older one, so a stale prompt never lingers over
 * a set that is no longer the latest, and a set taken back has none. [seen] is the logged ids the last time this
 * ran (null on the first read, a trial coming back: nothing is taken over then); [order] is the sets in trial order.
 */
internal fun effortTarget(seen: Set<Long>?, now: Set<Long>, current: Long?, order: List<Long>): Long? {
    if (current != null && current !in now) return null
    if (seen == null) return current
    return order.lastOrNull { it in now && it !in seen } ?: current
}

/** Where the live trial asks how hard the set just logged was. */
internal enum class EffortAsk { REST_BAR, SEAL_BAR, UNDER_ROW, NONE }

/**
 * The rest bar asks while the rest counts down, for a set counted in reps, whatever Settings says.
 * The last rep set is asked on the bar too, above slide to seal: under its folded row it sat off
 * screen and the trial was sealed without it. Otherwise (the rest ran out, no rest timer) a rep set
 * is still asked under its row; any other set only when Settings asks for effort.
 */
internal fun effortAsk(restRunning: Boolean, allLogged: Boolean, reps: Boolean, settingOn: Boolean): EffortAsk = when {
    restRunning && !allLogged && reps -> EffortAsk.REST_BAR
    allLogged && reps -> EffortAsk.SEAL_BAR
    reps || settingOn -> EffortAsk.UNDER_ROW
    else -> EffortAsk.NONE
}

private fun restEffortSpoken(rpe: Int, scale: EffortScale): String = when (scale) {
    EffortScale.RIR ->
        if (rpe <= Effort.MIN) resText(R.string.session_effort_reserve_many)
        else Words.text(UiText.plural(R.plurals.session_effort_reserve, Effort.rir(rpe)))
    EffortScale.RPE ->
        if (rpe <= Effort.MIN) resText(R.string.session_effort_rpe_low) else resText(R.string.session_effort_rpe, rpe)
}

/** What a tick just earned, floating briefly: the lift and its XP. */
private data class LiveGain(val serial: Int, val name: String, val amount: Int)

/**
 * " · Pull-up +24 XP" in the header's stats line for a moment after a tick, in the place the minutes left take
 * back afterwards. It has a slot of its own, so it is never laid over a card or a notice, and nothing moves;
 * the XP chip's live region is what a screen reader announces. With animations off it shows and goes without fading.
 */
@Composable
private fun LiveGainTag(gain: LiveGain, motion: Boolean, onGone: (serial: Int) -> Unit, modifier: Modifier = Modifier) {
    val alpha = remember(gain.serial) { Animatable(1f) }
    LaunchedEffect(gain.serial) {
        delay(1_100)
        if (motion) alpha.animateTo(0f, tween(500))
        else delay(500)
        onGone(gain.serial)
    }
    Row(
        modifier
            .graphicsLayer { this.alpha = alpha.value }
            .clearAndSetSemantics { },
    ) {
        val style = MaterialTheme.typography.labelMedium
        Text(
            " · ${gain.name}",
            style = style,
            fontFamily = ChakraPetch,
            fontWeight = FontWeight.SemiBold,
            color = IronvellumColors.EmeraldText,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false),
        )
        Text(
            " " + stringResource(R.string.session_xp_gain, gain.amount),
            style = style,
            fontFamily = ChakraPetch,
            fontWeight = FontWeight.SemiBold,
            color = IronvellumColors.EmeraldText,
            maxLines = 1,
            softWrap = false,
        )
    }
}

@Composable
private fun FooterAction(label: String, color: Color, minHeight: Dp, onClick: () -> Unit) {
    // The full row height stays the tap target; a raised 44dp plate inside it says "button" to a chalky glance.
    Box(
        Modifier
            .defaultMinSize(minWidth = 52.dp, minHeight = minHeight)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 2.dp),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .defaultMinSize(minWidth = 48.dp, minHeight = 44.dp)
                .clip(MaterialTheme.shapes.extraSmall)
                .background(IronvellumColors.Raised)
                .padding(horizontal = 8.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(label, style = MaterialTheme.typography.labelLarge, color = color)
        }
    }
}

/** What is next, and the one emerald control: tick the set. Reads as a row you tick, not a slab. */
@Composable
private fun NextSetStrip(setNumber: Int, line: String, noRestYet: Boolean, onLog: () -> Unit) {
    val logDescription = stringResource(R.string.session_log_set_description, setNumber)
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(
                stringResource(if (noRestYet) R.string.session_next_no_rest_label else R.string.session_next_label),
                style = MaterialTheme.typography.labelSmall,
                fontFamily = ChakraPetch,
                color = IronvellumColors.InkMuted,
                letterSpacing = IronvellumTracking.InlineLabel,
            )
            Text(
                line,
                style = MaterialTheme.typography.bodyLarge,
                color = IronvellumColors.Ink,
            )
        }
        Box(
            Modifier
                .size(52.dp)
                .clip(MaterialTheme.shapes.medium)
                .background(IronvellumColors.Emerald)
                .clickable(role = Role.Button, onClick = onLog)
                .semantics { contentDescription = logDescription },
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Filled.Check, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(26.dp))
        }
    }
}

/** The clock of the rest in the footer: ticks while one runs, and only then. */
@Composable
internal fun restNow(timer: RestTimer?): Long {
    var now by remember(timer) { mutableLongStateOf(SystemClock.elapsedRealtime()) }
    LaunchedEffect(timer) {
        while (timer != null && !timer.isOver(now)) {
            delay(250)
            now = SystemClock.elapsedRealtime()
        }
    }
    return now
}

/** Keep the caret after a zero added to a leading decimal separator. */
internal fun sanitizeDistanceField(input: TextFieldValue, maxDecimals: Int, maxLength: Int): TextFieldValue {
    val text = DecimalInput.sanitize(input.text, maxDecimals, maxLength)
    val leadingZero = input.text.firstOrNull() in listOf('.', ',') && text.startsWith("0.")
    fun offset(at: Int) = (at + if (leadingZero) 1 else 0).coerceIn(0, text.length)
    return input.copy(
        text = text,
        selection = TextRange(offset(input.selection.start), offset(input.selection.end)),
        composition = input.composition?.let { TextRange(offset(it.start), offset(it.end)) },
    )
}

/** Typed reps, seconds, minutes, attempts or distance in the selected display unit. */
@Composable
internal fun FigureEntryDialog(
    set: SessionSet,
    number: Int,
    kind: FigureKind,
    onApply: (Double) -> Unit,
    onDismiss: () -> Unit,
) {
    val initial = if (kind == FigureKind.KM) NumberText.trimmed(set.typedFigure(kind), 3, Locale.ROOT) else set.typedFigure(kind).toInt().toString()
    var field by remember(set.id, kind) { mutableStateOf(TextFieldValue(initial, TextRange(0, initial.length))) }
    val parsed = if (kind == FigureKind.KM) validSessionDistance(field.text, Units.current)
    else field.text.toIntOrNull()?.takeIf { it in 0..FIGURE_INPUT_MAX }?.toDouble()
    val focus = remember { FocusRequester() }
    LaunchedEffect(set.id, kind) { focus.requestFocus() }
    IronvellumDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text(
                    set.exerciseName,
                    style = MaterialTheme.typography.titleMedium,
                    color = IronvellumColors.Ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    stringResource(R.string.session_figure_dialog_set, number),
                    style = MaterialTheme.typography.labelSmall,
                    color = IronvellumColors.InkMuted,
                )
            }
        },
        text = {
            OutlinedTextField(
                shape = MaterialTheme.shapes.small,
                value = field,
                onValueChange = { field = if (kind == FigureKind.KM) sanitizeDistanceField(it, 3, 8) else it.copy(text = it.text.filter(Char::isDigit).take(4)) },
                singleLine = true,
                label = {
                    Text(
                        when (kind) {
                            FigureKind.SECONDS, FigureKind.MINUTES -> stringResource(R.string.session_figure_label_seconds)
                            FigureKind.ATTEMPTS -> stringResource(R.string.session_figure_label_attempts)
                            FigureKind.KM -> stringResource(R.string.session_stepper_distance_type) + " (" + Distances.label(Units.current) + ")"
                            else -> stringResource(R.string.session_figure_label_reps)
                        },
                    )
                },
                isError = parsed == null,
                keyboardOptions = KeyboardOptions(keyboardType = if (kind == FigureKind.KM) KeyboardType.Decimal else KeyboardType.Number),
                colors = fieldColors(accent = IronvellumColors.SystemGreen),
                modifier = Modifier.fillMaxWidth().focusRequester(focus),
            )
        },
        confirmButton = {
            IronvellumButton(stringResource(R.string.common_save), enabled = parsed != null, onClick = {
                parsed?.let { value -> if (value == initial.toDouble()) onDismiss() else onApply(value) }
            })
        }
    )
}

/**
 * Names this trial, never the rite it came from. Shown in Tidings once sealed,
 * so a blank name falls back to the rite's own. Saved on Save, trimmed.
 */
@Composable
private fun TrialNameField(
    draft: String,
    onDraft: (String) -> Unit,
    signedIn: Boolean,
    hint: String,
) {
            OutlinedTextField(
                shape = MaterialTheme.shapes.small,
                value = draft,
                onValueChange = { onDraft(it.take(TITLE_CAP)) },
                singleLine = true,
                label = {
                    FieldLabel(
                        icon = { Icon(Icons.Outlined.Public, null, Modifier.size(14.dp), tint = IronvellumColors.InkMuted) },
                        text = if (signedIn) {
                            UiText.themed(R.string.session_name_field_feed, R.string.session_name_field_feed__t).asString()
                        } else {
                            stringResource(R.string.session_name_field)
                        },
                        color = IronvellumColors.InkMuted,
                    )
                },
                placeholder = { Text(hint, style = MaterialTheme.typography.bodySmall, color = IronvellumColors.InkMuted) },
                trailingIcon = { CharCounter(draft.length, TITLE_CAP, IronvellumColors.SystemGreen) },
                colors = fieldColors(accent = IronvellumColors.SystemGreen, unfocusedBorder = IronvellumColors.Rune),
                modifier = Modifier.fillMaxWidth(),
            )
}

/**
 * One exercise's note for this trial, in a sheet of its own. It stays on the
 * device; the note the last trial left on the same exercise sits beneath the
 * field. Saved on Save, trimmed; a blank note clears it.
 */
@Composable
private fun ExerciseNoteDialog(
    name: String,
    current: String,
    lastNote: String?,
    onSave: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var draft by rememberSaveable { mutableStateOf(current) }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    val noteDescription = stringResource(R.string.session_exercise_note_description, name)
    IronvellumDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text(name)
                Text(
                    UiText.themed(R.string.session_exercise_note_subtitle, R.string.session_exercise_note_subtitle__t).asString(),
                    style = MaterialTheme.typography.bodySmall,
                    color = IronvellumColors.InkMuted,
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    shape = MaterialTheme.shapes.small,
                    value = draft,
                    onValueChange = { draft = it.take(EXERCISE_NOTE_MAX) },
                    minLines = 4,
                    trailingIcon = { CharCounter(draft.length, EXERCISE_NOTE_MAX, IronvellumColors.SystemGreen) },
                    colors = fieldColors(accent = IronvellumColors.SystemGreen, unfocusedBorder = IronvellumColors.Rune),
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(focus)
                        .semantics { contentDescription = noteDescription },
                )
                if (lastNote != null) {
                    Text(stringResource(R.string.session_last_note, lastNote), style = MaterialTheme.typography.bodySmall, color = IronvellumColors.InkMuted)
                }
            }
        },
        confirmButton = { IronvellumButton(stringResource(R.string.common_save), onClick = { onSave(draft.trim()) }) },
        dismissButton = { IronvellumButton(stringResource(R.string.common_cancel), quiet = true, onClick = onDismiss) },
    )
}

/**
 * The public note, which every Ironbound in Tidings can read, and the private
 * one, which never leaves the device. The private note is saved as typed.
 */
@Composable
private fun TrialDetailsDialog(
    name: String,
    nameHint: String,
    publicNote: String,
    privateNote: String,
    signedIn: Boolean,
    onSave: (name: String, publicNote: String, privateNote: String) -> Unit,
    onDismiss: () -> Unit,
) {
    var title by rememberSaveable { mutableStateOf(name) }
    var pub by rememberSaveable { mutableStateOf(publicNote) }
    var priv by rememberSaveable { mutableStateOf(privateNote) }
    IronvellumDialog(
        onDismissRequest = onDismiss,
        title = { Text(UiText.themed(R.string.session_end_details_title, R.string.session_end_details_title__t).asString()) },
        text = {
            Column {
                TrialNameField(title, { title = it }, signedIn, nameHint)
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    shape = MaterialTheme.shapes.small,
                    value = pub,
                    onValueChange = { pub = it.take(PUBLIC_NOTE_CAP) },
                    minLines = 2,
                    label = {
                        FieldLabel(
                            icon = { Icon(Icons.Outlined.Public, null, Modifier.size(14.dp), tint = IronvellumColors.SystemGreen) },
                            text = if (signedIn) {
                                UiText.themed(R.string.session_note_public_signed_in, R.string.session_note_public_signed_in__t).asString()
                            } else {
                                UiText.themed(R.string.session_note_public_signed_out, R.string.session_note_public_signed_out__t).asString()
                            },
                            color = IronvellumColors.SystemGreen,
                        )
                    },
                    placeholder = {
                        Text(
                            UiText.themed(R.string.session_note_public_hint, R.string.session_note_public_hint__t).asString(),
                            style = MaterialTheme.typography.bodySmall,
                            color = IronvellumColors.InkMuted,
                        )
                    },
                    trailingIcon = { CharCounter(pub.length, PUBLIC_NOTE_CAP, IronvellumColors.SystemGreen) },
                    colors = fieldColors(accent = IronvellumColors.SystemGreen, unfocusedBorder = IronvellumColors.Rune),
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    shape = MaterialTheme.shapes.small,
                    value = priv,
                    onValueChange = { priv = it.take(WireLimits.PRIVATE_NOTE_MAX) },
                    minLines = 2,
                    label = {
                        FieldLabel(
                            icon = { Icon(Icons.Outlined.Lock, null, Modifier.size(14.dp), tint = IronvellumColors.InkMuted) },
                            text = stringResource(R.string.session_note_private_label),
                            color = IronvellumColors.InkMuted,
                        )
                    },
                    placeholder = { Text(stringResource(R.string.session_note_private_hint), style = MaterialTheme.typography.bodySmall, color = IronvellumColors.InkMuted) },
                    colors = fieldColors(accent = IronvellumColors.InkMuted, focusedBorder = IronvellumColors.SystemGreen, unfocusedBorder = IronvellumColors.Rune),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = { IronvellumButton(stringResource(R.string.common_save), onClick = { onSave(title.trim(), pub.trim(), priv) }) },
        dismissButton = { IronvellumButton(stringResource(R.string.common_cancel), quiet = true, onClick = onDismiss) },
    )
}


@Composable
private fun FieldLabel(
    icon: @Composable () -> Unit,
    text: String,
    color: Color,
) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        icon()
        Text(text, style = MaterialTheme.typography.labelSmall, fontFamily = ChakraPetch, color = color)
    }
}

/** Counter only appears as the cap nears — no noise while there's room. */
@Composable
private fun CharCounter(length: Int, cap: Int, accent: Color) {
    if (length <= cap * 4 / 5) return
    val near = length >= cap * 9 / 10
    Text(
        "${cap - length}",
        style = MaterialTheme.typography.labelSmall,
        fontFamily = ChakraPetch,
        color = if (near) IronvellumColors.DangerRed else accent,
    )
}
@Composable
internal fun fieldColors(
    accent: Color,
    focusedBorder: Color = accent,
    unfocusedBorder: Color = accent.copy(alpha = 0.4f),
) = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = focusedBorder,
    unfocusedBorderColor = unfocusedBorder,
    focusedLabelColor = accent,
    unfocusedLabelColor = IronvellumColors.InkMuted,
    cursorColor = accent,
    focusedTextColor = IronvellumColors.Ink,
    unfocusedTextColor = IronvellumColors.Ink,
)

/**
 * The live workout clock. Read from [startedAtMs] every tick, never counted
 * locally, so leaving and returning shows the true figure; ticks only while
 * the screen is started, and is its own composable so the tick recomposes
 * this text alone, not the whole session.
 */
@Composable
private fun SessionElapsed(startedAtMs: Long) {
    val lifecycleOwner = LocalLifecycleOwner.current
    val now by produceState(System.currentTimeMillis(), startedAtMs, lifecycleOwner) {
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                value = System.currentTimeMillis()
                // Land on the next whole second of elapsed time.
                delay(1_000L - (value - startedAtMs).mod(1_000L))
            }
        }
    }
    Text(
        SessionClock.elapsedLabel(now - startedAtMs),
        style = MaterialTheme.typography.titleSmall,
        fontFamily = ChakraPetch,
        fontWeight = FontWeight.Bold,
        color = IronvellumColors.Ink,
        maxLines = 1,
    )
}

@Composable
private fun SessionFinishEstimate(secondsLeft: Int) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val remainingMs = secondsLeft * 1_000L
    val finishMinute by produceState((System.currentTimeMillis() + remainingMs) / 60_000L, remainingMs, lifecycleOwner) {
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                val finishMs = System.currentTimeMillis() + remainingMs
                value = finishMs / 60_000L
                delay(60_000L - finishMs.mod(60_000L))
            }
        }
    }
    val finishTime = remember(context, finishMinute) {
        DateFormat.getTimeFormat(context).format(java.util.Date(finishMinute * 60_000L))
    }
    Text(
        " · " + stringResource(R.string.session_minutes_left, SessionClock.minutes(secondsLeft), finishTime),
        style = MaterialTheme.typography.labelMedium,
        color = IronvellumColors.InkMuted,
    )
}

/** Canonical modifier vocabulary — free text drifted ("defecit" vs "deficit"). */
/** A hold steps in fives; a minute is twelve taps, not sixty. */
private const val HOLD_STEP_SECONDS = 5

/** Duration work steps in 5-minute bites — tapping to a Boxing round one
 *  minute at a time is the same trap the hold step fixed. */
private const val DURATION_STEP_MINUTES = 5


/** Starting figure for a hold added mid-session; activities wait for input. */
private const val DEFAULT_HOLD_SECONDS = 30

/**
 * Whether the picker has anything to show: a modifier that fits, or one
 * already set that the lifter can remove. "weighted" alone is not enough -
 * the load sets it, the picker only notes it.
 */
private fun canEditModifiers(applicable: List<String>, modifiers: String?): Boolean =
    applicable.isNotEmpty() || modifierTokens(modifiers).any { !it.equals(WEIGHTED_MODIFIER, ignoreCase = true) }

@Composable
private fun ModifierPickerDialog(
    exerciseName: String,
    applicable: List<String>,
    current: String,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var picked by remember(exerciseName) { mutableStateOf(current) }
    // Every token already set stays visible and removable, fitting or not
    // (modifierChips flags it): a legacy "banded" is never dropped behind his back.
    val weighted = modifierTokens(picked).any { it.equals(WEIGHTED_MODIFIER, ignoreCase = true) }
    IronvellumDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text(
                    stringResource(R.string.session_modifiers_heading),
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = ChakraPetch,
                    color = IronvellumColors.InkMuted,
                    letterSpacing = 2.sp,
                )
                Text(exerciseName, style = MaterialTheme.typography.titleMedium, color = IronvellumColors.Ink)
            }
        },
        text = {
            Column {
                Text(
                    stringResource(R.string.session_modifiers_applies),
                    style = MaterialTheme.typography.bodySmall,
                    color = IronvellumColors.InkMuted,
                )
                if (weighted) {
                    Text(
                        stringResource(R.string.session_modifiers_weighted),
                        style = MaterialTheme.typography.labelSmall,
                        color = IronvellumColors.SystemGreen,
                        modifier = Modifier.padding(top = 6.dp),
                    )
                }
                Spacer(Modifier.height(10.dp))
                ModifierChipGrid(
                    chips = modifierChips(applicable, picked, exerciseName),
                    onToggle = { picked = toggleModifier(picked, it) },
                )
            }
        },
        confirmButton = { IronvellumButton(stringResource(R.string.common_save), onClick = { onConfirm(picked) }) },
        dismissButton = { IronvellumButton(stringResource(R.string.common_cancel), quiet = true, onClick = onDismiss) },
    )
}

/** A field's label and its "before → after" figures, as the update dialog lists them. */
private fun fieldLine(change: RoutineUpdate.Change, field: RoutineUpdate.Field, weighted: Boolean): Pair<String, String> {
    val (before, after) = change
    val unit = if (change.isHold) "s" else ""
    return when (field) {
        RoutineUpdate.Field.SETS -> resText(R.string.session_field_sets) to "${before.targetSets} → ${after.targetSets}"
        RoutineUpdate.Field.REPS ->
            resText(if (change.isHold) R.string.session_field_hold else R.string.session_figure_label_reps) to "${before.targetReps}$unit → ${after.targetReps}$unit"
        // "60 kg", spaced like every other load on the screen (formatKg's "60kg" is the compact rite-row form).
        RoutineUpdate.Field.LOAD -> resText(R.string.session_field_load) to "${Units.label(before.targetWeightKg, weighted, before.exerciseName)} → ${Units.label(after.targetWeightKg, weighted, after.exerciseName)}"
        RoutineUpdate.Field.MODIFIERS ->
            resText(R.string.session_field_modifiers) to
                "${before.modifiers.ifBlank { resText(R.string.session_field_none) }} → ${after.modifiers.ifBlank { resText(R.string.session_field_none) }}"
        RoutineUpdate.Field.SCHEME ->
            resText(R.string.session_field_sets) to "${SchemeText.clause(before.scheme, before.targetSets)} → ${SchemeText.clause(after.scheme, after.targetSets)}"
    }
}

/**
 * One tickable line of the rite offer: the set rows' own tick box, a label
 * and the figures it would write.
 */
@Composable
private fun ToggleLine(
    on: Boolean,
    label: String,
    figures: String,
    labelWidth: androidx.compose.ui.unit.Dp = 76.dp,
    onToggle: () -> Unit,
) {
    val shape = MaterialTheme.shapes.extraSmall
    Row(
        Modifier
            .fillMaxWidth()
            .padding(bottom = 4.dp)
            .background(
                if (on) {
                    Brush.verticalGradient(listOf(androidx.compose.ui.graphics.lerp(IronvellumColors.Emerald, IronvellumColors.Vault, 0.6f), androidx.compose.ui.graphics.lerp(IronvellumColors.Emerald, IronvellumColors.Vault, 0.8f)))
                } else {
                    Brush.verticalGradient(listOf(IronvellumColors.Wells.top, IronvellumColors.Wells.bottom))
                },
                shape,
            )
            .inkBorder(if (on) IronvellumColors.SystemGreen else IronvellumColors.Rune, shape, 1.dp)
            .toggleable(value = on, role = Role.Checkbox) { onToggle() }
            .heightIn(min = 48.dp)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // The set rows' own tick box: an empty slot read as
        // a label, not something to tick.
        Box(
            Modifier
                .size(22.dp)
                .background(
                    if (on) IronvellumColors.SystemGreen.copy(alpha = 0.18f) else Color.Transparent,
                    MaterialTheme.shapes.extraSmall,
                )
                .inkBorder(
                    if (on) IronvellumColors.SystemGreen else IronvellumColors.Bracket,
                    MaterialTheme.shapes.extraSmall,
                    1.5.dp,
                ),
            contentAlignment = Alignment.Center,
        ) {
            if (on) {
                Text(
                    "✓",
                    style = MaterialTheme.typography.labelMedium,
                    fontFamily = ChakraPetch,
                    color = IronvellumColors.SystemGreen,
                )
            }
        }
        Spacer(Modifier.width(12.dp))
        Text(
            label.uppercase(),
            style = MaterialTheme.typography.labelSmall,
            fontFamily = ChakraPetch,
            letterSpacing = 1.sp,
            color = if (on) IronvellumColors.Ink else IronvellumColors.InkMuted,
            modifier = Modifier.width(labelWidth),
        )
        Text(
            figures,
            style = MaterialTheme.typography.labelMedium,
            fontFamily = ChakraPetch,
            color = if (on) IronvellumColors.Ink else IronvellumColors.InkMuted,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
    }
}

/**
 * One keep-or-once row of the rite offer: the same spacer, tick, label pair
 * and width for every kind of change, so swaps, additions and links read as
 * one list. [canToggle] is false for a link whose added lift is not kept:
 * the row shows, but a tap changes nothing.
 */
@Composable
private fun UpdateToggleLine(
    on: Boolean,
    keepLabel: UiText,
    figures: String,
    canToggle: Boolean = true,
    onToggle: () -> Unit,
) {
    Spacer(Modifier.height(6.dp))
    ToggleLine(
        on = on,
        label = if (on) keepLabel.asString() else stringResource(R.string.session_update_once_toggle),
        figures = figures,
        labelWidth = 104.dp,
    ) { if (canToggle) onToggle() }
}

/**
 * Offers to bring the preset in line with the session just finished, one
 * toggle per changed field so the lifter can take the reps and leave the
 * load. Fields start ticked per [RoutineUpdate.Change.defaultTicks]: a set
 * count lowered by deleted sets is offered unticked; unticked sets never
 * lower it. The session is already completed and paid when this shows;
 * dismissing it keeps the plan.
 */
@Composable
private fun RoutineUpdateDialog(
    offer: Repository.RoutineUpdateOffer,
    shortDay: Boolean,
    weightedOf: (Long) -> Boolean,
    onUpdate: (List<RoutineUpdate.Change>, List<RiteSwap.Swap>, List<RoutineUpdate.Addition>, List<RoutineUpdate.Link>) -> Unit,
    onKeep: () -> Unit,
) {
    var ticked by remember(offer) {
        mutableStateOf(offer.changes.associateWith { it.defaultTicks() })
    }
    // Entry ids of the swaps to keep; none to start with, so a swap is "just this once" until chosen.
    var kept by remember(offer) { mutableStateOf(emptySet<Long>()) }
    // Exercises added and superset links made today: one-offs are common, so both start unticked.
    var addedKept by remember(offer) { mutableStateOf(emptySet<Long>()) }
    var linksKept by remember(offer) { mutableStateOf(emptySet<RoutineUpdate.Link>()) }
    IronvellumDialog(
        onDismissRequest = onKeep,
        title = {
            Column {
                Text(
                    offer.presetName,
                    style = MaterialTheme.typography.titleMedium,
                    color = IronvellumColors.Ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    if (offer.changes.isEmpty()) {
                        if (offer.swaps.isNotEmpty()) {
                            UiText.themed(R.string.session_update_swaps_title, R.string.session_update_swaps_title__t).asString()
                        } else {
                            UiText.themed(R.string.session_update_changes_title, R.string.session_update_changes_title__t).asString()
                        }
                    } else if (shortDay) {
                        stringResource(R.string.session_update_short_day)
                    } else {
                        UiText.themed(R.string.session_update_bring_title, R.string.session_update_bring_title__t).asString()
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = IronvellumColors.InkMuted,
                )
            }
        },
        text = {
            Column {
                offer.changes.forEach { change ->
                    Text(
                        change.before.exerciseName,
                        style = MaterialTheme.typography.bodyMedium,
                        color = IronvellumColors.Ink,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 6.dp, bottom = 4.dp),
                    )
                    change.fields.forEach { field ->
                        val accepted = ticked[change].orEmpty()
                        val on = field in accepted
                        val (label, figures) = fieldLine(change, field, weightedOf(change.before.exerciseId))
                        ToggleLine(on, label, figures) {
                            ticked = ticked + (change to if (on) accepted - field else accepted + field)
                        }
                    }
                }
                offer.swaps.forEach { swap ->
                    val on = swap.entry.id in kept
                    UpdateToggleLine(
                        on = on,
                        keepLabel = UiText.themed(R.string.session_update_keep_toggle, R.string.session_update_keep_toggle__t),
                        figures = swap.line,
                    ) { kept = if (on) kept - swap.entry.id else kept + swap.entry.id }
                }
                offer.additions.forEach { add ->
                    val on = add.entry.exerciseId in addedKept
                    UpdateToggleLine(
                        on = on,
                        keepLabel = UiText.themed(R.string.session_update_add_toggle, R.string.session_update_add_toggle__t),
                        figures = "${add.line} · " + SchemeText.figure(
                            add.entry.scheme, add.entry.targetSets, add.entry.targetReps, add.entry.targetWeightKg,
                            load = { Units.label(it, true, add.entry.exerciseName) }, hold = add.isHold,
                        ),
                    ) { addedKept = if (on) addedKept - add.entry.exerciseId else addedKept + add.entry.exerciseId }
                }
                offer.links.forEach { link ->
                    // A link to an added lift is only a link once that lift is kept.
                    val needs = link.exerciseIds.filter { id -> offer.additions.any { it.entry.exerciseId == id } }
                    val ready = needs.all { it in addedKept }
                    val on = link in linksKept && ready
                    UpdateToggleLine(
                        on = on,
                        keepLabel = UiText.themed(R.string.session_update_link_toggle, R.string.session_update_link_toggle__t),
                        figures = stringResource(
                            if (ready) R.string.session_update_superset_line else R.string.session_update_superset_needs,
                            link.line,
                        ),
                        canToggle = ready,
                    ) { linksKept = if (on) linksKept - link else linksKept + link }
                }
            }
        },
        // Stacked full width on purpose: side by side the two labels wrapped
        // into a ragged pair at 360dp.
        confirmButton = {
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                // Preset order, whatever order the toggles were flipped in.
                val narrowed = offer.changes.mapNotNull { it.only(ticked[it].orEmpty()) }
                val keptSwaps = offer.swaps.filter { it.entry.id in kept }
                val keptAdditions = offer.additions.filter { it.entry.exerciseId in addedKept }
                val keptLinks = offer.links.filter { link ->
                    link in linksKept && link.exerciseIds.all { id ->
                        offer.additions.none { it.entry.exerciseId == id } || id in addedKept
                    }
                }
                IronvellumButton(
                    UiText.themed(R.string.session_update_button, R.string.session_update_button__t).asString(),
                    enabled = narrowed.isNotEmpty() || keptSwaps.isNotEmpty() || keptAdditions.isNotEmpty() || keptLinks.isNotEmpty(),
                    onClick = { onUpdate(narrowed, keptSwaps, keptAdditions, keptLinks) },
                    modifier = Modifier.fillMaxWidth(),
                )
                IronvellumButton(
                    UiText.themed(R.string.session_update_keep_button, R.string.session_update_keep_button__t).asString(),
                    quiet = true,
                    onClick = onKeep,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
    )
}
