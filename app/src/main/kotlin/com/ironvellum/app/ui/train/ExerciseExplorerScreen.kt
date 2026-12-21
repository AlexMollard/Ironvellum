package com.ironvellum.app.ui.train

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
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
import com.ironvellum.app.domain.BodyShare
import com.ironvellum.app.domain.Exercise
import com.ironvellum.app.domain.ExerciseHistory
import com.ironvellum.app.domain.ExerciseMetric
import com.ironvellum.app.domain.ExerciseSetEntry
import com.ironvellum.app.domain.Loads
import com.ironvellum.app.domain.SetRecords
import com.ironvellum.app.domain.Skills
import com.ironvellum.app.domain.UiText
import com.ironvellum.app.domain.fmt
import com.ironvellum.app.ui.asString
import com.ironvellum.app.ui.components.ExercisePickerPanel
import com.ironvellum.app.ui.components.InkChip
import com.ironvellum.app.ui.components.InkDivider
import com.ironvellum.app.ui.components.InkPanel
import com.ironvellum.app.ui.components.InkRowPanel
import com.ironvellum.app.ui.components.ListRow
import com.ironvellum.app.ui.components.PushedHeader
import com.ironvellum.app.ui.components.TrendChart
import com.ironvellum.app.ui.components.formatDate
import com.ironvellum.app.ui.ironvellumRepository
import com.ironvellum.app.ui.theme.ChakraPetch
import com.ironvellum.app.ui.theme.IronvellumColors
import com.ironvellum.app.ui.theme.IronvellumTracking
import java.util.Locale
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn

data class ExplorerUi(
    val exercises: List<Exercise> = emptyList(),
    val selected: Exercise? = null,
    val history: ExerciseHistory? = null,
    // Best-ever performance per set position (0-based setIndex) of the selected movement in the shown variation.
    val setRecords: Map<Int, SetRecords.Record> = emptyMap(),
)

@OptIn(ExperimentalCoroutinesApi::class)
class ExerciseExplorerViewModel(private val repo: Repository) : ViewModel() {

    // Bodyweight history comes from the same stat feed the session screen uses; no second path.
    private val statsFlow = repo.observeStats()

    private val selected = MutableStateFlow<Exercise?>(null)

    /** The variation the lifter picked for [selected]; null is the default (the plain movement). */
    private val variation = MutableStateFlow<String?>(null)

    val ui: StateFlow<ExplorerUi> = combine(
        repo.observeExercises(),
        selected,
        combine(selected, variation, ::Pair).flatMapLatest { (ex, picked) ->
            if (ex == null) flowOf(null) else repo.observeExerciseHistory(ex.id, picked)
        },
        repo.observeHistory(),
        combine(statsFlow, repo.observeSex(), ::Pair),
    ) { exercises, sel, history, allHistory, (stats, sex) ->
        val records = if (sel == null || history == null) {
            emptyMap()
        } else {
            SetRecords.recordsOf(sel.name, allHistory, SetRecords.bodyweightLookup(stats), sex) { sel }
                .values
                .filter { it.exerciseName.equals(sel.name, ignoreCase = true) && it.variation == history.variation }
                .associateBy { it.setIndex }
        }
        ExplorerUi(exercises, sel, history, records)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ExplorerUi())

    /** Opens [exercise]'s page, on [variationKey] ([Variation.key]; "" the plain lift) or, when null, on the default one. */
    fun pick(exercise: Exercise, variationKey: String? = null) {
        selected.value = exercise
        variation.value = variationKey
    }

    /** Shows the movement's history in [key] ([Variation.key]); "" is the plain movement. */
    fun showVariation(key: String) {
        variation.value = key
    }

    /** Back to the list, so the lifter can choose another movement. */
    fun clear() {
        selected.value = null
    }
}

@Composable
fun ExerciseExplorerScreen(
    onBack: () -> Unit,
    initialName: String? = null,
    initialVariation: String? = null,
    onOpenChronicle: () -> Unit = {},
    viewModel: ExerciseExplorerViewModel =
        viewModel(factory = viewModelFactory { initializer { ExerciseExplorerViewModel(ironvellumRepository()) } }),
) {
    val ui by viewModel.ui.collectAsStateWithLifecycle()
    // Opened on a lift from the Ledger's peaks: select it once the list is in.
    var picked by rememberSaveable { mutableStateOf(initialName == null) }
    androidx.compose.runtime.LaunchedEffect(ui.exercises) {
        if (picked || ui.exercises.isEmpty()) return@LaunchedEffect
        ui.exercises.firstOrNull { it.name.equals(initialName, ignoreCase = true) }?.let { viewModel.pick(it, initialVariation) }
        picked = true
    }

    val selectedExercise = ui.selected
    Column(
        Modifier
            .fillMaxSize()
            // The list scrolls itself and must fill what is left of the screen;
            // inside a scrolling column it could only take a fixed height.
            .then(if (selectedExercise != null) Modifier.verticalScroll(rememberScrollState()) else Modifier)
            .padding(horizontal = 16.dp),
    ) {
        Spacer(Modifier.height(20.dp))

        if (selectedExercise == null) {
            PushedHeader(stringResource(R.string.explorer_title), onBack)
            Spacer(Modifier.height(12.dp))
            // The screen's own header names it and BACK leaves it, so this is
            // the bare list. No panel around it: its rows are already cards.
            ExercisePickerPanel(
                exercises = ui.exercises,
                onPick = viewModel::pick,
                modifier = Modifier.weight(1f),
            )
        } else {
            // The movement names the screen; Switch returns to the list.
            PushedHeader(selectedExercise.name, onBack) {
                InkChip(stringResource(R.string.explorer_switch_button), onClick = viewModel::clear)
            }
            val skill = Skills.forName(selectedExercise.name)
            Text(
                listOfNotNull(
                    selectedExercise.muscleGroup.displayName,
                    stringResource(if (selectedExercise.isWeighted) R.string.explorer_weighted else R.string.explorer_bodyweight),
                    if (selectedExercise.custom) Words.yours.s else null,
                    skill?.let {
                        UiText.themed(R.string.explorer_skill_tier, R.string.explorer_skill_tier__t, Skills.tierLabel(it.tier)).asString()
                    },
                ).joinToString(" · "),
                style = MaterialTheme.typography.bodySmall,
                color = IronvellumColors.InkMuted,
            )
            Spacer(Modifier.height(14.dp))

            val history = ui.history
            if (history == null || history.isEmpty) {
                Text(
                    UiText.themed(R.string.explorer_empty, R.string.explorer_empty__t).asString(),
                    style = MaterialTheme.typography.bodyMedium,
                    color = IronvellumColors.InkMuted,
                )
            } else {
                val assisted = BodyShare.isAssisted(history.exercise.name)
                if (history.variations.size > 1) {
                    VariationChips(history.variations, history.variation, viewModel::showVariation)
                    Spacer(Modifier.height(6.dp))
                }
                PeakCard(history, assisted)
                Spacer(Modifier.height(10.dp))
                ScoreChart(history)
                if (ui.setRecords.isNotEmpty()) {
                    Spacer(Modifier.height(10.dp))
                    SetRecordPanel(ui.setRecords, history.exercise.metric == ExerciseMetric.HOLD, assisted, history.exercise.name)
                }
                Spacer(Modifier.height(14.dp))
                Text(stringResource(R.string.explorer_recent_title), style = MaterialTheme.typography.titleMedium, color = IronvellumColors.Ink)
                Spacer(Modifier.height(8.dp))
                RecentSets(history, assisted, onOpenChronicle)
            }
        }
        Spacer(Modifier.height(if (selectedExercise == null) 8.dp else 96.dp))
    }
}

/** One set as the lifter reads it: "100 kg × 5", "BW × 12", or for a hold "45 s · 20 kg". */
internal fun setText(reps: Int, weightKg: Double?, hold: Boolean, assisted: Boolean, exerciseName: String? = null): String =
    if (hold) {
        holdSet(reps, weightKg?.let { Units.withUnit(it, exerciseName) })
    } else {
        (if (assisted) weightKg?.let { Units.withUnit(it, exerciseName) } ?: Words.text(UiText.res(R.string.assistance_unknown))
        else Units.label(weightKg, exerciseName = exerciseName)) + " × $reps"
    }

private fun holdSet(seconds: Int, load: String?): String = Words.text(
    if (load == null) UiText.res(R.string.explorer_set_hold, seconds) else UiText.res(R.string.explorer_set_hold_loaded, seconds, load),
)

/** The short form for a line of sets: "100 × 5", "BW × 12", "45 s · 20". */
internal fun compactSet(reps: Int, weightKg: Double?, hold: Boolean, assisted: Boolean, exerciseName: String? = null): String {
    fun figure(kg: Double): String {
        val unit = exerciseName?.let { Units.forExercise(it) } ?: Units.current
        return if (unit == Units.current) Units.format(kg, exerciseName) else Loads.withUnit(kg, unit, Units.current)
    }
    return if (hold) holdSet(reps, weightKg?.let(::figure))
    else (if (assisted) weightKg?.let(::figure) ?: Words.text(UiText.res(R.string.assistance_unknown))
    else weightKg?.takeIf { it > 0.0 }?.let(::figure) ?: Loads.bodyweight()) + " × $reps"
}

/**
 * Trials per week over the span from the first trial to [nowMs], never shorter than a
 * week. Null below two trials: one trial has no rate, only a date.
 */
internal fun trialsPerWeek(trials: Int, firstMs: Long?, nowMs: Long): Double? {
    if (trials < 2 || firstMs == null) return null
    val weeks = ((nowMs - firstMs) / WEEK_MS.toDouble()).coerceAtLeast(1.0)
    return trials / weeks
}

private const val WEEK_MS = 7L * 24 * 60 * 60 * 1000

/**
 * Which variation of the movement the page is about, when it was logged in more than one: "Standard", "deficit".
 * Everything below follows the picked one alone, so an assisted set never reads as the pull-up's peak.
 */
@Composable
private fun VariationChips(variations: List<String>, shown: String, onPick: (String) -> Unit) {
    Row(Modifier.horizontalScroll(rememberScrollState()), verticalAlignment = Alignment.CenterVertically) {
        variations.forEach { key ->
            val label = if (key.isEmpty()) stringResource(R.string.common_variation_standard) else key.replace(",", ", ")
            InkChip(
                label = label,
                clickLabel = stringResource(R.string.explorer_variation_show, label),
                description = if (key == shown) stringResource(R.string.explorer_variation_shown, label) else null,
                selected = key == shown,
                onClick = { onPick(key) },
            )
        }
    }
}

/** One gold hero (the peak) over one card of 52dp stat rows. */
@Composable
private fun PeakCard(history: ExerciseHistory, assisted: Boolean) {
    val hold = history.exercise.metric == ExerciseMetric.HOLD
    val peak = history.peak
    val frequency = remember(history) { trialsPerWeek(history.sessions, history.firstLoggedAtMs, System.currentTimeMillis()) }
    InkRowPanel(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 8.dp)) {
            Text(
                if (history.variation.isEmpty()) {
                    Words.peak.u
                } else {
                    UiText.themed(R.string.explorer_peak_variation, R.string.explorer_peak_variation__t, history.variation.replace(",", ", ").uppercase()).asString()
                },
                style = MaterialTheme.typography.labelSmall,
                fontFamily = ChakraPetch,
                color = IronvellumColors.InkMuted,
                letterSpacing = IronvellumTracking.InlineLabel,
            )
            Spacer(Modifier.height(4.dp))
            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    // Gold is for an earned peak; with nothing scored there is no peak to name.
                    peak?.let { setText(it.reps, it.weightKg, hold, assisted, history.exercise.name) } ?: "—",
                    style = MaterialTheme.typography.headlineLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = if (peak != null) IronvellumColors.SovereignGold else IronvellumColors.InkMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (peak != null) {
                    Text(
                        if (history.peakIsE1rm) stringResource(R.string.explorer_peak_e1rm, Units.fixed(peak.e1rmKg ?: 0.0, 1, history.exercise.name)) else stringResource(R.string.explorer_peak_score, formatScore(peak.score)),
                        style = MaterialTheme.typography.bodySmall,
                        color = IronvellumColors.InkMuted,
                        maxLines = 1,
                        modifier = Modifier.padding(start = 8.dp, bottom = 5.dp),
                    )
                }
            }
        }
        val heavyKg = history.heaviestWeightKg
        // Only when it is a different set from the peak; otherwise it repeats the hero.
        if (heavyKg != null && history.completedSets > 0 &&
            (peak == null || heavyKg != peak.weightKg || history.heaviestReps != peak.reps)
        ) {
            InkDivider()
            ListRow(stringResource(if (assisted) R.string.explorer_effective_load_label else R.string.explorer_heaviest_label), value = setText(history.heaviestReps, heavyKg, hold, assisted, history.exercise.name))
        }
        if (hold) {
            InkDivider()
            ListRow(stringResource(R.string.explorer_time_held_label), value = stringResource(R.string.explorer_seconds_value, "%,d".fmt(history.totalReps)))
        } else {
            history.totalVolumeKg?.let { volume ->
                InkDivider()
                ListRow(stringResource(R.string.explorer_volume_label), subline = stringResource(R.string.explorer_volume_all_time), value = Units.volume(volume, history.exercise.name))
            }
        }
        frequency?.let {
            InkDivider()
            ListRow(stringResource(R.string.explorer_frequency_label), value = stringResource(R.string.explorer_frequency_value, "%.1f".fmt(it)))
        }
        InkDivider()
        ListRow(Words.trial.cpl, value = history.sessions.toString())
    }
}

private fun formatScore(v: Double): String =
    if (v >= 100.0) v.toInt().toString() else "%.1f".fmt(v)

/** One flat line of best-set score per trial; gold only on the peak point, which the chart draws. */
@Composable
private fun ScoreChart(history: ExerciseHistory) {
    val points = history.series.filter { it.peakValue > 0.0 }
    val values = points.map { it.peakValue }
    val e1rm = history.peakIsE1rm
    val context = LocalContext.current
    val dayMonth = stringResource(R.string.explorer_date_day_month)
    InkPanel(Modifier.fillMaxWidth()) {
        Text(
            UiText.themed(R.string.explorer_chart_title, R.string.explorer_chart_title__t).asString(),
            style = MaterialTheme.typography.titleSmall,
            color = IronvellumColors.Ink,
        )
        Text(
            when {
                values.size < 2 -> stringResource(if (e1rm) R.string.explorer_chart_e1rm else R.string.explorer_chart_best_score)
                e1rm -> UiText.themedPlural(R.plurals.explorer_chart_e1rm_count, R.plurals.explorer_chart_e1rm_count__t, values.size).asString()
                else -> UiText.themedPlural(R.plurals.explorer_chart_score_count, R.plurals.explorer_chart_score_count__t, values.size).asString()
            },
            style = MaterialTheme.typography.bodySmall,
            color = IronvellumColors.InkMuted,
        )
        if (values.size < 2) {
            Spacer(Modifier.height(8.dp))
            Text(
                UiText.themed(R.string.explorer_chart_one, R.string.explorer_chart_one__t).asString(),
                style = MaterialTheme.typography.bodySmall,
                color = IronvellumColors.InkMuted,
            )
        } else {
            // Scores sit in a narrow band, so this one scales to its own span.
            TrendChart(
                values,
                fromZero = false,
                modifier = Modifier.fillMaxWidth().height(110.dp).padding(top = 8.dp),
                startLabel = formatDate(points.first().atMs, dayMonth),
                endLabel = formatDate(points.last().atMs, dayMonth),
                valueText = { if (e1rm) Units.fixed(it, 1, history.exercise.name) else UiText.res(R.string.explorer_chart_score_value, "%.1f".fmt(it)).asString(context) },
                dateText = { formatDate(points[it].atMs, dayMonth) },
                atMs = points.map { it.atMs },
                smooth = false,
            )
        }
    }
}

/** A folded row: the standing best for each set position of the movement, opened on tap. */
@Composable
private fun SetRecordPanel(records: Map<Int, SetRecords.Record>, isHold: Boolean, assisted: Boolean, exerciseName: String) {
    var open by rememberSaveable { mutableStateOf(false) }
    val dayMonthYear = stringResource(R.string.explorer_date_day_month_year)
    InkRowPanel(Modifier.fillMaxWidth()) {
        ListRow(
            UiText.themed(R.string.explorer_setrecords_title, R.string.explorer_setrecords_title__t).asString(),
            subline = stringResource(if (isHold) R.string.explorer_setrecords_hold else R.string.explorer_setrecords_weight),
            onClick = { open = !open },
        )
        if (open) {
            records.keys.sorted().forEach { setIndex ->
                val record = records[setIndex] ?: return@forEach
                InkDivider()
                ListRow(
                    stringResource(R.string.explorer_setrecords_row, setIndex + 1),
                    subline = formatDate(record.achievedAtMs, dayMonthYear),
                    value = setText(record.reps, record.weightKg, isHold, assisted, exerciseName),
                )
            }
        }
    }
}

/** The latest few days of sets in one card, then the way into the whole Chronicle. */
@Composable
private fun RecentSets(history: ExerciseHistory, assisted: Boolean, onOpenChronicle: () -> Unit) {
    val hold = history.exercise.metric == ExerciseMetric.HOLD
    val weekdayDayMonth = stringResource(R.string.explorer_date_weekday_day_month)
    val days = history.entries
        .filter { it.done }
        .sortedWith(compareByDescending<ExerciseSetEntry> { it.atMs }.thenBy { it.setIndex })
        .groupBy { formatDate(it.atMs, weekdayDayMonth) }
        .entries.take(RECENT_DAYS)
    InkRowPanel(Modifier.fillMaxWidth()) {
        days.forEach { (day, sets) ->
            Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
                Text(day, style = MaterialTheme.typography.bodySmall, color = IronvellumColors.InkMuted)
                Text(
                    sets.joinToString(" · ") { compactSet(it.reps, it.weightKg, hold, assisted, history.exercise.name) },
                    style = MaterialTheme.typography.bodyMedium,
                    color = IronvellumColors.Ink,
                )
            }
        }
        InkDivider()
        ListRow(UiText.themed(R.string.explorer_full_history, R.string.explorer_full_history__t).asString(), onClick = onOpenChronicle)
    }
}

/** Recent training days; the Chronicle holds the rest. */
private const val RECENT_DAYS = 3
