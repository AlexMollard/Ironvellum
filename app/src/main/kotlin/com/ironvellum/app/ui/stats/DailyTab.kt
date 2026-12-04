package com.ironvellum.app.ui.stats

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.background
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.ironvellum.app.R
import com.ironvellum.app.data.Words
import com.ironvellum.app.domain.Energy
import com.ironvellum.app.domain.EnergyConfidence
import com.ironvellum.app.domain.Exercise
import com.ironvellum.app.domain.HealthDay
import com.ironvellum.app.domain.Ledger
import com.ironvellum.app.domain.SessionSet
import com.ironvellum.app.domain.StatEntry
import com.ironvellum.app.domain.STEP_GOAL
import com.ironvellum.app.domain.UiText
import com.ironvellum.app.domain.WorkoutSession
import com.ironvellum.app.domain.fmt
import com.ironvellum.app.ui.asString
import com.ironvellum.app.ui.components.BarChart
import com.ironvellum.app.ui.components.InfoAction
import com.ironvellum.app.ui.components.InfoSheet
import com.ironvellum.app.ui.components.InfoSheetSize
import com.ironvellum.app.ui.components.InkDivider
import com.ironvellum.app.ui.components.InkListRow
import com.ironvellum.app.ui.components.InkRowPanel
import com.ironvellum.app.ui.components.InkPanel
import com.ironvellum.app.ui.components.IronvellumButton
import com.ironvellum.app.ui.components.LedgerSpace
import com.ironvellum.app.ui.components.rememberZoneId
import com.ironvellum.app.ui.components.PanelLabel
import com.ironvellum.app.ui.components.RangeChips
import com.ironvellum.app.ui.components.StatSize
import com.ironvellum.app.ui.components.StatValue
import com.ironvellum.app.ui.dashboard.stepsAsOfCaption
import com.ironvellum.app.ui.theme.IronvellumColors
import java.time.LocalDate
import java.time.ZoneId
import java.util.Locale

/** The chart windows DAILY offers. One choice drives every chart on the tab. */
internal enum class DailyRange(val label: String, val days: Int) { D7("7D", 7), D14("14D", 14), D30("30D", 30) }

/**
 * DAILY, slimmed to what Health Connect and the Dashboard do not already say:
 * three numbers for today, the resting heart rate, then one bar chart each for
 * steps, sleep and active energy. Every window is calendar dates ending today,
 * and an empty day is an empty slot.
 */
@Composable
internal fun ActivityTab(
    days: List<HealthDay>,
    today: LocalDate,
    syncedAtMs: Long?,
    profileHeight: Double?,
    stats: List<StatEntry>,
    sessions: List<WorkoutSession>,
    sessionSets: Map<Long, List<SessionSet>>,
    exercises: Map<Long, Exercise>,
    onOpenSettings: () -> Unit,
    scroll: ScrollState,
    rangeIndex: Int,
    onRange: (Int) -> Unit,
) {
    var showMethod by rememberSaveable { mutableStateOf(false) }
    val range = DailyRange.entries[rangeIndex]

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(scroll)
            .padding(horizontal = LedgerSpace.Gutter),
        verticalArrangement = Arrangement.spacedBy(LedgerSpace.Panel),
    ) {
        Spacer(Modifier.height(LedgerSpace.Panel))
        val hasHealthData = days.isNotEmpty()
        // Only the Health Connect blocks wait for Health Connect: trials still
        // have a burn estimate without it.
        if (!hasHealthData) {
            InkPanel(Modifier.fillMaxWidth()) {
                Text(
                    stringResource(R.string.daily_link_prompt),
                    style = MaterialTheme.typography.titleSmall,
                    color = IronvellumColors.Ink,
                )
                Spacer(Modifier.height(LedgerSpace.Panel))
                // A ghost of what the tab will hold, so the empty tab says what
                // it is for instead of being one sentence on a black page.
                Row(horizontalArrangement = Arrangement.spacedBy(LedgerSpace.Panel)) {
                    listOf(
                        stringResource(R.string.daily_ghost_steps) to listOf(5, 7, 4, 8, 6, 9, 7),
                        stringResource(R.string.daily_ghost_sleep) to listOf(7, 6, 8, 7, 5, 8, 7),
                        stringResource(R.string.daily_ghost_resting_hr) to listOf(6, 6, 5, 6, 5, 5, 4),
                    )
                        .forEach { (label, bars) -> GhostChart(label, bars, Modifier.weight(1f)) }
                }
                Spacer(Modifier.height(LedgerSpace.Panel))
                Text(
                    stringResource(R.string.daily_link_caption),
                    style = MaterialTheme.typography.bodySmall,
                    color = IronvellumColors.InkMuted,
                )
                Spacer(Modifier.height(10.dp))
                IronvellumButton(label = stringResource(R.string.daily_link_button), onClick = onOpenSettings, modifier = Modifier.fillMaxWidth())
            }
        }

        val zone = rememberZoneId()
        val latest = stats.firstOrNull()
        val bodyweightAt = remember(stats) { com.ironvellum.app.domain.SetRecords.bodyweightLookup(stats) }
        val weightKg = latest?.weightKg
        val heightCm = latest?.let { Ledger.heightFor(it, profileHeight) } ?: profileHeight?.takeIf { it > 0.0 }
        val n = range.days
        // Derived once per data change, never per frame.
        val todayRow = Ledger.todayRow(days, today)
        val steps = remember(days, today, n) { Ledger.slots(days, today, n) { it.steps.toDouble() } }
        val sleep = remember(days, today, n) { Ledger.slots(days, today, n) { it.sleepMinutes.toDouble() } }
        val burns = remember(days, today, n, sessions, sessionSets, exercises, stats, heightCm) {
            Ledger.burnSlots(days, today, n, sessions, sessionSets, exercises, weightKg, heightCm, zone, bodyweightAt)
        }
        val todayBurn = remember(days, today, sessions, sessionSets, exercises, stats, heightCm) {
            Ledger.burnSlots(days, today, 1, sessions, sessionSets, exercises, weightKg, heightCm, zone, bodyweightAt).single()
        }
        val avgSteps = remember(days, today, n) { Ledger.average(days, today, n, includeToday = false) { it.steps.toDouble() } }
        val avgSleep = remember(days, today, n) { Ledger.average(days, today, n, includeToday = true) { it.sleepMinutes.toDouble() } }
        val avgHr = remember(days, today) {
            Ledger.average(days, today, 7, includeToday = true) { it.restingHr?.toDouble() }
        }
        val todayWord = stringResource(R.string.daily_today)
        val startLabel = shortDate(today.minusDays(n - 1L))
        // Slot i is the day i places from the oldest of the n shown.
        val slotDate: (Int) -> String = { shortDate(today.minusDays(n - 1L - it)) }

        // Today's figures sit in each chart's header. Steps trail the watch, so theirs carries its age.
        val todaySteps = todayRow?.steps?.takeIf { it > 0 }
        val lastNight = todayRow?.sleepMinutes?.takeIf { it > 0 }
        val anyBurn = burns.any { it != null }
        // One range switch for every chart, in the header of the first card shown.
        val firstCard = when {
            hasHealthData -> DailyCard.STEPS
            anyBurn -> DailyCard.KCAL
            else -> null
        }
        val rangeSwitch: @Composable () -> Unit = {
            RangeChips(
                options = DailyRange.entries.map { it to it.label },
                selected = range,
                onPick = { onRange(it.ordinal) },
            )
        }

        if (hasHealthData) InkPanel(Modifier.fillMaxWidth()) {
            ChartHeader(stringResource(R.string.daily_steps_header), rangeSwitch.takeIf { firstCard == DailyCard.STEPS })
            TodayFigure(
                todaySteps?.let { fmtInt(it) } ?: stringResource(R.string.stats_dash),
                if (todaySteps != null) {
                    stepsAsOfCaption(syncedAtMs, today) ?: stringResource(R.string.daily_health_connect)
                } else {
                    stringResource(R.string.daily_not_synced)
                },
            )
            Text(
                avgSteps?.let { UiText.plural(R.plurals.daily_steps_avg, n, fmtInt(it.value.toInt()), it.tracked, n).asString() }
                    ?: stringResource(R.string.daily_steps_none),
                style = MaterialTheme.typography.bodySmall,
                color = IronvellumColors.InkMuted,
            )
            Spacer(Modifier.height(8.dp))
            BarChart(
                steps,
                color = IronvellumColors.Ink,
                goal = STEP_GOAL.toDouble(),
                lastColor = IronvellumColors.Emerald,
                emptyColor = IronvellumColors.Rune,
                startLabel = startLabel,
                endLabel = todayWord,
                valueText = { Words.text(UiText.plural(R.plurals.daily_steps_value, Math.round(it).toInt(), fmtInt(Math.round(it).toInt()))) },
                dateText = slotDate,
            )
            val hits = steps.count { (it ?: 0.0) >= STEP_GOAL }
            Text(
                UiText.plural(R.plurals.daily_steps_goal, n, hits, n, fmtInt(STEP_GOAL)).asString(),
                style = MaterialTheme.typography.bodySmall,
                color = IronvellumColors.InkMuted,
            )
        }

        if (hasHealthData) InkPanel(Modifier.fillMaxWidth()) {
            ChartHeader(stringResource(R.string.daily_sleep_header), null)
            TodayFigure(
                lastNight?.let { Ledger.sleepText(it) } ?: stringResource(R.string.stats_dash),
                stringResource(if (lastNight != null) R.string.daily_sleep_last_night else R.string.daily_not_synced),
            )
            Text(
                avgSleep?.let { UiText.plural(R.plurals.daily_sleep_avg, n, Ledger.sleepText(it.value.toInt()), it.tracked, n).asString() }
                    ?: stringResource(R.string.daily_sleep_none),
                style = MaterialTheme.typography.bodySmall,
                color = IronvellumColors.InkMuted,
            )
            Spacer(Modifier.height(8.dp))
            BarChart(
                sleep,
                color = IronvellumColors.Ink,
                lastColor = IronvellumColors.Emerald,
                emptyColor = IronvellumColors.Rune,
                startLabel = startLabel,
                endLabel = todayWord,
                valueText = { Ledger.sleepText(it.toInt()) },
                dateText = slotDate,
            )
        }

        if (anyBurn) InkPanel(Modifier.fillMaxWidth()) {
            ChartHeader(stringResource(R.string.daily_kcal_header), rangeSwitch.takeIf { firstCard == DailyCard.KCAL })
            TodayFigure(
                todayBurn?.let { fmtInt(it.kcal) } ?: stringResource(R.string.stats_dash),
                todayBurn?.let { confidenceWord(it.confidence) } ?: stringResource(R.string.daily_not_synced),
            )
            val measured = burns.count { it?.confidence == EnergyConfidence.MEASURED }
            Text(
                UiText.plural(R.plurals.daily_kcal_summary, n, burns.count { it != null }, n, measured).asString(),
                style = MaterialTheme.typography.bodySmall,
                color = IronvellumColors.InkMuted,
            )
            Spacer(Modifier.height(8.dp))
            BarChart(
                burns.map { it?.kcal?.toDouble() },
                color = IronvellumColors.Ink,
                faded = burns.map { it != null && it.confidence != EnergyConfidence.MEASURED },
                lastColor = IronvellumColors.Emerald,
                emptyColor = IronvellumColors.Rune,
                startLabel = startLabel,
                endLabel = todayWord,
                valueText = { Words.text(UiText.res(R.string.daily_kcal_value, fmtInt(Math.round(it).toInt()))) },
                dateText = slotDate,
            )
        }

        if (hasHealthData || anyBurn) InkRowPanel(Modifier.fillMaxWidth()) {
            if (hasHealthData) {
                InkListRow(
                    label = stringResource(R.string.daily_resting_hr_label),
                    value = avgHr?.let { stringResource(R.string.daily_bpm_value, it.value.toInt()) } ?: stringResource(R.string.stats_dash),
                    supporting = avgHr?.let { UiText.plural(R.plurals.daily_resting_hr_avg, it.of, it.tracked, it.of).asString() }
                        ?: stringResource(R.string.daily_resting_hr_none),
                )
                InkDivider()
            }
            InkListRow(
                label = stringResource(R.string.daily_method_row_label),
                value = null,
                supporting = stringResource(R.string.daily_method_row_caption),
                onClick = { showMethod = true },
            )
        }
        Spacer(Modifier.height(LedgerSpace.Section))

        if (showMethod) {
            EnergyMethodDialog(stats, onDismiss = { showMethod = false })
        }
    }
}

private enum class DailyCard { STEPS, KCAL }

/** A chart card's one caps label, with the range switch on its right when this is the first card. */
@Composable
private fun ChartHeader(label: String, trailing: (@Composable () -> Unit)?) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        PanelLabel(label, Modifier.weight(1f))
        trailing?.invoke()
    }
}

/** Today's figure with its caption, folded into the chart's header. */
@Composable
private fun TodayFigure(value: String, caption: String) {
    Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        StatValue(value, size = StatSize.Inline)
        Text(
            caption,
            style = MaterialTheme.typography.labelSmall,
            color = IronvellumColors.InkMuted,
            modifier = Modifier.padding(bottom = 2.dp),
        )
    }
}

/** Where the estimates come from, behind a tap instead of repeated in every panel. */
@Composable
private fun EnergyMethodDialog(stats: List<StatEntry>, onDismiss: () -> Unit) {
    val bf = Ledger.latestWithBodyFat(stats)
    val resting = Energy.restingKcalPerDay(bf?.weightKg, bf?.bodyFatPct)
    InfoSheet(
        title = stringResource(R.string.daily_method_title),
        onDismiss = onDismiss,
        size = InfoSheetSize.Compact,
        actions = listOf(InfoAction(stringResource(R.string.daily_method_close), onDismiss, quiet = true)),
    ) {
        text(
            Words.text(UiText.res(R.string.daily_method_measured_label)),
            Words.text(UiText.res(R.string.daily_method_measured_body)),
        )
        text(
            Words.text(UiText.res(R.string.daily_method_estimates_label)),
            Words.text(UiText.themed(R.string.daily_method_estimates_body, R.string.daily_method_estimates_body__t)),
        )
        text(
            Words.text(UiText.res(R.string.daily_method_resting_label)),
            if (resting != null) {
                Words.text(UiText.res(R.string.daily_method_resting_body, fmtInt(resting.kcal), resting.basis))
            } else {
                Words.text(UiText.res(R.string.daily_method_resting_none))
            },
        )
    }
}

private fun confidenceWord(confidence: EnergyConfidence): String = when (confidence) {
    EnergyConfidence.MEASURED -> Words.text(UiText.res(R.string.daily_confidence_measured))
    EnergyConfidence.ESTIMATED -> Words.text(UiText.res(R.string.daily_confidence_estimated))
    EnergyConfidence.COARSE -> Words.text(UiText.res(R.string.daily_confidence_coarse))
}

private fun shortDate(date: LocalDate): String =
    date.format(java.time.format.DateTimeFormatter.ofPattern("d MMM", Locale.getDefault()))

private fun fmtInt(v: Int): String = "%,d".fmt(v)

/** A faint chart with no data in it: the shape of what linking will show. */
@Composable
private fun GhostChart(label: String, bars: List<Int>, modifier: Modifier) {
    Column(
        modifier.clearAndSetSemantics { },
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = IronvellumColors.InkMuted)
        Row(
            Modifier.fillMaxWidth().height(36.dp),
            horizontalArrangement = Arrangement.spacedBy(3.dp),
            verticalAlignment = Alignment.Bottom,
        ) {
            bars.forEach { h ->
                Box(
                    Modifier
                        .weight(1f)
                        .height(36.dp * (h / 10f))
                        .background(IronvellumColors.Rune.copy(alpha = 0.7f)),
                )
            }
        }
    }
}
