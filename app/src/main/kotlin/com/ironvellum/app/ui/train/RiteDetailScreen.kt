package com.ironvellum.app.ui.train

import com.ironvellum.app.ui.asString
import com.ironvellum.app.domain.UiText
import com.ironvellum.app.R
import androidx.compose.ui.res.stringResource
import com.ironvellum.app.data.Words
import com.ironvellum.app.ui.components.PushedHeader
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.foundation.layout.BoxWithConstraints
import com.ironvellum.app.ui.program.RiteMuscleMap
import com.ironvellum.app.domain.ProgramRules
import com.ironvellum.app.domain.Progression
import com.ironvellum.app.domain.PlannedPreset
import androidx.compose.runtime.remember
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import com.ironvellum.app.ui.components.InkChip
import com.ironvellum.app.ui.components.InkDivider
import com.ironvellum.app.ui.components.InkPanel
import com.ironvellum.app.ui.components.InkRowPanel
import com.ironvellum.app.ui.components.ListRow
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.heading
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.ironvellum.app.domain.Evidence
import com.ironvellum.app.domain.MovementDifficulty
import com.ironvellum.app.domain.SessionClock
import com.ironvellum.app.data.Units
import com.ironvellum.app.domain.Distances
import com.ironvellum.app.domain.ExerciseMetric
import com.ironvellum.app.domain.LoadUnit
import com.ironvellum.app.domain.PresetEntry
import com.ironvellum.app.ui.dashboard.DeloadWeekTag
import com.ironvellum.app.ui.components.IronvellumButton
import com.ironvellum.app.ui.ironvellumRepository
import com.ironvellum.app.ui.program.ExerciseInspection
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.foundation.clickable
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.ui.semantics.Role
import androidx.compose.material3.Icon
import com.ironvellum.app.ui.components.InkIconButton
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.background
import com.ironvellum.app.ui.program.RiteMusclesSheet
import com.ironvellum.app.ui.program.toPlanned
import com.ironvellum.app.ui.theme.ChakraPetch
import com.ironvellum.app.ui.theme.IronvellumColors
import com.ironvellum.app.ui.theme.IronvellumTracking

/**
 * One rite, whole: every movement, its note, and the way to begin or edit it.
 * The Train list and Today's card both open here, so a rite is always looked
 * at before it is started.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RiteDetailScreen(
    presetId: Long,
    onBack: () -> Unit,
    onEdit: (Long) -> Unit,
    onStartSession: (Long) -> Unit,
    viewModel: PresetsViewModel =
        viewModel(factory = viewModelFactory {
            val appContext = androidx.compose.ui.platform.LocalContext.current.applicationContext
            initializer { PresetsViewModel(ironvellumRepository(), appContext) }
        }),
) {
    val ui by viewModel.ui.collectAsStateWithLifecycle()
    val live by viewModel.live.collectAsStateWithLifecycle()
    val exercises by viewModel.exercises.collectAsStateWithLifecycle()
    val deloadSwitch by viewModel.deloadWeek.collectAsStateWithLifecycle()
    // A deload week is the switch or the cycle's own plan; the repository decides as a start would.
    // What a start now would lighten, by entry id; null at full strength. Rows and Begin's menu both read it.
    val lighter by produceState<Map<Long, PresetEntry>?>(null, presetId, deloadSwitch) { value = viewModel.deloadPreview(presetId) }
    val deloadWeek = lighter != null
    val metrics = remember(exercises) { exercises.associate { it.name to it.metric } }
    var inspected by rememberSaveable { mutableStateOf<Pair<String, String>?>(null) }
    val preset = ui.presets.firstOrNull { it.id == presetId }
    var showMuscles by rememberSaveable { mutableStateOf(false) }

    // Deleted from the editor: there is nothing left to show. Only once it has
    // been seen, since the list is empty until the first emission.
    var seen by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(preset != null) {
        if (preset != null) seen = true else if (seen) onBack()
    }

    Column(Modifier.fillMaxSize()) {
        // The figure takes what the page has left, between its floor and full
        // size, so a short rite fits without scrolling and a long one scrolls
        // as little as it can. Measured content minus the viewport is exactly
        // what the figure must give up, so this settles in one pass.
        var figureHeight by remember { mutableStateOf(FIGURE_MAX) }
        val density = LocalDensity.current
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
            val viewport = maxHeight
            Column(
                Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .onSizeChanged { content ->
                        val target = (figureHeight + viewport - with(density) { content.height.toDp() }).coerceIn(FIGURE_MIN, FIGURE_MAX)
                        if ((target - figureHeight).value.let { it > 1f || it < -1f }) figureHeight = target
                    }
                    .padding(horizontal = 16.dp),
            ) {
                Spacer(Modifier.height(20.dp))
                PushedHeader(
                    preset?.name ?: Words.rite.c,
                    onBack,
                    actions = { if (preset != null) InkChip(stringResource(R.string.ritedetail_edit_button), clickLabel = stringResource(R.string.ritedetail_edit_description, preset.name)) { onEdit(preset.id) } },
                )
                if (preset == null) return@Column
                // "Wed · 6 exercises · ~54 min": the day folded into the plan line, no chip.
                val plan = listOfNotNull(
                    preset.weekdays.takeIf { it.isNotEmpty() }?.let { dayLabel(it).lowercase().replaceFirstChar { c -> c.uppercase() } },
                    // A warm-up exercise is not one of the rite's exercises: it is listed apart, under its own heading.
                    UiText.plural(R.plurals.common_exercises_count, preset.working.size).asString(),
                    SessionClock.planLine(preset.toPlanned().entries, ui.focus, ui.pace.secondsPerSet(preset), com.ironvellum.app.data.TrialPrefs(androidx.compose.ui.platform.LocalContext.current)::restPreferences) { entry -> exercises.firstOrNull { it.name == entry.exerciseName }?.metric }
                        .substringAfterLast(" · ").lowercase(),
                ).joinToString(" · ")
                Text(
                    plan,
                    style = MaterialTheme.typography.bodySmall,
                    color = IronvellumColors.InkMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Evidence.split(preset.note).first.takeIf { it.isNotBlank() }?.let { note ->
                    Text(
                        note,
                        style = MaterialTheme.typography.bodySmall,
                        color = IronvellumColors.InkMuted,
                        modifier = Modifier.padding(top = 8.dp),
                    )
                }
                Spacer(Modifier.height(SECTION_GAP))
                if (preset.warmups.isNotEmpty()) {
                    SectionHeader(stringResource(R.string.ritedetail_warmup_header))
                    EntryRows(preset.warmups, metrics) { inspected = it.exerciseName to it.modifiers }
                    Spacer(Modifier.height(SECTION_GAP))
                }
                if (deloadWeek) DeloadWeekTag(Modifier.padding(bottom = 8.dp))
                SectionHeader(stringResource(R.string.ritedetail_movements_header))
                EntryRows(preset.working, metrics, lighter) { inspected = it.exerciseName to it.modifiers }
                // Where the rite lands, drawn on the page rather than behind a
                // button; each muscle's exact set count is one tap further.
                val sets = remember(preset) {
                    ProgramRules.weeklyVolume(listOf(PlannedPreset(preset.name, "", null, preset.toPlanned().entries)))
                }
                if (sets.values.any { it > 0.0 }) {
                    Spacer(Modifier.height(SECTION_GAP))
                    SectionHeader(
                        stringResource(R.string.ritedetail_lands_header),
                        stringResource(R.string.ritedetail_lands_button),
                        stringResource(R.string.ritedetail_lands_description),
                    ) { showMuscles = true }
                    InkPanel(Modifier.fillMaxWidth()) {
                        RiteMuscleMap(sets, preset.name, Modifier.fillMaxWidth(), figureHeight = figureHeight)
                    }
                }
                Spacer(Modifier.height(SECTION_GAP))
            }
        }
        // Begin is pinned in reach of the thumb, so a long rite never pushes it
        // off screen. A trial of this rite already under way is continued.
        if (preset != null) {
            val resume = live?.takeIf { it.presetId == preset.id }
            Column(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = GROUP_GAP, bottom = SECTION_GAP)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    IronvellumButton(
                        label = if (resume != null) stringResource(R.string.ritedetail_continue_button, preset.name) else stringResource(R.string.ritedetail_begin_button, preset.name),
                        onClick = { if (resume != null) onStartSession(resume.id) else viewModel.begin(preset.id, onStartSession) },
                        modifier = Modifier.weight(1f),
                    )
                    // The other ways to begin wait behind ⋮, so Begin is the one thing the page asks for.
                    if (resume == null) {
                        var moreOpen by remember { mutableStateOf(false) }
                        Box {
                            // Begin's height and cut corners, in the chips' fill: a second button, plainly quieter.
                            InkIconButton(
                                onClick = { moreOpen = true },
                                modifier = Modifier.size(48.dp).clip(MaterialTheme.shapes.medium).background(IronvellumColors.Raised),
                            ) {
                                Icon(Icons.Filled.MoreVert, contentDescription = stringResource(R.string.ritedetail_more_ways), tint = IronvellumColors.Ink)
                            }
                            // A sheet, like the app's other choices: a popup here covered the map and the Begin row.
                            if (moreOpen) ModalBottomSheet(
                                onDismissRequest = { moreOpen = false },
                                sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
                                shape = MaterialTheme.shapes.extraSmall,
                                containerColor = IronvellumColors.VaultHigh,
                                contentColor = IronvellumColors.Ink,
                                dragHandle = null,
                            ) {
                                Column(Modifier.fillMaxWidth().padding(bottom = 16.dp)) {
                                Text(
                                    stringResource(R.string.ritedetail_more_ways).uppercase(),
                                    style = MaterialTheme.typography.labelSmall,
                                    letterSpacing = IronvellumTracking.SectionHeader,
                                    color = IronvellumColors.InkMuted,
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 16.dp).semantics { heading() },
                                )
                                // A deload week already lightens every trial, so inside one the other way is full strength.
                                if (deloadWeek) {
                                    SheetChoice(
                                        leadingIcon = { Icon(Icons.Filled.KeyboardArrowUp, contentDescription = null, tint = IronvellumColors.Emerald) },
                                        text = {
                                            Column {
                                                Text(UiText.themed(R.string.ritedetail_full_strength, R.string.ritedetail_full_strength__t).asString(), color = IronvellumColors.Ink)
                                                Text(
                                                    UiText.themed(R.string.ritedetail_full_strength_caption, R.string.ritedetail_full_strength_caption__t).asString(),
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = IronvellumColors.InkMuted,
                                                )
                                            }
                                        },
                                        onClick = {
                                            moreOpen = false
                                            viewModel.begin(preset.id, onStartSession, fullStrength = true)
                                        },
                                    )
                                } else {
                                    SheetChoice(
                                        leadingIcon = { Icon(Icons.Filled.KeyboardArrowDown, contentDescription = null, tint = IronvellumColors.Lighter) },
                                        text = {
                                            Column {
                                                Text(UiText.themed(R.string.manual_deload_workout, R.string.manual_deload_workout__t).asString(), color = IronvellumColors.Ink)
                                                Text(
                                                    UiText.themed(R.string.ritedetail_lighter_caption, R.string.ritedetail_lighter_caption__t, Progression.DELOAD_PERCENT).asString(),
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = IronvellumColors.InkMuted,
                                                )
                                            }
                                        },
                                        onClick = {
                                            moreOpen = false
                                            viewModel.begin(preset.id, onStartSession, deload = true)
                                        },
                                    )
                                }
                                SheetChoice(
                                    leadingIcon = { Icon(Icons.Outlined.Edit, contentDescription = null, tint = IronvellumColors.InkMuted) },
                                    text = { Text(stringResource(R.string.ritedetail_edit_first), color = IronvellumColors.Ink) },
                                    onClick = {
                                        moreOpen = false
                                        onEdit(preset.id)
                                    },
                                )
                                IronvellumButton(
                                    label = stringResource(R.string.common_cancel),
                                    onClick = { moreOpen = false },
                                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                                    quiet = true,
                                )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    inspected?.let { (name, modifiers) -> ExerciseInspection(exercises, name, modifiers) { inspected = null } }
    if (showMuscles && preset != null) {
        RiteMusclesSheet(title = preset.name, entries = preset.toPlanned().entries, onDismiss = { showMuscles = false })
    }
}

/** One full-width choice in a sheet: icon, then its text, 64dp tall so a gloved thumb finds it. */
@Composable
private fun SheetChoice(leadingIcon: @Composable () -> Unit, text: @Composable () -> Unit, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        leadingIcon()
        Box(Modifier.weight(1f)) { text() }
    }
}

/** One panel of a rite's entries, each with its figure and the scheme and modifiers under it. */
@Composable
internal fun EntryRows(
    entries: List<PresetEntry>,
    metrics: Map<String, ExerciseMetric>,
    /** In a deload week, what a start now makes of each entry, by id: those rows show this week's lighter figure. */
    lighter: Map<Long, PresetEntry>? = null,
    onOpen: (PresetEntry) -> Unit,
) {
    InkRowPanel(Modifier.fillMaxWidth()) {
        entries.forEachIndexed { index, entry ->
            if (index > 0) InkDivider()
            val week = lighter?.get(entry.id)?.let { entry.copy(targetSets = it.targetSets, targetReps = it.targetReps, targetWeightKg = it.targetWeightKg) } ?: entry
            val figure = riteEntryFigure(week, metrics[entry.exerciseName])
            val changed = figure != riteEntryFigure(entry, metrics[entry.exerciseName])
            ListRow(
                entry.exerciseName,
                value = figure,
                valueColor = if (changed) IronvellumColors.Lighter else IronvellumColors.InkMuted,
                wrapValue = true,
                onClickLabel = stringResource(R.string.session_info_description, entry.exerciseName),
                onClick = { onOpen(entry) },
                subline = listOfNotNull(
                    com.ironvellum.app.domain.SchemeText.summary(week.scheme, week.targetSets),
                    entry.modifiers.takeIf { it.isNotBlank() }?.split(",")?.joinToString(" · ") { it.trim() },
                ).joinToString(" · ").ifEmpty { null },
            )
        }
    }
}

internal fun riteEntryFigure(entry: PresetEntry, metric: ExerciseMetric?, unit: LoadUnit = Units.current): String =
    if (metric == ExerciseMetric.DISTANCE_TIME) {
        "${entry.targetSets} × ${entry.targetWeightKg?.let { Distances.withUnit(Distances.fromKilometres(it), unit) } ?: "—"}"
    } else {
        com.ironvellum.app.domain.SchemeText.figure(
            entry.scheme, entry.targetSets, entry.targetReps, entry.targetWeightKg, { formatKg(it, entry.exerciseName) },
            hold = MovementDifficulty.isHoldByName(entry.exerciseName),
        )
    }

/** A section's label, with the one action that belongs to it, if any, as an InkChip on the right. */
@Composable
private fun SectionHeader(label: String, action: String? = null, actionLabel: String? = null, onAction: () -> Unit = {}) {
    Row(Modifier.fillMaxWidth().heightIn(min = 44.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(
            label,
            style = MaterialTheme.typography.labelSmall,
            fontFamily = ChakraPetch,
            color = IronvellumColors.InkMuted,
            letterSpacing = IronvellumTracking.SectionHeader,
            modifier = Modifier.weight(1f).semantics { heading() },
        )
        if (action != null) InkChip(action, clickLabel = actionLabel, onClick = onAction)
    }
}

/** The rite's figure: full size when the page has the room, never below the floor at which muscles stay legible. */
private val FIGURE_MAX = 220.dp
private val FIGURE_MIN = 140.dp

