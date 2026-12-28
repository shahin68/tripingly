package com.pindover.core.data.social

import com.pindover.core.common.result.AppResult
import com.pindover.core.data.trips.InMemoryTripLocalDataSource
import com.pindover.core.data.trips.TripJson
import com.pindover.core.data.trips.toDetails
import com.pindover.core.model.place.GeoBounds
import com.pindover.core.model.place.OsmRef
import com.pindover.core.model.place.OsmType
import com.pindover.core.model.place.PlaceImageSource
import com.pindover.core.model.place.PlaceSearchResult
import com.pindover.core.model.place.SearchResultType
import com.pindover.core.model.social.CommentChange
import com.pindover.core.model.social.CommentDeletion
import com.pindover.core.model.social.CommentTarget
import com.pindover.core.model.social.ExploreFilter
import com.pindover.core.model.social.ExploreItem
import com.pindover.core.model.social.ExploreKind
import com.pindover.core.model.social.LikeTarget
import com.pindover.core.model.social.PlaceLiveChange
import com.pindover.core.model.social.ReportTarget
import com.pindover.core.model.trip.GeoPoint
import com.pindover.core.network.ApiConfig
import com.pindover.core.network.NetworkJson
import com.pindover.core.network.auth.InMemoryTokenStore
import com.pindover.core.network.auth.SessionEvents
import com.pindover.core.network.createHttpClient
import com.pindover.core.network.createKtorfit
import com.pindover.core.network.model.CommentDto
import com.pindover.core.network.model.TripDto
import com.pindover.core.network.realtime.FakeRealtimeClient
import com.pindover.core.network.realtime.RealtimeEvent
import com.pindover.core.network.social.createSocialApi
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.MockRequestHandleScope
import io.ktor.client.engine.mock.respond
import io.ktor.client.request.HttpRequestData
import io.ktor.client.request.HttpResponseData
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.TextContent
import io.ktor.http.headersOf
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SocialRepositoryTest {

    private val config = ApiConfig(baseUrl = "https://api.test/v1", environment = "test", client = "android/1.0")
    private val requests = mutableListOf<HttpRequestData>()
    private val local = InMemoryTripLocalDataSource()

    private fun repository(body: String, status: HttpStatusCode = HttpStatusCode.OK) =
        repository { respond(body, status, headersOf(HttpHeaders.ContentType, "application/json")) }

    private fun repository(handler: suspend MockRequestHandleScope.(HttpRequestData) -> HttpResponseData) = DefaultSocialRepository(
        api = createKtorfit(
            createHttpClient(
                engine = MockEngine { request ->
                    requests += request
                    handler(request)
                },
                config = config,
                tokenStore = InMemoryTokenStore(),
                sessionEvents = SessionEvents(),
                languageTag = { "en" },
            ),
            config,
        ).createSocialApi(),
        local = local,
        realtime = FakeRealtimeClient(),
        currentUserId = { ME },
    )

    private suspend fun cacheTrip() = local.saveTrip(
        NetworkJson.decodeFromString<TripDto>(
            TripJson.trip("t1", days = listOf(TripJson.day("d0", 0, "2026-06-01", TripJson.marker("m0", "t1", "d0", 0)))),
        ).toDetails(),
    )

    private fun HttpRequestData.bodyText() = (body as TextContent).text

    @Test
    fun aStopsFlame_marksItsPlaceHot_atOnce_andTheServersAnswerDoesntMoveIt() = runTest {
        cacheTrip()
        val repository = repository("""{"placeId":"$PLACE","hot":true,"hotCount":3}""")

        val state = (repository.setHot(PLACE, hot = true) as AppResult.Success).data

        assertEquals(3, state.hotCount)
        assertEquals("PUT /v1/places/$PLACE/hot", requests.single().let { "${it.method.value} ${it.url.encodedPath}" })
        val stop = local.marker("m0")!!
        assertEquals(1, stop.hotCount)
        assertTrue(stop.hotByMe)
    }

    @Test
    fun likingATrip_keepsItWithTheCachedTrip_soItsMapShowsTheHeartNextTime() = runTest {
        cacheTrip()
        val repository = repository("""{"targetType":"trip","targetId":"t1","liked":true,"likeCount":7}""")

        repository.setLiked(LikeTarget.Trip, "t1", liked = true)

        val cached = local.trips.value.getValue("t1")
        assertTrue(cached.likedByMe)
        assertEquals(7, cached.likeCount)
    }

    @Test
    fun likingACommonsImage_usesThePlaceImageTarget() = runTest {
        val repository = repository("""{"targetType":"place_image","targetId":"i1","liked":true,"likeCount":1}""")

        repository.setLiked(LikeTarget.PlaceImage, "i1", liked = true)

        assertEquals("PUT /v1/likes/place_image/i1", requests.single().let { "${it.method.value} ${it.url.encodedPath}" })
    }

    @Test
    fun markingAStopHot_refused_putsTheFlameBack() = runTest {
        cacheTrip()
        val repository = repository(
            """{"error":{"code":"NOT_FOUND","message":"Gone","details":{}}}""",
            HttpStatusCode.NotFound,
        )

        val result = repository.setHot(PLACE, hot = true)

        assertTrue(result is AppResult.Error)
        val stop = local.marker("m0")!!
        assertEquals(0, stop.hotCount)
        assertFalse(stop.hotByMe)
    }

    @Test
    fun fastTapsOnOneHeart_theLastTapWins_andEveryTapGetsTheFinalState() = runTest {
        val firstSent = CompletableDeferred<Unit>()
        val release = CompletableDeferred<Unit>()
        val repository = repository { request ->
            val liked = request.method == HttpMethod.Put
            if (requests.size == 1) {
                firstSent.complete(Unit)
                release.await()
            }
            respond(
                """{"targetType":"photo","targetId":"p1","liked":$liked,"likeCount":${if (liked) 1 else 0}}""",
                HttpStatusCode.OK,
                headersOf(HttpHeaders.ContentType, "application/json"),
            )
        }

        val like = async { repository.setLiked(LikeTarget.Photo, "p1", liked = true) }
        firstSent.await()
        val unlike = async { repository.setLiked(LikeTarget.Photo, "p1", liked = false) }
        val likeAgain = async { repository.setLiked(LikeTarget.Photo, "p1", liked = true) }
        val unlikeAgain = async { repository.setLiked(LikeTarget.Photo, "p1", liked = false) }
        testScheduler.runCurrent()
        release.complete(Unit)

        listOf(like, unlike, likeAgain, unlikeAgain).forEach { assertFalse((it.await() as AppResult.Success).data.liked) }
        // The like on its way, then one unlike for the three taps after it.
        assertEquals(listOf(HttpMethod.Put, HttpMethod.Delete), requests.map { it.method })

        // Once the taps are done, a new tap asks the server again.
        repository.setLiked(LikeTarget.Photo, "p1", liked = false)
        assertEquals(3, requests.size)
    }

    @Test
    fun aFailedBurstOfTaps_putsTheFlameBackToBeforeTheBurst() = runTest {
        cacheTrip()
        val firstSent = CompletableDeferred<Unit>()
        val release = CompletableDeferred<Unit>()
        val repository = repository {
            firstSent.complete(Unit)
            release.await()
            respond(
                """{"error":{"code":"NOT_FOUND","message":"Gone","details":{}}}""",
                HttpStatusCode.NotFound,
                headersOf(HttpHeaders.ContentType, "application/json"),
            )
        }

        val taps = mutableListOf(async { repository.setHot(PLACE, hot = true) })
        firstSent.await()
        taps += async { repository.setHot(PLACE, hot = false) }
        taps += async { repository.setHot(PLACE, hot = true) }
        testScheduler.runCurrent()
        release.complete(Unit)

        taps.forEach { assertTrue(it.await() is AppResult.Error) }
        assertEquals(1, requests.size)
        val stop = local.marker("m0")!!
        assertFalse(stop.hotByMe)
        assertEquals(0, stop.hotCount)
    }

    @Test
    fun aFlameWhoseScreenClosesOnTheWay_stillReachesTheServerAndEveryOtherScreen() = runTest {
        val sent = CompletableDeferred<Unit>()
        val release = CompletableDeferred<Unit>()
        val repository = repository {
            sent.complete(Unit)
            release.await()
            respond("""{"placeId":"$PLACE","hot":true,"hotCount":4}""", HttpStatusCode.OK, headersOf(HttpHeaders.ContentType, "application/json"))
        }
        val changes = mutableListOf<HotChange>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { repository.hotChanges.collect { changes += it } }

        val tap = launch { repository.setHot(PLACE, hot = true) }
        sent.await()
        tap.cancel()
        release.complete(Unit)
        tap.join()

        assertEquals(listOf(HotChange(PLACE, hotByMe = true, hotCount = 4)), changes)
    }

    @Test
    fun aTripRefreshedWhileAFlameIsOnItsWay_getsTheFlameAsItEnds() = runTest {
        cacheTrip()
        val sent = CompletableDeferred<Unit>()
        val release = CompletableDeferred<Unit>()
        val repository = repository {
            sent.complete(Unit)
            release.await()
            respond("""{"placeId":"$PLACE","hot":true,"hotCount":4}""", HttpStatusCode.OK, headersOf(HttpHeaders.ContentType, "application/json"))
        }

        val tap = async { repository.setHot(PLACE, hot = true) }
        sent.await()
        // The refresh brings the stop as the server had it before the tap.
        cacheTrip()
        release.complete(Unit)
        tap.await()

        val stop = local.marker("m0")!!
        assertTrue(stop.hotByMe)
        assertEquals(4, stop.hotCount)
    }

    @Test
    fun addingAComment_countsItOnTheStop_andSendsAnIdempotencyKey() = runTest {
        cacheTrip()
        val repository = repository(comment(author = ME, canDelete = true))

        val comment = (repository.addComment(CommentTarget.Stop("m0"), "  Lovely  ") as AppResult.Success).data

        assertTrue(comment.canDelete)
        val request = requests.single()
        assertEquals("/v1/markers/m0/comments", request.url.encodedPath)
        assertEquals("""{"body":"Lovely"}""", request.bodyText())
        assertTrue(request.headers["Idempotency-Key"]!!.isNotBlank())
        assertEquals(1, local.marker("m0")!!.commentCount)
    }

    @Test
    fun aSpotComment_goesToTheSpot_andCountsNoStop() = runTest {
        cacheTrip()
        val spotComment = comment(author = ME, canDelete = true).replace("\"markerId\":\"m0\"", "\"markerId\":null,\"placeId\":\"p1\"")
        val repository = repository(spotComment)

        val comment = (repository.addComment(CommentTarget.Spot("p1"), "Lovely") as AppResult.Success).data

        assertEquals("/v1/places/p1/comments", requests.single().url.encodedPath)
        assertEquals(null, comment.markerId)
        assertEquals("p1", comment.placeId)
        assertEquals(0, local.marker("m0")!!.commentCount)
    }

    @Test
    fun aDeletedComment_comesAsAGreyLine_andDeletingCountsOnlyItOff() = runTest {
        cacheTrip()
        local.addToCommentCount("m0", 3)
        val greyLine = """{"id":"c2","markerId":"m0","body":"","author":null,"deletion":"removed","likeCount":0,"likedByMe":false,
            "canDelete":false,"replyCount":1,"mentions":[],"createdAt":"2026-10-11T10:00:00Z"}"""
        val repository = repository { request ->
            if (request.method == HttpMethod.Delete) {
                respond("", HttpStatusCode.NoContent)
            } else {
                val main = comment(author = ME, canDelete = true).replace("\"replyCount\":0", "\"replyCount\":2")
                respond("""{"items":[$main,$greyLine],"nextCursor":null}""", HttpStatusCode.OK, headersOf(HttpHeaders.ContentType, "application/json"))
            }
        }

        val (mine, removed) = (repository.comments(CommentTarget.Stop("m0"), cursor = null) as AppResult.Success).data.items
        assertEquals(CommentDeletion.Removed, removed.deletion)
        assertEquals(null, removed.author)
        assertEquals(null, mine.deletion)

        assertTrue(repository.deleteComment(mine) is AppResult.Success)
        // Its two replies stay under its grey line.
        assertEquals(2, local.marker("m0")!!.commentCount)
    }

    @Test
    fun report_sendsTheReasonAndLeavesOutBlankDetails() = runTest {
        val repository = repository(
            """{"id":"r1","targetType":"comment","targetId":"c1","reason":"spam","status":"open","replyCount":0,"mentions":[],"createdAt":"2026-10-11T10:00:00Z"}""",
            HttpStatusCode.Created,
        )

        val result = repository.report(ReportTarget.Comment, "c1", "spam", details = "  ")

        assertTrue(result is AppResult.Success)
        assertEquals("""{"targetType":"comment","targetId":"c1","reason":"spam"}""", requests.single().bodyText())
    }

    @Test
    fun liveComments_leaveOutMyOwn() = runTest {
        val realtime = FakeRealtimeClient()
        val repository = DefaultSocialRepository(
            api = createKtorfit(createHttpClient(MockEngine { error("no request") }, config, InMemoryTokenStore(), SessionEvents(), languageTag = { "en" }), config).createSocialApi(),
            local = local,
            realtime = realtime,
            currentUserId = { ME },
        )
        val changes = mutableListOf<CommentChange>()
        val collecting = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            repository.commentChanges(CommentTarget.Stop("m0")).collect { changes += it }
        }

        realtime.send(RealtimeEvent.CommentAdded("t1", ME, NetworkJson.decodeFromString<CommentDto>(comment(author = ME))))
        realtime.send(RealtimeEvent.CommentAdded("t1", OTHER, NetworkJson.decodeFromString<CommentDto>(comment(author = OTHER))))
        realtime.send(RealtimeEvent.CommentDeleted("t1", OTHER, "c1", "m0"))
        realtime.send(RealtimeEvent.CommentDeleted("t1", OTHER, "c3", "m0", deletion = "removed"))
        // Hidden after reports: mine too, as it now shows marked with Appeal.
        realtime.send(RealtimeEvent.CommentHidden("t1", ME, "c4", "m0", commentCount = 2))
        // Another stop's.
        realtime.send(RealtimeEvent.CommentDeleted("t1", OTHER, "c2", "m9"))
        // While collected, the server knows the comments are open.
        assertEquals(setOf("m0"), realtime.watchedComments)
        collecting.cancelAndJoin()
        assertEquals(emptySet(), realtime.watchedComments)

        assertEquals(4, changes.size)
        assertEquals(OTHER, (changes[0] as CommentChange.Added).comment.author?.id)
        assertEquals(CommentChange.Deleted("m0", "c1", deletion = null), changes[1])
        assertEquals(CommentChange.Deleted("m0", "c3", CommentDeletion.Removed), changes[2])
        assertEquals(CommentChange.Reload("m0"), changes[3])
    }

    @Test
    fun livePlace_watchesOnlyWhileCollected_leavesOutMyOwn_andCatchesUpOnReconnect() = runTest {
        val realtime = FakeRealtimeClient()
        val repository = DefaultSocialRepository(
            api = createKtorfit(createHttpClient(MockEngine { error("no request") }, config, InMemoryTokenStore(), SessionEvents(), languageTag = { "en" }), config).createSocialApi(),
            local = local,
            realtime = realtime,
            currentUserId = { ME },
        )
        val changes = mutableListOf<PlaceLiveChange>()
        val comments = mutableListOf<CommentChange>()
        val collecting = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            repository.placeChanges("p1").collect { changes += it }
        }
        val commentsOpen = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            repository.commentChanges(CommentTarget.Spot("p1")).collect { comments += it }
        }

        realtime.send(RealtimeEvent.PlaceChanged("p1", OTHER, "flames"))
        realtime.send(RealtimeEvent.PlaceChanged("p1", ME, "comments"))
        realtime.send(RealtimeEvent.PlaceChanged("p1", OTHER, "comments"))
        realtime.send(RealtimeEvent.PlaceChanged("p1", OTHER, "photos"))
        realtime.send(RealtimeEvent.PlaceChanged("p9", OTHER, "flames"))
        realtime.send(RealtimeEvent.PlaceChanged("p1", null, "spot"))
        realtime.connect()
        assertEquals(setOf("p1"), realtime.watchedPlaces)
        collecting.cancelAndJoin()
        commentsOpen.cancelAndJoin()
        assertEquals(emptySet(), realtime.watchedPlaces)

        assertEquals(listOf(PlaceLiveChange.Flames, PlaceLiveChange.Comments, PlaceLiveChange.Photos, PlaceLiveChange.Spot, PlaceLiveChange.All), changes)
        assertEquals(listOf<CommentChange>(CommentChange.Reload(), CommentChange.Reload()), comments)
    }

    @Test
    fun liveLikeCounts_leaveOutMyOwn_soAnEarlierTapsEchoDoesntPutAnOldCountBack() = runTest {
        val realtime = FakeRealtimeClient()
        val repository = DefaultSocialRepository(
            api = createKtorfit(createHttpClient(MockEngine { error("no request") }, config, InMemoryTokenStore(), SessionEvents(), languageTag = { "en" }), config).createSocialApi(),
            local = local,
            realtime = realtime,
            currentUserId = { ME },
        )
        val counts = mutableListOf<LikeCount>()
        val collecting = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            repository.likeCounts.collect { counts += it }
        }

        realtime.send(RealtimeEvent.LikeCountChanged("t1", ME, "comment", "c1", 2))
        realtime.send(RealtimeEvent.LikeCountChanged("t1", OTHER, "comment", "c1", 3))
        collecting.cancel()

        assertEquals(listOf(LikeCount(LikeTarget.Comment, "c1", 3)), counts)
    }

    @Test
    fun explore_sendsEveryFilterTogether_andMapsTripsAndSpotsInTheServersOrder() = runTest {
        val repository = repository(EXPLORE_PAGE)

        val page = (
            repository.explore(
                ExploreFilter(kind = ExploreKind.Trips, period = "upcoming", place = picked(SearchResultType.District), query = "wien"),
                cursor = "c1",
            ) as AppResult.Success
            ).data

        val asked = requests.single().url
        assertEquals("/v1/explore", asked.encodedPath)
        assertEquals("trips", asked.parameters["kind"])
        assertEquals("upcoming", asked.parameters["period"])
        // A district: its box, inside its country.
        assertEquals("AT", asked.parameters["country"])
        assertEquals("16.18,48.12,16.58,48.32", asked.parameters["bbox"])
        assertNull(asked.parameters["area"])
        assertEquals("wien", asked.parameters["q"])
        assertEquals("c1", asked.parameters["cursor"])
        assertNull(asked.parameters["lat"])
        // A kind this build doesn't know is skipped.
        assertEquals(listOf("t:t1", "s:p1"), page.items.map { it.key })
        // The 640 px covers for the cards.
        assertEquals("https://r2/pi1/card", page.items.firstNotNullOf { (it as? ExploreItem.SpotItem)?.spot }.coverCardUrl)
        assertEquals("https://r2/ph1/card", page.items.firstNotNullOf { (it as? ExploreItem.TripItem)?.trip }.trip.coverCardUrl)
        assertEquals("c2", page.nextCursor)
        val spot = (page.items[1] as ExploreItem.SpotItem).spot
        assertEquals("Wien", spot.city)
        assertEquals(PlaceImageSource.Commons, spot.coverSource)
    }

    @Test
    fun explore_sendsThePeriodOnlyForTrips_andNearMeAsAPoint() = runTest {
        val repository = repository(EXPLORE_PAGE)

        repository.explore(ExploreFilter(kind = ExploreKind.All, period = "week", near = GeoPoint(48.2, 16.37)), cursor = null)

        val asked = requests.single().url.parameters
        assertEquals("all", asked["kind"])
        assertNull(asked["period"])
        assertEquals("48.2", asked["lat"])
        assertEquals("16.37", asked["lng"])
        assertNull(asked["bbox"])
        assertNull(asked["q"])
    }

    @Test
    fun explore_matchesAPickedCountryRegionOrCity_byWhatPlacesSaved_neverByTheirBox() = runTest {
        val asked = listOf(SearchResultType.Country, SearchResultType.State, SearchResultType.City).map { type ->
            val repository = repository(EXPLORE_PAGE)
            requests.clear()
            repository.explore(ExploreFilter(place = picked(type)), cursor = null)
            requests.single().url.parameters
        }

        asked.forEach { assertEquals("AT", it["country"]) }
        asked.forEach { assertNull(it["bbox"]) }
        assertEquals(listOf(null, "region", "city"), asked.map { it["area"] })
        assertEquals(listOf(null, "48.2", "48.2"), asked.map { it["areaLat"] })
        assertEquals(listOf(null, "16.37", "16.37"), asked.map { it["areaLng"] })
    }

    @Test
    fun explore_sendsThePickedPlacesOwnBorder_withTheRest_neverANode() = runTest {
        val budapest = picked(SearchResultType.City).copy(osm = OsmRef(OsmType.Relation, "1244004"))
        val asked = listOf(budapest, budapest.copy(osm = OsmRef(OsmType.Node, "5")), picked(SearchResultType.City)).map { place ->
            val repository = repository(EXPLORE_PAGE)
            requests.clear()
            repository.explore(ExploreFilter(place = place), cursor = null)
            requests.single().url.parameters
        }

        assertEquals(listOf("relation/1244004", null, null), asked.map { it["border"] })
        asked.forEach { assertEquals("AT", it["country"]) }
        asked.forEach { assertEquals("city", it["area"]) }
    }

    @Test
    fun explore_sendsOnlyTheBox_forAPlacePickedBeforeCountries() = runTest {
        val repository = repository(EXPLORE_PAGE)

        repository.explore(ExploreFilter(place = picked(SearchResultType.City).copy(countryCode = null)), cursor = null)

        val asked = requests.single().url.parameters
        assertEquals("16.18,48.12,16.58,48.32", asked["bbox"])
        assertNull(asked["country"])
        assertNull(asked["area"])
    }

    private fun picked(type: SearchResultType) = PlaceSearchResult(
        name = "Wien",
        address = "Austria",
        location = GeoPoint(48.2, 16.37),
        type = type,
        bounds = GeoBounds(south = 48.12, west = 16.18, north = 48.32, east = 16.58),
        countryCode = "AT",
    )

    private fun comment(author: String, canDelete: Boolean = false) =
        """{"id":"c1","markerId":"m0","body":"Lovely","author":{"id":"$author","username":"u","displayName":"U"},
            "likeCount":0,"likedByMe":false,"canDelete":$canDelete,"replyCount":0,"mentions":[],"createdAt":"2026-10-11T10:00:00Z"}"""

    private companion object {
        const val ME = "11111111-1111-4111-8111-111111111111"
        const val OTHER = "33333333-3333-4333-8333-333333333333"

        /** The place of the cached trip's first stop (see [TripJson.marker]). */
        const val PLACE = "99999999-9999-4999-8999-999999999990"

        const val EXPLORE_PAGE = """{"items":[
            {"type":"trip","spot":null,"trip":{"id":"t1","title":"Vienna","startDate":"2026-12-20","endDate":"2026-12-22","visibility":"public",
              "owner":{"id":"$OTHER","username":"anna","displayName":"Anna"},"role":"viewer","coverPhotoId":"ph1","coverThumbUrl":"https://r2/ph1/thumb",
              "coverCardUrl":"https://r2/ph1/card",
              "dayCount":3,"markerCount":2,"editorCount":0,"likeCount":4,"likedByMe":false,"saveCount":1,"savedByMe":false,
              "createdAt":"2026-10-11T09:00:00Z","updatedAt":"2026-10-11T10:00:00Z"}},
            {"type":"story","trip":null,"spot":null},
            {"type":"spot","trip":null,"spot":{"id":"p1","name":"Stephansdom","category":"attraction","location":{"lat":48.2085,"lng":16.3731},
              "isPindover":true,"hotCount":3,"prominence":90,"hotByMe":true,"coverPhotoId":null,"coverImageId":"pi1","coverSource":"commons",
              "coverThumbUrl":"https://r2/pi1/thumb","coverCardUrl":"https://r2/pi1/card","brand":null,"distanceMeters":null,"city":"Wien"}}
          ],"nextCursor":"c2","attribution":"© OpenStreetMap contributors"}"""
    }
}
