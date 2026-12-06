package com.falcon.tripingly.feature.social.presentation.component

import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import com.falcon.tripingly.core.model.place.PlaceCategory
import com.falcon.tripingly.core.model.place.GeoBounds
import com.falcon.tripingly.core.model.place.PlaceSearchResult
import com.falcon.tripingly.core.model.place.SearchResultType
import com.falcon.tripingly.core.model.social.ExploreItem
import com.falcon.tripingly.core.model.social.ExploreKind
import com.falcon.tripingly.core.model.social.NearbyPlace
import com.falcon.tripingly.core.model.trip.GeoPoint
import com.falcon.tripingly.core.ui.UiText
import com.falcon.tripingly.feature.social.generated.resources.Res
import com.falcon.tripingly.feature.social.generated.resources.social_error_load_explore
import com.falcon.tripingly.feature.social.presentation.explore.ExploreViewModel
import com.falcon.tripingly.feature.social.presentation.explore.ExploreChip
import com.falcon.tripingly.feature.social.presentation.explore.FeedState
import com.falcon.tripingly.feature.social.presentation.explore.FiltersState
import com.falcon.tripingly.feature.social.presentation.explore.LocationNeed
import com.falcon.tripingly.feature.social.presentation.explore.PeopleState
import com.falcon.tripingly.feature.social.presentation.explore.SearchState
import com.falcon.tripingly.feature.social.presentation.explore.Where
import kotlinx.collections.immutable.persistentListOf
import com.falcon.tripingly.core.model.social.Person
import kotlinx.collections.immutable.toImmutableList

internal val previewNearbyPlaces = persistentListOf(
    NearbyPlace(
        id = "n1",
        name = "Café Central",
        category = PlaceCategory("cafe"),
        location = GeoPoint(48.2104, 16.3655),
        isTripinly = true,
        hotCount = 12,
        hotByMe = true,
        coverImageId = null,
        coverSource = null,
        coverThumbUrl = null,
        distanceMeters = 350,
    ),
    NearbyPlace(
        id = "n2",
        name = "Kunsthistorisches Museum Wien, the museum of fine arts",
        category = PlaceCategory("museum"),
        location = GeoPoint(48.2038, 16.3616),
        isTripinly = false,
        hotCount = 0,
        hotByMe = false,
        coverImageId = null,
        coverSource = null,
        coverThumbUrl = null,
        distanceMeters = 2_400,
    ),
    NearbyPlace(
        id = "n3",
        name = "Stadtpark",
        category = PlaceCategory("park"),
        location = GeoPoint(48.2049, 16.3796),
        isTripinly = true,
        hotCount = 3,
        hotByMe = false,
        coverImageId = null,
        coverSource = null,
        coverThumbUrl = null,
        distanceMeters = null,
        city = "Wien",
    ),
)

/** People a search found: a friend, someone I follow, someone who follows me and one of neither, of 42 in all. */
internal val previewFoundPeople = PeopleState(
    people = previewPeople.mapIndexed { index, user -> Person(user, isFollowing = index < 2, followsMe = index == 0 || index == 2) }.toImmutableList(),
    total = 42,
    hasLoaded = true,
)

/** Trips and spots in the server's order: two trips side by side, then a trip beside two spots, then a trip and a spot. */
internal val previewExploreItems = listOf(
    ExploreItem.TripItem(previewTrip),
    ExploreItem.TripItem(previewTrip.copy(trip = previewTrip.trip.copy(id = "t2", name = "Lake Balaton by bike"), likeCount = 1_204, likedByMe = false)),
    ExploreItem.TripItem(previewTrip.copy(trip = previewTrip.trip.copy(id = "t3", name = "Budapest nights"), likeCount = 0, likedByMe = false)),
    ExploreItem.SpotItem(previewNearbyPlaces[0]),
    ExploreItem.SpotItem(previewNearbyPlaces[1]),
    ExploreItem.TripItem(previewTrip.copy(trip = previewTrip.trip.copy(id = "t4", name = "Three days in Graz"))),
    ExploreItem.SpotItem(previewNearbyPlaces[2]),
).toImmutableList()

/** A picked place for the Where chip. */
internal val previewPickedPlace = PlaceSearchResult(
    name = "Wien",
    address = "Austria",
    location = GeoPoint(48.2082, 16.3738),
    type = SearchResultType.City,
    bounds = GeoBounds(south = 48.1182, west = 16.1826, north = 48.3231, east = 16.5775),
    countryCode = "AT",
)

/**
 * Explore with its mixed list (and the people tip), the first load, filtered to nothing, a first load that failed,
 * Trips in a picked place (the Time chip), Near me without the location, and searching (the top people on top).
 */
internal class ExplorePreviewStates : PreviewParameterProvider<ExploreViewModel.State> {
    private val loaded = FeedState(items = previewExploreItems, hasLoaded = true)

    override val values = sequenceOf(
        ExploreViewModel.State(feed = loaded, isPeopleTipShown = true),
        ExploreViewModel.State(),
        ExploreViewModel.State(feed = FeedState(hasLoaded = true)),
        ExploreViewModel.State(feed = FeedState(hasLoaded = true, loadError = UiText.Resource(Res.string.social_error_load_explore))),
        ExploreViewModel.State(
            feed = FeedState(items = previewExploreItems.filterIsInstance<ExploreItem.TripItem>().toImmutableList(), hasLoaded = true),
            filters = FiltersState(where = Where.Place(previewPickedPlace), kind = ExploreKind.Trips, loadingChip = ExploreChip.Kind),
        ),
        ExploreViewModel.State(feed = FeedState(hasLoaded = true), filters = FiltersState(where = Where.NearMe), locationNeed = LocationNeed.Allow),
        ExploreViewModel.State(feed = loaded, search = SearchState(query = "ma", people = previewFoundPeople)),
    )
}
