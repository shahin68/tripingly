package com.pindover.feature.map.presentation.map.preview

import com.pindover.core.location.model.Coordinates
import com.pindover.core.model.place.DayHours
import com.pindover.core.model.place.ImageCredit
import com.pindover.core.model.place.MapPlace
import com.pindover.core.model.place.OpeningHours
import com.pindover.core.model.place.PlaceCategory
import com.pindover.core.model.place.PlaceDetails
import com.pindover.core.model.place.PlaceImage
import com.pindover.core.model.place.PlaceImageSource
import com.pindover.core.model.route.AlongTheWayPlace
import com.pindover.core.model.trip.GeoPoint
import com.pindover.core.ui.UiText
import com.pindover.feature.map.presentation.component.MapMarker
import kotlinx.collections.immutable.persistentListOf

internal val previewPlace = MapPlace(
    id = "p1",
    name = "Eiffel Tower",
    category = PlaceCategory("landmark"),
    location = GeoPoint(48.8584, 2.2945),
    isPindover = true,
    hotCount = 24,
    prominence = 98,
)

internal val previewCafe = MapPlace(
    id = "p2",
    name = "Café de Flore",
    category = PlaceCategory("cafe"),
    location = GeoPoint(48.8541, 2.3326),
    isPindover = false,
    hotCount = 0,
    prominence = 70,
)

internal val previewPlaceImages = listOf(
    PlaceImage(
        id = "i1",
        source = PlaceImageSource.Commons,
        thumbUrl = null,
        displayUrl = null,
        width = 1600,
        height = 1200,
        credit = ImageCredit(
            author = "Benh Lieu Song",
            title = null,
            license = "CC BY-SA 3.0",
            licenseUrl = null,
            sourceUrl = "https://commons.wikimedia.org/wiki/File:Tour_Eiffel.jpg",
        ),
    ),
    PlaceImage(id = "i2", source = PlaceImageSource.Trip, thumbUrl = null, displayUrl = null, width = 1200, height = 1600, credit = null),
)

internal val previewPlaceDetails = PlaceDetails(
    id = previewPlace.id,
    name = previewPlace.name,
    category = previewPlace.category,
    hotCount = previewPlace.hotCount,
    openingHours = OpeningHours(
        schedule = listOf(
            DayHours("Mon – Fri", listOf("07:15 – 13:30", "15:30 – 20:00")),
            DayHours("Sat – Sun", listOf("07:30 – 13:30")),
            DayHours("Public holidays", listOf("Closed")),
        ),
    ),
    website = "https://www.toureiffel.paris",
    images = previewPlaceImages,
    showsHot = true,
    canMarkHot = true,
)

internal val previewAlongTheWay = persistentListOf(
    AlongTheWayPlace(previewCafe, distanceFromRouteMeters = 120, etaFromStartSeconds = 900),
    AlongTheWayPlace(
        place = previewCafe.copy(id = "p3", name = "Jardin du Luxembourg", category = PlaceCategory("park")),
        distanceFromRouteMeters = 1_400,
        etaFromStartSeconds = 4_800,
    ),
)

internal val previewStop = MapMarker(
    id = "s1",
    position = Coordinates(48.8584, 2.2945),
    title = UiText.Server("Eiffel Tower"),
    orderNumber = 1,
    photoCount = 3,
    hotCount = 5,
    hotByMe = true,
    commentCount = 2,
    placeId = previewPlace.id,
    canDelete = true,
)
