package com.ironvellum.app.data.cloud

import com.ironvellum.app.R
import com.ironvellum.app.data.Repository
import com.ironvellum.app.data.MessageException
import com.ironvellum.app.data.Words
import com.ironvellum.app.data.AppearanceStore
import com.ironvellum.app.data.EffortSetting
import com.ironvellum.app.data.Units
import androidx.compose.runtime.snapshots.Snapshot
import com.ironvellum.app.domain.Exercise
import com.ironvellum.app.domain.FeedCard
import com.ironvellum.app.domain.FeedCardJson
import com.ironvellum.app.domain.RepBook
import com.ironvellum.app.domain.SnapshotInput
import com.ironvellum.app.domain.WebSnapshotBuilder
import com.ironvellum.app.domain.WebSnapshotJson
import com.ironvellum.app.ui.program.WebFatigueText
import com.ironvellum.app.ui.theme.WebAppearance
import com.ironvellum.app.data.messageText
import com.ironvellum.app.data.cloud.Cloud.failure
import com.ironvellum.app.domain.LiftBoards
import com.ironvellum.app.domain.PlayerProfile
import com.ironvellum.app.domain.Circle
import com.ironvellum.app.data.db.SyncStateEntity
import com.ironvellum.app.domain.JoinStatus
import com.ironvellum.app.domain.isValidInviteCode
import com.ironvellum.app.domain.SetRecords
import com.ironvellum.app.domain.SessionSet
import com.ironvellum.app.domain.SetKind
import com.ironvellum.app.domain.blockKey
import com.ironvellum.app.domain.Titles
import com.ironvellum.app.domain.Xp
import com.ironvellum.app.domain.WorkoutSession
import com.ironvellum.app.domain.SessionAudience
import com.ironvellum.app.domain.UiText

import io.github.jan.supabase.postgrest.exception.PostgrestRestException
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.query.Columns
import io.github.jan.supabase.postgrest.query.Order
import io.github.jan.supabase.postgrest.query.Count
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.Objects
import kotlinx.serialization.json.put
import kotlinx.serialization.json.buildJsonObject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonPrimitive

internal sealed interface SnapshotDecision {
    data class TooLarge(val bytes: Int) : SnapshotDecision
    data object Unchanged : SnapshotDecision
    data object Upload : SnapshotDecision
}

/** The one size check: [WebSnapshotJson.jsonbTextBytes] is what the server's cap reads, so it is what is refused here. */
internal fun snapshotDecision(json: String, serverHash: String?): SnapshotDecision {
    val bytes = WebSnapshotJson.jsonbTextBytes(json)
    return when {
        bytes > WireLimits.SNAPSHOT_MAX_BYTES -> SnapshotDecision.TooLarge(bytes)
        WebSnapshotJson.contentHash(json) == serverHash -> SnapshotDecision.Unchanged
        else -> SnapshotDecision.Upload
    }
}

/**
 * [runCatching] that lets a cancelled coroutine stay cancelled: the plain one turns the cancellation into a
 * failed [Result], which a push then reports as a sync problem and carries on past.
 */
internal inline fun <T> attempt(block: () -> T): Result<T> = try {
    Result.success(block())
} catch (e: CancellationException) {
    throw e
} catch (e: Throwable) {
    Result.failure(e)
}

/** Screen text for a message this file raises: left unresolved, so whoever shows it does so in the mode and language then. */
private fun cloudText(@androidx.annotation.StringRes id: Int, vararg args: Any): UiText = UiText.res(id, *args)

private fun cloudThemed(
    @androidx.annotation.StringRes plain: Int,
    @androidx.annotation.StringRes themed: Int,
    vararg args: Any,
): UiText = UiText.themed(plain, themed, *args)

/**
 * Single source of truth for which sets are cloud-eligible. A set with a blank
 * exercise name cannot satisfy the session_sets conflict key, so pushing it
 * would be refused; both the set loop and the watermark decision route through
 * here so a skipped set can never be silently marked as pushed.
 */
internal fun partitionPushable(sets: List<SessionSet>): Pair<List<SessionSet>, List<SessionSet>> =
    sets.partition { it.exerciseName.isNotBlank() }

/**
 * The deletions waiting on this phone are the last signed-in account's: a trial
 * deleted while signed out, or while another account was in, must not be
 * deleted from whoever signs in next, whose cloud may hold a different trial
 * under the same local id (a second phone). So when [signedIn] is not the
 * [owner] of the waiting tombstones, they are dropped; the pending cloud rows
 * of the old owner stay, which is the safe side of a missed delete.
 */
internal fun tombstonesToDrop(owner: String?, signedIn: String, pending: List<Long>): List<Long> =
    if (owner == signedIn) emptyList() else pending

/**
 * Everything that leaves the device through PostgREST: aggregates, completed
 * measurements (StatEntry) and HealthDay rows — the cloud schema has no table
 * for them on purpose.
 */
class CloudSync private constructor(
    private val repo: Repository,
    private val account: AccountRepository,
    private val appearance: AppearanceStore,
    private val pushClientOverride: io.github.jan.supabase.SupabaseClient?,
    private val pushAccountOverride: Account?,
    private val restPreferences: (String) -> com.ironvellum.app.domain.RestRules.Preferences,
) {
    constructor(repo: Repository, account: AccountRepository, appearance: AppearanceStore, restPreferences: (String) -> com.ironvellum.app.domain.RestRules.Preferences = { com.ironvellum.app.domain.RestRules.EMPTY_PREFERENCES }) :
        this(repo, account, appearance, null, null, restPreferences)

    // Overrides are initialized before the scope observer, so isolated clients cannot scope real pending deletions.
    internal constructor(
        repo: Repository,
        account: AccountRepository,
        client: io.github.jan.supabase.SupabaseClient,
        appearance: AppearanceStore,
        identity: Account,
    ) : this(repo, account, appearance, client, identity, { com.ironvellum.app.domain.RestRules.EMPTY_PREFERENCES })

    internal var snapshotClock: () -> Long = System::currentTimeMillis
    internal var snapshotJsonForTest: ((String) -> String)? = null

    // Read cache + single-flight for the social reads. See CloudReadCache.
    private val cache = CloudReadCache()
    // Declared before init: the sign-in collector below uses it.
    private val tombstoneLock = Mutex()
    // One push at a time: the daily worker, a crest wear and the Account screen all call push(), and two
    // overlapping runs would each upload the same sessions and race on the watermark.
    private val pushLock = Mutex()
    // The last schema version a probe returned, for the backend and lifter it came from.
    private var knownSchema: Triple<String, String, Int>? = null
    // Push watermark lives in Room (`sync_state`), read per push below.

    private class InboxSnapshot(val userId: String, val client: io.github.jan.supabase.SupabaseClient) {
        var nextRead = 0L
        var publishedRead = 0L
        var seenAtMs: Long? = null
        var items: List<InboxItem> = emptyList()
    }

    private val inboxStateLock = Any()
    private var inboxSnapshot: InboxSnapshot? = null
    private val _inboxUnread = MutableStateFlow(0)

    private fun inboxClient() = pushClientOverride?.let { Result.success(it) } ?: Cloud.requireConfigured

    private fun currentInboxScope(userId: String?, client: io.github.jan.supabase.SupabaseClient?): Boolean =
        account.account.value?.userId == userId && inboxClient().getOrNull() === client

    /** Called under inboxStateLock; a scope's observed server seen-time never moves backwards. */
    private fun observeSeen(state: InboxSnapshot, seenAtMs: Long?) {
        val previous = state.seenAtMs
        if (seenAtMs != null && (previous == null || seenAtMs > previous)) state.seenAtMs = seenAtMs
    }

    private fun inboxState(userId: String, client: io.github.jan.supabase.SupabaseClient): InboxSnapshot {
        if (!currentInboxScope(userId, client)) throw CancellationException("Inbox scope changed")
        return inboxSnapshot?.takeIf { it.userId == userId && it.client === client }
            ?: InboxSnapshot(userId, client).also { inboxSnapshot = it; _inboxUnread.value = 0 }
    }

    private fun publishInboxCount(state: InboxSnapshot) {
        if (inboxSnapshot === state && currentInboxScope(state.userId, state.client)) {
            val seenAt = state.seenAtMs
            _inboxUnread.value = if (seenAt == null) state.items.size else state.items.count { it.occurredAtMs > seenAt }
        }
    }

    private suspend fun inboxSeenAt(client: io.github.jan.supabase.SupabaseClient, userId: String): Long? =
        client.postgrest.from("inbox_seen").select(Columns.raw("seen_at")) {
            filter { eq("user_id", userId) }
        }.decodeList<InboxSeenDto>().firstOrNull()?.let { Instant.parse(it.seenAt).toEpochMilli() }

    /**
     * Unread inbox items for the Allies nav dot. Kept current by [inbox] and
     * [markInboxSeen]; 0 when signed out or never fetched.
     */
    val inboxUnread: StateFlow<Int> = _inboxUnread.asStateFlow()

    init {
        // Any account change (sign-out, delete, switch, backend swap) zeroes
        // the count: the next lifter on this phone must not see the previous
        // one's dot. CloudSync lives as long as the app, so does this scope.
        CoroutineScope(SupervisorJob() + Dispatchers.Default).launch {
            combine(account.account.map { it?.userId }, Cloud.config) { userId, config -> userId to config }
                .distinctUntilChanged().collect { (userId, config) ->
                synchronized(inboxStateLock) {
                    // A delayed collector emission must not erase a newer scope's already-published count.
                    if (account.account.value?.userId == userId && Cloud.config.value == config) {
                        val client = inboxClient().getOrNull()
                        if (inboxSnapshot?.userId != userId || inboxSnapshot?.client !== client) {
                            inboxSnapshot = null
                            _inboxUnread.value = 0
                        }
                    }
                }
                if (userId != null && pushClientOverride == null) runCatching { scopeTombstonesTo(userId) }
            }
        }
    }

    /**
     * Forgets the push watermark so the next [push] re-uploads everything.
     *
     * Call after anything that empties the cloud. The watermark is a claim
     * about the SERVER's contents held on the DEVICE, so a server-side wipe
     * silently invalidates it and the client would otherwise skip every row.
     */
    suspend fun forgetPushedState() = repo.clearPushWatermark()

    /**
     * Makes the waiting trial deletions [userId]'s, dropping them when they were
     * left by another account (see [tombstonesToDrop]). Run when an account
     * signs in and again at the top of every push, so a push that races the
     * sign-in still sees only its own account's deletions.
     */
    private suspend fun scopeTombstonesTo(userId: String) = tombstoneLock.withLock {
        val owner = Cloud.tombstoneOwner
        if (owner == userId) return@withLock
        val drop = tombstonesToDrop(owner, userId, repo.tombstonedSessions())
        if (drop.isNotEmpty()) repo.clearTombstones(drop)
        Cloud.tombstoneOwner = userId
    }

    suspend fun push(): Result<SyncOutcome> {
        // lock()/unlock() rather than withLock { }: a failed Result handed back through withLock's generic
        // return is rethrown at the call site instead of arriving as a failure.
        pushLock.lock()
        try {
            return pushOnce()
        } finally {
            pushLock.unlock()
        }
    }

    private suspend fun pushOnce(): Result<SyncOutcome> {
        val me = pushAccountOverride ?: requireAccount(account).getOrElse { return failure(it) }
        val client = pushClientOverride ?: Cloud.requireConfigured.getOrElse { return failure(it) }
        return attempt {
            val profile = repo.observeProfile().first() ?: PlayerProfile()
            val wornCrest = repo.observeEquippedFrame().first()
            val history = repo.observeHistory().first()
            val titles = repo.observeUnlockedTitles().first()

            val completed = history.filter { (session, _) -> session.completedAtMs != null }
            val exerciseMetrics = repo.observeExercises().first().associate { it.id to it.metric }
            // Push only what changed since the last successful sync: a new
            // session differs from "never pushed", an edited one from its old
            // fingerprint — so edits re-push without any updated-at column.
            //
            // The watermark is the device's claim about what the SERVER holds,
            // and the server can lose rows without the device hearing of it: a
            // project reset, a new account on this phone, a manual delete. So
            // it only counts for sessions the server still has; the rest push.
            // A beacon that answers nothing this time keeps the last answer it gave: with no version the
            // sessions go up but are never certified, so a beacon that stays down resends every pending
            // session on every push.
            val probed = Cloud.schemaVersion(client)
            val schemaVersion = if (probed != null) {
                knownSchema = Triple(client.supabaseUrl, me.userId, probed)
                probed
            } else knownSchema?.takeIf { it.first == client.supabaseUrl && it.second == me.userId }?.third
            var webAvailable = webReady(schemaVersion)
            if (webAvailable && !Cloud.webCaughtUp(me.userId) && !Cloud.webCatchUpStarted(me.userId)) {
                // clearPushWatermark() also deletes tombstones; preserve pending
                // deletions while invalidating the completed-session fingerprints.
                repo.recordPushWatermark(emptyMap())
                check(Cloud.markWebCatchUpStarted(me.userId)) { "Could not save web catch-up state" }
            }
            val onServer = serverLocalIds(client, me.userId)
            val storedWatermark = repo.pushWatermark()
            val watermark = storedWatermark.filterKeys { it in onServer }
            // The friend-safe cards join the push from schema 32 on. They are part of each workout's fingerprint
            // then, so the first sync against a backend that reached 32 re-sends every workout once with its card,
            // and an amended one refreshes it. A card that cannot be built never blocks the training push.
            val cards = if (feedReady(schemaVersion)) {
                runCatching { FeedCardJson.cards(completed, repo.observeExercises().first().associateBy { it.id }) }.getOrNull()
            } else null
            val pending = pendingForPush(completed, watermark, cards.orEmpty(), schemaVersion)
            val level = Xp.progress(profile.totalXp).level
            // Same rule as Today and the deeds: rest days are rest, so the
            // leaderboard cannot publish a different streak from the one the
            // lifter can see at home.
            val streakDays = Titles.trainingStreakDays(
                completedDates(completed.map { it.first }),
            )
            val lifetimeStrength = history.sumOf { (session, _) -> session.strengthScore.toLong() }

            val problems = mutableListOf<UiText>()
            // Problems with the profile totals, lift tiers and deletions leave the web stats alone: the snapshot
            // is built from this phone, so only a problem with the workouts or the web tables can make it wrong.
            var sideProblems = 0
            fun sideProblem(text: UiText) {
                problems += text
                sideProblems++
            }
            var webTableMissing = false
            fun webFailure(error: Throwable) {
                if (generateSequence(error) { it.cause }.any {
                        it is PostgrestRestException && it.code in setOf("42P01", "PGRST205")
                    }) {
                    webAvailable = false
                    webTableMissing = true
                    if (problems.none { it == UiText.themed(R.string.cloud_sync_web_unavailable, R.string.cloud_sync_web_unavailable__t) }) {
                        problems += UiText.themed(R.string.cloud_sync_web_unavailable, R.string.cloud_sync_web_unavailable__t)
                    }
                } else {
                    problems += UiText.themed(R.string.cloud_sync_web_failed, R.string.cloud_sync_web_failed__t, Cloud.explain(error))
                }
            }


            // Trials deleted on this device go from the cloud too, so they stop
            // counting in a circle's week and stop showing in allies' feeds.
            // Tombstones are RECORDED by the delete itself, never inferred by
            // comparing the cloud with the device (on a fresh install that
            // comparison would delete the whole cloud history). They are
            // cleared only once the delete succeeded, so a failed one retries.
            scopeTombstonesTo(me.userId)
            val tombstones = repo.tombstonedSessions()
            if (tombstones.isNotEmpty()) {
                attempt {
                    chunks(tombstones).forEach { ids ->
                        client.postgrest.from("sessions").delete {
                            filter {
                                eq("user_id", me.userId)
                                isIn("local_id", ids)
                            }
                        }
                        // Below schema 30 there is no imported table to delete from. With no version at all
                        // the imported rows are unknown, so the deletions wait for one.
                        if (webAvailable) {
                            client.postgrest.from("imported_sessions").delete {
                                filter {
                                    eq("user_id", me.userId)
                                    isIn("local_id", ids)
                                }
                            }
                        }
                    }
                    if (webAvailable || schemaVersion != null) repo.clearTombstones(tombstones)
                }.onFailure { error ->
                    if (webAvailable && generateSequence(error) { it.cause }.any {
                            it is PostgrestRestException && it.code in setOf("42P01", "PGRST205")
                        }) webFailure(error)
                    else sideProblem(cloudThemed(R.string.cloud_sync_deleted_failed, R.string.cloud_sync_deleted_failed__t, Cloud.explain(error)))
                }
            }
            // The worn title is the only profile column push owns. The name
            // and visibility have their own flows, and the row itself is made
            // by the server at sign-up: clients hold no INSERT on profiles, so
            // the upsert this used to be was refused and no workout synced.
            client.postgrest.from("profiles").update(
                {
                    set("current_title_id", profile.currentTitleId)
                    set("current_crest_id", wornCrest)
                },
            ) {
                filter { eq("id", me.userId) }
            }

            // The ranked numbers now go through push_aggregates(), because the
            // client no longer holds the privilege to write them: a crafted
            // PATCH is refused at the column grant rather than merged.
            //
            // XP and strength are still OUR numbers - the award includes
            // activity curves and the quest bonus, which the server cannot
            // derive without owning the whole economy - but the function bounds
            // them, derives titles_count from the rows it can see, and derives
            // level from the XP so the two can never disagree. The monotonic
            // max() that used to live in mergeAggregates lives there too.
            //
            // This runs LAST, after sessions/sets/titles, so titles_count is
            // derived from rows that have actually arrived.
            val idle = repo.idleSnapshotOnce()
            suspend fun pushDerivedAggregates() {
                attempt {
                    client.postgrest.rpc(
                        RPC_PUSH_AGGREGATES,
                        rpcArgs(
                            PushAggregatesArgs(
                                totalXp = profile.totalXp,
                                lifetimeStrength = lifetimeStrength,
                                streakDays = streakDays,
                                // Lifetime, not the balance: spending essence on an inscription
                                // must never lower what the board ranks. The server column and its
                                // greatest() rule are unchanged.
                                shadowEssence = idle?.state?.let { maxOf(it.lifetimeEssence, it.essence) } ?: 0L,
                                shadowCount = idle?.state?.figures ?: 0,
                                shadowRate = idle?.rate?.perHour ?: 0.0,
                            ),
                        ),
                    )
                }.onFailure { error ->
                    // A pre-0011 database has no such function. Report it and
                    // leave the cloud row untouched rather than failing the
                    // whole sync: the training rows above are already safe.
                    sideProblem(cloudText(R.string.cloud_sync_totals_failed, Cloud.explain(error)))
                }
            }


            // Sessions first so their cloud ids exist before the sets land. They go up in batches and the
            // watermark is saved after each one, so a run that is cancelled or fails on a later batch resumes
            // from the last saved one instead of sending the whole history again.
            val completedIds = completed.mapTo(HashSet()) { it.first.id }
            val progress = storedWatermark.toMutableMap()
            val pushedNow = mutableListOf<Pair<WorkoutSession, List<SessionSet>>>()
            var sessionCount = 0
            var setCount = 0
            for (batch in pending.chunked(SESSION_BATCH)) {
                val pushedBatch = mutableListOf<Pair<WorkoutSession, List<SessionSet>>>()
                val sessionDtos = batch.map { (session, _) -> sessionDto(me.userId, session, cards, schemaVersion) }
                val pendingIds = batch.map { it.first.id }
                val cloudIds = uploadSessionRows(client, me.userId, sessionDtos, pendingIds)

                val setDtos = buildList {
                    batch.forEach { (session, sets) ->
                        val cloudId = cloudIds[session.id]
                        if (cloudId == null) {
                            problems += cloudThemed(R.string.cloud_sync_unmatched, R.string.cloud_sync_unmatched__t, session.label)
                            return@forEach
                        }
                        // A skipped set must hold the watermark back: retrying a
                        // session is idempotent (sessions conflict on
                        // user_id,local_id; sets on session_id,exercise_name,
                        // set_index), but never re-pushing it loses reps/weight
                        // forever.
                        val (pushable, skipped) = partitionPushable(sets)
                        if (skipped.isNotEmpty()) {
                            skipped.forEach {
                                problems += cloudText(R.string.cloud_sync_set_skipped, session.label)
                            }
                        } else {
                            pushedBatch += session to sets
                        }
                        val wireIndex = wireSetIndexes(pushable)
                        pushable.forEachIndexed { at, set ->
                            setCount++
                            add(
                                SessionSetDto(
                                    sessionId = cloudId,
                                    exerciseName = set.exerciseName,
                                    setIndex = wireIndex[at],
                                    reps = set.reps,
                                    weightKg = set.weightKg,
                                    modifiers = WireLimits.clamp(set.modifiers, WireLimits.SET_MODIFIERS_MAX),
                                    done = set.done,
                                    durationSec = set.durationSec,
                                    distanceM = set.distanceM,
                                    grade = set.grade,
                                    metric = if (schemaVersion != null && schemaVersion >= 38) exerciseMetrics[set.exerciseId]?.name else null,
                                    exercisePosition = set.exercisePosition,
                                ),
                            )
                        }
                    }
                }
                chunks(setDtos).forEach { rows ->
                    client.postgrest.from("session_sets").upsert(rows) {
                        onConflict = "session_id,exercise_name,set_index"
                        defaultToNull = false
                    }
                }

                // The upsert above only adds and overwrites: a set an amendment
                // removed (or moved to another movement or index) would linger on
                // the cloud forever. Only amended trials can lose a set, so only
                // they pay the extra round trips. Runs BEFORE the watermark so a
                // failed delete re-pushes the trial and tries again.
                val amendedCloudIds = pushedBatch
                    .filter { (session, _) -> session.editedAtMs != null }
                    .mapNotNull { (session, sets) -> cloudIds[session.id]?.let { it to sets } }
                if (amendedCloudIds.isNotEmpty()) {
                    val stale = staleSetRowIds(
                        current = amendedCloudIds.toMap(),
                        onCloud = setKeysOf(client, "session_sets", amendedCloudIds.map { it.first }),
                    )
                    chunks(stale, ID_FILTER_CHUNK).forEach { ids ->
                        client.postgrest.from("session_sets").delete {
                            filter { isIn("id", ids) }
                        }
                    }
                }
                // Replace detail rows so cleared effort and removed set keys disappear.
                // An unknown schema cannot certify that private details reached the server.
                if (webTableMissing || schemaVersion == null) pushedBatch.clear()
                if (webAvailable && pushedBatch.isNotEmpty()) {
                    val cleared = attempt {
                        chunks(pushedBatch.map { cloudIds.getValue(it.first.id) }, ID_FILTER_CHUNK).forEach { ids ->
                            client.postgrest.from("session_set_details").delete {
                                filter { isIn("session_id", ids) }
                            }
                        }
                    }.onFailure { error ->
                        webFailure(error)
                        pushedBatch.clear()
                    }.isSuccess
                    if (cleared) for ((session, sets) in pushedBatch.toList()) {
                        if (!webAvailable) {
                            pushedBatch.remove(session to sets)
                            continue
                        }
                        val cloudId = cloudIds.getValue(session.id)
                        attempt {
                            chunks(detailRows(me.userId, cloudId, sets)).forEach { rows ->
                                client.postgrest.from("session_set_details").insert(rows) { defaultToNull = false }
                            }
                        }.onFailure { error ->
                            webFailure(error)
                            pushedBatch.remove(session to sets)
                        }
                    }
                }
                sessionCount += sessionDtos.size
                pushedNow += pushedBatch
                pushedBatch.forEach { (session, sets) -> progress[session.id] = pushFingerprint(session, sets, cards?.get(session.id), schemaVersion) }
                repo.recordPushWatermark(progress.filterKeys { it in completedIds })
            }

            var importedOnServer = emptySet<Long>()
            val importedPushed = mutableListOf<Pair<WorkoutSession, List<SessionSet>>>()
            if (webAvailable) {
                attempt {
                    importedOnServer = serverLocalIds(client, me.userId, "imported_sessions")
                    val importedPending = pendingImportedForPush(completed, storedWatermark.filterKeys { it in importedOnServer }, schemaVersion)
                    for ((session, sets) in importedPending) {
                        // A set the cloud would refuse is left out and reported, once: it must not keep the
                        // rest of the workout (or every push after it) from syncing.
                        val (named, blank) = partitionPushable(sets)
                        val (pushable, tooLong) = named.partition { importedSetFits(it) }
                        repeat(blank.size) { problems += cloudText(R.string.cloud_sync_set_skipped, session.label) }
                        repeat(tooLong.size) { problems += cloudText(R.string.cloud_sync_set_unsyncable, session.label) }
                        attempt {
                            val dto = ImportedSessionDto(
                                userId = me.userId, localId = session.id,
                                label = WireLimits.clamp(session.label, WireLimits.IMPORTED_LABEL_MAX),
                                title = WireLimits.clamp(session.title, WireLimits.SESSION_TITLE_MAX),
                                note = WireLimits.clamp(session.note, WireLimits.SESSION_NOTE_MAX),
                                startedAt = Instant.ofEpochMilli(session.startedAtMs).toString(),
                                completedAt = session.completedAtMs?.let { Instant.ofEpochMilli(it).toString() },
                                durationOverrideSec = if (schemaVersion != null && schemaVersion >= 38) session.durationOverrideSec?.let(::JsonPrimitive) ?: JsonNull else null,
                                editedAt = session.editedAtMs?.let { Instant.ofEpochMilli(it).toString() },
                            )
                            uploadImportedSession(client, dto, pushable)
                            importedPushed += session to sets
                            progress[session.id] = pushFingerprint(session, sets, schemaVersion = schemaVersion)
                            repo.recordPushWatermark(progress.filterKeys { it in completedIds })
                        }.onFailure { webFailure(it) }
                        if (!webAvailable) break
                    }
                }.onFailure { webFailure(it) }
            }


            // Watermark is PERSISTED, not process-local: an in-memory map made
            // every cold start re-upload the whole completed history. Written
            // after each batch above and once more here, where rows for locally
            // deleted sessions are pruned and the claims about rows the server
            // lost are dropped.
            val pushedIds = (pushedNow + importedPushed).mapTo(HashSet()) { it.first.id }
            val advanced = progress.filterKeys { id ->
                id in pushedIds || id in onServer || id in importedOnServer ||
                    (!webAvailable && completed.any { it.first.id == id && it.first.imported })
            }
            repo.recordPushWatermark(advanced.filterKeys { id -> id in completedIds })

            val titleDtos = titles.map {
                EarnedTitleDto(
                    userId = me.userId,
                    titleId = it.titleId,
                    unlockedAt = Instant.ofEpochMilli(it.unlockedAtMs).toString(),
                )
            }
            if (titleDtos.isNotEmpty()) {
                client.postgrest.from("earned_titles").upsert(
                    titleDtos,
                ) {
                    onConflict = "user_id,title_id"
                }
            }

            // Tier steps ride after the training rows so a server below
            // schema 20 (no lift_marks table) costs one problem line, not the
            // sync. Only step integers leave the phone — never bodyweight.
            attempt {
                uploadLiftMarks(client, me.userId, history, probed)
            }.onFailure { error ->
                sideProblem(cloudThemed(R.string.cloud_sync_tiers_failed, R.string.cloud_sync_tiers_failed__t, Cloud.explain(error)))
            }

            // Do not publish derived figures for a partially uploaded history.
            if (schemaVersion == null || schemaVersion < 31) {
                problems += cloudText(R.string.cloud_sync_web_needs_schema)
            } else if (webAvailable && problems.size == sideProblems) {
                attempt {
                    val exercises = repo.observeExercises().first().associateBy { it.id }
                    val stats = repo.observeStats().first()
                    val presets = repo.observePresets().first()
                    val figure = repo.observeSex().first().name.lowercase()
                    // shortcut: the profile's training mode only; the phone also lets the generator's saved answers override it (needs a Context)
                    val focus = com.ironvellum.app.domain.SessionClock.focusFor(null, repo.observeProfile().first()?.trainingMode)
                    val mode = appearance.mode.value
                    val dark = appearance.palette.value
                    val light = appearance.lightPalette.value
                    val now = snapshotClock()
                    val zone = ZoneId.systemDefault()
                    val json = withContext(Dispatchers.Default) {
                        // Words and the effort scale are Compose state. Freeze their
                        // reads throughout the build, including catalogue and fatigue text.
                        val view = Snapshot.takeSnapshot()
                        try {
                            view.enter {
                                val themed = Words.themed
                                val input = SnapshotInput(
                                    history = completed, exercises = exercises, stats = stats, profile = profile,
                                    titles = titles, presets = presets, unit = Units.current,
                                    effort = EffortSetting.scale, themed = themed, zone = zone,
                                    nowMs = WebSnapshotBuilder.stableNowMs(now, zone, completed),
                                    appearance = WebAppearance.of(mode, dark, light, themed),
                                    fatigueText = WebFatigueText, displayName = me.displayName,
                                    figure = figure, crestId = wornCrest, builtAtMs = now, focus = focus,
                                    exerciseUnits = Units.exerciseOverrides,
                                    restPreferences = presets.asSequence().flatMap { it.entries.asSequence() }
                                        .filterNot { it.warmup }.map { it.exerciseName }.distinct().associateWith(restPreferences),
                                )
                                WebSnapshotJson.write(WebSnapshotBuilder.build(input))
                            }
                        } finally {
                            view.dispose()
                        }
                    }.let { snapshotJsonForTest?.invoke(it) ?: it }
                    val bytes = WebSnapshotJson.jsonbTextBytes(json)
                    val hash = client.postgrest.from("web_snapshots")
                        .select(Columns.list("content_hash")) { filter { eq("user_id", me.userId) } }
                        .decodeList<JsonObject>().singleOrNull()?.get("content_hash")?.jsonPrimitive?.content
                    when (snapshotDecision(json, hash)) {
                        is SnapshotDecision.TooLarge -> problems += UiText.plural(R.plurals.cloud_sync_web_snapshot_too_large, bytes, bytes)
                        SnapshotDecision.Unchanged -> Unit
                        SnapshotDecision.Upload -> client.postgrest.from("web_snapshots").upsert(
                            WebSnapshotRowDto(me.userId, 1, Json.parseToJsonElement(json), WebSnapshotJson.contentHash(json), bytes),
                        ) { onConflict = "user_id" }
                    }
                }.onFailure { error ->
                    problems += cloudText(R.string.cloud_sync_web_snapshot_failed, Cloud.explain(error))
                }
            }

            // Now that every session, set and title has landed, the server has
            // what it needs to derive the ranked numbers.
            pushDerivedAggregates()
            if (webAvailable && problems.size == sideProblems && !Cloud.webCaughtUp(me.userId)) {
                Cloud.markWebCaughtUp(me.userId)
            }

            SyncOutcome(
                sessions = sessionCount,
                sets = setCount,
                titles = titleDtos.size,
                problems = problems,
            )
        }.onSuccess {
            // Our own aggregates just changed; cached leaderboard/feed rows
            // would now show stale level/xp/title for this lifter.
            cache.invalidate(CloudReadCache.KEY_LEADERBOARD)
            cache.invalidate(CloudReadCache.KEY_WORKOUT_XP_LEADERBOARD)
            cache.invalidate(CloudReadCache.KEY_FEED_FIRST_PAGE)
            cache.invalidate(CloudReadCache.KEY_LIFT_BOARD)
        }.recoverCatching { error ->
            throw MessageException(Cloud.explain(error), error)
        }
    }

    // Keep reified HTTP serializers out of pushOnce: its 99k-instruction coroutine exceeded Android's compiler limit.
    private suspend fun uploadSessionRows(
        client: io.github.jan.supabase.SupabaseClient,
        userId: String,
        rows: List<SessionDto>,
        localIds: List<Long>,
    ): Map<Long, String> {
        chunks(rows).forEach { batch ->
            client.postgrest.from("sessions").upsert(batch) {
                onConflict = "user_id,local_id"
                // Untitled rows omit default fields; otherwise a mixed batch inserts null instead of the column default.
                defaultToNull = false
            }
        }
        return chunks(localIds).flatMap { ids ->
            client.postgrest.from("sessions").select {
                filter {
                    eq("user_id", userId)
                    isIn("local_id", ids)
                }
            }.decodeList<SessionIdDto>()
        }.associate { it.localId to it.id }
    }

    private suspend fun uploadImportedSession(
        client: io.github.jan.supabase.SupabaseClient,
        dto: ImportedSessionDto,
        sets: List<SessionSet>,
    ) {
        client.postgrest.from("imported_sessions").upsert(dto) {
            onConflict = "user_id,local_id"
            defaultToNull = false
        }
        val cloudId = client.postgrest.from("imported_sessions").select {
            filter { eq("user_id", dto.userId); eq("local_id", dto.localId) }
        }.decodeList<SessionIdDto>().single().id
        val indexes = wireSetIndexes(sets)
        val rows = sets.mapIndexed { index, set ->
            ImportedSetDto(
                sessionId = cloudId, userId = dto.userId, exerciseName = set.exerciseName,
                exercisePosition = set.exercisePosition, setIndex = indexes[index], reps = set.reps,
                weightKg = set.weightKg,
                modifiers = WireLimits.clamp(set.modifiers, WireLimits.SET_MODIFIERS_MAX),
                done = set.done, durationSec = set.durationSec, distanceM = set.distanceM, grade = set.grade,
                kind = set.kind.wire, rpe = set.rpe, supersetGroup = set.supersetGroup,
            )
        }
        // Write before deleting stale rows: a refused upload must leave the old workout's sets intact.
        chunks(rows).forEach { batch ->
            client.postgrest.from("imported_session_sets").upsert(batch) {
                onConflict = "session_id,exercise_name,set_index"
                defaultToNull = false
            }
        }
        val stale = staleSetRowIds(
            current = mapOf(cloudId to sets),
            onCloud = setKeysOf(client, "imported_session_sets", listOf(cloudId)),
        )
        chunks(stale, ID_FILTER_CHUNK).forEach { ids ->
            client.postgrest.from("imported_session_sets").delete {
                filter { isIn("id", ids) }
            }
        }
    }

    private suspend fun uploadLiftMarks(
        client: io.github.jan.supabase.SupabaseClient,
        userId: String,
        history: List<Pair<WorkoutSession, List<SessionSet>>>,
        schemaVersion: Int?,
    ) {
        check(schemaVersion != null) { "Cannot sync lift marks without a known cloud schema version" }
        val marks = LiftBoards.marks(
            history = history,
            bodyweightAt = SetRecords.bodyweightLookup(repo.observeStats().first()),
            sex = repo.observeBodyProfile().first().second,
            nowMs = System.currentTimeMillis(),
            practices = repo.observeSkillPractices().first(),
        )
        if (marks.isNotEmpty() && schemaVersion >= 35) {
            client.postgrest.rpc("push_lift_marks", rpcArgs(PushLiftMarksArgs(userId, marks.map {
                RollingLiftMarkDto(
                    lift = it.lift.wire,
                    step = it.step,
                    recentStep = it.recentStep,
                    recentAt = it.recentAtMs?.let { at -> Instant.ofEpochMilli(at).toString() },
                    recentSteps = it.recentSteps,
                )
            })))
        } else if (marks.isNotEmpty()) {
            client.postgrest.from("lift_marks").upsert(
                marks.map {
                    LiftMarkDto(
                        userId = userId,
                        lift = it.lift.wire,
                        step = it.step,
                        recentStep = it.recentStep,
                        recentAt = it.recentAtMs?.let { at -> Instant.ofEpochMilli(at).toString() },
                    )
                },
            ) {
                onConflict = "user_id,lift"
            }
        }
        // Deleted or amended qualifying sets must also remove a tier the lifter no longer holds.
        val keep = marks.map { it.lift.wire }.toSet()
        val stale = client.postgrest.from("lift_marks").select {
            filter { eq("user_id", userId) }
        }.decodeList<LiftMarkDto>().map { it.lift }.filter { it !in keep }
        if (stale.isNotEmpty()) {
            client.postgrest.from("lift_marks").delete {
                filter {
                    eq("user_id", userId)
                    isIn("lift", stale)
                }
            }
        }
    }

    /**
     * Every local id the server holds for this lifter, paged: PostgREST caps
     * a response at 1000 rows by default, so one select would silently drop
     * the rest and re-push them forever.
     */
    private suspend fun serverLocalIds(client: io.github.jan.supabase.SupabaseClient, userId: String, table: String = "sessions"): Set<Long> {
        val ids = HashSet<Long>()
        var from = 0L
        while (true) {
            val page = client.postgrest.from(table).select(Columns.raw("id, local_id")) {
                filter { eq("user_id", userId) }
                order("local_id", Order.ASCENDING)
                range(from, from + SERVER_ID_PAGE - 1)
            }.decodeList<SessionIdDto>()
            page.mapTo(ids) { it.localId }
            if (page.size < SERVER_ID_PAGE) return ids
            from += SERVER_ID_PAGE
        }
    }

    /**
     * One row of `cloud_archives` per lifter, holding the whole save as JSON.
     * A backup is [Repository.exportArchive]'s JSON uploaded whole; a restore
     * is that JSON handed to [Repository.importArchive] — the two primitives
     * EXPORT ARCHIVE already uses, so the cloud copy and the local export can
     * never disagree about what a save is.
     */
    data class BackupInfo(val atMs: Long, val bytes: Int)

    suspend fun backupArchive(): Result<BackupInfo> {
        val me = requireAccount(account).getOrElse { return failure(it) }
        val client = Cloud.requireConfigured.getOrElse { return failure(it) }
        return runCatching {
            // The private note, body readings, measurements, height, sex and
            // Health Connect days are device-only by the app's own promise
            // (PRIVACY.md); the cloud copy omits all of them, which is the
            // entire reason for the flag rather than reusing EXPORT ARCHIVE.
            val archive = repo.exportArchive(includeDeviceOnly = false)
            val bytes = archive.json.toByteArray()
            // Refuse here, where the message can name the fix: the server
            // check would answer the same payload with an opaque 23514.
            if (bytes.size > WireLimits.ARCHIVE_MAX_BYTES) {
                throw MessageException(
                    cloudText(R.string.cloud_backup_too_large, bytes.size, WireLimits.ARCHIVE_MAX_BYTES),
                )
            }
            client.postgrest.from("cloud_archives").upsert(
                ArchiveDto(
                    userId = me.userId,
                    archive = archive.json,
                    sizeBytes = bytes.size,
                ),
            ) {
                onConflict = "user_id"
            }
            BackupInfo(atMs = System.currentTimeMillis(), bytes = bytes.size)
        }.recoverCatching { error ->
            throw MessageException(Cloud.explain(error), error)
        }
    }

    suspend fun latestBackup(): Result<BackupInfo?> {
        val me = requireAccount(account).getOrElse { return failure(it) }
        val client = Cloud.requireConfigured.getOrElse { return failure(it) }
        return runCatching {
            // Two columns only. Selecting * here would download the whole
            // archive text just to render a timestamp on the account screen.
            client.postgrest.from("cloud_archives").select(
                Columns.raw("size_bytes, updated_at"),
            ) {
                filter { eq("user_id", me.userId) }
                order("updated_at", Order.DESCENDING)
                limit(1)
            }.decodeList<ArchiveStatusDto>().firstOrNull()?.let {
                BackupInfo(
                    atMs = it.updatedAt?.let { at -> Instant.parse(at).toEpochMilli() }
                        ?: System.currentTimeMillis(),
                    bytes = it.sizeBytes,
                )
            }
        }.recoverCatching { error ->
            throw MessageException(Cloud.explain(error), error)
        }
    }

    suspend fun restoreArchive(): Result<Repository.ImportResult> {
        val me = requireAccount(account).getOrElse { return failure(it) }
        val client = Cloud.requireConfigured.getOrElse { return failure(it) }
        return runCatching {
            val row = client.postgrest.from("cloud_archives").select {
                filter { eq("user_id", me.userId) }
            }.decodeList<ArchiveDto>().firstOrNull()
                ?: throw MessageException(cloudText(R.string.cloud_backup_none))
            // Device-only data comes back absent BY DESIGN: the archive was
            // built with includeDeviceOnly = false, so private notes are empty
            // and the importer keeps this device's own readings, measurements
            // and Health Connect days instead of clearing them.
            repo.importArchive(row.archive).getOrElse { error ->
                throw MessageException(error.messageText(cloudText(R.string.cloud_backup_restore_failed)))
            }
        }.recoverCatching { error ->
            throw MessageException(Cloud.explain(error), error)
        }
    }

    /**
     * TTL 60s: the leaderboard changes only when someone pushes a session or
     * levels up — never per second. Re-entering the board screen twice in a
     * minute is the common case, so one request serves it.
     */
    suspend fun leaderboard(force: Boolean = false): Result<List<LeaderboardRow>> {
        val client = pushClientOverride ?: Cloud.requireConfigured.getOrElse { return failure(it) }
        return runCatching {
            cache.getOrFetch(
                key = CloudReadCache.KEY_LEADERBOARD,
                ttlMs = 60_000,
                force = force,
                userId = account.account.value?.userId,
                backend = client,
            ) {
                client.postgrest.from("leaderboard").select {
                    order("total_xp", Order.DESCENDING, nullsFirst = true)
                    limit(100)
                }.decodeList<LeaderboardDto>().map {
                    LeaderboardRow(
                        userId = it.id,
                        displayName = it.displayName,
                        level = it.level,
                        totalXp = it.totalXp,
                        streakDays = it.streakDays,
                        titlesCount = it.titlesCount,
                        lifetimeStrength = it.lifetimeStrength,
                        sessionsLast7d = it.sessionsLast7d,
                        // Names resolve locally via Titles.byId — id only.
                        currentTitleId = it.currentTitleId,
                        crestId = it.currentCrestId,
                    )
                }
            }
        }.recoverCatching { error ->
            throw MessageException(Cloud.explain(error), error)
        }
    }

    /** Rank the visible rolling-window population, not the lifetime board's top 100. */
    suspend fun workoutXpLeaderboard(force: Boolean = false): Result<List<LeaderboardRow>> {
        val client = Cloud.requireConfigured.getOrElse { return failure(it) }
        return attempt {
            cache.getOrFetch(
                key = CloudReadCache.KEY_WORKOUT_XP_LEADERBOARD,
                ttlMs = 60_000,
                force = force,
                userId = account.account.value?.userId,
                backend = client,
            ) {
                client.postgrest.from("workout_xp_leaderboard").select {
                    order("workout_xp_last_7d", Order.DESCENDING)
                    order("display_name", Order.ASCENDING)
                    order("id", Order.ASCENDING)
                    limit(100)
                }.decodeList<WorkoutXpLeaderboardDto>().map {
                    LeaderboardRow(
                        userId = it.id,
                        displayName = it.displayName,
                        level = it.level,
                        totalXp = it.totalXp,
                        streakDays = it.streakDays,
                        titlesCount = it.titlesCount,
                        lifetimeStrength = it.lifetimeStrength,
                        sessionsLast7d = it.sessionsLast7d,
                        currentTitleId = it.currentTitleId,
                        crestId = it.currentCrestId,
                        workoutXpLast7d = it.workoutXpLast7d,
                    )
                }
            }
        }.recoverCatching { error ->
            val message = if (Cloud.isNotSetUp(error)) {
                cloudThemed(R.string.cloud_workout_xp_needs_schema, R.string.cloud_workout_xp_needs_schema__t)
            } else Cloud.explain(error)
            throw MessageException(message, error)
        }
    }

    /**
     * Me plus accepted allies, every lift. TTL 60s like the other boards:
     * tiers change only when someone pushes. A lift value this build does not
     * know is skipped, so a newer client's extra lift cannot blank the board.
     */
    suspend fun liftBoard(force: Boolean = false): Result<List<LiftBoardRow>> {
        val client = Cloud.requireConfigured.getOrElse { return failure(it) }
        return runCatching {
            cache.getOrFetch(
                key = CloudReadCache.KEY_LIFT_BOARD,
                ttlMs = 60_000,
                force = force,
                userId = account.account.value?.userId,
                backend = client,
            ) {
                client.postgrest.from("lift_board").select()
                    .decodeList<LiftBoardDto>()
                    .mapNotNull { it.toRow() }
            }
        }.recoverCatching { error ->
            throw MessageException(Cloud.explain(error), error)
        }
    }

    /**
     * One workout with its full sets. RLS decides visibility, so an
     * invisible row (not an ally, blocked, private audience) reads as an empty
     * result — reported as one clear failure rather than a blank screen.
     * TTL 15s: sets never change after completion, but reactions on the same
     * screen are refetched separately.
     */
    suspend fun workout(sessionId: String, force: Boolean = false): Result<AllyWorkout> {
        val client = Cloud.requireConfigured.getOrElse { return failure(it) }
        return runCatching {
            cache.getOrFetch(
                key = "${CloudReadCache.KEY_WORKOUT}:$sessionId",
                ttlMs = 15_000,
                force = force,
                userId = account.account.value?.userId,
                backend = client,
            ) {
                val session = client.postgrest.from("sessions").select(
                    Columns.list(
                        "id", "user_id", "label", "title", "note",
                        "completed_at", "started_at", "xp_awarded", "strength_score",
                    ),
                ) {
                    filter { eq("id", sessionId) }
                }.decodeList<AllyWorkoutSessionDto>().firstOrNull()
                    ?: throw MessageException(cloudThemed(R.string.cloud_sync_trial_hidden, R.string.cloud_sync_trial_hidden__t))
                val sets = client.postgrest.from("session_sets").select {
                    filter { eq("session_id", sessionId) }
                    // A workout tops out far below PostgREST's 1000-row cap.
                    limit(1000)
                }.decodeList<AllySetDto>()
                // Null positions (rows pushed before schema 20) sort last, then
                // by name, so the order is stable rather than arrival-dependent.
                // One exercise per (name, position): a movement the lifter's rite names twice reads as two blocks.
                val exercises = sets.groupBy { it.exerciseName to it.exercisePosition }
                    .entries
                    .sortedWith(
                        compareBy<Map.Entry<Pair<String, Int?>, List<AllySetDto>>>(
                            { e -> e.value.mapNotNull { it.exercisePosition }.minOrNull() ?: Int.MAX_VALUE },
                        ).thenBy { it.key.first },
                    )
                    .map { (key, rows) ->
                        AllyExercise(
                            name = key.first,
                            sets = rows.sortedBy { it.setIndex }.map {
                                AllySet(
                                    setIndex = it.setIndex,
                                    reps = it.reps,
                                    weightKg = it.weightKg,
                                    durationSec = it.durationSec,
                                    distanceM = it.distanceM,
                                    grade = it.grade,
                                    modifiers = it.modifiers,
                                    done = it.done,
                                )
                            },
                        )
                    }
                AllyWorkout(
                    sessionId = session.id,
                    userId = session.userId,
                    headline = session.title.ifBlank { session.label },
                    note = session.note,
                    completedAtMs = session.completedAt?.let { Instant.parse(it).toEpochMilli() },
                    startedAtMs = session.startedAt?.let { Instant.parse(it).toEpochMilli() },
                    xpAwarded = session.xpAwarded,
                    strengthScore = session.strengthScore,
                    exercises = exercises,
                )
            }
        }.recoverCatching { error ->
            throw MessageException(Cloud.explain(error), error)
        }
    }

    /**
     * The muster roll's board. Separate from [leaderboard] by design: idle
     * progress must never rank beside strength, or the training board starts
     * measuring patience instead of what a lifter lifted.
     *
     * TTL 60s, matching the training board — banked essence only changes when
     * someone opens the app and pushes.
     */
    suspend fun shadowBoard(force: Boolean = false): Result<List<ShadowBoardRow>> {
        val client = pushClientOverride ?: Cloud.requireConfigured.getOrElse { return failure(it) }
        return runCatching {
            cache.getOrFetch(
                key = CloudReadCache.KEY_SHADOW_BOARD,
                ttlMs = 60_000,
                force = force,
                userId = account.account.value?.userId,
                backend = client,
            ) {
                // Read the visible scores in index order so PostgreSQL can stop at the top 100.
                client.postgrest.from("profiles").select(
                    Columns.list("id", "display_name", "current_title_id", "level", "shadow_essence", "shadow_count", "shadow_rate", "current_crest_id"),
                ) {
                    order("shadow_essence", Order.DESCENDING, nullsFirst = true)
                    limit(100)
                }.decodeList<ShadowBoardDto>().map {
                    ShadowBoardRow(
                        userId = it.id,
                        displayName = it.displayName,
                        currentTitleId = it.currentTitleId,
                        crestId = it.currentCrestId,
                        level = it.level,
                        essence = it.shadowEssence,
                        shadows = it.shadowCount,
                        ratePerHour = it.shadowRate,
                    )
                }
            }
        }.recoverCatching { error ->
            throw MessageException(Cloud.explain(error), error)
        }
    }

    /** Unlike the roster, this also finds public lifters who are not friends. */
    internal suspend fun visibleProfile(userId: String): Result<ProfileNameDto?> {
        val viewer = requireAccount(account).getOrElse { return failure(it) }
        val client = Cloud.requireConfigured.getOrElse { return failure(it) }
        return attempt {
            account.withAccount(viewer.userId) {
                if (Cloud.requireConfigured.getOrNull() !== client) throw CancellationException("Profile backend changed")
                client.postgrest.from("profiles").select(
                    Columns.list("id", "display_name", "level", "current_title_id", "current_crest_id"),
                ) {
                    filter { eq("id", userId) }
                }.decodeList<ProfileNameDto>().firstOrNull()
            }
        }
    }

    /**
     * TTL 30s: the friends list changes when someone requests/accepts —
     * events that invalidate it locally anyway — so within the TTL it can
     * only grow stale by remote actions we did not hear about. Short enough
     * that an accepted request from the other side appears promptly.
     */
    suspend fun friends(force: Boolean = false): Result<List<FriendRow>> {
        val me = requireAccount(account).getOrElse { return failure(it) }
        val client = pushClientOverride ?: Cloud.requireConfigured.getOrElse { return failure(it) }
        return attempt {
            cache.getOrFetch(
                key = CloudReadCache.KEY_FRIENDS,
                ttlMs = 30_000,
                force = force,
                userId = me.userId,
                backend = client,
            ) {
                account.withAccount(me.userId) {
                    if (pushClientOverride == null && Cloud.requireConfigured.getOrNull() !== client) {
                        throw CancellationException("Friends backend changed")
                    }
                    // RLS already shows only rows where we are a party; the
                    // or-filter just keeps the decode explicit.
                    val rows = client.postgrest.from("friendships").select {
                        filter {
                            or {
                                eq("requester_id", me.userId)
                                eq("addressee_id", me.userId)
                            }
                        }
                    }.decodeList<FriendshipDto>()

                    val counterpartIds = rows.map {
                        if (it.requesterId == me.userId) it.addresseeId else it.requesterId
                    }
                    val profiles = chunks(counterpartIds, ID_FILTER_CHUNK).flatMap { ids ->
                        client.postgrest.from("profiles").select {
                            filter { isIn("id", ids) }
                        }.decodeList<ProfileNameDto>()
                    }.associateBy { it.id }
                    // An allies-only requester's profile stays unreadable until we
                    // accept, which showed every request as "Hidden Ironbound". The
                    // inbox (a definer RPC) already carries their name, and names
                    // are public anyway (find_hunter), so borrow it from there.
                    val requesterNames = if (rows.any { !it.accepted && it.addresseeId == me.userId && profiles[it.requesterId] == null }) {
                        attempt {
                            client.postgrest.rpc(RPC_MY_INBOX).decodeList<InboxRowDto>()
                                .filter { it.kind == "request" }
                                .associate { it.actorId to it.actorName }
                        }.getOrDefault(emptyMap())
                    } else {
                        emptyMap()
                    }
                    rows.map { row ->
                        val other = if (row.requesterId == me.userId) row.addresseeId else row.requesterId
                        val profile = profiles[other]
                        FriendRow(
                            userId = other,
                            displayName = profile?.displayName
                                ?: requesterNames[other]?.takeIf { it.isNotBlank() }
                                ?: hiddenLifterName(),
                            accepted = row.accepted,
                            // Incoming = they asked us and it is not accepted yet.
                            incoming = row.addresseeId == me.userId && !row.accepted,
                            level = profile?.level,
                            currentTitleId = profile?.currentTitleId,
                            crestId = profile?.currentCrestId,
                        )
                    }
                }
            }
        }.recoverCatching { error ->
            throw MessageException(Cloud.explain(error), error)
        }
    }

    /**
     * The caller's circle, or null when they are in none. TTL 30s like the
     * friends list; create/join/leave invalidate it at once.
     */
    suspend fun circle(force: Boolean = false): Result<Circle?> {
        val me = requireAccount(account).getOrElse { return failure(it) }
        val client = Cloud.requireConfigured.getOrElse { return failure(it) }
        return runCatching {
            cache.getOrFetch(
                key = CloudReadCache.KEY_CIRCLE,
                ttlMs = 30_000,
                force = force,
                userId = me.userId,
                backend = client,
            ) {
                fetchCircle(client)
            }
        }.recoverCatching { error ->
            throw MessageException(Cloud.explain(error), error)
        }
    }

    private suspend fun fetchCircle(client: io.github.jan.supabase.SupabaseClient): Circle? =
        client.postgrest.rpc(RPC_MY_CIRCLE).decodeList<CircleDto>().singleOrNull()?.toCircle()

    suspend fun createCircle(name: String): Result<Circle> {
        val me = requireAccount(account).getOrElse { return failure(it) }
        val client = Cloud.requireConfigured.getOrElse { return failure(it) }
        val trimmed = name.trim()
        if (trimmed.isEmpty()) {
            return failure(MessageException(cloudThemed(R.string.cloud_circle_name_missing, R.string.cloud_circle_name_missing__t)))
        }
        return runCatching {
            client.postgrest.rpc(RPC_CREATE_CIRCLE, rpcArgs(CreateCircleArgs(name = trimmed)))
            cache.invalidate(CloudReadCache.KEY_CIRCLE)
            fetchCircle(client)
                ?: throw MessageException(cloudThemed(R.string.cloud_circle_missing, R.string.cloud_circle_missing__t))
        }.recoverCatching { error ->
            throw MessageException(Cloud.explain(error), error)
        }
    }

    suspend fun joinCircle(code: String): Result<Circle> {
        val me = requireAccount(account).getOrElse { return failure(it) }
        val client = Cloud.requireConfigured.getOrElse { return failure(it) }
        val cleaned = code.trim().uppercase()
        if (!isValidInviteCode(cleaned)) {
            return failure(MessageException(cloudText(R.string.cloud_circle_code_shape)))
        }
        return runCatching {
            val status = JoinStatus.parse(
                client.postgrest.rpc(RPC_JOIN_CIRCLE, rpcArgs(JoinCircleArgs(code = cleaned))).data,
            )
            JoinStatus.refusal(status)?.let { throw MessageException(it) }
            cache.invalidate(CloudReadCache.KEY_CIRCLE)
            fetchCircle(client)
                ?: throw MessageException(cloudThemed(R.string.cloud_circle_missing, R.string.cloud_circle_missing__t))
        }.recoverCatching { error ->
            throw MessageException(Cloud.explain(error), error)
        }
    }

    suspend fun leaveCircle(): Result<Unit> {
        val me = requireAccount(account).getOrElse { return failure(it) }
        val client = Cloud.requireConfigured.getOrElse { return failure(it) }
        return runCatching {
            client.postgrest.rpc(RPC_LEAVE_CIRCLE)
            Unit
        }.onSuccess {
            cache.invalidate(CloudReadCache.KEY_CIRCLE)
        }.recoverCatching { error ->
            throw MessageException(Cloud.explain(error), error)
        }
    }

    /**
     * The Keeper sets how many days each member aims to train per week; the
     * server refuses anyone else, and applies the change from next week.
     */
    suspend fun setCircleGoal(perMember: Int): Result<Unit> {
        requireAccount(account).getOrElse { return failure(it) }
        val client = Cloud.requireConfigured.getOrElse { return failure(it) }
        if (perMember !in Circle.PER_MEMBER_RANGE) {
            return failure(MessageException(cloudText(R.string.cloud_circle_goal_range)))
        }
        return runCatching {
            client.postgrest.rpc(RPC_SET_CIRCLE_GOAL, rpcArgs(SetCircleGoalArgs(perMember = perMember)))
            Unit
        }.onSuccess {
            cache.invalidate(CloudReadCache.KEY_CIRCLE)
        }.recoverCatching { error ->
            throw MessageException(Cloud.explain(error), error)
        }
    }

    /** The Keeper renames the circle; the server refuses anyone else. */
    suspend fun renameCircle(name: String): Result<Unit> {
        val trimmed = name.trim()
        if (trimmed.length !in 1..24) return failure(MessageException(cloudThemed(R.string.cloud_circle_name_length, R.string.cloud_circle_name_length__t)))
        return circleWrite { it.postgrest.rpc(RPC_SET_CIRCLE_NAME, rpcArgs(SetCircleNameArgs(name = trimmed))) }
            .map { }
    }

    /** The Keeper retires the invite code for a fresh one; answers the new code. */
    suspend fun rotateCircleCode(): Result<String> =
        circleWrite { JoinStatus.parse(it.postgrest.rpc(RPC_ROTATE_CIRCLE_CODE).data) }

    /** The Keeper removes a member (never themselves); the server refuses anyone else. */
    suspend fun removeCircleMember(userId: String): Result<Unit> =
        circleWrite { it.postgrest.rpc(RPC_KICK_CIRCLE_MEMBER, rpcArgs(KickCircleMemberArgs(userId = userId))) }
            .map { }

    /** One Keeper write: signed in, configured, the circle read dropped on success, errors in the app's words. */
    private suspend fun <T> circleWrite(call: suspend (io.github.jan.supabase.SupabaseClient) -> T): Result<T> {
        requireAccount(account).getOrElse { return failure(it) }
        val client = Cloud.requireConfigured.getOrElse { return failure(it) }
        return runCatching { call(client) }
            .onSuccess { cache.invalidate(CloudReadCache.KEY_CIRCLE) }
            .recoverCatching { error -> throw MessageException(Cloud.explain(error)) }
    }

    /**
     * The weekly bonus the lifter is owed, from the server's SETTLED record:
     * the weeks they were on the roster of a circle that met its goal. Reading
     * it also settles whatever is due, so it is the call every circle read
     * makes (CircleBonus). Never cached: a stale answer would pay late.
     */
    suspend fun circleBonuses(): Result<List<CircleBonusDto>> {
        requireAccount(account).getOrElse { return failure(it) }
        val client = Cloud.requireConfigured.getOrElse { return failure(it) }
        return runCatching {
            client.postgrest.rpc(RPC_CIRCLE_BONUSES).decodeList<CircleBonusDto>()
        }.recoverCatching { error ->
            throw MessageException(Cloud.explain(error), error)
        }
    }

    suspend fun requestFriend(displayName: String): Result<Unit> {
        val me = requireAccount(account).getOrElse { return failure(it) }
        val client = Cloud.requireConfigured.getOrElse { return failure(it) }
        val name = displayName.trim()
        if (name.isEmpty()) {
            return Result.failure(MessageException(cloudThemed(R.string.cloud_ally_type_name, R.string.cloud_ally_type_name__t)))
        }
        return runCatching {
            val exact = exactFriend(client, name)
            if (exact.id == me.userId) {
                throw MessageException(cloudThemed(R.string.cloud_ally_self_request, R.string.cloud_ally_self_request__t))
            }
            client.postgrest.from("friendships").insert(
                FriendshipDto(requesterId = me.userId, addresseeId = exact.id, accepted = false),
            )
            Unit
        }.onSuccess {
            cache.invalidate(CloudReadCache.KEY_FRIENDS)
        }.recoverCatching { error ->
            if (error is PostgrestRestException && error.code == "23505") {
                throw MessageException(cloudText(R.string.cloud_ally_already_requested, name))
            }
            throw MessageException(Cloud.explain(error), error)
        }
    }

    internal suspend fun findFriend(displayName: String): Result<ProfileNameDto> {
        val me = requireAccount(account).getOrElse { return failure(it) }
        val client = Cloud.requireConfigured.getOrElse { return failure(it) }
        return runCatching {
            exactFriend(client, displayName.trim()).also {
                if (it.id == me.userId) {
                    throw MessageException(cloudThemed(R.string.cloud_ally_self_request, R.string.cloud_ally_self_request__t))
                }
            }
        }.recoverCatching { error ->
            if (error is kotlinx.coroutines.CancellationException) throw error
            throw MessageException(Cloud.explain(error), error)
        }
    }

    // The exact-name RPC only reveals the id and name the caller already typed.
    private suspend fun exactFriend(client: io.github.jan.supabase.SupabaseClient, name: String): ProfileNameDto =
        client.postgrest.rpc(RPC_FIND_HUNTER, rpcArgs(FindHunterArgs(name = name)))
            .decodeList<ProfileNameDto>()
            .firstOrNull { it.displayName.equals(name, ignoreCase = true) }
            ?: throw MessageException(cloudThemed(R.string.cloud_ally_not_found, R.string.cloud_ally_not_found__t, name))

    /**
     * Same semantics as [requestFriend], but keyed by id for feed
     * tap-through (a row we can see always carries its user_id; its name may
     * be hidden). An existing friendship/request row is success — the tap is
     * idempotent, not an error the player must dismiss.
     */
    suspend fun requestFriendById(userId: String): Result<Unit> {
        val me = requireAccount(account).getOrElse { return failure(it) }
        val client = Cloud.requireConfigured.getOrElse { return failure(it) }
        if (userId == me.userId) {
            return Result.failure(MessageException(cloudThemed(R.string.cloud_ally_self_request, R.string.cloud_ally_self_request__t)))
        }
        return runCatching {
            client.postgrest.from("friendships").insert(
                FriendshipDto(requesterId = me.userId, addresseeId = userId, accepted = false),
            )
            Unit
        }.onSuccess {
            cache.invalidate(CloudReadCache.KEY_FRIENDS)
        }.recoverCatching { error ->
            // Already requested or already friends: nothing to do.
            if (error !is PostgrestRestException || error.code != "23505") {
                throw MessageException(Cloud.explain(error), error)
            }
        }
    }

    suspend fun acceptFriend(userId: String): Result<Unit> {
        val me = requireAccount(account).getOrElse { return failure(it) }
        val client = Cloud.requireConfigured.getOrElse { return failure(it) }
        return runCatching {
            // RLS: only the addressee may flip accepted. Asking the rows back
            // tells us whether anything actually changed.
            val updated = client.postgrest.from("friendships").update(
                {
                    set("accepted", true)
                },
            ) {
                filter {
                    eq("requester_id", userId)
                    eq("addressee_id", me.userId)
                }
                select()
            }.decodeList<FriendshipDto>()
            if (updated.isEmpty()) {
                throw MessageException(cloudThemed(R.string.cloud_ally_no_pending, R.string.cloud_ally_no_pending__t))
            }
        }.onSuccess {
            cache.invalidate(CloudReadCache.KEY_FRIENDS)
        }.recoverCatching { error ->
            throw MessageException(Cloud.explain(error), error)
        }
    }

    suspend fun friendSessions(userId: String, limit: Int = 20): Result<List<FriendSession>> {
        val client = pushClientOverride ?: Cloud.requireConfigured.getOrElse { return failure(it) }
        return runCatching {
            client.postgrest.from("sessions").select(Columns.raw("*, session_sets(count)")) {
                // NULL comparison in SQL filters out uncompleted sessions.
                // Scoped to this lifter — without the user_id term the filter
                // returned EVERY visible lifter's sessions under the tapped
                // row (the on-device defect).
                filter {
                    eq("user_id", userId)
                    gt("completed_at", "1970-01-02T00:00:00Z")
                }
                // The timestamp filter excludes nulls. Match the owner's recency index.
                order("completed_at", Order.DESCENDING, nullsFirst = true)
                limit(limit.toLong())
            }.decodeList<FriendSessionDto>()
        }.map { list ->
            // Empty under RLS = this lifter does not share with you (or truly
            // has no sessions) — that is data, not an error; the UI words it
            // as "not shared with you".
            list.map { dto ->
                FriendSession(
                    id = dto.id,
                    label = dto.label,
                    title = dto.title,
                    note = dto.note,
                    completedAtMs = dto.completedAt?.let { Instant.parse(it).toEpochMilli() },
                    xpAwarded = dto.xpAwarded,
                    strengthScore = dto.strengthScore,
                    sets = dto.setCounts.sumOf { it.count }.toInt(),
                    editedAtMs = dto.editedAt?.let { runCatching { Instant.parse(it).toEpochMilli() }.getOrNull() },
                )
            }
        }.recoverCatching { error ->
            throw MessageException(Cloud.explain(error), error)
        }
    }

    /**
     * The public feed: everyone's workouts the caller's RLS allows them to
     * see, newest first. `beforeMs` paginates: fetch the page older than it.
     * Private notes never appear here — they never reach the server.
     *
     * TTL 20s on the FIRST page only: the feed is browsed by scrolling back
     * and forth, and a screen re-entry or tab switch within 20s should not
     * re-download the first page. Older pages are not cached — they are append-only
     * per scroll position and each is requested once anyway. Reaction taps
     * are recorded as an overlay applied to every handed-out page, so older
     * (paged) entries reflect the optimistic state too, not just page one.
     */
    /** A previous first page can stay visible while the normal TTL read refreshes it. */
    internal suspend fun cachedFeed(): List<FeedEntry>? {
        val client = Cloud.requireConfigured.getOrNull() ?: return null
        val userId = account.account.value?.userId ?: return null
        val previous = cache.peek<List<FeedEntry>>(CloudReadCache.KEY_FEED_FIRST_PAGE, userId, client) ?: return null
        return cache.applyReactions(previous)
    }

    suspend fun feed(
        limit: Int = 10,
        beforeMs: Long? = null,
        force: Boolean = false,
    ): Result<List<FeedEntry>> {
        val client = pushClientOverride ?: Cloud.requireConfigured.getOrElse { return failure(it) }
        val me = account.account.value
        val fetch: suspend () -> List<FeedEntry> = {
            client.postgrest.from("public_feed").select {
                if (beforeMs != null) {
                    filter { lt("completed_at", Instant.ofEpochMilli(beforeMs).toString()) }
                }
                // public_feed excludes null completion times. Match the sessions_completed_idx order.
                order("completed_at", Order.DESCENDING, nullsFirst = true)
                limit(limit.toLong())
            }.decodeList<FeedEntryDto>().map { it.toFeedEntry() }.let { fresh ->
                // The server's own values are the truth: drop any overlay
                // entry it already reflects before the page is cached.
                cache.reconcileReactions(fresh)
                fresh
            }
        }
        return runCatching {
            if (beforeMs == null) {
                cache.getOrFetch(
                    key = CloudReadCache.KEY_FEED_FIRST_PAGE,
                    ttlMs = 20_000,
                    force = force,
                    userId = me?.userId,
                    backend = client,
                    fetch = fetch,
                )
            } else {
                fetch()
            }.let { cache.applyReactions(it) }
        }.recoverCatching { error ->
            throw MessageException(Cloud.explain(error), error)
        }
    }

    /**
     * Sets (or with null, removes) the caller's one reaction to a workout.
     * Idempotent: repeating the current state is a no-op, never an error.
     */
    suspend fun react(sessionId: String, reaction: Reaction?): Result<Unit> {
        val me = requireAccount(account).getOrElse { return failure(it) }
        val client = Cloud.requireConfigured.getOrElse { return failure(it) }
        return runCatching {
            if (reaction == null) {
                client.postgrest.from("session_likes").delete {
                    filter {
                        eq("session_id", sessionId)
                        eq("user_id", me.userId)
                    }
                }
            } else {
                client.postgrest.from("session_likes").upsert(
                    SessionLikeDto(sessionId = sessionId, userId = me.userId, kind = reaction.wire),
                ) {
                    // Merge, not DO NOTHING: since 0018 an update policy lets
                    // the row's owner change `kind`, and switching salute to
                    // flame IS the conflict path. ignoreDuplicates would keep
                    // the old kind and report success.
                    onConflict = "session_id,user_id"
                }
            }
            // Optimistic: record the overlay the feed applies at hand-out —
            // this also covers older paged entries, which are never cached.
            cache.recordReaction(sessionId, reaction)
            cache.invalidate("${CloudReadCache.KEY_LIKERS}:$sessionId")
            Unit
        }.recoverCatching { error ->
            throw MessageException(Cloud.explain(error), error)
        }
    }

    internal suspend fun reactionSummary(sessionId: String): Result<Pair<Map<Reaction, Int>, Reaction?>> {
        val me = requireAccount(account).getOrElse { return failure(it) }
        val client = Cloud.requireConfigured.getOrElse { return failure(it) }
        return attempt {
            account.withAccount(me.userId) {
                if (Cloud.requireConfigured.getOrNull() !== client) throw CancellationException("Reaction backend changed")
                val entry = client.postgrest.from("public_feed").select {
                    filter { eq("session_id", sessionId) }
                }.decodeList<FeedEntryDto>().firstOrNull()?.toFeedEntry()
                if (entry != null) return@withAccount entry.reactions to entry.myReaction

                // A muted lifter's workout can still be visible outside Feed.
                val visible = client.postgrest.from("sessions").select(Columns.list("id")) {
                    filter { eq("id", sessionId) }
                }.decodeList<JsonObject>().isNotEmpty()
                if (!visible) throw MessageException(cloudThemed(R.string.cloud_sync_trial_hidden, R.string.cloud_sync_trial_hidden__t))
                val counts = Reaction.entries.associateWith { reaction ->
                    val count = client.postgrest.from("session_likes").select {
                        head = true
                        count(Count.EXACT)
                        filter {
                            eq("session_id", sessionId)
                            eq("kind", reaction.wire)
                        }
                    }.countOrNull() ?: error("Missing reaction count")
                    count.toInt()
                }
                val mine = client.postgrest.from("session_likes").select {
                    filter {
                        eq("session_id", sessionId)
                        eq("user_id", me.userId)
                    }
                    limit(1)
                }.decodeList<SessionLikeDto>().firstOrNull()
                counts to Reaction.fromWire(mine?.kind)
            }
        }.recoverCatching { error ->
            if (error is MessageException) throw error
            throw MessageException(Cloud.explain(error), error)
        }
    }

    /**
     * Who reacted to a session, newest first. One PostgREST embed
     * (session_likes -> profiles) so the owner sees names without a second
     * round trip. An RLS refusal is a visibility answer, worded as such.
     */
    suspend fun likers(sessionId: String): Result<List<Liker>> {
        val client = Cloud.requireConfigured.getOrElse { return failure(it) }
        return runCatching {
            cache.getOrFetch(
                key = "${CloudReadCache.KEY_LIKERS}:$sessionId",
                ttlMs = 30_000,
                force = false,
                userId = account.account.value?.userId,
                backend = client,
            ) {
                client.postgrest.from("session_likes").select(
                    Columns.raw("user_id, kind, created_at, profiles(display_name)"),
                ) {
                    filter { eq("session_id", sessionId) }
                    order("created_at", Order.DESCENDING)
                    // The list is a name wall, not a ledger; a cap keeps the
                    // payload bounded no matter how viral a session gets.
                    limit(50)
                }.decodeList<LikerRowDto>().map { row ->
                    Liker(
                        userId = row.userId,
                        displayName = row.profile?.displayName ?: hiddenLifterName(),
                        likedAtMs = Instant.parse(row.createdAt).toEpochMilli(),
                        reaction = Reaction.fromWire(row.kind),
                    )
                }
            }
        }.recoverCatching { error ->
            if (error is PostgrestRestException && error.code == "42501") {
                throw MessageException(cloudThemed(R.string.cloud_tributes_hidden, R.string.cloud_tributes_hidden__t))
            }
            throw MessageException(Cloud.explain(error), error)
        }
    }

    /**
     * A workout's comments, oldest first, capped at the server's per-workout
     * limit so the thread is always whole.
     *
     * TTL 15s: a thread is read while people are talking in it, so it must
     * catch up quickly, but re-entering it inside a few seconds should not
     * re-download it. Our own add/delete invalidate the key at once.
     */
    suspend fun comments(sessionId: String, force: Boolean = false): Result<List<Comment>> {
        val client = Cloud.requireConfigured.getOrElse { return failure(it) }
        return runCatching {
            cache.getOrFetch(
                key = "${CloudReadCache.KEY_COMMENTS}:$sessionId",
                ttlMs = 15_000,
                force = force,
                userId = account.account.value?.userId,
                backend = client,
            ) {
                client.postgrest.from("session_comments").select(
                    Columns.raw(COMMENT_COLUMNS),
                ) {
                    filter { eq("session_id", sessionId) }
                    order("created_at", Order.ASCENDING)
                    limit(COMMENTS_PER_WORKOUT)
                }.decodeList<CommentDto>().map { it.toComment() }
            }
        }.recoverCatching { error ->
            throw MessageException(Cloud.explain(error), error)
        }
    }

    suspend fun addComment(sessionId: String, body: String): Result<Comment> {
        val me = requireAccount(account).getOrElse { return failure(it) }
        val client = Cloud.requireConfigured.getOrElse { return failure(it) }
        val text = body.trim()
        // Refused here so the lifter reads why; the server check would
        // answer the same text with an opaque 23514.
        if (text.isEmpty()) {
            return Result.failure(MessageException(cloudText(R.string.cloud_remark_empty)))
        }
        if (text.length > WireLimits.COMMENT_MAX) {
            return Result.failure(
                MessageException(UiText.themedPlural(R.plurals.cloud_remark_too_long, R.plurals.cloud_remark_too_long__t, WireLimits.COMMENT_MAX)),
            )
        }
        return runCatching {
            // Read back so the thread shows the server's author_name and
            // created_at (set by trigger) rather than a local guess.
            client.postgrest.from("session_comments").insert(
                CommentInsertDto(sessionId = sessionId, userId = me.userId, body = text),
            ) {
                select(Columns.raw(COMMENT_COLUMNS))
            }.decodeSingle<CommentDto>().toComment()
        }.onSuccess {
            cache.invalidate("${CloudReadCache.KEY_COMMENTS}:$sessionId")
            // The card's comment count lives on the cached first page.
            cache.invalidate(CloudReadCache.KEY_FEED_FIRST_PAGE)
        }.recoverCatching { error ->
            throw MessageException(Cloud.explain(error), error)
        }
    }

    suspend fun deleteComment(commentId: String): Result<Unit> {
        requireAccount(account).getOrElse { return failure(it) }
        val client = Cloud.requireConfigured.getOrElse { return failure(it) }
        return runCatching {
            // RLS turns a delete it refuses into "0 rows", not an error, so
            // ask for the rows back: otherwise a refused delete would report
            // success and the comment would reappear on the next refresh.
            val deleted = client.postgrest.from("session_comments").delete {
                filter { eq("id", commentId) }
                select(Columns.raw("id"))
            }.decodeList<CommentIdDto>()
            if (deleted.isEmpty()) {
                throw MessageException(cloudThemed(R.string.cloud_remark_gone, R.string.cloud_remark_gone__t))
            }
        }.onSuccess {
            // The session id is not known here; threads are cheap to refetch.
            cache.invalidatePrefix("${CloudReadCache.KEY_COMMENTS}:")
            cache.invalidate(CloudReadCache.KEY_FEED_FIRST_PAGE)
            cache.invalidate(CloudReadCache.KEY_INBOX)
        }.recoverCatching { error ->
            throw MessageException(Cloud.explain(error), error)
        }
    }

    /**
     * The caller's inbox: ally requests, accepted requests, comments and
     * reactions on their workouts, replies in threads they remarked in, and
     * circle joins and goals, newest first. Derived on the server by
     * my_inbox(), never stored, so it cannot grow with time.
     *
     * TTL 30s, like [friends]: new items only arrive when someone acts, and
     * InboxWorker's half-hourly poll refreshes the unread count in the
     * background anyway.
     */
    suspend fun inbox(force: Boolean = false): Result<Inbox> {
        val me = requireAccount(account).getOrElse { return failure(it) }
        val client = inboxClient().getOrElse { return failure(it) }
        return attempt {
            account.withAccount(me.userId) {
                var sequence = 0L
                val state = synchronized(inboxStateLock) {
                    inboxState(me.userId, client).also {
                        sequence = ++it.nextRead
                    }
                }
                val inbox = cache.getOrFetch(
                    key = CloudReadCache.KEY_INBOX,
                    ttlMs = 30_000,
                    force = force,
                    userId = me.userId,
                    backend = client,
                ) {
                    val items = client.postgrest.rpc(RPC_MY_INBOX).decodeList<InboxRowDto>().mapNotNull { it.toInboxItem() }
                    Inbox(items, inboxSeenAt(client, me.userId))
                }
                synchronized(inboxStateLock) {
                    if (inboxSnapshot !== state || !currentInboxScope(me.userId, client)) return@synchronized inbox
                    observeSeen(state, inbox.seenAtMs)
                    // Only a successful newer read supersedes an older successful response.
                    if (sequence >= state.publishedRead) {
                        state.publishedRead = sequence
                        state.items = inbox.items
                    }
                    publishInboxCount(state)
                    if (state.seenAtMs == inbox.seenAtMs) inbox else inbox.copy(seenAtMs = state.seenAtMs)
                }
            }
        }.recoverCatching { error ->
            throw MessageException(Cloud.explain(error), error)
        }
    }

    suspend fun markInboxSeen(
        expectedUserId: String,
        expectedClient: io.github.jan.supabase.SupabaseClient,
    ): Result<Unit> {
        return attempt {
            account.withAccount(expectedUserId) {
                val state = synchronized(inboxStateLock) { inboxState(expectedUserId, expectedClient) }
                expectedClient.postgrest.rpc(RPC_MARK_INBOX_SEEN)
                if (!currentInboxScope(expectedUserId, expectedClient)) throw CancellationException("Inbox scope changed")
                withContext(NonCancellable) { cache.invalidate(CloudReadCache.KEY_INBOX) }
                // The RPC returns no timestamp. Read its server watermark rather than erasing a newer event's count.
                val seenAt = checkNotNull(inboxSeenAt(expectedClient, expectedUserId)) { "Inbox seen watermark missing" }
                synchronized(inboxStateLock) {
                    observeSeen(state, seenAt)
                    publishInboxCount(state)
                }
            }
        }.recoverCatching { error ->
            throw MessageException(Cloud.explain(error), error)
        }
    }

    internal suspend fun acceptInboxFriendRequest(
        userId: String,
        createdAt: String,
        expectedUserId: String,
        expectedClient: io.github.jan.supabase.SupabaseClient,
    ): Result<Boolean> = attempt {
        account.withAccount(expectedUserId) {
            if (!currentInboxScope(expectedUserId, expectedClient)) throw CancellationException("Inbox scope changed")
            val updated = expectedClient.postgrest.from("friendships").update({
                set("accepted", true)
            }) {
                filter {
                    eq("requester_id", userId)
                    eq("addressee_id", expectedUserId)
                    eq("accepted", false)
                    eq("created_at", createdAt)
                }
                select(Columns.raw("requester_id"))
            }.decodeList<JsonObject>().isNotEmpty()
            if (!currentInboxScope(expectedUserId, expectedClient)) throw CancellationException("Inbox scope changed")
            invalidateSocialReads()
            updated
        }
    }.recoverCatching { error ->
        throw MessageException(Cloud.explain(error), error)
    }

    internal suspend fun declineFriendRequest(
        userId: String,
        createdAt: String,
        expectedUserId: String,
        expectedClient: io.github.jan.supabase.SupabaseClient,
    ): Result<Boolean> = attempt {
        account.withAccount(expectedUserId) {
            if (!currentInboxScope(expectedUserId, expectedClient)) throw CancellationException("Inbox scope changed")
            val deleted = expectedClient.postgrest.from("friendships").delete {
                filter {
                    eq("requester_id", userId)
                    eq("addressee_id", expectedUserId)
                    eq("accepted", false)
                    eq("created_at", createdAt)
                }
                select(Columns.raw("requester_id"))
            }.decodeList<JsonObject>().isNotEmpty()
            if (!currentInboxScope(expectedUserId, expectedClient)) throw CancellationException("Inbox scope changed")
            invalidateSocialReads()
            deleted
        }
    }.recoverCatching { error ->
        throw MessageException(Cloud.explain(error), error)
    }

    /**
     * Ends an alliance, or withdraws/declines a pending request: the
     * friendships row is deleted whichever side created it. Nothing to
     * delete is success — the pair is already apart.
     */
    suspend fun removeFriend(userId: String): Result<Unit> {
        val me = requireAccount(account).getOrElse { return failure(it) }
        val client = Cloud.requireConfigured.getOrElse { return failure(it) }
        return runCatching {
            client.postgrest.from("friendships").delete {
                filter {
                    or {
                        and {
                            eq("requester_id", me.userId)
                            eq("addressee_id", userId)
                        }
                        and {
                            eq("requester_id", userId)
                            eq("addressee_id", me.userId)
                        }
                    }
                }
            }
            Unit
        }.onSuccess {
            // Friends-only workouts of theirs leave our feed with the alliance.
            invalidateSocialReads()
        }.recoverCatching { error ->
            throw MessageException(Cloud.explain(error), error)
        }
    }

    /** TTL 30s; our own block/unblock invalidate it at once. */
    suspend fun blocked(force: Boolean = false): Result<List<BlockedLifter>> {
        val me = requireAccount(account).getOrElse { return failure(it) }
        val client = Cloud.requireConfigured.getOrElse { return failure(it) }
        return runCatching {
            cache.getOrFetch(
                key = CloudReadCache.KEY_BLOCKED,
                ttlMs = 30_000,
                force = force,
                userId = me.userId,
                backend = client,
            ) {
                client.postgrest.from("blocks").select(Columns.raw("blocked_id, blocked_name")) {
                    filter { eq("blocker_id", me.userId) }
                    order("created_at", Order.DESCENDING)
                }.decodeList<BlockDto>().map {
                    BlockedLifter(
                        userId = it.blockedId,
                        displayName = it.blockedName?.takeIf { name -> name.isNotBlank() } ?: hiddenLifterName(),
                    )
                }
            }
        }.recoverCatching { error ->
            throw MessageException(Cloud.explain(error), error)
        }
    }

    /** Blocking also ends any alliance (server trigger). Already blocked is success. */
    suspend fun block(userId: String): Result<Unit> {
        val me = requireAccount(account).getOrElse { return failure(it) }
        val client = Cloud.requireConfigured.getOrElse { return failure(it) }
        if (userId == me.userId) {
            return Result.failure(MessageException(cloudText(R.string.cloud_block_self)))
        }
        return runCatching {
            client.postgrest.from("blocks").insert(BlockInsertDto(blockerId = me.userId, blockedId = userId))
            Unit
        }.recoverCatching { error ->
            if (error !is PostgrestRestException || error.code != "23505") {
                throw MessageException(Cloud.explain(error), error)
            }
        }.onSuccess {
            // The trigger deleted the friendship and RLS now hides their
            // workouts, comments and inbox items: every cached answer that
            // could still show them is stale.
            invalidateSocialReads()
            cache.invalidate(CloudReadCache.KEY_BLOCKED)
        }
    }

    suspend fun unblock(userId: String): Result<Unit> {
        val me = requireAccount(account).getOrElse { return failure(it) }
        val client = Cloud.requireConfigured.getOrElse { return failure(it) }
        return runCatching {
            client.postgrest.from("blocks").delete {
                filter {
                    eq("blocker_id", me.userId)
                    eq("blocked_id", userId)
                }
            }
            Unit
        }.onSuccess {
            invalidateSocialReads()
            cache.invalidate(CloudReadCache.KEY_BLOCKED)
        }.recoverCatching { error ->
            throw MessageException(Cloud.explain(error), error)
        }
    }

    /** Ids of the lifters the caller muted. TTL 30s; mute/unmute invalidate it. */
    suspend fun mutedIds(force: Boolean = false): Result<Set<String>> {
        val me = requireAccount(account).getOrElse { return failure(it) }
        val client = Cloud.requireConfigured.getOrElse { return failure(it) }
        return runCatching {
            cache.getOrFetch(
                key = CloudReadCache.KEY_MUTED,
                ttlMs = 30_000,
                force = force,
                userId = me.userId,
                backend = client,
            ) {
                client.postgrest.from("mutes").select(Columns.raw("muted_id")) {
                    filter { eq("muter_id", me.userId) }
                }.decodeList<MuteDto>().map { it.mutedId }.toSet()
            }
        }.recoverCatching { error ->
            throw MessageException(Cloud.explain(error), error)
        }
    }

    /** The muted lifter is not told. Already muted is success. */
    suspend fun mute(userId: String): Result<Unit> {
        val me = requireAccount(account).getOrElse { return failure(it) }
        val client = Cloud.requireConfigured.getOrElse { return failure(it) }
        if (userId == me.userId) {
            return Result.failure(MessageException(cloudText(R.string.cloud_mute_self)))
        }
        return runCatching {
            client.postgrest.from("mutes").insert(MuteInsertDto(muterId = me.userId, mutedId = userId))
            Unit
        }.recoverCatching { error ->
            if (error !is PostgrestRestException || error.code != "23505") {
                throw MessageException(Cloud.explain(error), error)
            }
        }.onSuccess {
            // The feed view and my_inbox() now drop them server-side.
            invalidateSocialReads()
            cache.invalidate(CloudReadCache.KEY_MUTED)
        }
    }

    suspend fun unmute(userId: String): Result<Unit> {
        val me = requireAccount(account).getOrElse { return failure(it) }
        val client = Cloud.requireConfigured.getOrElse { return failure(it) }
        return runCatching {
            client.postgrest.from("mutes").delete {
                filter {
                    eq("muter_id", me.userId)
                    eq("muted_id", userId)
                }
            }
            Unit
        }.onSuccess {
            invalidateSocialReads()
            cache.invalidate(CloudReadCache.KEY_MUTED)
        }.recoverCatching { error ->
            throw MessageException(Cloud.explain(error), error)
        }
    }

    /**
     * Files a report for the owner to review in the Supabase dashboard.
     * Write-only: no client can read reports back, so nothing is selected.
     */
    suspend fun report(
        targetUserId: String,
        reason: ReportReason,
        note: String,
        sessionId: String? = null,
        commentId: String? = null,
    ): Result<Unit> {
        val me = requireAccount(account).getOrElse { return failure(it) }
        val client = Cloud.requireConfigured.getOrElse { return failure(it) }
        if (targetUserId == me.userId) {
            return Result.failure(MessageException(cloudText(R.string.cloud_report_self)))
        }
        val text = note.trim()
        if (text.length > WireLimits.REPORT_NOTE_MAX) {
            return Result.failure(
                MessageException(UiText.plural(R.plurals.cloud_report_note_too_long, WireLimits.REPORT_NOTE_MAX)),
            )
        }
        return runCatching {
            client.postgrest.from("reports").insert(
                ReportDto(
                    reporterId = me.userId,
                    targetUserId = targetUserId,
                    sessionId = sessionId,
                    commentId = commentId,
                    reason = reason.wire,
                    note = text,
                ),
            )
            Unit
        }.recoverCatching { error ->
            throw MessageException(Cloud.explain(error), error)
        }
    }

    /** Everything a block, mute or unfriend can change the answer of. */
    private suspend fun invalidateSocialReads() {
        cache.invalidate(CloudReadCache.KEY_FRIENDS)
        cache.invalidate(CloudReadCache.KEY_FEED_FIRST_PAGE)
        cache.invalidate(CloudReadCache.KEY_INBOX)
        cache.invalidate(CloudReadCache.KEY_LEADERBOARD)
        cache.invalidate(CloudReadCache.KEY_WORKOUT_XP_LEADERBOARD)
        cache.invalidatePrefix("${CloudReadCache.KEY_COMMENTS}:")
        cache.invalidatePrefix("${CloudReadCache.KEY_LIKERS}:")
        cache.invalidate(CloudReadCache.KEY_LIFT_BOARD)
        cache.invalidatePrefix("${CloudReadCache.KEY_WORKOUT}:")
    }

    private fun completedDates(completed: List<com.ironvellum.app.domain.WorkoutSession>): Set<LocalDate> =
        completed.mapNotNull { session ->
            session.completedAtMs?.let {
                Instant.ofEpochMilli(it).atZone(ZoneId.systemDefault()).toLocalDate()
            }
        }.toSet()

    // Internal helpers also support the push-selection and wire-format tests.
    internal companion object {
        /** `session_comments` columns the thread reads; one list for select and read-back. */
        private const val COMMENT_COLUMNS = "id, session_id, user_id, author_name, body, created_at"

        /** The server's per-workout comment ceiling: a thread fetch is always whole. */
        private const val COMMENTS_PER_WORKOUT = 200L

        /** PostgREST's default max-rows: one page of the server id sweep. */
        private const val SERVER_ID_PAGE = 1000L

        /** Imported history uses its owner-only tables, never the public feed path. */
        internal fun pendingForPush(
            completed: List<Pair<WorkoutSession, List<SessionSet>>>,
            watermark: Map<Long, Int>,
            cards: Map<Long, FeedCard> = emptyMap(),
            schemaVersion: Int? = null,
        ): List<Pair<WorkoutSession, List<SessionSet>>> = completed
            .filterNot { (session, _) -> session.imported }
            .filter { (session, sets) -> pushFingerprint(session, sets, cards[session.id], schemaVersion) != watermark[session.id] }
        internal fun pendingImportedForPush(
            completed: List<Pair<WorkoutSession, List<SessionSet>>>,
            watermark: Map<Long, Int>,
            schemaVersion: Int? = null,
        ): List<Pair<WorkoutSession, List<SessionSet>>> = completed
            .filter { (session, _) -> session.imported }
            .filter { (session, sets) -> pushFingerprint(session, sets, schemaVersion = schemaVersion) != watermark[session.id] }

        internal fun <T> chunks(rows: List<T>, size: Int = 500): List<List<T>> = rows.chunked(size)

        /** Sessions sent between two saves of the push watermark. */
        private const val SESSION_BATCH = 100

        /**
         * Ids per `isIn` filter on a uuid column: the filter rides in the URL, and 500 of them (18 KB) overrun
         * the limits of the proxies in front of PostgREST.
         */
        private const val ID_FILTER_CHUNK = 50

        /** Whether the cloud will take this set's name: `imported_session_sets.exercise_name` is capped at 64. */
        internal fun importedSetFits(set: SessionSet): Boolean =
            set.exerciseName.codePointCount(0, set.exerciseName.length) <= WireLimits.IMPORTED_EXERCISE_NAME_MAX

        /**
         * The keys of every set the cloud holds for [sessionIds] in [table], in chunks of ids and pages of rows:
         * one unchunked, unpaged select stops at PostgREST's 1000 rows and can outgrow the URL limit.
         */
        internal suspend fun setKeysOf(
            client: io.github.jan.supabase.SupabaseClient,
            table: String,
            sessionIds: List<String>,
            page: Long = SERVER_ID_PAGE,
        ): List<SessionSetKeyDto> {
            val keys = ArrayList<SessionSetKeyDto>()
            for (ids in chunks(sessionIds, ID_FILTER_CHUNK)) {
                var from = 0L
                while (true) {
                    val rows = client.postgrest.from(table).select(
                        Columns.list("id", "session_id", "exercise_name", "set_index"),
                    ) {
                        filter { isIn("session_id", ids) }
                        order("id", Order.ASCENDING)
                        range(from, from + page - 1)
                    }.decodeList<SessionSetKeyDto>()
                    keys += rows
                    if (rows.size < page) break
                    from += page
                }
            }
            return keys
        }

        internal fun webReady(version: Int?): Boolean = version != null && version >= 30

        /** The friend-safe workout card needs the schema that added `sessions.feed_card`. */
        internal fun feedReady(version: Int?): Boolean = version != null && version >= 32

        /** [FeedCardJson.build] for one workout: null for an imported one or one with no done set. */
        internal fun feedCardFor(session: WorkoutSession, sets: List<SessionSet>, book: RepBook, exercises: Map<Long, Exercise>): FeedCard? =
            FeedCardJson.build(session, sets, book, exercises)

        /** [cards] is null below schema 32: the `feed_card` key is then left out of the row entirely. */
        internal fun sessionDto(userId: String, session: WorkoutSession, cards: Map<Long, FeedCard>?, schemaVersion: Int? = 38): SessionDto = SessionDto(
            userId = userId,
            localId = session.id,
            label = session.label,
            startedAt = Instant.ofEpochMilli(session.startedAtMs).toString(),
            completedAt = session.completedAtMs?.let { Instant.ofEpochMilli(it).toString() },
            durationOverrideSec = if (schemaVersion != null && schemaVersion >= 38) session.durationOverrideSec?.let(::JsonPrimitive) ?: JsonNull else null,
            xpAwarded = session.xpAwarded,
            strengthScore = session.strengthScore,
            title = session.title,
            note = session.note,
            audience = session.audience.wire,
            editedAt = session.editedAtMs?.let { Instant.ofEpochMilli(it).toString() },
            feedCard = cards?.let { map -> map[session.id]?.let { FeedCardJson.element(it) } ?: JsonNull },
        )

        internal fun detailRows(userId: String, cloudId: String, sets: List<SessionSet>): List<SessionSetDetailDto> {
            val indexes = wireSetIndexes(sets)
            return sets.mapIndexedNotNull { index, set ->
                if (set.kind == SetKind.WORKING && set.rpe == null && set.supersetGroup == null) null
                else SessionSetDetailDto(userId, cloudId, set.exerciseName, indexes[index], set.kind.wire, set.rpe, set.supersetGroup)
            }
        }


        /**
         * Content fingerprint of one completed session — every field the push
         * uploads, sets included. Equality with the stored watermark means
         * "the cloud already holds exactly this", so the session is skipped.
         */
        internal fun pushFingerprint(session: WorkoutSession, sets: List<SessionSet>, card: FeedCard? = null, schemaVersion: Int? = null): Int {
            val fields = arrayOf<Any?>(
                session.label,
                session.title,
                session.note,
                session.completedAtMs,
                session.xpAwarded,
                session.strengthScore,
                sets.map { set ->
                    // Every field the push uploads must be here, or an edit that only
                    // changes a hold's seconds matches the watermark and never syncs.
                    buildList<Any?> {
                        addAll(listOf(
                            set.exerciseName, set.setIndex, set.reps, set.weightKg, set.modifiers, set.done,
                            set.durationSec, set.distanceM, set.grade, set.exercisePosition,
                        ))
                        if (set.kind != SetKind.WORKING) add(set.kind.wire)
                        set.rpe?.let { add(it) }
                        set.supersetGroup?.let { add(it) }
                    }
                },
            )
            // The audience joins the hash only when it is not the default:
            // appending it unconditionally would change every stored
            // fingerprint and re-upload the whole history once after the
            // update. The wire string, never the enum — Enum.hashCode is an
            // identity hash and would differ on every process start.
            // The amended stamp follows the same rule: it joins only once set,
            // so never-amended history keeps the fingerprint it was pushed at.
            val extra = buildList<Any> {
                if (schemaVersion != null && schemaVersion >= 38) {
                    add("activity-metrics-38")
                    session.durationOverrideSec?.let { add(it) }
                }
                if (session.audience != SessionAudience.PROFILE) add(session.audience.wire)
                session.editedAtMs?.let { add(it) }
                // The card joins only from schema 32, so a fingerprint taken below it is unchanged. It is the
                // serialised text, never an object hash: that would differ on every process start.
                card?.let { add(FeedCardJson.write(it)) }
            }
            // The sentinel is reserved for tombstones; a real fingerprint must not equal it.
            return Objects.hash(*fields, *extra.toTypedArray()).let {
                if (it == SyncStateEntity.TOMBSTONE) it + 1 else it
            }
        }

        /**
         * The set_index each of [sets] (one trial's) is pushed under, in the same order. The cloud keys a set on
         * (trial, movement name, set_index), and a rite that names one movement twice has two blocks whose sets
         * both count from 0: pushed as they are, one upsert would carry two rows with one key, which Postgres
         * refuses for the whole batch. A movement's later block is therefore shifted past the sets before it. A
         * trial with no repeated movement is untouched (the shift is 0), so nothing already pushed is renumbered.
         */
        internal fun wireSetIndexes(sets: List<SessionSet>): List<Int> {
            val wire = IntArray(sets.size)
            sets.indices.groupBy { sets[it].exerciseName }.values.forEach { movement ->
                var next = 0
                movement.groupBy { sets[it].blockKey }.entries.sortedBy { it.key.position }.forEach { (_, block) ->
                    val shift = (next - block.minOf { sets[it].setIndex }).coerceAtLeast(0)
                    block.forEach { wire[it] = sets[it].setIndex + shift }
                    next = block.maxOf { wire[it] } + 1
                }
            }
            return wire.toList()
        }

        /**
         * Cloud set rows of the amended trials that the device no longer has.
         * [current] maps each trial's cloud id to the sets just pushed for it;
         * a row is stale when its (movement, index) is not among them. Rows of
         * a trial missing from [current] are never touched.
         */
        internal fun staleSetRowIds(
            current: Map<String, List<SessionSet>>,
            onCloud: List<SessionSetKeyDto>,
        ): List<String> {
            val keep = current.mapValues { (_, sets) -> sets.map { it.exerciseName }.zip(wireSetIndexes(sets)).toSet() }
            return onCloud
                .filter { row -> keep[row.sessionId]?.contains(row.exerciseName to row.setIndex) == false }
                .map { it.id }
        }
    }
}


/**
 * In-memory TTL cache with single-flight for the social reads. Deliberately
 * process-local and tiny: it exists to stop the UI spamming PostgREST on
 * every recomposition/screen entry, not to be a source of truth.
 *
 * Per-key slots hold either a timed [Entry] or an in-flight
 * [CompletableDeferred]; concurrent identical non-forced calls await the
 * deferred, so a paging trigger and a re-entry share ONE request instead of
 * issuing N. A forced (pull-to-refresh) caller never joins — see [getOrFetch].
 */
internal class CloudReadCache {
    companion object {
        const val KEY_LEADERBOARD = "leaderboard"
        const val KEY_WORKOUT_XP_LEADERBOARD = "workout_xp_leaderboard"
        const val KEY_SHADOW_BOARD = "shadow_board"
        const val KEY_FRIENDS = "friends"
        const val KEY_CIRCLE = "circle"
        const val KEY_FEED_FIRST_PAGE = "feed:first"
        const val KEY_LIKERS = "likers"
        const val KEY_COMMENTS = "comments"
        const val KEY_INBOX = "inbox"
        const val KEY_BLOCKED = "blocked"
        const val KEY_MUTED = "muted"
        const val KEY_LIFT_BOARD = "lift_board"
        const val KEY_WORKOUT = "workout"
    }

    private class Entry(val value: Any?, val expiresAtMs: Long)

    private val lock = Mutex()
    // Any = Entry (settled) or CompletableDeferred<Any?> (in flight).
    private val slots = HashMap<String, Any>()
    // RLS answers and optimistic reactions belong to both identity and client.
    private var ownerUserId: String? = null
    private var ownerBackend: Any? = null

    /** Preview only: expiration still makes getOrFetch perform its ordinary refresh. */
    @Suppress("UNCHECKED_CAST")
    suspend fun <T> peek(key: String, userId: String?, backend: Any): T? = lock.withLock {
        if (ownerUserId != userId || ownerBackend !== backend) return@withLock null
        (slots[key] as? Entry)?.value as T?
    }

    suspend fun <T> getOrFetch(
        key: String,
        ttlMs: Long,
        force: Boolean,
        userId: String?,
        backend: Any,
        fetch: suspend () -> T,
    ): T {
        var joined: CompletableDeferred<Any?>? = null
        val mine: CompletableDeferred<Any?> = lock.withLock {
            if (ownerUserId != userId || ownerBackend !== backend) {
                // Account or backend changed: wipe everything.
                // The reaction overlay is user-scoped optimism too — a
                // switched account must not inherit the previous one's taps.
                reactionOverlay.clear()
                slots.clear()
                ownerUserId = userId
                ownerBackend = backend
            }
            val existing = slots[key]
            when {
                existing is Entry && !force && existing.expiresAtMs > System.currentTimeMillis() -> {
                    @Suppress("UNCHECKED_CAST")
                    return existing.value as T
                }
                // A forced caller NEVER joins an in-flight request: that
                // request may predate the refresh, and joining would hand the
                // refresher exactly the pre-refresh result it came to replace
                // (the pull-to-refresh defect). Install a fresh slot; the old
                // deferred keeps serving its own waiters, and its settlement
                // no-ops below because the slot is no longer "ours".
                force -> CompletableDeferred<Any?>().also { slots[key] = it }
                // Non-forced single-flight: someone else's request is in the
                // air, so await it instead of issuing a duplicate.
                existing is CompletableDeferred<*> -> {
                    @Suppress("UNCHECKED_CAST")
                    joined = existing as CompletableDeferred<Any?>
                    existing
                }
                else -> CompletableDeferred<Any?>().also { slots[key] = it }
            }
        }
        if (joined != null) {
            @Suppress("UNCHECKED_CAST")
            return joined.await() as T
        }
        return try {
            val value = fetch()
            lock.withLock {
                // Only settle if the slot is still ours (an account switch
                // may have cleared it while the request was in the air).
                if (slots[key] === mine) {
                    slots[key] = Entry(value, System.currentTimeMillis() + ttlMs)
                }
            }
            mine.complete(value)
            value
        } catch (error: Throwable) {
            mine.completeExceptionally(error)
            withContext(NonCancellable) {
                lock.withLock { if (slots[key] === mine) slots.remove(key) }
            }
            throw error
        }
    }

    suspend fun invalidate(key: String) {
        lock.withLock { slots.remove(key) }
    }

    /** Drops every slot whose key starts with [prefix] (e.g. all comment threads). */
    suspend fun invalidatePrefix(prefix: String) {
        lock.withLock { slots.keys.removeAll { it.startsWith(prefix) } }
    }

    // sessionId -> the caller's reaction as last set on this device (null =
    // removed): the optimistic state for feed entries the cache does not
    // hold — older paged pages are never cached, so the overlay is the only
    // way their taps show immediately. It stores the TARGET, not a count
    // delta, and the counts are re-derived from each page's server values at
    // hand-out, so repeated taps can never drift the total.
    private val reactionOverlay = HashMap<String, Reaction?>()

    suspend fun recordReaction(sessionId: String, reaction: Reaction?) {
        lock.withLock { reactionOverlay[sessionId] = reaction }
    }

    private fun reflects(entry: FeedEntry, target: Reaction?): Boolean =
        entry.myReaction == target && entry.likedByMe == (target != null)

    /** Drop overlay entries a fresh page already reflects: the server caught up. */
    suspend fun reconcileReactions(entries: List<FeedEntry>) {
        lock.withLock {
            entries.forEach { entry ->
                if (!reactionOverlay.containsKey(entry.sessionId)) return@forEach
                if (reflects(entry, reactionOverlay[entry.sessionId])) reactionOverlay.remove(entry.sessionId)
            }
        }
    }

    /** Apply the overlay at hand-out so paged entries mirror the taps too. */
    suspend fun applyReactions(entries: List<FeedEntry>): List<FeedEntry> {
        lock.withLock {
            if (reactionOverlay.isEmpty()) return entries
            return entries.map { entry ->
                if (!reactionOverlay.containsKey(entry.sessionId)) return@map entry
                val target = reactionOverlay[entry.sessionId]
                if (reflects(entry, target)) return@map entry
                // Take the server's own reaction out, put the target in.
                // likedByMe with an unknown myReaction (a kind this build does
                // not know) still counts toward the total it is removed from.
                val reactions = entry.reactions.toMutableMap()
                entry.myReaction?.let { old ->
                    val left = (reactions[old] ?: 0) - 1
                    if (left > 0) reactions[old] = left else reactions.remove(old)
                }
                target?.let { reactions[it] = (reactions[it] ?: 0) + 1 }
                val total = entry.likeCount - (if (entry.likedByMe) 1 else 0) + (if (target != null) 1 else 0)
                entry.copy(
                    likedByMe = target != null,
                    myReaction = target,
                    reactions = reactions,
                    likeCount = total.coerceAtLeast(0),
                )
            }
        }
    }
}

