package com.ironvellum.app.ui.train

import com.ironvellum.app.R
import com.ironvellum.app.data.EffortSetting
import com.ironvellum.app.data.Units
import com.ironvellum.app.data.Words
import com.ironvellum.app.domain.Effort
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.IosShare
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import android.net.Uri
import com.ironvellum.app.domain.PhotoKind
import com.ironvellum.app.domain.ProgressPhoto
import com.ironvellum.app.ui.stats.trialDay
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.ironvellum.app.data.Repository
import com.ironvellum.app.data.cloud.CloudSyncWorker
import com.ironvellum.app.domain.Energy
import com.ironvellum.app.domain.SetKind
import com.ironvellum.app.domain.Variation
import com.ironvellum.app.domain.EnergyConfidence
import com.ironvellum.app.domain.EnergyEstimate
import com.ironvellum.app.domain.Exercise
import com.ironvellum.app.domain.ExerciseMetric
import com.ironvellum.app.domain.MovementDifficulty
import com.ironvellum.app.domain.SealedEdit
import com.ironvellum.app.domain.SessionAudience
import com.ironvellum.app.domain.RepMax
import com.ironvellum.app.domain.SessionPeaks
import com.ironvellum.app.domain.SessionClock
import com.ironvellum.app.domain.LoadUnit

import com.ironvellum.app.domain.SessionSet
import com.ironvellum.app.domain.SetRecords
import com.ironvellum.app.domain.TrialDraft
import com.ironvellum.app.domain.UiText
import com.ironvellum.app.domain.WorkoutSession
import com.ironvellum.app.domain.WorkoutShare
import com.ironvellum.app.domain.elapsedSeconds
import com.ironvellum.app.domain.fmt
import com.ironvellum.app.ui.asString
import com.ironvellum.app.ui.components.AchievementOverlay
import com.ironvellum.app.ui.components.CelebrationPage
import com.ironvellum.app.ui.components.InfoNotice
import com.ironvellum.app.ui.components.InkChip
import com.ironvellum.app.ui.components.InkDivider
import com.ironvellum.app.ui.components.InkPanel
import com.ironvellum.app.ui.components.InkSegmented
import com.ironvellum.app.ui.components.IronvellumButton
import com.ironvellum.app.ui.components.IronvellumDialog
import com.ironvellum.app.ui.components.ListRow
import com.ironvellum.app.ui.components.ListRowHeight
import com.ironvellum.app.ui.components.PushedHeader
import com.ironvellum.app.ui.components.SectionHeader
import com.ironvellum.app.ui.components.ShareCardDialog
import com.ironvellum.app.ui.components.deedPages
import com.ironvellum.app.ui.components.formatDate
import com.ironvellum.app.ui.components.metricTotals
import com.ironvellum.app.ui.components.setFigure
import com.ironvellum.app.ui.ironvellumRepository
import com.ironvellum.app.ui.theme.IronvellumColors
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class WorkoutDetailUi(
    val session: WorkoutSession? = null,
    val sets: List<SessionSet> = emptyList(),
    /** True once the history stream has emitted at least once. */
    val loaded: Boolean = false,
    /** Estimated burn for the session; null when nothing can be computed. */
    val energy: EnergyEstimate? = null,
    /** Catalogue by id, for unit-correct rendering and the share card. */
    val exercises: Map<Long, Exercise> = emptyMap(),
)

/** The detail's view model, one per workout in the current [androidx.lifecycle.ViewModelStoreOwner]. */
@Composable
fun rememberWorkoutDetailViewModel(sessionId: Long): WorkoutDetailViewModel = viewModel(
    key = "workout-detail-$sessionId",
    factory = viewModelFactory {
        initializer {
            WorkoutDetailViewModel(
                ironvellumRepository(),
                sessionId,
                this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY]!!.applicationContext,
            )
        }
    },
)

class WorkoutDetailViewModel(
    private val repo: Repository,
    private val sessionId: Long,
    private val appContext: android.content.Context,
) : ViewModel() {
    // The log source of truth is the completed-session stream: a session absent from it
    // is genuinely not viewable, so the screen renders "not found" honestly.
    val ui: StateFlow<WorkoutDetailUi> = combine(
        repo.observeWorkout(sessionId),
        repo.observeStats(),
        repo.observeExercises(),
    ) { hit, stats, exercises ->
        val session = hit?.first
        val sets = hit?.second.orEmpty()
        val byId = exercises.associateBy { it.id }
        val bodyKg = session?.let { SetRecords.bodyweightLookup(stats)(it.startedAtMs).takeIf { kg -> kg > 0.0 } }
        val minutes = session?.elapsedSeconds()?.div(60)?.toInt()
        WorkoutDetailUi(
            session = session,
            sets = sets,
            loaded = true,
            energy = session?.let { Energy.sessionKcal(sets, byId, bodyKg, minutes) },
            exercises = byId,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), WorkoutDetailUi())

    /** This trial's per-exercise notes, for the share card. */
    val exerciseNotes: StateFlow<Map<Long, String>> =
        repo.observeExerciseNotes(sessionId)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyMap())

    /** What the trial's rite prescribed, for the share card's squares; empty until loaded. */
    val shareTargets: StateFlow<Map<Long, Int>> =
        flow { emit(repo.exerciseTargets(sessionId)) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyMap())

    /**
     * The records this trial set, judged against the trials completed before
     * it and none after, so the share shows the same 🏆 the victory screen did.
     */
    val sharePeaks: StateFlow<List<SessionPeaks.Peak>> = combine(
        repo.observeHistory(),
        repo.observeStats(),
        repo.observeExercises(),
    ) { history, stats, catalogue ->
        val hit = history.firstOrNull { it.first.id == sessionId } ?: return@combine emptyList()
        val session = hit.first
        val metrics = catalogue.associate { it.id to it.metric }
        val byId = catalogue.associateBy { it.id }
        val bodyweightAt = SetRecords.bodyweightLookup(stats)
        val book = RepMax.book(
            history,
            excludeSessionId = sessionId,
            beforeMs = session.completedAtMs ?: session.startedAtMs,
        ) { metrics[it.exerciseId] }
        SessionPeaks.of(hit.second, book, bodyweightAt(session.startedAtMs), deload = session.deload) { byId[it.exerciseId] }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /**
     * Written locally, then pushed at once: a lifter who hides a workout
     * expects it gone from allies' feeds now, not after the daily sync. The
     * history stream re-emits with the new value, so the picker settles from
     * the database rather than from a local guess.
     */
    fun setAudience(audience: SessionAudience) {
        viewModelScope.launch {
            repo.setSessionAudience(sessionId, audience)
            CloudSyncWorker.pushNow(appContext)
        }
    }
    fun setDuration(durationSec: Int?) {
        viewModelScope.launch {
            repo.setSessionDurationOverride(sessionId, durationSec)
            CloudSyncWorker.pushNow(appContext)
        }
    }


    // ------------------------------------------------------------ amending
    // The draft lives here, not in the composable, so a rotation mid-edit
    // keeps it. Nothing reaches the database until confirmSave().

    private val _draft = MutableStateFlow<TrialDraft?>(null)
    val draft: StateFlow<TrialDraft?> = _draft.asStateFlow()

    /** The settled XP change awaiting the lifter's yes; null when not asking. */
    private val _pendingSave = MutableStateFlow<SealedEdit.Settlement?>(null)
    val pendingSave: StateFlow<SealedEdit.Settlement?> = _pendingSave.asStateFlow()

    private val _amendError = MutableStateFlow<UiText?>(null)
    val amendError: StateFlow<UiText?> = _amendError.asStateFlow()

    /** Deeds an in-window amendment newly earned, as the page that announces them once. */
    private val _earnedDeeds = MutableStateFlow<List<CelebrationPage>>(emptyList())
    internal val earnedDeeds: StateFlow<List<CelebrationPage>> = _earnedDeeds.asStateFlow()

    fun dismissEarnedDeeds() {
        _earnedDeeds.value = emptyList()
    }

    fun startAmend() {
        val sets = ui.value.sets
        if (ui.value.session?.completedAtMs == null || sets.isEmpty()) return
        _draft.value = TrialDraft.of(sets)
    }

    fun changeDraft(change: (TrialDraft) -> TrialDraft) {
        _draft.update { it?.let(change) }
    }

    fun cancelAmend() {
        _draft.value = null
        _pendingSave.value = null
    }

    fun requestSave() {
        val draft = _draft.value ?: return
        viewModelScope.launch {
            runCatching { repo.previewSealedEdit(sessionId, draft) }
                .onSuccess { _pendingSave.value = it }
                .onFailure { _amendError.value = it.message?.let { m -> UiText.Raw(m) } ?: UiText.themed(R.string.workoutdetail_amend_failed, R.string.workoutdetail_amend_failed__t) }
        }
    }

    fun dismissSave() {
        _pendingSave.value = null
    }

    /** Written locally, then pushed at once, like the audience. */
    fun confirmSave() {
        val draft = _draft.value ?: return
        _pendingSave.value = null
        viewModelScope.launch {
            runCatching { repo.editSealedTrial(sessionId, draft) }
                .onSuccess { result ->
                    _draft.value = null
                    _earnedDeeds.value = deedPages(result.newTitles, repo.observeSex().first())
                    CloudSyncWorker.pushNow(appContext)
                }
                .onFailure { _amendError.value = it.message?.let { m -> UiText.Raw(m) } ?: UiText.themed(R.string.workoutdetail_amend_failed, R.string.workoutdetail_amend_failed__t) }
        }
    }

    /** What the draft would move the trial's XP by, for the Save label. */
    suspend fun previewXp(draft: TrialDraft): Int = repo.previewSealedEdit(sessionId, draft).applied

    fun dismissAmendError() {
        _amendError.value = null
    }

    /**
     * Gives the trial's XP and strength back to the ledger and drops its sets, then leaves the
     * screen: the history stream would otherwise re-emit and show "not found" first.
     */
    fun delete(onDone: () -> Unit) {
        viewModelScope.launch {
            repo.deleteWorkout(sessionId)
            onDone()
        }
    }

    /**
     * The photo kept for this workout's day (one a day, shared by that day's workouts), or null. Read with the zone
     * the stored day was made in, the device's, as the history does.
     */
    val photo: StateFlow<ProgressPhoto?> = combine(repo.observeWorkout(sessionId), repo.photoLibrary.photos) { hit, photos ->
        val day = hit?.first?.takeIf { it.completedAtMs != null }?.let { trialDay(it, java.time.ZoneId.systemDefault()).toEpochDay() }
        photos.firstOrNull { it.kind == PhotoKind.WORKOUT && it.day == day }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    var photoSaving by mutableStateOf(false)
        private set
    var photoFailed by mutableStateOf(false)
        private set

    /** The picture on this phone, or null (no photo, or a restore that has not been given its folder yet). */
    fun photoFile(photo: ProgressPhoto?): java.io.File? = photo?.let { repo.photoLibrary.store?.file(it.fileName)?.takeIf { f -> f.isFile } }

    /** Keeps [uri] as the day's photo, replacing the one there; it moves to this workout. */
    fun savePhoto(uri: Uri, cleanup: () -> Unit) {
        val session = ui.value.session?.takeIf { it.completedAtMs != null }
        if (session == null || photoSaving) { cleanup(); return }
        photoSaving = true
        photoFailed = false
        viewModelScope.launch {
            runCatching {
                repo.photoLibrary.saveWorkout(appContext, uri, sessionId, trialDay(session, java.time.ZoneId.systemDefault()).toEpochDay())
            }.onFailure { photoFailed = true }
            photoSaving = false
        }.invokeOnCompletion { cleanup() }
    }

    fun removePhoto() {
        val id = photo.value?.id ?: return
        viewModelScope.launch { repo.photoLibrary.delete(id) }
    }
}

/**
 * The full record of one trial: nothing hidden. The shared note is feed material; the private
 * note is device-only and is labelled as such. Deleting lives here, behind a confirm that names
 * the XP and strength it gives back.
 */
@Composable
fun WorkoutDetailScreen(
    sessionId: Long,
    onBack: () -> Unit,
    viewModel: WorkoutDetailViewModel = rememberWorkoutDetailViewModel(sessionId),
    onSaveWorkout: ((Long) -> Unit)? = null,
) {
    val ui by viewModel.ui.collectAsStateWithLifecycle()
    val draft by viewModel.draft.collectAsStateWithLifecycle()
    val pendingSave by viewModel.pendingSave.collectAsStateWithLifecycle()
    val amendError by viewModel.amendError.collectAsStateWithLifecycle()
    val earnedDeeds by viewModel.earnedDeeds.collectAsStateWithLifecycle()
    val exerciseNotes by viewModel.exerciseNotes.collectAsStateWithLifecycle()
    val shareTargets by viewModel.shareTargets.collectAsStateWithLifecycle()
    val sharePeaks by viewModel.sharePeaks.collectAsStateWithLifecycle()
    val photo by viewModel.photo.collectAsStateWithLifecycle()
    var sharing by remember { mutableStateOf(false) }
    var confirmDiscard by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    var pickAudience by remember { mutableStateOf(false) }
    var editDuration by remember { mutableStateOf(false) }
    // Back while amending asks before dropping edits; an untouched draft just closes.
    val leaveAmend = {
        if (draft != TrialDraft.of(ui.sets)) confirmDiscard = true else viewModel.cancelAmend()
    }
    BackHandler(enabled = draft != null, onBack = leaveAmend)

    Column(Modifier.fillMaxSize().imePadding()) {
    Column(
        Modifier
            .weight(1f)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp),
    ) {
        Spacer(Modifier.height(20.dp))
        PushedHeader(
            if (draft != null) UiText.themed(R.string.workoutdetail_amend_title, R.string.workoutdetail_amend_title__t).asString() else ui.session?.let { session ->
                session.title.ifBlank { session.label }.let { title ->
                    if (session.deload) UiText.themed(R.string.manual_deload_session_title, R.string.manual_deload_session_title__t, title).asString() else title
                }
            } ?: Words.trial.c,
            onBack = { if (draft != null) leaveAmend() else onBack() },
            actions = {
                ui.session?.takeIf { draft == null }?.let { session ->
                    if (session.completedAtMs != null && ui.sets.isNotEmpty()) {
                        InkChip(
                            stringResource(R.string.workoutdetail_amend_button),
                            icon = Icons.Outlined.Edit,
                            description = UiText.themed(R.string.workoutdetail_amend_description, R.string.workoutdetail_amend_description__t).asString(),
                            onClick = viewModel::startAmend,
                        )
                    }
                    InkChip(
                        stringResource(R.string.common_share),
                        icon = Icons.Outlined.IosShare,
                        description = UiText.themed(R.string.workoutdetail_share_description, R.string.workoutdetail_share_description__t).asString(),
                        onClick = { sharing = true },
                    )
                }
            },
        )

        val session = ui.session
        when {
            !ui.loaded -> {
                // Brief startup window before the history stream emits; render
                // structure, not a lie about missing data.
            }
            session == null -> Column(
                Modifier.fillMaxWidth().padding(vertical = 40.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    UiText.themed(R.string.workoutdetail_missing_title, R.string.workoutdetail_missing_title__t).asString(),
                    style = MaterialTheme.typography.titleMedium,
                    color = IronvellumColors.Ink,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    UiText.themed(R.string.workoutdetail_missing_body, R.string.workoutdetail_missing_body__t).asString(),
                    style = MaterialTheme.typography.bodyMedium,
                    color = IronvellumColors.InkMuted,
                )
            }
            draft != null -> draft?.let { current ->
                TrialAmendEditor(
                    draft = current,
                    exercises = ui.exercises,
                    onChange = viewModel::changeDraft,
                    onSave = viewModel::requestSave,
                    onCancel = leaveAmend,
                    showSaveBar = false,
                )
            }
            else -> {
                // Tapping the kcal readout reveals the formula behind it — a
                // number without its basis asks for blind trust.
                var showBasis by remember { mutableStateOf(false) }
                DetailHeader(session, ui.energy, showBasis) { showBasis = !showBasis }
                WorkoutSets(sets = ui.sets, exercises = ui.exercises)
                if (session.completedAtMs != null) {
                    ListRow(
                        label = stringResource(R.string.workoutdetail_duration_label),
                        value = SessionClock.activityDuration(session.elapsedSeconds() ?: 0),
                        onClickLabel = stringResource(R.string.workoutdetail_duration_edit),
                        onClick = { editDuration = true },
                    )
                }
                NotesCard(session)
                if (session.completedAtMs != null && ui.sets.any { it.done || it.warmup } && onSaveWorkout != null) {
                    ListRow(
                        label = UiText.themed(R.string.workoutdetail_save_workout, R.string.workoutdetail_save_workout__t).asString(),
                        value = UiText.themed(R.string.workoutdetail_save_workout_description, R.string.workoutdetail_save_workout_description__t).asString(),
                        wrapValue = true,
                        onClick = { onSaveWorkout(session.id) },
                    )
                }
                if (session.completedAtMs != null) {
                    Spacer(Modifier.height(12.dp))
                    WorkoutPhotoCard(
                        file = viewModel.photoFile(photo),
                        dateText = formatDate(session.completedAtMs, stringResource(R.string.workoutlog_date_pattern)),
                        saving = viewModel.photoSaving,
                        failed = viewModel.photoFailed,
                        onPicked = viewModel::savePhoto,
                        onRemove = viewModel::removePhoto,
                    )
                }
                Spacer(Modifier.height(12.dp))
                InkDivider()
                ListRow(
                    label = stringResource(R.string.workoutdetail_audience_label),
                    value = audienceLabel(session.audience),
                    icon = Icons.Outlined.Visibility,
                    contentPadding = PaddingValues(horizontal = 4.dp, vertical = 8.dp),
                    onClick = { pickAudience = true },
                )
                if (session.completedAtMs != null) {
                    Spacer(Modifier.height(28.dp))
                    InkDivider()
                    DeleteRow { confirmDelete = true }
                }
            }
        }
        Spacer(Modifier.height(if (draft != null) 24.dp else 96.dp))
    }
    draft?.takeIf { ui.session != null }?.let { current ->
        val canSave = current.tickedCount > 0
        val xpDelta by produceState<Int?>(null, current, canSave) {
            value = if (canSave) runCatching { viewModel.previewXp(current) }.getOrNull() else null
        }
        AmendSaveBar(canSave = canSave, xpDelta = xpDelta, onSave = viewModel::requestSave, onCancel = leaveAmend)
    }
    }

    if (sharing) {
        ui.session?.let { session ->
            ShareCardDialog(
                render = { includeNotes, includeEffort ->
                    WorkoutShare.format(
                        session,
                        ui.sets,
                        ui.exercises,
                        peaks = sharePeaks,
                        targets = shareTargets,
                        exerciseNotes = exerciseNotes,
                        includeNotes = includeNotes,
                        unit = Units.current,
                        includeEffort = includeEffort,
                        effortScale = EffortSetting.scale,
                        exerciseUnits = Units.exerciseOverrides,
                    )
                },
                hasNotes = exerciseNotes.isNotEmpty(),
                hasEffort = ui.sets.any { it.rpe != null },
                onDismiss = { sharing = false },
            )
        }
    }
    if (editDuration) {
        DurationOverrideDialog(
            durationSec = ui.session?.elapsedSeconds() ?: 0,
            onSave = { viewModel.setDuration(it); editDuration = false },
            onUseRecordedTime = { viewModel.setDuration(null); editDuration = false },
            onDismiss = { editDuration = false },
        )
    }
    pendingSave?.let { settlement ->
        AmendConfirmDialog(settlement, onConfirm = viewModel::confirmSave, onDismiss = viewModel::dismissSave)
    }
    if (pickAudience) {
        ui.session?.let { session ->
            AudienceSheet(session.audience, viewModel::setAudience) { pickAudience = false }
        }
    }
    if (confirmDelete) {
        ui.session?.let { session ->
            IronvellumDialog(
                onDismissRequest = { confirmDelete = false },
                title = { Text(UiText.themed(R.string.workoutdetail_delete_title, R.string.workoutdetail_delete_title__t).asString()) },
                text = {
                    Text(
                        deleteReturnLine(session).asString(),
                        style = MaterialTheme.typography.bodyMedium,
                        color = IronvellumColors.InkMuted,
                    )
                },
                confirmButton = {
                    IronvellumButton(
                        label = stringResource(R.string.workoutdetail_delete_button),
                        onClick = {
                            confirmDelete = false
                            viewModel.delete(onDone = onBack)
                        },
                        danger = true,
                    )
                },
                dismissButton = {
                    IronvellumButton(label = stringResource(R.string.workoutdetail_keep_button), onClick = { confirmDelete = false }, quiet = true)
                },
            )
        }
    }
    if (confirmDiscard) {
        IronvellumDialog(
            onDismissRequest = { confirmDiscard = false },
            title = { Text(stringResource(R.string.workoutdetail_discard_title)) },
            text = { Text(UiText.themed(R.string.workoutdetail_discard_body, R.string.workoutdetail_discard_body__t).asString()) },
            confirmButton = {
                IronvellumButton(
                    label = stringResource(R.string.workoutdetail_discard_button),
                    onClick = {
                        confirmDiscard = false
                        viewModel.cancelAmend()
                    },
                    danger = true,
                )
            },
            dismissButton = {
                IronvellumButton(label = stringResource(R.string.amend_keep_editing_button), onClick = { confirmDiscard = false }, quiet = true)
            },
        )
    }
    amendError?.let { message ->
        InfoNotice(stringResource(R.string.workoutdetail_not_amended_title), message.asString(), onDismiss = viewModel::dismissAmendError)
    }
    AchievementOverlay(pages = earnedDeeds, onDone = viewModel::dismissEarnedDeeds)
}

/** What deleting pays back, said plainly: the ledger loses exactly these two figures. */
private fun deleteReturnLine(session: WorkoutSession): UiText = when {
    session.xpAwarded > 0 && session.strengthScore > 0 ->
        UiText.res(R.string.workoutdetail_delete_return_both, session.xpAwarded, "%,d".fmt(session.strengthScore))
    session.xpAwarded > 0 -> UiText.res(R.string.workoutdetail_delete_return_xp, session.xpAwarded)
    session.strengthScore > 0 -> UiText.res(R.string.workoutdetail_delete_return_strength, "%,d".fmt(session.strengthScore))
    else -> UiText.themed(R.string.workoutdetail_delete_return_none, R.string.workoutdetail_delete_return_none__t)
}

@Composable
private fun audienceLabel(audience: SessionAudience): String = when (audience) {
    SessionAudience.PROFILE -> Words.folio.c
    SessionAudience.FRIENDS -> Words.ally.cpl
    SessionAudience.PRIVATE -> stringResource(R.string.workoutdetail_audience_private)
}

/**
 * Who may see this one trial in the cloud. The stricter of this and the profile visibility wins,
 * so Folio is "whatever my profile says". The line below names the setting it follows.
 */
@Composable
private fun AudienceSheet(audience: SessionAudience, onPick: (SessionAudience) -> Unit, onDone: () -> Unit) {
    IronvellumDialog(
        onDismissRequest = onDone,
        title = { Text(UiText.themed(R.string.workoutdetail_audience_title, R.string.workoutdetail_audience_title__t).asString()) },
        text = {
            Column {
                InkSegmented(
                    options = listOf(
                        SessionAudience.PROFILE to Words.folio.c,
                        SessionAudience.FRIENDS to Words.ally.cpl,
                        SessionAudience.PRIVATE to stringResource(R.string.workoutdetail_audience_private),
                    ),
                    selected = audience,
                    onPick = onPick,
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    when (audience) {
                        SessionAudience.PROFILE -> UiText.themed(R.string.workoutdetail_audience_profile, R.string.workoutdetail_audience_profile__t).asString()
                        SessionAudience.FRIENDS -> UiText.themed(R.string.workoutdetail_audience_friends, R.string.workoutdetail_audience_friends__t).asString()
                        SessionAudience.PRIVATE -> stringResource(R.string.workoutdetail_audience_private_note)
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = IronvellumColors.InkMuted,
                )
            }
        },
        confirmButton = { IronvellumButton(label = stringResource(R.string.common_done), onClick = onDone) },
    )
}

@Composable
private fun DeleteRow(onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .heightIn(min = ListRowHeight)
            .padding(horizontal = 4.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(Icons.Outlined.Delete, contentDescription = null, tint = IronvellumColors.DangerRed, modifier = Modifier.size(22.dp))
        Text(UiText.themed(R.string.workoutdetail_delete_row, R.string.workoutdetail_delete_row__t).asString(), style = MaterialTheme.typography.bodyMedium, color = IronvellumColors.DangerRed)
    }
}

/** The shared and private notes in one neutral card, each captioned with who can read it. */
@Composable
private fun NotesCard(session: WorkoutSession) {
    if (session.note.isBlank() && session.privateNote.isBlank()) return
    Spacer(Modifier.height(16.dp))
    InkPanel(Modifier.fillMaxWidth()) {
        if (session.note.isNotBlank()) {
            Text(session.note, style = MaterialTheme.typography.bodyMedium, color = IronvellumColors.Ink)
            Spacer(Modifier.height(6.dp))
            NoteCaption(Icons.Outlined.IosShare, UiText.themed(R.string.workoutdetail_note_shared, R.string.workoutdetail_note_shared__t).asString())
        }
        if (session.note.isNotBlank() && session.privateNote.isNotBlank()) Spacer(Modifier.height(16.dp))
        if (session.privateNote.isNotBlank()) {
            Text(session.privateNote, style = MaterialTheme.typography.bodyMedium, color = IronvellumColors.Ink)
            Spacer(Modifier.height(6.dp))
            NoteCaption(Icons.Filled.Lock, stringResource(R.string.workoutdetail_note_private))
        }
    }
}

@Composable
private fun NoteCaption(icon: ImageVector, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Icon(icon, contentDescription = null, tint = IronvellumColors.InkMuted, modifier = Modifier.size(14.dp))
        Text(text, style = MaterialTheme.typography.bodySmall, color = IronvellumColors.InkMuted)
    }
}

@Composable
private fun DetailHeader(
    session: WorkoutSession,
    energy: EnergyEstimate?,
    showBasis: Boolean,
    onToggleBasis: () -> Unit,
) {
    Text(
        listOfNotNull(formatDate(session.completedAtMs ?: session.startedAtMs, stringResource(R.string.workoutlog_date_pattern)), trialDuration(session)?.asString())
            .joinToString(" · "),
        style = MaterialTheme.typography.bodySmall,
        color = IronvellumColors.InkMuted,
        modifier = Modifier.padding(start = 2.dp, top = 2.dp),
    )
    session.editedAtMs?.let { amended ->
        Text(
            UiText.res(R.string.workoutdetail_amended_on, formatDate(amended)).asString(),
            style = MaterialTheme.typography.bodySmall,
            color = IronvellumColors.InkMuted,
            modifier = Modifier.padding(start = 2.dp),
        )
    }
    Row(
        Modifier.fillMaxWidth().padding(start = 2.dp, top = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        // XP is the one earned figure, so it alone is gold; strength is a plain figure.
        Figure("+${session.xpAwarded}", stringResource(R.string.workoutdetail_figure_xp), IronvellumColors.SovereignGold)
        if (session.strengthScore > 0) {
            val strength = "%,d".fmt(session.strengthScore)
            Figure(strength, stringResource(R.string.workoutdetail_figure_strength), IronvellumColors.Ink)
        }
        Spacer(Modifier.weight(1f))
        if (energy != null) {
            Text(
                when (energy.confidence) {
                    EnergyConfidence.MEASURED -> UiText.res(R.string.workoutdetail_kcal_measured, energy.kcal).asString()
                    EnergyConfidence.ESTIMATED -> UiText.res(R.string.workoutdetail_kcal_estimated, energy.kcal).asString()
                    EnergyConfidence.COARSE -> UiText.res(R.string.workoutdetail_kcal_coarse, energy.kcal).asString()
                },
                style = MaterialTheme.typography.bodySmall,
                color = IronvellumColors.InkMuted,
                textDecoration = TextDecoration.Underline,
                modifier = Modifier
                    .clickable(role = Role.Button, onClickLabel = stringResource(R.string.workoutdetail_kcal_basis_label), onClick = onToggleBasis)
                    .heightIn(min = 48.dp)
                    .wrapContentHeight(Alignment.CenterVertically),
            )
        }
    }
    if (showBasis && energy != null) {
        Text(
            energyBasisCopy(energy).asString(),
            style = MaterialTheme.typography.bodySmall,
            color = IronvellumColors.InkMuted,
            modifier = Modifier.padding(start = 2.dp),
        )
        energy.missing.forEach { name ->
            Spacer(Modifier.height(4.dp))
            Text(
                UiText.themed(R.string.workoutdetail_energy_missing, R.string.workoutdetail_energy_missing__t, name).asString(),
                style = MaterialTheme.typography.bodySmall,
                color = IronvellumColors.InkMuted,
                modifier = Modifier.padding(start = 2.dp),
            )
        }
    }
}

/** A headline figure: the number large, its unit small beside it. */
@Composable
private fun Figure(value: String, unit: String, color: Color) {
    Text(
        buildAnnotatedString {
            append(value)
            withStyle(SpanStyle(fontSize = 12.sp, letterSpacing = 0.5.sp)) { append(" $unit") }
        },
        style = MaterialTheme.typography.titleLarge,
        fontWeight = FontWeight.Bold,
        color = color,
    )
}

private fun energyBasisCopy(energy: EnergyEstimate): UiText = when (energy.confidence) {
    EnergyConfidence.MEASURED -> UiText.res(R.string.workoutdetail_basis_measured)
    EnergyConfidence.ESTIMATED -> UiText.res(R.string.workoutdetail_basis_estimated, energy.basis)
    // Lifting logs reps, not minutes, so working time is inferred from set count.
    EnergyConfidence.COARSE -> UiText.res(R.string.workoutdetail_basis_coarse, energy.basis)
}

@Composable
private fun WorkoutSets(sets: List<SessionSet>, exercises: Map<Long, Exercise>) {
    SectionHeader(stringResource(R.string.workoutdetail_work_header))
    // Per-exercise groups in position order, sets in set order within each.
    val groups = sets
        .groupBy { it.exercisePosition }
        .toSortedMap()
        .map { (_, groupSets) -> groupSets.sortedBy { it.setIndex } }
    // Supersets are numbered in the order the trial reached them.
    val supersetNumber = com.ironvellum.app.domain.Supersets.numbers(groups.map { it.firstOrNull()?.supersetGroup })
    // The first movement opens; the rest fold to one line each until tapped.
    var open by remember { mutableStateOf(setOf(0)) }
    groups.forEachIndexed { groupIndex, groupSets ->
        val first = groupSets.first()
        val hold = MovementDifficulty.isHoldSet(exercises[first.exerciseId]?.metric, first.exerciseName, first.modifiers)
        // A legacy hold catalogued as REPS still holds seconds, so the hold
        // detection overrides the catalogue before anything counts reps.
        val metric = if (hold) ExerciseMetric.HOLD else exercises[first.exerciseId]?.metric ?: ExerciseMetric.REPS
        val weighted = exercises[first.exerciseId]?.isWeighted == true
        val working = groupSets.filter { !it.warmup }.ifEmpty { groupSets }
        val doneWorking = working.filter { it.done }
        // Seconds are seconds, attempts are attempts: never summed as reps.
        val totals = metricTotals(doneWorking) { metric }
        val summary = when {
            doneWorking.isEmpty() -> null
            metric == ExerciseMetric.REPS ->
                UiText.res(R.string.workoutdetail_best, setText(doneWorking.maxWith(compareBy({ it.weightKg ?: 0.0 }, { it.reps })), metric, hold, weighted)).asString()
            metric == ExerciseMetric.HOLD ->
                UiText.res(R.string.workoutdetail_best, setText(doneWorking.maxBy { it.durationSec ?: it.reps }, metric, hold, weighted)).asString()
            metric == ExerciseMetric.ATTEMPTS_GRADE ->
                UiText.plural(R.plurals.workoutdetail_attempts_count, totals.attempts).asString() +
                    (doneWorking.mapNotNull { it.grade?.takeIf(String::isNotBlank) }.distinct().takeIf { it.isNotEmpty() }?.joinToString(" · ", " · ") ?: "")
            metric == ExerciseMetric.DISTANCE_TIME -> {
                val distance = setFigure(metric, 0, totals.secondsWorked, totals.km * 1000.0).figure
                val pace = SessionClock.activityPace(first.exerciseName, totals.km * 1000.0, totals.secondsWorked, Units.current == LoadUnit.LB)
                distance + (pace?.let { " · $it" } ?: "")
            }
            else -> setFigure(metric, 0, totals.secondsWorked, null).figure
        }
        val subline = listOfNotNull(
            supersetNumber[groupIndex]?.let { UiText.res(R.string.workoutdetail_superset, it).asString() },
            "${doneWorking.size}/${working.size}",
            summary,
        ).joinToString(" · ")
        // The movement as History and the share text name it: "Pull-up · archer" ([Variation.label]).
        val heading = Variation.label(first.exerciseName, first.modifiers)
        val expanded = groupIndex in open
        val toggle = { open = if (expanded) open - groupIndex else open + groupIndex }
        if (expanded) {
            Spacer(Modifier.height(10.dp))
            InkPanel(Modifier.fillMaxWidth(), contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp)) {
                ExerciseRow(heading, subline, doneWorking.size == working.size && doneWorking.isNotEmpty(), true, 0.dp, toggle)
                // Warm-ups read as such and working sets count from 1 after them.
                var number = 0
                groupSets.forEach { set ->
                    val figure = setText(set, metric, hold, weighted) +
                        set.rpe?.takeIf { set.done }?.let { " · ${Effort.value(it, EffortSetting.scale)}" }.orEmpty() +
                        set.modifiers.takeIf { it.isNotBlank() }?.let { " · $it" }.orEmpty()
                    when {
                        set.warmup -> {
                            val state = stringResource(if (set.warmupDone) R.string.session_warmup_completed else R.string.session_warmup_planned)
                            SetLine("", "${UiText.res(R.string.workoutdetail_set_warmup, figure).asString()} · $state", muted = !set.warmupDone)
                        }
                        else -> {
                            // Drop, Failure and Rest-pause count as working sets and say how they were done.
                            val shown = if (set.kind == SetKind.WORKING) figure else "${set.kind.label} · $figure"
                            SetLine((++number).toString(), if (set.done) shown else UiText.res(R.string.workoutdetail_set_not_done, shown).asString(), muted = !set.done)
                        }
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
        } else {
            if (groupIndex > 0 && (groupIndex - 1) !in open) InkDivider()
            ExerciseRow(heading, subline, doneWorking.size == working.size && doneWorking.isNotEmpty(), false, 4.dp, toggle)
        }
    }
}

/** One movement's header: its single emerald check when every working set is done, name and a one-line summary. */
@Composable
private fun ExerciseRow(
    name: String,
    subline: String,
    allDone: Boolean,
    expanded: Boolean,
    horizontalPadding: Dp,
    onToggle: () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClickLabel = stringResource(if (expanded) R.string.workoutdetail_sets_fold else R.string.workoutdetail_sets_show), onClick = onToggle)
            .heightIn(min = 56.dp)
            .padding(horizontal = horizontalPadding),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(Modifier.size(18.dp)) {
            if (allDone) Icon(Icons.Filled.Check, contentDescription = stringResource(R.string.workoutdetail_sets_all_done), tint = IronvellumColors.Emerald, modifier = Modifier.fillMaxSize())
        }
        Column(Modifier.weight(1f)) {
            Text(name, style = MaterialTheme.typography.titleMedium, color = IronvellumColors.Ink)
            Text(subline, style = MaterialTheme.typography.bodySmall, color = IronvellumColors.InkMuted)
        }
        Icon(
            if (expanded) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown,
            contentDescription = null,
            tint = IronvellumColors.InkMuted,
        )
    }
}


@Composable
private fun DurationOverrideDialog(
    durationSec: Int,
    onSave: (Int) -> Unit,
    onUseRecordedTime: () -> Unit,
    onDismiss: () -> Unit,
) {
    var text by remember(durationSec) { mutableStateOf(workoutDurationInput(durationSec)) }
    val parsed = parseWorkoutDuration(text)
    IronvellumDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.workoutdetail_duration_title)) },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it.take(12) },
                label = { Text(stringResource(R.string.workoutdetail_duration_field)) },
                singleLine = true,
                isError = parsed == null,
                supportingText = { Text(stringResource(R.string.workoutdetail_duration_hint)) },
                modifier = Modifier.fillMaxWidth(),
            )
        },
        dismissButton = { IronvellumButton(stringResource(R.string.workoutdetail_duration_recorded), onUseRecordedTime, quiet = true) },
        confirmButton = { IronvellumButton(stringResource(R.string.common_save), { parsed?.let(onSave) }, enabled = parsed != null) },
    )
}

internal fun parseWorkoutDuration(text: String): Int? {
    val parts = text.trim().split(':')
    if (parts.size !in 1..3 || parts.any { it.isBlank() || it.any { ch -> !ch.isDigit() } }) return null
    val values = parts.map { it.toLongOrNull() ?: return null }
    val seconds = when (values.size) {
        1 -> values[0] * 60
        2 -> values[0] * 60 + values[1]
        else -> values[0] * 3600 + values[1] * 60 + values[2]
    }
    if (values.size > 1 && values.last() >= 60 || values.size == 3 && values[1] >= 60) return null
    return seconds.takeIf { it in 1..604_800 }?.toInt()
}
internal fun workoutDurationInput(seconds: Int): String {
    val total = seconds.coerceAtLeast(0)
    val h = total / 3600
    val m = total % 3600 / 60
    val s = total % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%d:%02d".format(m, s)
}
/** One set as a plain 44dp row: its number, then the figure. */
@Composable
private fun SetLine(label: String, text: String, muted: Boolean) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 44.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            label,
            style = MaterialTheme.typography.labelMedium,
            color = IronvellumColors.InkMuted,
            textAlign = TextAlign.Center,
            modifier = Modifier.width(18.dp),
        )
        Text(
            text,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
            color = if (muted) IronvellumColors.InkMuted else IronvellumColors.Ink,
        )
    }
}

/** One set's figure in its own unit: "90 kg × 5", "45s", "12 reps", a climb's attempts. */
@Composable
private fun setText(set: SessionSet, metric: ExerciseMetric, hold: Boolean, weighted: Boolean): String {
    val kg = set.weightKg ?: 0.0
    return when {
        hold -> "${set.durationSec ?: set.reps}s" + if (kg > 0.0) " × ${Units.withUnit(kg, set.exerciseName)}" else ""
        metric == ExerciseMetric.ATTEMPTS_GRADE ->
            // The grade is the climb's identity; the weight slot is not (a boulder problem carries no load).
            UiText.plural(R.plurals.workoutdetail_attempts_count, set.reps).asString() + set.grade?.takeIf { it.isNotBlank() }?.let { " · $it" }.orEmpty()
        metric == ExerciseMetric.DISTANCE_TIME -> {
            val distance = setFigure(metric, set.reps, set.durationSec, set.distanceM).figure
            distance + (SessionClock.activityPace(set.exerciseName, set.distanceM, set.durationSec, Units.current == LoadUnit.LB)?.let { " · $it" } ?: "")
        }
        // A barbell lift with no load is unset, not bodyweight.
        weighted && kg <= 0.0 -> UiText.plural(R.plurals.common_reps_count, set.reps).asString()
        kg > 0.0 -> "${Units.withUnit(kg, set.exerciseName)} × ${set.reps}"
        else -> UiText.plural(R.plurals.common_reps_count, set.reps).asString()
    }
}
