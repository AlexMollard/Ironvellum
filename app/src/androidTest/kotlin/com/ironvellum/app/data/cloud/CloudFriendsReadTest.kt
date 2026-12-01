package com.ironvellum.app.data.cloud

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.ironvellum.app.IronvellumApp
import com.ironvellum.app.data.AppearanceStore
import io.github.jan.supabase.auth.Auth
import io.github.jan.supabase.auth.MemorySessionManager
import io.github.jan.supabase.auth.user.UserInfo
import io.github.jan.supabase.auth.user.UserSession
import io.github.jan.supabase.createSupabaseClient
import io.github.jan.supabase.postgrest.Postgrest
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import java.util.UUID
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class CloudFriendsReadTest {
    @Test fun largeRosterUsesBoundedProfileQueriesAndKeepsFriendshipOrder() = withRoster(230) { sync, roster ->
        val friends = sync.friends().getOrThrow()

        assertEquals(listOf(50, 50, 50, 50, 30), roster.profileBatches.map { it.size })
        assertEquals(roster.ids, roster.profileBatches.flatten())
        assertEquals(roster.ids, friends.map { it.userId })
        assertEquals(roster.ids.dropLast(1).map { "Lifter $it" }, friends.dropLast(1).map { it.displayName })
        assertEquals(FriendRow(roster.ids.last(), "Pending Lifter", accepted = false, incoming = true), friends.last())
    }

    @Test fun failedProfileBatchDoesNotCacheAnIncompleteRoster() = withRoster(51) { sync, roster ->
        roster.rejectLastBatch = true
        assertTrue(sync.friends().isFailure)
        roster.rejectLastBatch = false

        assertEquals(roster.ids, sync.friends().getOrThrow().map { it.userId })
        assertEquals(listOf(50, 1, 50, 1), roster.profileBatches.map { it.size })
    }

    private class Roster(size: Int) {
        val ids = (size downTo 1).map { UUID(0L, it.toLong()).toString() }
        val profileBatches = mutableListOf<List<String>>()
        var rejectLastBatch = false
        private val owner = UUID(0L, 0L).toString()
        private val pending = ids.last()
        private val json = headersOf(HttpHeaders.ContentType, "application/json")

        private val engine = MockEngine { request ->
            val body = when (request.url.encodedPath) {
                "/rest/v1/friendships" -> ids.joinToString(prefix = "[", postfix = "]") { id ->
                    if (id == pending) """{"requester_id":"$id","addressee_id":"$owner","accepted":false}"""
                    else """{"requester_id":"$owner","addressee_id":"$id","accepted":true}"""
                }
                "/rest/v1/profiles" -> {
                    val filter = checkNotNull(request.url.parameters["id"])
                    if (filter == "eq.$owner") {
                        """[{"id":"$owner","display_name":"Roster Owner","visibility":"friends"}]"""
                    } else {
                        val batch = filter.removePrefix("in.(").removeSuffix(")").split(',')
                        profileBatches.add(batch)
                        if (rejectLastBatch && batch == listOf(pending)) {
                            return@MockEngine respond("""{"code":"22000","message":"Profile batch failed"}""", HttpStatusCode.BadRequest, json)
                        }
                        batch.asReversed().filterNot { it == pending }.joinToString(prefix = "[", postfix = "]") { id ->
                            """{"id":"$id","display_name":"Lifter $id","level":2}"""
                        }
                    }
                }
                "/rest/v1/rpc/my_inbox" -> """[{"kind":"request","occurred_at":"2026-11-20T12:00:00Z","actor_id":"$pending","actor_name":"Pending Lifter"}]"""
                else -> error("Unexpected request ${request.url.encodedPath}")
            }
            respond(body, headers = json)
        }

        val client = createSupabaseClient("https://friend-test.invalid", "test-key") {
            install(Auth) {
                sessionManager = MemorySessionManager(UserSession("test-access", "test-refresh", expiresIn = 3600, tokenType = "bearer", user = UserInfo(aud = "authenticated", id = owner)))
                autoLoadFromStorage = false
                alwaysAutoRefresh = false
                enableLifecycleCallbacks = false
            }
            install(Postgrest) { maxRetries = 0 }
            httpEngine = engine
        }
    }

    private fun withRoster(size: Int, verify: suspend (CloudSync, Roster) -> Unit) = runBlocking {
        val roster = Roster(size)
        try {
            val app = InstrumentationRegistry.getInstrumentation().targetContext.applicationContext as IronvellumApp
            val accounts = AccountRepository(roster.client)
            accounts.restore().getOrThrow()
            val sync = CloudSync(app.repository, accounts, roster.client, AppearanceStore(app), checkNotNull(accounts.account.value))
            verify(sync, roster)
        } finally {
            roster.client.close()
        }
    }
}
