package com.pindover.core.model.config

import com.pindover.core.model.place.PlaceKinds
import com.pindover.core.model.trip.GeoPoint
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/**
 * Values that steer the app, sent by the server (`GET /app-config`) so they change without an app
 * update. The defaults here are the server's defaults, used until its answer arrives or when it fails.
 */
data class AppConfig(
    /** How old a map square's places may get before they're reloaded in the background. */
    val placesRefresh: Duration = 300.seconds,
    /** Longest edge, in pixels, a photo is shrunk to before it's uploaded. */
    val photoMaxEdgePx: Int = 2560,
    /** JPEG quality photos are encoded with before they're uploaded. */
    val photoJpegQuality: Int = 85,
    /** Photos uploaded at the same time. */
    val photoParallelUploads: Int = 2,
    /** A place's prominence from which its map pin is drawn largest. */
    val pinLargeMinProminence: Int = 95,
    /** A place's prominence from which its map pin is drawn middle-sized; below it, smallest. */
    val pinMediumMinProminence: Int = 60,
    /** Most place pins drawn on the map at once: liked places first, then the best known. */
    val mapMaxPins: Int = 150,
    /** A place's pin shows its photo when it's a Pindover place (a spot on the map, a place with flames) or its prominence is at least this. */
    val photoPinMinProminence: Int = 90,
    /** Most pins drawn with a photo at once, in pin order; the rest keep their icon. */
    val mapMaxPhotoPins: Int = 100,
    /** Below this camera zoom, place pins are drawn as small dots; they grow back to pins when zoomed in. */
    val pinDotBelowZoom: Float = 14f,
    /** From this camera zoom on, every place pin is full, even where rank and room keep it a dot. */
    val pinGrowAllFromZoom: Float = 18f,
    /** Whether the server lists OpenStreetMap places; off, the OSM credit shows only with a route. */
    val osmPinsEnabled: Boolean = true,
    /** Whether the living logo moves (LOGO_ANIMATIONS_ENABLED); off, it stays still everywhere (Shahin, 2026-12-20). */
    val logoAnimationsEnabled: Boolean = true,
    /** Whether maps open with their Google Map ID, billed per map past a free number; off, in the app's own free style (GOOGLE_MAP_IDS_ENABLED). */
    val mapIdsEnabled: Boolean = true,
    /** Cities with public transport routes; none until the server says so (switched off). */
    val transitAreas: List<TransitArea> = emptyList(),
    /**
     * The lists the app shows, labelled in the app's language (Shahin, 2026-11-23: no lists hardcoded in the app).
     * Empty until the server's first answer, which comes before sign-in.
     */
    val placeKinds: PlaceKinds = PlaceKinds(),
    /** Explore's periods in menu order; Near me is the app's own toggle on top. */
    val explorePeriods: List<ConfigItem> = emptyList(),
    /** Why something can be reported, in order; each lists the [ConfigItem.targets] it applies to. */
    val reportReasons: List<ConfigItem> = emptyList(),
    /** Longest description of a custom spot. */
    val spotDescriptionMaxChars: Int = 200,
    /** Days a spot is promoted on the map after it goes public (APP_SPOT_TRIAL_DAYS): the Spots note names them. */
    val spotPromotedDays: Int = 14,
    /** Longest appeal message. */
    val appealMaxChars: Int = 300,
    /** Longest note on a report. */
    val reportNoteMaxChars: Int = 1000,
    /** Most days in one trip: the trip date picker greys out the days past it once a start is picked. */
    val tripMaxDays: Int = 20,
)

/** An entry of a list the server sends: its [key] (sent back in requests), [label] and [icon], an ID in the app's icon table. */
data class ConfigItem(
    val key: String,
    val label: String,
    val icon: Int? = null,
    val isDefault: Boolean = false,
    /** Report reasons only: the report targets (`place`, `photo`…) it applies to; null for every target. */
    val targets: Set<String>? = null,
)

/** An area with public transport routes: a route goes by transit when at least one of its ends is inside one. */
data class TransitArea(val id: String, val name: String, val south: Double, val west: Double, val north: Double, val east: Double) {
    operator fun contains(point: GeoPoint) = point.lat in south..north && point.lng in west..east
}

/** Whether public transport can do any of the way through [points]: one of them inside an area is enough. */
fun List<TransitArea>.coversAny(points: List<GeoPoint>) = points.any { point -> any { point in it } }
