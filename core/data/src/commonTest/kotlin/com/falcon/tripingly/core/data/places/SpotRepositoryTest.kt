package com.falcon.tripingly.core.data.places

import com.falcon.tripingly.core.common.error.DataError
import com.falcon.tripingly.core.common.result.AppResult
import com.falcon.tripingly.core.data.trips.TripJson
import com.falcon.tripingly.core.model.Page
import com.falcon.tripingly.core.model.place.AppealTarget
import com.falcon.tripingly.core.model.place.GeoBounds
import com.falcon.tripingly.core.model.place.MapPlace
import com.falcon.tripingly.core.model.place.NewSpot
import com.falcon.tripingly.core.model.place.PlaceCategory
import com.falcon.tripingly.core.model.place.PlaceDetails
import com.falcon.tripingly.core.model.place.ProfileSpot
import com.falcon.tripingly.core.model.place.RealQuestion
import com.falcon.tripingly.core.model.place.SimilarSpot
import com.falcon.tripingly.core.model.place.SpotOutReason
import com.falcon.tripingly.core.model.place.SpotState
import com.falcon.tripingly.core.model.social.PublicTrip
import com.falcon.tripingly.core.model.trip.GeoPoint
import com.falcon.tripingly.core.model.trip.UserSummary
import com.falcon.tripingly.core.network.ApiConfig
import com.falcon.tripingly.core.network.model.MySpotDto
import com.falcon.tripingly.core.network.auth.InMemoryTokenStore
import com.falcon.tripingly.core.network.auth.SessionEvents
import com.falcon.tripingly.core.network.createHttpClient
import com.falcon.tripingly.core.network.createKtorfit
import com.falcon.tripingly.core.network.realtime.FakeRealtimeClient
import com.falcon.tripingly.core.network.realtime.RealtimeEvent
import com.falcon.tripingly.core.network.spots.createSpotsApi
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.request.HttpRequestData
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.TextContent
import io.ktor.http.headersOf
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import com.falcon.tripingly.core.network.NetworkJson
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.double
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Instant

class SpotRepositoryTest {

    private val config = ApiConfig(baseUrl = "https://api.test/v1", environment = "test", client = "android/1.0")
    private val requests = mutableListOf<HttpRequestData>()
    private val realtime = FakeRealtimeClient()
    private var appealStatus = HttpStatusCode.OK
    private var myPinsAnswer = MY_PINS_ANSWER

    private val repository = DefaultSpotRepository(
        api = createKtorfit(
            createHttpClient(
                engine = MockEngine { request ->
                    requests += request
                    val body = when {
                        request.url.encodedPath.endsWith("places/similar") -> SIMILAR_ANSWER
                        request.url.encodedPath.endsWith("places/p1/trips") -> TripJson.page("c2", TripJson.summary("t1", "Vienna"))
                        request.url.encodedPath.endsWith("users/anna/spots") -> PROFILE_SPOTS_ANSWER
                        request.url.encodedPath.endsWith("me/spots/in-view") -> myPinsAnswer
                        request.url.encodedPath.endsWith("appeals") -> if (appealStatus == HttpStatusCode.OK) APPEAL_ANSWER else ALREADY_APPEALED_ANSWER
                        request.url.encodedPath.endsWith("v1/spots") -> SPOT_ANSWER
                        request.url.encodedPath.endsWith("places/p1/vote") -> VOTED_ANSWER
                        request.url.encodedPath.endsWith("places/p1/leave") -> ""
                        else -> error("unexpected ${request.url}")
                    }
                    val status = when {
                        request.url.encodedPath.endsWith("appeals") -> appealStatus
                        request.url.encodedPath.endsWith("leave") -> HttpStatusCode.NoContent
                        else -> HttpStatusCode.OK
                    }
                    respond(body, status, headersOf(HttpHeaders.ContentType, "application/json"))
                },
                config = config,
                tokenStore = InMemoryTokenStore(),
                sessionEvents = SessionEvents(),
                languageTag = { "en" },
            ),
            config,
        ).createSpotsApi(),
        apiConfig = config,
        realtime = realtime,
        // Spot changes reach the kept spots the moment they come.
        scope = CoroutineScope(Dispatchers.Unconfined),
    )

    private fun HttpRequestData.bodyJson() = Json.parseToJsonElement((body as TextContent).text).jsonObject

    @Test
    fun `the similar check sends the trimmed name and point and says what each match is`() = runTest {
        val result = repository.similar("  Sunset bench ", GeoPoint(48.2, 16.37), excludePlaceId = null)

        val body = requests.single().bodyJson()
        assertEquals("Sunset bench", body.getValue("name").jsonPrimitive.content)
        assertEquals(48.2, body.getValue("location").jsonObject.getValue("lat").jsonPrimitive.double)
        val (mine, theirs, mapPlace) = assertIs<AppResult.Success<List<SimilarSpot>>>(result).data
        // Mine: "You already have this spot", no maker shown.
        assertTrue(mine.isMine)
        assertTrue(mine.isSpot)
        assertNull(mine.addedBy)
        assertEquals("The bench above the vineyards", mine.description)
        // Someone's spot on the map: its maker, trips and photos.
        assertFalse(theirs.isMine)
        assertEquals(UserSummary("u2", "anna", "Anna"), theirs.addedBy)
        assertEquals(3, theirs.tripCount)
        assertEquals(listOf("https://r2/a/thumb", "https://r2/b/thumb"), theirs.photoThumbUrls)
        assertTrue(theirs.place.isNew)
        // An OSM place, sent without the optional isMine and isNew: a map place, not mine, not new.
        assertFalse(mapPlace.isSpot)
        assertFalse(mapPlace.isMine)
        assertFalse(mapPlace.place.isNew)
    }

    @Test
    fun `the spot's trips come a page at a time`() = runTest {
        val page = assertIs<AppResult.Success<Page<PublicTrip>>>(repository.trips("p1", cursor = "c1")).data

        assertEquals("c1", requests.single().url.parameters["cursor"])
        assertEquals("t1", page.items.single().trip.id)
        assertEquals("c2", page.nextCursor)
    }

    @Test
    fun `someone's spots say when they were made and the maker's first trip`() = runTest {
        val (inTrips, inNone) = assertIs<AppResult.Success<Page<ProfileSpot>>>(repository.spotsOf("anna", cursor = null)).data.items

        assertNull(inTrips.mySpot)
        assertEquals(Instant.parse("2026-11-26T10:00:00Z"), inTrips.madeAt)
        assertEquals("Bb", inTrips.tripTitle)
        assertTrue(inTrips.moreTrips)
        assertTrue(inTrips.isHot)
        assertFalse(inNone.isHot)
        // In none of the maker's public trips, sent without moreTrips: no trip at all.
        assertNull(inNone.tripTitle)
        assertFalse(inNone.moreTrips)
    }

    @Test
    fun `my spots in view ask for the bounds west south east north`() = runTest {
        val pins = assertIs<AppResult.Success<List<MapPlace>>>(repository.myPinsIn(VIENNA)).data

        assertEquals("16.2,48.1,16.5,48.3", requests.single().url.parameters["bbox"])
        assertEquals(listOf("s3", "s4"), pins.map { it.id })
    }

    @Test
    fun `my spots kept from the last answer show at once and a newer answer without one drops it`() = runTest {
        fun kept(bounds: GeoBounds) = repository.cachedMyPinsIn(bounds).map { it.id }
        assertEquals(emptyList(), kept(VIENNA))

        repository.myPinsIn(VIENNA)
        assertEquals(listOf("s3", "s4"), kept(VIENNA))
        // Only the ones inside the bounds asked for.
        assertEquals(emptyList(), kept(PARIS))

        // Tulip corner was deleted or moved away: the next answer leaves it out, and so does the cache.
        myPinsAnswer = """{"places":[$IN_TRIPS]}"""
        repository.myPinsIn(VIENNA)
        assertEquals(listOf("s3"), kept(VIENNA))
    }

    @Test
    fun `a kept spot that changed waits for the next answer and sign-out forgets them all`() = runTest {
        repository.myPinsIn(VIENNA)

        realtime.send(RealtimeEvent.SpotChanged("s3"))
        assertEquals(listOf("s4"), repository.cachedMyPinsIn(VIENNA).map { it.id })

        repository.forgetMyPins()
        assertEquals(emptyList(), repository.cachedMyPinsIn(VIENNA))
    }

    @Test
    fun `my spots' changes come from the realtime event`() = runTest {
        val change = async(start = CoroutineStart.UNDISPATCHED) { repository.changes.first() }
        testScheduler.runCurrent() // the merged flows subscribe a step later
        realtime.send(RealtimeEvent.SpotChanged("p1"))
        assertEquals("p1", change.await())
    }

    @Test
    fun `an appeal sends its trimmed message and my spot then reloads`() = runTest {
        val change = async(start = CoroutineStart.UNDISPATCHED) { repository.changes.first() }
        testScheduler.runCurrent() // the merged flows subscribe a step later

        val result = repository.appeal(AppealTarget.Spot("p1"), "  A public mural ")

        assertIs<AppResult.Success<Unit>>(result)
        val body = requests.single().bodyJson()
        assertEquals("place", body.getValue("targetType").jsonPrimitive.content)
        assertEquals("A public mural", body.getValue("message").jsonPrimitive.content)
        assertEquals("p1", change.await())
    }

    @Test
    fun `an appeal already sent on another device also reloads my spot`() = runTest {
        appealStatus = HttpStatusCode.Conflict
        val change = async(start = CoroutineStart.UNDISPATCHED) { repository.changes.first() }
        testScheduler.runCurrent() // the merged flows subscribe a step later

        val result = repository.appeal(AppealTarget.Spot("p1"), null)

        assertIs<AppResult.Error<DataError.Network>>(result)
        assertEquals("p1", change.await())
    }

    @Test
    fun `a spot made on Spotlight sends its trimmed fields and says where it stands`() = runTest {
        val result = repository.create(NewSpot("  Benchie ", PlaceCategory("bench"), GeoPoint(48.2, 16.37), description = "  "))

        val body = requests.single().bodyJson()
        assertEquals("Benchie", body.getValue("name").jsonPrimitive.content)
        assertEquals("bench", body.getValue("category").jsonPrimitive.content)
        assertEquals(48.2, body.getValue("location").jsonObject.getValue("lat").jsonPrimitive.double)
        // An empty description isn't sent, nor "Mine is new" before the maker saw the matches.
        assertFalse("description" in body)
        assertFalse("confirmed" in body)
        val spot = assertIs<AppResult.Success<PlaceDetails>>(result).data
        assertEquals(SpotState.NEW, spot.mySpot?.state)
        assertTrue(spot.mySpot?.canDelete == true)
        assertFalse(spot.mySpot?.canLeave == true)
        // An answer without it (an older server) still has Add.
        assertTrue(spot.canAddPhotos)
    }

    @Test
    fun `a vote sends the answer and the spot comes back with it`() = runTest {
        val result = repository.vote("p1", real = false)

        assertFalse(requests.single().bodyJson().getValue("real").jsonPrimitive.content.toBoolean())
        val spot = assertIs<AppResult.Success<PlaceDetails>>(result).data
        assertEquals(RealQuestion(canVote = false, myVote = false), spot.realQuestion)
        assertEquals(2, spot.commentCount)
        // Its public album takes no photos of mine: no Add.
        assertFalse(spot.canAddPhotos)
        assertNull(spot.mySpot)
    }

    @Test
    fun `leaving a spot reloads it like a delete`() = runTest {
        val change = async(start = CoroutineStart.UNDISPATCHED) { repository.changes.first() }
        testScheduler.runCurrent() // the merged flows subscribe a step later

        assertIs<AppResult.Success<Unit>>(repository.leave("p1"))

        assertEquals("p1", change.await())
    }

    @Test
    fun `an out spot says why it left Spotlight`() = runTest {
        val out = NetworkJson.decodeFromString<MySpotDto>(MY_SPOT.replace(""""state":"new"""", """"state":"out"""").replace(""""outReason":null""", """"outReason":"votes""""))
            .toMySpot()

        assertEquals(SpotState.OUT, out.state)
        assertEquals(SpotOutReason.VOTES, out.outReason)
    }

    private companion object {
        private fun match(id: String, name: String, extra: String) = """
            {"id":"$id","name":"$name","category":"viewpoint","location":{"lat":48.2,"lng":16.37},"isTripinly":true,
             "hotCount":0,"prominence":0,"coverPhotoId":null,"coverImageId":null,"coverSource":null,"coverThumbUrl":null,
             "hotByMe":false,$extra}
        """.trimIndent()

        private val MINE = match(
            "s1", "Sunset bench",
            """"description":"The bench above the vineyards","photoThumbUrls":[],"tripCount":0,"isMine":true,"isSpot":true,"addedBy":null,"isNew":false""",
        )
        private val THEIRS = match(
            "s2", "Sunset view",
            """"description":null,"photoThumbUrls":["https://r2/a/thumb","https://r2/b/thumb"],"tripCount":3,"isMine":false,"isSpot":true,""" +
                """"addedBy":{"id":"u2","username":"anna","displayName":"Anna"},"isNew":true""",
        )
        private val MAP_PLACE = match("o1", "Aussichtspunkt", """"description":null,"photoThumbUrls":[],"tripCount":0,"isSpot":false,"addedBy":null""")

        const val MY_SPOT = """{"state":"new","isPublic":true,"canPublish":false,"canDelete":true,"canLeave":false,"outReason":null,""" +
            """"editableFields":["name","category","description"],"hiddenReason":null,"appealStatus":null,"daysLeft":14,"madeAt":"2026-12-01T10:00:00Z","tripTitle":null}"""
        private fun detail(extra: String) = """
            {"id":"p1","name":"Benchie","category":"bench","location":{"lat":48.2,"lng":16.37},"isTripinly":true,"hotCount":0,
             "prominence":0,"coverPhotoId":null,"coverImageId":null,"coverSource":null,"coverThumbUrl":null,"hotByMe":false,
             "source":"user","isActive":true,"osmType":null,"osmId":null,"tags":{"openingHours":null,"website":null,"cuisine":null,"wikidata":null},"photoThumbUrls":[],"images":[],"address":null,
             "tripCount":0,"addedBy":null,"attribution":"© OpenStreetMap contributors",$extra}
        """.trimIndent()
        val SPOT_ANSWER = detail(""""isNew":true,"mySpot":$MY_SPOT""")
        val VOTED_ANSWER = detail(""""isNew":true,"mySpot":null,"commentCount":2,"canAddPhotos":false,"realQuestion":{"canVote":false,"myVote":false}""")

        const val ALREADY_APPEALED_ANSWER = """{"error":{"code":"ALREADY_APPEALED","message":"Already appealed","details":{}}}"""
        const val APPEAL_ANSWER = """{"id":"a1","targetType":"place","targetId":"p1","status":"open","createdAt":"2026-11-29T10:00:00Z"}"""

        private val IN_TRIPS = match("s3", "Benchie", """"isNew":false,"mySpot":null,"madeAt":"2026-11-26T10:00:00Z","tripTitle":"Bb","moreTrips":true,"isHot":true""")
        private val IN_NONE = match("s4", "Tulip corner", """"isNew":true,"mySpot":null,"madeAt":"2026-11-20T10:00:00Z","tripTitle":null,"isHot":false""")
        val MY_PINS_ANSWER = """{"places":[$IN_TRIPS,$IN_NONE]}"""
        val VIENNA = GeoBounds(south = 48.1, west = 16.2, north = 48.3, east = 16.5)
        val PARIS = GeoBounds(south = 48.8, west = 2.2, north = 48.9, east = 2.4)
        val PROFILE_SPOTS_ANSWER = """{"items":[$IN_TRIPS,$IN_NONE],"nextCursor":null,"attribution":"© OpenStreetMap contributors"}"""

        val SIMILAR_ANSWER = """{"matches":[$MINE,$THEIRS,$MAP_PLACE],"attribution":"© OpenStreetMap contributors"}"""
    }
}
