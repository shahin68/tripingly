package com.falcon.tripingly.feature.map.presentation.map

import com.falcon.tripingly.feature.map.presentation.map.ui.TransitDirections
import com.falcon.tripingly.core.common.util.DateUtils
import com.falcon.tripingly.core.data.push.NewsKind
import com.falcon.tripingly.core.data.push.StopNews
import com.falcon.tripingly.core.location.model.Coordinates
import com.falcon.tripingly.core.location.permission.LocationPermission
import com.falcon.tripingly.core.model.account.TripVisibility
import com.falcon.tripingly.core.model.config.AppConfig
import com.falcon.tripingly.core.model.social.LikeState
import com.falcon.tripingly.core.model.place.isOnMap
import com.falcon.tripingly.core.model.photo.Photo
import com.falcon.tripingly.core.model.photo.PhotoOwner
import com.falcon.tripingly.core.model.photo.PhotoStatus
import com.falcon.tripingly.core.model.place.MapPlace
import com.falcon.tripingly.core.model.place.PlaceImage
import com.falcon.tripingly.core.model.place.PlaceImageSource
import com.falcon.tripingly.core.model.place.PlaceSearchResult
import com.falcon.tripingly.core.model.route.AlongTheWayPlace
import com.falcon.tripingly.core.model.route.TravelMode
import com.falcon.tripingly.core.model.trip.GeoPoint
import com.falcon.tripingly.core.model.trip.TripDetails
import com.falcon.tripingly.core.model.trip.TripMarker
import com.falcon.tripingly.core.model.trip.TripRole
import com.falcon.tripingly.core.model.trip.UserSummary
import com.falcon.tripingly.feature.map.presentation.comments.Mentionable
import com.falcon.tripingly.core.ui.UiText
import com.falcon.tripingly.feature.map.generated.resources.Res
import com.falcon.tripingly.core.model.place.SpotField
import com.falcon.tripingly.feature.map.generated.resources.map_trip_card_more
import com.falcon.tripingly.feature.map.generated.resources.map_trip_card_only
import com.falcon.tripingly.feature.map.presentation.component.AroundRing
import com.falcon.tripingly.feature.map.presentation.component.COVER_PIN_SIZE
import com.falcon.tripingly.feature.map.presentation.component.MapLayersState
import com.falcon.tripingly.feature.map.presentation.component.MapMarker
import com.falcon.tripingly.feature.map.presentation.component.PIN_SIZE
import com.falcon.tripingly.feature.map.presentation.component.PlacePin
import com.falcon.tripingly.feature.map.presentation.component.RouteEndMark
import com.falcon.tripingly.feature.map.presentation.component.SelectedPinSize
import com.falcon.tripingly.feature.map.presentation.component.lineColor
import com.falcon.tripingly.feature.map.presentation.component.placePinSize
import com.falcon.tripingly.feature.map.presentation.component.routeLine
import com.falcon.tripingly.feature.map.presentation.component.stopPathShape
import com.falcon.tripingly.feature.map.presentation.component.transitLine
import com.falcon.tripingly.feature.map.presentation.map.state.Dialog
import com.falcon.tripingly.feature.map.presentation.map.state.MY_LOCATION_ID
import com.falcon.tripingly.feature.map.presentation.map.state.MapModel
import com.falcon.tripingly.feature.map.presentation.map.state.Selection
import com.falcon.tripingly.core.model.social.ReportTarget
import com.falcon.tripingly.feature.map.presentation.map.state.Sheet
import com.falcon.tripingly.feature.map.presentation.map.state.SpotForm
import com.falcon.tripingly.feature.map.presentation.map.state.activeDayIndex
import com.falcon.tripingly.feature.map.presentation.map.state.isActive
import com.falcon.tripingly.feature.map.presentation.map.state.stopPlaceIds
import com.falcon.tripingly.feature.map.presentation.map.state.toAddressPlace
import com.falcon.tripingly.feature.map.presentation.map.state.toState
import com.falcon.tripingly.feature.map.presentation.map.ui.distanceText
import com.falcon.tripingly.feature.map.presentation.map.ui.durationText
import kotlin.math.PI
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentSetOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.toImmutableMap
import kotlinx.collections.immutable.toImmutableSet

/** Builds [MapUiState] from the trip and the screen's [MapModel], one part per thing on screen. */
internal class MapStateMapper(
    private val details: TripDetails?,
    private val model: MapModel,
    private val config: AppConfig,
    private val myUserId: String?,
    /** The device has looked for the trip, kept or not; see [HeaderState.isTripRead]. */
    private val isTripRead: Boolean = details != null,
    /**
     * A trip's own map (not the spot map or Spotlight): a place's trips row leaves this trip out, "In N other trips", and
     * no pin carries the new spot's flame badge.
     */
    private val isTripMap: Boolean = false,
    /** Spotlight, the map of every listed spot: its filter has "New". */
    private val isSpotlight: Boolean = false,
) {
    private val days = details?.days.orEmpty()
    private val activeIndex = activeDayIndex(days.size, model.activeDayIndex)
    private val role = details?.trip?.role
    private val canEdit = role?.canEdit == true
    /**
     * Someone else's trip I'm not on: the map is about their trip, so the search, the place filter and places button, the
     * map's places, along the way and a pin's routes and Around are off (Shahin, 2026-11-22). Back once a join is accepted.
     */
    private val isVisitor = role == TripRole.VIEWER
    /** The places button is off, or it's a visitor's map: only the trip's stops and its route's ends show. */
    private val arePlacesOff = model.arePlacesHidden || isVisitor
    /** Someone else's trip: the header says whose. */
    private val otherOwnerId = details?.trip?.owner?.id?.takeIf { role != TripRole.OWNER }
    /**
     * Stops with news that marks their pin and day tab: any kind, flames too, until the flame has shown in the
     * expanded card or the details (Shahin, 2026-11-13). Set before [stops], which reads it.
     */
    private val markedStopIds = model.news.mapTo(HashSet()) { it.markerId }
    private val stops = days.getOrNull(activeIndex)?.markers.orEmpty().mapIndexed { index, it -> it.toMapMarker(index + 1) }
    private val dayNumber = days.getOrNull(activeIndex)?.let { it.position + 1 }
    /** A viewer's + puts a stop or place on one of my trips, as Spotlight's does; an editor's puts a place on the open day. */
    private val copyAdd = PinAdd.ToMyTrip.takeIf { (role != null && !canEdit) || isSpotlight }
    private val route = model.route
    /**
     * Only a real route is drawn; without one the day keeps its own lines between the stops. A public transport day with
     * some legs missing is real for the rest: those legs are walks (Shahin, 2026-12-15).
     */
    private val plan = route.plan?.takeIf { !it.isEstimated || route.planMode == TravelMode.Transit }
    private val isDayRoute = route.between == null && route.isDayRouteShown
    private val routePoints = plan?.route?.points.orEmpty().map { Coordinates(it.lat, it.lng) }
        .takeIf { isDayRoute || route.between != null }.orEmpty()
    private val alongTheWay = if (isVisitor) emptyList() else stopPlaceIds(days.getOrNull(activeIndex)).let { stopIds ->
        // A place added from the list is a stop now, until the route reloads without it; the route's own ends never are
        // (an older server lists them).
        val endIds = route.endPlaces().mapTo(HashSet()) { (place, _) -> place.id }
        plan?.alongTheWay.orEmpty().filter { it.place.id !in stopIds && it.place.id !in endIds }
    }

    private fun searchResultItem(result: PlaceSearchResult) = SearchResultItem(
        result,
        distanceMeters = if (result.address.isNullOrBlank()) model.camera.target.let { GeoPoint(it.latitude, it.longitude) }.metersTo(result.location) else null,
    )

    /** [layers] can be ones built before from the same trip and model; see [MapViewModel]. */
    fun map(layers: MapLayersState = layers()): MapUiState = MapUiState(
        header = header(),
        joinRequests = joinRequests(),
        // The field's spinner also turns while the places named so load on the map.
        search = model.search?.let { SearchState(it.query, it.results.map(::searchResultItem).distinctBy(SearchResultItem::key).toImmutableList(), it.isSearching || (model.placeFilter.name != null && model.placeFilter.isLoading)) },
        dayTabs = DayTabsState(days.map { day -> DayTab(day.id, day.position + 1, day.date?.let(DateUtils::formatAbbreviated), hasNew = day.markers.any { it.id in markedStopIds }, canDelete = canEdit && days.size > 1 && canDeleteDay(day.markers)) }.toImmutableList(), activeIndex),
        // While Around shows, its box is in the plan sheet; an A to B route's card comes back with ✕.
        plan = route.between?.takeIf { model.around == null }?.let { PointRouteCardState(it.from, it.to, routeSummary().withTransitHandOff(listOf(it.from.location, it.to.location)), it.fromLabel, it.toLabel) } ?: stopsCard(),
        routeBar = route.routeBar(),
        // The card stays open under a sheet, so closing the sheet comes back to it.
        placeCard = placeCard(),
        stopCard = stopCard(),
        newSpotCard = (model.selection as? Selection.NewSpot)?.takeIf { it.isCardShown }?.let {
            NewSpotCardState(
                it.location, it.name, config.placeKinds.forSpots.map { kind -> kind.category }.toImmutableList(), it.category, it.photo,
                description = it.description,
                descriptionMaxChars = config.spotDescriptionMaxChars,
                isChecking = it.isChecking,
                isOnSpotlight = isSpotlight || it.fromStopId != null,
            )
        },
        layers = layers,
        aroundRing = model.around?.let { AroundRing(Coordinates(it.center.lat, it.center.lng), it.radiusMeters, distanceText(it.radiusMeters)) },
        camera = CameraState(model.camera.isReady, model.camera.target, model.camera.zoom, model.camera.openingBounds, model.camera.pinRaise),
        location = model.location.let {
            val isSwitchedOff = it.isSwitchedOff && (it.isFollowing || it.isWaitingForFirst)
            LocationState(isLoading = it.isLoading && !it.isSwitchedOff, isFollowing = it.isFollowing, isSignalLost = it.isSignalLost && !isSwitchedOff, isSwitchedOff = isSwitchedOff)
        },
        placeFilter = model.placeFilterState(config.placeKinds, hasNewChip = isSpotlight).takeUnless { isVisitor },
        arePlacesHidden = arePlacesOff,
        canHidePlaces = !isVisitor,
        canFit = !isSpotlight || model.around != null || model.route.between != null || (model.search != null && model.placeFilter.name != null),
        routeAttribution = plan?.attribution?.takeIf { routePoints.isNotEmpty() },
        isOsmCreditShown = config.osmPinsEnabled,
        sheet = sheet(),
        dialog = dialog(),
        message = model.message?.let { MessageState(it, canRetry = model.failedChanges.isNotEmpty()) },
    )

    private fun header(): HeaderState {
        val trip = details?.trip
        val faces = details?.members.orEmpty().sortedByDescending { it.role == TripRole.OWNER }.take(TRIP_CARD_FACES).map { it.user }.toImmutableList()
        val memberCount = details?.members?.size ?: 0
        val like = trip?.let { LikeState(model.tripLike?.liked ?: details.likedByMe, model.tripLike?.likeCount ?: details.likeCount) }
        return HeaderState(
            tripName = trip?.name.orEmpty(),
            owner = trip?.owner,
            like = like?.takeIf { role != TripRole.OWNER },
            card = TripCardState(
                dates = trip?.let { DateUtils.formatShortRange(it.startDate, it.endDate) },
                likeCount = like?.likeCount ?: 0,
                likedByMe = like?.liked == true,
                saveCount = details?.saveCount ?: 0,
                isPublic = trip?.visibility != TripVisibility.PRIVATE,
                isHidden = trip?.hidden != null,
                faces = faces,
                memberCount = memberCount,
                membersNote = when {
                    memberCount > faces.size -> UiText.Resource(Res.string.map_trip_card_more, memberCount - faces.size)
                    memberCount == 1 -> faces.firstOrNull()?.let { UiText.Resource(Res.string.map_trip_card_only, it.displayName) }
                    else -> null
                },
                hasNewJoinRequests = model.joinRequesters.any { it.id !in model.dismissedJoinRequesterIds },
            ),
            members = details?.members?.takeIf { it.isNotEmpty() }?.let { MembersEntry(it.size, details.pendingJoinRequestCount) },
            canShare = trip != null,
            hidden = trip?.hidden,
            canLeave = role == TripRole.EDITOR,
            // Once the trip is known, so search never shows and then goes while a visitor's map loads (Shahin, 2026-11-24).
            canSearch = trip != null && !isVisitor,
            isLoading = days.isEmpty() && model.isLoadingTrip,
            isTripRead = isTripRead,
            isBusy = model.isSaving || model.isUpdatingSharing,
            viewerMenu = trip?.takeIf { role == TripRole.VIEWER }?.let {
                ViewerMenu(
                    isSavedByMe = it.savedByMe,
                    myJoinRequest = details.myJoinRequest,
                    isSending = model.isSendingJoin,
                )
            },
            editorMenu = EditorMenu(canDeleteDay = days.size > 1 && canDeleteDay()).takeIf { canEdit },
        )
    }

    private fun joinRequests(): JoinRequestsState? {
        val people = model.joinRequesters
        val seen = model.seenJoinRequesterIds ?: return null
        if (model.search != null || people.all { it.id in model.dismissedJoinRequesterIds }) return null
        val count = maxOf(details?.pendingJoinRequestCount ?: 0, people.size)
        return JoinRequestsState(people.toImmutableList(), othersCount = count - 1, isCompact = !model.isJoinRequestsShownAgain && people.all { it.id in seen })
    }

    /** Like the server: an editor only when every stop on the day is theirs. */
    private fun canDeleteDay(markers: List<TripMarker> = days.getOrNull(activeIndex)?.markers.orEmpty()) =
        role == TripRole.OWNER || (canEdit && myUserId != null && markers.all { it.createdById == myUserId })

    private fun stopsCard(): StopsCardState? {
        val around = model.aroundState(addToDayNumber = dayNumber?.takeIf { canEdit })
        if (route.between != null && around == null) return null
        // A day without stops has no plan, except while Around shows: then the sheet holds just Around.
        if (stops.isEmpty() && around == null) return null
        val isRouteShown = route.isDayRouteShown && stops.size >= 2
        return StopsCardState(
            stops = stops.toImmutableList(),
            selectedStopId = (model.selection as? Selection.Stop)?.markerId,
            canClear = canDeleteDay(),
            // A route needs two stops.
            isRouteOn = route.isDayRouteShown.takeIf { stops.size >= 2 },
            isRouteFailed = isRouteShown && route.isUnavailable && !route.isLoading,
            // Around's box takes the route card's place while it shows; the route itself stays on (Shahin, 2026-11-21).
            route = routeSummary().withTransitHandOff(stops.map { GeoPoint(it.position.latitude, it.position.longitude) }).takeIf { isRouteShown && around == null },
            legLabels = if (isRouteShown && isDayRoute) {
                plan?.route?.legs.orEmpty().mapNotNull { leg -> leg.toMarkerId?.let { it to durationText(leg.durationSeconds) } }.toMap().toImmutableMap()
            } else {
                emptyMap<String, UiText>().toImmutableMap()
            },
            isRouteAnimated = route.isAnimated,
            canFindBestOrder = canEdit && stops.size in MIN_BEST_ORDER_STOPS..MAX_BEST_ORDER_STOPS,
            isFindingBestOrder = route.isFindingBestOrder,
            around = around,
        )
    }

    private fun placeCard(): PlaceCardState? {
        val selection = model.selection as? Selection.Place ?: return null
        if (!selection.isCardShown) return null
        return placeDetails(selection)
    }

    private fun placeDetails(selection: Selection.Place) = PlaceCardState(
        place = selection.place,
        details = selection.details,
        address = selection.address?.address,
        add = copyAdd ?: dayNumber?.takeIf { canEdit }?.let(PinAdd::ToDay),
        routes = pinRoutes(selection.place.location),
        addedBy = selection.details?.addedBy?.let { AddedBy(it, isMe = it.id == myUserId) },
        images = placeImages(selection),
        inOtherTrips = isTripMap,
    )

    private fun stopCard(): StopCardState? {
        val selection = model.selection as? Selection.Stop ?: return null
        if (!selection.isCardShown) return null
        return stopDetails(selection)
    }

    private fun stopDetails(selection: Selection.Stop): StopCardState? {
        val stop = stops.firstOrNull { it.id == selection.markerId } ?: return null
        val place = stop.placeId?.let { model.stopPlaces[it] }
        val marker = days.getOrNull(activeIndex)?.markers?.firstOrNull { it.id == stop.id }
        val creatorId = marker?.createdById
        val maker = place?.addedBy
        return StopCardState(
            stop = stop,
            images = stopImages(stop, model.cardPhotos[PhotoOwner.Stop(stop.id)], place?.images.orEmpty()),
            place = place,
            canEdit = canEdit,
            canReport = role == TripRole.VIEWER,
            isTripOwner = role == TripRole.OWNER,
            routes = pinRoutes(GeoPoint(stop.position.latitude, stop.position.longitude)),
            canRoute = !isVisitor,
            add = copyAdd,
            // Both always show, whoever made the spot and whoever added the stop, the same person too (Shahin,
            // 2026-12-08: no line swapping while the place loads).
            addedBy = addedBy(creatorId, marker?.createdBy),
            spotBy = maker?.let { AddedBy(it, isMe = it.id == myUserId) },
            news = StopCardNews(
                comments = StopNews(stop.id, NewsKind.Comments) in model.news,
                photos = StopNews(stop.id, NewsKind.Photos) in model.news,
                hot = StopNews(stop.id, NewsKind.Hot) in model.news,
            ),
        )
    }

    /**
     * Who added a stop, shown once a trip has editors or the stop isn't the owner's (on a trip only its owner edits,
     * every stop would name the header's owner); nothing when the server names no one (a deleted account, a block).
     */
    private fun me(): UserSummary? = details?.members?.firstOrNull { it.user.id == myUserId }?.user ?: details?.trip?.owner?.takeIf { it.id == myUserId }

    private fun addedBy(creatorId: String?, creator: UserSummary?): AddedBy? {
        if (creatorId == null || (creatorId == details?.trip?.owner?.id && details?.members.orEmpty().none { it.role == TripRole.EDITOR })) return null
        return when {
            // Mine added a moment ago comes without me from the server yet: my face from the trip's people.
            creatorId == myUserId -> AddedBy(creator ?: me(), isMe = true)
            creator != null -> AddedBy(creator, isMe = false)
            else -> null
        }
    }

    private fun routeSummary() = route.summary(
        plan,
        alongTheWay,
        selectedPlaceId = (model.selection as? Selection.Place)?.place?.id,
        addToDayNumber = dayNumber?.takeIf { canEdit },
    ).let { if (isVisitor) it.copy(alongChips = persistentListOf()) else it }

    private fun pinRoutes(at: GeoPoint) = route.pinRoutes(at, hasLocation = model.location.current != null).copy(isAroundOn = model.around?.center == at)

    fun layers(): MapLayersState {
        val pins = model.pins.pins
        val alongIds = alongTheWay.mapTo(HashSet()) { it.place.id }
        // The route's ends: a stop keeps its own pin; a place's pin grows (Shahin, 2026-11-13); both stand in the route's
        // halo, as the stops of a day's route do (Shahin, 2026-11-16).
        val ends = route.endPlaces().map { (place, isStart) -> RouteEnd(place, isStart, stopAt(place)) }
        val endPlaces = ends.filter { it.stop == null }.associateBy { it.place.id }
        // Places tapped while routing stay pins until the route closes.
        val kept = route.kept.takeIf { route.isActive }.orEmpty().associateBy { it.id }
        // The places along the way show on the map too, also where the map's own pins leave them out, in their own color.
        // While a route shows, the other pins are dots, so the route, its two ends, the stops and the places along it stand out.
        val routeShows = routePoints.size > 1
        // Around a pin: its places in purple, clear while the rest dims, the map otherwise as it was (Shahin, 2026-11-21). The map's filter only leaves the places of the
        // kinds picked, in their own colours: they are the map's pins, not found ones (Shahin, 2026-11-17).
        val aroundPlaces = model.around?.result?.places.orEmpty().map { it.place }
        val highlighted = alongIds + aroundPlaces.map { it.id }
        val othersAreDots = routeShows
        // Hidden places come first: only the route's places stay, and the pin Around is around, then the route makes the
        // rest dots as always.
        val isRoutes = { id: String -> id in highlighted || id in endPlaces || id in kept || id == model.around?.pinPlaceId }
        // The map searched by name shows the places named so as full pins at every zoom, also while places are hidden or
        // a route or Around makes the rest dots: they are what was asked for (Shahin, 2026-11-17). The other pins stay
        // as they were, dimmed (Shahin, 2026-11-21).
        val isNamed = model.placeFilter.name != null
        // The addresses the keyboard's search listed, which aren't places of ours, as red pins too (Shahin, 2026-11-30).
        val addressPins = model.search?.addresses.orEmpty().takeIf { isNamed }.orEmpty().map { it.toAddressPlace() }.map { PlacePin(it, placePinSize(it, config)) }
        val visible = if (arePlacesOff) pins.filter { isRoutes(it.place.id) || (isNamed && it.isSearchResult) } else pins
        val shown = visible.mapTo(HashSet()) { it.place.id }
        val pinsShown = visible.map {
            when {
                it.place.id in endPlaces -> it.copy(size = SelectedPinSize, isAlongTheWay = false, isKept = true)
                // A tapped place stays purple when it is the route's or Around's (Around now shows over a route, Shahin 2026-11-21).
                it.place.id in kept -> it.copy(isAlongTheWay = it.place.id in highlighted, isKept = true)
                it.place.id in highlighted -> it.copy(isAlongTheWay = true)
                // The pin Around is around stays itself, kept on top of the places it found (Shahin 2026-11-17).
                it.place.id == model.around?.pinPlaceId -> it.copy(isKept = true)
                // A result: never a dot, red below.
                isNamed && it.isSearchResult -> it
                othersAreDots -> it.copy(isDot = true)
                else -> it
            }
        } +
            endPlaces.values.filter { it.place.id !in shown }.map { PlacePin(it.place, SelectedPinSize, isKept = true) } +
            kept.values.filter { it.id !in shown && it.id !in endPlaces }.map { PlacePin(it, placePinSize(it, config), isAlongTheWay = it.id in highlighted, isKept = true) } +
            alongTheWay.filter { it.place.id !in shown && it.place.id !in endPlaces && it.place.id !in kept }.map { it.toPin() } +
            aroundPlaces.filter { it.id !in shown && it.id !in alongIds && it.id !in kept }.map { PlacePin(it, placePinSize(it, config), isAlongTheWay = true) } +
            // The place Around is around, as itself, where the map's pins don't list it.
            listOfNotNull(model.around?.pinPlace?.takeIf { it.id !in shown && it.id !in alongIds && it.id !in endPlaces && it.id !in kept }?.let { PlacePin(it, placePinSize(it, config), isKept = true) }) +
            addressPins.filter { it.place.id !in shown && it.place.id !in endPlaces && it.place.id !in kept }
        // A place picked from the along-the-way or Around list keeps its photo on the map, as it shows in the list, also
        // where its pin there is a plain one (Shahin, 2026-11-17).
        val selectedId = (model.selection as? Selection.Place)?.place?.id
        // A result stays a red full pin whatever else it is now, a route's end, kept or along the way (Shahin,
        // 2026-11-19).
        val resultIds = if (isNamed) (pins.filter { it.isSearchResult } + addressPins).mapTo(HashSet()) { it.place.id } else emptySet()
        // The trip's stops on other days: their place pins show at once on a day switch, no fade (Shahin, 2026-12-14).
        val tripStopIds = days.flatMapTo(HashSet()) { day -> day.markers.map { it.placeId } }
        val placePins = pinsShown.map { pin ->
            val isResult = pin.place.id in resultIds
            // New spots are Spotlight's: a trip map never shows the flame badge, also on my own new spots (two worlds,
            // Shahin 2026-12-13).
            val place = if (isTripMap && pin.place.isNew) pin.place.copy(isNew = false) else pin.place
            pin.copy(place = place, photo = pin.photo || (pin.place.id == selectedId && pin.place.hasCover), isKept = pin.isKept || isResult, isSearchResult = isResult, isTripStop = pin.place.id in tripStopIds)
        }
        val endColor = route.travelMode.lineColor
        // Another day just opened: its tab and plan show at once, but the place pins are rebuilt for it a moment later
        // (MapPins.show). Until then the map keeps the stops and line of the day the pins were built for, so stops and
        // pins swap in the same frame: no empty spot, no pin growing for a frame (Shahin, 2026-12-14). With places off
        // or no pins built yet, the open day's.
        val pinsDay = days.firstOrNull { it.id == model.pins.dayId }?.takeIf { !arePlacesOff && model.pins.area != null && it.id != days.getOrNull(activeIndex)?.id }
        val mapStops = pinsDay?.markers?.mapIndexed { index, it -> it.toMapMarker(index + 1) } ?: stops
        val stopPath = mapStops.map { it.position }.takeIf { routePoints.isEmpty() && route.between == null }.orEmpty()
        return MapLayersState(
            stops = mapStops.toImmutableList(),
            placePins = placePins.toImmutableList(),
            pinDotBelowZoom = config.pinDotBelowZoom,
            pinGrowAllFromZoom = config.pinGrowAllFromZoom,
            placeClusters = model.pins.clusters.takeUnless { arePlacesOff }.orEmpty().toImmutableList(),
            // A place from search knows no cover image, so its pin's place draws it, photo included.
            selectedPlace = when (val selection = model.selection) {
                is Selection.Place -> selection.place.let { place -> placePins.firstOrNull { it.place.id == place.id }?.place ?: place }
                // A new spot's pin shows the kind of place picked for it from the long tap on.
                is Selection.NewSpot -> MapPlace(
                    id = "",
                    name = "",
                    category = selection.category,
                    location = GeoPoint(selection.location.latitude, selection.location.longitude),
                    isTripinly = false,
                    hotCount = 0,
                    prominence = 0,
                )
                else -> null
            },
            // A real route in its way of travelling's color, or else the stops joined in order.
            line = when {
                routePoints.size > 1 && route.planMode == TravelMode.Transit ->
                    transitLine(routePoints, plan?.route?.legs.orEmpty().flatMap { it.steps }, route.planStops.map { Coordinates(it.lat, it.lng) })
                routePoints.size > 1 -> routeLine(routePoints, route.planStops.map { Coordinates(it.lat, it.lng) }, route.planMode)
                stopPath.size > 1 -> stopPathShape(stopPath)
                else -> null
            },
            isMyLocationEnabled = model.location.permission == LocationPermission.Granted,
            routeEnds = ends.map { end ->
                val size = end.stop?.let { if (it.coverPhotoId != null) COVER_PIN_SIZE else PIN_SIZE } ?: SelectedPinSize
                RouteEndMark(end.place.location, size, endColor)
            }.toImmutableList(),
            stopHalo = route.planMode.lineColor.takeIf { routeShows && route.isDayRouteShown && route.between == null },
            isAroundShown = model.around != null,
            // Its results stand out, like Google Maps': everything else goes see-through (Shahin, 2026-11-19).
            isSearchShown = isNamed,
            selectedStopId = (model.selection as? Selection.Stop)?.markerId,
            aroundIds = model.around?.let { around ->
                val center = Coordinates(around.center.lat, around.center.lng)
                (aroundPlaces.map { it.id } + listOfNotNull(around.pinPlaceId) + stops.filter { it.position == center }.map { it.id }).toImmutableSet()
            } ?: persistentSetOf(),
        )
    }

    /** One end of the route on the map: a stop's ([stop]) or a place's. */
    private class RouteEnd(val place: MapPlace, val isStart: Boolean, val stop: MapMarker?)

    /** The open day's stop a route's [end] stands for: a stop is an end as its place, or as itself. */
    private fun stopAt(end: MapPlace): MapMarker? = stops.firstOrNull { (it.placeId ?: it.id) == end.id }

    private val MapPlace.hasCover get() = coverImageId != null && coverThumbUrl != null

    private fun AlongTheWayPlace.toPin() = PlacePin(place, placePinSize(place, config), isAlongTheWay = true)

    /** Opened from the details, while they're still there to go back to. */
    private val Sheet.fromOpenDetails get() = fromDetails && model.selection != null

    private fun sheet(): MapSheet? = when (val sheet = model.sheet) {
        is Sheet.StopPhotos -> stops.firstOrNull { it.id == sheet.markerId }?.let {
            MapSheet.StopPhotos(it, canEdit, sheet.fromOpenDetails, isTripPublic = details?.trip?.visibility == TripVisibility.PUBLIC, isTripOwner = role == TripRole.OWNER)
        }
        is Sheet.PlacePhotos -> MapSheet.PlacePhotos(sheet.place, sheet.fromOpenDetails, canAdd = sheet.canAdd)
        is Sheet.StopComments -> stops.firstOrNull { it.id == sheet.markerId }?.let { MapSheet.StopComments(it, mentionable(), sheet.fromOpenDetails) }
        is Sheet.SpotComments -> MapSheet.SpotComments(sheet.placeId, sheet.name, sheet.fromOpenDetails)
        Sheet.Members -> MapSheet.Members
        Sheet.TransitSteps -> transitSteps()
        Sheet.TransitHandOff -> transitHandOff()
        // The days go back to the trips, the trips to the details they were opened from.
        is Sheet.AddToTrip -> MapSheet.AddToTrip(sheet.toState(stops), hasBack = sheet.trip != null || sheet.fromOpenDetails)
        is Sheet.SimilarSpots -> {
            // Where the spot is: the one renamed, made, or put on Spotlight (the place or stop selected).
            val from = sheet.rename?.form?.location ?: when (val selection = model.selection) {
                is Selection.NewSpot -> selection.location.let { GeoPoint(it.latitude, it.longitude) }
                is Selection.Place -> selection.place.location
                is Selection.Stop -> stops.firstOrNull { it.id == selection.markerId }?.position?.let { GeoPoint(it.latitude, it.longitude) }
                null -> null
            }
            MapSheet.SimilarSpots(
                sheet.matches.map { SimilarSpotRow(it, from?.let { at -> distanceText(at.metersTo(it.place.location)) }) }.toImmutableList(),
                isRename = sheet.rename != null || sheet.publishing != null,
            )
        }
        is Sheet.SpotTrips -> MapSheet.SpotTrips(sheet.placeId, sheet.count, sheet.tripId, sheet.fromOpenDetails)
        is Sheet.EditSpot -> MapSheet.EditSpot(sheet.form.toState(), hasBack = sheet.fromOpenDetails)
        is Sheet.Details -> when (val selection = model.selection) {
            is Selection.Stop -> stopDetails(selection)?.let { MapSheet.StopDetails(it) }
            is Selection.Place -> MapSheet.PlaceDetails(placeDetails(selection))
            is Selection.NewSpot, null -> null
        }
        null -> placeImage()
    }

    /** The public transport route step by step, from A to B or from stop to stop of the day. */
    private fun transitSteps(): MapSheet? {
        val transit = plan?.route?.takeIf { route.planMode == TravelMode.Transit && it.legs.any { leg -> leg.steps.isNotEmpty() } } ?: return null
        val between = route.between
        val stopEnd = { id: String? -> id?.let { stops.firstOrNull { stop -> stop.id == it } }?.let { TransitEnd(it.title, it.transitIcon()) } }
        val placeEnd = { place: MapPlace, label: UiText? ->
            TransitEnd(label ?: UiText.Server(place.name), stopAt(place)?.transitIcon() ?: place.transitIcon())
        }
        val rows = transitStepRows(
            legs = transit.legs,
            fromEnd = { leg -> stopEnd(leg.fromMarkerId) ?: between?.let { placeEnd(it.from, it.fromLabel) } },
            toEnd = { leg -> stopEnd(leg.toMarkerId) ?: between?.let { placeEnd(it.to, it.toLabel) } },
        )
        val (title, subtitle) = transitStepsHeader(transit)
        return MapSheet.TransitSteps(title, subtitle, rows.toImmutableList(), transit.isTypicalTimes, plan.attribution)
    }

    /** The open day's legs, stop to stop, each handed over to Google Maps; none while ours has a route. */
    private fun transitHandOff(): MapSheet? {
        if (route.transitNote == null || stops.size < 2) return null
        val legs = stops.zipWithNext { from, to ->
            TransitHandOffLeg("${from.id}>${to.id}", TransitEnd(from.title, from.transitIcon()), TransitEnd(to.title, to.transitIcon()), TransitDirections(GeoPoint(from.position.latitude, from.position.longitude), GeoPoint(to.position.latitude, to.position.longitude)))
        }
        return MapSheet.TransitHandOff(legs.toImmutableList())
    }

    /** A stop's circle in the steps: its cover photo, or its kind of place, with its number. */
    private fun MapMarker.transitIcon() = TransitPlaceIcon(coverPhotoId, coverThumbUrl, category, stopNumber = orderNumber)

    /** A place's circle in the steps: its image, or its kind of place; where I am has my location's mark. */
    private fun MapPlace.transitIcon() =
        if (id == MY_LOCATION_ID) TransitPlaceIcon(isMyLocation = true) else TransitPlaceIcon(coverImageId, coverThumbUrl, category)

    /** The trip's owner and members but me: the people my comment can @mention. */
    /** Who a comment can @mention: the trip's people but me, and my friends on a public trip (never on a private one). */
    private fun mentionable() = Mentionable(
        people = (listOfNotNull(details?.trip?.owner) + details?.members.orEmpty().map { it.user }).distinctBy { it.id }.filter { it.id != myUserId },
        withFriends = details?.trip?.visibility == TripVisibility.PUBLIC,
    )

    /** A card image opens in the place's photo viewer, so its heart is the same like as in the Photos sheet. */
    private fun placeImage(): MapSheet? {
        val selection = model.selection as? Selection.Place ?: return null
        val image = selection.imageIndex?.let { placeImages(selection)?.getOrNull(it) } ?: return null
        return MapSheet.PlaceImage(selection.place.id, image.id)
    }

    /** "Report Benchie": the spot or trip by name; a stop, photo or comment by what it is. */
    private fun reportedName(report: Dialog.Report): String? = when (report.target) {
        ReportTarget.Place -> (model.selection as? Selection.Place)?.place?.takeIf { it.id == report.id }?.name
        ReportTarget.Trip -> details?.trip?.name
        else -> null
    }

    /** The open day has a stop at a spot I made: the spot stays in my Spots, and the day's dialogs say so. */
    private fun dayHasMySpots(): Boolean = myUserId != null && days.getOrNull(activeIndex)?.markers.orEmpty().any { it.spotMadeById == myUserId && !it.spotPrivate }

    private fun dialog(): MapDialog? = when (val dialog = model.dialog) {
        Dialog.LeaveTrip -> MapDialog.LeaveTrip(details?.trip?.name.orEmpty(), isPublic = details?.trip?.visibility == TripVisibility.PUBLIC)
        Dialog.ClearDay -> MapDialog.ClearDay(dayNumber ?: 1, stops.size, hasMySpots = dayHasMySpots())
        Dialog.DeleteDay -> MapDialog.DeleteDay(dayNumber ?: 1, stops.size, hasMySpots = dayHasMySpots())
        is Dialog.DeleteOthersStop -> stops.firstOrNull { it.id == dialog.markerId }?.let { MapDialog.DeleteOthersStop(it.title) }
        is Dialog.DeleteMyStop -> MapDialog.DeleteMyStop(dialog.spotName, dialog.isPublic, dialog.spotGoes)
        is Dialog.OthersContent -> MapDialog.DeleteOthersContent(dialog.message)
        is Dialog.Report -> MapDialog.Report(dialog.isSending, dialog.details, dialog.target, name = reportedName(dialog))
        is Dialog.Location -> MapDialog.Location(dialog.prompt)
        is Dialog.BestOrder -> MapDialog.BestOrder(
            BestOrderPreview(
                stops = dialog.order.markerIds.mapNotNull { id -> stops.firstOrNull { it.id == id } }.toImmutableList(),
                byTravelTime = dialog.order.byTravelTime,
                savedMinutes = dialog.order.savedMinutes,
            ),
        )
        Dialog.LeaveAt -> route.leaveAtTime().let { time ->
            MapDialog.LeaveAt(time.hour, time.minute, isArriveBy = route.transitPick?.isArriveBy == true && route.between != null, canArriveBy = route.between != null)
        }
        is Dialog.PutOnSpotlight -> MapDialog.PutOnSpotlight(dialog.name, dialog.days, dialog.isPrivateTrip, dialog.isSending)
        is Dialog.LeaveSpot -> MapDialog.LeaveSpot(dialog.name, dialog.isLeaving)
        Dialog.SaveSpotChanges -> MapDialog.SaveSpotChanges
        is Dialog.DeleteSpot -> MapDialog.DeleteSpot(dialog.name, dialog.keepsStops, dialog.isLocked, dialog.isDeleting)
        null -> null
    }

    /** Edit spot's fields as its sheet shows them: the kinds people can pick and the fields its state lets me change. */
    private fun SpotForm.toState(): EditSpotState =
        EditSpotState(
            name = name,
            categories = if (SpotField.CATEGORY in editable) config.placeKinds.forSpots.map { it.category }.toImmutableList() else persistentListOf(category),
            category = category,
            description = description,
            descriptionMaxChars = config.spotDescriptionMaxChars,
            canEditName = SpotField.NAME in editable,
            canEditCategory = SpotField.CATEGORY in editable,
            canEditDescription = SpotField.DESCRIPTION in editable,
            isSaving = isSaving,
        )

    /**
     * A stop's images: its cover first, then the rest of its Photos sheet's ready photos ([gallery]: its trip album, its
     * place's public album, then its Commons images), or its place's images until those are loaded. A cover found in
     * neither is shown from its thumbnail, the only size the stop knows. The card's count is all of them.
     */
    private fun stopImages(stop: MapMarker, gallery: List<Photo>?, placeImages: List<PlaceImage>): List<PlaceImage> {
        val shown = gallery?.readyImages() ?: placeImages
        val coverId = stop.coverPhotoId ?: return shown
        val cover = (shown + placeImages).firstOrNull { it.id == coverId }
            ?: PlaceImage(coverId, PlaceImageSource.Trip, thumbUrl = stop.coverThumbUrl, displayUrl = null, width = null, height = null, credit = null)
        return listOf(cover) + shown.filter { it.id != coverId }
    }

    /**
     * What a place's card swipes through: its gallery, the same photos as its Photos sheet (Shahin, 2026-11-14), or its
     * own images until the gallery is loaded (null while those load too); none for an address from search.
     */
    private fun placeImages(selection: Selection.Place): List<PlaceImage>? = when {
        selection.address != null -> emptyList()
        else -> model.cardPhotos[PhotoOwner.Place(selection.place.id)]?.readyImages() ?: selection.details?.images
    }

    private fun List<Photo>.readyImages() = filter { it.status == PhotoStatus.Ready }.map { it.toPlaceImage() }

    private fun Photo.toPlaceImage() = PlaceImage(
        id = id,
        source = if (credit != null) PlaceImageSource.Commons else PlaceImageSource.Trip,
        thumbUrl = thumbUrl,
        displayUrl = displayUrl,
        width = width,
        height = height,
        credit = credit,
        uploader = uploader,
    )

    /**
     * [orderNumber] is the place in the day's list, which stays 1, 2, 3 while a delete waits for the reload.
     * Only the stop's creator and the trip's owner may delete it.
     */
    private fun TripMarker.toMapMarker(orderNumber: Int) = MapMarker(
        id = id,
        position = Coordinates(location.lat, location.lng),
        title = UiText.Server(name),
        orderNumber = orderNumber,
        category = category,
        snippet = time,
        coverPhotoId = coverPhotoId,
        coverThumbUrl = coverThumbUrl,
        photoCount = photoCount,
        hotCount = hotCount,
        hotByMe = hotByMe,
        showsHot = showsHot,
        canMarkHot = canMarkHot,
        commentCount = commentCount,
        placeId = placeId,
        canDelete = role == TripRole.OWNER || (canEdit && myUserId != null && createdById == myUserId),
        isNew = id in markedStopIds,
        isNaming = name.isBlank() && id in model.namingStopIds,
        isRemoving = id in model.removingStopIds,
        // The globe is for the trip's people only, never a visitor (Shahin, 2026-11-30); the server sends it only on a
        // trip the spot's maker is on. My spot's own answer is newer than the trip's: Take off showed "On the map for
        // everyone" until the trip reloaded (Shahin, 2026-11-30).
        spotOnMap = canEdit && (model.stopPlaces[placeId]?.mySpot?.isOnMap ?: spotOnMap),
        spotHidden = spotHidden,
        canBecomeSpot = canBecomeSpot,
        hidden = hidden,
    )

    private companion object {
        /** With two stops there's only one order (the first stays first); the server orders up to 25. */
        const val MIN_BEST_ORDER_STOPS = 3
        const val MAX_BEST_ORDER_STOPS = 25
    }
}

/** The trip card shows at most this many members' faces; the rest as "and 2 more". */
private const val TRIP_CARD_FACES = 3

/** Metres along the earth's surface (haversine), for "2.3 km" on a search result. */
internal fun GeoPoint.metersTo(other: GeoPoint): Int {
    fun rad(degrees: Double) = degrees * PI / 180
    val dLat = rad(other.lat - lat)
    val dLng = rad(other.lng - lng)
    val h = sin(dLat / 2).let { it * it } + cos(rad(lat)) * cos(rad(other.lat)) * sin(dLng / 2).let { it * it }
    return (2 * EARTH_RADIUS_METERS * asin(sqrt(h))).toInt()
}

private const val EARTH_RADIUS_METERS = 6_371_000.0
