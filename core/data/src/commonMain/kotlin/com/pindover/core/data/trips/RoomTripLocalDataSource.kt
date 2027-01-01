package com.pindover.core.data.trips

import com.pindover.core.database.dao.TripDao
import com.pindover.core.database.entity.DayWithMarkers
import com.pindover.core.database.entity.DestinationView
import com.pindover.core.database.entity.MarkerEntity
import com.pindover.core.database.entity.TripDayEntity
import com.pindover.core.database.entity.TripEntity
import com.pindover.core.database.entity.TripMemberEntity
import com.pindover.core.database.entity.TripWithDetails
import com.pindover.core.model.place.AppealStatus
import com.pindover.core.model.place.GeoBounds
import com.pindover.core.model.place.HiddenInfo
import com.pindover.core.model.account.TripVisibility
import com.pindover.core.model.place.PlaceCategory
import com.pindover.core.model.trip.Destination
import com.pindover.core.model.trip.GeoPoint
import com.pindover.core.model.trip.JoinRequestStatus
import com.pindover.core.model.trip.Trip
import com.pindover.core.model.trip.TripDay
import com.pindover.core.model.trip.TripDetails
import com.pindover.core.model.trip.TripMarker
import com.pindover.core.model.trip.TripMember
import com.pindover.core.model.trip.TripRole
import com.pindover.core.model.trip.UserSummary
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.datetime.LocalDate
import kotlin.time.Instant

internal class RoomTripLocalDataSource(
    private val dao: TripDao,
    /** Who is signed in: a trip's details say whether a stop of it is at a spot I made. */
    private val currentUserId: () -> String? = { null },
) : TripLocalDataSource {

    override fun observeMyTrips(): Flow<List<Trip>> =
        dao.observeMyTrips().map { trips -> trips.map { it.toTrip() } }

    override fun observeTrip(tripId: String): Flow<TripDetails?> =
        dao.observeTrip(tripId).map { it?.toDetails() }

    override suspend fun trip(tripId: String): TripDetails? = observeTrip(tripId).first()

    override suspend fun replaceMyTrips(trips: List<Trip>) {
        dao.replaceMyTrips(trips.map { it.toEntity() })
    }

    override suspend fun saveTrip(details: TripDetails) {
        val me = currentUserId()
        val trip = details.trip.copy(hasMySpots = me != null && details.days.any { day -> day.markers.any { it.spotMadeById == me && !it.spotPrivate } })
        dao.replaceTrip(
            trip = trip.toEntity(details),
            days = details.days.map { TripDayEntity(it.id, trip.id, it.position, it.date?.toString()) },
            markers = details.days.flatMap { day -> day.markers.map { it.toEntity() } },
            members = details.members.mapIndexed { index, member ->
                TripMemberEntity(
                    tripId = trip.id,
                    userId = member.user.id,
                    username = member.user.username,
                    displayName = member.user.displayName,
                    photoId = member.user.photo?.id,
                    photoUrl = member.user.photo?.thumbUrl,
                    trusted = member.user.trusted,
                    role = member.role.wireName,
                    position = index,
                )
            },
        )
    }

    override suspend fun deleteTrip(tripId: String) = dao.deleteTrip(tripId)

    override suspend fun saveSavedByMe(trip: Trip, saved: Boolean) = dao.saveSavedByMe(trip.toEntity(), saved)

    override suspend fun saveMyJoinRequest(tripId: String, status: JoinRequestStatus?) =
        dao.updateMyJoinRequest(tripId, status?.name?.lowercase())

    override suspend fun removePendingJoinRequest(tripId: String) = dao.decrementPendingJoinRequests(tripId)

    override suspend fun saveMarkers(markers: List<TripMarker>) = dao.saveMarkers(markers.map { it.toEntity() })

    override suspend fun savePlaceOfMarker(marker: TripMarker) = with(marker) {
        dao.updateMarkerPlace(id, placeId, name, category?.key, coverPhotoId, coverThumbUrl, hotCount, hotByMe, showsHot, canMarkHot, spotOnMap, spotHidden, spotPrivate, canBecomeSpot, spotMadeById, spotPhotoCount)
    }

    override suspend fun tripIdOfMarker(markerId: String): String? = dao.marker(markerId)?.tripId

    override suspend fun marker(markerId: String): TripMarker? = dao.marker(markerId)?.toMarker()

    override suspend fun markerAtPlace(placeId: String): TripMarker? = dao.markerAtPlace(placeId)?.toMarker()

    override suspend fun savePlaceHot(placeId: String, hotCount: Int, hotByMe: Boolean?) {
        if (hotByMe == null) dao.updatePlaceHotCount(placeId, hotCount) else dao.updatePlaceHot(placeId, hotCount, hotByMe)
    }

    override suspend fun saveTripLike(tripId: String, liked: Boolean, likeCount: Int) = dao.updateTripLike(tripId, liked, likeCount)

    override suspend fun addToCommentCount(markerId: String, delta: Int) = dao.addToMarkerCommentCount(markerId, delta)

    override suspend fun saveCommentCount(markerId: String, count: Int) = dao.updateMarkerCommentCount(markerId, count)

    override suspend fun deleteMarkers(markerIds: List<String>) = dao.removeMarkers(markerIds)

    override suspend fun reorderMarkers(markerIds: List<String>) = dao.reorderMarkers(markerIds)

    override suspend fun clear() = dao.deleteAll()

    /** Without [details] (a list entry), what only the trip itself says stays empty. */
    private fun Trip.toEntity(details: TripDetails? = null) = TripEntity(
        id = id,
        name = name,
        startDate = startDate?.toString(),
        endDate = endDate?.toString(),
        daysLocked = daysLocked,
        visibility = visibility.wireName,
        role = role.wireName,
        ownerId = owner.id,
        ownerUsername = owner.username,
        ownerDisplayName = owner.displayName,
        ownerPhotoId = owner.photo?.id,
        ownerPhotoUrl = owner.photo?.thumbUrl,
        ownerTrusted = owner.trusted,
        coverPhotoId = coverPhotoId,
        coverThumbUrl = coverThumbUrl,
        dayCount = dayCount,
        markerCount = markerCount,
        editorCount = editorCount,
        hasMySpots = hasMySpots,
        createdAt = createdAt.toEpochMilliseconds(),
        updatedAt = updatedAt.toEpochMilliseconds(),
        savedByMe = savedByMe,
        myJoinRequest = details?.myJoinRequest?.name?.lowercase(),
        pendingJoinRequestCount = details?.pendingJoinRequestCount ?: 0,
        destinationName = details?.destination?.name,
        destinationLat = details?.destination?.location?.lat,
        destinationLng = details?.destination?.location?.lng,
        destinationView = details?.destination?.view?.let { DestinationView(it.south, it.west, it.north, it.east) },
        likeCount = details?.likeCount ?: 0,
        likedByMe = details?.likedByMe ?: false,
        saveCount = details?.saveCount ?: 0,
        isHidden = hidden != null,
        hiddenReason = hidden?.reason,
        hiddenAppeal = hidden?.appeal?.name?.lowercase(),
    )
}

internal fun TripEntity.toTrip() = Trip(
    id = id,
    name = name,
    startDate = startDate?.let(LocalDate::parse),
    endDate = endDate?.let(LocalDate::parse),
    daysLocked = daysLocked,
    visibility = if (visibility == "private") TripVisibility.PRIVATE else TripVisibility.PUBLIC,
    role = tripRoleOf(role),
    owner = UserSummary(ownerId, ownerUsername, ownerDisplayName, profilePhotoOf(ownerPhotoId, ownerPhotoUrl), ownerTrusted),
    coverPhotoId = coverPhotoId,
    coverThumbUrl = coverThumbUrl,
    dayCount = dayCount,
    markerCount = markerCount,
    editorCount = editorCount,
    hasMySpots = hasMySpots,
    savedByMe = savedByMe,
    createdAt = Instant.fromEpochMilliseconds(createdAt),
    updatedAt = Instant.fromEpochMilliseconds(updatedAt),
    hidden = hiddenOf(isHidden, hiddenReason, hiddenAppeal),
)

/** A cached hidden mark back: null unless [isHidden]; an appeal name the app doesn't know reads as none. */
private fun hiddenOf(isHidden: Boolean, reason: String?, appeal: String?): HiddenInfo? =
    if (!isHidden) null else HiddenInfo(reason, AppealStatus.entries.firstOrNull { it.name.equals(appeal, ignoreCase = true) })

private fun TripWithDetails.toDetails() = TripDetails(
    trip = trip.toTrip(),
    days = days.sortedBy { it.day.position }.map { it.toDay() },
    members = members.sortedBy { it.position }.map {
        TripMember(UserSummary(it.userId, it.username, it.displayName, profilePhotoOf(it.photoId, it.photoUrl), it.trusted), tripRoleOf(it.role))
    },
    myJoinRequest = when (trip.myJoinRequest) {
        "pending" -> JoinRequestStatus.PENDING
        "declined" -> JoinRequestStatus.DECLINED
        else -> null
    },
    pendingJoinRequestCount = trip.pendingJoinRequestCount,
    destination = trip.destinationName?.let { name ->
        Destination(
            name = name,
            location = GeoPoint(trip.destinationLat ?: 0.0, trip.destinationLng ?: 0.0),
            view = trip.destinationView?.let { GeoBounds(it.south, it.west, it.north, it.east) },
        )
    },
    likeCount = trip.likeCount,
    likedByMe = trip.likedByMe,
    saveCount = trip.saveCount,
)

private fun DayWithMarkers.toDay() = TripDay(
    id = day.id,
    position = day.position,
    date = day.date?.let(LocalDate::parse),
    markers = markers.sortedBy { it.position }.map { it.toMarker() },
)

private fun MarkerEntity.toMarker() = TripMarker(
    id = id,
    tripId = tripId,
    dayId = dayId,
    placeId = placeId,
    name = name,
    // Rows cached before 2026-11-23 hold the old enum name (`FastFood`): the same key in camel case.
    category = category?.let { PlaceCategory(it.replace(CamelHump, "_").lowercase()) },
    location = GeoPoint(lat, lng),
    time = time,
    position = position,
    coverPhotoId = coverPhotoId,
    coverThumbUrl = coverThumbUrl,
    photoCount = photoCount,
    hotCount = hotCount,
    hotByMe = hotByMe,
    showsHot = showsHot,
    canMarkHot = canMarkHot,
    commentCount = commentCount,
    createdById = createdById,
    createdBy = createdById?.let { id ->
        UserSummary(id, creatorUsername ?: return@let null, creatorDisplayName.orEmpty(), profilePhotoOf(creatorPhotoId, creatorPhotoUrl), creatorTrusted)
    },
    spotOnMap = spotOnMap,
    spotHidden = spotHidden,
    spotPrivate = spotPrivate,
    canBecomeSpot = canBecomeSpot,
    spotMadeById = spotMadeById,
    spotPhotoCount = spotPhotoCount,
    hidden = hiddenOf(isHidden, hiddenReason, hiddenAppeal),
)

private fun TripMarker.toEntity() = MarkerEntity(
    id = id,
    tripId = tripId,
    dayId = dayId,
    placeId = placeId,
    name = name,
    category = category?.key,
    lat = location.lat,
    lng = location.lng,
    time = time,
    position = position,
    coverPhotoId = coverPhotoId,
    coverThumbUrl = coverThumbUrl,
    photoCount = photoCount,
    hotCount = hotCount,
    hotByMe = hotByMe,
    showsHot = showsHot,
    canMarkHot = canMarkHot,
    commentCount = commentCount,
    createdById = createdById,
    creatorUsername = createdBy?.username,
    creatorDisplayName = createdBy?.displayName,
    creatorPhotoId = createdBy?.photo?.id,
    creatorPhotoUrl = createdBy?.photo?.thumbUrl,
    creatorTrusted = createdBy?.trusted == true,
    spotOnMap = spotOnMap,
    spotHidden = spotHidden,
    spotPrivate = spotPrivate,
    canBecomeSpot = canBecomeSpot,
    spotMadeById = spotMadeById,
    spotPhotoCount = spotPhotoCount,
    isHidden = hidden != null,
    hiddenReason = hidden?.reason,
    hiddenAppeal = hidden?.appeal?.name?.lowercase(),
)

internal val TripRole.wireName: String get() = name.lowercase()
internal val TripVisibility.wireName: String get() = name.lowercase()

internal fun tripRoleOf(wireName: String): TripRole = when (wireName) {
    "owner" -> TripRole.OWNER
    "editor" -> TripRole.EDITOR
    else -> TripRole.VIEWER
}

private val CamelHump = Regex("(?<=[a-z])(?=[A-Z])")
