package com.falcon.tripingly.core.database.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "markers",
    foreignKeys = [
        ForeignKey(entity = TripEntity::class, parentColumns = ["id"], childColumns = ["tripId"], onDelete = ForeignKey.CASCADE),
        ForeignKey(entity = TripDayEntity::class, parentColumns = ["id"], childColumns = ["dayId"], onDelete = ForeignKey.CASCADE),
    ],
    indices = [Index(value = ["tripId"]), Index(value = ["dayId"])],
)
data class MarkerEntity(
    @PrimaryKey val id: String,
    val tripId: String,
    val dayId: String,
    val placeId: String,
    val name: String,
    /** Its place's kind key (`cafe`), or null when the server sent none. */
    val category: String? = null,
    val lat: Double,
    val lng: Double,
    /** `HH:mm`, or null. */
    val time: String?,
    val position: Int,
    val coverPhotoId: String?,
    val coverThumbUrl: String?,
    val photoCount: Int,
    /** The place's likes, the same on every stop at that place. */
    val hotCount: Int,
    val hotByMe: Boolean,
    val showsHot: Boolean,
    val canMarkHot: Boolean,
    val commentCount: Int,
    val createdById: String?,
    /** Who added it, as shown; null when the server names no one (a deleted account, a block). */
    val creatorUsername: String? = null,
    val creatorDisplayName: String? = null,
    val creatorPhotoId: String? = null,
    val creatorPhotoUrl: String? = null,
    val creatorTrusted: Boolean = false,
    /** My spot here is on the public map. */
    val spotOnMap: Boolean = false,
    /** My spot here was hidden after reports. */
    val spotHidden: Boolean = false,
    /** My spot here is a trip spot, never on Spotlight. */
    val spotPrivate: Boolean = false,
    /** A stop I added at a quick tap or an address: Put on Spotlight can turn it into my spot. */
    val canBecomeSpot: Boolean = false,
    /** Who made this stop's custom spot. */
    val spotMadeById: String? = null,
    val spotPhotoCount: Int = 0,
    /** A stop I added, hidden after reports: why (a report reason key) and its appeal (`open`, `upheld`, `restored`). */
    val isHidden: Boolean = false,
    val hiddenReason: String? = null,
    val hiddenAppeal: String? = null,
)
