package com.falcon.tripingly.feature.map.presentation.map.ui

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext

/** Google Maps: its link opens the app, or the website on a phone without it (also phones without Google services). */
internal actual fun handOffMapsApps(): List<MapsApp> = listOf(MapsApp.GoogleMaps)

/** A plain view intent: the Google Maps app takes google.com/maps links itself, a browser only where it's missing. */
@Composable
internal actual fun rememberMapsOpener(): MapsOpener {
    val context = LocalContext.current
    return remember(context) {
        MapsOpener { link ->
            try {
                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(link)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                true
            } catch (_: ActivityNotFoundException) {
                false
            }
        }
    }
}
