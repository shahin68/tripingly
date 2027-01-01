package com.pindover.core.data.trips

import com.pindover.core.data.places.toHidden
import com.pindover.core.model.place.GeoBounds
import com.pindover.core.model.place.PlaceCategory
import com.pindover.core.model.account.TripVisibility
import com.pindover.core.model.trip.Destination
import com.pindover.core.model.trip.GeoPoint
import com.pindover.core.model.trip.InvitePreview
import com.pindover.core.model.trip.JoinRequest
import com.pindover.core.model.trip.JoinRequestStatus
import com.pindover.core.model.trip.Trip
import com.pindover.core.model.trip.TripDay
import com.pindover.core.model.trip.TripDetails
import com.pindover.core.model.trip.TripInvite
import com.pindover.core.model.trip.TripMarker
import com.pindover.core.model.trip.TripMember
import com.pindover.core.model.trip.TripRole
import com.pindover.core.model.trip.ProfilePhoto
import com.pindover.core.model.trip.UserSummary
import com.pindover.core.network.model.DestinationDto
import com.pindover.core.network.model.InviteDto
import com.pindover.core.network.model.InvitePreviewDto
import com.pindover.core.network.model.JoinRequestDto
import com.pindover.core.network.model.LocationDto
import com.pindover.core.network.model.MarkerDto
import com.pindover.core.network.model.TripDayDto
import com.pindover.core.network.model.TripDestinationDto
import com.pindover.core.network.model.TripDto
import com.pindover.core.network.model.TripMemberDto
import com.pindover.core.network.model.TripSummaryDto
import com.pindover.core.network.model.UserSummaryDto
import kotlinx.datetime.LocalDate
import kotlin.time.Instant

internal fun TripSummaryDto.toTrip() = Trip(
    id = id,
    name = title,
    startDate = startDate.toLocalDateOrNull(),
    endDate = endDate.toLocalDateOrNull(),
    daysLocked = daysLocked == true,
    visibility = visibility.toVisibility(),
    role = when (role) {
        TripSummaryDto.Role.OWNER -> TripRole.OWNER
        TripSummaryDto.Role.EDITOR -> TripRole.EDITOR
        TripSummaryDto.Role.VIEWER -> TripRole.VIEWER
    },
    owner = owner.toUser(),
    coverPhotoId = coverPhotoId,
    coverThumbUrl = coverThumbUrl,
    coverCardUrl = coverCardUrl,
    dayCount = dayCount.toInt(),
    markerCount = markerCount.toInt(),
    editorCount = editorCount.toInt(),
    hasMySpots = hasMySpots == true,
    savedByMe = savedByMe,
    createdAt = createdAt.toInstant(),
    updatedAt = updatedAt.toInstant(),
    hidden = hidden?.toHidden(),
)

private fun TripSummaryDto.Visibility.toVisibility() = when (this) {
    TripSummaryDto.Visibility.PUBLIC -> TripVisibility.PUBLIC
    TripSummaryDto.Visibility.PRIVATE -> TripVisibility.PRIVATE
}

internal fun TripDto.toDetails(): TripDetails {
    val days = days.map { it.toDay() }.sortedBy { it.position }
    val markers = days.flatMap { it.markers }
    return TripDetails(
        trip = Trip(
            id = id,
            name = title,
            startDate = startDate.toLocalDateOrNull(),
            endDate = endDate.toLocalDateOrNull(),
            daysLocked = daysLocked == true,
            visibility = when (visibility) {
                TripDto.Visibility.PUBLIC -> TripVisibility.PUBLIC
                TripDto.Visibility.PRIVATE -> TripVisibility.PRIVATE
            },
            role = when (myRole) {
                TripDto.MyRole.OWNER -> TripRole.OWNER
                TripDto.MyRole.EDITOR -> TripRole.EDITOR
                TripDto.MyRole.VIEWER -> TripRole.VIEWER
            },
            owner = owner.toUser(),
            coverPhotoId = coverPhotoId,
            coverThumbUrl = coverThumbUrl,
            dayCount = days.size,
            markerCount = markers.size,
            editorCount = members.count { it.role == TripMemberDto.Role.EDITOR },
            savedByMe = savedByMe,
            createdAt = createdAt.toInstant(),
            updatedAt = updatedAt.toInstant(),
            hidden = hidden?.toHidden(),
        ),
        days = days,
        members = members.map { it.toMember() },
        myJoinRequest = when (myJoinRequest) {
            TripDto.MyJoinRequest.PENDING -> JoinRequestStatus.PENDING
            TripDto.MyJoinRequest.DECLINED -> JoinRequestStatus.DECLINED
            null -> null
        },
        pendingJoinRequestCount = pendingJoinRequestCount.toInt(),
        destination = destination?.toDestination(),
        likeCount = likeCount.toInt(),
        likedByMe = likedByMe,
        saveCount = saveCount.toInt(),
    )
}

internal fun TripDayDto.toDay() = TripDay(
    id = id,
    position = position.toInt(),
    date = date.toLocalDateOrNull(),
    markers = markers.map { it.toMarker() }.sortedBy { it.position },
)

internal fun MarkerDto.toMarker() = TripMarker(
    id = id,
    tripId = tripId,
    dayId = dayId,
    placeId = placeId,
    name = name,
    category = category?.let(::PlaceCategory),
    location = location.toGeoPoint(),
    time = time,
    position = position.toInt(),
    coverPhotoId = coverPhotoId,
    coverThumbUrl = coverThumbUrl,
    photoCount = photoCount.toInt(),
    hotCount = hotCount.toInt(),
    hotByMe = hotByMe,
    // A server from before showsHot: only a button showed the flame.
    showsHot = showsHot ?: canMarkHot,
    canMarkHot = canMarkHot,
    commentCount = commentCount.toInt(),
    createdById = createdBy?.id,
    createdBy = createdBy?.toUser(),
    spotOnMap = spotOnMap == true,
    spotHidden = spotHidden == true,
    spotPrivate = spotPrivate == true,
    canBecomeSpot = canBecomeSpot == true,
    spotMadeById = spotMadeById,
    spotPhotoCount = spotPhotoCount?.toInt() ?: 0,
    hidden = hidden?.toHidden(),
)

internal fun TripDestinationDto.toDestination() = Destination(
    name = name,
    location = location.toGeoPoint(),
    view = view?.let { GeoBounds(south = it.south, west = it.west, north = it.north, east = it.east) },
)

internal fun Destination.toDto() = DestinationDto(name = name, location = location.toDto())

internal fun LocationDto.toGeoPoint() = GeoPoint(lat = lat, lng = lng)

internal fun GeoPoint.toDto() = LocationDto(lat = lat, lng = lng)

private fun TripMemberDto.toMember() = TripMember(
    user = user.toUser(),
    role = if (role == TripMemberDto.Role.OWNER) TripRole.OWNER else TripRole.EDITOR,
)

internal fun JoinRequestDto.toJoinRequest() = JoinRequest(
    id = id,
    tripId = tripId,
    user = user.toUser(),
    createdAt = createdAt.toInstant(),
)

internal fun UserSummaryDto.toUser() =
    UserSummary(
        id = id,
        username = username,
        displayName = displayName,
        photo = profilePhotoOf(avatarPhotoId, avatarThumbUrl),
        trusted = trusted == true,
    )

/** Both or nothing: a photo id without its URL can't be shown. */
internal fun profilePhotoOf(id: String?, thumbUrl: String?): ProfilePhoto? =
    if (id != null && thumbUrl != null) ProfilePhoto(id, thumbUrl) else null

internal fun InviteDto.toInvite() = TripInvite(id = id, url = url, expiresAt = expiresAt.toInstant())

internal fun InvitePreviewDto.toPreview() = InvitePreview(
    tripId = tripId,
    tripName = title,
    owner = owner.toUser(),
    startDate = startDate.toLocalDateOrNull(),
    endDate = endDate.toLocalDateOrNull(),
    expiresAt = expiresAt.toInstant(),
    alreadyMember = alreadyMember,
)

private fun String?.toLocalDateOrNull(): LocalDate? = this?.let { runCatching { LocalDate.parse(it) }.getOrNull() }

internal fun String.toInstant(): Instant = runCatching { Instant.parse(this) }.getOrDefault(Instant.DISTANT_PAST)
