package com.falcon.tripingly.core.data.push

import com.falcon.tripingly.core.common.result.AppResult
import com.falcon.tripingly.core.model.notification.SpotNotice
import com.falcon.tripingly.core.model.notification.TrustStarNotice
import com.falcon.tripingly.core.network.ApiConfig
import com.falcon.tripingly.core.network.auth.InMemoryTokenStore
import com.falcon.tripingly.core.network.auth.SessionEvents
import com.falcon.tripingly.core.network.createHttpClient
import com.falcon.tripingly.core.network.createKtorfit
import com.falcon.tripingly.core.network.push.NotificationEntryDto
import com.falcon.tripingly.core.network.push.createPushApi
import com.falcon.tripingly.core.network.realtime.FakeRealtimeClient
import com.falcon.tripingly.core.network.realtime.RealtimeEvent
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.request.HttpRequestData
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

class NotificationCenterRepositoryTest {

    private val config = ApiConfig(baseUrl = "https://api.test/v1", environment = "test", client = "android/1.0")
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val sent = MutableStateFlow<List<HttpRequestData>>(emptyList())
    private val realtime = FakeRealtimeClient()
    private var unseenCount = 2

    @AfterTest
    fun cancel() = scope.cancel()

    private fun repository(item: String = LIKES_ITEM): DefaultNotificationCenterRepository {
        val engine = MockEngine { request ->
            sent.update { it + request }
            if (request.method == HttpMethod.Post || request.method == HttpMethod.Delete) {
                respond("", HttpStatusCode.NoContent)
            } else {
                respond(
                    """{"items":[$item],"nextCursor":"c1","unreadCount":1,"unseenCount":$unseenCount}""",
                    HttpStatusCode.OK,
                    headersOf("Content-Type", "application/json"),
                )
            }
        }
        val api = createKtorfit(createHttpClient(engine, config, InMemoryTokenStore(), SessionEvents(), languageTag = { "en" }), config).createPushApi()
        return DefaultNotificationCenterRepository(api, realtime, scope)
    }

    @Test
    fun readsPagesWhateverTheirKind() = runTest {
        val page = repository().entries(cursor = null)

        assertIs<AppResult.Success<*>>(page)
        val entry = (page as AppResult.Success).data.items.single()
        assertEquals("anna", entry.actor?.username)
        assertEquals(listOf("anna", "jonas"), entry.actors.map { it.username })
        assertEquals("Anna and 2 others liked your photo", entry.title)
        assertEquals(Instant.parse("2026-11-07T10:00:00Z"), entry.at)
        assertEquals(SpotNotice("p1", coverThumbUrl = "https://r2/p1/thumb"), entry.spot)
        assertEquals("c1", page.data.nextCursor)
        assertEquals("/v1/notifications", sent.value.single().url.encodedPath)
    }

    @Test
    fun aTrustStarNotice_carriesWhatHappenedToMyStar() = runTest {
        val page = repository(
            """{"id":"n2","type":"trust_star","actor":{"id":"me","username":"me","displayName":"Me","trusted":true},"actors":[],"trip":null,"markerId":null,"spot":null,"trustStar":"earned","aboutComments":false,"newsKind":"other","count":1,"title":"You earned the trusted star","body":"Congrats!","deepLink":"tripinly://users/me","read":false,"createdAt":"2026-12-13T10:00:00.000Z","updatedAt":"2026-12-13T10:00:00.000Z"}""",
        ).entries(cursor = null)

        assertEquals(TrustStarNotice.EARNED, (page as AppResult.Success).data.items.single().trustStar)
        // Any other row has none.
        assertEquals(null, (repository().entries(cursor = null) as AppResult.Success).data.items.single().trustStar)
    }

    @Test
    fun theIndicatorFollowsTheServerArrivalsAndOpens() = runTest {
        val center = repository()
        center.start()
        realTime { center.hasUnseen.first { it } }

        center.markSeen()
        assertEquals(false, center.hasUnseen.value)
        realTime { sent.first { requests -> requests.any { it.url.encodedPath == "/v1/notifications/seen" } } }

        realtime.send(
            RealtimeEvent.NotificationCreated(
                tripId = null,
                markerId = null,
                entry = NotificationEntryDto(id = "n2", title = "t", body = "b", deepLink = "tripinly://notifications", createdAt = "2026-11-07T10:01:00Z"),
            ),
        )
        realTime { center.hasUnseen.first { it } }

        // After a reconnect the server decides again.
        unseenCount = 0
        realtime.connect()
        realTime { center.hasUnseen.first { !it } }
    }

    @Test
    fun readOrRemovedElsewhereReachesTheCenterAndTheIndicator() = runTest {
        val center = repository()
        center.start()
        realTime { center.hasUnseen.first { it } }

        // Undispatched: it listens before the event is sent.
        val change = scope.async(start = CoroutineStart.UNDISPATCHED) { center.changes.first() }
        realtime.send(RealtimeEvent.NotificationsChanged(RealtimeEvent.NotificationsChanged.Change.Read, ids = listOf("n1"), tripIds = listOf("t1"), unseenCount = 0))
        assertEquals(CenterChange.Read(setOf("n1")), realTime { change.await() })
        realTime { center.hasUnseen.first { !it } }
    }

    @Test
    fun removingAndClearingAskTheServer() = runTest {
        val center = repository()
        assertIs<AppResult.Success<*>>(center.remove("n1"))
        assertIs<AppResult.Success<*>>(center.clear())
        assertEquals(
            listOf("/v1/notifications/n1", "/v1/notifications"),
            sent.value.filter { it.method == HttpMethod.Delete }.map { it.url.encodedPath },
        )
    }
}

/** A kind this app doesn't know reads like any other. */
private const val LIKES_ITEM =
    """{"id":"n1","type":"some_new_kind","actor":{"id":"u1","username":"anna","displayName":"Anna"},"actors":[{"id":"u1","username":"anna","displayName":"Anna"},{"id":"u2","username":"jonas","displayName":"Jonas"}],"trip":null,"markerId":null,"spot":{"placeId":"p1","coverThumbUrl":"https://r2/p1/thumb"},"aboutComments":false,"newsKind":"other","count":3,"title":"Anna and 2 others liked your photo","body":"Albertina","deepLink":"tripinly://notifications","read":false,"createdAt":"2026-11-07T10:00:00.000Z","updatedAt":"2026-11-07T10:00:00.000Z"}"""

private suspend fun <T> realTime(block: suspend () -> T): T =
    withContext(Dispatchers.Default) { withTimeout(10.seconds) { block() } }
