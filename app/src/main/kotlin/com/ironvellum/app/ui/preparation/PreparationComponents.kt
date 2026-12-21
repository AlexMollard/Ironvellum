package com.ironvellum.app.ui.preparation

import com.ironvellum.app.domain.Distances

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.ironvellum.app.ui.theme.ChakraPetch
import com.ironvellum.app.ui.theme.IronvellumTracking
import com.ironvellum.app.R
import com.ironvellum.app.domain.*
import com.ironvellum.app.ui.asString
import com.ironvellum.app.ui.components.*
import com.ironvellum.app.ui.program.ExerciseInspection
import com.ironvellum.app.ui.theme.IronvellumColors

@Composable internal fun preparationText(plain: Int, themed: Int, vararg args: Any) = UiText.themed(plain, themed, *args).asString()
@Composable internal fun preparationCount(plain: Int, themed: Int, count: Int, vararg remaining: Any) =
    UiText.themedPlural(plain, themed, count, count, *remaining).asString()
@Composable internal fun kindLabel(kind: PreparationKind): String = preparationText(
    if (kind == PreparationKind.WARMUP) R.string.preparation_warmup else R.string.preparation_cooldown,
    if (kind == PreparationKind.WARMUP) R.string.preparation_warmup__t else R.string.preparation_cooldown__t,
)
/** The kind as it reads inside a sentence ("Begin warm-up"); [kindLabel] is the one that stands alone. */
@Composable internal fun kindWord(kind: PreparationKind): String = preparationText(
    if (kind == PreparationKind.WARMUP) R.string.preparation_warmup_s else R.string.preparation_cooldown_s,
    if (kind == PreparationKind.WARMUP) R.string.preparation_warmup_s__t else R.string.preparation_cooldown_s__t,
)

/** The session header's progress strip: one segment per round, emerald once done or skipped. */
@Composable internal fun PreparationSegments(done: Int, total: Int) {
    Row(Modifier.fillMaxWidth().padding(top = 8.dp).clearAndSetSemantics { }, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        repeat(total) { index ->
            Box(Modifier.weight(1f).height(4.dp).background(if (index < done) IronvellumColors.Emerald else IronvellumColors.Rune))
        }
    }
}

/** The finished page: a clear end, then the result as figures, like the trial's own end screen. */
@Composable internal fun PreparationResult(kind: PreparationKind, progress: PreparationProgress, total: Int, snapshot: PreparationSnapshot, onView: () -> Unit) {
    val done = progress.status == PreparationStatus.DONE
    Column(Modifier.fillMaxWidth().padding(top = 40.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(64.dp).clip(MaterialTheme.shapes.medium).background(if (done) IronvellumColors.Emerald else IronvellumColors.Raised),
            contentAlignment = Alignment.Center) {
            Icon(Icons.Filled.Check, null, tint = if (done) MaterialTheme.colorScheme.onPrimary else IronvellumColors.InkMuted, modifier = Modifier.size(34.dp))
        }
        Text(preparationText(if (done) R.string.preparation_finished else R.string.preparation_skipped,
            if (done) R.string.preparation_finished__t else R.string.preparation_skipped__t, kindLabel(kind)),
            style = MaterialTheme.typography.headlineSmall, color = IronvellumColors.Ink, textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 16.dp).semantics { heading() })
    }
    val minutes = preparationEstimatedMinutes(snapshot)
    val counts = preparationText(R.string.preparation_result_counts, R.string.preparation_result_counts__t,
        progress.completedUnitKeys.size, total, progress.skippedUnitKeys.size)
    InkPanel(Modifier.padding(top = 28.dp).clearAndSetSemantics { contentDescription = counts }, contentPadding = PaddingValues(vertical = 16.dp)) {
        Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
            PreparationFigure(stringResource(R.string.preparation_stat_done), "${progress.completedUnitKeys.size}", "/$total")
            VerticalDivider(color = IronvellumColors.Rune)
            PreparationFigure(stringResource(R.string.preparation_stat_skipped), "${progress.skippedUnitKeys.size}")
            if (minutes != null) {
                VerticalDivider(color = IronvellumColors.Rune)
                PreparationFigure(stringResource(R.string.preparation_stat_minutes), "~$minutes")
            }
        }
    }
    Spacer(Modifier.height(20.dp))
    InkDivider()
    ListRow(snapshot.name, subline = preparationMetadata(snapshot),
        onClickLabel = preparationText(R.string.preparation_preview, R.string.preparation_preview__t), onClick = onView)
    InkDivider()
    PreparationCaption(preparationText(R.string.preparation_no_scoring, R.string.preparation_no_scoring__t))
}

@Composable private fun RowScope.PreparationFigure(label: String, figure: String, unit: String? = null) {
    Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label.uppercase(), style = MaterialTheme.typography.labelSmall, fontFamily = ChakraPetch,
            letterSpacing = IronvellumTracking.InlineLabel, color = IronvellumColors.InkMuted)
        Row(verticalAlignment = Alignment.Bottom) {
            Text(figure, style = MaterialTheme.typography.headlineMedium, fontFamily = ChakraPetch, color = IronvellumColors.Ink)
            if (unit != null) Text(unit, style = MaterialTheme.typography.titleMedium, fontFamily = ChakraPetch, color = IronvellumColors.InkMuted,
                modifier = Modifier.padding(bottom = 3.dp))
        }
    }
}

/** The pushed header, scrollable ink content and thumb-reachable action shared by this flow. */
@Composable internal fun PreparationFrame(
    title: String, onBack: () -> Unit, modifier: Modifier = Modifier, primary: String? = null, onPrimary: () -> Unit = {},
    enabled: Boolean = true, actions: @Composable RowScope.() -> Unit = {},
    dock: (@Composable () -> Unit)? = null, content: @Composable ColumnScope.() -> Unit,
) {
    BackHandler(onBack = onBack)
    Column(modifier.fillMaxSize().imePadding()) {
        Spacer(Modifier.height(8.dp))
        PushedHeader(title, onBack, Modifier.padding(horizontal = 16.dp), titleMaxLines = Int.MAX_VALUE, actions = actions)
        Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
            content()
            Spacer(Modifier.height(24.dp))
        }
        if (dock != null) dock() else if (primary != null) DockedActionBar(primary, onPrimary, primaryEnabled = enabled, reserveLink = false)
    }
}

/** The preparation equivalent of the workout NEXT/check strip, outside the scrolling movement. */
@Composable internal fun PreparationNextDock(next: String, completionDescription: String, enabled: Boolean, onComplete: () -> Unit) {
    Column(Modifier.fillMaxWidth().background(IronvellumColors.Raised)) {
        InkDivider()
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f).padding(end = 12.dp)) {
                Text(stringResource(R.string.session_next_label), style = MaterialTheme.typography.labelSmall,
                    fontFamily = com.ironvellum.app.ui.theme.ChakraPetch, color = IronvellumColors.InkMuted)
                Text(next, style = MaterialTheme.typography.bodyLarge, color = IronvellumColors.Ink)
            }
            Box(Modifier.size(52.dp).clip(MaterialTheme.shapes.medium).background(IronvellumColors.Emerald)
                .clickable(enabled = enabled, role = Role.Button, onClick = onComplete)
                .semantics { contentDescription = completionDescription }, contentAlignment = Alignment.Center) {
                Icon(Icons.Filled.Check, null, tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(26.dp))
            }
        }
    }
}

@Composable internal fun PreparationMenu(content: @Composable (() -> Unit) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { expanded = true }) {
            Icon(Icons.Filled.MoreVert, preparationText(R.string.preparation_actions, R.string.preparation_actions__t), tint = IronvellumColors.Ink)
        }
        DropdownMenu(expanded, { expanded = false }) { content { expanded = false } }
    }
}

@Composable internal fun preparationMetadata(snapshot: PreparationSnapshot): String {
    val count = preparationCount(R.plurals.preparation_exercise_count, R.plurals.preparation_exercise_count__t, snapshot.steps.size)
    val minutes = preparationEstimatedMinutes(snapshot) ?: return count
    return preparationText(R.string.preparation_estimate, R.string.preparation_estimate__t, count, minutes)
}

@Composable internal fun PreparationCaption(text: String, error: Boolean = false) {
    Text(text, style = MaterialTheme.typography.bodySmall, color = if (error) IronvellumColors.DangerRed else IronvellumColors.InkMuted, modifier = Modifier.padding(vertical = 8.dp))
}

@Composable internal fun preparationTarget(step: PreparationStep): String {
    step.legacyTargetLine({ com.ironvellum.app.data.Units.withUnit(it, step.exerciseName) }, { Distances.withUnit(Distances.fromKilometres(it), com.ironvellum.app.data.Units.current) })?.let { return it }
    val target = if (step.measure == PreparationMeasure.REPS) preparationCount(R.plurals.preparation_target_reps, R.plurals.preparation_target_reps__t, step.target)
        else preparationCount(R.plurals.preparation_target_seconds, R.plurals.preparation_target_seconds__t, step.target)
    val repeated = when (step.repeat) {
        PreparationRepeat.ONCE -> target
        PreparationRepeat.SIDES -> preparationText(R.string.preparation_each_side, R.string.preparation_each_side__t, target)
        PreparationRepeat.DIRECTIONS -> preparationText(R.string.preparation_each_direction, R.string.preparation_each_direction__t, target)
    }
    return if (step.rounds == 1) repeated else preparationCount(R.plurals.preparation_target_rounds, R.plurals.preparation_target_rounds__t, step.rounds, repeated)
}

/** [large] is the routine's own page (the runner's overview), where its name is the page heading. */
@Composable internal fun PreparationPreview(snapshot: PreparationSnapshot, exercises: List<Exercise>, large: Boolean = false) {
    var inspecting by remember { mutableStateOf<String?>(null) }
    Text(snapshot.name, style = if (large) MaterialTheme.typography.headlineSmall else MaterialTheme.typography.titleMedium,
        color = IronvellumColors.Ink, modifier = Modifier.padding(top = if (large) 12.dp else 8.dp).semantics { heading() })
    PreparationCaption(preparationMetadata(snapshot))
    snapshot.steps.forEachIndexed { index, step ->
        // Numbered: the order is the routine.
        ListRow(step.exerciseName, subline = preparationTarget(step), onClickLabel = stringResource(R.string.session_info_description, step.exerciseName),
            leading = { Text("${index + 1}", style = MaterialTheme.typography.bodySmall, color = IronvellumColors.InkMuted, modifier = Modifier.width(18.dp)) },
            onClick = { inspecting = step.exerciseName })
        if (step.note.isNotBlank()) PreparationCaption(step.note)
        InkDivider()
    }
    inspecting?.let { name -> ExerciseInspection(exercises, name, "") { inspecting = null } }
}

@Composable internal fun PreparationConfirm(title: String, body: String, confirm: String, onConfirm: () -> Unit, onDismiss: () -> Unit, danger: Boolean = false, dismissText: String? = null) {
    IronvellumDialog(
        onDismissRequest = onDismiss, title = { Text(title) }, text = { Text(body) },
        confirmButton = { IronvellumButton(confirm, onConfirm, danger = danger) },
        dismissButton = { IronvellumButton(dismissText ?: preparationText(R.string.preparation_keep_editing, R.string.preparation_keep_editing__t), onDismiss, quiet = true) },
    )
}
