package com.ironvellum.app.ui.preparation

import androidx.compose.foundation.layout.*
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.ironvellum.app.ui.theme.ChakraPetch
import com.ironvellum.app.R
import com.ironvellum.app.domain.*
import com.ironvellum.app.ui.components.*
import com.ironvellum.app.ui.theme.IronvellumColors

internal val PreparationProgress.hasProgress: Boolean
    get() = status != PreparationStatus.OPEN || completedUnitKeys.isNotEmpty() || skippedUnitKeys.isNotEmpty()

internal fun warmupOffered(state: SessionPreparation, enabled: Boolean): Boolean =
    state.progress.hasProgress || state.snapshot.steps.isNotEmpty() && (state.snapshot.sourceRoutineId != null || state.snapshot.legacyStepCount > 0 || enabled)

@Composable
fun PreparationOfferCard(state: SessionPreparation, onBegin: () -> Unit, onChange: () -> Unit, onSkip: () -> Unit, onView: () -> Unit = onBegin) {
    val kind = kindLabel(state.snapshot.kind)
    val word = kindWord(state.snapshot.kind)
    val finished = state.progress.status in listOf(PreparationStatus.DONE, PreparationStatus.SKIPPED)
    // A plain row between rules, like the exercises under it: the live trial has no cards. Its name sits on the
    // exercise names' inset and already says what it is, so no kind line repeats it.
    Column(Modifier.fillMaxWidth().padding(top = 12.dp)) {
        InkDivider()
        // The name and its details are one target opening the routine.
        @Composable fun Title(modifier: Modifier) {
            Column(modifier.heightIn(min = 48.dp).clickable(role = Role.Button, onClick = onView).padding(vertical = 10.dp)) {
                Text(state.snapshot.name, style = MaterialTheme.typography.titleMedium, color = IronvellumColors.Ink)
                Text(if (finished) preparationText(
                    if (state.progress.status == PreparationStatus.DONE) R.string.preparation_finished else R.string.preparation_skipped,
                    if (state.progress.status == PreparationStatus.DONE) R.string.preparation_finished__t else R.string.preparation_skipped__t, kind)
                    else preparationMetadata(state.snapshot), style = MaterialTheme.typography.bodySmall, color = IronvellumColors.InkMuted)
            }
        }
        @Composable fun Action() {
            if (state.snapshot.steps.isNotEmpty()) {
                if (finished) TextAction(preparationText(R.string.preparation_view, R.string.preparation_view__t), onView)
                else {
                    // Short on screen beside the name; read aloud whole, since "Begin" alone says nothing.
                    val spoken = preparationText(if (state.progress.hasProgress) R.string.preparation_resume else R.string.preparation_begin,
                        if (state.progress.hasProgress) R.string.preparation_resume__t else R.string.preparation_begin__t, word)
                    Row(Modifier.heightIn(min = 48.dp).clip(MaterialTheme.shapes.medium).background(IronvellumColors.VaultHigh)
                        .clickable(role = Role.Button, onClick = onBegin).semantics(mergeDescendants = true) { contentDescription = spoken }
                        .padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Filled.PlayArrow, null, tint = IronvellumColors.SystemGreen, modifier = Modifier.size(18.dp))
                        Text(stringResource(if (state.progress.hasProgress) R.string.preparation_resume_short else R.string.preparation_begin_short),
                            style = MaterialTheme.typography.labelLarge, fontFamily = ChakraPetch, fontWeight = FontWeight.Bold, color = IronvellumColors.SystemGreen)
                    }
                }
            }
        }
        @Composable fun Menu() {
            PreparationMenu { close ->
                DropdownMenuItem(text = { Text(preparationText(R.string.preparation_change, R.string.preparation_change__t)) }, onClick = { close(); onChange() })
                if (!finished && state.snapshot.steps.isNotEmpty()) DropdownMenuItem(
                    text = { Text(preparationText(R.string.preparation_skip, R.string.preparation_skip__t, word)) }, onClick = { close(); onSkip() })
            }
        }
        if (LocalDensity.current.fontScale > 1.3f) {
            Column(Modifier.padding(start = 16.dp, bottom = 8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Title(Modifier.weight(1f))
                    Menu()
                }
                Action()
            }
        } else {
            Row(
                Modifier.fillMaxWidth().padding(start = 16.dp, top = 4.dp, bottom = 4.dp),
                verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Title(Modifier.weight(1f))
                Action()
                Menu()
            }
        }
        InkDivider()
    }
}
