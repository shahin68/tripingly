package com.falcon.tripingly.feature.map.presentation.map.ui

/** Google Maps: its link opens the app, or the website on a phone without it (also phones without Google services). */
internal actual fun handOffMapsApps(): List<MapsApp> = listOf(MapsApp.GoogleMaps)
