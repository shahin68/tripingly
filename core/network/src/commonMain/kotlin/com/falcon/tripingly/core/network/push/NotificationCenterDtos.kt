package com.falcon.tripingly.core.network.push

import com.falcon.tripingly.core.network.model.UserSummaryDto
import kotlinx.serialization.Serializable

/**
 * A page of `GET /notifications`. Written by hand, unlike the generated models, because it reads `type` as plain text:
 * the server renders the text and the link, so a kind added later never stops this app from reading the page.
 */
@Serializable
data class NotificationCenterPageDto(
    val items: List<NotificationEntryDto>,
    val nextCursor: String? = null,
    /** Entries new or back on top since the center was last opened. */
    val unseenCount: Int = 0,
)

/** One entry of the notification center, also what `notification.created` carries. */
@Serializable
data class NotificationEntryDto(
    val id: String,
    /** Read only to refresh a trip's join count on `join_requested`; any other kind reads the same. */
    val type: String? = null,
    val actor: UserSummaryDto? = null,
    /** The people of a group, latest first, at most three. */
    val actors: List<UserSummaryDto> = emptyList(),
    val title: String,
    val body: String,
    val deepLink: String,
    val read: Boolean = false,
    /** ISO 8601; when it last came back on top. */
    val createdAt: String,
    /** A spot notice's spot, while it exists. */
    val spot: NotificationSpotEntryDto? = null,
    /** A trust star notice (`trust_star`): `earned`, `paused` or `back`; any other value reads as no star notice. */
    val trustStar: String? = null,
    /** My photo, trip, stop or comment hidden after reports (`content_hidden`): `photo`, `trip`, `stop` or `comment`; null for any other notice. */
    val hiddenItem: String? = null,
    /** False on a "hidden after reports" notice until its appeal is sent: no swipe, and Clear all leaves it (Shahin, 2026-12-18). */
    val canRemove: Boolean = true,
)

/** The spot of a spot notice: [coverThumbUrl] its image. */
@Serializable
data class NotificationSpotEntryDto(val placeId: String, val coverThumbUrl: String? = null)
