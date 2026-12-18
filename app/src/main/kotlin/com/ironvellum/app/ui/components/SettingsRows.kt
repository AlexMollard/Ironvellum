package com.ironvellum.app.ui.components

import com.ironvellum.app.R
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.ironvellum.app.ui.theme.IronvellumColors

/**
 * A short section label over one InkPanel: the grouping Settings and Account
 * both use. A null [label] is a panel with no heading.
 */
@Composable
fun SettingsGroup(
    label: String?,
    modifier: Modifier = Modifier,
    topSpace: Dp = 20.dp,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    rows: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    if (label != null) {
        SectionHeader(label, topPadding = topSpace)
    } else {
        Spacer(Modifier.height(topSpace))
    }
    if (rows) InkRowPanel(modifier.fillMaxWidth(), content = content)
    else InkPanel(modifier.fillMaxWidth(), contentPadding = contentPadding, content = content)
}

/** One tappable settings row, at least [ListRowHeight] tall. */
@Composable
fun TapRow(onClickLabel: String, onClick: () -> Unit, content: @Composable RowScope.() -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = ListRowHeight)
            .clickable(onClickLabel = onClickLabel, role = Role.Button, onClick = onClick)
            .padding(LocalRowPadding.current),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        content = content,
    )
}

/** A hub row: what it is, its current value, and a chevron to the screen that changes it. */
@Composable
fun SettingsValueRow(label: String, value: String?, onClick: () -> Unit) {
    ListRow(
        label,
        value = value,
        onClickLabel = stringResource(R.string.settings_row_open_label, label),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        onClick = onClick,
    )
}

/**
 * A setting with one switch. The whole row is the switch, so TalkBack reads the
 * label and the state together; [caption] says what turning it on changes.
 */
@Composable
fun SettingsSwitchRow(
    label: String,
    caption: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    accent: androidx.compose.ui.graphics.Color = IronvellumColors.Emerald,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = ListRowHeight)
            .toggleable(value = checked, role = Role.Switch, onValueChange = onCheckedChange)
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.bodyMedium, color = IronvellumColors.Ink)
            if (caption.isNotEmpty()) SettingsCaption(caption)
        }
        Switch(
            checked = checked,
            onCheckedChange = null,
            colors = SwitchDefaults.colors(
                checkedThumbColor = IronvellumColors.Abyss,
                checkedTrackColor = accent,
                checkedBorderColor = accent,
                uncheckedThumbColor = IronvellumColors.InkMuted,
                uncheckedTrackColor = IronvellumColors.Rune,
                uncheckedBorderColor = IronvellumColors.Rune,
            ),
        )
    }
}

/** The one-line explanation under a setting: what it changes, nothing more. */
@Composable
fun SettingsCaption(text: String, color: androidx.compose.ui.graphics.Color = IronvellumColors.InkMuted) {
    Text(text, style = MaterialTheme.typography.bodySmall, color = color)
}
