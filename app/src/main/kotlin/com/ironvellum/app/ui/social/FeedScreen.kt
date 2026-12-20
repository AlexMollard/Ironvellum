package com.ironvellum.app.ui.social

import com.ironvellum.app.domain.fmt
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.ui.layout.layout
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material.icons.outlined.MilitaryTech
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.FitnessCenter
import androidx.compose.material.icons.outlined.PersonAdd
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.compose.ui.res.stringResource
import com.ironvellum.app.R
import com.ironvellum.app.ui.asString
import com.ironvellum.app.data.Lines
import com.ironvellum.app.data.Repository
import com.ironvellum.app.data.Units
import com.ironvellum.app.data.Words
import com.ironvellum.app.data.reasonText
import com.ironvellum.app.data.cloud.Cloud
import com.ironvellum.app.data.cloud.CloudSync
import com.ironvellum.app.data.cloud.FeedEntry
import com.ironvellum.app.data.cloud.FriendRow
import com.ironvellum.app.data.cloud.Reaction
import com.ironvellum.app.domain.Distances
import com.ironvellum.app.domain.ExerciseArtIndex
import com.ironvellum.app.ui.components.ExerciseDrawing
import com.ironvellum.app.domain.Titles
import com.ironvellum.app.domain.UiText
import com.ironvellum.app.ui.components.InkChip
import com.ironvellum.app.ui.components.IronvellumButton
import com.ironvellum.app.ui.components.InkDivider
import com.ironvellum.app.ui.components.selectedUnderline
import com.ironvellum.app.ui.components.InkPanel
import com.ironvellum.app.ui.components.formatDate
import com.ironvellum.app.ui.ironvellumAccount
import com.ironvellum.app.ui.ironvellumCloudSync
import com.ironvellum.app.ui.ironvellumRepository
import com.ironvellum.app.ui.theme.ChakraPetch
import com.ironvellum.app.ui.theme.IronvellumColors
import java.time.Instant
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import java.util.Locale
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.isActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Snapshot of the public board: state, entries, paging cursor, and refresh state. */
data class FeedUi(
    // Snapshot for ViewModel logic; SocialScreen collects Cloud.config so a
    // backend switch redraws without a restart.
    val configured: Boolean = Cloud.config.value != null,
    val signedIn: Boolean = false,
    val myUserId: String? = null,
    val entries: List<FeedEntry> = emptyList(),
    val loading: Boolean = false,
    val loadingMore: Boolean = false,
    /** True once a page came back short of the limit — the board's end is reached. */
    val exhausted: Boolean = false,
    val error: UiText? = null,
    /** Last page fetch failed, scoped to paging so one flaky page never blocks the board. */
    val pagingError: UiText? = null,
    /** Ally rows for ADD ALLY buttons; fetched with the feed, never per card. */
    val friends: Map<String, FriendRow> = emptyMap(),
    /** Optimistically-sent ally requests, settled from the server once it answers. */
    val requestedAlly: Set<String> = emptySet(),
    /** A sent ally request that the server refused; null once the next attempt starts. */
    val allyError: UiText? = null,
    /** Per-card reaction failures; keyed by sessionId so the message sits on the tapped card. */
    val reactionErrors: Map<String, UiText> = emptyMap(),
)

internal interface FeedGateway {
    val owners: Flow<SocialOwner>
    fun owner(): SocialOwner
    suspend fun cachedFeed(): List<FeedEntry>? = null
    suspend fun feed(limit: Int, beforeMs: Long? = null, force: Boolean = false): Result<List<FeedEntry>>
    suspend fun friends(force: Boolean): Result<List<FriendRow>>
    suspend fun react(sessionId: String, reaction: Reaction?): Result<Unit>
    suspend fun requestFriendById(userId: String): Result<Unit>
}

private class CloudFeedGateway(
    private val cloud: CloudSync,
    private val accounts: com.ironvellum.app.data.cloud.AccountRepository,
) : FeedGateway {
    override fun owner() = currentSocialOwner(accounts.account.value?.userId)
    override val owners = socialOwners(accounts.account.map { it?.userId }) { accounts.account.value?.userId }
    override suspend fun cachedFeed() = cloud.cachedFeed()
    override suspend fun feed(limit: Int, beforeMs: Long?, force: Boolean) = cloud.feed(limit, beforeMs, force)
    override suspend fun friends(force: Boolean) = cloud.friends(force)
    override suspend fun react(sessionId: String, reaction: Reaction?) = cloud.react(sessionId, reaction)
    override suspend fun requestFriendById(userId: String) = cloud.requestFriendById(userId)
}

class FeedViewModel internal constructor(
    private val gateway: FeedGateway,
    frame: Flow<String?>,
    private val pageSize: Int = 10,
) : ViewModel() {
    constructor(
        cloudSync: CloudSync,
        accountRepo: com.ironvellum.app.data.cloud.AccountRepository,
        repo: Repository,
        pageSize: Int = 10,
    ) : this(CloudFeedGateway(cloudSync, accountRepo), repo.observeEquippedFrame(), pageSize) {
        viewModelScope.launch {
            accountRepo.account.collect { account ->
                if (account != null && !account.profileLoaded) accountRepo.refreshProfile()
            }
        }
    }

    val equippedFrame: StateFlow<String?> = frame.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
    private var owner = gateway.owner()
    private var requests = requestScope()
    private val _ui = MutableStateFlow(initialUi(owner))
    val ui = _ui.asStateFlow()
    private var oldestMs: Long? = null
    private var generation = 0L
    private var pageJob: Job? = null
    private val reactionCallsInFlight = mutableSetOf<String>()
    private val reactionOverrides = mutableMapOf<String, Reaction?>()
    private val reactionBaselines = mutableMapOf<String, FeedEntry>()

    private fun initialUi(owner: SocialOwner) = FeedUi(
        configured = owner.backend != null, signedIn = owner.userId != null, myUserId = owner.userId,
    )
    private fun requestScope() = CoroutineScope(
        viewModelScope.coroutineContext + SupervisorJob(viewModelScope.coroutineContext[Job]),
    )
    private fun current(expected: SocialOwner, scope: CoroutineScope) =
        requests === scope && owner == expected && gateway.owner() == expected
    private fun Throwable.reason(): UiText = reasonText(UiText.res(R.string.feed_unknown_failure))

    private fun refreshOwner(): Boolean {
        val next = gateway.owner()
        if (next == owner) return false
        owner = next
        requests.cancel()
        requests = requestScope()
        generation++
        pageJob = null
        oldestMs = null
        reactionCallsInFlight.clear()
        reactionOverrides.clear()
        reactionBaselines.clear()
        _ui.value = initialUi(next)
        return true
    }

    init {
        viewModelScope.launch {
            gateway.owners.collect {
                if (refreshOwner() && owner.userId != null) load()
            }
        }
        if (owner.userId != null) load()
    }

    fun load(force: Boolean = false) {
        refreshOwner()
        if (owner.userId == null) return
        val expected = owner
        val scope = requests
        val readGeneration = ++generation
        pageJob?.cancel()
        pageJob = null
        reactionOverrides.keys.retainAll(reactionCallsInFlight)
        _ui.value = _ui.value.copy(loading = true, loadingMore = false, error = null, pagingError = null)
        scope.launch {
            try {
                val cached = gateway.cachedFeed()
                if (!current(expected, scope) || generation != readGeneration) return@launch
                if (_ui.value.entries.isEmpty() && cached != null) {
                    oldestMs = cached.mapNotNull { it.completedAtMs }.minOrNull()
                    _ui.value = _ui.value.copy(entries = cached, exhausted = cached.size < pageSize)
                }
                val page = gateway.feed(limit = pageSize, force = force).getOrThrow()
                if (!current(expected, scope) || generation != readGeneration) return@launch
                oldestMs = page.mapNotNull { it.completedAtMs }.minOrNull()
                page.forEach { entry ->
                    if (entry.sessionId in reactionCallsInFlight) reactionBaselines[entry.sessionId] = entry
                }
                val entries = if (reactionOverrides.isEmpty()) page else page.map { entry ->
                    if (reactionOverrides.containsKey(entry.sessionId)) entry.withReaction(reactionOverrides[entry.sessionId]) else entry
                }
                _ui.value = _ui.value.copy(entries = entries, exhausted = page.size < pageSize)
                _ui.value = _ui.value.copy(loading = false)
                gateway.friends(force).onSuccess { rows ->
                    if (current(expected, scope) && generation == readGeneration) {
                        _ui.value = _ui.value.copy(friends = rows.associateBy { it.userId })
                    }
                }
            } catch (error: CancellationException) {
                if (current(expected, scope) && generation == readGeneration && scope.isActive)
                    _ui.value = _ui.value.copy(error = UiText.res(R.string.feed_unknown_failure))
                throw error
            } catch (error: Exception) {
                if (current(expected, scope) && generation == readGeneration) _ui.value = _ui.value.copy(error = error.reason())
            } finally {
                if (current(expected, scope) && generation == readGeneration) _ui.value = _ui.value.copy(loading = false)
            }
        }
    }

    fun react(entry: FeedEntry, reaction: Reaction?) {
        if (refreshOwner()) { load(); return }
        if (owner.userId == null || entry.sessionId in reactionCallsInFlight) return
        val before = _ui.value.entries.firstOrNull { it.sessionId == entry.sessionId } ?: return
        if (before.myReaction == reaction) return
        val expected = owner
        val scope = requests
        val hadOverride = reactionOverrides.containsKey(entry.sessionId)
        val previousOverride = reactionOverrides[entry.sessionId]
        reactionBaselines[entry.sessionId] = before
        reactionCallsInFlight += entry.sessionId
        reactionOverrides[entry.sessionId] = reaction
        _ui.value = _ui.value.copy(reactionErrors = _ui.value.reactionErrors - entry.sessionId)
        replaceEntry(entry.sessionId) { it.withReaction(reaction) }
        scope.launch {
            try {
                gateway.react(entry.sessionId, reaction).getOrThrow()
            } catch (error: CancellationException) {
                if (current(expected, scope) && scope.isActive) {
                    if (hadOverride) reactionOverrides[entry.sessionId] = previousOverride else reactionOverrides.remove(entry.sessionId)
                    replaceEntry(entry.sessionId) { current ->
                        val baseline = reactionBaselines[entry.sessionId] ?: before
                        current.copy(myReaction = baseline.myReaction, likedByMe = baseline.likedByMe, reactions = baseline.reactions, likeCount = baseline.likeCount)
                    }
                    _ui.value = _ui.value.copy(reactionErrors = _ui.value.reactionErrors + (entry.sessionId to UiText.res(R.string.feed_unknown_failure)))
                }
                throw error
            } catch (error: Exception) {
                if (current(expected, scope)) {
                    if (hadOverride) reactionOverrides[entry.sessionId] = previousOverride else reactionOverrides.remove(entry.sessionId)
                    replaceEntry(entry.sessionId) { current ->
                        val baseline = reactionBaselines[entry.sessionId] ?: before
                        current.copy(myReaction = baseline.myReaction, likedByMe = baseline.likedByMe, reactions = baseline.reactions, likeCount = baseline.likeCount)
                    }
                    _ui.value = _ui.value.copy(reactionErrors = _ui.value.reactionErrors + (entry.sessionId to error.reason()))
                }
            } finally {
                if (current(expected, scope)) {
                    reactionCallsInFlight -= entry.sessionId
                    reactionBaselines.remove(entry.sessionId)
                }
            }
        }
    }

    private fun replaceEntry(sessionId: String, change: (FeedEntry) -> FeedEntry) {
        _ui.value = _ui.value.copy(entries = _ui.value.entries.map { if (it.sessionId == sessionId) change(it) else it })
    }

    fun addAlly(userId: String) {
        if (refreshOwner()) { load(); return }
        if (owner.userId == null || userId in _ui.value.friends || userId in _ui.value.requestedAlly) return
        val expected = owner
        val scope = requests
        _ui.value = _ui.value.copy(requestedAlly = _ui.value.requestedAlly + userId, allyError = null)
        scope.launch {
            try {
                gateway.requestFriendById(userId).getOrThrow()
                if (!current(expected, scope)) return@launch
                gateway.friends(true).onSuccess { rows ->
                    if (current(expected, scope)) _ui.value = _ui.value.copy(friends = rows.associateBy { it.userId })
                }
            } catch (error: CancellationException) {
                if (current(expected, scope) && scope.isActive) _ui.value = _ui.value.copy(
                    requestedAlly = _ui.value.requestedAlly - userId,
                    allyError = UiText.res(R.string.feed_unknown_failure),
                )
                throw error
            } catch (error: Exception) {
                if (current(expected, scope)) _ui.value = _ui.value.copy(
                    requestedAlly = _ui.value.requestedAlly - userId, allyError = error.reason(),
                )
            }
        }
    }

    fun loadMore() {
        if (refreshOwner()) { load(); return }
        val currentUi = _ui.value
        if (owner.userId == null || currentUi.loading || currentUi.loadingMore || currentUi.exhausted) return
        val cursor = oldestMs ?: return
        val expected = owner
        val scope = requests
        val readGeneration = generation
        _ui.value = currentUi.copy(loadingMore = true, pagingError = null)
        pageJob = scope.launch {
            try {
                val page = gateway.feed(limit = pageSize, beforeMs = cursor).getOrThrow()
                if (!current(expected, scope) || generation != readGeneration) return@launch
                page.forEach { entry ->
                    if (entry.sessionId in reactionCallsInFlight) reactionBaselines[entry.sessionId] = entry
                }
                val known = _ui.value.entries.map { it.sessionId }.toSet()
                val additions = page.mapNotNull { entry ->
                    when {
                        entry.sessionId in known -> null
                        reactionOverrides.containsKey(entry.sessionId) -> entry.withReaction(reactionOverrides[entry.sessionId])
                        else -> entry
                    }
                }
                _ui.value = _ui.value.copy(
                    entries = _ui.value.entries + additions,
                    exhausted = page.size < pageSize,
                )
                page.mapNotNull { it.completedAtMs }.minOrNull()?.let { oldestMs = it }
            } catch (error: CancellationException) {
                if (current(expected, scope) && generation == readGeneration && scope.isActive)
                    _ui.value = _ui.value.copy(pagingError = UiText.res(R.string.feed_unknown_failure))
                throw error
            } catch (error: Exception) {
                if (current(expected, scope) && generation == readGeneration) _ui.value = _ui.value.copy(pagingError = error.reason())
            } finally {
                if (current(expected, scope) && generation == readGeneration) _ui.value = _ui.value.copy(loadingMore = false)
            }
        }
    }
}

@Composable
fun FeedScreen(
    onOpenLifter: (userId: String, displayName: String) -> Unit,
    onOpenComments: (sessionId: String, ownerId: String, headline: String) -> Unit,
    viewModel: FeedViewModel = viewModel(
        factory = viewModelFactory {
            initializer { FeedViewModel(ironvellumCloudSync(), ironvellumAccount(), ironvellumRepository()) }
        },
    ),
    onFindFriend: (() -> Unit)? = null,
) {
    val ui by viewModel.ui.collectAsStateWithLifecycle()
    val equippedFrame by viewModel.equippedFrame.collectAsStateWithLifecycle()

    // SocialScreen owns the margins, the top gap and the signed-out screen, so
    // every tab starts its content at the same spot under the pills.
    Column(Modifier.fillMaxSize()) {
        val err = ui.error?.asString()
        when {
            ui.loading && ui.entries.isEmpty() -> LoadingPanel()
            ui.entries.isEmpty() && err != null -> ErrorPanel(err, onRetry = { viewModel.load(force = true) })
            ui.entries.isEmpty() -> EmptyFeed(onRefresh = { viewModel.load(force = true) }, onFindFriend = onFindFriend.takeIf { ui.exhausted })
            else -> {
                // A failed refresh must not hide behind yesterday's rows: the
                // banner rides above the list, rows stay in place.
                if (ui.error != null) {
                    SocialErrorBanner(Lines.feedStale(err.orEmpty()))
                    Spacer(Modifier.height(10.dp))
                }
                ui.allyError?.let {
                    SocialErrorBanner(UiText.themed(R.string.feed_ally_request_failed, R.string.feed_ally_request_failed__t, it).asString())
                    Spacer(Modifier.height(10.dp))
                }
                Feed(
                    ui,
                    onRefresh = { viewModel.load(force = true) },
                    onLoadMore = viewModel::loadMore,
                    onOpenLifter = onOpenLifter,
                    onReact = viewModel::react,
                    onOpenComments = { entry -> onOpenComments(entry.sessionId, entry.userId, entry.headline()) },
                    onAddAlly = viewModel::addAlly,
                    equippedFrame = equippedFrame,
                )
            }
        }
        Spacer(Modifier.height(28.dp))
    }
}

@Composable
private fun LoadingPanel() {
    SocialStateRow(
        icon = Icons.Outlined.Schedule,
        message = UiText.themed(R.string.feed_loading, R.string.feed_loading__t).asString(),
    )
}

@Composable
private fun EmptyFeed(onRefresh: () -> Unit, onFindFriend: (() -> Unit)?) {
    SocialStateRow(
        icon = Icons.Outlined.PersonAdd,
        message = UiText.themed(R.string.feed_empty, R.string.feed_empty__t).asString(),
        actionLabel = stringResource(R.string.feed_check_again),
        onAction = onRefresh,
    )
    onFindFriend?.let {
        InkChip(label = UiText.themed(R.string.social_find_friend, R.string.social_find_friend__t).asString(), icon = Icons.Outlined.PersonAdd, onClick = it)
    }
}

/**
 * Compact failure note over stale rows — never a dialog, never displacing the
 * list. Shared with the inbox and comments so a refusal reads the same everywhere.
 */
@Composable
internal fun SocialErrorBanner(message: String) {
    // One DangerRed line: no box, no border. Callers that can retry put a
    // SocialRefreshLink ("Try again") right under it.
    Text(
        message,
        style = MaterialTheme.typography.bodySmall,
        color = IronvellumColors.DangerRed,
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun ErrorPanel(reason: String, onRetry: () -> Unit) {
    // A load failure, not a refused send: say what failed, why, and that training does not depend on it.
    SocialStateRow(
        icon = Icons.Outlined.ErrorOutline,
        title = UiText.themed(R.string.feed_load_error_title, R.string.feed_load_error_title__t).asString(),
        message = reason + "\n" + stringResource(R.string.social_offline_note),
        actionLabel = stringResource(R.string.feed_try_again),
        onAction = onRetry,
        primaryAction = true,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun Feed(
    ui: FeedUi,
    onRefresh: () -> Unit,
    onLoadMore: () -> Unit,
    onOpenLifter: (String, String) -> Unit,
    onReact: (FeedEntry, Reaction?) -> Unit,
    onOpenComments: (FeedEntry) -> Unit,
    onAddAlly: (String) -> Unit,
    equippedFrame: String?,
) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            UiText.themed(R.string.feed_header, R.string.feed_header__t).asString(),
            style = MaterialTheme.typography.labelMedium,
            fontFamily = ChakraPetch,
            color = IronvellumColors.InkMuted,
            modifier = Modifier.weight(1f),
        )
    }
    Spacer(Modifier.height(10.dp))

    val listState = rememberLazyListState()
    val pullState = rememberPullToRefreshState()
    // One trigger at the tail: near the last item, ask for the next page; the
    // VM's guards make repeated triggers harmless.
    val nearEnd by remember {
        derivedStateOf {
            val last = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: -1
            last >= listState.layoutInfo.totalItemsCount - 3 && listState.layoutInfo.totalItemsCount > 0
        }
    }
    // Keyed on the item count too: if an appended page still leaves the last
    // visible item within 3 of the end, `nearEnd` alone would never re-fire and
    // paging would stall. The VM's loadingMore guard keeps this one request.
    LaunchedEffect(nearEnd, ui.entries.size) {
        if (nearEnd) onLoadMore()
    }

    // Swipe-down is the idiom people expect from a feed; the explicit control
    // survives only in the empty/error states, where there is no list to pull.
    PullToRefreshBox(
        isRefreshing = ui.loading,
        onRefresh = onRefresh,
        modifier = Modifier.fillMaxSize(),
        indicator = {
            PullToRefreshDefaults.Indicator(
                state = pullState,
                isRefreshing = ui.loading,
                modifier = Modifier.align(Alignment.TopCenter),
                containerColor = IronvellumColors.Vault,
                color = IronvellumColors.EmeraldBright,
            )
        },
        state = pullState,
    ) {
        LazyColumn(state = listState) {
        items(ui.entries, key = { it.sessionId }) { entry ->
            FeedCard(
                entry = entry,
                isMe = entry.userId == ui.myUserId,
                equippedFrame = equippedFrame,
                ally = allyStateFor(entry.userId, ui),
                onOpenLifter = onOpenLifter,
                onReact = onReact,
                onOpenComments = onOpenComments,
                reactionError = ui.reactionErrors[entry.sessionId],
                onAddAlly = onAddAlly,
            )
        }
        if (ui.pagingError != null) {
            item(key = "paging-error") {
                Text(
                    UiText.themed(R.string.feed_paging_error, R.string.feed_paging_error__t).asString(),
                    style = MaterialTheme.typography.bodySmall,
                    fontFamily = ChakraPetch,
                    color = IronvellumColors.DangerRed,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp),
                )
            }
        }
        if (ui.loadingMore) {
            item(key = "loading-more") {
                Text(
                    UiText.themed(R.string.feed_loading_more, R.string.feed_loading_more__t).asString(),
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = ChakraPetch,
                    color = IronvellumColors.InkMuted,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp),
                )
            }
        }
        if (ui.exhausted) {
            item(key = "end") {
                Text(
                    UiText.themed(R.string.feed_end, R.string.feed_end__t).asString(),
                    style = MaterialTheme.typography.bodySmall,
                    fontFamily = ChakraPetch,
                    color = IronvellumColors.InkMuted,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp),
                )
            }
        }
        }
    }
}
internal enum class AllyState { None, Pending, Incoming, Ally }

/** Resolve a lifter's ally button state from the cached friends rows plus optimistic requests. */
private fun allyStateFor(userId: String, ui: FeedUi): AllyState {
    val row = ui.friends[userId] ?: return if (userId in ui.requestedAlly) AllyState.Pending else AllyState.None
    return when {
        row.accepted -> AllyState.Ally
        row.incoming -> AllyState.Incoming
        else -> AllyState.Pending // a row we requested and they have not accepted yet
    }
}
@Composable
private fun FeedCard(
    entry: FeedEntry,
    isMe: Boolean,
    equippedFrame: String?,
    ally: AllyState,
    reactionError: UiText?,
    onOpenLifter: (String, String) -> Unit,
    onReact: (FeedEntry, Reaction?) -> Unit,
    onOpenComments: (FeedEntry) -> Unit,
    onAddAlly: (String) -> Unit,
) {
    // A plain row between rules, not a card. The whole row opens the workout: the identity row, chips
    // and ally chip keep their own clickables, which consume the tap first.
    Column(Modifier.fillMaxWidth().clickable(role = Role.Button) { onOpenComments(entry) }.padding(top = 12.dp)) {
        Column {
            // Identity header carries only the LV chip, so the worn title keeps a
            // wide column and sits directly under the name. The ally control is
            // bulky, so it rides the action row at the card's foot instead.
            IdentityRow(
                displayName = entry.displayName,
                userId = entry.userId,
                wornTitle = Titles.displayName(entry.currentTitleId),
                level = entry.level,
                size = IdentitySize.Card,
                isMe = isMe,
                frameId = if (isMe) equippedFrame else entry.crestId,
                trailing = entry.completedAtMs?.let { ms ->
                    {
                        Text(
                            relativeTime(ms),
                            style = MaterialTheme.typography.labelMedium,
                            fontFamily = ChakraPetch,
                            color = IronvellumColors.InkMuted,
                            maxLines = 1,
                        )
                    }
                },
                onClick = { onOpenLifter(entry.userId, entry.displayName) },
            )
            // The movement's drawing sits beside the title block, as in the proposal; a movement with no
            // drawing leaves the text the full width rather than an empty slot.
            val art = entry.topMovements?.substringBefore(" · ")?.let { ExerciseArtIndex.forName(it) }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(Modifier.weight(1f)) {
            // User-authored title, falling back to the drill label when untitled.
            if (entry.title.isNotBlank() || entry.label.isNotBlank()) {
                Spacer(Modifier.height(8.dp))
                Text(
                    entry.title.ifBlank { entry.label },
                    style = MaterialTheme.typography.titleMedium,
                    fontFamily = ChakraPetch,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = IronvellumColors.Ink,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            if (entry.note.isNotBlank()) {
                Spacer(Modifier.height(3.dp))
                Text(
                    entry.note,
                    style = MaterialTheme.typography.bodySmall,
                    fontSize = 13.sp,
                    lineHeight = 18.sp,
                    color = IronvellumColors.InkMuted,
                    maxLines = 6,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            MovementLine(entry)

            Spacer(Modifier.height(10.dp))
            StatLine(entry)

            // An amended workout says so, or an ally who saw it before is left wondering why the figures moved.
            entry.completedAtMs?.takeIf { entry.editedAtMs != null }?.let { ms ->
                Spacer(Modifier.height(4.dp))
                Text(
                    stringResource(R.string.feed_stamp_amended, stamp(ms)),
                    style = MaterialTheme.typography.labelMedium,
                    fontFamily = ChakraPetch,
                    color = IronvellumColors.InkMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            }
            if (art != null) ExerciseDrawing(art, Modifier.size(64.dp))
            }

            Spacer(Modifier.height(4.dp))
            Row(
                // The buttons carry 8dp of padding; pull them left so the icons line up with the text.
                Modifier
                    .layout { measurable, constraints ->
                        val pull = 8.dp.roundToPx()
                        val placeable = measurable.measure(constraints.copy(maxWidth = constraints.maxWidth + pull))
                        layout(constraints.maxWidth, placeable.height) { placeable.place(-pull, 0) }
                    }
                    .fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ReactionChoices(entry.myReaction, entry.reactions) { chosen -> onReact(entry, chosen) }
            }
            // Named reactions fill the first row; comments and the ally offer take the second.
            Row(
                Modifier
                    .layout { measurable, constraints ->
                        val pull = 8.dp.roundToPx()
                        val placeable = measurable.measure(constraints.copy(maxWidth = constraints.maxWidth + pull))
                        layout(constraints.maxWidth, placeable.height) { placeable.place(-pull, 0) }
                    }
                    .fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CountButton(
                    icon = Icons.Outlined.ChatBubbleOutline,
                    iconDescription = Words.remark.cpl,
                    count = entry.commentCount.takeIf { it > 0 },
                    lit = false,
                    onClick = { onOpenComments(entry) },
                    label = Words.remark.cpl,
                )
                Spacer(Modifier.weight(1f))
                if (!isMe) {
                    // The one offer is a chip; a settled state is plain muted text.
                    when (ally) {
                        AllyState.None -> SocialRefreshLink(
                            onClick = { onAddAlly(entry.userId) },
                            label = UiText.themed(R.string.feed_add_ally_button, R.string.feed_add_ally_button__t).asString(),
                        )
                        AllyState.Pending, AllyState.Incoming -> AllyNote(stringResource(R.string.feed_ally_pending))
                        AllyState.Ally -> AllyNote(Words.ally.c)
                    }
                }
            }
            if (entry.likeCount > entry.reactions.values.sum()) {
                Text(
                    stringResource(R.string.feed_reactions_total, entry.likeCount),
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = ChakraPetch,
                    color = IronvellumColors.InkMuted,
                )
            }
            // The failure line takes space only while there is a failure: an empty
            // reserved strip left a blank band under every card.
            if (reactionError != null) {
                Text(
                    UiText.themed(R.string.feed_reaction_error, R.string.feed_reaction_error__t, reactionError).asString(),
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = ChakraPetch,
                    color = IronvellumColors.DangerRed,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(vertical = 4.dp),
                )
            }
        }
        InkDivider()
    }
}

/** A compact icon and count; reactions expose their selected state. */
@Composable
private fun CountButton(
    icon: ImageVector,
    iconDescription: String,
    count: Int?,
    lit: Boolean,
    onClick: () -> Unit,
    selected: Boolean? = null,
    /** Shown beside the icon, so a glyph is never the only clue; the icon then stays silent. */
    label: String? = null,
) {
    val tint = if (lit) IronvellumColors.Ink else IronvellumColors.InkMuted
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier
            .heightIn(min = 48.dp)
            .widthIn(min = 48.dp)
            .selectedUnderline(lit)
            .clip(MaterialTheme.shapes.extraSmall)
            .then(if (selected != null) Modifier.selectable(selected = selected, role = Role.RadioButton, onClick = onClick) else Modifier.clickable(role = Role.Button) { onClick() })
            .padding(horizontal = 8.dp),
    ) {
        Icon(icon, contentDescription = if (label == null) iconDescription else null, tint = tint, modifier = Modifier.size(18.dp))
        if (label != null) {
            Text(label, style = MaterialTheme.typography.labelMedium, fontFamily = ChakraPetch, color = tint, maxLines = 1, softWrap = false)
        }
        if (count != null) {
            Text(
                "$count",
                style = MaterialTheme.typography.labelMedium,
                fontFamily = ChakraPetch,
                fontWeight = FontWeight.SemiBold,
                color = tint,
                maxLines = 1,
                softWrap = false,
            )
        }
    }
}

/** A settled ally state beside the action buttons: muted text, no outline, no tap. */
@Composable
private fun AllyNote(label: String) {
    Text(
        label,
        style = MaterialTheme.typography.labelMedium,
        fontFamily = ChakraPetch,
        color = IronvellumColors.InkMuted,
        modifier = Modifier.padding(end = 8.dp),
    )
}

@Composable
private fun ReactionChoices(current: Reaction?, counts: Map<Reaction, Int>?, onPick: (Reaction?) -> Unit) {
    Row(Modifier.selectableGroup(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Reaction.entries.forEach { reaction ->
            val selected = current == reaction
            CountButton(
                icon = reaction.glyph(),
                iconDescription = reaction.displayName(),
                label = reaction.displayName(),
                // A zero is noise: the named button is still the tap target.
                count = counts?.get(reaction)?.takeIf { it > 0 },
                lit = selected,
                selected = selected,
                // Tapping the lit reaction again takes it back, so there is no separate remove link.
                onClick = { onPick(if (selected) null else reaction) },
            )
        }
    }
}

@Composable
internal fun ReactionPicker(current: Reaction?, counts: Map<Reaction, Int>?, onPick: (Reaction?) -> Unit) {
    ReactionChoices(current, counts, onPick)
}

/** One glyph per reaction, shared by the feed, the likers list and the inbox. */
internal fun Reaction.glyph(): ImageVector = when (this) {
    Reaction.SALUTE -> Icons.Outlined.MilitaryTech
    Reaction.IRON -> Icons.Outlined.FitnessCenter
    Reaction.FLAME -> Icons.Outlined.LocalFireDepartment
}

internal fun Reaction.displayName(): String = Words.text(
    UiText.res(
        when (this) {
            Reaction.SALUTE -> R.string.feed_reaction_honour
            Reaction.IRON -> R.string.feed_reaction_iron
            Reaction.FLAME -> R.string.feed_reaction_flame
        },
    ),
)

/** What a workout is called on the comments screen and in the inbox. */
internal fun FeedEntry.headline(): String = title.ifBlank { label }.ifBlank { Words.trial.c }

/**
 * The entry as it reads once [next] replaces the lifter's reaction. like_count
 * stays the total of every kind, so it moves only when a reaction appears or
 * disappears — switching kind moves the per-kind counts, never the total.
 */
private fun FeedEntry.withReaction(next: Reaction?): FeedEntry {
    val previous = myReaction
    val counts = reactions.toMutableMap()
    if (previous != null) {
        val left = (counts[previous] ?: 0) - 1
        if (left > 0) counts[previous] = left else counts.remove(previous)
    }
    if (next != null) counts[next] = (counts[next] ?: 0) + 1
    val delta = (if (next != null) 1 else 0) - (if (likedByMe) 1 else 0)
    return copy(
        myReaction = next,
        likedByMe = next != null,
        reactions = counts,
        likeCount = (likeCount + delta).coerceAtLeast(0),
    )
}

/**
 * One line of figures: "12 sets · 96 reps · +140 XP". XP is the only gold on the card, as earned.
 * The middle figure follows whichever figure the trial's payload actually carries.
 */
@Composable
private fun StatLine(entry: FeedEntry) {
    val measures = buildList {
        if (entry.repsDone > 0) add(UiText.plural(R.plurals.common_reps_count, entry.repsDone).asString())
        if (entry.attemptsDone > 0) add(UiText.plural(R.plurals.feed_stat_attempts, entry.attemptsDone).asString())
        if (entry.heldSeconds > 0) add(stringResource(R.string.feed_stat_held, entry.heldSeconds))
        if ((entry.distanceM ?: 0.0) > 0) add(stringResource(R.string.feed_stat_covered, formatDistance(entry.distanceM ?: 0.0)))
        if (isEmpty() && (entry.durationSec ?: 0) >= 60) add(formatDuration(entry.durationSec ?: 0))
    }
    val plain = listOfNotNull(
        // A run or a ride logs distance, not sets: "0 sets" beside 12.4 km only confuses.
        UiText.plural(R.plurals.common_sets_count, entry.setsDone).asString().takeIf { entry.setsDone > 0 || measures.isEmpty() },
        measures.takeIf { it.isNotEmpty() }?.joinToString(" · "),
    ).joinToString(" · ")
    val xp = stringResource(R.string.session_xp_gain, entry.xpAwarded)
    Text(
        buildAnnotatedString {
            append(plain)
            append(" · ")
            withStyle(SpanStyle(color = IronvellumColors.SovereignGold, fontWeight = FontWeight.SemiBold)) {
                append(xp)
            }
        },
        style = MaterialTheme.typography.labelMedium,
        fontSize = 13.sp,
        fontFamily = ChakraPetch,
        color = IronvellumColors.Ink,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}

/** What was trained: movements in recorded order plus each meaningful figure. */
@Composable
private fun MovementLine(entry: FeedEntry) {
    val movements = entry.topMovements?.takeIf { it.isNotBlank() }
    // Rep/load is a headline only for rep-scored sets. Other metrics carry their own truth.
    val headline = entry.bestSet?.takeIf { it.isNotBlank() }?.let { bestSet ->
        val exerciseName = feedBestSetExercise(entry.topMovements)
        stringResource(R.string.feed_best_set, formatFeedBestSet(bestSet, exerciseName, Units::withUnit))
    }
    val latestGrade = entry.hardestGrade?.takeIf { it.isNotBlank() }
        ?.let { stringResource(R.string.feed_latest_grade, it) }


    // One muted line: best rep set, latest grade, depth and duration. Distance already lives in the stat line.
    val meta = buildList {
        headline?.let { add(it) }
        latestGrade?.let { add(it) }
        if (entry.movementCount > 0) add(UiText.plural(R.plurals.common_exercises_count, entry.movementCount).asString())
        entry.durationSec?.takeIf { it >= 60 }?.let { add(formatDuration(it)) }
    }
    // Bail only when there is NOTHING to show.
    if (movements == null && meta.isEmpty()) return
    if (movements != null) {
        Spacer(Modifier.height(10.dp))
        Text(
            movements,
            style = MaterialTheme.typography.bodyMedium,
            fontFamily = ChakraPetch,
            // The movements ARE the post's substance, so they read at full ink.
            color = IronvellumColors.Ink,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
    if (meta.isNotEmpty()) {
        Spacer(Modifier.height(3.dp))
        Text(
            meta.joinToString(" · "),
            style = MaterialTheme.typography.labelMedium,
            fontFamily = ChakraPetch,
            color = IronvellumColors.InkMuted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
internal fun feedBestSetExercise(topMovements: String?): String? =
    topMovements?.takeIf { it.isNotBlank() && " · " !in it }

internal fun formatFeedBestSet(
    text: String,
    exerciseName: String?,
    load: (Double, String?) -> String,
): String {
    val kg = Regex("^(\\d+) x (\\d+(?:\\.\\d+)?) kg$").matchEntire(text)
    if (kg != null) return "${kg.groupValues[1]} × ${load(kg.groupValues[2].toDouble(), exerciseName)}"
    return Regex("^(\\d+) x BW$").matchEntire(text)?.let { "${it.groupValues[1]} × BW" } ?: text
}


/** Distances use the selected unit, with metres retained below 1 km in kg mode. */
private fun formatDistance(metres: Double): String =
    "${Distances.format(metres, Units.current)} ${Distances.label(metres, Units.current).uppercase(Locale.ROOT)}"

private fun formatDuration(sec: Int): String {
    val h = sec / 3600
    val m = (sec % 3600) / 60
    return when {
        h > 0 && m > 0 -> "${h}h ${m}m"
        h > 0 -> "${h}h"
        else -> "${m}m"
    }
}

/**
 * Human-fresh timestamp: minutes under the hour, hours today, "yesterday",
 * then an absolute date via the shared formatter. Shared with the comments
 * and inbox rows so every social surface dates things the same way.
 */
internal fun relativeTime(ms: Long): String {
    val now = java.time.LocalDateTime.now()
    val then = Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault()).toLocalDateTime()
    val minutes = ChronoUnit.MINUTES.between(then, now)
    return when {
        minutes < 1 -> Words.text(UiText.res(R.string.feed_time_just_now))
        minutes < 60 -> Words.text(UiText.res(R.string.feed_time_minutes_ago, minutes))
        ChronoUnit.HOURS.between(then, now) < 24 && then.toLocalDate() == now.toLocalDate() ->
            Words.text(UiText.res(R.string.feed_time_hours_ago, ChronoUnit.HOURS.between(then, now)))
        then.toLocalDate() == now.toLocalDate().minusDays(1) -> Words.text(UiText.res(R.string.feed_time_yesterday))
        else -> formatDate(ms, "MMM d")
    }
}

/**
 * One stamp per card. Recent sessions read relatively ("2h ago"); anything older
 * than yesterday gets the absolute date and time. Printing both produced
 * "Sept 11 · Sept 11 · 14:53", because relativeTime already falls back to the
 * date itself.
 */
private fun stamp(ms: Long): String {
    val relative = relativeTime(ms)
    val absolute = formatDate(ms)
    return if (relative == formatDate(ms, "MMM d")) absolute else "$relative · $absolute"
}

/**
 * An empty, failed or loading state: one plain row between two rules, an icon, one muted line and one
 * text action. The same row on the feed, the inbox and every board, so none of them reads as a card.
 */
@Composable
internal fun SocialStateRow(
    icon: ImageVector,
    message: String,
    modifier: Modifier = Modifier,
    title: String? = null,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    /** A whole-page failure: the action becomes a full-width button under the text, not a link beside it. */
    primaryAction: Boolean = false,
) {
    if (primaryAction && actionLabel != null && onAction != null) {
        Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            InkDivider()
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Icon(icon, contentDescription = null, tint = IronvellumColors.DangerRed, modifier = Modifier.size(20.dp))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (title != null) Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = IronvellumColors.Ink)
                    Text(message, style = MaterialTheme.typography.bodySmall, color = IronvellumColors.InkMuted)
                }
            }
            IronvellumButton(label = actionLabel, onClick = onAction, modifier = Modifier.fillMaxWidth())
            InkDivider()
        }
        return
    }
    Column(modifier.fillMaxWidth()) {
        InkDivider()
        Row(
            Modifier.fillMaxWidth().padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(icon, contentDescription = null, tint = IronvellumColors.InkMuted, modifier = Modifier.size(20.dp))
            Column(Modifier.weight(1f).padding(vertical = 10.dp)) {
                if (title != null) Text(
                    title,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = IronvellumColors.Ink,
                )
                Text(message, style = MaterialTheme.typography.bodySmall, color = IronvellumColors.InkMuted)
            }
            if (actionLabel != null && onAction != null) SocialRefreshLink(onClick = onAction, label = actionLabel)
        }
        InkDivider()
    }
}

@Composable
internal fun SocialRefreshLink(onClick: () -> Unit, label: String) {
    // A sentence-case text link, 44dp tall.
    Box(
        contentAlignment = Alignment.CenterStart,
        modifier = Modifier
            .heightIn(min = 48.dp)
            .clip(MaterialTheme.shapes.extraSmall)
            .clickable(role = Role.Button) { onClick() }
            .padding(horizontal = 2.dp),
    ) {
        Text(
            label,
            style = MaterialTheme.typography.labelLarge,
            fontFamily = ChakraPetch,
            fontWeight = FontWeight.SemiBold,
            color = IronvellumColors.SystemGreen,
            letterSpacing = 0.5.sp,
        )
    }
}
