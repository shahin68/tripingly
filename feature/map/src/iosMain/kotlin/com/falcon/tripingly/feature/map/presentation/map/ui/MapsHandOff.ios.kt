package com.falcon.tripingly.feature.map.presentation.map.ui

import androidx.compose.runtime.Composable
import platform.Foundation.NSURL
import platform.UIKit.UIApplication

/**
 * The Google Maps app when it's installed (its scheme is listed under LSApplicationQueriesSchemes in Info.plist, or iOS
 * always answers no), else Apple Maps, which every iPhone has.
 */
internal actual fun handOffMapsApps(): List<MapsApp> = listOf(MapsApp.GoogleMapsApp, MapsApp.AppleMaps)

/** Straight to the app that takes the link; maps.apple.com opens Apple Maps itself. */
@Composable
internal actual fun rememberMapsOpener(): MapsOpener = IosMapsOpener

private val IosMapsOpener = MapsOpener { link ->
    val url = NSURL.URLWithString(link)
    if (url == null || !UIApplication.sharedApplication.canOpenURL(url)) return@MapsOpener false
    UIApplication.sharedApplication.openURL(url, options = emptyMap<Any?, Any>(), completionHandler = null)
    true
}
