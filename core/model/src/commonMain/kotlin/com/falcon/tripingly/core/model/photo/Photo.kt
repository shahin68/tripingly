package com.falcon.tripingly.core.model.photo

import com.falcon.tripingly.core.model.place.HiddenInfo
import com.falcon.tripingly.core.model.place.ImageCredit
import com.falcon.tripingly.core.model.trip.UserSummary

/**
 * Where a photo shows: a stop's trip album, or a place's public album (anyone adds those, from the place). Every photo
 * belongs to the person who took it (Two worlds, 2026-12-13); this is only where it is shown.
 */
sealed interface PhotoOwner {
    data class Stop(val markerId: String) : PhotoOwner

    data class Place(val placeId: String) : PhotoOwner
}

/**
 * A photo on a stop or a place, or one of a place's Wikimedia Commons images in its gallery ([credit] set).
 * Its URLs are signed and expire after about an hour; its pixels never change.
 */
data class Photo(
    val id: String,
    /** Where it shows; null for one of my photos shown nowhere (I left the trip, the stop or spot went), only in my profile. */
    val owner: PhotoOwner?,
    val status: PhotoStatus,
    /** 256 px square; null until ready. */
    val thumbUrl: String?,
    /** At most 1600 px on the long edge; null until ready. */
    val displayUrl: String?,
    val width: Int?,
    val height: Int?,
    val likeCount: Int,
    val likedByMe: Boolean,
    /** Who uploaded it, credited with it; null for Commons images and for someone with a block either way. */
    val uploader: UserSummary?,
    /** Set only on a place's Wikimedia Commons image, shown with it; nobody uploaded or deletes those. */
    val credit: ImageCredit?,
    /**
     * Where the server cut the square [thumbUrl] along the picture's long side: 0 left or top, 0.5 the middle, 1 right
     * or bottom (it keeps the busy part in). Null while not known: the middle.
     */
    val thumbCrop: Float? = null,
    /** My own photo hidden after reports: only I still see it, marked, with Appeal in the viewer. */
    val hidden: HiddenInfo? = null,
)

enum class PhotoStatus {
    /** Created, the file isn't in storage yet. */
    Uploading,

    /** In storage; the server is making its sizes. */
    Processing,
    Ready,
    Failed,
}

/** An image the user picked, read only when its turn to upload comes, so a big pick doesn't fill the memory. */
fun interface PickedImage {
    /** The file as stored on the phone; null when it can no longer be read. */
    suspend fun bytes(): ByteArray?
}

/** Where one of someone's photos shows, for their profile's Photos: a stop of a trip, or a place's public album. */
sealed interface PhotoShownIn {
    /** The stop's or place's name. */
    val name: String

    data class Stop(val tripId: String, val dayId: String?, val markerId: String, val placeId: String?, override val name: String) : PhotoShownIn

    data class Place(val placeId: String, override val name: String) : PhotoShownIn
}

/** A photo in a profile's Photos, with where it shows ([shownIn] null: nowhere, only there). */
data class PhotoWithPlace(val photo: Photo, val shownIn: PhotoShownIn?)
