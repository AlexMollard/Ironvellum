package com.ironvellum.app.data.cloud

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.ironvellum.app.IronvellumApp
import com.ironvellum.app.R
import com.ironvellum.app.data.AppearanceStore
import com.ironvellum.app.data.MessageException
import com.ironvellum.app.domain.UiText
import io.github.jan.supabase.auth.Auth
import io.github.jan.supabase.auth.MemorySessionManager
import io.github.jan.supabase.createSupabaseClient
import io.github.jan.supabase.postgrest.Postgrest
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpHeaders
import io.ktor.http.Url
import io.ktor.http.headersOf
import java.time.Instant
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class CloudReadOrderTest {
    @Test fun feedPagesRequestTheOrderSupportedByTheCompletedAtIndex() = withCloud { sync, requests ->
        val before = Instant.parse("2026-11-20T12:00:00Z").toEpochMilli()

        sync.feed().getOrThrow()
        sync.feed(beforeMs = before).getOrThrow()

        assertEquals(listOf("/rest/v1/public_feed", "/rest/v1/public_feed"), requests.map { it.encodedPath })
        assertEquals(listOf("10", "10"), requests.map { it.parameters["limit"] })
        assertEquals(listOf(null, "lt.2026-11-20T12:00:00Z"), requests.map { it.parameters["completed_at"] })
        assertEquals(listOf("completed_at.desc.nullsfirst", "completed_at.desc.nullsfirst"), requests.map { it.parameters["order"] })
    }

    @Test fun lifterWorkoutsCanReadTheNewestRowsFromTheOwnersIndex() = withCloud { sync, requests ->
        sync.friendSessions("ally").getOrThrow()

        val request = requests.single()
        assertEquals("/rest/v1/sessions", request.encodedPath)
        assertEquals("eq.ally", request.parameters["user_id"])
        assertEquals("gt.1970-01-02T00:00:00Z", request.parameters["completed_at"])
        assertEquals("20", request.parameters["limit"])
        assertEquals("completed_at.desc.nullsfirst", request.parameters["order"])
    }

    @Test fun musterBoardReadsTheIndexedProfileProjection() = withCloud(
        response = """[{"id":"10000000-0000-0000-0000-000000000001","display_name":"Ranked Lifter",
            "current_title_id":"title","level":4,"shadow_essence":275,"shadow_count":5,
            "shadow_rate":1.25,"current_crest_id":"crest"}]""",
    ) { sync, requests ->
        val row = sync.shadowBoard().getOrThrow().single()

        val request = requests.single()
        assertEquals("/rest/v1/profiles", request.encodedPath)
        assertEquals(
            "id,display_name,current_title_id,level,shadow_essence,shadow_count,shadow_rate,current_crest_id",
            request.parameters["select"],
        )
        assertEquals("100", request.parameters["limit"])
        assertEquals("shadow_essence.desc.nullsfirst", request.parameters["order"])
        assertEquals(
            ShadowBoardRow("10000000-0000-0000-0000-000000000001", "Ranked Lifter", "title", 4, 275, 5, 1.25, "crest"),
            row,
        )
    }

    @Test fun lifetimeLeaderboardRequestsTheOrderSupportedByTheXpIndex() = withCloud { sync, requests ->
        sync.leaderboard().getOrThrow()

        val request = requests.single()
        assertEquals("/rest/v1/leaderboard", request.encodedPath)
        assertEquals("100", request.parameters["limit"])
        assertEquals("total_xp.desc.nullsfirst", request.parameters["order"])
    }

    @Test fun keeperWritesRefuseTheSignedOutLifterBeforeTouchingTheBackend() = withCloud { sync, requests ->
        val refused = sync.renameCircle("North Gate")

        assertTrue(refused.isFailure)
        assertEquals(
            UiText.res(R.string.cloud_account_signed_out),
            (refused.exceptionOrNull() as MessageException).text,
        )
        // The refusal is the guard's, not the backend's: nothing left this phone.
        assertTrue(requests.isEmpty())
    }

    private fun withCloud(response: String = "[]", verify: suspend (CloudSync, List<Url>) -> Unit) = runBlocking {
        val requests = mutableListOf<Url>()
        val client = createSupabaseClient("https://read-order-test.invalid", "test-key") {
            install(Auth) {
                sessionManager = MemorySessionManager()
                autoLoadFromStorage = false
                alwaysAutoRefresh = false
                enableLifecycleCallbacks = false
            }
            install(Postgrest)
            httpEngine = MockEngine { request ->
                requests.add(request.url)
                respond(response, headers = headersOf(HttpHeaders.ContentType, "application/json"))
            }
        }
        try {
            val app = InstrumentationRegistry.getInstrumentation().targetContext.applicationContext as IronvellumApp
            val account = Account("test-user", "test@example.invalid", "Test", "private")
            val sync = CloudSync(app.repository, AccountRepository(client), client, AppearanceStore(app), account)
            verify(sync, requests)
        } finally {
            client.close()
        }
    }
}
