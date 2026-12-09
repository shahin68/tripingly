package com.falcon.tripingly.feature.map.presentation.component

import com.falcon.tripingly.core.model.config.AppConfig
import com.falcon.tripingly.core.model.place.Brand
import com.falcon.tripingly.core.model.place.GeoBounds
import com.falcon.tripingly.core.model.place.MapPlace
import com.falcon.tripingly.core.model.place.PlaceCategory
import com.falcon.tripingly.core.model.place.PlacesInView
import com.falcon.tripingly.core.model.trip.GeoPoint
import kotlin.test.Test
import kotlin.test.assertEquals

class PlacePinsTest {

    private val area = GeoBounds(south = 48.0, west = 16.0, north = 49.0, east = 17.0)

    private fun place(id: String, hotCount: Int = 0, prominence: Int = 0, photo: Boolean = true, isTripinly: Boolean = hotCount > 0) = MapPlace(
        id = id,
        name = id,
        category = PlaceCategory("attraction"),
        location = GeoPoint(48.2, 16.37),
        isTripinly = isTripinly,
        hotCount = hotCount,
        prominence = prominence,
        coverImageId = if (photo) "image-$id" else null,
        coverThumbUrl = if (photo) "https://storage.test/$id.webp" else null,
    )

    private fun photoPins(vararg places: MapPlace, config: AppConfig = AppConfig()) =
        placePins(listOf(PlacesInView(places.toList(), emptyList())), area, emptySet(), config)
            .filter { it.photo }
            .map { it.place.id }

    @Test
    fun `our places and well known places with a photo show it, with no flames needed`() {
        val pins = photoPins(
            place("cathedral", prominence = 90),
            place("one flame", hotCount = 1),
            place("new spot", isTripinly = true),
            place("quiet", prominence = 89),
            place("no photo", prominence = 100, photo = false),
        )

        assertEquals(listOf("one flame", "new spot", "cathedral"), pins)
    }

    @Test
    fun `zoomed in deep, every place with a photo shows it, also one already shown with its icon`() {
        val squares = listOf(PlacesInView(listOf(place("quiet", prominence = 10), place("no photo", photo = false)), emptyList()))
        val far = placePins(squares, area, emptySet(), AppConfig())
        assertEquals(emptyList(), far.filter { it.photo }.map { it.place.id })

        val deep = placePins(squares, area, emptySet(), AppConfig(), shown = far, isDeep = true)
        assertEquals(listOf("quiet"), deep.filter { it.photo }.map { it.place.id })
        assertEquals(PhotoPinSize, deep.single { it.place.id == "quiet" }.size)

        val back = placePins(squares, area, emptySet(), AppConfig(), shown = deep)
        assertEquals(emptyList(), back.filter { it.photo }.map { it.place.id })
    }

    @Test
    fun `zoomed in deep, icon pins taking their photo stay under the cap`() {
        val squares = listOf(PlacesInView(listOf(place("a", prominence = 3), place("b", prominence = 2), place("c", prominence = 1)), emptyList()))
        val config = AppConfig(mapMaxPhotoPins = 2)
        val far = placePins(squares, area, emptySet(), config)

        assertEquals(2, placePins(squares, area, emptySet(), config, shown = far, isDeep = true).count { it.photo })
    }

    @Test
    fun `photo pins are capped in pin order and drawn at the photo size`() {
        val config = AppConfig(mapMaxPhotoPins = 2)
        val places = arrayOf(place("a", prominence = 95), place("b", hotCount = 5), place("c", hotCount = 9))

        assertEquals(listOf("c", "b"), photoPins(*places, config = config))
        val pins = placePins(listOf(PlacesInView(places.toList(), emptyList())), area, emptySet(), config)
        assertEquals(PhotoPinSize, pins.single { it.place.id == "c" }.size)
        assertEquals(PinSizes[2], pins.single { it.place.id == "a" }.size)
    }

    @Test
    fun `pins made without the map's squares follow the same photo rule and cap`() {
        val config = AppConfig(mapMaxPhotoPins = 2)
        val pins = listOf(
            PlacePin(place("shown", hotCount = 5), PhotoPinSize, photo = true),
            PlacePin(place("route end", prominence = 95), SelectedPinSize, isKept = true),
            PlacePin(place("quiet", prominence = 10), PinSizes[0], isAlongTheWay = true),
            PlacePin(place("one too many", hotCount = 9), PinSizes[1], isAlongTheWay = true),
        ).withPhotos(config)

        assertEquals(listOf(true, true, false, false), pins.map { it.photo })
        // A bigger pin keeps its size; the rest of its look stays.
        assertEquals(SelectedPinSize, pins[1].size)
        assertEquals(true, pins[1].isKept)
        assertEquals(PinSizes[0], pins[2].size)
    }

    @Test
    fun `a tapped place that passes the photo rule looks the same tapped or not`() {
        val config = AppConfig()
        val spot = place("spot", hotCount = 6)
        val size = placePinSize(spot, config)

        val tapped = listOf(PlacePin(spot, size, photo = true)).withPhotos(config).single()
        val left = listOf(PlacePin(spot, size)).withPhotos(config).single()

        assertEquals(left, tapped)
        assertEquals(PhotoPinSize, tapped.size)
    }

    @Test
    fun `a pin still in view stays, with its look, and new places take the free places best first`() {
        val config = AppConfig(mapMaxPins = 2, mapMaxPhotoPins = 1)
        val low = place("low", prominence = 10, photo = false)
        val famous = place("famous", prominence = 95)
        val known = place("known", prominence = 92)
        val squares = listOf(PlacesInView(listOf(low, famous, known), emptyList()))
        // Shown before the pan: "low", and "known" as an icon although it has a photo.
        val shown = listOf(PlacePin(low, placePinSize(low, config)), PlacePin(known, placePinSize(known, config)))

        val pins = placePins(squares, area, emptySet(), config, shown)

        assertEquals(listOf("known", "low"), pins.map { it.place.id })
        assertEquals(listOf(false, false), pins.map { it.photo })
        // Without them the best two show, the first with its photo.
        val fresh = placePins(squares, area, emptySet(), config)
        assertEquals(listOf("famous" to true, "known" to false), fresh.map { it.place.id to it.photo })
    }

    @Test
    fun `pins still in view all stay, even past the cap, and no new ones come then`() {
        val config = AppConfig(mapMaxPins = 2, mapMaxPhotoPins = 0)
        val shownPlaces = listOf(place("a", prominence = 10), place("b", prominence = 20), place("c", prominence = 30))
        val squares = listOf(PlacesInView(shownPlaces + place("famous", prominence = 99), emptyList()))
        val shown = shownPlaces.map { PlacePin(it, placePinSize(it, config)) }

        val pins = placePins(squares, area, emptySet(), config, shown)

        assertEquals(listOf("c", "b", "a"), pins.map { it.place.id })
    }

    @Test
    fun `a shown pin the squares no longer list stays only when asked to`() {
        val config = AppConfig(mapMaxPins = 10, mapMaxPhotoPins = 0)
        val small = place("small", prominence = 5)
        val outside = place("outside", prominence = 5).copy(location = GeoPoint(50.0, 16.5))
        val squares = listOf(PlacesInView(listOf(place("big", prominence = 90)), emptyList()))
        val shown = listOf(small, outside).map { PlacePin(it, placePinSize(it, config)) }

        assertEquals(listOf("big", "small"), placePins(squares, area, emptySet(), config, shown, keepUnlisted = true).map { it.place.id })
        assertEquals(listOf("big"), placePins(squares, area, setOf("small"), config, shown, keepUnlisted = true).map { it.place.id })
        assertEquals(listOf("big"), placePins(squares, area, emptySet(), config, shown).map { it.place.id })
    }

    @Test
    fun `only a place's dot while a route shows is see-through, by the marker's opacity with the same look`() {
        val pin = PlacePin(place("cafe"), PinSizes[0])
        // One look with or without a route, so a route turning on or off makes no new markers.
        assertEquals(PlacePinLook(PlaceCategory.Other, isTripinly = false, PlaceDotSize, isDot = true), pin.dotLook())
        assertEquals(pin.dotLook(), pin.copy(isDot = true).dotLook())
        assertEquals(1f, pin.dotAlpha)
        assertEquals(RouteDotAlpha, pin.copy(isDot = true).dotAlpha)
        // A place along the way stays solid, also as its dot when zoomed out.
        assertEquals(1f, pin.copy(isAlongTheWay = true).dotAlpha)
    }

    @Test
    fun `a brand store's pin waits for its logo, then shows it, and stays round without one`() {
        val logoUrl = "https://api.test/v1/brands/b/logo/3f2a9c01d4e5b6a7"
        val zara = place("zara", photo = false).copy(brand = Brand("b", "Zara", logoUrl))
        val pin = PlacePin(zara, PinSizes[1])

        assertEquals(false, pin.isReady(photos = emptyMap(), logos = emptyMap()))
        assertEquals(null, zara.shownLogo(emptyMap()))
        // A logo that failed to load: ready, with the round pin.
        assertEquals(true, pin.isReady(emptyMap(), mapOf(logoUrl to null)))
        assertEquals(null, zara.shownLogo(mapOf(logoUrl to null)))
        // A brand the server shows no logo for: a round pin at once.
        val hidden = PlacePin(zara.copy(brand = Brand("b", "Zara", null)), PinSizes[1])
        assertEquals(true, hidden.isReady(emptyMap(), emptyMap()))
        assertEquals(null, hidden.place.shownLogo(emptyMap()))
    }
}
