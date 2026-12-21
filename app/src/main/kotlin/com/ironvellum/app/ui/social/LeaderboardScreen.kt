package com.ironvellum.app.ui.social

import androidx.compose.foundation.background
import androidx.compose.ui.draw.clip
import com.ironvellum.app.ui.theme.ChakraPetch
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.annotation.StringRes
import androidx.compose.ui.res.stringResource
import com.ironvellum.app.R
import com.ironvellum.app.data.Lines
import com.ironvellum.app.domain.UiText
import com.ironvellum.app.ui.asString
import com.ironvellum.app.data.Words
import com.ironvellum.app.data.reasonText
import com.ironvellum.app.domain.ExerciseSearch
import com.ironvellum.app.domain.LiftGroup
import com.ironvellum.app.ui.components.InkDivider
import com.ironvellum.app.ui.components.InkPickerSheet
import com.ironvellum.app.ui.components.InkRowPanel
import com.ironvellum.app.ui.components.InkSegmented
import com.ironvellum.app.ui.components.PushedHeader
import com.ironvellum.app.ui.components.IronvellumDialog
import com.ironvellum.app.ui.components.ListRow
import com.ironvellum.app.ui.components.ListRowHeight
import com.ironvellum.app.ui.components.PickerSectionHeader
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.ironvellum.app.data.Repository
import com.ironvellum.app.data.cloud.Cloud
import com.ironvellum.app.data.cloud.CloudSync
import com.ironvellum.app.data.cloud.LeaderboardRow
import com.ironvellum.app.data.cloud.ShadowBoardRow
import com.ironvellum.app.data.cloud.LiftBoardRow
import com.ironvellum.app.domain.BoardRanking
import com.ironvellum.app.domain.Titles
import com.ironvellum.app.domain.Lift
import com.ironvellum.app.domain.LiftBoards
import com.ironvellum.app.domain.fmt
import com.ironvellum.app.ui.components.IronvellumButton
import com.ironvellum.app.ui.components.InkPanel
import com.ironvellum.app.ui.ironvellumAccount
import com.ironvellum.app.ui.ironvellumCloudSync
import com.ironvellum.app.ui.ironvellumRepository
import com.ironvellum.app.ui.theme.Metal
import com.ironvellum.app.ui.theme.inkBorder
import com.ironvellum.app.ui.theme.metalPlate
import com.ironvellum.app.ui.theme.IronvellumColors
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay

/** Full snapshot of the leader board state: config, session, and data state. */
data class LeaderboardUi(
    // Snapshot for ViewModel logic; SocialScreen collects Cloud.config so a
    // backend switch redraws without a restart.
    val configured: Boolean = Cloud.config.value != null,
    val signedIn: Boolean = false,
    val myUserId: String? = null,
    val rows: List<LeaderboardRow> = emptyList(),
    val loading: Boolean = false,
    val error: UiText? = null,
    val recentWorkoutXp: Boolean = true,
)

/** Snapshot of the muster roll board: rows, loading and failure state, independent of the training board. */
data class MusterBoardUi(
    val rows: List<ShadowBoardRow> = emptyList(),
    val loading: Boolean = false,
    val error: UiText? = null,
    /** Set once a fetch has completed, so the first selection can trigger a lazy load exactly once. */
    val loaded: Boolean = false,
    /**
     * False once the cloud says the board does not exist yet (its schema is
     * older than the muster board). Offering a board that cannot load reads
     * as a connection fault, so the picker retires itself instead of showing
     * a standing error.
     */
    val available: Boolean = true,
)

/** Snapshot of the lift boards: every lift's rows in one fetch, filtered locally by lift and window. */
data class LiftsBoardUi(
    val rows: List<LiftBoardRow> = emptyList(),
    val loading: Boolean = false,
    val error: UiText? = null,
    /** Set once a fetch succeeded, so the first selection loads exactly once. */
    val loaded: Boolean = false,
)

/** The boards behind the Boards tab, each on its own screen; the muster roll is deliberately a separate board, not a metric. */
enum class BoardKind(val arg: String, private val labelText: () -> String) {
    Training("training", { Words.text(UiText.res(R.string.acct_board_training)) }),
    Lifts("lifts", { Words.text(UiText.res(R.string.acct_board_lifts)) }),
    Muster("muster", { Words.theVeil.c });

    val label: String get() = labelText()

    companion object {
        fun of(arg: String?): BoardKind = entries.firstOrNull { it.arg == arg } ?: Training
    }
}

/** Pickable ranking metric; each entry owns its sort key and display formatting. */
private enum class BoardMetric(private val labelText: () -> String) {
    WorkoutXp({ Words.text(UiText.themed(R.string.acct_metric_workout_xp, R.string.acct_metric_workout_xp__t)) }),
    Xp({ Words.text(UiText.res(R.string.acct_metric_xp)) }),
    Level({ Words.text(UiText.res(R.string.acct_metric_level)) }),
    Streak({ Words.oath.c }),
    Titles({ Words.deed.cpl }),
    Strength({ Words.text(UiText.res(R.string.acct_metric_strength)) }),
    Last7({ Words.text(UiText.res(R.string.acct_metric_last7)) }),
    ;

    val label: String get() = labelText()

    /** The raw value this metric ranks by. */
    fun value(row: LeaderboardRow): Long = BoardRanking.value(BoardRanking.Metric.valueOf(name), row)

    /** The big per-row display of this metric's value. */
    fun format(row: LeaderboardRow): String = when (this) {
        WorkoutXp -> Words.text(UiText.res(R.string.acct_metric_xp_value, grouped(value(row))))
        Xp -> Words.text(UiText.res(R.string.acct_metric_xp_value, grouped(row.totalXp)))
        Level -> Words.text(UiText.res(R.string.xp_level_label, row.level))
        Streak -> Words.text(UiText.plural(R.plurals.common_days_count, row.streakDays))
        Titles -> Words.text(UiText.plural(R.plurals.always_acct_deeds_count, row.titlesCount))
        Strength -> Words.text(UiText.res(R.string.acct_metric_strength_value, grouped(row.lifetimeStrength)))
        Last7 -> Words.text(UiText.res(R.string.acct_metric_last7_value, row.sessionsLast7d))
    }
}

/** Thousands-grouped whole number, e.g. 11,686: long figures read at a glance. */
internal fun grouped(value: Long): String = "%,d".fmt(value)

/** Local re-sort for the selected metric; XP breaks ties, then name for stability. No network call. */
private fun sortRows(rows: List<LeaderboardRow>, metric: BoardMetric): List<LeaderboardRow> =
    BoardRanking.sort(rows, BoardRanking.Metric.valueOf(metric.name))

/** Worn title name resolved locally from the id; null when bare so callers omit the segment cleanly. */
private fun wornTitle(currentTitleId: String?): String? =
    Titles.displayName(currentTitleId)

internal interface LeaderboardGateway {
    val owners: kotlinx.coroutines.flow.Flow<SocialOwner>
    fun owner(): SocialOwner
    val frames: kotlinx.coroutines.flow.Flow<String?>
    suspend fun training(recentWorkoutXp: Boolean, force: Boolean): Result<List<LeaderboardRow>>
    suspend fun muster(force: Boolean): Result<List<ShadowBoardRow>>
    suspend fun lifts(force: Boolean): Result<List<LiftBoardRow>>
}

private class CloudLeaderboardGateway(
    private val cloud: CloudSync,
    private val account: com.ironvellum.app.data.cloud.AccountRepository,
    repo: Repository,
) : LeaderboardGateway {
    override val owners = socialOwners(account.account.map { it?.userId }, { account.account.value?.userId })
    override fun owner() = currentSocialOwner(account.account.value?.userId)
    override val frames = repo.observeEquippedFrame()
    override suspend fun training(recentWorkoutXp: Boolean, force: Boolean) =
        if (recentWorkoutXp) cloud.workoutXpLeaderboard(force) else cloud.leaderboard(force)
    override suspend fun muster(force: Boolean) = cloud.shadowBoard(force)
    override suspend fun lifts(force: Boolean) = cloud.liftBoard(force)
}

class LeaderboardViewModel internal constructor(
    private val gateway: LeaderboardGateway,
    private val accountRepo: com.ironvellum.app.data.cloud.AccountRepository,
) : ViewModel() {
    constructor(cloudSync: CloudSync, accountRepo: com.ironvellum.app.data.cloud.AccountRepository, repo: Repository) :
        this(CloudLeaderboardGateway(cloudSync, accountRepo, repo), accountRepo)

    private var owner = gateway.owner()
    private var liftsRequested = false
    private var trainingGeneration = 0L
    private var trainingJob: kotlinx.coroutines.Job? = null
    private fun requestScope() = kotlinx.coroutines.CoroutineScope(
        viewModelScope.coroutineContext + kotlinx.coroutines.SupervisorJob(viewModelScope.coroutineContext[kotlinx.coroutines.Job]),
    )
    private var requests = requestScope()
    private fun current(expected: SocialOwner, scope: kotlinx.coroutines.CoroutineScope) =
        owner == expected && requests === scope && gateway.owner() == expected

    private fun refreshOwner(): Boolean {
        val next = gateway.owner()
        if (next == owner) return false
        owner = next
        requests.coroutineContext[kotlinx.coroutines.Job]?.cancel()
        requests = requestScope()
        _ui.value = LeaderboardUi(signedIn = next.userId != null, myUserId = next.userId, recentWorkoutXp = _ui.value.recentWorkoutXp)
        _muster.value = MusterBoardUi()
        _lifts.value = LiftsBoardUi()
        return true
    }
    private val _ui = MutableStateFlow(
        LeaderboardUi(signedIn = owner.userId != null, myUserId = owner.userId),
    )
    val ui = _ui.asStateFlow()

    // The muster roll keeps its own board and its own flow: it never rides the
    // training leaderboard's state, and the fetch is lazy — only when the
    // player first selects MUSTER ROLL, not on every screen entry.
    private val _muster = MutableStateFlow(MusterBoardUi())
    val muster = _muster.asStateFlow()

    fun loadMuster(force: Boolean = false) {
        refreshOwner()
        if (_muster.value.loading || (_muster.value.loaded && !force)) return
        val expected = owner
        val scope = requests
        _muster.value = _muster.value.copy(loading = true, error = null)
        scope.launch {
            try {
                gateway.muster(force)
                    .onSuccess { if (current(expected, scope)) _muster.value = MusterBoardUi(rows = it, loaded = true) }
                    .onFailure { error ->
                        if (current(expected, scope)) _muster.value = _muster.value.copy(
                            loaded = true, error = error.reason(), available = !Cloud.isNotSetUp(error),
                        )
                    }
            } finally {
                if (current(expected, scope)) _muster.value = _muster.value.copy(loading = false)
            }
        }
    }

    // Lift boards keep their own state too. One fetch carries every lift, so
    // the chip and the WEEK / ALL TIME switch re-filter locally; the fetch is
    // lazy, on first selection of LIFTS.
    private val _lifts = MutableStateFlow(LiftsBoardUi())
    val lifts = _lifts.asStateFlow()

    fun loadLifts(force: Boolean = false) {
        liftsRequested = true
        refreshOwner()
        if (_lifts.value.loading || (_lifts.value.loaded && !force)) return
        val expected = owner
        val scope = requests
        _lifts.value = _lifts.value.copy(loading = true, error = null)
        scope.launch {
            try {
                gateway.lifts(force)
                    .onSuccess { if (current(expected, scope)) _lifts.value = LiftsBoardUi(rows = it, loaded = true) }
                    .onFailure { if (current(expected, scope)) _lifts.value = _lifts.value.copy(error = it.reason()) }
            } finally {
                if (current(expected, scope)) _lifts.value = _lifts.value.copy(loading = false)
            }
        }
    }

    // Device-local equipped crest frame; only this lifter's own avatar ever wears it.
    val equippedFrame: StateFlow<String?> = gateway.frames
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    init {
        loadMuster()
        viewModelScope.launch {
            var first = true
            var observed = owner
            gateway.owners.collect {
                refreshOwner()
                val changed = owner != observed
                observed = owner
                if (first || changed) {
                    loadMuster()
                    if (owner.userId != null) {
                        loadTraining(force = false)
                        if (liftsRequested) loadLifts()
                    }
                }
                first = false
            }
        }
        viewModelScope.launch {
            accountRepo.account.collect { acct ->
                if (acct?.profileLoaded == false) {
                    viewModelScope.launch { accountRepo.refreshProfile() }
                }
            }
        }
    }

    private fun Throwable.reason(): UiText = reasonText(UiText.res(R.string.acct_failure_unknown))

    fun load() = loadTraining(force = true)

    fun refreshTraining() = loadTraining(force = false)

    fun selectTrainingMetric(recentWorkoutXp: Boolean) {
        refreshOwner()
        if (_ui.value.recentWorkoutXp != recentWorkoutXp) {
            _ui.value = _ui.value.copy(recentWorkoutXp = recentWorkoutXp, rows = emptyList(), loading = false, error = null)
            loadTraining(force = false)
        } else if (!_ui.value.loading) {
            loadTraining(force = false)
        }
    }

    private fun loadTraining(force: Boolean) {
        refreshOwner()
        if (!force && _ui.value.loading) return
        trainingJob?.cancel()
        val generation = ++trainingGeneration
        val expected = owner
        val scope = requests
        val recent = _ui.value.recentWorkoutXp
        fun isCurrent() = current(expected, scope) && generation == trainingGeneration && _ui.value.recentWorkoutXp == recent
        _ui.value = _ui.value.copy(loading = true, error = null)
        trainingJob = scope.launch {
            try {
                gateway.training(recent, force)
                    .onSuccess { if (isCurrent()) _ui.value = _ui.value.copy(rows = it) }
                    .onFailure { if (isCurrent()) _ui.value = _ui.value.copy(rows = emptyList(), error = it.reason()) }
            } catch (error: kotlinx.coroutines.CancellationException) {
                if (isCurrent()) _ui.value = _ui.value.copy(rows = emptyList(), error = UiText.res(R.string.acct_failure_unknown))
                throw error
            } finally {
                if (isCurrent()) _ui.value = _ui.value.copy(loading = false)
            }
        }
    }

}

/**
 * The Boards tab: a pill for each board and the chosen board's standings under it, on this one screen. The Veil's
 * pill is offered only once the cloud actually has the muster board.
 */
@Composable
fun LeaderboardScreen(
    onOpenFriend: (userId: String, displayName: String) -> Unit,
    viewModel: LeaderboardViewModel = viewModel(
        factory = viewModelFactory {
            initializer { LeaderboardViewModel(ironvellumCloudSync(), ironvellumAccount(), ironvellumRepository()) }
        },
    ),
) {
    val muster by viewModel.muster.collectAsStateWithLifecycle()
    var kind by rememberSaveable { mutableStateOf(BoardKind.Training) }
    // The pill is only offered while the board exists; fall back to Training if it goes away.
    val shown = if (kind == BoardKind.Muster && !muster.available) BoardKind.Training else kind
    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().padding(bottom = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            BoardKind.entries.filter { it != BoardKind.Muster || muster.available }.forEach { candidate ->
                BoardPill(candidate.label, selected = candidate == shown) { kind = candidate }
            }
        }
        BoardContent(shown, onOpenFriend, viewModel)
    }
}

/** One board's pill: the chosen one is filled emerald, the others a raised neutral, each a 48dp target. */
@Composable
private fun BoardPill(label: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        Modifier
            .heightIn(min = 48.dp)
            .selectable(selected = selected, role = Role.Tab, onClick = onClick)
            .padding(vertical = 6.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label,
            style = MaterialTheme.typography.labelLarge,
            fontFamily = ChakraPetch,
            fontWeight = FontWeight.SemiBold,
            color = if (selected) IronvellumColors.Vault else IronvellumColors.InkMuted,
            modifier = Modifier
                .clip(MaterialTheme.shapes.small)
                .background(if (selected) IronvellumColors.Emerald else IronvellumColors.VaultHigh)
                .padding(horizontal = 16.dp, vertical = 8.dp),
        )
    }
}

/** Rolling standings expire even when no sync or navigation event happens. */
@Composable
private fun RefreshTrainingBoard(viewModel: LeaderboardViewModel) {
    val lifecycleOwner = LocalLifecycleOwner.current
    LaunchedEffect(viewModel, lifecycleOwner) {
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (true) {
                viewModel.refreshTraining()
                delay(60_000)
            }
        }
    }
}

/** The chosen board's standings. The lift and muster boards load when they are first shown. */
@Composable
internal fun BoardContent(
    kind: BoardKind,
    onOpenFriend: (userId: String, displayName: String) -> Unit,
    viewModel: LeaderboardViewModel,
) {
    val ui by viewModel.ui.collectAsStateWithLifecycle()
    val muster by viewModel.muster.collectAsStateWithLifecycle()
    val lifts by viewModel.lifts.collectAsStateWithLifecycle()
    val equippedFrame by viewModel.equippedFrame.collectAsStateWithLifecycle()
    // The ranking metric is picked from a row above the board, on Training only.
    var metric by rememberSaveable { mutableStateOf(BoardMetric.WorkoutXp) }
    var pickingMetric by remember { mutableStateOf(false) }

    LaunchedEffect(kind) {
        if (kind == BoardKind.Training) viewModel.selectTrainingMetric(metric == BoardMetric.WorkoutXp)
        if (kind == BoardKind.Muster) viewModel.loadMuster()
        if (kind == BoardKind.Lifts) viewModel.loadLifts()
    }
    if (kind == BoardKind.Training) RefreshTrainingBoard(viewModel)

    Column(Modifier.fillMaxSize()) {
        Column(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
        ) {
            if (kind == BoardKind.Training) {
                // The caveats behind the ranking wait behind an info button instead of sitting above every board.
                var explaining by rememberSaveable { mutableStateOf(false) }
                val rankedBy = stringResource(R.string.acct_ranked_by_label)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    ListRow(
                        label = rankedBy,
                        value = metric.label,
                        onClickLabel = stringResource(R.string.acct_ranked_by_change_description),
                        onClick = { pickingMetric = true },
                        modifier = Modifier.weight(1f),
                    )
                    if (metric == BoardMetric.WorkoutXp) {
                        IconButton(onClick = { explaining = !explaining }, modifier = Modifier.size(48.dp)) {
                            Icon(
                                Icons.Outlined.Info,
                                contentDescription = stringResource(R.string.session_info_description, rankedBy),
                                tint = IronvellumColors.InkMuted,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }
                InkDivider()
                if (metric == BoardMetric.WorkoutXp && explaining) {
                    Text(
                        UiText.themed(R.string.acct_workout_xp_caption, R.string.acct_workout_xp_caption__t).asString(),
                        style = MaterialTheme.typography.bodySmall,
                        color = IronvellumColors.InkMuted,
                        modifier = Modifier.padding(vertical = 8.dp),
                    )
                }
            }
            Spacer(Modifier.height(4.dp))
            when {
                // Three separate boards: training measures what a lifter lifted, lifts ranks tiers per lift,
                // the muster roll measures the vault.
                kind == BoardKind.Lifts -> LiftsBoard(
                    ui = lifts,
                    myUserId = ui.myUserId,
                    equippedFrame = equippedFrame,
                    onRefresh = { viewModel.loadLifts(force = true) },
                    onOpenFriend = onOpenFriend,
                )
                kind == BoardKind.Muster -> MusterBoard(
                    ui = muster,
                    myUserId = ui.myUserId,
                    equippedFrame = equippedFrame,
                    onRefresh = { viewModel.loadMuster(force = true) },
                )
                ui.recentWorkoutXp != (metric == BoardMetric.WorkoutXp) -> LoadingLine()
                ui.loading && ui.rows.isEmpty() -> LoadingLine()
                ui.rows.isEmpty() && ui.error == null -> EmptyBoard(recentWorkoutXp = ui.recentWorkoutXp)
                ui.rows.isEmpty() -> ErrorPanel(error = ui.error, onRefresh = viewModel::load)
                else -> {
                    // Pull-to-refresh replaces the old REFRESH button for the normal signed-in board.
                    // The gesture needs content to grab: in the empty/error states there is nothing to
                    // pull (or the list just failed), so those states keep an explicit retry link.
                    val pullState = remember { PullToRefreshState() }
                    PullToRefreshBox(
                        isRefreshing = ui.loading,
                        onRefresh = { viewModel.load() },
                        state = pullState,
                        modifier = Modifier.fillMaxWidth(),
                        indicator = {
                            // House palette: dark vault plate with emerald stroke instead of default Material.
                            PullToRefreshDefaults.Indicator(
                                state = pullState,
                                isRefreshing = ui.loading,
                                modifier = Modifier.align(Alignment.TopCenter),
                                containerColor = IronvellumColors.VaultHigh,
                                color = IronvellumColors.EmeraldBright,
                            )
                        },
                    ) {
                        // PullToRefreshBox's content slot is a Box: emitted straight
                        // into it, every row stacks at the same origin, so the podium
                        // vanished under the pinned self-row. A Column restores flow.
                        Column(Modifier.fillMaxWidth()) {
                            Board(ui, metric, viewModel::load, onOpenFriend, equippedFrame)
                        }
                    }
                }
            }
            Spacer(Modifier.height(28.dp))
        }
    }

    if (pickingMetric) {
        IronvellumDialog(
            onDismissRequest = { pickingMetric = false },
            title = { Text(stringResource(R.string.acct_ranked_by_label)) },
            text = {
                Column {
                    BoardMetric.entries.forEach { candidate ->
                        ChoiceRow(
                            label = candidate.label,
                            selected = candidate == metric,
                            onClick = {
                                viewModel.selectTrainingMetric(candidate == BoardMetric.WorkoutXp)
                                metric = candidate
                                pickingMetric = false
                            },
                        )
                    }
                }
            },
            confirmButton = { IronvellumButton(label = stringResource(R.string.common_done), onClick = { pickingMetric = false }) },
        )
    }
}

@Composable
private fun LoadingLine() {
    SocialStateRow(
        icon = Icons.Outlined.Schedule,
        message = UiText.themed(R.string.acct_board_loading, R.string.acct_board_loading__t).asString(),
    )
}

@Composable
private fun EmptyBoard(recentWorkoutXp: Boolean) {
    // Nothing failed, so there is no retry here; the board refreshes itself each minute.
    SocialStateRow(
        icon = Icons.Outlined.EmojiEvents,
        message = if (recentWorkoutXp) UiText.themed(R.string.acct_workout_xp_empty, R.string.acct_workout_xp_empty__t).asString()
        else UiText.themed(R.string.acct_board_empty, R.string.acct_board_empty__t).asString(),
    )
}

/** Load failed with nothing on the board: one muted line and one clean retry. */
@Composable
private fun ErrorPanel(error: UiText?, onRefresh: () -> Unit) {
    SocialStateRow(
        icon = Icons.Outlined.ErrorOutline,
        message = error?.asString() ?: Lines.leaderboardUnread,
        actionLabel = stringResource(R.string.acct_retry_link),
        onAction = onRefresh,
    )
}

@Composable
private fun Board(
    ui: LeaderboardUi,
    metric: BoardMetric,
    onRefresh: () -> Unit,
    onOpenFriend: (String, String) -> Unit,
    equippedFrame: String?,
) {
    val sorted = remember(ui.rows, metric) { sortRows(ui.rows, metric) }
    // How many rows we show before collapsing into the pinned self-row.
    val visibleLimit = 11
    val myIndex = sorted.indexOfFirst { it.userId == ui.myUserId }
    val myRank = if (myIndex >= 0) myIndex + 1 else 0
    val meVisible = myIndex in 0 until visibleLimit
    val visible = sorted.take(visibleLimit)

    // Retry link only survives in the error state; the banner below carries
    // the message so stale rows are never silently served.
    if (ui.error != null) {
        SocialErrorBanner(Lines.standingsStale(ui.error.asString()))
        SocialRefreshLink(onClick = onRefresh, label = stringResource(R.string.acct_retry_link))
    }

    if (sorted.size == 1 && myIndex == 0) {
        Text(
            UiText.themed(R.string.acct_board_alone, R.string.acct_board_alone__t).asString(),
            style = MaterialTheme.typography.bodySmall,
            color = IronvellumColors.InkMuted,
            modifier = Modifier.padding(bottom = 10.dp),
        )
    }

    // The strength board leaves out totals on an older formula; say so rather than let them vanish silently.
    if (metric == BoardMetric.Strength && sorted.size < ui.rows.size) {
        Text(
            stringResource(R.string.acct_strength_older_scoring),
            style = MaterialTheme.typography.bodySmall,
            color = IronvellumColors.InkMuted,
            modifier = Modifier.padding(bottom = 10.dp),
        )
    }

    visible.forEachIndexed { index, row ->
        TrainingRow(index + 1, row, metric, row.userId == ui.myUserId, equippedFrame, onOpenFriend)
        InkDivider()
    }

    // Always answer "where am I": if the board is long enough that my row was collapsed
    // out of the visible slice, pin my actual rank to the bottom.
    if (!meVisible && myRank > 0) {
        val myRow = sorted[myIndex]
        Spacer(Modifier.height(16.dp))
        Text(
            UiText.themed(R.string.acct_board_your_standing, R.string.acct_board_your_standing__t).asString(),
            style = MaterialTheme.typography.labelMedium,
            color = IronvellumColors.InkMuted,
            modifier = Modifier.padding(start = 2.dp, bottom = 6.dp),
        )
        InkDivider()
        TrainingRow(myRank, myRow, metric, true, equippedFrame, onOpenFriend)
        InkDivider()
    }
}

/** One training row: the one-fact subline is the level, or the XP when the board already ranks by level. */
@Composable
private fun TrainingRow(
    rank: Int,
    row: LeaderboardRow,
    metric: BoardMetric,
    isMe: Boolean,
    equippedFrame: String?,
    onOpenFriend: (String, String) -> Unit,
) {
    BoardRow(
        rank = rank,
        userId = row.userId,
        displayName = row.displayName,
        level = row.level,
        titleId = row.currentTitleId,
        subline = (
            if (metric == BoardMetric.Level) stringResource(R.string.acct_metric_xp_value, grouped(row.totalXp)) else stringResource(R.string.xp_level_label, row.level)
            ) + (wornTitle(row.currentTitleId)?.let { " · $it" } ?: ""),
        figure = metric.format(row),
        isMe = isMe,
        equippedFrame = equippedFrame,
        crestId = row.crestId,
        onClick = { onOpenFriend(row.userId, row.displayName) },
    )
}

/**
 * The one board row: rank, avatar, name over a one-fact subline, the metric trailing. A row in
 * the signed-in lifter's own place carries a thin primary bar on its left and a faint tint, and
 * says "You" in the subline. The rank is InkMuted, except a first place, which takes the reward accent.
 */
@Composable
private fun BoardRow(
    rank: Int,
    userId: String,
    displayName: String,
    level: Int,
    titleId: String?,
    subline: String,
    figure: String,
    isMe: Boolean,
    equippedFrame: String?,
    crestId: String? = null,
    onClick: (() -> Unit)? = null,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .then(
                if (isMe) {
                    // Your own row wears the accent wash, so it is found at a glance, not by reading for "You".
                    Modifier
                        .background(IronvellumColors.AccentTint)
                        .drawBehind { drawRect(IronvellumColors.Emerald, size = Size(3.dp.toPx(), size.height)) }
                } else {
                    Modifier
                },
            )
            .then(if (onClick != null) Modifier.clickable(onClickLabel = UiText.themed(R.string.acct_open_folio_description, R.string.acct_open_folio_description__t).asString(), role = Role.Button, onClick = onClick) else Modifier)
            .heightIn(min = 56.dp)
            .padding(start = 12.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            rank.toString(),
            style = MaterialTheme.typography.labelLarge,
            color = if (rank <= 3) IronvellumColors.SovereignGold else IronvellumColors.InkMuted,
            modifier = Modifier.width(22.dp),
        )
        LifterAvatar(
            displayName = displayName,
            size = 36.dp,
            // The equipped crest frame is worn by the local lifter alone.
            frameId = if (isMe) equippedFrame else crestId,
            ring = if (isMe) AvatarRing.Own else AvatarRing.Iron,
        )
        Column(Modifier.weight(1f)) {
            Text(
                displayName.ifBlank { Words.lifter.c },
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = if (isMe) FontWeight.SemiBold else FontWeight.Medium,
                color = IronvellumColors.Ink,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                if (isMe) stringResource(R.string.acct_you_subline, subline) else subline,
                style = MaterialTheme.typography.bodySmall,
                color = IronvellumColors.InkMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Text(
            figure,
            maxLines = 2,
            textAlign = TextAlign.End,
            overflow = TextOverflow.Ellipsis,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
            color = IronvellumColors.Ink,
            modifier = Modifier.widthIn(max = 140.dp),
        )
    }
}

/** One choice in a picker: label over an optional subline, a muted [trailing] note and a check on the open one. */
@Composable
private fun ChoiceRow(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    subline: String? = null,
    trailing: String? = null,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .heightIn(min = ListRowHeight)
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                label,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                color = IronvellumColors.Ink,
            )
            if (subline != null) {
                Text(
                    subline,
                    style = MaterialTheme.typography.bodySmall,
                    color = IronvellumColors.InkMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (trailing != null) {
            Text(trailing, style = MaterialTheme.typography.labelMedium, color = IronvellumColors.InkMuted)
        }
        if (selected) {
            Icon(Icons.Filled.Check, contentDescription = stringResource(R.string.acct_selected_description), tint = IronvellumColors.Emerald, modifier = Modifier.size(20.dp))
        }
    }
}

/**
 * The chrome the muster and lift boards share: pull-to-refresh in the house
 * palette, the note line, and the truth banner stale rows owe. The training
 * board has no note or banner, so it keeps its own pull box.
 */
@Composable
private fun BoardScaffold(
    loading: Boolean,
    error: UiText?,
    note: String,
    onRefresh: () -> Unit,
    content: @Composable () -> Unit,
) {
    val pullState = remember { PullToRefreshState() }
    PullToRefreshBox(
        isRefreshing = loading,
        onRefresh = onRefresh,
        state = pullState,
        modifier = Modifier.fillMaxWidth(),
        indicator = {
            PullToRefreshDefaults.Indicator(
                state = pullState,
                isRefreshing = loading,
                modifier = Modifier.align(Alignment.TopCenter),
                containerColor = IronvellumColors.VaultHigh,
                color = IronvellumColors.EmeraldBright,
            )
        },
    ) {
        Column(Modifier.fillMaxWidth()) {
            Text(
                note,
                style = MaterialTheme.typography.bodySmall,
                color = IronvellumColors.InkMuted,
                modifier = Modifier.padding(bottom = 10.dp),
            )
            // Stale rows must still tell the truth about the last fetch.
            if (error != null) {
                SocialErrorBanner(Lines.standingsStale(error.asString()))
                Spacer(Modifier.height(10.dp))
            }
            content()
        }
    }
}

/** The muster roll board: banked essence rankings, deliberately separate from the training board. */
@Composable
private fun MusterBoard(
    ui: MusterBoardUi,
    myUserId: String?,
    equippedFrame: String?,
    onRefresh: () -> Unit,
) {
    when {
        ui.loading && ui.rows.isEmpty() -> LoadingLine()
        ui.rows.isEmpty() && ui.error != null -> MusterErrorPanel(ui.error?.asString(), onRefresh)
        ui.rows.isEmpty() -> MusterEmptyPanel(onRefresh)
        else -> BoardScaffold(
            loading = ui.loading,
            error = ui.error,
            note = Lines.veilBoardNote,
            onRefresh = onRefresh,
        ) {
            Column(Modifier.fillMaxWidth()) {
                ui.rows.forEachIndexed { index, row ->
                    InkDivider()
                    BoardRow(
                        rank = index + 1,
                        userId = row.userId,
                        displayName = row.displayName,
                        level = row.level,
                        titleId = row.currentTitleId,
                        subline = UiText.plural(R.plurals.always_acct_echoes_rate, row.shadows, row.shadows, formatRate(row.ratePerHour)).asString(),
                        figure = stringResource(R.string.always_acct_essence_value, formatEssence(row.essence)),
                        isMe = row.userId == myUserId,
                        equippedFrame = equippedFrame,
                        crestId = row.crestId,
                    )
                }
                InkDivider()
            }
        }
    }
}

/** The muster fetch failed with nothing to show: one muted line and one clean retry. */
@Composable
private fun MusterErrorPanel(message: String?, onRefresh: () -> Unit) {
    SocialStateRow(
        icon = Icons.Outlined.ErrorOutline,
        message = message ?: Lines.veilBoardUnread,
        actionLabel = stringResource(R.string.acct_retry_link),
        onAction = onRefresh,
    )
}

/** The muster board answered, but no lifter has banked essence yet. */
@Composable
private fun MusterEmptyPanel(onRefresh: () -> Unit) {
    SocialStateRow(
        icon = Icons.Outlined.EmojiEvents,
        message = Lines.noVeilEchoes,
        actionLabel = stringResource(R.string.acct_check_again_link),
        onAction = onRefresh,
    )
}

/** Thousands-separated essence, e.g. 12,480. */
private fun formatEssence(value: Long): String =
    "%,d".fmt(value)

/** Extraction rate as e.g. 218.2/h. */
private fun formatRate(ratePerHour: Double): String = Words.text(UiText.res(R.string.acct_rate_per_hour, ratePerHour))

/** Which slice of a lift board ranks: the best set of the last 7 days, or the best ever. */
private enum class LiftWindow(@StringRes private val labelRes: Int) {
    Week(R.string.acct_window_week),
    AllTime(R.string.acct_window_all_time),
    ;

    val label: String get() = Words.text(UiText.res(labelRes))
}

/** One lifter's place on one lift board; [step] is the tier step that ranked them, never a ratio. */
private typealias LiftStanding = BoardRanking.LiftStanding

/**
 * Ranks one lift for a window, best tier first. Ties share a rank (1, 1, 3) so
 * two lifters on the same tier are never ordered by an arbitrary name sort
 * that reads as one beating the other. WEEK drops lifters with no qualifying
 * set in the last 7 days rather than ranking their stale tier.
 */
private fun liftStandings(rows: List<LiftBoardRow>, lift: Lift, window: LiftWindow): List<LiftStanding> =
    BoardRanking.liftStandings(rows, lift, recent = window == LiftWindow.Week)

/** The lift boards: a Row that picks the lift, Week / All time, ranked by tier name only. */
@Composable
private fun LiftsBoard(
    ui: LiftsBoardUi,
    myUserId: String?,
    equippedFrame: String?,
    onRefresh: () -> Unit,
    onOpenFriend: (String, String) -> Unit,
) {
    var lift by rememberSaveable { mutableStateOf(Lift.entries.first()) }
    var window by rememberSaveable { mutableStateOf(LiftWindow.AllTime) }
    val standings = remember(ui.rows, lift, window) { liftStandings(ui.rows, lift, window) }

    when {
        ui.loading && ui.rows.isEmpty() -> LoadingLine()
        // Nothing to filter yet (e.g. the server is below schema 20): say why
        // and offer the retry, without controls that would act on no data.
        ui.rows.isEmpty() && ui.error != null -> {
            SocialErrorBanner(ui.error.asString())
            SocialRefreshLink(onClick = onRefresh, label = stringResource(R.string.acct_retry_link))
        }
        else -> BoardScaffold(
            loading = ui.loading,
            error = ui.error,
            note = UiText.themed(R.string.acct_lifts_note, R.string.acct_lifts_note__t).asString(),
            onRefresh = onRefresh,
        ) {
            LiftPicker(
                selected = lift,
                rankedCount = { liftStandings(ui.rows, it, window).size },
                onPick = { lift = it },
            )
            InkDivider()
            Spacer(Modifier.height(12.dp))
            InkSegmented(
                options = LiftWindow.entries.map { it to it.label },
                selected = window,
                onPick = { window = it },
            )
            Spacer(Modifier.height(12.dp))
            if (standings.isEmpty()) {
                LiftEmptyPanel(onRefresh)
            } else {
                Column(Modifier.fillMaxWidth()) {
                    standings.forEachIndexed { index, standing ->
                        InkDivider()
                        val row = standing.row
                        BoardRow(
                            rank = standing.rank,
                            userId = row.userId,
                            displayName = row.displayName,
                            level = row.level,
                            titleId = row.currentTitleId,
                            subline = LiftBoards.stepDetail(row.lift, standing.step) ?: stringResource(R.string.xp_level_label, row.level),
                            figure = LiftBoards.stepLabel(row.lift, standing.step),
                            isMe = row.userId == myUserId,
                            equippedFrame = equippedFrame,
                            crestId = row.crestId,
                            onClick = { onOpenFriend(row.userId, row.displayName) },
                        )
                    }
                    InkDivider()
                }
            }
        }
    }
}

/**
 * One Row naming the current board; tapping it opens the shared picker
 * sheet, grouped Pull / Push / Static / Legs / Barbell and searchable by
 * board or rung name ("fl" finds the front lever board). Each row says how
 * many lifters it ranks, so an empty board is visible before it is opened.
 */
@Composable
private fun LiftPicker(
    selected: Lift,
    rankedCount: (Lift) -> Int,
    onPick: (Lift) -> Unit,
) {
    var open by remember { mutableStateOf(false) }
    ListRow(
        label = selected.label,
        subline = selected.group.label,
        onClickLabel = UiText.themed(R.string.acct_board_choose, R.string.acct_board_choose__t).asString(),
        onClick = { open = true },
    )
    if (!open) return

    var query by remember { mutableStateOf("") }
    val matches = Lift.entries.mapNotNull { lift ->
        val names = listOf(lift.label) + LiftBoards.rungs(lift).map { it.exercise }
        names.mapNotNull { ExerciseSearch.rank(it, query) }.minOrNull()?.let { lift to it }
    }
    // Board order within a group is progression order; a query re-sorts by how well it matched.
    val shown = if (query.isBlank()) matches.map { it.first } else matches.sortedBy { it.second }.map { it.first }
    InkPickerSheet(
        title = UiText.themed(R.string.acct_board_choose, R.string.acct_board_choose__t).asString(),
        onDismiss = { open = false },
        query = query,
        onQueryChange = { query = it },
        searchLabel = UiText.themed(R.string.acct_board_search, R.string.acct_board_search__t).asString(),
        count = shown.size,
        countLabel = { n -> UiText.themedPlural(R.plurals.acct_boards_count, R.plurals.acct_boards_count__t, n).asString() },
    ) {
        LiftGroup.entries.forEach { group ->
            val inGroup = shown.filter { it.group == group }
            if (inGroup.isEmpty()) return@forEach
            item(key = "group-${group.name}") { PickerSectionHeader(group.label.uppercase()) }
            inGroup.forEach { lift ->
                item(key = lift.wire) {
                    BoardPickerRow(lift, lift == selected, rankedCount(lift)) {
                        open = false
                        onPick(lift)
                    }
                }
            }
        }
    }
}

@Composable
private fun BoardPickerRow(lift: Lift, isSelected: Boolean, ranked: Int, onClick: () -> Unit) {
    val rungs = LiftBoards.rungs(lift)
    val detail = if (rungs.isEmpty()) {
        UiText.themed(R.string.acct_lift_bodyweight, R.string.acct_lift_bodyweight__t).asString()
    } else {
        UiText.themedPlural(
            R.plurals.acct_lift_rungs,
            R.plurals.acct_lift_rungs__t,
            rungs.size,
            rungs.size,
            rungs.first().exercise,
            rungs.last().exercise,
        ).asString()
    }
    ChoiceRow(
        label = lift.label,
        selected = isSelected,
        onClick = onClick,
        subline = detail,
        trailing = if (ranked == 0) stringResource(R.string.acct_lift_none_ranked) else UiText.plural(R.plurals.acct_lift_ranked, ranked).asString(),
    )
}

/** The board answered, but nobody is ranked on it in this window. */
@Composable
private fun LiftEmptyPanel(onRefresh: () -> Unit) {
    SocialStateRow(
        icon = Icons.Outlined.EmojiEvents,
        message = Lines.claimStanding,
        actionLabel = stringResource(R.string.acct_check_again_link),
        onAction = onRefresh,
    )
}
