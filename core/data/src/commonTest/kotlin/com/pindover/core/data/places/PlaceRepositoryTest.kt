package com.pindover.core.data.places

import com.pindover.core.common.result.AppResult
import com.pindover.core.data.config.FakeAppConfigRepository
import com.pindover.core.model.config.AppConfig
import com.pindover.core.model.place.Brand
import com.pindover.core.model.place.CategoryCount
import com.pindover.core.model.place.DayHours
import com.pindover.core.model.place.GeoBounds
import com.pindover.core.model.place.ImageCredit
import com.pindover.core.model.place.MapPlace
import com.pindover.core.model.place.OpeningHours
import com.pindover.core.model.place.PlaceCategory
import com.pindover.core.model.place.PlaceDetails
import com.pindover.core.model.place.PlaceImage
import com.pindover.core.model.place.PlaceImageSource
import com.pindover.core.model.place.PlaceSearch
import com.pindover.core.model.place.PlaceSearchResult
import com.pindover.core.model.place.PlaceSquare
import com.pindover.core.model.place.PlacesAround
import com.pindover.core.model.place.PlacesInView
import com.pindover.core.model.place.SearchResultType
import com.pindover.core.model.trip.GeoPoint
import com.pindover.core.model.trip.UserSummary
import com.pindover.core.network.ApiConfig
import com.pindover.core.network.NetworkJson
import com.pindover.core.network.auth.InMemoryTokenStore
import com.pindover.core.network.auth.SessionEvents
import com.pindover.core.network.createHttpClient
import com.pindover.core.network.createKtorfit
import com.pindover.core.network.model.PlaceDetailDto
import com.pindover.core.network.places.createPlacesApi
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.request.HttpRequestData
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.single
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertIs
import kotlin.test.assertTrue

class PlaceRepositoryTest {

    private val config = ApiConfig(baseUrl = "https://api.test/v1", environment = "test", client = "android/1.0")
    private val requests = mutableListOf<HttpRequestData>()
    private val requestsLock = Mutex()
    private var status = HttpStatusCode.OK

    /** The name the server gives every place. */
    private var placeName = "Stephansdom"

    /** What a place search answers. */
    private var searchAnswer = """{"items":[],"attribution":"© OpenStreetMap contributors"}"""

    /** The place every square holds, as when the squares of two zooms cover the same spot; by default one per square. */
    private var placeId: String? = null

    private val placesApi = createKtorfit(
        createHttpClient(
            engine = MockEngine { request ->
                // Requests of one batch arrive together.
                val count = requestsLock.withLock { requests += request; requests.size }
                val body = if (request.url.encodedPath.endsWith("places/search/stream")) {
                    searchAnswer
                } else if (request.url.encodedPath.endsWith("places/around")) {
                    AROUND_ANSWER
                } else if (request.url.encodedPath.endsWith("places/p1")) {
                    PLACE_DETAIL
                } else if (request.url.encodedPath.endsWith("places/u1")) {
                    USER_PLACE_DETAIL
                } else {
                    // The photo's link is signed anew on every answer.
                    tilesAnswer(request.url.parameters["tiles"].orEmpty(), placeName, placeId, signature = count)
                }
                respond(body, status, headersOf(HttpHeaders.ContentType, "application/json"))
            },
            config = config,
            tokenStore = InMemoryTokenStore(),
            sessionEvents = SessionEvents(),
            languageTag = { "en" },
        ),
        config,
    ).createPlacesApi()

    private fun TestScope.repository(placesRefresh: Duration = AppConfig().placesRefresh) = DefaultPlaceRepository(
        api = placesApi,
        appConfig = FakeAppConfigRepository(AppConfig(placesRefresh = placesRefresh)),
        apiConfig = config,
        scope = backgroundScope,
    )

    @Test
    fun `a destination search asks for areas only and the map search for everything`() = runTest {
        val repository = repository()

        repository.searchDestinations(" Vienn ").toList()
        repository.search("Vienn").toList()

        val (destination, map) = requests.map { it.url.parameters }
        assertEquals("Vienn", destination["q"])
        assertEquals("destination", destination["scope"])
        assertNull(map["scope"])
        assertNull(map["map"])
    }

    @Test
    fun `Spotlight's search asks for every listed spot`() = runTest {
        repository().search("bench", isSpotlight = true).toList()

        assertEquals("spotlight", requests.single().url.parameters["map"])
    }

    @Test
    fun `a streamed search gives our part first and then the full answer from one request`() = runTest {
        val ours = """{"items":[{"source":"place","id":"p1","name":"DC Flats","category":"hotel","location":{"lat":48.23,"lng":16.41},
            "isPindover":true,"hotCount":3,"prominence":10,"type":null,"address":null,"osmType":null,"osmId":null,"bounds":null,
            "countryCode":null}],"city":null,"attribution":"© OpenStreetMap contributors"}""".replace("\n", "")
        val full = """{"items":[{"source":"place","id":"p1","name":"DC Flats","category":"hotel","location":{"lat":48.23,"lng":16.41},
            "isPindover":true,"hotCount":3,"prominence":10,"type":null,"address":null,"osmType":null,"osmId":null,"bounds":null,
            "countryCode":null},{"source":"photon","id":null,"name":"DC Tower 1","category":null,"location":{"lat":48.23,"lng":16.41},
            "isPindover":false,"hotCount":0,"prominence":0,"type":"house","address":"Wien","osmType":"way","osmId":"5","bounds":null,
            "countryCode":"AT"}],"city":null,"attribution":"© OpenStreetMap contributors"}""".replace("\n", "")
        searchAnswer = "$ours\n$full\n"

        val parts = repository().search("dc f").toList()

        assertEquals(
            listOf(listOf("DC Flats"), listOf("DC Flats", "DC Tower 1")),
            parts.map { assertIs<AppResult.Success<PlaceSearch>>(it).data.results.map(PlaceSearchResult::name) },
        )
        assertEquals(1, requests.size)
    }

    @Test
    fun `a refused streamed search ends with its error`() = runTest {
        status = HttpStatusCode.ServiceUnavailable

        val parts = repository().search("dc").toList()

        assertIs<AppResult.Error<*>>(parts.single())
    }

    @Test
    fun `an area from the search keeps its box and its country for Explore`() = runTest {
        searchAnswer = """{"items":[{"source":"photon","id":null,"name":"Wien","category":null,"location":{"lat":48.2,"lng":16.37},
            "isPindover":false,"hotCount":0,"prominence":0,"type":"city","address":"Austria","osmType":"relation","osmId":"109166",
            "bounds":{"west":16.18,"south":48.12,"east":16.58,"north":48.32},"countryCode":"AT"}],"attribution":"© OpenStreetMap contributors"}"""
            .lines().joinToString("") { it.trim() } // one streamed part is one line

        val wien = assertIs<AppResult.Success<List<PlaceSearchResult>>>(repository().searchDestinations("Wien").single()).data.single()

        assertEquals(SearchResultType.City, wien.type)
        assertEquals("AT", wien.countryCode)
        assertEquals(GeoBounds(south = 48.12, west = 16.18, north = 48.32, east = 16.58), wien.bounds)
    }

    @Test
    fun `squares asked for together go in one request`() = runTest {
        val repository = repository()
        val square = PlaceSquare(15, 372, 1096)
        val (first, second) = listOf(
            async { repository.placesIn(listOf(square)) },
            async { repository.placesIn(listOf(PlaceSquare(15, 373, 1096), square)) },
        ).awaitAll()

        val places = assertIs<AppResult.Success<Map<PlaceSquare, PlacesInView>>>(first).data.getValue(square).places
        assertEquals("Stephansdom", places.single().name)
        assertEquals(PlaceCategory("attraction"), places.single().category)
        assertEquals(90, places.single().prominence)
        // The logo's path on the API becomes a full URL.
        assertEquals(Brand("b-zara", "Zara", "https://api.test/v1/brands/b-zara/logo/3f2a9c01d4e5b6a7"), places.single().brand)
        assertEquals(2, assertIs<AppResult.Success<Map<PlaceSquare, PlacesInView>>>(second).data.size)
        val url = requests.single().url
        assertEquals("/v1/places/tiles", url.encodedPath)
        assertEquals(setOf("13/372/1096", "13/373/1096"), url.parameters["tiles"]!!.split(",").toSet())
        assertEquals("15", url.parameters["zoom"])
    }

    @Test
    fun `squares of some kinds go in their own request and are kept apart from the squares of every kind`() = runTest {
        val repository = repository()
        val cafes = PlaceSquare(15, 372, 1096, categories = setOf(PlaceCategory("cafe"), PlaceCategory("museum")))
        repository.placesIn(listOf(PlaceSquare(15, 372, 1096), cafes))

        assertEquals(2, requests.size)
        val (all, filtered) = requests.partition { it.url.parameters["categories"] == null }.let { it.first.single() to it.second.single() }
        assertNull(all.url.parameters["categories"])
        assertEquals(setOf("cafe", "museum"), filtered.url.parameters["categories"]!!.split(",").toSet())

        // Both are kept, each as its own square: neither is asked for again.
        repository.placesIn(listOf(cafes))
        repository.placesIn(listOf(PlaceSquare(15, 372, 1096)))
        assertEquals(2, requests.size)
        assertEquals(2, repository.loadedPlacesIn(listOf(cafes, PlaceSquare(15, 372, 1096))).size)
    }

    @Test
    fun `Spotlight's squares go in their own request and are kept apart from a trip map's`() = runTest {
        val repository = repository()
        val spotlight = PlaceSquare(15, 372, 1096, isSpotlight = true)
        repository.placesIn(listOf(PlaceSquare(15, 372, 1096), spotlight))

        assertEquals(listOf(null, "spotlight"), requests.map { it.url.parameters["map"] }.sortedBy { it ?: "" })
        repository.placesIn(listOf(spotlight))
        assertEquals(2, requests.size)
    }

    @Test
    fun `places around a point come with their distance and the count of every kind`() = runTest {
        val repository = repository()

        val around = assertIs<AppResult.Success<PlacesAround>>(
            repository.around(GeoPoint(48.2085, 16.3731), radiusMeters = 800, categories = setOf(PlaceCategory("cafe")), excludePlaceId = "pin"),
        ).data

        val url = requests.single().url
        assertEquals("/v1/places/around", url.encodedPath)
        assertEquals("48.2085", url.parameters["lat"])
        assertEquals("16.3731", url.parameters["lng"])
        assertEquals("800", url.parameters["radiusMeters"])
        assertEquals("cafe", url.parameters["categories"])
        assertEquals("pin", url.parameters["excludePlaceId"])
        // How many, spread over the ring, is the server's call (APP_AROUND_MAX_PINS).
        assertEquals(null, url.parameters["limit"])
        assertEquals(listOf("Café Central" to 120), around.places.map { it.place.name to it.distanceMeters })
        assertEquals(PlaceCategory("cafe"), around.places.single().place.category)
        assertEquals(listOf(CategoryCount(PlaceCategory("cafe"), 1), CategoryCount(PlaceCategory("museum"), 2)), around.counts)
    }

    @Test
    fun `places around ask for every kind when none is picked`() = runTest {
        repository().around(GeoPoint(48.2085, 16.3731), radiusMeters = 500)
        assertNull(requests.single().url.parameters["categories"])
        assertNull(requests.single().url.parameters["excludePlaceId"])
    }

    @Test
    fun `a loaded square isn't asked for again`() = runTest {
        val repository = repository()
        repository.placesIn(listOf(PlaceSquare(15, 372, 1096)))
        repository.placesIn(listOf(PlaceSquare(15, 372, 1096)))
        assertEquals(1, requests.size)
        assertEquals(1, repository.loadedPlacesIn(listOf(PlaceSquare(15, 372, 1096), PlaceSquare(15, 1, 1))).size)

        // The next zoom has its own squares.
        repository.placesIn(listOf(PlaceSquare(16, 744, 2192)))
        assertEquals(2, requests.size)
    }

    @Test
    fun `at most 16 squares go in one request`() = runTest {
        val repository = repository()
        repository.placesIn((0 until 20).map { PlaceSquare(15, it, 1096) })

        assertEquals(listOf(4, 16), requests.map { it.url.parameters["tiles"]!!.split(",").size }.sorted())
    }

    @Test
    fun `a failed square is asked for again`() = runTest {
        val repository = repository()
        status = HttpStatusCode.ServiceUnavailable
        assertIs<AppResult.Error<*>>(repository.placesIn(listOf(PlaceSquare(15, 372, 1096))))
        assertTrue(repository.loadedPlacesIn(listOf(PlaceSquare(15, 372, 1096))).isEmpty())
        status = HttpStatusCode.OK
        assertIs<AppResult.Success<*>>(repository.placesIn(listOf(PlaceSquare(15, 372, 1096))))

        assertEquals(2, requests.size)
    }

    @Test
    fun `an old square is answered at once and reloaded in the background`() = runTest {
        val repository = repository(placesRefresh = Duration.ZERO)
        val square = PlaceSquare(15, 372, 1096)
        val changed = mutableListOf<PlaceSquare>()
        backgroundScope.launch { repository.changedSquares.collect { changed += it } }
        repository.placesIn(listOf(square))

        // Answered from what's kept, then reloaded; nothing new (only the photo's link), so nothing to redraw.
        val again = assertIs<AppResult.Success<Map<PlaceSquare, PlacesInView>>>(repository.placesIn(listOf(square)))
        assertEquals("Stephansdom", again.data.getValue(square).places.single().name)
        eventually { requests.size == 2 }

        // Something new: the square is redrawn once the reload brings it.
        placeName = "Stephansdom (renamed)"
        eventually {
            repository.placesIn(listOf(square))
            changed.isNotEmpty()
        }
        assertEquals(listOf(square), changed)
        assertEquals("Stephansdom (renamed)", repository.loadedPlacesIn(listOf(square)).getValue(square).places.single().name)
    }

    @Test
    fun `a place reloaded in one zoom's square takes its new look in the other zooms' squares too`() = runTest {
        val repository = repository(placesRefresh = Duration.ZERO)
        placeId = "p1"
        val zoomedIn = PlaceSquare(16, 744, 2192)
        val zoomedOut = PlaceSquare(15, 372, 1096)
        val changed = mutableListOf<PlaceSquare>()
        backgroundScope.launch { repository.changedSquares.collect { changed += it } }
        repository.placesIn(listOf(zoomedOut))
        repository.placesIn(listOf(zoomedIn))

        // A new cover (here a new name) arrives with the zoomed-in square only.
        changed.clear()
        placeName = "Stephansdom (new cover)"
        eventually {
            repository.placesIn(listOf(zoomedIn))
            zoomedOut in changed
        }

        assertEquals("Stephansdom (new cover)", repository.loadedPlacesIn(listOf(zoomedOut)).getValue(zoomedOut).places.single().name)
    }

    @Test
    fun `a failed reload keeps the places shown and is tried again next time`() = runTest {
        val repository = repository(placesRefresh = Duration.ZERO)
        val square = PlaceSquare(15, 372, 1096)
        repository.placesIn(listOf(square))

        status = HttpStatusCode.ServiceUnavailable
        assertIs<AppResult.Success<*>>(repository.placesIn(listOf(square)))
        eventually {
            repository.placesIn(listOf(square))
            requests.size >= 3
        }

        assertEquals("Stephansdom", repository.loadedPlacesIn(listOf(square)).getValue(square).places.single().name)
    }

    /** Waits in real time: the requests run on the network's own threads. */
    private suspend fun eventually(check: suspend () -> Boolean) = withContext(Dispatchers.Default) {
        withTimeout(5.seconds) { while (!check()) delay(10) }
    }

    @Test
    fun `a place's details leave the trip on screen out of its trips row`() = runTest {
        val repository = repository()

        repository.place("p1", tripId = "t1", date = LocalDate(2027, 7, 14))
        repository.place("p1")

        val (onTrip, alone) = requests.map { it.url.parameters }
        assertEquals("t1", onTrip["tripId"])
        assertNull(alone["tripId"])
        assertEquals("2027-07-14", onTrip["date"])
        assertNull(alone["date"])
    }

    @Test
    fun `a place's images keep their order and Commons credit and an OpenStreetMap place says so`() = runTest {
        val details = assertIs<AppResult.Success<PlaceDetails>>(repository().place("p1")).data

        assertEquals(
            listOf(
                PlaceImage("ph1", PlaceImageSource.Trip, "https://r2/ph1/thumb", "https://r2/ph1/display", 1600, 1200, credit = null, uploader = UserSummary("u1", "anna", "Anna")),
                PlaceImage(
                    id = "pi1",
                    source = PlaceImageSource.Commons,
                    thumbUrl = "https://r2/pi1/thumb",
                    displayUrl = "https://r2/pi1/display",
                    width = 1280,
                    height = 960,
                    credit = ImageCredit(
                        author = "Jane Doe",
                        title = null,
                        license = "CC BY-SA 4.0",
                        licenseUrl = "https://creativecommons.org/licenses/by-sa/4.0",
                        sourceUrl = "https://commons.wikimedia.org/wiki/File:Stephansdom_Wien.jpg",
                    ),
                ),
            ),
            details.images,
        )
        assertNull(details.addedBy)
        assertTrue(details.isFromOsm)
        assertEquals("Stephansplatz 1, Wien", details.address)
        assertEquals(4, details.tripCount)
        assertTrue(details.hotByMe)
        // Its own pin, for a map that shows only this spot.
        assertEquals(
            MapPlace("p1", "Stephansdom", PlaceCategory("attraction"), GeoPoint(48.2085, 16.3731), isPindover = true, hotCount = 3, prominence = 90, coverImageId = "ph1", coverThumbUrl = "https://r2/ph1/thumb"),
            details.pin,
        )
    }

    @Test
    fun `a place's opening hours are a schedule or a text or nothing`() = runTest {
        fun details(openingHours: String) =
            NetworkJson.decodeFromString<PlaceDetailDto>(PLACE_DETAIL.replaceFirst("{", "{\"openingHours\": $openingHours,")).toPlaceDetails(config).openingHours

        assertEquals(
            OpeningHours(schedule = listOf(DayHours("Mo – Fr", listOf("07:15 – 13:30", "15:30 – 20:00")), DayHours("Sa – So", listOf("Geschlossen")))),
            details("""{"schedule": [{"days": "Mo – Fr", "hours": ["07:15 – 13:30", "15:30 – 20:00"]}, {"days": "Sa – So", "hours": ["Geschlossen"]}]}"""),
        )
        assertEquals(OpeningHours(text = "Mo – So 06:30 – Sonnenuntergang"), details("""{"text": "Mo – So 06:30 – Sonnenuntergang"}"""))
        listOf("null", "{}", """{"schedule": []}""", """{"text": ""}""", """{"schedule": null, "text": null}""").forEach { assertNull(details(it), it) }
        // A server that doesn't send them yet.
        assertNull(NetworkJson.decodeFromString<PlaceDetailDto>(PLACE_DETAIL).toPlaceDetails(config).openingHours)
    }

    @Test
    fun `a custom spot credits whoever added it`() = runTest {
        val details = assertIs<AppResult.Success<PlaceDetails>>(repository().place("u1")).data

        assertEquals(UserSummary(id = "u-anna", username = "anna", displayName = "Anna"), details.addedBy)
        assertFalse(details.isFromOsm)
    }

    @Test
    fun `squares cover the view on the server's grid`() {
        // Zoom 15 loads squares of level 13, 360 / 2^13 ≈ 0.044° a side.
        val squares = PlaceSquare.covering(GeoBounds(48.20, 16.35, 48.22, 16.39), 15)
        assertEquals(listOf(PlaceSquare(15, 372, 1096), PlaceSquare(15, 372, 1097)), squares)
        assertEquals(12, PlaceSquare.covering(GeoBounds(48.20, 16.35, 48.22, 16.39), 15, ring = 1).size)
        // West of Greenwich and south of the equator, squares count down from -1.
        assertEquals(PlaceSquare(15, -1, -1), PlaceSquare.covering(GeoBounds(-0.01, -0.01, -0.005, -0.005), 15).single())
        // Across the antimeridian, both sides.
        assertEquals(setOf(-4096, 4095), PlaceSquare.covering(GeoBounds(10.0, 179.99, 10.01, -179.99), 15).map { it.x }.toSet())
    }

    private companion object {
        val PLACE_DETAIL = """
            {
              "id": "p1", "name": "Stephansdom", "category": "attraction",
              "location": {"lat": 48.2085, "lng": 16.3731},
              "isPindover": true, "hotCount": 3, "prominence": 90,
              "coverPhotoId": "ph1", "coverImageId": "ph1", "coverSource": "trip", "coverThumbUrl": "https://r2/ph1/thumb",
              "hotByMe": true, "brand": null, "source": "osm", "isActive": true, "osmType": "way", "osmId": "1",
              "tags": {"openingHours": null, "website": null, "cuisine": null, "wikidata": null},
              "photoThumbUrls": ["https://r2/ph1/thumb"],
              "images": [
                {"id": "ph1", "source": "trip", "thumbUrl": "https://r2/ph1/thumb", "displayUrl": "https://r2/ph1/display",
                 "width": 1600, "height": 1200, "credit": null,
                 "uploader": {"id": "u1", "username": "anna", "displayName": "Anna", "avatarPhotoId": null, "avatarThumbUrl": null}},
                {"id": "pi1", "source": "commons", "thumbUrl": "https://r2/pi1/thumb", "displayUrl": "https://r2/pi1/display",
                 "width": 1280, "height": 960,
                 "credit": {"author": "Jane Doe", "title": null, "license": "CC BY-SA 4.0",
                            "licenseUrl": "https://creativecommons.org/licenses/by-sa/4.0",
                            "sourceUrl": "https://commons.wikimedia.org/wiki/File:Stephansdom_Wien.jpg"}}
              ],
              "address": "Stephansplatz 1, Wien", "tripCount": 4,
              "addedBy": null,
              "attribution": "© OpenStreetMap contributors"
            }
        """.trimIndent()

        /** One café in the circle, with every kind in it counted. */
        val AROUND_ANSWER = """
            {
              "items": [{
                "id": "cafe-central", "name": "Café Central", "category": "cafe",
                "location": {"lat": 48.2104, "lng": 16.3655},
                "isPindover": false, "hotCount": 0, "prominence": 40, "hotByMe": false,
                "coverPhotoId": null, "coverImageId": null, "coverSource": null, "coverThumbUrl": null,
                "distanceMeters": 120
              }],
              "categoryCounts": [{"category": "cafe", "count": 1}, {"category": "museum", "count": 2}],
              "attribution": "© OpenStreetMap contributors"
            }
        """.trimIndent()

        val USER_PLACE_DETAIL = PLACE_DETAIL
            .replace("\"id\": \"p1\"", "\"id\": \"u1\"")
            .replace("\"source\": \"osm\"", "\"source\": \"user\"")
            .replace("\"addedBy\": null", "\"addedBy\": {\"id\": \"u-anna\", \"username\": \"anna\", \"displayName\": \"Anna\"}")

        fun tilesAnswer(tiles: String, placeName: String, placeId: String?, signature: Int) = tiles.split(",").joinToString(
            prefix = "{\"tiles\": [",
            postfix = "], \"attribution\": \"© OpenStreetMap contributors\"}",
        ) { tile ->
            """
                {
                  "tile": "$tile",
                  "places": [{
                    "id": "${placeId ?: "p-$tile"}", "name": "$placeName", "category": "attraction",
                    "location": {"lat": 48.2085, "lng": 16.3731},
                    "isPindover": true, "hotCount": 3, "prominence": 90, "hotByMe": false,
                    "coverImageId": "img-${placeId ?: tile}", "coverThumbUrl": "https://images.test/img-${placeId ?: tile}?sig=$signature",
                    "brand": {"id": "b-zara", "name": "Zara", "logoUrl": "/v1/brands/b-zara/logo/3f2a9c01d4e5b6a7"}
                  }],
                  "clusters": []
                }
            """.trimIndent()
        }
    }
}
