package com.falcon.tripingly.feature.map.presentation.map.ui

import platform.Foundation.NSURL
import platform.UIKit.UIApplication

/**
 * Google Maps when it's installed (its scheme is listed under LSApplicationQueriesSchemes in Info.plist, or iOS always
 * answers no), else Apple Maps, which every iPhone has.
 */
internal actual fun handOffMapsApps(): List<MapsApp> = listOfNotNull(
    MapsApp.GoogleMaps.takeIf { isInstalled(GOOGLE_MAPS_SCHEME) },
    MapsApp.AppleMaps,
)

private fun isInstalled(scheme: String): Boolean =
    NSURL.URLWithString(scheme)?.let { UIApplication.sharedApplication.canOpenURL(it) } == true

private const val GOOGLE_MAPS_SCHEME = "comgooglemaps://"
