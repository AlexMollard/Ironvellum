package com.ironvellum.app.ui.social

import androidx.lifecycle.ViewModelStore
import com.ironvellum.app.data.cloud.CloudReadCache
import com.ironvellum.app.data.cloud.FeedEntry
import com.ironvellum.app.data.cloud.FriendRow
import com.ironvellum.app.data.cloud.Reaction
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withContext
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class FeedViewModelTest {
    private val models = ViewModelStore()
    private class Gateway : FeedGateway {
        override val owners = MutableStateFlow(SocialOwner("a", "one"))
        override fun owner() = owners.value
        var read: suspend (Int, Long?, Boolean) -> Result<List<FeedEntry>> = { _, _, _ -> Result.success(emptyList()) }
        var cachedRead: suspend () -> List<FeedEntry>? = { null }
        override suspend fun cachedFeed() = cachedRead()
        var friendRead: suspend (Boolean) -> Result<List<FriendRow>> = { Result.success(emptyList()) }
        var reaction: suspend (String, Reaction?) -> Result<Unit> = { _, _ -> Result.success(Unit) }
        var ally: suspend (String) -> Result<Unit> = { Result.success(Unit) }
        override suspend fun feed(limit: Int, beforeMs: Long?, force: Boolean) = read(limit, beforeMs, force)
        override suspend fun friends(force: Boolean) = friendRead(force)
        override suspend fun react(sessionId: String, reaction: Reaction?) = this.reaction(sessionId, reaction)
        override suspend fun requestFriendById(userId: String) = ally(userId)
    }
    @Before fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())
    @After fun tearDown() { models.clear(); Dispatchers.resetMain() }
    private fun model(gateway: Gateway, pageSize: Int = 50) =
        FeedViewModel(gateway, MutableStateFlow(null), pageSize).also { models.put("feed", it) }

    @Test fun defaultPageShowsTenWorkoutsBeforeRequestingOlderOnes() {
        val calls = mutableListOf<Pair<Int, Long?>>()
        val gateway = Gateway().apply {
            read = { limit, before, _ ->
                calls += limit to before
                Result.success(if (before == null) (20 downTo 11).map(::entry) else (10 downTo 1).map(::entry))
            }
        }
        val vm = FeedViewModel(gateway, MutableStateFlow(null)).also { models.put("feed", it) }
        assertEquals(listOf(10 to null), calls)
        assertEquals((20 downTo 11).map(Int::toString), vm.ui.value.entries.map { it.sessionId })
        assertFalse(vm.ui.value.exhausted)
        vm.loadMore()
        assertEquals(listOf(10 to null, 10 to 11L), calls)
        assertEquals((20 downTo 1).map(Int::toString), vm.ui.value.entries.map { it.sessionId })
    }

    @Test fun cachedPageShowsDuringRefreshAndSurvivesARefreshFailure() = runTest {
        val pending = CompletableDeferred<Result<List<FeedEntry>>>()
        val cached = listOf(entry(2), entry(1))
        val gateway = Gateway().apply {
            cachedRead = { cached }
            read = { _, _, _ -> pending.await() }
        }
        val vm = model(gateway, 2)
        assertEquals(cached, vm.ui.value.entries)
        assertTrue(vm.ui.value.loading)
        pending.complete(Result.failure(IllegalStateException("offline")))
        runCurrent()
        assertEquals(cached, vm.ui.value.entries)
        assertFalse(vm.ui.value.loading)
        assertNotNull(vm.ui.value.error)
        gateway.read = { _, before, _ ->
            Result.success(if (before == null) listOf(entry(4), entry(3)) else listOf(entry(2), entry(1)))
        }
        vm.load(true)
        assertEquals(listOf("4", "3"), vm.ui.value.entries.map { it.sessionId })
        vm.loadMore()
        assertEquals(listOf("4", "3", "2", "1"), vm.ui.value.entries.map { it.sessionId })
        assertNull(vm.ui.value.error)
    }

    @Test fun delayedCachedPageCannotLeakAcrossAnOwnerChange() = runTest {
        val cached = CompletableDeferred<List<FeedEntry>?>()
        val gateway = Gateway().apply {
            cachedRead = {
                if (owner().userId == "a") withContext(NonCancellable) { cached.await() } else null
            }
            read = { _, _, _ -> Result.success(listOf(entry(9))) }
        }
        val vm = model(gateway)
        gateway.owners.value = SocialOwner("b", "one")
        assertEquals(listOf("9"), vm.ui.value.entries.map { it.sessionId })
        cached.complete(listOf(entry(1)))
        runCurrent()
        assertEquals("b", vm.ui.value.myUserId)
        assertEquals(listOf("9"), vm.ui.value.entries.map { it.sessionId })
    }

    @Test fun forceRefreshReplacesCachedContentWhileOlderReadIsPending() = runTest {
        val gateway = Gateway()
        val cache = CloudReadCache()
        val backend = Any()
        val old = CompletableDeferred<Unit>()
        var rows = listOf(entry(1))
        var blockNextFetch = false
        gateway.read = { _, _, force ->
            runCatching {
                cache.getOrFetch(CloudReadCache.KEY_FEED_FIRST_PAGE, 20_000, force, "a", backend) {
                    val snapshot = rows
                    if (blockNextFetch) {
                        blockNextFetch = false
                        withContext(NonCancellable) { old.await() }
                    }
                    snapshot
                }
            }
        }
        val vm = model(gateway)
        rows = listOf(entry(2))
        vm.load()
        assertEquals(listOf("1"), vm.ui.value.entries.map { it.sessionId })
        cache.invalidate(CloudReadCache.KEY_FEED_FIRST_PAGE)
        blockNextFetch = true
        vm.load()
        rows = listOf(entry(3))
        vm.load(force = true)
        assertEquals(listOf("3"), vm.ui.value.entries.map { it.sessionId })
        old.complete(Unit)
        runCurrent()
        assertEquals(listOf("3"), vm.ui.value.entries.map { it.sessionId })
    }

    @Test fun ownerChangeDiscardsLateReadAndActionFailuresAndFailedNewRoster() = runTest {
        val gateway = Gateway()
        val oldRead = CompletableDeferred<Result<List<FeedEntry>>>()
        val oldReaction = CompletableDeferred<Result<Unit>>()
        val oldAlly = CompletableDeferred<Result<Unit>>()
        gateway.read = { _, _, _ -> Result.success(listOf(entry(1))) }
        gateway.friendRead = { Result.success(listOf(FriendRow("friend", "Friend", true, false))) }
        val vm = model(gateway)
        gateway.reaction = { _, _ -> withContext(NonCancellable) { oldReaction.await() } }
        gateway.ally = { withContext(NonCancellable) { oldAlly.await() } }
        vm.react(entry(1), Reaction.SALUTE)
        vm.addAlly("ally")
        gateway.read = { _, _, _ -> if (gateway.owner().userId == "a") withContext(NonCancellable) { oldRead.await() } else Result.failure(IllegalStateException()) }
        vm.load()
        gateway.friendRead = { Result.failure(IllegalStateException()) }
        gateway.owners.value = SocialOwner("b", "one")
        assertTrue(vm.ui.value.entries.isEmpty())
        assertTrue(vm.ui.value.friends.isEmpty())
        assertNotNull(vm.ui.value.error)
        oldRead.complete(Result.success(listOf(entry(9))))
        oldReaction.complete(Result.failure(IllegalStateException()))
        oldAlly.complete(Result.failure(IllegalStateException()))
        runCurrent()
        assertTrue(vm.ui.value.entries.isEmpty())
        assertTrue(vm.ui.value.requestedAlly.isEmpty())
        assertTrue(vm.ui.value.reactionErrors.isEmpty())
        assertNull(vm.ui.value.allyError)
        assertEquals("b", vm.ui.value.myUserId)
    }

    @Test fun sameUserNewBackendResetsStateEvenWhenReadFails() {
        val gateway = Gateway()
        gateway.read = { _, _, _ -> Result.success(listOf(entry(1))) }
        gateway.friendRead = { Result.success(listOf(FriendRow("friend", "Friend", true, false))) }
        val vm = model(gateway)
        gateway.read = { _, _, _ -> Result.failure(IllegalStateException()) }
        gateway.owners.value = SocialOwner("a", "two")
        assertTrue(vm.ui.value.entries.isEmpty())
        assertTrue(vm.ui.value.friends.isEmpty())
        assertNotNull(vm.ui.value.error)
    }

    @Test fun refreshKeepsReactionChangedWhileReadWasPending() = runTest {
        val gateway = Gateway()
        val pending = CompletableDeferred<Result<List<FeedEntry>>>()
        var first = true
        gateway.read = { _, _, _ ->
            if (first) { first = false; Result.success(listOf(entry(1))) }
            else withContext(NonCancellable) { pending.await() }
        }
        val vm = model(gateway)
        vm.load(true)
        val reaction = Reaction.SALUTE
        vm.react(entry(1), reaction)
        pending.complete(Result.success(listOf(entry(1))))
        runCurrent()
        assertEquals(reaction, vm.ui.value.entries.single().myReaction)
        assertEquals(1, vm.ui.value.entries.single().likeCount)
    }

    @Test fun refreshInvalidatesPendingPageAndUsesFreshCursor() = runTest {
        val gateway = Gateway()
        val pending = CompletableDeferred<Result<List<FeedEntry>>>()
        var initial = true
        gateway.read = { _, before, _ ->
            when {
                before == null && initial -> { initial = false; Result.success((100 downTo 51).map(::entry)) }
                before == 51L -> withContext(NonCancellable) { pending.await() }
                before == null -> Result.success((110 downTo 61).map(::entry))
                before == 61L -> Result.success((60 downTo 11).map(::entry))
                else -> Result.failure(IllegalStateException("wrong cursor $before"))
            }
        }
        val vm = model(gateway)
        vm.loadMore()
        vm.load(force = true)
        vm.loadMore()
        pending.complete(Result.success((50 downTo 1).map(::entry)))
        runCurrent()
        assertEquals((110 downTo 11).map(Int::toString), vm.ui.value.entries.map { it.sessionId })
        assertFalse(vm.ui.value.loadingMore)
        assertFalse(vm.ui.value.exhausted)
        assertNull(vm.ui.value.pagingError)
    }

    @Test fun pagingPreservesAnInFlightReactionAfterRefreshMovesItsPost() = runTest {
        val gateway = Gateway()
        val pending = CompletableDeferred<Result<Unit>>()
        var first = true
        gateway.read = { _, before, _ ->
            Result.success(when {
                before != null -> (60 downTo 11).map(::entry)
                first -> { first = false; (100 downTo 51).map(::entry) }
                else -> (110 downTo 61).map(::entry)
            })
        }
        gateway.reaction = { _, _ -> withContext(NonCancellable) { pending.await() } }
        val vm = model(gateway)
        vm.react(entry(51), Reaction.SALUTE)
        vm.load(force = true)
        vm.loadMore()
        assertEquals(Reaction.SALUTE, vm.ui.value.entries.single { it.sessionId == "51" }.myReaction)
        assertEquals(1, vm.ui.value.entries.single { it.sessionId == "51" }.likeCount)
        pending.complete(Result.success(Unit))
        runCurrent()
    }

    @Test fun failedRefreshPreservesContentAndPageCancellationAllowsRetry() {
        val gateway = Gateway()
        var mode = 0
        gateway.read = { _, before, _ ->
            when {
                before == null && mode == 0 -> Result.success(listOf(entry(2), entry(1)))
                before == null -> Result.failure(IllegalStateException())
                mode == 1 -> Result.failure(CancellationException())
                else -> Result.success(emptyList())
            }
        }
        val vm = model(gateway, 2)
        mode = 1
        vm.load(true)
        assertEquals(listOf("2", "1"), vm.ui.value.entries.map { it.sessionId })
        assertNotNull(vm.ui.value.error)
        vm.loadMore()
        assertFalse(vm.ui.value.loadingMore)
        assertNotNull(vm.ui.value.pagingError)
        mode = 2
        vm.loadMore()
        assertTrue(vm.ui.value.exhausted)
        assertNull(vm.ui.value.pagingError)
    }

    @Test fun unknownOwnReactionKeepsTotalOnSwitchAndFailureRestoresIt() {
        val original = entry(1).copy(likeCount = 3, likedByMe = true, reactions = mapOf(Reaction.FLAME to 1))
        val gateway = Gateway().apply {
            read = { _, _, _ -> Result.success(listOf(original)) }
            reaction = { _, _ -> Result.failure(IllegalStateException("offline")) }
        }
        val vm = model(gateway)
        vm.react(original, Reaction.IRON)
        assertEquals(original, vm.ui.value.entries.single())

        gateway.reaction = { _, _ -> Result.success(Unit) }
        vm.react(original, Reaction.IRON)
        val updated = vm.ui.value.entries.single()
        assertEquals(3, updated.likeCount)
        assertEquals(mapOf(Reaction.FLAME to 1, Reaction.IRON to 1), updated.reactions)
    }

    @Test fun failedOrCancelledReactionRestoresLatestDelayedRefreshIncludingUnknownKinds() = runTest {
        for (cancelled in listOf(false, true)) {
            val original = entry(1).copy(likeCount = 3, likedByMe = true, reactions = mapOf(Reaction.FLAME to 1))
            val refreshed = original.copy(likeCount = 6, reactions = mapOf(Reaction.FLAME to 2))
            val pendingRead = CompletableDeferred<Result<List<FeedEntry>>>()
            val pendingWrite = CompletableDeferred<Result<Unit>>()
            var first = true
            val gateway = Gateway().apply {
                read = { _, _, _ ->
                    if (first) { first = false; Result.success(listOf(original)) }
                    else pendingRead.await()
                }
                reaction = { _, _ -> pendingWrite.await() }
            }
            val vm = model(gateway)
            vm.react(original, Reaction.IRON)
            vm.load(force = true)
            pendingRead.complete(Result.success(listOf(refreshed)))
            runCurrent()
            assertEquals(6, vm.ui.value.entries.single().likeCount)
            assertEquals(mapOf(Reaction.FLAME to 2, Reaction.IRON to 1), vm.ui.value.entries.single().reactions)
            pendingWrite.complete(Result.failure(if (cancelled) CancellationException("cancelled") else IllegalStateException("offline")))
            runCurrent()
            assertEquals(refreshed, vm.ui.value.entries.single())
            assertTrue(vm.ui.value.reactionErrors.containsKey(original.sessionId))
        }
    }

    @Test fun failedReactionRestoresLatestPagedRowAfterRefreshMovesPost() = runTest {
        val original = entry(51).copy(likeCount = 2, reactions = mapOf(Reaction.FLAME to 1))
        val refreshed = original.copy(likeCount = 5, reactions = mapOf(Reaction.FLAME to 3))
        val pendingWrite = CompletableDeferred<Result<Unit>>()
        var first = true
        val gateway = Gateway().apply {
            read = { _, before, _ ->
                Result.success(when {
                    before != null -> (60 downTo 11).map { if (it == 51) refreshed else entry(it) }
                    first -> { first = false; (100 downTo 51).map { if (it == 51) original else entry(it) } }
                    else -> (110 downTo 61).map(::entry)
                })
            }
            reaction = { _, _ -> pendingWrite.await() }
        }
        val vm = model(gateway)
        vm.react(original, Reaction.IRON)
        vm.load(force = true)
        vm.loadMore()
        assertEquals(6, vm.ui.value.entries.single { it.sessionId == "51" }.likeCount)
        pendingWrite.complete(Result.failure(IllegalStateException("offline")))
        runCurrent()
        assertEquals(refreshed, vm.ui.value.entries.single { it.sessionId == "51" })
    }

    @Test fun serverKgBestSetUsesSelectedFormattingAndAReachableExerciseContext() {
        val calls = mutableListOf<Pair<Double, String?>>()
        val formatted = formatFeedBestSet("8 x 100.0 kg", feedBestSetExercise("Bench Press")) { kg, exercise ->
            calls += kg to exercise
            "220.5 lb"
        }
        assertEquals("8 × 220.5 lb", formatted)
        assertEquals(listOf(100.0 to "Bench Press"), calls)
        assertEquals("8 × BW", formatFeedBestSet("8 x BW", "Bench Press") { _, _ -> error("BW is not a load") })
        assertNull(feedBestSetExercise("Bench Press · Squat"))
        assertEquals("server's own text", formatFeedBestSet("server's own text", null) { _, _ -> error("not a load") })
    }

    companion object {
        private fun entry(id: Int) = FeedEntry(
            sessionId = id.toString(), userId = "lifter", displayName = "Lifter", level = 1,
            title = "", note = "", label = "", completedAtMs = id.toLong(), xpAwarded = 0,
            strengthScore = 0, setsDone = 0, repsDone = 0, heldSeconds = 0, currentTitleId = null,
            likeCount = 0, likedByMe = false, topMovements = null, bestSet = null, distanceM = null,
            hardestGrade = null, movementCount = 0, durationSec = null,
        )
    }

}
