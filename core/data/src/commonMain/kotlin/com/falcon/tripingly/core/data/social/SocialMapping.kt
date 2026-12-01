package com.falcon.tripingly.core.data.social

import com.falcon.tripingly.core.data.trips.toTrip
import com.falcon.tripingly.core.data.trips.toUser
import com.falcon.tripingly.core.model.social.Comment
import com.falcon.tripingly.core.model.social.CommentDeletion
import com.falcon.tripingly.core.model.social.LikeTarget
import com.falcon.tripingly.core.model.social.Profile
import com.falcon.tripingly.core.model.social.PublicTrip
import com.falcon.tripingly.core.model.social.ReportTarget
import com.falcon.tripingly.core.network.model.CommentDto
import com.falcon.tripingly.core.network.model.CreateReportDto
import com.falcon.tripingly.core.network.model.ProfileDto
import com.falcon.tripingly.core.network.model.TripSummaryDto
import kotlin.time.Instant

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
