package com.ironvellum.app.ui.social

import com.ironvellum.app.domain.fmt
import androidx.compose.ui.res.stringResource
import com.ironvellum.app.R
import com.ironvellum.app.data.Units
import com.ironvellum.app.data.Words
import com.ironvellum.app.data.reasonText
import com.ironvellum.app.domain.Distances
import com.ironvellum.app.domain.Loads
import com.ironvellum.app.domain.UiText
import com.ironvellum.app.ui.asString
import com.ironvellum.app.ui.components.PushedHeader
import com.ironvellum.app.domain.ExerciseArtIndex
import androidx.compose.foundation.layout.PaddingValues
import com.ironvellum.app.ui.components.ExerciseDrawing
import com.ironvellum.app.ui.components.InkDivider
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.material.icons.outlined.AddReaction
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import com.ironvellum.app.data.cloud.CommentReactor
import com.ironvellum.app.ui.components.selectedUnderline
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.FitnessCenter
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.IconButton
import com.ironvellum.app.ui.components.IronvellumDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.ironvellum.app.data.cloud.AccountRepository
import com.ironvellum.app.data.cloud.AllyExercise
import com.ironvellum.app.data.cloud.AllySet
import com.ironvellum.app.data.cloud.AllyWorkout
import com.ironvellum.app.data.cloud.CloudSync
import com.ironvellum.app.data.cloud.Comment
import com.ironvellum.app.data.cloud.Liker
import com.ironvellum.app.data.cloud.Reaction
import com.ironvellum.app.data.cloud.ReportReason
import com.ironvellum.app.data.cloud.WireLimits
import com.ironvellum.app.domain.Titles
import com.ironvellum.app.ui.components.InkPanel
import com.ironvellum.app.ui.components.IronvellumButton
import com.ironvellum.app.ui.components.IronvellumTabPill
import com.ironvellum.app.ui.components.SectionHeader
import com.ironvellum.app.ui.components.formatDate
import com.ironvellum.app.ui.ironvellumAccount
import com.ironvellum.app.ui.ironvellumCloudSync
import com.ironvellum.app.ui.theme.ChakraPetch
import com.ironvellum.app.ui.theme.IronvellumColors
import com.ironvellum.app.ui.theme.IronvellumTracking
import com.ironvellum.app.ui.theme.inkBorder
import com.ironvellum.app.ui.theme.ironvellumFieldColors
import java.util.Locale
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import com.ironvellum.app.data.cloud.Account
import com.ironvellum.app.data.cloud.ProfileNameDto

/** The workout's lifter as this screen draws them; the workout row itself carries only an id. */
internal data class OwnerIdentity(
    val userId: String,
    val name: String,
    val level: Int?,
    val titleId: String?,
    val crestId: String? = null,
)

internal data class CommentsUi(
    val loading: Boolean = true,
    val comments: List<Comment> = emptyList(),
    /** The thread read failed; shown in place of the list when it is empty. */
    val error: UiText? = null,
    /** A send, delete or report the server refused — verbatim, so rate limits read as written. */
    val actionError: UiText? = null,
    /** A quiet confirmation, e.g. that a report went through. */
    val notice: UiText? = null,
    val sending: Boolean = false,
    val draft: String = "",
    val myUserId: String? = null,
    /** Null until the workout read lands; a failed read leaves it null so the thread still works. */
    val workout: AllyWorkout? = null,
    val workoutLoading: Boolean = true,
    val workoutError: UiText? = null,
    val owner: OwnerIdentity? = null,
    /** Recent visible names; counts and selection are read independently. */
    val likers: List<Liker>? = null,
    val reactionCounts: Map<Reaction, Int>? = null,
    val myReaction: Reaction? = null,
    val likersError: UiText? = null,
    val reactionError: UiText? = null,
    /** Bumped on each comment the lifter sends, so the list scrolls to it and never on first load. */
    val sentCount: Int = 0,
    /** Reactions per comment id, newest first. Empty on a backend without them: the thread still works. */
    val commentReactors: Map<String, List<CommentReactor>> = emptyMap(),
)

internal interface CommentsGateway {
    val owners: Flow<SocialOwner>
    fun owner(): SocialOwner
    fun account(): Account?
    suspend fun comments(sessionId: String, force: Boolean): Result<List<Comment>>
    suspend fun addComment(sessionId: String, body: String): Result<Comment>
    suspend fun deleteComment(id: String): Result<Unit>
    suspend fun workout(sessionId: String, force: Boolean): Result<AllyWorkout>
    suspend fun likers(sessionId: String): Result<List<Liker>>
    suspend fun reactionSummary(sessionId: String): Result<Pair<Map<Reaction, Int>, Reaction?>>
    suspend fun visibleProfile(userId: String): Result<ProfileNameDto?>
    suspend fun react(sessionId: String, reaction: Reaction?): Result<Unit>
    suspend fun commentReactions(sessionId: String): Result<List<CommentReactor>> = Result.success(emptyList())
    suspend fun reactToComment(sessionId: String, commentId: String, reaction: Reaction?): Result<Unit> = Result.success(Unit)
    suspend fun report(userId: String, reason: ReportReason, note: String, sessionId: String, commentId: String): Result<Unit>
}

private class CloudCommentsGateway(private val cloud: CloudSync, private val accounts: AccountRepository) : CommentsGateway {
    override val owners = socialOwners(accounts.account.map { it?.userId }) { accounts.account.value?.userId }
    override fun owner() = currentSocialOwner(accounts.account.value?.userId)
    override fun account() = accounts.account.value
    override suspend fun comments(sessionId: String, force: Boolean) = cloud.comments(sessionId, force)
    override suspend fun addComment(sessionId: String, body: String) = cloud.addComment(sessionId, body)
    override suspend fun deleteComment(id: String) = cloud.deleteComment(id)
    override suspend fun workout(sessionId: String, force: Boolean) = cloud.workout(sessionId, force)
    override suspend fun likers(sessionId: String) = cloud.likers(sessionId)
    override suspend fun reactionSummary(sessionId: String) = cloud.reactionSummary(sessionId)
    override suspend fun visibleProfile(userId: String) = cloud.visibleProfile(userId)
    override suspend fun react(sessionId: String, reaction: Reaction?) = cloud.react(sessionId, reaction)
    override suspend fun commentReactions(sessionId: String) = cloud.commentReactions(sessionId)
    override suspend fun reactToComment(sessionId: String, commentId: String, reaction: Reaction?) =
        cloud.reactToComment(sessionId, commentId, reaction)
    override suspend fun report(userId: String, reason: ReportReason, note: String, sessionId: String, commentId: String) =
        cloud.report(userId, reason, note, sessionId, commentId)
}

internal class CommentsViewModel(
    private val gateway: CommentsGateway,
    private val sessionId: String,
    private val ownerId: String = "",
) : ViewModel() {
    constructor(cloud: CloudSync, accountRepo: AccountRepository, sessionId: String, ownerId: String = "") :
        this(CloudCommentsGateway(cloud, accountRepo), sessionId, ownerId)

    private var owner = gateway.owner()
    private var requests = requestScope()
    private val _ui = MutableStateFlow(CommentsUi(myUserId = owner.userId))
    val ui: StateFlow<CommentsUi> = _ui.asStateFlow()
    private val deleting = mutableSetOf<String>()
    // Declared before init: the first read starts there and consults it.
    private val reactingToComment = mutableSetOf<String>()
    private var reacting = false
    private var reactionVersion = 0L
    private var resolvedOwner: String? = null
    private var readVersion = 0L
    private var mutationVersion = 0L
    private data class CommentChange(val version: Long, val comment: Comment?)
    private val commentChanges = mutableMapOf<String, CommentChange>()
    private fun requestScope() = CoroutineScope(viewModelScope.coroutineContext + SupervisorJob(viewModelScope.coroutineContext[Job]))
    private fun current(expected: SocialOwner, scope: CoroutineScope) =
        owner == expected && requests === scope && gateway.owner() == expected
    private fun Throwable.reason(): UiText = reasonText(UiText.res(R.string.comments_unknown_failure))

    private fun reconcileComments(snapshot: List<Comment>): List<Comment> {
        if (commentChanges.isEmpty()) return snapshot
        val merged = ArrayList<Comment>(snapshot.size + commentChanges.size)
        for (comment in snapshot) if (comment.id !in commentChanges) merged.add(comment)
        for (change in commentChanges.values) change.comment?.let { merged.add(it) }
        merged.sortBy { it.createdAtMs }
        return merged
    }

    private fun refreshOwner(): Boolean {
        val next = gateway.owner()
        if (next == owner) return false
        owner = next
        requests.cancel()
        requests = requestScope()
        deleting.clear()
        reacting = false
        resolvedOwner = null
        readVersion++
        mutationVersion++
        reactionVersion++
        commentChanges.clear()
        _ui.value = CommentsUi(myUserId = next.userId)
        return true
    }

    private fun startReads() {
        load()
        loadWorkout()
        loadReactions()
        resolveOwner(ownerId)
    }

    init {
        viewModelScope.launch { gateway.owners.collect { if (refreshOwner()) startReads() } }
        startReads()
    }

    fun load(force: Boolean = false) {
        if (refreshOwner()) { startReads(); return }
        val expected = owner
        val scope = requests
        val version = ++readVersion
        val mutation = mutationVersion
        _ui.value = _ui.value.copy(loading = true, error = null)
        scope.launch {
            try {
                val result = gateway.comments(sessionId, force)
                if (!current(expected, scope) || version != readVersion) return@launch
                result.onSuccess { snapshot ->
                    // Retire only changes preceding this read; preserve later mutations without discarding thread history.
                    commentChanges.entries.removeAll { it.value.version <= mutation }
                    _ui.value = _ui.value.copy(comments = reconcileComments(snapshot))
                    loadCommentReactions()
                }
                    .onFailure { if (it !is CancellationException) _ui.value = _ui.value.copy(error = it.reason()) }
            } finally {
                if (current(expected, scope) && version == readVersion) _ui.value = _ui.value.copy(loading = false)
            }
        }
    }

    fun loadWorkout(force: Boolean = false) {
        if (refreshOwner()) { startReads(); return }
        val expected = owner
        val scope = requests
        _ui.value = _ui.value.copy(workoutLoading = true, workoutError = null)
        scope.launch {
            try {
                val result = gateway.workout(sessionId, force)
                if (!current(expected, scope)) return@launch
                result.onSuccess { workout ->
                    _ui.value = _ui.value.copy(workout = workout)
                    resolveOwner(workout.userId)
                }.onFailure { if (it !is CancellationException) _ui.value = _ui.value.copy(workoutError = it.reason()) }
            } finally {
                if (current(expected, scope)) _ui.value = _ui.value.copy(workoutLoading = false)
            }
        }
    }

    fun loadReactions() {
        if (refreshOwner()) { startReads(); return }
        val expected = owner
        val scope = requests
        val version = ++reactionVersion
        scope.launch {
            val summary = gateway.reactionSummary(sessionId)
            if (!current(expected, scope) || version != reactionVersion || reacting) return@launch
            val failure = summary.exceptionOrNull()
            if (failure != null) {
                if (failure !is CancellationException) _ui.value = _ui.value.copy(likersError = failure.reason())
                return@launch
            }
            val (counts, mine) = summary.getOrThrow()
            _ui.value = _ui.value.copy(reactionCounts = counts, myReaction = mine, likersError = null)
            val names = gateway.likers(sessionId)
            if (!current(expected, scope) || version != reactionVersion || reacting) return@launch
            names.onSuccess { _ui.value = _ui.value.copy(likers = it, likersError = null) }
                .onFailure { if (it !is CancellationException) _ui.value = _ui.value.copy(likersError = it.reason()) }
        }
    }

    /** A refusal (a backend older than comment reactions) leaves the map empty: nothing to show, nothing to report. */
    private fun loadCommentReactions() {
        val expected = owner
        val scope = requests
        scope.launch {
            val result = gateway.commentReactions(sessionId)
            if (!current(expected, scope) || reactingToComment.isNotEmpty()) return@launch
            result.onSuccess { rows -> _ui.value = _ui.value.copy(commentReactors = rows.groupBy { it.commentId }) }
        }
    }

    fun reactToComment(comment: Comment, reaction: Reaction?) {
        if (refreshOwner()) { startReads(); return }
        val me = _ui.value.myUserId ?: return
        if (!reactingToComment.add(comment.id)) return
        val before = _ui.value.commentReactors
        val mine = before[comment.id].orEmpty().firstOrNull { it.userId == me }
        if (mine?.reaction == reaction) { reactingToComment -= comment.id; return }
        val name = gateway.account()?.displayName ?: Words.text(UiText.res(R.string.comments_you))
        val others = before[comment.id].orEmpty().filter { it.userId != me }
        val optimistic = if (reaction == null) others else listOf(CommentReactor(comment.id, me, name, System.currentTimeMillis(), reaction)) + others
        _ui.value = _ui.value.copy(actionError = null, commentReactors = before + (comment.id to optimistic))
        val expected = owner
        val scope = requests
        scope.launch {
            try {
                val result = gateway.reactToComment(sessionId, comment.id, reaction)
                if (!current(expected, scope)) return@launch
                result.onFailure {
                    if (it !is CancellationException) {
                        _ui.value = _ui.value.copy(commentReactors = _ui.value.commentReactors + (comment.id to before[comment.id].orEmpty()), actionError = it.reason())
                    }
                }
            } finally {
                if (current(expected, scope)) {
                    reactingToComment -= comment.id
                    loadCommentReactions()
                }
            }
        }
    }

    private fun resolveOwner(userId: String) {
        if (userId.isBlank() || resolvedOwner == userId) return
        resolvedOwner = userId
        val me = gateway.account()
        if (me?.userId == userId) {
            _ui.value = _ui.value.copy(owner = OwnerIdentity(userId, me.displayName, null, null))
            return
        }
        val expected = owner
        val scope = requests
        scope.launch {
            val profile = gateway.visibleProfile(userId).getOrNull()
            if (!current(expected, scope) || resolvedOwner != userId) return@launch
            _ui.value = _ui.value.copy(owner = OwnerIdentity(userId, profile?.displayName ?: Words.lifter.c, profile?.level, profile?.currentTitleId, profile?.currentCrestId))
        }
    }

    fun react(reaction: Reaction?) {
        if (refreshOwner()) { startReads(); return }
        val state = _ui.value
        val me = state.myUserId ?: return
        if (reacting) return
        val counts = state.reactionCounts ?: return
        val before = state.likers
        val previous = state.myReaction
        if (previous == reaction) return
        val name = gateway.account()?.displayName ?: Words.text(UiText.res(R.string.comments_you))
        reacting = true
        val writeVersion = ++reactionVersion
        val optimisticCounts = counts.toMutableMap()
        if (previous != null) optimisticCounts[previous] = ((optimisticCounts[previous] ?: 0) - 1).coerceAtLeast(0)
        if (reaction != null) optimisticCounts[reaction] = (optimisticCounts[reaction] ?: 0) + 1
        val optimistic = before?.filter { it.userId != me }?.let { others ->
            if (reaction == null) others else listOf(Liker(me, name, System.currentTimeMillis(), reaction)) + others
        }
        _ui.value = state.copy(reactionError = null, likers = optimistic, reactionCounts = optimisticCounts, myReaction = reaction)
        val expected = owner
        val scope = requests
        scope.launch {
            try {
                val result = gateway.react(sessionId, reaction)
                if (!current(expected, scope)) return@launch
                result.onSuccess { reacting = false; loadReactions() }
                    .onFailure {
                        _ui.value = _ui.value.copy(likers = before, reactionCounts = counts, myReaction = previous,
                            reactionError = if (it is CancellationException) null else it.reason())
                        reacting = false
                        if (before == null && it !is CancellationException) {
                            val version = ++reactionVersion
                            val names = gateway.likers(sessionId)
                            if (!current(expected, scope) || version != reactionVersion || reacting) return@launch
                            names.onSuccess { names -> _ui.value = _ui.value.copy(likers = names, likersError = null) }
                                .onFailure { error -> if (error !is CancellationException) _ui.value = _ui.value.copy(likersError = error.reason()) }
                        }
                    }
            } catch (cancelled: CancellationException) {
                if (current(expected, scope) && reactionVersion == writeVersion) {
                    _ui.value = _ui.value.copy(likers = before, reactionCounts = counts, myReaction = previous)
                }
                throw cancelled
            } finally {
                if (current(expected, scope) && reactionVersion == writeVersion) reacting = false
            }
        }
    }

    fun onDraft(text: String) {
        if (refreshOwner()) startReads()
        _ui.value = _ui.value.copy(draft = text.take(WireLimits.COMMENT_MAX))
    }

    fun send() {
        if (refreshOwner()) { startReads(); return }
        val state = _ui.value
        if (state.sending || state.draft.isBlank()) return
        _ui.value = state.copy(sending = true, actionError = null, notice = null)
        val expected = owner
        val scope = requests
        scope.launch {
            try {
                val result = gateway.addComment(sessionId, state.draft)
                if (!current(expected, scope)) return@launch
                result.onSuccess { comment ->
                    mutationVersion++
                    commentChanges[comment.id] = CommentChange(mutationVersion, comment)
                    _ui.value = _ui.value.copy(comments = _ui.value.comments.filter { it.id != comment.id } + comment,
                        draft = "", sentCount = _ui.value.sentCount + 1)
                }.onFailure { if (it !is CancellationException) _ui.value = _ui.value.copy(actionError = it.reason()) }
            } finally {
                if (current(expected, scope)) _ui.value = _ui.value.copy(sending = false)
            }
        }
    }

    fun delete(comment: Comment) {
        if (refreshOwner()) { startReads(); return }
        if (!deleting.add(comment.id)) return
        _ui.value = _ui.value.copy(actionError = null, notice = null)
        val expected = owner
        val scope = requests
        scope.launch {
            try {
                val result = gateway.deleteComment(comment.id)
                if (!current(expected, scope)) return@launch
                result.onSuccess {
                    mutationVersion++
                    commentChanges[comment.id] = CommentChange(mutationVersion, null)
                    _ui.value = _ui.value.copy(comments = _ui.value.comments.filter { it.id != comment.id })
                }.onFailure { if (it !is CancellationException) _ui.value = _ui.value.copy(actionError = it.reason()) }
            } finally {
                if (current(expected, scope)) deleting -= comment.id
            }
        }
    }

    fun report(comment: Comment, reason: ReportReason, note: String) {
        if (refreshOwner()) { startReads(); return }
        _ui.value = _ui.value.copy(actionError = null, notice = null)
        val expected = owner
        val scope = requests
        scope.launch {
            val result = gateway.report(comment.userId, reason, note, sessionId, comment.id)
            if (!current(expected, scope)) return@launch
            result.onSuccess { _ui.value = _ui.value.copy(notice = UiText.res(R.string.comments_report_sent)) }
                .onFailure { if (it !is CancellationException) _ui.value = _ui.value.copy(actionError = it.reason()) }
        }
    }
}

/**
 * One workout as an ally sees it: who, what they lifted, reactions, and the
 * comment thread. [ownerId] is the workout's lifter: they may delete any
 * comment on it, everyone else only their own. The route's id can be empty
 * (deep links), so the fetched workout's own lifter wins when it arrives.
 */
@Composable
internal fun CommentsScreen(
    sessionId: String,
    ownerId: String,
    headline: String,
    onBack: () -> Unit,
    onOpenLifter: (userId: String, displayName: String) -> Unit,
    onSignIn: () -> Unit = {},
    viewModel: CommentsViewModel = viewModel(
        factory = viewModelFactory {
            initializer { CommentsViewModel(ironvellumCloudSync(), ironvellumAccount(), sessionId, ownerId) }
        },
    ),
) {
    val ui by viewModel.ui.collectAsStateWithLifecycle()
    var confirmDelete by remember { mutableStateOf<Comment?>(null) }
    var reporting by remember { mutableStateOf<Comment?>(null) }
    val listState = rememberLazyListState()
    val lifterId = ui.workout?.userId ?: ownerId
    val isMe = ui.myUserId != null && lifterId == ui.myUserId
    // Land on the sent comment: the thread reads oldest first, and a sent
    // comment appearing below the fold looked like it had not been posted.
    // Keyed on sends, not on the list, so opening the screen stays on the workout.
    LaunchedEffect(ui.sentCount) {
        if (ui.sentCount > 0) listState.animateScrollToItem(listState.layoutInfo.totalItemsCount - 1)
    }

    Column(
        Modifier
            .fillMaxSize()
            .imePadding()
            .padding(horizontal = 16.dp),
    ) {
        Spacer(Modifier.height(20.dp))
        PushedHeader(Words.trial.u, onBack)

        val err = ui.error?.asString()
        // Signed out, every read fails the same way and no retry can fix it: one state, one way forward.
        val signedOut = ui.myUserId == null
        LazyColumn(
            state = listState,
            contentPadding = PaddingValues(bottom = 12.dp),
            modifier = Modifier.weight(1f).fillMaxWidth(),
        ) {
            if (signedOut) {
                item(key = "signed-out") {
                    // The workout's name still says which thread this is; only what needs an account is withheld.
                    Text(
                        headline.ifBlank { Words.trial.c },
                        style = MaterialTheme.typography.headlineSmall,
                        color = IronvellumColors.Ink,
                        modifier = Modifier.padding(top = 4.dp, bottom = 8.dp).semantics { heading() },
                    )
                    SocialStateRow(
                        icon = Icons.Outlined.ChatBubbleOutline,
                        title = stringResource(R.string.comments_signed_out_title),
                        message = UiText.themed(R.string.comments_signed_out_body, R.string.comments_signed_out_body__t).asString(),
                        actionLabel = stringResource(R.string.comments_sign_in_button),
                        onAction = onSignIn,
                        primaryAction = true,
                    )
                }
                return@LazyColumn
            }
            item(key = "workout") {
                WorkoutHeaderPanel(
                    ui = ui,
                    headline = headline,
                    isMe = isMe,
                    onOpenLifter = {
                        val owner = ui.owner
                        onOpenLifter(owner?.userId ?: lifterId, owner?.name ?: Words.lifter.c)
                    },
                    onRetry = { viewModel.loadWorkout(force = true) },
                )
            }
            ui.workout?.let { workout ->
                if (workout.exercises.isEmpty()) {
                    item(key = "work-empty") {
                        SocialStateRow(
                            icon = Icons.Outlined.FitnessCenter,
                            message = UiText.themed(R.string.comments_work_empty, R.string.comments_work_empty__t).asString(),
                        )
                    }
                }
                items(workout.exercises, key = { "ex-${it.name}-${workout.exercises.indexOf(it)}" }) { exercise ->
                    ExerciseRow(exercise)
                }
            }
            item(key = "reactions") {
                ReactionsRow(
                    ui = ui,
                    onPick = viewModel::react,
                    onRetry = viewModel::loadReactions,
                )
            }
            when {
                ui.loading && ui.comments.isEmpty() -> item(key = "comments-loading") {
                    SocialStateRow(
                        icon = Icons.Outlined.Schedule,
                        message = UiText.themed(R.string.comments_thread_loading, R.string.comments_thread_loading__t).asString(),
                    )
                }
                ui.comments.isEmpty() && err != null -> item(key = "comments-error") {
                    SocialStateRow(
                        icon = Icons.Outlined.ErrorOutline,
                        message = err,
                        actionLabel = stringResource(R.string.comments_try_again),
                        onAction = { viewModel.load(force = true) },
                    )
                }
                ui.comments.isEmpty() -> item(key = "comments-empty") {
                    SocialStateRow(
                        icon = Icons.Outlined.ChatBubbleOutline,
                        message = UiText.themed(R.string.comments_empty, R.string.comments_empty__t).asString(),
                    )
                }
                else -> items(ui.comments, key = { it.id }) { comment ->
                    val mine = comment.userId == ui.myUserId
                    CommentRow(
                        comment = comment,
                        mine = mine,
                        canDelete = ui.myUserId != null && (mine || lifterId == ui.myUserId),
                        canReport = ui.myUserId != null && !mine,
                        onOpenLifter = { onOpenLifter(comment.userId, comment.authorName) },
                        onDelete = { confirmDelete = comment },
                        onReport = { reporting = comment },
                        reactors = ui.commentReactors[comment.id].orEmpty(),
                        myUserId = ui.myUserId,
                        onReact = { viewModel.reactToComment(comment, it) },
                    )
                }
            }
        }

        InkDivider()
        Spacer(Modifier.height(10.dp))
        ui.actionError?.let {
            SocialErrorBanner(it.asString())
            Spacer(Modifier.height(6.dp))
        }
        ui.notice?.let {
            Text(
                it.asString(),
                style = MaterialTheme.typography.labelMedium,
                fontFamily = ChakraPetch,
                color = IronvellumColors.EmeraldBright,
            )
            Spacer(Modifier.height(6.dp))
        }
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.Bottom,
        ) {
            // A compact field one line tall that grows to five as you type, so a longer remark can run over lines.
            BasicTextField(
                value = ui.draft,
                onValueChange = viewModel::onDraft,
                enabled = !signedOut,
                minLines = 1,
                maxLines = 5,
                textStyle = MaterialTheme.typography.bodyMedium.copy(color = IronvellumColors.Ink),
                cursorBrush = SolidColor(IronvellumColors.EmeraldText),
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                modifier = Modifier.weight(1f),
                decorationBox = { inner ->
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .heightIn(min = 40.dp)
                            .clip(MaterialTheme.shapes.small)
                            .background(IronvellumColors.Vault)
                            .inkBorder(IronvellumColors.Rune, MaterialTheme.shapes.small, 1.dp)
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        contentAlignment = Alignment.CenterStart,
                    ) {
                        if (ui.draft.isEmpty()) {
                            Text(
                                if (signedOut) stringResource(R.string.comments_sign_in_to_comment) else Words.remark.c,
                                style = MaterialTheme.typography.bodyMedium,
                                color = IronvellumColors.InkMuted,
                            )
                        }
                        inner()
                    }
                },
            )
            val canSend = ui.draft.isNotBlank() && !ui.sending && ui.myUserId != null
            IconButton(
                onClick = viewModel::send,
                enabled = canSend,
                modifier = Modifier.size(44.dp),
            ) {
                if (ui.sending) {
                    val sendingDescription = stringResource(R.string.comments_sending_button)
                    CircularProgressIndicator(
                        modifier = Modifier.size(24.dp).semantics { contentDescription = sendingDescription },
                        color = IronvellumColors.EmeraldText,
                        strokeWidth = 2.dp,
                    )
                } else {
                    Icon(
                        Icons.AutoMirrored.Outlined.Send,
                        contentDescription = stringResource(R.string.comments_send_button),
                        tint = if (canSend) IronvellumColors.EmeraldText else IronvellumColors.InkMuted,
                    )
                }
            }
        }
        // The count only matters as you near the limit; until then it is just clutter under the box.
        if (ui.draft.length >= WireLimits.COMMENT_MAX * 4 / 5) {
            Text(
                "${ui.draft.length} / ${WireLimits.COMMENT_MAX}",
                style = MaterialTheme.typography.labelSmall,
                fontFamily = ChakraPetch,
                color = if (ui.draft.length >= WireLimits.COMMENT_MAX) IronvellumColors.SovereignGold else IronvellumColors.InkMuted,
                modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                textAlign = TextAlign.End,
            )
        }
        Spacer(Modifier.height(12.dp))
    }

    confirmDelete?.let { comment ->
        IronvellumDialog(
            onDismissRequest = { confirmDelete = null },
            title = { Text(UiText.themed(R.string.comments_delete_title, R.string.comments_delete_title__t).asString()) },
            text = { Text(stringResource(R.string.comments_delete_body)) },
            confirmButton = {
                IronvellumButton(label = stringResource(R.string.comments_delete_button), onClick = {
                    confirmDelete = null
                    viewModel.delete(comment)
                }, danger = true)
            },
            dismissButton = {
                IronvellumButton(label = stringResource(R.string.comments_keep_button), onClick = { confirmDelete = null }, quiet = true)
            },
        )
    }

    reporting?.let { comment ->
        ReportDialog(
            lifterName = comment.authorName,
            onDismiss = { reporting = null },
            onSend = { reason, note ->
                reporting = null
                viewModel.report(comment, reason, note)
            },
        )
    }
}

/** Lifter, headline, date, stat strip and note in one panel; the headline alone while the workout loads or fails. */
@Composable
private fun WorkoutHeaderPanel(
    ui: CommentsUi,
    headline: String,
    isMe: Boolean,
    onOpenLifter: () -> Unit,
    onRetry: () -> Unit,
) {
    val workout = ui.workout
    val owner = ui.owner
    Column(Modifier.fillMaxWidth().padding(bottom = 12.dp)) {
        if (owner != null) {
            IdentityRow(
                displayName = owner.name,
                userId = owner.userId,
                wornTitle = Titles.displayName(owner.titleId),
                level = owner.level,
                size = IdentitySize.Standard,
                isMe = isMe,
                frameId = owner.crestId,
                onClick = onOpenLifter,
            )
            Spacer(Modifier.height(10.dp))
        }
        Text(
            workout?.headline?.ifBlank { null } ?: headline.ifBlank { Words.trial.c },
            style = MaterialTheme.typography.headlineSmall,
            fontFamily = ChakraPetch,
            fontWeight = FontWeight.Bold,
            color = IronvellumColors.Ink,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis,
        )
        val whenMs = workout?.let { it.completedAtMs ?: it.startedAtMs }
        if (whenMs != null) {
            Text(
                formatDate(whenMs),
                style = MaterialTheme.typography.labelMedium,
                color = IronvellumColors.InkMuted,
            )
        }
        when {
            workout != null -> {
                val done = workout.exercises.flatMap { it.sets }.filter { it.done }
                if (workout.note.isNotBlank()) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        workout.note,
                        style = MaterialTheme.typography.bodyMedium,
                        color = IronvellumColors.InkMuted,
                    )
                }
                // One line of figures, as on the feed row, instead of four stat blocks. Nothing shared, no row of zeros:
                // the "no sets were shared" line below says it once.
                if (done.isNotEmpty() || workout.xpAwarded > 0) {
                Spacer(Modifier.height(8.dp))
                Text(
                    buildAnnotatedString {
                        append("${done.size} ${stringResource(R.string.comments_stat_sets)} · ")
                        append("${done.filter { it.countsReps() }.sumOf { it.reps }} ${stringResource(R.string.comments_stat_reps)} · ")
                        withStyle(SpanStyle(color = IronvellumColors.SovereignGold, fontWeight = FontWeight.SemiBold)) {
                            append("+${workout.xpAwarded} ${stringResource(R.string.comments_stat_xp)}")
                        }
                        append(" · ${workout.strengthScore} ${stringResource(R.string.comments_stat_strength)}")
                    },
                    style = MaterialTheme.typography.labelLarge,
                    fontFamily = ChakraPetch,
                    color = IronvellumColors.Ink,
                )
                }
            }
            ui.workoutError != null -> {
                Spacer(Modifier.height(10.dp))
                // Only the workout failed while the thread loaded: say so plainly, so the comments below are trusted.
                val threadFine = !ui.loading && ui.error == null
                SocialStateRow(
                    icon = Icons.Outlined.ErrorOutline,
                    message = if (threadFine) UiText.themed(R.string.comments_workout_partial, R.string.comments_workout_partial__t).asString() else ui.workoutError.asString(),
                    actionLabel = stringResource(R.string.comments_try_again),
                    onAction = onRetry,
                )
            }
            else -> {
                Spacer(Modifier.height(8.dp))
                Text(
                    UiText.themed(R.string.comments_workout_loading, R.string.comments_workout_loading__t).asString(),
                    style = MaterialTheme.typography.bodySmall,
                    fontFamily = ChakraPetch,
                    color = IronvellumColors.InkMuted,
                )
            }
        }
        // The failure row draws its own rules.
        if (ui.workout != null || ui.workoutError == null) {
            Spacer(Modifier.height(12.dp))
            InkDivider()
        }
    }
}

/** True for a plain reps set: holds, distance and climbs measure something else, and summing them as reps is what printed "140 reps" for a plank. */
private fun AllySet.countsReps(): Boolean =
    (durationSec ?: 0) <= 0 && (distanceM ?: 0.0) <= 0.0 && grade.isNullOrBlank()

/**
 * The figure for one set. The catalogue is not on this device for someone
 * else's workout, so the shape of the row decides: distance, then grade,
 * then hold seconds, else reps × load. Added load on a bodyweight exercise
 * reads as its plain kg here — the lifter's bodyweight is private.
 */
internal fun AllySet.figure(): String {
    val load = weightKg?.takeIf { it > 0.0 }?.let { Units.withUnit(it) }
    val metres = distanceM?.takeIf { it > 0.0 }
    val seconds = durationSec?.takeIf { it > 0 }
    return when {
        metres != null -> Distances.withUnit(metres, Units.current) +
            (seconds?.let { " · ${it}s" }.orEmpty())
        !grade.isNullOrBlank() -> "$reps × $grade"
        seconds != null -> "${seconds}s" + (load?.let { " × $it" }.orEmpty())
        else -> "$reps × ${load ?: Loads.bodyweight()}"
    }
}

@Composable
private fun ExerciseRow(exercise: AllyExercise) {
    val done = exercise.sets.filter { it.done }.sortedBy { it.setIndex }
    val art = ExerciseArtIndex.forName(exercise.name)
    Column(Modifier.fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 64.dp).padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(Modifier.size(48.dp)) { if (art != null) ExerciseDrawing(art, Modifier.fillMaxSize()) }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    exercise.name,
                    style = MaterialTheme.typography.titleSmall,
                    fontFamily = ChakraPetch,
                    fontWeight = FontWeight.SemiBold,
                    color = IronvellumColors.Ink,
                )
                // One line of figures; a modifier such as a warm-up rides on its set. Skipped sets are not shown,
                // like the feed's counts, which only add up completed ones.
                Text(
                    done.joinToString(" · ") { set ->
                        set.figure() + if (set.modifiers.isNotBlank()) " ${set.modifiers.lowercase()}" else ""
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = IronvellumColors.InkMuted,
                )
            }
        }
        InkDivider()
    }
}

/**
 * The reaction buttons with counts, and who reacted as one text link ("Jonas, Priya +9") that opens the full list in a
 * sheet. Anyone who can see the workout can read the list.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ReactionsRow(ui: CommentsUi, onPick: (Reaction?) -> Unit, onRetry: () -> Unit) {
    val likers = ui.likers
    var showWho by rememberSaveable { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            if (ui.myUserId != null && ui.reactionCounts != null) {
                Box(Modifier.weight(1f)) {
                    ReactionPicker(current = ui.myReaction, counts = ui.reactionCounts, onPick = onPick)
                }
            } else {
                Spacer(Modifier.weight(1f))
            }
            if (!likers.isNullOrEmpty()) {
                val first = likers.take(2).joinToString(", ") { it.displayName.substringBefore(' ') }
                val more = likers.size - 2
                Text(
                    if (more > 0) "$first +$more" else first,
                    style = MaterialTheme.typography.labelMedium,
                    fontFamily = ChakraPetch,
                    color = IronvellumColors.InkMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .widthIn(max = 160.dp)
                        .heightIn(min = 48.dp)
                        .clickable(role = Role.Button) { showWho = true }
                        .padding(start = 20.dp)
                        .wrapContentHeight(),
                )
            }
        }
        ui.reactionError?.let {
            Text(
                UiText.themed(R.string.comments_reaction_error, R.string.comments_reaction_error__t, it).asString(),
                style = MaterialTheme.typography.labelSmall,
                fontFamily = ChakraPetch,
                color = IronvellumColors.DangerRed,
            )
        }
        when {
            likers == null && ui.likersError != null -> SocialStateRow(
                icon = Icons.Outlined.ErrorOutline,
                message = ui.likersError.asString(),
                actionLabel = stringResource(R.string.comments_try_again),
                onAction = onRetry,
            )
            likers == null -> Text(
                UiText.themed(R.string.comments_reactions_loading, R.string.comments_reactions_loading__t).asString(),
                style = MaterialTheme.typography.bodySmall,
                fontFamily = ChakraPetch,
                color = IronvellumColors.InkMuted,
            )
            likers.isEmpty() -> Text(
                UiText.themed(R.string.comments_reactions_empty, R.string.comments_reactions_empty__t).asString(),
                style = MaterialTheme.typography.bodySmall,
                color = IronvellumColors.InkMuted,
            )
        }
        InkDivider()
    }
    if (showWho && !likers.isNullOrEmpty()) WhoReactedSheet(likers) { showWho = false }
}

/** Who reacted, newest first: shared by a workout's reactions and a single comment's. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun WhoReactedSheet(likers: List<Liker>, onDismiss: () -> Unit) {
    run {
        ModalBottomSheet(
            onDismissRequest = onDismiss,
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            shape = MaterialTheme.shapes.extraSmall,
            containerColor = IronvellumColors.VaultHigh,
            contentColor = IronvellumColors.Ink,
            dragHandle = null,
        ) {
            LazyColumn(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                item {
                    Text(
                        UiText.themed(R.string.comments_reactions_who, R.string.comments_reactions_who__t).asString() + " · ${likers.size}",
                        style = MaterialTheme.typography.titleMedium,
                        fontFamily = ChakraPetch,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(vertical = 16.dp).semantics { heading() },
                    )
                }
                items(likers, key = { it.userId }) { liker ->
                    Row(
                        Modifier.fillMaxWidth().heightIn(min = 48.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        LifterAvatar(displayName = liker.displayName, size = 32.dp)
                        Text(
                            liker.displayName,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = IronvellumColors.Ink,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            relativeTime(liker.likedAtMs),
                            style = MaterialTheme.typography.labelSmall,
                            color = IronvellumColors.InkMuted,
                        )
                        liker.reaction?.let { reaction ->
                            Icon(
                                reaction.glyph(),
                                contentDescription = reaction.displayName(),
                                tint = IronvellumColors.SovereignGold,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }
                item { Spacer(Modifier.height(24.dp)) }
            }
        }
    }
}

@Composable
private fun CommentRow(
    comment: Comment,
    mine: Boolean,
    canDelete: Boolean,
    canReport: Boolean,
    onOpenLifter: () -> Unit,
    onDelete: () -> Unit,
    onReport: () -> Unit,
    reactors: List<CommentReactor> = emptyList(),
    myUserId: String? = null,
    onReact: (Reaction?) -> Unit = {},
) {
    var showWho by rememberSaveable(comment.id) { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth()) {
      Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Box(Modifier.padding(top = 6.dp)) { LifterAvatar(displayName = comment.authorName.ifBlank { Words.lifter.u }, size = 36.dp) }
        Column(Modifier.weight(1f)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
          Row(
            Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Text(
                comment.authorName.ifBlank { Words.lifter.u },
                style = MaterialTheme.typography.labelLarge,
                fontFamily = ChakraPetch,
                fontWeight = FontWeight.Bold,
                // Names read in ink, like every other name in the app: gold is kept for what was earned.
                color = IronvellumColors.Ink,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .weight(1f, fill = false)
                    .heightIn(min = 48.dp)
                    .clip(MaterialTheme.shapes.extraSmall)
                    .clickable(role = Role.Button, onClickLabel = UiText.themed(R.string.comments_open_profile_label, R.string.comments_open_profile_label__t).asString()) { onOpenLifter() }
                    .wrapContentHeight(),
            )
            Text(
                relativeTime(comment.createdAtMs),
                style = MaterialTheme.typography.labelSmall,
                fontFamily = ChakraPetch,
                color = IronvellumColors.InkMuted,
                maxLines = 1,
            )
          }
            // A comment nobody reacted to keeps the plus up here, so it adds no row of its own.
            if (reactors.isEmpty() && myUserId != null) AddReactionMenu(null) { onReact(it) }
            if (canReport || canDelete) {
                // One quiet menu per comment instead of a text action on every row.
                var open by remember { mutableStateOf(false) }
                Box {
                    IconButton(onClick = { open = true }, modifier = Modifier.size(48.dp)) {
                        Icon(
                            Icons.Filled.MoreVert,
                            contentDescription = stringResource(R.string.session_menu_description, comment.authorName.ifBlank { Words.lifter.u }),
                            tint = IronvellumColors.InkMuted,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
                        if (canReport) DropdownMenuItem(text = { Text(stringResource(R.string.comments_report_button)) }, onClick = { open = false; onReport() })
                        if (canDelete) DropdownMenuItem(
                            text = { Text(stringResource(R.string.comments_delete_button), color = IronvellumColors.DangerRed) },
                            onClick = { open = false; onDelete() },
                        )
                    }
                }
            }
        }
        Text(
            comment.body,
            style = MaterialTheme.typography.bodyMedium,
            color = IronvellumColors.Ink,
            modifier = Modifier.padding(bottom = if (reactors.isEmpty()) 14.dp else 0.dp, end = 8.dp),
        )
        if (reactors.isNotEmpty()) {
            CommentReactionsLine(reactors, myUserId, onReact, onWho = { showWho = true })
        }
        }
      }
      InkDivider()
    }
    if (showWho && reactors.isNotEmpty()) {
        WhoReactedSheet(reactors.map { Liker(it.userId, it.displayName, it.reactedAtMs, it.reaction) }) { showWho = false }
    }
}

/**
 * The reactions that exist on one comment, each a glyph and a count with the lifter's own lit,
 * then a plus that opens the three to pick from. Tapping a lit one takes it back; a long press
 * lists who reacted. The plus is the only way to add, so a comment nobody reacted to stays quiet.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun CommentReactionsLine(
    reactors: List<CommentReactor>,
    myUserId: String?,
    onReact: (Reaction?) -> Unit,
    onWho: () -> Unit,
) {
    val mine = reactors.firstOrNull { it.userId == myUserId }?.reaction
    // Each chip carries 8dp of padding; pull the line left so the first glyph lines up with the text above.
    Row(Modifier.offset(x = (-8).dp), verticalAlignment = Alignment.CenterVertically) {
        Reaction.entries.forEach { reaction ->
            val count = reactors.count { it.reaction == reaction }
            if (count == 0) return@forEach
            val lit = mine == reaction
            val tint = if (lit) IronvellumColors.Ink else IronvellumColors.InkMuted
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .selectedUnderline(lit)
                    .clip(MaterialTheme.shapes.extraSmall)
                    .combinedClickable(
                        role = Role.Button,
                        onClickLabel = reaction.displayName(),
                        onClick = { if (myUserId != null) onReact(if (lit) null else reaction) },
                        onLongClick = onWho,
                    )
                    .padding(horizontal = 8.dp),
            ) {
                Icon(reaction.glyph(), contentDescription = reaction.displayName(), tint = tint, modifier = Modifier.size(18.dp))
                Text(
                    "$count",
                    style = MaterialTheme.typography.labelMedium,
                    fontFamily = ChakraPetch,
                    fontWeight = FontWeight.SemiBold,
                    color = tint,
                    maxLines = 1,
                )
            }
        }
        if (myUserId != null) AddReactionMenu(mine, onReact)
    }
}

/** The plus that opens the three reactions to pick from. */
@Composable
private fun AddReactionMenu(mine: Reaction?, onReact: (Reaction?) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { open = true }, modifier = Modifier.size(48.dp)) {
            Icon(
                Icons.Outlined.AddReaction,
                contentDescription = stringResource(R.string.comment_reaction_add),
                tint = IronvellumColors.InkMuted,
                modifier = Modifier.size(20.dp),
            )
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            Row(Modifier.padding(horizontal = 4.dp)) {
                Reaction.entries.forEach { reaction ->
                    IconButton(onClick = { open = false; onReact(if (mine == reaction) null else reaction) }, modifier = Modifier.size(48.dp)) {
                        Icon(
                            reaction.glyph(),
                            contentDescription = reaction.displayName(),
                            tint = if (mine == reaction) IronvellumColors.EmeraldText else IronvellumColors.Ink,
                        )
                    }
                }
            }
        }
    }
}

/**
 * A text link on a row: sentence case, `labelLarge` at 0.5sp, a 48dp target, never a slab.
 * [tint] is SystemGreen, or DangerRed for a destructive action.
 * [contentDescription] is what a screen reader says in place of the bare label,
 * for a row that repeats it ("Remove" on every member): name what it acts on.
 */
@Composable
internal fun RowAction(
    label: String,
    tint: Color,
    contentDescription: String? = null,
    onClick: () -> Unit,
) {
    Text(
        label,
        style = MaterialTheme.typography.labelLarge,
        fontFamily = ChakraPetch,
        fontWeight = FontWeight.SemiBold,
        color = tint,
        letterSpacing = 0.5.sp,
        textAlign = TextAlign.Center,
        maxLines = 1,
        softWrap = false,
        modifier = Modifier
            .heightIn(min = 48.dp)
            .widthIn(min = 48.dp)
            .clip(MaterialTheme.shapes.extraSmall)
            .clickable(role = Role.Button) { onClick() }
            .wrapContentHeight()
            .padding(horizontal = 8.dp)
            .then(
                if (contentDescription == null) Modifier
                else Modifier.semantics { this.contentDescription = contentDescription },
            ),
    )
}

/**
 * Reason plus an optional note, for a lifter or one of their comments. Only
 * the Ironvellum owner reads reports, and the lifter is never told who sent one.
 */
@Composable
internal fun ReportDialog(
    lifterName: String,
    onDismiss: () -> Unit,
    onSend: (ReportReason, String) -> Unit,
) {
    var reason by remember { mutableStateOf<ReportReason?>(null) }
    var note by remember { mutableStateOf("") }
    IronvellumDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                if (lifterName.isBlank()) {
                    UiText.themed(R.string.comments_report_title_unnamed, R.string.comments_report_title_unnamed__t).asString()
                } else {
                    stringResource(R.string.comments_report_title, lifterName)
                },
            )
        },
        text = {
            Column {
                Text(
                    stringResource(R.string.comments_report_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = IronvellumColors.InkMuted,
                )
                Spacer(Modifier.height(10.dp))
                // Two rows of two: four pills in one row clipped CHEATING on a
                // 360dp dialog.
                ReportReason.entries.chunked(2).forEach { pair ->
                    Row(
                        Modifier.fillMaxWidth().padding(bottom = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        pair.forEach { option ->
                            IronvellumTabPill(
                                label = option.label(),
                                selected = option == reason,
                                modifier = Modifier.heightIn(min = 48.dp),
                                onClick = { reason = option },
                            )
                        }
                    }
                }
                OutlinedTextField(
                    shape = MaterialTheme.shapes.small,
                    colors = ironvellumFieldColors(),
                    value = note,
                    onValueChange = { note = it.take(WireLimits.REPORT_NOTE_MAX) },
                    label = { Text(stringResource(R.string.comments_report_note_label)) },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth(),
                )
                Text(
                    "${note.length} / ${WireLimits.REPORT_NOTE_MAX}",
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = ChakraPetch,
                    color = IronvellumColors.InkMuted,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
        },
        confirmButton = {
            IronvellumButton(
                label = stringResource(R.string.comments_report_send_button),
                onClick = { reason?.let { onSend(it, note.trim()) } },
                enabled = reason != null,
            )
        },
        dismissButton = {
            IronvellumButton(label = stringResource(R.string.common_cancel), onClick = onDismiss, quiet = true)
        },
    )
}

@Composable
private fun ReportReason.label(): String = stringResource(
    when (this) {
        ReportReason.SPAM -> R.string.comments_report_reason_spam
        ReportReason.ABUSE -> R.string.comments_report_reason_abuse
        ReportReason.CHEATING -> R.string.comments_report_reason_cheating
        ReportReason.OTHER -> R.string.comments_report_reason_other
    },
)
