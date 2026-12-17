package com.falcon.tripingly.feature.map.presentation.map.ui

import androidx.compose.runtime.Composable
import com.falcon.tripingly.core.model.trip.GeoPoint
import kotlin.math.abs
import kotlin.math.roundToLong

/** Public transport directions handed to another maps app: each app builds its own link from the two ends. */
data class TransitDirections(val from: GeoPoint, val to: GeoPoint)

/**
 * A maps app public transport is handed to, by the link that opens its directions. Another app (Citymapper, a
 * country's own transit app) is one more entry here plus its place in a platform's [handOffMapsApps].
 */
enum class MapsApp(val link: (TransitDirections) -> String) {
    /** Google Maps' Maps URLs: the app where it's installed, the website where not. */
    GoogleMaps({ "https://www.google.com/maps/dir/?api=1&origin=${it.from.degrees()}&destination=${it.to.degrees()}&travelmode=transit" }),

    /** The Google Maps app on iPhone by its own scheme: straight into the app, no web page first. */
    GoogleMapsApp({ "comgooglemaps://?saddr=${it.from.degrees()}&daddr=${it.to.degrees()}&directionsmode=transit" }),

    /** Apple Maps, on every iPhone; dirflg=r is public transport. */
    AppleMaps({ "https://maps.apple.com/?saddr=${it.from.degrees()}&daddr=${it.to.degrees()}&dirflg=r" }),
}

/**
 * The maps apps this phone can open, best first (Shahin, 2026-12-15: Android Google Maps; iPhone Google Maps where
 * installed, else Apple Maps).
 */
internal expect fun handOffMapsApps(): List<MapsApp>

/**
 * Opens a maps app's link with the phone itself, never the in-app browser (Shahin, 2026-12-16: on iPhone a Safari sheet
 * opened before Google Maps). Answers whether something took the link.
 */
internal fun interface MapsOpener {
    fun open(link: String): Boolean
}

@Composable
internal expect fun rememberMapsOpener(): MapsOpener

/** Opens [directions] in the first maps app that takes them; one that can't open passes to the next. */
internal fun MapsOpener.openTransit(directions: TransitDirections) {
    handOffMapsApps().firstOrNull { app -> open(app.link(directions)) }
}

/** "lat,lng" with six decimals (about 10 cm), never Double's exponent ("-1.0E-4"). */
private fun GeoPoint.degrees() = "${degrees(lat)},${degrees(lng)}"

private fun degrees(value: Double): String {
    val micro = (value * 1_000_000).roundToLong()
    val whole = abs(micro)
    return "${if (micro < 0) "-" else ""}${whole / 1_000_000}.${(whole % 1_000_000).toString().padStart(6, '0')}"
}
