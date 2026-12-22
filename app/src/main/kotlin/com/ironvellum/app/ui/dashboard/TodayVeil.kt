package com.ironvellum.app.ui.dashboard

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredHeightIn
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.isSpecified
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.currentStateAsState
import com.ironvellum.app.R
import com.ironvellum.app.data.Words
import com.ironvellum.app.ui.components.animatorsOn
import com.ironvellum.app.ui.theme.DotShape
import com.ironvellum.app.ui.theme.IronvellumColors
import com.ironvellum.app.ui.theme.TileShape
import com.ironvellum.app.ui.theme.inkBorder

/*
 * The Veil on Today is two quiet things, both built from the screen's own parts: a door in the level tile
 * ([VeilDoor]) and, only while an inscription waits, a notice card of the kind the weekly review and the pose
 * prompt already use ([VeilNotice]). Nothing on Today moves or ticks; the live essence, the motes and the
 * strength bar belong to the Veil screen itself (idle/IdleScreen.kt).
 */

/** True only in the composition that is actually shown; the layout's measuring probes see false. */
internal val LocalTodayLive = staticCompositionLocalOf { false }

/** Whether Today's decoration may move at all; see [rememberTodayMotion]. */
internal val LocalTodayMotion = compositionLocalOf { false }

/**
 * Whether the Veil may move: not in a preview, only while this screen is the resumed one (so nothing
 * animates in the background or under another screen), and not when the lifter has turned system
 * animations off, the same switch the seal slider and the celebrations honour.
 */
@Composable
internal fun rememberTodayMotion(): Boolean {
    val resumed = rememberTodayResumed()
    val context = LocalContext.current
    return resumed && remember(resumed) { animatorsOn(context) }
}

/**
 * Whether this screen is the resumed one and not a preview: what the Veil's figures need to keep counting,
 * with the animators on or off (see [rememberTodayMotion] for what the animator switch gates).
 */
@Composable
internal fun rememberTodayResumed(): Boolean {
    if (LocalInspectionMode.current) return false
    val owner = androidx.compose.ui.platform.LocalLifecycleOwner.current
    val state by owner.lifecycle.currentStateAsState()
    return state.isAtLeast(Lifecycle.State.RESUMED)
}

/**
 * The way into the Veil, at the end of the level tile's caption: inscriptions come from levelling up, so the
 * door sits with the level. A gold dot says one is waiting.
 */
@Composable
internal fun VeilDoor(waiting: Int, onOpen: () -> Unit) {
    // The slot is one caption line tall so the level and streak captions stay level; the 48dp touch target
    // overflows it evenly above and below, over the bar and the week rail's gap.
    // Exactly the caption's own line height, so the door's text sits on the caption's baseline.
    val line = MaterialTheme.typography.bodySmall.lineHeight
    val slot = if (line.isSpecified) with(LocalDensity.current) { line.toDp() } else 16.dp
    Box(Modifier.height(slot), contentAlignment = Alignment.Center) {
    Row(
        Modifier
            .requiredHeightIn(min = 48.dp)
            .testTag("today-veil-door")
            .clickable(role = Role.Button, onClickLabel = stringResource(R.string.always_veil_open_label), onClick = onOpen)
            .padding(start = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.End,
    ) {
        if (waiting > 0) {
            Box(Modifier.padding(end = 6.dp).size(8.dp).background(IronvellumColors.SovereignGold, DotShape).clearAndSetSemantics {})
        }
        Text(
            Words.theVeil.c,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.Medium,
            color = IronvellumColors.SystemGreen,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Icon(
            Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = IronvellumColors.SystemGreen,
            modifier = Modifier.size(16.dp),
        )
    }
    }
}

/** Shown only while inscriptions wait: the gold count and the way to spend them; absent otherwise. */
@Composable
internal fun VeilNotice(waiting: Int?, onOpen: () -> Unit) {
    if (waiting == null || waiting <= 0) return
    val line = inscriptionsLine(waiting)
    Row(
        Modifier
            .fillMaxWidth()
            .padding(top = 8.dp)
            .heightIn(min = 56.dp)
            .testTag("veil-notice")
            .inkBorder(IronvellumColors.SovereignGold, TileShape, 1.dp)
            .clickable(role = Role.Button, onClickLabel = stringResource(R.string.always_veil_inscribe_label), onClick = onOpen)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            line.text,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
            color = IronvellumColors.SovereignGold,
            modifier = Modifier.weight(1f),
        )
        line.action?.let {
            Text(it, style = MaterialTheme.typography.bodyMedium, color = IronvellumColors.SystemGreen, maxLines = 1)
            Icon(
                Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = IronvellumColors.SystemGreen,
                modifier = Modifier.size(16.dp),
            )
        }
    }
}
