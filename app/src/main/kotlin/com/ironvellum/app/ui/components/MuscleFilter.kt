package com.ironvellum.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.ironvellum.app.R
import com.ironvellum.app.data.Words
import com.ironvellum.app.domain.Muscle
import com.ironvellum.app.domain.UiText
import com.ironvellum.app.ui.program.BodyFigures
import com.ironvellum.app.ui.program.LocalBodySex
import com.ironvellum.app.ui.program.ShareLevel
import com.ironvellum.app.ui.program.TappableFigure
import com.ironvellum.app.ui.program.figureWidth
import com.ironvellum.app.ui.program.shareFill
import com.ironvellum.app.ui.theme.DotShape
import com.ironvellum.app.ui.theme.IronvellumColors

/** The chooser's groups, every muscle once in body order; the labels are the existing area and group names. */
internal val MUSCLE_AREAS: List<Pair<Int, List<Muscle>>> = listOf(
    R.string.musclearea_chest to listOf(Muscle.UPPER_CHEST, Muscle.MID_CHEST, Muscle.LOWER_CHEST),
    R.string.musclearea_back to listOf(Muscle.LATS, Muscle.RHOMBOIDS, Muscle.TRAPS, Muscle.LOWER_BACK, Muscle.NECK),
    R.string.musclearea_shoulders to
        listOf(Muscle.FRONT_DELTS, Muscle.SIDE_DELTS, Muscle.REAR_DELTS, Muscle.ROTATOR_CUFF, Muscle.SERRATUS),
    R.string.musclearea_arms to listOf(Muscle.BICEPS, Muscle.BRACHIALIS, Muscle.TRICEPS, Muscle.FOREARMS),
    R.string.musclearea_core to listOf(Muscle.ABS, Muscle.OBLIQUES, Muscle.HIP_FLEXORS),
    R.string.musclegroup_legs to
        listOf(Muscle.QUADS, Muscle.HAMSTRINGS, Muscle.GLUTES, Muscle.ADDUCTORS, Muscle.ABDUCTORS, Muscle.CALVES, Muscle.TIBIALIS),
)

/**
 * The picker's muscle chooser: the body figure to tap and every muscle by name under its area, each one on or off.
 * Changes apply as they are made, so [count] is the picker's live result count and Close is the only exit.
 */
@Composable
internal fun MuscleFilterSheet(
    chosen: Set<Muscle>,
    count: Int,
    onChange: (Set<Muscle>) -> Unit,
    onDismiss: () -> Unit,
) {
    var query by rememberSaveable { mutableStateOf("") }
    val search = query.trim()
    val figure = BodyFigures.of(LocalBodySex.current)
    val toggle = { muscle: Muscle -> onChange(if (muscle in chosen) chosen - muscle else chosen + muscle) }
    val lineFor = { muscle: Muscle ->
        val state = if (muscle in chosen) R.string.picker_muscle_chosen else R.string.picker_muscle_not_chosen
        Words.text(UiText.res(R.string.muscles_selector_line, muscle.label, Words.text(UiText.res(state))))
    }
    InkPickerSheet(
        title = stringResource(R.string.picker_filter_muscles),
        onDismiss = onDismiss,
        query = query,
        onQueryChange = { query = it },
        searchLabel = stringResource(R.string.muscles_selector_search),
        count = count,
        countLabel = { pluralStringResource(R.plurals.picker_exercise_count, it, it) },
    ) {
        // A search is looking for a name, so the figure steps aside for the matching chips.
        if (search.isEmpty()) {
            item(key = "hint") {
                Text(
                    stringResource(R.string.picker_muscles_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = IronvellumColors.InkMuted,
                )
            }
            item(key = "figure") {
                BoxWithConstraints(Modifier.fillMaxWidth().padding(top = 16.dp)) {
                    TappableFigure(
                        figure = figure,
                        height = maxWidth / figureWidth(figure, 1.dp).value,
                        // The coverage figure's main fill, so "chosen" looks the same as it does everywhere else.
                        fill = { muscle -> shareFill(if (muscle in chosen) 1.0 else null) },
                        selected = null,
                        onSelect = { muscle -> if (muscle != null) toggle(muscle) },
                        lineFor = lineFor,
                        modifier = Modifier.testTag("muscle_filter_figure"),
                    )
                }
            }
        }
        MUSCLE_AREAS.forEach { (labelRes, muscles) ->
            val shown = muscles.filter { it.label.contains(search, ignoreCase = true) }
            if (shown.isEmpty()) return@forEach
            item(key = "area_$labelRes") {
                val all = chosen.containsAll(muscles)
                // On the header's baseline: centred, the chip's 48dp target lifted "All" above the area name.
                Row(Modifier.fillMaxWidth()) {
                    SectionHeader(stringResource(labelRes), Modifier.weight(1f).alignByBaseline(), topPadding = 20.dp)
                    // The chip's trailing 8dp gap would stop its fill short of the right margin.
                    Box(Modifier.alignByBaseline().offset(x = 8.dp)) {
                        FilterChip(stringResource(R.string.picker_muscles_all), all) {
                            onChange(if (all) chosen - muscles.toSet() else chosen + muscles)
                        }
                    }
                }
                FlowRow(Modifier.fillMaxWidth()) {
                    shown.forEach { muscle -> FilterChip(muscle.label, muscle in chosen) { toggle(muscle) } }
                }
            }
        }
    }
}

/** Under a row while muscles are chosen: what each does in this movement, dotted in the figure's main and assist fills. */
@Composable
internal fun MuscleRoleLine(roles: List<Pair<Muscle, ShareLevel>>, modifier: Modifier = Modifier) {
    FlowRow(modifier, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        roles.forEach { (muscle, level) ->
            val main = level == ShareLevel.MAIN
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(8.dp).background(shareFill(if (main) 1.0 else 0.5), DotShape))
                Spacer(Modifier.width(5.dp))
                Text(
                    stringResource(if (main) R.string.picker_muscle_role_main else R.string.picker_muscle_role_assist, muscle.label),
                    style = MaterialTheme.typography.bodySmall,
                    color = if (main) IronvellumColors.Ink else IronvellumColors.InkMuted,
                )
            }
        }
    }
}
