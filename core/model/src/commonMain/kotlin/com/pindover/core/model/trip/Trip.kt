package com.pindover.core.model.trip

import com.pindover.core.model.account.TripVisibility
import com.pindover.core.model.place.HiddenInfo
import kotlinx.datetime.LocalDate
import kotlin.time.Instant

/** A trip as My Trips lists it (`GET /me/trips`). */
data class Trip(
    val id: String,
    val name: String,
    /** Null for a trip without dates; with a start date the server keeps the end date in step with the days. */
    val startDate: LocalDate?,
    val endDate: LocalDate?,
    /** The trip has ended, so the server locks its days: no new dates, no day added or deleted (Shahin, 2026-12-25). */
    val daysLocked: Boolean = false,
    val visibility: TripVisibility,
    /** The signed-in user's role in this trip. */
    val role: TripRole,
    val owner: UserSummary,
    /** The photo shown as [coverThumbUrl]: images are cached by it, since the URL is re-signed. */
    val coverPhotoId: String? = null,
    val coverThumbUrl: String? = null,
    /** The cover at 640 px for Explore's cards; null until the server has made it, and for trips kept on the phone. */
    val coverCardUrl: String? = null,
    val dayCount: Int,
    val markerCount: Int,
    /** People the trip is shared with as editors; the owner isn't counted. */
    val editorCount: Int = 0,
    /** A stop of it is at a spot I made: deleting the trip says my spots stay in my Spots. */
    val hasMySpots: Boolean = false,
    /** Someone else's public trip I saved: it shows in My Trips, read-only, as the live original. */
    val savedByMe: Boolean = false,
    /** Shown on trip cards ("3 days ago") and as a date on the trip screen; Explore's time chips filter by it. */
    val createdAt: Instant,
    /** My Trips lists the most recently updated first. */
    val updatedAt: Instant,
    /** My own trip hidden after reports: only I still see it, marked, with Appeal in its menu. */
    val hidden: HiddenInfo? = null,
)

enum class TripRole {
    OWNER,
    EDITOR,

    /** Someone else's public trip (saved or just opened): read-only. */
    VIEWER,
    ;

    /** Owners and editors change days, markers and photos. */
    val canEdit: Boolean get() = this != VIEWER

    /** Only the owner renames, reschedules, changes visibility, deletes and manages members and invites. */
    val canManage: Boolean get() = this == OWNER
}

/** A person, the same everywhere they appear (owners, members, authors, uploaders, people lists, profiles). */
data class UserSummary(
    val id: String,
    val username: String,
    val displayName: String,
    /** Their profile photo; null shows the first letter of [displayName]. */
    val photo: ProfilePhoto? = null,
    /** The trust star: others confirmed their work (Two worlds, 2026-12-13). */
    val trusted: Boolean = false,
)

/** A profile photo: cached by [id], since the signed [thumbUrl] (256 px square) changes about every hour. */
data class ProfilePhoto(val id: String, val thumbUrl: String)
