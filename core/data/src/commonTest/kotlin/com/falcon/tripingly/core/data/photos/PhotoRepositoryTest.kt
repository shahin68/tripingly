package com.falcon.tripingly.core.data.photos

import com.falcon.tripingly.core.common.error.DataError
import com.falcon.tripingly.core.common.result.AppResult
import com.falcon.tripingly.core.data.config.FakeAppConfigRepository
import com.falcon.tripingly.core.data.social.FakeSocialRepository
import com.falcon.tripingly.core.data.trips.InMemoryTripLocalDataSource
import com.falcon.tripingly.core.data.trips.TripJson
import com.falcon.tripingly.core.data.trips.toDetails
import com.falcon.tripingly.core.model.Page
import com.falcon.tripingly.core.model.photo.PhotoOwner
import com.falcon.tripingly.core.model.photo.PhotoShownIn
import com.falcon.tripingly.core.model.photo.PhotoStatus
import com.falcon.tripingly.core.model.photo.PickedImage
import com.falcon.tripingly.core.model.photo.PhotoWithPlace
import com.falcon.tripingly.core.network.ApiConfig
import com.falcon.tripingly.core.network.NetworkJson
import com.falcon.tripingly.core.network.auth.InMemoryTokenStore
import com.falcon.tripingly.core.network.auth.SessionEvents
import com.falcon.tripingly.core.network.createHttpClient
import com.falcon.tripingly.core.network.createKtorfit
import com.falcon.tripingly.core.network.model.PhotoDto
import com.falcon.tripingly.core.network.model.TripDto
import com.falcon.tripingly.core.network.photos.StorageClient
import com.falcon.tripingly.core.network.photos.createPhotosApi
import com.falcon.tripingly.core.network.realtime.RealtimeEvent
import com.falcon.tripingly.core.network.trips.createMarkersApi
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.MockRequestHandleScope
import io.ktor.client.engine.mock.respond
import io.ktor.client.request.HttpRequestData
import io.ktor.client.request.HttpResponseData
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.OutgoingContent
import io.ktor.http.headersOf
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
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
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds

class PhotoRepositoryTest {

    private val config = ApiConfig(baseUrl = "https://api.test/v1", environment = "test", client = "android/1.0")
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val sent = MutableStateFlow<List<HttpRequestData>>(emptyList())
    private val requests get() = sent.value
    private val local = InMemoryTripLocalDataSource()
    private val prepared = mutableListOf<Pair<Int, Int>>()

    @AfterTest
    fun cancelUploads() = scope.cancel()

    private fun repository(
        preparer: PhotoPreparer = PhotoPreparer { _, maxEdge, quality -> prepared += maxEdge to quality; JPEG },
        handler: suspend MockRequestHandleScope.(HttpRequestData) -> HttpResponseData,
    ): DefaultPhotoRepository {
        val engine = MockEngine { request ->
            sent.update { it + request }
            handler(request)
        }
        val ktorfit = createKtorfit(
            createHttpClient(engine, config, InMemoryTokenStore(), SessionEvents(), languageTag = { "en" }),
            config,
        )
        return DefaultPhotoRepository(
            api = ktorfit.createPhotosApi(),
            markersApi = ktorfit.createMarkersApi(),
            storage = StorageClient(engine),
            local = local,
            config = FakeAppConfigRepository(),
            social = FakeSocialRepository(),
            preparer = preparer,
            scope = scope,
        )
    }

    private fun MockRequestHandleScope.json(body: String, status: HttpStatusCode = HttpStatusCode.OK) =
        respond(body, status, headersOf(HttpHeaders.ContentType, "application/json"))

    @Test
    fun uploadIsPrepared_stored_processed_andBecomesTheMarkersCoverWhenReady() = runTest {
        local.saveTrip(NetworkJson.decodeFromString<TripDto>(TripJson.trip("t1", days = listOf(TripJson.day("d0", 0, "2026-06-01", TripJson.marker("m1", "t1", "d0", 0))))).toDetails())
        val repository = repository { request ->
            when {
                request.url.encodedPath.endsWith("markers/m1/photos/upload-url") -> json(
                    """{"photo":${photo("pending_upload")},"uploadUrl":"https://storage.test/put/p1",
                       "uploadHeaders":{"Content-Type":"image/jpeg","Content-Length":"3"},"expiresAt":"2026-10-11T10:00:00.000Z"}""",
                    HttpStatusCode.Created,
                )
                request.url.host == "storage.test" -> respond("", HttpStatusCode.OK)
                request.url.encodedPath.endsWith("photos/p1/complete") -> json(photo("processing"), HttpStatusCode.Accepted)
                request.url.encodedPath.endsWith("markers/m1/photos") -> json(albums())
                request.url.encodedPath.endsWith("markers/m1") ->
                    json(TripJson.marker("m1", "t1", "d0", 0).replace("\"coverPhotoId\":null", "\"coverPhotoId\":\"p1\"").replace("\"photoCount\":0", "\"photoCount\":1"))
                else -> error("unexpected ${request.method.value} ${request.url}")
            }
        }

        repository.loadPhotos(STOP)
        repository.upload(STOP, listOf(PickedImage { byteArrayOf(9, 9, 9, 9) }))
        realTime { repository.uploads(STOP).first { it.isEmpty() } }
        assertEquals(PhotoStatus.Processing, repository.photos(STOP).first()?.single()?.status)
        // Nothing asked until the live connection says it's ready.
        assertTrue(requests.none { it.url.encodedPath.endsWith("markers/m1") })

        repository.applyLive(RealtimeEvent.PhotoSaved("t1", "11111111-1111-4111-8111-111111111111", photoDto("ready")), byMe = true)

        val marker = realTime {
            local.trips.first { it["t1"]?.days?.single()?.markers?.single()?.coverPhotoId == "p1" }
        }["t1"]!!.days.single().markers.single()
        assertEquals(1, marker.photoCount)
        assertEquals(listOf(2560 to 85), prepared)
        assertEquals(emptyList(), repository.uploads(STOP).first())
        assertEquals(PhotoStatus.Ready, repository.photos(STOP).first()?.single()?.status)
        val put = requests.single { it.method == HttpMethod.Put }
        assertEquals("image/jpeg", put.body.contentType?.toString())
        assertEquals(3L, (put.body as OutgoingContent).contentLength)
        // The signed URL carries its own authorization.
        assertNull(put.headers[HttpHeaders.Authorization])
    }

    @Test
    fun unreadableImage_failsWithoutAskingTheServer() = runTest {
        val repository = repository(preparer = { _, _, _ -> null }) { error("no request expected") }

        repository.upload(STOP, listOf(PickedImage { byteArrayOf(1) }))

        val upload = realTime { repository.uploads(STOP).first { list -> list.any { it.state is PhotoUpload.State.Failed } } }.single()
        assertNull((upload.state as PhotoUpload.State.Failed).error)
        assertTrue(requests.isEmpty())
        repository.dismissUpload(upload.key)
        assertEquals(emptyList(), repository.uploads(STOP).first())
    }

    @Test
    fun refusedUpload_failsWithTheServersError_andCanBeRetried() = runTest {
        var refuse = true
        val repository = repository { request ->
            if (refuse) {
                json(TripJson.error("PHOTO_LIMIT_REACHED", "This stop has 30 photos"), HttpStatusCode.UnprocessableEntity)
            } else {
                when {
                    request.url.encodedPath.endsWith("upload-url") -> json(
                        """{"photo":${photo("pending_upload")},"uploadUrl":"https://storage.test/put/p1",
                           "uploadHeaders":{"Content-Type":"image/jpeg"},"expiresAt":"2026-10-11T10:00:00.000Z"}""",
                        HttpStatusCode.Created,
                    )
                    request.url.host == "storage.test" -> respond("", HttpStatusCode.OK)
                    request.url.encodedPath.endsWith("complete") -> json(photo("processing"), HttpStatusCode.Accepted)
                    else -> json(albums(photo("processing")))
                }
            }
        }

        repository.upload(STOP, listOf(PickedImage { byteArrayOf(1) }))
        val failed = realTime { repository.uploads(STOP).first { list -> list.any { it.state is PhotoUpload.State.Failed } } }.single()
        val error = assertIs<DataError.Network.Api>((failed.state as PhotoUpload.State.Failed).error)
        assertEquals("PHOTO_LIMIT_REACHED", error.code)

        refuse = false
        repository.retryUpload(failed.key)
        realTime { repository.uploads(STOP).first { it.isEmpty() } }
    }

    @Test
    fun placePhoto_goesToThePlace_andIsReadyWhenMyRoomSaysSo() = runTest {
        val repository = repository { request ->
            when {
                request.url.encodedPath.endsWith("places/pl1/photos/upload-url") -> json(
                    """{"photo":${placePhoto("pending_upload")},"uploadUrl":"https://storage.test/put/p1",
                       "uploadHeaders":{"Content-Type":"image/jpeg"},"expiresAt":"2026-10-11T10:00:00.000Z"}""",
                    HttpStatusCode.Created,
                )
                request.url.host == "storage.test" -> respond("", HttpStatusCode.OK)
                request.url.encodedPath.endsWith("photos/p1/complete") -> json(placePhoto("processing"), HttpStatusCode.Accepted)
                request.url.encodedPath.endsWith("places/pl1/photos") -> json("[]")
                else -> error("unexpected ${request.method.value} ${request.url}")
            }
        }

        repository.loadPhotos(PLACE)
        repository.upload(PLACE, listOf(PickedImage { byteArrayOf(9) }))
        realTime { repository.uploads(PLACE).first { it.isEmpty() } }
        assertEquals(PhotoStatus.Processing, repository.photos(PLACE).first()?.single()?.status)

        repository.applyLive(RealtimeEvent.PlacePhotoSaved(NetworkJson.decodeFromString<PhotoDto>(placePhoto("ready"))))

        val photo = repository.photos(PLACE).first()?.single()
        assertEquals(PhotoStatus.Ready, photo?.status)
        assertEquals(PLACE, photo?.owner)
    }

    @Test
    fun aStopsSheet_listsItsTripAlbum_thenItsPlacesPublicAlbum() = runTest {
        val repository = repository { json(albums(photo("ready"), public = listOf(placePhoto("ready").replace("\"id\":\"p1\"", "\"id\":\"p2\"")))) }

        repository.loadPhotos(STOP)

        val photos = repository.photos(STOP).first()!!
        assertEquals(listOf("p1" to STOP, "p2" to PLACE), photos.map { it.id to it.owner })
        assertEquals(true, repository.hasPublicAlbum("m1").first())
    }

    @Test
    fun aTripSpotsStop_saysItsPlaceHasNoPublicAlbum() = runTest {
        val repository = repository { json(albums(photo("ready"), hasPublicAlbum = false)) }
        assertNull(repository.hasPublicAlbum("m1").first())

        repository.loadPhotos(STOP)

        assertEquals(false, repository.hasPublicAlbum("m1").first())
    }

    @Test
    fun like_showsAtOnce_andComesBackFromTheServer() = runTest {
        val repository = repository { json(albums(photo("ready"))) }
        repository.loadPhotos(STOP)
        val photo = repository.photos(STOP).first()!!.single()

        repository.setLiked(photo, liked = true)

        val liked = repository.photos(STOP).first()!!.single()
        assertTrue(liked.likedByMe)
        assertEquals(1, liked.likeCount)
    }

    @Test
    fun aPublicAlbumPhoto_isLikedAndDeletedInItsPlaceAndItsStopsSheet() = runTest {
        // A place's public album photo shows in its stops' sheets too.
        val repository = repository { request ->
            when {
                request.method.value == "DELETE" -> respond("", HttpStatusCode.NoContent)
                request.url.encodedPath.endsWith("markers/m1/photos") -> json(albums(public = listOf(placePhoto("ready"))))
                else -> json("[${placePhoto("ready")}]")
            }
        }
        repository.loadPhotos(STOP)
        repository.loadPhotos(PLACE)
        val inStop = repository.photos(STOP).first()!!.single()
        assertEquals(PLACE, inStop.owner)

        repository.setLiked(inStop, liked = true)

        assertTrue(repository.photos(PLACE).first()!!.single().likedByMe)
        assertTrue(repository.photos(STOP).first()!!.single().likedByMe)

        repository.deletePhoto(inStop)

        assertEquals(emptyList(), repository.photos(PLACE).first())
        assertEquals(emptyList(), repository.photos(STOP).first())
    }

    @Test
    fun removeFromTrip_takesTheirPhotoOffTheStop_withoutDeletingIt() = runTest {
        val repository = repository { request ->
            if (request.method.value == "DELETE") respond("", HttpStatusCode.NoContent) else json(albums(photo("ready")))
        }
        repository.loadPhotos(STOP)

        repository.removeFromTrip(repository.photos(STOP).first()!!.single())

        assertEquals(emptyList(), repository.photos(STOP).first())
        val removal = requests.single { it.method == HttpMethod.Delete }
        assertTrue(removal.url.encodedPath.endsWith("markers/m1/photos/p1"))
    }

    @Test
    fun myPhotos_sayWhereEachShows_andOneShownNowhereHasNoOwner() = runTest {
        val shown = photo("ready").replace("\"credit\":null", "\"credit\":null,\"shownIn\":{\"kind\":\"stop\",\"tripId\":\"t1\",\"dayId\":\"d0\",\"markerId\":\"m1\",\"placeId\":\"pl1\",\"name\":\"Albertina\"}")
        val nowhere = photo("ready").replace("\"id\":\"p1\"", "\"id\":\"p2\"").replace("\"markerId\":\"m1\"", "\"markerId\":null,\"placeId\":null")
            .replace("\"credit\":null", "\"credit\":null,\"shownIn\":null")
        val repository = repository { json("""{"items":[$shown,$nowhere],"nextCursor":"c2"}""") }

        val page = assertIs<AppResult.Success<Page<PhotoWithPlace>>>(repository.myPhotos(null)).data

        assertEquals("c2", page.nextCursor)
        assertEquals(PhotoShownIn.Stop("t1", "d0", "m1", "pl1", "Albertina"), page.items[0].shownIn)
        assertEquals(STOP, page.items[0].photo.owner)
        assertNull(page.items[1].shownIn)
        assertNull(page.items[1].photo.owner)
        assertTrue(requests.single().url.encodedPath.endsWith("me/photos"))
    }

    @Test
    fun theirPhotos_comeFromTheirProfile_andAPublicAlbumPhotoShowsItsPlace() = runTest {
        val inPublicAlbum = photo("ready").replace("\"markerId\":\"m1\"", "\"markerId\":null,\"placeId\":\"pl1\"")
            .replace("\"credit\":null", "\"credit\":null,\"shownIn\":{\"kind\":\"place\",\"tripId\":null,\"dayId\":null,\"markerId\":null,\"placeId\":\"pl1\",\"name\":\"Albertina\"}")
        val repository = repository { json("""{"items":[$inPublicAlbum],"nextCursor":null}""") }

        val page = assertIs<AppResult.Success<Page<PhotoWithPlace>>>(repository.photosOf("anna", null)).data

        assertEquals(PhotoShownIn.Place("pl1", "Albertina"), page.items.single().shownIn)
        assertEquals(PhotoOwner.Place("pl1"), page.items.single().photo.owner)
        assertNull(page.nextCursor)
        assertTrue(requests.single().url.encodedPath.endsWith("users/anna/photos"))
    }

    @Test
    fun otherPeoplesLikes_comeLive_butMineComeFromMyOwnRequest() = runTest {
        val repository = repository { json(albums(photo("ready"))) }
        repository.loadPhotos(STOP)

        repository.applyLive(RealtimeEvent.LikeCountChanged("t1", "someone-else", "photo", "p1", 4), byMe = false)
        assertEquals(4, repository.photos(STOP).first()!!.single().likeCount)

        repository.applyLive(RealtimeEvent.LikeCountChanged("t1", "me", "photo", "p1", 9), byMe = true)
        assertEquals(4, repository.photos(STOP).first()!!.single().likeCount)
    }

    @Test
    fun whereTheThumbnailWasCut_comesWithThePhoto_andIsNullWhenNotSent() = runTest {
        val cut = photo("ready").replace("\"height\":null", "\"height\":null,\"thumbCrop\":0.75")
        val repository = repository { json(albums(cut)) }
        repository.loadPhotos(STOP)
        assertEquals(0.75f, repository.photos(STOP).first()!!.single().thumbCrop)
        assertEquals(null, photoDto("ready").toPhoto().thumbCrop)
    }

    /** A stop's photos as the server sends them: its trip album and its place's public album. */
    private fun albums(vararg trip: String, public: List<String> = emptyList(), hasPublicAlbum: Boolean = true) =
        """{"trip":[${trip.joinToString(",")}],"public":[${public.joinToString(",")}],"hasPublicAlbum":$hasPublicAlbum}"""

    private fun placePhoto(status: String) = photo(status).replace("\"markerId\":\"m1\"", "\"markerId\":null,\"placeId\":\"pl1\"")

    private fun photoDto(status: String) = NetworkJson.decodeFromString<PhotoDto>(photo(status))

    private fun photo(status: String) = """
        {"id":"p1","markerId":"m1","status":"$status","thumbUrl":${if (status == "ready") "\"https://storage.test/t\"" else "null"},
         "displayUrl":null,"width":null,"height":null,"position":0,"likeCount":0,"likedByMe":false,
         "uploader":${TripJson.OWNER},"createdAt":"2026-10-11T09:00:00.000Z",
         "source":"user","credit":null}
    """.trimIndent()

    private companion object {
        val JPEG = byteArrayOf(1, 2, 3)
        val STOP = PhotoOwner.Stop("m1")
        val PLACE = PhotoOwner.Place("pl1")
    }
}

private suspend fun <T> realTime(block: suspend () -> T): T =
    withContext(Dispatchers.Default) { withTimeout(10.seconds) { block() } }
