package com.ironvellum.app.ui.train

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.outlined.Book
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.FitnessCenter
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.ironvellum.app.R
import com.ironvellum.app.data.Units
import com.ironvellum.app.domain.Distances
import com.ironvellum.app.data.Repository
import com.ironvellum.app.data.TrialPrefs
import com.ironvellum.app.data.Words
import com.ironvellum.app.domain.Exercise
import com.ironvellum.app.domain.ExerciseMetric
import com.ironvellum.app.domain.MovementDifficulty
import com.ironvellum.app.domain.SessionClock

import com.ironvellum.app.domain.elapsedSeconds
import com.ironvellum.app.domain.isStrength
import com.ironvellum.app.domain.SessionSet
import com.ironvellum.app.domain.UiText
import com.ironvellum.app.domain.WorkoutSession
import com.ironvellum.app.domain.fmt
import com.ironvellum.app.ui.asString
import com.ironvellum.app.ui.components.InkDivider
import com.ironvellum.app.ui.components.InkPanel
import com.ironvellum.app.ui.components.ListRowHeight
import com.ironvellum.app.ui.components.PushedHeader
import com.ironvellum.app.ui.components.formatBodyValue
import com.ironvellum.app.ui.components.formatDate
import com.ironvellum.app.ui.components.metricTotals
import com.ironvellum.app.ui.ironvellumRepository
import com.ironvellum.app.ui.settings.TwinConvertCard
import com.ironvellum.app.ui.settings.TwinConvertOverlay
import com.ironvellum.app.ui.settings.rememberTwinConvertViewModel
import com.ironvellum.app.ui.theme.IronvellumColors
import java.time.Instant
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.TextStyle
import java.util.Locale
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

data class WorkoutLogUi(
    val history: List<Pair<WorkoutSession, List<SessionSet>>> = emptyList(),
    /** Catalogue by id, so a hold's seconds are never totalled as reps. */
    val exercises: Map<Long, Exercise> = emptyMap(),
)

/**
 * Owns the store the History detail pane's view model lives in. Each workout opened beside the list used to leave
 * its own view model in the screen's store until the screen closed; opening another now clears the last one.
 */
internal class DetailPaneStore : ViewModel(), ViewModelStoreOwner {
    override val viewModelStore = ViewModelStore()
    private var openId: Long? = null

    fun open(sessionId: Long): DetailPaneStore {
        if (openId != null && openId != sessionId) viewModelStore.clear()
        openId = sessionId
        return this
    }

    override fun onCleared() = viewModelStore.clear()
}

/** One workout's detail, in the pane store so only the open one has a view model. */
@Composable
private fun OpenedWorkout(
    sessionId: Long,
    onBack: () -> Unit,
    detailViewModel: @Composable (Long) -> WorkoutDetailViewModel,
    onSaveWorkout: ((Long) -> Unit)?,
) {
    val store: DetailPaneStore = viewModel(key = "workout-detail-pane")
    remember(sessionId) { store.open(sessionId) }
    CompositionLocalProvider(LocalViewModelStoreOwner provides store) {
        WorkoutDetailScreen(sessionId = sessionId, onBack = onBack, viewModel = detailViewModel(sessionId), onSaveWorkout = onSaveWorkout)
    }
}

/** A trial is deleted from its own detail screen, so this only observes the history. */
class WorkoutLogViewModel(repo: Repository) : ViewModel() {
    val ui: StateFlow<WorkoutLogUi> = combine(
        repo.observeHistory(),
        repo.observeExercises(),
    ) { history, exercises -> WorkoutLogUi(history, exercises.associateBy { it.id }) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), WorkoutLogUi())
}

/**
 * The complete training chronicle: every completed trial, grouped by month in one card each,
 * under a single neutral totals line. A row opens the trial; deleting lives in the trial.
 */
@Composable
fun WorkoutLogScreen(
    onOpenWorkout: (sessionId: Long) -> Unit,
    onBack: () -> Unit,
    viewModel: WorkoutLogViewModel =
        viewModel(factory = viewModelFactory { initializer { WorkoutLogViewModel(ironvellumRepository()) } }),
    /** Seam for tests: the detail's view model for a workout; by default the pane store's own. */
    detailViewModel: @Composable (Long) -> WorkoutDetailViewModel = { rememberWorkoutDetailViewModel(it) },
    onSaveWorkout: ((Long) -> Unit)? = null,
) {
    val density = LocalDensity.current
    val expanded = with(density) { LocalWindowInfo.current.containerSize.width.toDp() >= 840.dp }
    var selectedSessionId by rememberSaveable { mutableStateOf<Long?>(null) }
    BackHandler(enabled = selectedSessionId != null) { selectedSessionId = null }

    if (expanded) {
        Row(Modifier.fillMaxSize()) {
            Column(Modifier.weight(1f)) {
                WorkoutLogList(
                    onOpenWorkout = { selectedSessionId = it },
                    onBack = onBack,
                    viewModel = viewModel,
                )
            }
            Column(Modifier.weight(1f)) {
                val sessionId = selectedSessionId
                if (sessionId != null) {
                    OpenedWorkout(sessionId, onBack = { selectedSessionId = null }, detailViewModel, onSaveWorkout)
                } else {
                    Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                        Text(
                            UiText.themed(R.string.workoutlog_detail_placeholder, R.string.workoutlog_detail_placeholder__t).asString(),
                            style = MaterialTheme.typography.bodyMedium,
                            color = IronvellumColors.InkMuted,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.testTag("workoutLogDetailPlaceholder"),
                        )
                    }
                }
            }
        }
    } else if (selectedSessionId != null) {
        OpenedWorkout(selectedSessionId!!, onBack = { selectedSessionId = null }, detailViewModel, onSaveWorkout)
    } else {
        WorkoutLogList(onOpenWorkout = onOpenWorkout, onBack = onBack, viewModel = viewModel)
    }
}

@Composable
private fun WorkoutLogList(
    onOpenWorkout: (sessionId: Long) -> Unit,
    onBack: () -> Unit,
    viewModel: WorkoutLogViewModel,
) {
    val ui by viewModel.ui.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val twinConvert = rememberTwinConvertViewModel()
    val twinGroups by twinConvert.groups.collectAsStateWithLifecycle()
    val trialPrefs = remember { TrialPrefs(context) }
    var cardDone by remember { mutableStateOf(trialPrefs.convertCardDone) }
    var reviewing by remember { mutableStateOf(false) }
    if (reviewing) {
        TwinConvertOverlay(twinConvert, onDismiss = { reviewing = false })
        return
    }

    if (ui.history.isEmpty()) {
        Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
            Spacer(Modifier.height(20.dp))
            PushedHeader(Words.chronicle.c, onBack)
            Column(
                Modifier.weight(1f).fillMaxWidth().padding(horizontal = 24.dp).padding(bottom = 96.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Icon(Icons.Outlined.Book, contentDescription = null, tint = IronvellumColors.InkMuted, modifier = Modifier.size(34.dp))
                Spacer(Modifier.height(12.dp))
                Text(
                    UiText.themed(R.string.workoutlog_empty_title, R.string.workoutlog_empty_title__t).asString(),
                    style = MaterialTheme.typography.titleMedium,
                    color = IronvellumColors.Ink,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    UiText.themed(R.string.workoutlog_empty_body, R.string.workoutlog_empty_body__t).asString(),
                    style = MaterialTheme.typography.bodyMedium,
                    color = IronvellumColors.InkMuted,
                    textAlign = TextAlign.Center,
                )
            }
        }
        return
    }

    // LazyColumn, not a scrolling Column: this screen shows EVERY completed
    // trial, and a month is one item, so a long history stays cheap to compose.
    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        item {
            Spacer(Modifier.height(20.dp))
            PushedHeader(Words.chronicle.c, onBack)
            Text(
                totalsLine(ui.history, ui.exercises),
                style = MaterialTheme.typography.bodySmall,
                color = IronvellumColors.InkMuted,
                modifier = Modifier.padding(start = 2.dp, top = 4.dp),
            )
            if (twinGroups.isNotEmpty() && !cardDone) {
                Spacer(Modifier.height(12.dp))
                TwinConvertCard(
                    sets = twinGroups.sumOf { it.sets },
                    onReview = {
                        trialPrefs.convertCardDone = true
                        cardDone = true
                        twinConvert.reset()
                        reviewing = true
                    },
                    onDismiss = {
                        trialPrefs.convertCardDone = true
                        cardDone = true
                    },
                )
            }
        }

        // Month groups, newest first: observeHistory is already newest-first,
        // so grouping preserves order and a long history stays navigable.
        val zone = ZoneId.systemDefault()
        val byMonth = ui.history.groupBy { (session, _) ->
            val ms = session.completedAtMs ?: session.startedAtMs
            YearMonth.from(Instant.ofEpochMilli(ms).atZone(zone))
        }
        for ((month, entries) in byMonth) {
            item(key = "month-$month") {
                Text(
                    monthLabel(month),
                    style = MaterialTheme.typography.bodySmall,
                    color = IronvellumColors.InkMuted,
                    modifier = Modifier.padding(start = 2.dp, top = 18.dp, bottom = 8.dp),
                )
                InkPanel(Modifier.fillMaxWidth(), contentPadding = PaddingValues(0.dp)) {
                    entries.forEachIndexed { index, (session, sets) ->
                        if (index > 0) InkDivider()
                        LogRow(session, sets, ui.exercises, onClick = { onOpenWorkout(session.id) })
                    }
                }
            }
        }
        item { Spacer(Modifier.height(96.dp)) }
    }
}

/** "October 2026", in the lifter's language. */
internal fun monthLabel(month: YearMonth): String =
    "${month.month.getDisplayName(TextStyle.FULL, Locale.getDefault())} ${month.year}"

/**
 * "42 trials · 610 sets · 4,900 reps" as one neutral line. Only sets a lifter actually conquered
 * count: a trial carries its whole prescription, and the row below, the share card and the XP
 * paid all count what was done. Seconds held, attempts, kilometres and minutes are totalled over
 * sets that share their unit and appear only when the history logged them.
 */
@Composable
private fun totalsLine(
    history: List<Pair<WorkoutSession, List<SessionSet>>>,
    exercises: Map<Long, Exercise>,
): String {
    val doneSets = history.flatMap { it.second }.filter { it.done }
    val strengthSets = doneSets.filter { figureMetric(it, exercises).isStrength }
    val totals = metricTotals(doneSets) { set -> figureMetric(set, exercises) }
    return buildList {
        add(UiText.themedPlural(R.plurals.workoutlog_totals_trials, R.plurals.workoutlog_totals_trials__t, history.size).asString())
        if (strengthSets.isNotEmpty()) add(UiText.plural(R.plurals.common_sets_count, strengthSets.size).asString())
        if (totals.reps > 0) add(UiText.plural(R.plurals.workoutlog_totals_reps, totals.reps, "%,d".fmt(totals.reps)).asString())
        if (totals.heldSeconds > 0) add(UiText.res(R.string.workoutlog_totals_held, "%,d".fmt(totals.heldSeconds)).asString())
        if (totals.km > 0) add(UiText.res(R.string.workoutlog_totals_km, Distances.withUnit(totals.km * 1000.0, Units.current)).asString())
        if (totals.secondsWorked > 0) add(SessionClock.activityDuration(totals.secondsWorked))
        if (totals.attempts > 0) add(UiText.plural(R.plurals.workoutlog_totals_attempts, totals.attempts, "%,d".fmt(totals.attempts)).asString())
        doneSets.mapNotNull { it.grade?.takeIf(String::isNotBlank) }.distinct().takeIf { it.isNotEmpty() }?.let { add(it.joinToString(" · ")) }
    }.joinToString(" · ")
}

/** Exact sealed or overridden duration; null while a trial is unsealed. */
internal fun trialDuration(session: WorkoutSession): UiText? =
    session.elapsedSeconds()?.let { UiText.Raw(SessionClock.activityDuration(it)) }

@Composable
private fun LogRow(session: WorkoutSession, sets: List<SessionSet>, exercises: Map<Long, Exercise>, onClick: () -> Unit) {
    val doneCount = sets.count { it.done }
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .heightIn(min = ListRowHeight)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(Icons.Outlined.FitnessCenter, contentDescription = null, tint = IronvellumColors.InkMuted, modifier = Modifier.size(20.dp))
        Column(Modifier.weight(1f)) {
            Text(
                // A named trial reads as its own entry; the preset label is the fallback identity.
                session.title.ifBlank { session.label },
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                color = IronvellumColors.Ink,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                listOfNotNull(
                    formatDate(session.completedAtMs ?: session.startedAtMs, stringResource(R.string.workoutlog_date_pattern)),
                    trialDuration(session)?.asString(),
                    if (sets.any { it.done && figureMetric(it, exercises).isStrength })
                        UiText.plural(R.plurals.common_sets_count, doneCount).asString()
                    else null,
                    if (sets.none { it.done && figureMetric(it, exercises).isStrength }) activitySummary(sets, exercises) else null,
                    session.strengthScore.takeIf { it > 0 }?.let { UiText.res(R.string.workoutlog_strength_score, "%,d".fmt(it)).asString() },
                ).joinToString(" · "),
                style = MaterialTheme.typography.bodySmall,
                color = IronvellumColors.InkMuted,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        // Annotation glyphs so annotated trials are findable at a glance without opening each one.
        if (session.note.isNotBlank()) {
            Icon(
                Icons.Outlined.Description,
                contentDescription = stringResource(R.string.workoutlog_shared_note_description),
                tint = IronvellumColors.InkMuted,
                modifier = Modifier.size(14.dp),
            )
        }
        if (session.privateNote.isNotBlank()) {
            Icon(
                Icons.Filled.Lock,
                contentDescription = stringResource(R.string.workoutlog_private_note_description),
                tint = IronvellumColors.InkMuted,
                modifier = Modifier.size(14.dp),
            )
        }
        // The one earned figure on the row: XP gained.
        Text(
            UiText.res(R.string.workoutlog_xp_gain, session.xpAwarded).asString(),
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = IronvellumColors.SovereignGold,
            maxLines = 1,
            softWrap = false,
        )
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = IronvellumColors.InkMuted)
    }
}

/** A hold's figure is seconds; the catalogue metric decides, name is the fallback. */
private fun isHoldSet(set: SessionSet, exercises: Map<Long, Exercise>): Boolean =
    MovementDifficulty.isHoldSet(exercises[set.exerciseId]?.metric, set.exerciseName, set.modifiers)

/** Summary for an activity-only history row: never disguises attempts as repetitions. */
@Composable
private fun activitySummary(sets: List<SessionSet>, exercises: Map<Long, Exercise>): String? {
    val rows = sets.filter { it.done }.groupBy { it.exerciseId }
    return rows.mapNotNull { (id, group) ->
        when (exercises[id]?.metric) {
            ExerciseMetric.DISTANCE_TIME -> {
                val distance = group.sumOf { it.distanceM ?: 0.0 }
                val seconds = group.sumOf { it.durationSec ?: 0 }
                val name = group.first().exerciseName.ifBlank { exercises[id]?.name.orEmpty() }
                buildList {
                    if (distance > 0.0) add(Distances.withUnit(distance, Units.current))
                    if (seconds > 0) add(SessionClock.activityDuration(seconds))
                    SessionClock.activityPace(name, distance, seconds, Units.current == com.ironvellum.app.domain.LoadUnit.LB)?.let(::add)
                }.takeIf { it.isNotEmpty() }?.joinToString(" · ")
            }
            ExerciseMetric.DURATION -> group.sumOf { it.durationSec ?: 0 }.takeIf { it > 0 }?.let(SessionClock::activityDuration)
            ExerciseMetric.ATTEMPTS_GRADE -> buildList {
                val attempts = group.sumOf { it.reps }
                if (attempts > 0) add(UiText.plural(R.plurals.workoutdetail_attempts_count, attempts).asString())
                group.mapNotNull { it.grade?.takeIf(String::isNotBlank) }.distinct().takeIf { it.isNotEmpty() }?.let { add(it.joinToString(" · ")) }
            }.takeIf { it.isNotEmpty() }?.joinToString(" · ")
            else -> null
        }
    }.takeIf { it.isNotEmpty() }?.joinToString(" / ")
}

private fun figureMetric(set: SessionSet, exercises: Map<Long, Exercise>): ExerciseMetric =
    if (isHoldSet(set, exercises)) ExerciseMetric.HOLD
    else exercises[set.exerciseId]?.metric ?: ExerciseMetric.REPS
