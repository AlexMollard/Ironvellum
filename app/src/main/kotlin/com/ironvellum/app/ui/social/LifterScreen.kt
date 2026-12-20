package com.ironvellum.app.ui.social

import com.ironvellum.app.domain.fmt
import androidx.compose.ui.res.stringResource
import com.ironvellum.app.R
import com.ironvellum.app.data.Words
import com.ironvellum.app.data.reasonText
import com.ironvellum.app.domain.UiText
import com.ironvellum.app.ui.asString
import com.ironvellum.app.domain.ExerciseArtIndex
import com.ironvellum.app.ui.components.ExerciseDrawing
import com.ironvellum.app.ui.components.PushedHeader
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import com.ironvellum.app.data.cloud.FriendRow
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import com.ironvellum.app.ui.components.IronvellumDialog
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.IconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.ironvellum.app.data.Repository
import com.ironvellum.app.data.cloud.AccountRepository
import com.ironvellum.app.data.cloud.Cloud
import com.ironvellum.app.data.cloud.CloudSync
import com.ironvellum.app.data.cloud.FriendSession
import com.ironvellum.app.data.cloud.ReportReason
import com.ironvellum.app.domain.LifterSummary
import com.ironvellum.app.domain.Titles
import com.ironvellum.app.ui.components.SectionHeader
import com.ironvellum.app.ui.components.IronvellumButton
import com.ironvellum.app.ui.components.InkDivider
import com.ironvellum.app.ui.components.ListRow
import com.ironvellum.app.ui.components.SettingsSwitchRow
import com.ironvellum.app.ui.components.TapRow
import com.ironvellum.app.ui.components.TrendChart
import com.ironvellum.app.ui.components.formatDate
import java.util.Locale
import com.ironvellum.app.ui.ironvellumAccount
import com.ironvellum.app.ui.ironvellumCloudSync
import com.ironvellum.app.ui.ironvellumRepository
import com.ironvellum.app.ui.theme.IronvellumColors
import com.ironvellum.app.ui.theme.IronvellumTracking
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

internal data class LifterUi(
    val loading: Boolean = true,
    val sessions: List<FriendSession> = emptyList(),
    val error: UiText? = null,
    val myUserId: String? = null,
    /** Null while the ally relationship is UNKNOWN — an offline fetch must
     *  never read as "not allies" or the ADD ALLY button would offer a
     *  duplicate request to someone who already is one. */
    val allyState: AllyState? = null,
    val allyBusy: Boolean = false,
    /** The ally-status read itself failed; shown as a banner, button stays hidden. */
    val allyError: UiText? = null,
    val displayName: String? = null,
    val level: Int? = null,
    val profileResolved: Boolean = false,
    val wornTitle: String? = null,
    val wornCrestId: String? = null,
    /** Null while unknown: the mute button stays hidden rather than guessing. */
    val muted: Boolean? = null,
    /** One lifter action (remove, mute, block, report) in flight at a time. */
    val actionBusy: Boolean = false,
    /** A refused action, verbatim — rate limits read as the server wrote them. */
    val actionError: UiText? = null,
    val notice: UiText? = null,
    /** A block landed: neither side can see the other any more, so the screen leaves. */
    val blocked: Boolean = false,
)

internal class LifterViewModel(
    private val cloud: CloudSync,
    private val accountRepo: AccountRepository,
    private val repo: Repository,
) : ViewModel() {

    private val _ui = MutableStateFlow(LifterUi())
    val ui: StateFlow<LifterUi> = _ui.asStateFlow()
    private var loadGeneration = 0L
    private var targetUserId: String? = null

    init {
        viewModelScope.launch {
            socialOwners(accountRepo.account.map { it?.userId }) { accountRepo.account.value?.userId }
                .collect { targetUserId?.let(::load) }
        }
    }

    // Device-local equipped crest frame; only worn when viewing one's own profile.
    val equippedFrame: StateFlow<String?> = repo.observeEquippedFrame()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun load(userId: String) {
        targetUserId = userId
        val generation = ++loadGeneration
        if (userId.isBlank()) {
            _ui.value = LifterUi(loading = false, error = UiText.themed(R.string.lifter_none_selected, R.string.lifter_none_selected__t))
            return
        }
        val accountId = accountRepo.account.value?.userId
        val backend = Cloud.requireConfigured.getOrNull()
        fun current() = generation == loadGeneration &&
            accountRepo.account.value?.userId == accountId && Cloud.requireConfigured.getOrNull() === backend
        _ui.value = LifterUi(myUserId = accountId)
        viewModelScope.launch {
            val profile = cloud.visibleProfile(userId).getOrNull()
            if (!current()) return@launch
            if (profile != null) {
                _ui.value = _ui.value.copy(
                    displayName = profile.displayName.takeIf { it.isNotBlank() },
                    profileResolved = true,
                    level = profile.level,
                    wornTitle = Titles.displayName(profile.currentTitleId),
                    wornCrestId = profile.currentCrestId,
                )
            }
        }
        viewModelScope.launch {
            val sessions = cloud.friendSessions(userId)
            if (!current()) return@launch
            sessions.onSuccess { _ui.value = _ui.value.copy(loading = false, sessions = it) }
                .onFailure {
                    _ui.value = _ui.value.copy(
                        loading = false,
                        error = it.reasonText(UiText.res(R.string.lifter_unknown_error)),
                    )
                }
            refreshSocial(userId, ::current)
        }
    }

    private suspend fun refreshSocial(userId: String, current: () -> Boolean) {
        val friends = cloud.friends()
        if (!current()) return
        friends.onSuccess { rows ->
            val row = rows.firstOrNull { it.userId == userId }
            val state = when {
                row == null -> AllyState.None
                row.accepted -> AllyState.Ally
                row.incoming -> AllyState.Incoming
                else -> AllyState.Pending
            }
            _ui.value = _ui.value.copy(allyState = state, allyBusy = false, allyError = null)
        }.onFailure { error ->
            // Leave allyState unknown: guessing None would offer ADD ALLY to an
            // existing ally, so the button stays hidden until the read answers.
            _ui.value = _ui.value.copy(
                allyError = error.reasonText(UiText.res(R.string.lifter_unknown_error)),
                allyBusy = false,
            )
        }
        // Unknown on failure: a guessed "not muted" would offer MUTE to someone
        // already muted, and the second insert reads as a broken button.
        val muted = cloud.mutedIds()
        if (current()) muted.onSuccess { ids -> _ui.value = _ui.value.copy(muted = userId in ids) }
    }

    /** Send the ally request; the button settles from server truth once it lands. */
    fun addAlly(userId: String) {
        val current = _ui.value
        if (current.allyState != AllyState.None || current.allyBusy) return
        _ui.value = current.copy(allyState = AllyState.Pending, allyBusy = true)
        viewModelScope.launch {
            cloud.requestFriendById(userId)
                .onSuccess {
                    cloud.friends(force = true).onSuccess { rows ->
                        val row = rows.firstOrNull { it.userId == userId }
                        _ui.value = _ui.value.copy(
                            allyState = when {
                                row == null -> AllyState.None
                                row.accepted -> AllyState.Ally
                                row.incoming -> AllyState.Incoming
                                else -> AllyState.Pending
                            },
                            allyBusy = false,
                        )
                    }
                }
                .onFailure {
                    _ui.value = _ui.value.copy(
                        allyState = AllyState.None,
                        allyBusy = false,
                        allyError = it.reasonText(UiText.res(R.string.lifter_unknown_failure)),
                    )
                }
        }
    }

    fun removeAlly(userId: String) = act {
        cloud.removeFriend(userId).onSuccess {
            _ui.value = _ui.value.copy(allyState = AllyState.None, notice = UiText.themed(R.string.lifter_no_longer_allies, R.string.lifter_no_longer_allies__t))
        }
    }

    fun setMuted(userId: String, mute: Boolean) = act {
        (if (mute) cloud.mute(userId) else cloud.unmute(userId)).onSuccess {
            _ui.value = _ui.value.copy(muted = mute, notice = UiText.res(if (mute) R.string.lifter_muted else R.string.lifter_unmuted))
        }
    }

    fun block(userId: String) = act {
        cloud.block(userId).onSuccess { _ui.value = _ui.value.copy(blocked = true) }
    }

    fun report(userId: String, reason: ReportReason, note: String) = act {
        cloud.report(targetUserId = userId, reason = reason, note = note).onSuccess {
            _ui.value = _ui.value.copy(notice = UiText.res(R.string.lifter_report_sent))
        }
    }

    private fun act(call: suspend () -> Result<Unit>) {
        if (_ui.value.actionBusy) return
        _ui.value = _ui.value.copy(actionBusy = true, actionError = null, notice = null)
        viewModelScope.launch {
            call().onFailure {
                _ui.value = _ui.value.copy(actionError = it.reasonText(UiText.res(R.string.lifter_unknown_failure)))
            }
            _ui.value = _ui.value.copy(actionBusy = false)
        }
    }
}

/** One lifter's shared training, reached from the feed or the leaderboard. */
@Composable
internal fun LifterScreen(
    userId: String,
    displayName: String,
    onBack: () -> Unit,
    onOpenTrial: (sessionId: String, ownerId: String, headline: String) -> Unit,
    viewModel: LifterViewModel = viewModel(
        factory = viewModelFactory { initializer { LifterViewModel(ironvellumCloudSync(), ironvellumAccount(), ironvellumRepository()) } },
    ),
) {
    val ui by viewModel.ui.collectAsStateWithLifecycle()
    val equippedFrame by viewModel.equippedFrame.collectAsStateWithLifecycle()
    LaunchedEffect(userId) { viewModel.load(userId) }
    val isMe = ui.myUserId == userId
    // A block ends visibility both ways, so this record has nothing left to show.
    LaunchedEffect(ui.blocked) { if (ui.blocked) onBack() }
    var confirmRemove by remember { mutableStateOf(false) }
    var confirmBlock by remember { mutableStateOf(false) }
    var reporting by remember { mutableStateOf(false) }
    val resolvedName = ui.displayName ?: displayName
    val named = resolvedName.isNotBlank()
    val canManage = ui.myUserId != null && !isMe

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp),
    ) {
        Spacer(Modifier.height(18.dp))

        // The rare, heavy actions live behind one quiet menu instead of a list under the record.
        var menuOpen by remember { mutableStateOf(false) }
        PushedHeader(Words.folio.c, onBack, actions = {
            if (canManage) {
                IconButton(onClick = { menuOpen = true }, modifier = Modifier.size(48.dp)) {
                    Icon(
                        Icons.Filled.MoreVert,
                        contentDescription = stringResource(R.string.session_menu_description, resolvedName.ifBlank { Words.lifter.u }),
                        tint = IronvellumColors.InkMuted,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        })
        // Anchored to the right edge of the page, just under the header, so the menu hangs from the screen's
        // margin instead of floating over the name beside the button.
        Box(Modifier.fillMaxWidth().height(0.dp), contentAlignment = Alignment.TopEnd) {
          // A zero-size anchor at the margin: the menu cannot start there, so it opens leftwards from it.
          Box(Modifier.size(0.dp)) {
            DropdownMenu(expanded = menuOpen && canManage, onDismissRequest = { menuOpen = false }) {
                if (ui.allyState == AllyState.Ally) DropdownMenuItem(
                    text = { Text(UiText.themed(R.string.lifter_remove_ally_label, R.string.lifter_remove_ally_label__t).asString()) },
                    onClick = { menuOpen = false; if (!ui.actionBusy) confirmRemove = true },
                )
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.lifter_block_label), color = IronvellumColors.DangerRed) },
                    onClick = { menuOpen = false; if (!ui.actionBusy) confirmBlock = true },
                )
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.lifter_report_label), color = IronvellumColors.DangerRed) },
                    onClick = { menuOpen = false; if (!ui.actionBusy) reporting = true },
                )
            }
          }
        }
        // The ally state sits beside the name: the one offer ("Add ally") is a chip, the
        // settled states are InkMuted text so they never read as a button. Unknown until the
        // friends read answers: nothing is shown, never a premature offer.
        IdentityRow(
            displayName = resolvedName,
            userId = userId,
            wornTitle = ui.wornTitle,
            level = ui.level,
            size = IdentitySize.Hero,
            isMe = isMe,
            frameId = if (ui.profileResolved || !isMe) ui.wornCrestId else equippedFrame,
            trailing = if (canManage) {
                {
                    when (ui.allyState) {
                        null -> {}
                        AllyState.None -> AllyChip(
                            label = if (ui.allyBusy) {
                                stringResource(R.string.lifter_sending)
                            } else {
                                UiText.themed(R.string.lifter_add_ally_button, R.string.lifter_add_ally_button__t).asString()
                            },
                            tappable = !ui.allyBusy,
                            onClick = { viewModel.addAlly(userId) },
                        )
                        AllyState.Pending, AllyState.Incoming -> AllyStatus(stringResource(R.string.lifter_request_pending), check = false)
                        AllyState.Ally -> AllyStatus(Words.ally.c, check = true)
                    }
                }
            } else {
                null
            },
            modifier = Modifier.fillMaxWidth(),
        )
        // The ally read itself failed, or a sent request was refused: say
        // so instead of silently guessing or snapping the button back.
        if (canManage && ui.allyError != null && (ui.allyState == null || ui.allyState == AllyState.None)) {
            Spacer(Modifier.height(6.dp))
            SocialErrorBanner(
                UiText.themed(R.string.lifter_ally_request_failed, R.string.lifter_ally_request_failed__t, ui.allyError ?: UiText.Raw("")).asString(),
            )
        }
        Spacer(Modifier.height(14.dp))

        when {
            ui.loading -> Text(
                UiText.themed(R.string.lifter_opening, R.string.lifter_opening__t).asString(),
                style = MaterialTheme.typography.bodySmall,
                color = IronvellumColors.InkMuted,
            )

            ui.error != null -> Text(
                UiText.themed(R.string.lifter_open_failed, R.string.lifter_open_failed__t, ui.error ?: UiText.Raw("")).asString(),
                style = MaterialTheme.typography.bodySmall,
                color = IronvellumColors.DangerRed,
            )

            ui.sessions.isEmpty() -> Text(
                UiText.themed(R.string.lifter_nothing_shared, R.string.lifter_nothing_shared__t).asString(),
                style = MaterialTheme.typography.bodySmall,
                color = IronvellumColors.InkMuted,
            )

            else -> {
                // Everything below is derived from the sessions already in state:
                // no extra server chatter.
                val figures = LifterSummary.of(
                    ui.sessions.map { LifterSummary.Entry(it.completedAtMs, it.xpAwarded, it.strengthScore) },
                    System.currentTimeMillis(),
                )
                val daysSince = figures.daysSince
                val perWeek = figures.perWeek
                val chrono = ui.sessions.sortedBy { it.completedAtMs ?: Long.MAX_VALUE }
                val strSeries = figures.strengthSeries

                val summary = buildList {
                    add(
                        UiText.themedPlural(
                            R.plurals.lifter_summary_shared,
                            R.plurals.lifter_summary_shared__t,
                            ui.sessions.size,
                        ).asString(),
                    )
                    add(stringResource(R.string.lifter_xp_gain, grouped(figures.xp)))
                    add(stringResource(R.string.lifter_summary_per_week, "%.1f".fmt(perWeek)))
                    daysSince?.let {
                        add(
                            when (it) {
                                0 -> UiText.themed(R.string.lifter_summary_last_today, R.string.lifter_summary_last_today__t)
                                1 -> UiText.themed(R.string.lifter_summary_last_yesterday, R.string.lifter_summary_last_yesterday__t)
                                else -> UiText.themedPlural(
                                    R.plurals.lifter_summary_last_days_ago,
                                    R.plurals.lifter_summary_last_days_ago__t,
                                    it,
                                )
                            }.asString(),
                        )
                    }
                }.joinToString(" · ")
                Text(
                    UiText.themed(R.string.lifter_summary_recent, R.string.lifter_summary_recent__t).asString(),
                    style = MaterialTheme.typography.bodySmall,
                    color = IronvellumColors.InkMuted,
                )
                Text(
                    summary,
                    style = MaterialTheme.typography.bodySmall,
                    color = IronvellumColors.InkMuted,
                )
                Spacer(Modifier.height(14.dp))

                // The one strength chart, on the page between rules rather than in a box; TrendChart marks the peak gold on its own.
                InkDivider()
                Spacer(Modifier.height(12.dp))
                Column(Modifier.fillMaxWidth()) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            stringResource(R.string.lifter_strength_title),
                            style = MaterialTheme.typography.titleSmall,
                            color = IronvellumColors.Ink,
                            modifier = Modifier.weight(1f),
                        )
                        if (strSeries.size >= 2) {
                            Text(
                                UiText.themed(R.string.lifter_strength_peak, R.string.lifter_strength_peak__t, strSeries.max().toInt()).asString(),
                                style = MaterialTheme.typography.labelSmall,
                                color = IronvellumColors.SovereignGold,
                                letterSpacing = IronvellumTracking.InlineLabel,
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    if (strSeries.size >= 2) {
                        TrendChart(
                            strSeries,
                            startLabel = chrono.first().completedAtMs?.let { formatDate(it, "d MMM") },
                            endLabel = chrono.last().completedAtMs?.let { formatDate(it, "d MMM") },
                            valueText = { Words.text(UiText.res(R.string.lifter_strength_value, it)) },
                            dateText = { chrono[it].completedAtMs?.let { ms -> formatDate(ms, "d MMM") } },
                            atMs = chrono.mapNotNull { it.completedAtMs }.takeIf { it.size == chrono.size },
                            averageText = { Math.round(it).toString() },
                            smooth = false,
                        )
                    } else {
                        // A single trial cannot draw a line: say so instead of
                        // leaving a blank canvas.
                        Text(
                            UiText.themed(R.string.lifter_strength_single, R.string.lifter_strength_single__t).asString(),
                            style = MaterialTheme.typography.bodySmall,
                            color = IronvellumColors.InkMuted,
                        )
                    }
                }

                SectionHeader(UiText.themed(R.string.lifter_recent_header, R.string.lifter_recent_header__t).asString(), topPadding = 20.dp)
                // Bounded at the source: CloudSync.friendSessions fetches at
                // most 20 rows, so this plain Column never composes more.
                val anyArt = ui.sessions.any { s -> s.leadMovement?.let { ExerciseArtIndex.forName(it) } != null }
                ui.sessions.forEach { session ->
                    val headline = session.title.ifBlank { session.label }.ifBlank { Words.trial.c }
                    val subline = buildList {
                        session.completedAtMs?.let { add(formatDate(it, "d MMM")) }
                        add(UiText.plural(R.plurals.common_sets_count, session.sets).asString())
                        add(stringResource(R.string.lifter_str_figure, session.strengthScore))
                        if (session.editedAtMs != null) add(stringResource(R.string.lifter_amended))
                    }.joinToString(" · ")
                    val art = session.leadMovement?.let { ExerciseArtIndex.forName(it) }
                    ListRow(
                        label = headline,
                        subline = subline,
                        // A row without a drawing keeps the slot, so the titles still line up down the list.
                        leading = if (anyArt) {
                            { if (art != null) ExerciseDrawing(art, Modifier.size(40.dp)) else Spacer(Modifier.size(40.dp)) }
                        } else {
                            null
                        },
                        value = stringResource(R.string.lifter_xp_gain, grouped(session.xpAwarded.toLong())),
                        valueColor = IronvellumColors.SovereignGold,
                        onClickLabel = Words.openTrial.c,
                        onClick = if (session.id.isNotBlank()) {
                            { onOpenTrial(session.id, userId, headline) }
                        } else {
                            null
                        },
                    )
                    InkDivider()
                }
            }
        }

        // Last, after the record: these are rare, heavy actions, and at the top
        // they crowded out the training the screen exists to show.
        if (canManage) {
            SectionHeader(UiText.themed(R.string.lifter_manage_header, R.string.lifter_manage_header__t).asString(), topPadding = 20.dp)
            ui.muted?.let { muted ->
                SettingsSwitchRow(
                    label = stringResource(R.string.lifter_mute_label),
                    caption = UiText.themed(R.string.lifter_mute_caption, R.string.lifter_mute_caption__t).asString(),
                    checked = muted,
                    onCheckedChange = { if (!ui.actionBusy) viewModel.setMuted(userId, it) },
                )
                InkDivider()
            }
            ui.notice?.let {
                Spacer(Modifier.height(10.dp))
                Text(
                    it.asString(),
                    style = MaterialTheme.typography.labelMedium,
                    color = IronvellumColors.InkMuted,
                )
            }
            ui.actionError?.let {
                Spacer(Modifier.height(10.dp))
                SocialErrorBanner(it.asString())
            }
        }

        Spacer(Modifier.height(20.dp))
    }

    if (confirmRemove) {
        IronvellumDialog(
            onDismissRequest = { confirmRemove = false },
            title = {
                Text(
                    if (named) {
                        UiText.themed(R.string.lifter_remove_title, R.string.lifter_remove_title__t, resolvedName).asString()
                    } else {
                        UiText.themed(R.string.lifter_remove_title_unnamed, R.string.lifter_remove_title_unnamed__t).asString()
                    },
                )
            },
            text = { Text(UiText.themed(R.string.lifter_remove_body, R.string.lifter_remove_body__t).asString()) },
            confirmButton = {
                IronvellumButton(label = stringResource(R.string.lifter_remove_button), onClick = {
                    confirmRemove = false
                    viewModel.removeAlly(userId)
                }, danger = true)
            },
            dismissButton = {
                IronvellumButton(label = stringResource(R.string.lifter_keep_button), onClick = { confirmRemove = false }, quiet = true)
            },
        )
    }

    if (confirmBlock) {
        IronvellumDialog(
            onDismissRequest = { confirmBlock = false },
            title = {
                Text(
                    if (named) {
                        stringResource(R.string.lifter_block_title, resolvedName)
                    } else {
                        UiText.themed(R.string.lifter_block_title_unnamed, R.string.lifter_block_title_unnamed__t).asString()
                    },
                )
            },
            text = {
                Text(
                    if (named) {
                        UiText.themed(R.string.lifter_block_body, R.string.lifter_block_body__t, resolvedName).asString()
                    } else {
                        UiText.themed(R.string.lifter_block_body_unnamed, R.string.lifter_block_body_unnamed__t).asString()
                    },
                )
            },
            confirmButton = {
                IronvellumButton(label = stringResource(R.string.lifter_block_label), onClick = {
                    confirmBlock = false
                    viewModel.block(userId)
                }, danger = true)
            },
            dismissButton = {
                IronvellumButton(label = stringResource(R.string.common_cancel), onClick = { confirmBlock = false }, quiet = true)
            },
        )
    }

    if (reporting) {
        ReportDialog(
            lifterName = resolvedName,
            onDismiss = { reporting = false },
            onSend = { reason, note ->
                reporting = false
                viewModel.report(userId, reason, note)
            },
        )
    }
}

/** A settled ally state beside the name: InkMuted text, with a check once allied. No box, no tap. */
@Composable
private fun AllyStatus(label: String, check: Boolean) {
    Row(
        Modifier.padding(start = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (check) {
            Icon(Icons.Filled.Check, contentDescription = null, tint = IronvellumColors.InkMuted, modifier = Modifier.size(14.dp))
        }
        Text(label, style = MaterialTheme.typography.labelMedium, color = IronvellumColors.InkMuted)
    }
}
