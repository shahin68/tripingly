package com.pindover.core.database.entity

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * A cached trip. The server is the source of truth; the cache holds the signed-in
 * user's trips for offline reading and is wiped when the session ends.
 * Dates are `YYYY-MM-DD`, [createdAt] and [updatedAt] epoch milliseconds.
 */
@Entity(tableName = "trips", indices = [Index(value = ["role", "updatedAt"])])
data class TripEntity(
    @PrimaryKey val id: String,
    val name: String,
    val startDate: String?,
    val endDate: String?,
    val daysLocked: Boolean = false,
    /** `public` or `private`. */
    val visibility: String,
    /** The signed-in user's role: `owner`, `editor` or `viewer`. */
    val role: String,
    val ownerId: String,
    val ownerUsername: String,
    val ownerDisplayName: String,
    val ownerPhotoId: String? = null,
    val ownerPhotoUrl: String? = null,
    val ownerTrusted: Boolean = false,
    val coverPhotoId: String?,
    val coverThumbUrl: String?,
    val dayCount: Int,
    val markerCount: Int,
    val editorCount: Int = 0,
    val createdAt: Long,
    val updatedAt: Long,
    /** Someone else's trip I saved; it shows in My Trips with my own and shared trips. */
    val savedByMe: Boolean = false,
    /** My request to join: `pending`, `declined` or null. */
    val myJoinRequest: String? = null,
    val pendingJoinRequestCount: Int = 0,
    val destinationName: String? = null,
    val destinationLat: Double? = null,
    val destinationLng: Double? = null,
    @Embedded(prefix = "destinationView_") val destinationView: DestinationView? = null,
    /** Likes and saves as the trip itself last said; the trip card shows them. */
    val likeCount: Int = 0,
    val likedByMe: Boolean = false,
    val saveCount: Int = 0,
    /** A stop of it is at a spot I made. */
    val hasMySpots: Boolean = false,
    /** My own trip hidden after reports: why (a report reason key) and its appeal (`open`, `upheld`, `restored`). */
    val isHidden: Boolean = false,
    val hiddenReason: String? = null,
    val hiddenAppeal: String? = null,
)

/** The area the map shows of a destination while the trip has no stops. */
data class DestinationView(val south: Double, val west: Double, val north: Double, val east: Double)
