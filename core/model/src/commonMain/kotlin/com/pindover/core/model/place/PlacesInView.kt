package com.pindover.core.model.place

import com.pindover.core.model.trip.GeoPoint
import com.pindover.core.model.trip.UserSummary
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.pow

/** The visible part of the map, as asked for by the places in view. */
data class GeoBounds(
    val south: Double,
    val west: Double,
    val north: Double,
    val east: Double,
) {
    operator fun contains(other: GeoBounds): Boolean =
        other.south >= south && other.north <= north && other.west >= west && other.east <= east

    operator fun contains(point: GeoPoint): Boolean =
        point.lat in south..north && point.lng in west..east
}

/** A place drawn on the map: a hot spot on Pindover, or one from OpenStreetMap when zoomed in. */
data class MapPlace(
    val id: String,
    val name: String,
    val category: PlaceCategory,
    val location: GeoPoint,
    /** A hot spot on Pindover; drawn with the Pindover pin. */
    val isPindover: Boolean,
    val hotCount: Int,
    /** How well known the place is, 0–100 (Wikimedia page views and OpenStreetMap tags); 0 when unknown. */
    val prominence: Int,
    /** The place's image, a Pindover photo or a Wikimedia Commons image, or null; cache it by this id. */
    val coverImageId: String? = null,
    /** Its thumbnail (signed, valid about an hour), drawn inside a photo pin. */
    val coverThumbUrl: String? = null,
    /** The brand it is a store of (Zara, KFC…); with a [Brand.logoUrl] its pin is a rounded square showing the logo. */
    val brand: Brand? = null,
    /** A custom spot new on the map: its pin carries the small flame badge. */
    val isNew: Boolean = false,
    /** A custom spot I made: its pin, dot or stop is drawn in my own look (blood red edge and point), only for me. */
    val isMine: Boolean = false,
)

/**
 * A brand from our own brands list. [logoUrl] is its logo, a 96 px square WebP of a few KB that never changes at this
 * URL (so cache it for good); null when it has none or the server doesn't show it, and then the pin stays round.
 */
data class Brand(
    val id: String,
    val name: String,
    val logoUrl: String?,
)

/** Several Pindover places drawn as one bubble while zoomed out. */
data class PlaceCluster(
    val count: Int,
    val location: GeoPoint,
)

data class PlacesInView(
    val places: List<MapPlace>,
    val clusters: List<PlaceCluster>,
)

/** A place's opening hours as the server words them: a [schedule], else a [text], never both. */
data class OpeningHours(val schedule: List<DayHours>? = null, val text: String? = null)

/** "Mon – Fri" and its times, more than one with a break ("Closed" on closed days). */
data class DayHours(val days: String, val hours: List<String>)

/** What the place sheet shows beyond the pin. */
data class PlaceDetails(
    val id: String,
    val name: String,
    val category: PlaceCategory,
    val hotCount: Int,
    /** Null when there is nothing to show. */
    val openingHours: OpeningHours?,
    val website: String?,
    /** For the card, the cover first: trip photos people liked here, then Wikimedia Commons images. */
    val images: List<PlaceImage>,
    /** Who made this custom spot, credited as "Added by"; null for OSM places and when the server keeps it hidden. */
    val addedBy: UserSummary? = null,
    /** From OpenStreetMap, credited as "© OpenStreetMap contributors"; false for a custom spot people made. */
    val isFromOsm: Boolean = false,
    /** Street and house number, city, from OpenStreetMap; null when it has none (custom spots). */
    val address: String? = null,
    /** Trips with a stop here: mine (owned or joined, private too) and others' public ones, never the trip on screen. */
    val tripCount: Int = 0,
    /** The covers of the first three of them, most liked first, for the "In N trips" row. */
    val tripCovers: List<String> = emptyList(),
    /** A custom spot someone made (the server says): not OSM, not an address from search or a tap. Only these have Report spot. */
    val isSpot: Boolean = false,
    /** Its maker deleted the spot: my stop keeps this copy, which nobody can edit or share, gone with its last stop. */
    val spotDeleted: Boolean = false,
    /** Its pin, for a map of this place alone (the spot map); null where a caller didn't load it. */
    val pin: MapPlace? = null,
    /** I marked it hot. */
    val hotByMe: Boolean = false,
    /** Anyone may flame it: false for a custom spot that is only in private trips and a hidden one (no flame). */
    val showsHot: Boolean = false,
    /** [showsHot], and it isn't my own spot: the flame is a button; else its count only shows. */
    val canMarkHot: Boolean = false,
    /** A custom spot's description, up to the server's `spotDescriptionMaxChars`. */
    val description: String? = null,
    /** My own custom spot: where it stands, and what I can do with it; null for everyone else's. */
    val mySpot: MySpot? = null,
    /** A spot people said is real. */
    val approved: Boolean = false,
    /** A custom spot on Spotlight that is hot now: its card says "Hot spot". */
    val hot: Boolean = false,
    /** A community spot: its maker left it. No "Spot by", nobody edits or deletes it. */
    val community: Boolean = false,
    /** Comments on this spot on Spotlight; 0 for places without spot comments. */
    val commentCount: Int = 0,
    /**
     * I may add public photos here: anyone on an OpenStreetMap place and on a spot that was ever hot or is a community
     * spot, only its maker on a new or approved spot.
     */
    val canAddPhotos: Boolean = true,
    /** "Is this spot real?" for me; null when I can't answer it (my own spot, a new account, approved, not on Spotlight). */
    val realQuestion: RealQuestion? = null,
)

enum class PlaceImageSource { Trip, Commons }

/**
 * One of a place's images. A trip photo's [id] is the photo's ID; a Commons image has an ID of its own. Both
 * URLs are signed and change about every hour; [displayUrl] is uncropped.
 */
data class PlaceImage(
    val id: String,
    val source: PlaceImageSource,
    val thumbUrl: String?,
    val displayUrl: String?,
    val width: Int?,
    val height: Int?,
    /** Shown with every Commons image; null for trip photos. */
    val credit: ImageCredit?,
    /** Who uploaded a trip photo, credited as "Photo by @username"; null for Commons images and across a block. */
    val uploader: UserSummary? = null,
)

/** Who to credit for a Wikimedia Commons image, and under which licence. */
data class ImageCredit(
    val author: String?,
    /** The work's title, set only where its licence asks for it. */
    val title: String?,
    /** A licence name such as "CC BY-SA 4.0", or [PUBLIC_DOMAIN]. */
    val license: String,
    val licenseUrl: String?,
    /** The file's page on Commons. */
    val sourceUrl: String,
) {
    val isPublicDomain: Boolean get() = license == PUBLIC_DOMAIN

    companion object {
        /** How the server names a public-domain licence. */
        const val PUBLIC_DOMAIN = "Public domain"
    }
}

/**
 * A fixed square of the map that places load by, the same grid as the server's: `360 / 2^level` degrees a
 * side, square [x] spans longitudes `x·side … (x+1)·side` and [y] latitudes `y·side … (y+1)·side`. Places
 * for map zoom [zoom] load in squares of level `zoom − 2` (about four map tiles a side), so a phone screen
 * shows one to four of them. With [categories] only places of those kinds load (the map's filter); with [name] only
 * places named so, at any zoom (the map searched by name, which ignores [categories]). A filtered square is kept apart
 * from the unfiltered one.
 */
data class PlaceSquare(
    val zoom: Int,
    val x: Int,
    val y: Int,
    val categories: Set<PlaceCategory> = emptySet(),
    val name: String? = null,
    /** Spotlight's square: every listed spot, new and approved ones too; a trip map's has only OSM places and hot spots (Two worlds, 2026-12-13). */
    val isSpotlight: Boolean = false,
) {
    val level: Int get() = levelAt(zoom)

    /** How the server names it: `level/x/y`. */
    val id: String get() = "$level/$x/$y"

    val bounds: GeoBounds
        get() {
            val side = 360.0 / 2.0.pow(level)
            return GeoBounds(maxOf(-90.0, y * side), x * side, minOf(90.0, (y + 1) * side), (x + 1) * side)
        }

    companion object {
        /**
         * The squares under [bounds] at map zoom [zoom], plus [ring] more squares on each side. A box across
         * the antimeridian (west east of east) takes squares on both sides of it.
         */
        fun covering(bounds: GeoBounds, zoom: Int, ring: Int = 0, categories: Set<PlaceCategory> = emptySet(), name: String? = null, isSpotlight: Boolean = false): List<PlaceSquare> {
            // The server's zoom range.
            val zoom = zoom.coerceIn(0, 22)
            val level = levelAt(zoom)
            val side = 360.0 / 2.0.pow(level)
            val half = 1 shl (level - 1)
            val ys = (floor(bounds.south / side).toInt() - ring).coerceAtLeast(floor(-90 / side).toInt())..
                (ceil(bounds.north / side).toInt() - 1 + ring).coerceAtMost(ceil(90 / side).toInt() - 1)
            val firstX = floor(bounds.west / side).toInt() - ring
            val lastX = ceil(bounds.east / side).toInt() - 1 + ring
            val xs = if (bounds.west <= bounds.east) (firstX..lastX).toList() else (firstX until half) + (-half..lastX)
            return xs.filter { it in -half until half }.distinct().flatMap { x -> ys.map { y -> PlaceSquare(zoom, x, y, categories.takeIf { name == null }.orEmpty(), name, isSpotlight) } }
        }

        private fun levelAt(zoom: Int) = (zoom - 2).coerceAtLeast(1)
    }
}
