package com.ironvellum.app.ui.recap

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import com.ironvellum.app.R
import com.ironvellum.app.domain.ReviewKind
import com.ironvellum.app.domain.ReviewSummary
import com.ironvellum.app.domain.UiText
import com.ironvellum.app.ui.asString
import com.ironvellum.app.ui.components.DismissibleNudgeCard

/**
 * Today's card for a finished month (a finished year, in January): "New · year in review", the period and three figures,
 * with a close button. It opens the review; the close is remembered by the caller.
 */
@Composable
fun ReviewTodayCard(summary: ReviewSummary, onOpen: () -> Unit, onDismiss: () -> Unit, modifier: Modifier = Modifier) {
    val locale = LocalConfiguration.current.locales[0]
    DismissibleNudgeCard(
        label = stringResource(if (summary.period.kind == ReviewKind.YEAR) R.string.review_today_label_year else R.string.review_today_label_month),
        title = UiText.res(R.string.review_today_title, ReviewText.short(summary.period, locale), ReviewText.summary(summary)).asString(),
        openDescription = stringResource(R.string.review_open_description),
        dismissDescription = stringResource(R.string.review_today_dismiss_description),
        onOpen = onOpen,
        onDismiss = onDismiss,
        modifier = modifier,
    )
}
