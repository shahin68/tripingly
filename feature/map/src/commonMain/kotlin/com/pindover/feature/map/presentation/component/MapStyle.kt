package com.pindover.feature.map.presentation.component

import androidx.compose.runtime.staticCompositionLocalOf

/*
 * The map's look, in two versions. Google's own points of interest are hidden in both: places on our map come from our
 * server only.
 *
 * With a Map ID: two styles in Google Cloud Console (project pindover-ceb37), "Pindover light" and "Pindover dark", tied
 * to one Map ID per platform; the phone's theme picks light or dark. Buildings show only from zoom 17 in, as flat
 * footprints (Shahin, 2026-12-08: further out their outlines turned whole blocks dark grey, and swapping styles in the
 * app flashed). Their JSON is kept in docs/map-style/. Google bills every map opened with a Map ID past a monthly free
 * number.
 *
 * Without one, always free: [mapStyle], the same colours in the app itself, but no buildings at any zoom and no colour
 * of their own for cities (Shahin, 2027-01-01). MapStyleTest keeps its colours equal to docs/map-style/.
 */

/** The Android Map ID (Google Cloud Console, type Android). Not a secret. */
internal const val ANDROID_MAP_ID = "cf655862c2db19b2a71ba583"

/** The iOS Map ID (Google Cloud Console, type iOS). Not a secret. */
internal const val IOS_MAP_ID = "cf655862c2db19b299a45df3"

/**
 * Whether maps open with their Map ID: the server's GOOGLE_MAP_IDS_ENABLED, provided once at the app's root. An open map
 * can't change it, so a new value counts from the next map on.
 */
val LocalMapIdsEnabled = staticCompositionLocalOf { true }

internal class MapStyleColors(
    val land: String,
    val label: String,
    val poi: String,
    val park: String,
    val road: String,
    val roadEdge: String,
    val arterial: String,
    val highway: String,
    val highwayEdge: String,
    val highwayLabel: String,
    val railway: String,
    val water: String,
    val waterLabel: String,
)

internal val LightMapStyleColors = MapStyleColors(
    land = "#c8cfd6",
    label = "#4e5761",
    poi = "#c0c8d0",
    park = "#9bc0a8",
    road = "#e1e6ea",
    roadEdge = "#979ca1",
    arterial = "#f1f4f6",
    highway = "#b2bcc6",
    highwayEdge = "#9ca7b2",
    highwayLabel = "#38414b",
    railway = "#aab3bd",
    water = "#7598b8",
    waterLabel = "#25598b",
)

internal val DarkMapStyleColors = MapStyleColors(
    land = "#333a44",
    label = "#aab4c0",
    poi = "#2f363f",
    park = "#29423d",
    road = "#454d59",
    roadEdge = "#333a44",
    arterial = "#515a68",
    highway = "#5b6573",
    highwayEdge = "#333a44",
    highwayLabel = "#c3ccd7",
    railway = "#48515d",
    water = "#0e0e16",
    waterLabel = "#96c1e8",
)

/** The style for maps without a Map ID, in the JSON both platforms' SDKs read (not Cloud Console's format). Later rules win. */
internal fun mapStyle(isDark: Boolean): String = with(if (isDark) DarkMapStyleColors else LightMapStyleColors) {
    """
    [
      {"elementType": "geometry", "stylers": [{"color": "$land"}]},
      {"elementType": "labels.icon", "stylers": [{"visibility": "off"}]},
      {"elementType": "labels.text.fill", "stylers": [{"color": "$label"}]},
      {"elementType": "labels.text.stroke", "stylers": [{"color": "$land"}]},
      {"featureType": "administrative.land_parcel", "elementType": "labels", "stylers": [{"visibility": "off"}]},
      {"featureType": "landscape.man_made", "stylers": [{"visibility": "off"}]},
      {"featureType": "poi", "elementType": "geometry", "stylers": [{"color": "$poi"}]},
      {"featureType": "poi", "elementType": "labels", "stylers": [{"visibility": "off"}]},
      {"featureType": "poi.park", "elementType": "geometry", "stylers": [{"color": "$park"}]},
      {"featureType": "road", "elementType": "geometry.fill", "stylers": [{"color": "$road"}]},
      {"featureType": "road", "elementType": "geometry.stroke", "stylers": [{"color": "$roadEdge"}]},
      {"featureType": "road.arterial", "elementType": "geometry.fill", "stylers": [{"color": "$arterial"}]},
      {"featureType": "road.highway", "elementType": "geometry.fill", "stylers": [{"color": "$highway"}]},
      {"featureType": "road.highway", "elementType": "geometry.stroke", "stylers": [{"color": "$highwayEdge"}]},
      {"featureType": "road.highway", "elementType": "labels.text.fill", "stylers": [{"color": "$highwayLabel"}]},
      {"featureType": "transit.line", "elementType": "geometry", "stylers": [{"color": "$railway"}]},
      {"featureType": "transit", "elementType": "labels", "stylers": [{"visibility": "off"}]},
      {"featureType": "water", "elementType": "geometry", "stylers": [{"color": "$water"}]},
      {"featureType": "water", "elementType": "labels.text.fill", "stylers": [{"color": "$waterLabel"}]}
    ]
    """.trimIndent()
}
