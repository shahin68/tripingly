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
    /** A notice about my custom spot: its place, and whether Retry shows on the row. */
    val spot: SpotNotice? = null,
)

/** The spot a notice is about; [canRetry] while it is off the map with its Retry left; [coverThumbUrl] its image, for the row. */
data class SpotNotice(val placeId: String, val canRetry: Boolean, val coverThumbUrl: String? = null)
