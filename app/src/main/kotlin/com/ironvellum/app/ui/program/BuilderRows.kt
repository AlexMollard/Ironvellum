package com.ironvellum.app.ui.program

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.ironvellum.app.R
import com.ironvellum.app.domain.MuscleArea
import com.ironvellum.app.ui.components.InkDivider
import com.ironvellum.app.ui.components.IronvellumButton
import com.ironvellum.app.ui.components.IronvellumDialog
import com.ironvellum.app.ui.components.ListRow
import com.ironvellum.app.ui.theme.IronvellumColors

/*
 * The builders' answers as settings rows: a label, the current choice at the right, and a sheet of choices behind
 * a tap. They replace the segmented tab rows and button grids, so every builder page is one column of rows with
 * the same height, margins and dividers as Settings.
 */

/**
 * One single-choice answer. The sheet lists every option as a radio row with its [caption] (blank for none), an
 * optional [note] above them, and closes on a pick.
 */
@Composable
internal fun <T> PickListRow(
    label: String,
    options: List<Pair<T, String>>,
    selected: T,
    onPick: (T) -> Unit,
    caption: (T) -> String = { "" },
    note: String? = null,
) {
    var open by rememberSaveable { mutableStateOf(false) }
    ListRow(
        label = label,
        value = options.firstOrNull { it.first == selected }?.second,
        onClickLabel = label,
        onClick = { open = true },
    )
    if (!open) return
    IronvellumDialog(
        onDismissRequest = { open = false },
        title = { Text(label) },
        // The sheet scrolls its own text; a second scroll here would be measured unbounded.
        text = {
            Column(Modifier.fillMaxWidth()) {
                if (note != null) {
                    Text(note, style = MaterialTheme.typography.bodySmall, color = IronvellumColors.InkMuted, modifier = Modifier.padding(bottom = 8.dp))
                }
                Column(Modifier.selectableGroup()) {
                    options.forEach { (value, text) ->
                        ChoiceRow(
                            title = text,
                            caption = caption(value),
                            selected = value == selected,
                            onSelect = {
                                onPick(value)
                                open = false
                            },
                        )
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = { IronvellumButton(label = stringResource(R.string.common_cancel), onClick = { open = false }, quiet = true) },
    )
}

/** The priority muscles: up to three, ticked in a sheet of checkbox rows. A fourth tick is refused, as before. */
@Composable
internal fun PrioritiesRow(priorities: Set<MuscleArea>, onToggle: (MuscleArea) -> Unit, caption: String) {
    var open by rememberSaveable { mutableStateOf(false) }
    val label = stringResource(R.string.builder_priorities_row)
    ListRow(
        label = label,
        value = if (priorities.isEmpty()) {
            stringResource(R.string.builder_priorities_none)
        } else {
            MuscleArea.entries.filter { it in priorities }.joinToString(", ") { it.label }
        },
        onClickLabel = label,
        onClick = { open = true },
    )
    if (!open) return
    IronvellumDialog(
        onDismissRequest = { open = false },
        title = { Text(stringResource(R.string.builder_priorities_label)) },
        text = {
            Column(Modifier.fillMaxWidth()) {
                Text(caption, style = MaterialTheme.typography.bodySmall, color = IronvellumColors.InkMuted, modifier = Modifier.padding(bottom = 8.dp))
                MuscleArea.entries.forEachIndexed { index, area ->
                    if (index > 0) InkDivider()
                    val on = area in priorities
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .toggleable(value = on, role = Role.Checkbox, onValueChange = { onToggle(area) }),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Checkbox(checked = on, onCheckedChange = null)
                        Text(area.label, style = MaterialTheme.typography.bodyMedium, color = IronvellumColors.Ink)
                    }
                }
            }
        },
        confirmButton = { IronvellumButton(label = stringResource(R.string.common_done), onClick = { open = false }) },
    )
}
