package com.falcon.tripingly.core.model.notification

import com.falcon.tripingly.core.model.trip.UserSummary
import kotlin.time.Instant

/**
 * One entry of the notification center, as the server words it (the same text as its push). The server groups
 * them (a stop's comments, a trip's changes, likes on one item, follows…): a group comes back on top with each new
 * one ([at]) until it is tapped, naming the latest person ([actor]) and showing up to three ([actors]).
 */
data class NotificationEntry(
    val id: String,
    /** Who caused it; null for the system or a deleted account. */
    val actor: UserSummary?,
    /** The people of a group, latest first, at most three; empty when it's no one's. */
    val actors: List<UserSummary> = emptyList(),
    val title: String,
    val body: String,
    /** Where a tap goes (`tripinly://…`). */
    val deepLink: String,
    val isRead: Boolean,
    val at: Instant,
    /** A notice about my custom spot: its place and image. */
    val spot: SpotNotice? = null,
    /** A notice about my own trust star: the row shows a star in place of a face (Shahin, 2026-12-13). */
    val trustStar: TrustStarNotice? = null,
    /** My photo, trip, stop or comment was hidden after reports: the row shows a crossed-out eye in place of a face, a tap opens it to appeal. */
    val isAboutHidden: Boolean = false,
    /**
     * False on a "hidden after reports" notice while its appeal isn't sent: it can't be swiped away and Clear all leaves it,
     * so it can't be missed (Shahin, 2026-12-18). The server decides it.
     */
    val canRemove: Boolean = true,
)

/** What happened to my trust star: earned, paused by a strike, or back. */
enum class TrustStarNotice { EARNED, PAUSED, BACK }

/** The spot a notice is about; [coverThumbUrl] its image, for the row. */
data class SpotNotice(val placeId: String, val coverThumbUrl: String? = null)
