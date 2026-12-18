package com.falcon.tripingly.core.data.social

import com.falcon.tripingly.core.data.places.toHidden
import com.falcon.tripingly.core.data.trips.toTrip
import com.falcon.tripingly.core.data.trips.toUser
import com.falcon.tripingly.core.model.place.PlaceCategory
import com.falcon.tripingly.core.model.place.PlaceImageSource
import com.falcon.tripingly.core.model.social.Comment
import com.falcon.tripingly.core.model.social.CommentDeletion
import com.falcon.tripingly.core.model.social.ExploreItem
import com.falcon.tripingly.core.model.social.LikeTarget
import com.falcon.tripingly.core.model.social.NearbyPlace
import com.falcon.tripingly.core.model.social.Profile
import com.falcon.tripingly.core.model.social.PublicTrip
import com.falcon.tripingly.core.model.social.ReportTarget
import com.falcon.tripingly.core.model.social.StarPerk
import com.falcon.tripingly.core.model.social.StarPerkIcon
import com.falcon.tripingly.core.model.social.StarScreen
import com.falcon.tripingly.core.model.social.StarState
import com.falcon.tripingly.core.model.trip.GeoPoint
import com.falcon.tripingly.core.network.model.CommentDto
import com.falcon.tripingly.core.network.model.CreateReportDto
import com.falcon.tripingly.core.network.model.ExploreItemDto
import com.falcon.tripingly.core.network.model.ProfileDto
import com.falcon.tripingly.core.network.model.SpotDto
import com.falcon.tripingly.core.network.model.StarScreenDto
import com.falcon.tripingly.core.network.model.TripSummaryDto
import kotlin.time.Instant

/** An Explore entry; null for a kind this build doesn't know yet, which the list skips (the server may add kinds). */
internal fun ExploreItemDto.toExploreItem(): ExploreItem? = when (type) {
    "trip" -> trip?.let { ExploreItem.TripItem(it.toPublicTrip()) }
    "spot" -> spot?.let { ExploreItem.SpotItem(it.toNearbyPlace()) }
    else -> null
}

internal fun SpotDto.toNearbyPlace() = NearbyPlace(
    id = id,
    name = name,
    category = PlaceCategory(category),
    location = GeoPoint(location.lat, location.lng),
    isTripinly = isTripinly,
    hotCount = hotCount.toInt(),
    hotByMe = hotByMe,
    coverImageId = coverImageId,
    coverSource = when (coverSource) {
        SpotDto.CoverSource.TRIP -> PlaceImageSource.Trip
        SpotDto.CoverSource.COMMONS -> PlaceImageSource.Commons
        null -> null
    },
    coverThumbUrl = coverThumbUrl,
    distanceMeters = distanceMeters?.toInt(),
    city = city,
)

internal fun TripSummaryDto.toPublicTrip() = PublicTrip(
    trip = toTrip(),
    likeCount = likeCount.toInt(),
    likedByMe = likedByMe,
    saveCount = saveCount.toInt(),
)

internal fun ProfileDto.toProfile() = Profile(
    user = user.toUser(),
    followerCount = followerCount.toInt(),
    followingCount = followingCount.toInt(),
    isFollowing = isFollowing,
    followsMe = followsMe,
    isFriend = isFriend,
    publicTripCount = publicTripCount.toInt(),
    friendCount = friendCount?.toInt() ?: 0,
    spotCount = spotCount?.toInt() ?: 0,
    trips = trips.map { it.toPublicTrip() },
    nextCursor = nextCursor,
)

internal fun CommentDto.toComment() = Comment(
    id = id,
    markerId = markerId,
    body = body,
    author = author?.toUser(),
    likeCount = likeCount.toInt(),
    likedByMe = likedByMe,
    canDelete = canDelete,
    createdAt = runCatching { Instant.parse(createdAt) }.getOrDefault(Instant.DISTANT_PAST),
    parentId = parentId,
    replyCount = replyCount.toInt(),
    mentions = mentions.map { it.username },
    deletion = when (deletion) {
        null -> null
        CommentDto.Deletion.DELETED -> CommentDeletion.Deleted
        CommentDto.Deletion.REMOVED -> CommentDeletion.Removed
    },
    placeId = placeId,
    hidden = hidden?.toHidden(),
)

/** `deleted` or `removed`, as in `comment.deleted`. */
internal fun String?.toCommentDeletion() = when (this) {
    null -> null
    "removed" -> CommentDeletion.Removed
    else -> CommentDeletion.Deleted
}

/** The name in `/likes/{targetType}/…` and in `like.count_changed`. */
internal val LikeTarget.wireName: String get() = when (this) {
    LikeTarget.Trip -> "trip"
    LikeTarget.Photo -> "photo"
    LikeTarget.Comment -> "comment"
    LikeTarget.PlaceImage -> "place_image"
}

internal fun ReportTarget.toDto() = when (this) {
    ReportTarget.User -> CreateReportDto.TargetType.USER
    ReportTarget.Trip -> CreateReportDto.TargetType.TRIP
    ReportTarget.Marker -> CreateReportDto.TargetType.MARKER
    ReportTarget.Photo -> CreateReportDto.TargetType.PHOTO
    ReportTarget.Comment -> CreateReportDto.TargetType.COMMENT
    ReportTarget.PlaceImage -> CreateReportDto.TargetType.PLACE_IMAGE
    ReportTarget.Place -> CreateReportDto.TargetType.PLACE
}

internal fun StarScreenDto.toStarScreen() = StarScreen(
    state = when (state) {
        StarScreenDto.State.SHOWN -> StarState.Shown
        StarScreenDto.State.PAUSED -> StarState.Paused
        StarScreenDto.State.NONE -> StarState.None
    },
    title = title,
    body = body,
    perks = perks.map { StarPerk(it.icon.toStarPerkIcon(), it.text) },
    footer = footer,
    button = button,
)

/** A plain string on the server, so a newer icon this app doesn't know is drawn as a check. */
internal fun String.toStarPerkIcon(): StarPerkIcon =
    StarPerkIcon.entries.firstOrNull { it.name.equals(this, ignoreCase = true) } ?: StarPerkIcon.Check
