package com.ironvellum.app.ui.preparation

import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.Alignment
import androidx.compose.foundation.clickable
import androidx.compose.ui.semantics.Role
import com.ironvellum.app.ui.theme.IronvellumColors
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.ironvellum.app.R
import com.ironvellum.app.domain.*
import com.ironvellum.app.ui.components.*
import com.ironvellum.app.ui.ironvellumRepository

@Composable
fun PreparationLibraryScreen(
    initialKind: PreparationKind, onEdit: (Long?, PreparationKind) -> Unit, onBack: () -> Unit,
    onCopyStarter: (Int, PreparationKind) -> Unit = { _, kind -> onEdit(null, kind) },
) {
    var kindName by rememberSaveable { mutableStateOf(initialKind.name) }
    val kind = PreparationKind.valueOf(kindName)
    val vm: PreparationLibraryViewModel = viewModel(key = "preparation_library_$kind", factory = viewModelFactory { initializer { PreparationLibraryViewModel(ironvellumRepository(), kind) } })
    PreparationLibraryContent(kind, vm, onEdit, onCopyStarter, { kindName = it.name }, onBack)
}

@Composable internal fun PreparationLibraryContent(
    kind: PreparationKind, vm: PreparationLibraryViewModel, onEdit: (Long?, PreparationKind) -> Unit,
    onCopyStarter: (Int, PreparationKind) -> Unit, onKind: (PreparationKind) -> Unit, onBack: () -> Unit,
) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    var preview by rememberSaveable(kind) { mutableStateOf<Long?>(null) }
    PreparationFrame(
        preparationText(R.string.preparation_library, R.string.preparation_library__t), onBack,
        primary = stringResource(if (kind == PreparationKind.WARMUP) R.string.preparation_new_warmup else R.string.preparation_new_cooldown),
        onPrimary = { onEdit(null, kind) }, enabled = ui.loaded,
    ) {
        InkTabs(
            listOf(preparationText(R.string.preparation_warmups, R.string.preparation_warmups__t), preparationText(R.string.preparation_cooldowns, R.string.preparation_cooldowns__t)),
            PreparationKind.entries.indexOf(kind), { onKind(PreparationKind.entries[it]) },
        )
        if (ui.failed) PreparationCaption(preparationText(R.string.preparation_error, R.string.preparation_error__t), error = true)
        SectionHeader(stringResource(if (kind == PreparationKind.WARMUP) R.string.preparation_yours_warmup else R.string.preparation_yours_cooldown))
        if (ui.loaded && ui.routines.isEmpty()) PreparationCaption(preparationText(R.string.preparation_empty, R.string.preparation_empty__t))
        // One grouped panel of rows, the way Train lists a cycle: a row opens the editor, ⋮ holds the rest.
        if (ui.routines.isNotEmpty()) InkRowPanel {
            ui.routines.forEachIndexed { index, routine ->
                val used = ui.presets.filter { it.preparation[kind]?.routineId == routine.id }.map { it.name }
                val snapshot = PreparationSnapshot(kind, routine.name, routine.steps, routine.id)
                if (index > 0) InkDivider()
                Row(Modifier.fillMaxWidth().heightIn(min = ListRowHeight)
                    .clickable(role = Role.Button, onClickLabel = preparationText(R.string.preparation_edit, R.string.preparation_edit__t)) { onEdit(routine.id, kind) }
                    .padding(start = 16.dp, top = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(routine.name, style = MaterialTheme.typography.bodyLarge, color = IronvellumColors.Ink)
                        Text((listOf(preparationMetadata(snapshot)) + used).joinToString(" · "), style = MaterialTheme.typography.bodySmall, color = IronvellumColors.InkMuted)
                    }
                    PreparationMenu { close ->
                        DropdownMenuItem(text = { Text(preparationText(R.string.preparation_preview, R.string.preparation_preview__t)) },
                            onClick = { close(); preview = if (preview == routine.id) null else routine.id })
                        DropdownMenuItem(text = { Text(preparationText(R.string.preparation_edit, R.string.preparation_edit__t)) }, onClick = { close(); onEdit(routine.id, kind) })
                    }
                }
                if (preview == routine.id) Column(Modifier.padding(horizontal = 16.dp).padding(bottom = 8.dp)) { PreparationPreview(snapshot, ui.exercises) }
            }
        }
        SectionHeader(preparationText(R.string.preparation_starters, R.string.preparation_starters__t))
        PreparationCaption(preparationText(R.string.preparation_copy_hint, R.string.preparation_copy_hint__t))
        if (ui.loaded) InkRowPanel {
            PreparationStarters.templates(kind, ui.exercises).forEachIndexed { index, template ->
                if (index > 0) InkDivider()
                ListRow(template.name, subline = preparationMetadata(template),
                    onClickLabel = preparationText(R.string.preparation_edit_copy, R.string.preparation_edit_copy__t), onClick = { onCopyStarter(index, kind) })
            }
        }
    }
}
