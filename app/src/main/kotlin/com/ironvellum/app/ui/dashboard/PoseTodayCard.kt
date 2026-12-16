package com.ironvellum.app.ui.dashboard

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.ironvellum.app.R
import com.ironvellum.app.ui.components.DismissibleNudgeCard

/**
 * Today's quiet prompt on the weekly pose day: one tap opens the pose photos, the close hushes it for the day. The
 * same card shape as the month review's, so Today has one vocabulary for a dismissible nudge.
 */
@Composable
internal fun PoseTodayCard(onOpen: () -> Unit, onDismiss: () -> Unit, modifier: Modifier = Modifier) {
    DismissibleNudgeCard(
        label = stringResource(R.string.photos_today_label),
        title = stringResource(R.string.photos_today_title),
        openDescription = stringResource(R.string.photos_today_open_description),
        dismissDescription = stringResource(R.string.photos_today_dismiss_description),
        onOpen = onOpen,
        onDismiss = onDismiss,
        modifier = modifier,
    )
}
