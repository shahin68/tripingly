package com.falcon.tripingly.feature.settings.presentation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.tooling.preview.Preview
import com.falcon.tripingly.core.designsystem.component.OsmAttribution
import com.falcon.tripingly.core.designsystem.component.SheetHeader
import com.falcon.tripingly.core.designsystem.component.verticalFadingEdge
import com.falcon.tripingly.core.designsystem.theme.TripinglyTheme
import com.falcon.tripingly.core.designsystem.theme.spacing
import com.falcon.tripingly.feature.settings.generated.resources.Res
import com.falcon.tripingly.feature.settings.generated.resources.settings_credit_commons
import com.falcon.tripingly.feature.settings.generated.resources.settings_credit_natural_earth
import com.falcon.tripingly.feature.settings.generated.resources.settings_credit_google_maps
import com.falcon.tripingly.feature.settings.generated.resources.settings_credit_photon
import com.falcon.tripingly.feature.settings.generated.resources.settings_credit_routes
import com.falcon.tripingly.feature.settings.generated.resources.settings_credit_timetables
import com.falcon.tripingly.feature.settings.generated.resources.settings_credits
import com.falcon.tripingly.feature.settings.generated.resources.settings_credits_data
import com.falcon.tripingly.feature.settings.generated.resources.settings_credits_libraries
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/**
 * Every credit the app owes, in its own sheet like other apps' licence lists (Shahin, 2026-12-15): where our data and
 * services come from, then the open-source libraries we ship, each opening its page.
 */
@Composable
internal fun CreditsSheet(onClose: () -> Unit) {
    val uriHandler = LocalUriHandler.current
    val open = { url: String -> { runCatching { uriHandler.openUri(url) }; Unit } }
    val listState = rememberLazyListState()
    Column(Modifier.fillMaxWidth()) {
        SheetHeader(title = stringResource(Res.string.settings_credits), onClose = onClose)
        LazyColumn(
            state = listState,
            modifier = Modifier.verticalFadingEdge(listState),
            contentPadding = PaddingValues(start = MaterialTheme.spacing.large, end = MaterialTheme.spacing.large, bottom = MaterialTheme.spacing.large),
            verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small),
        ) {
            item(key = "data-title") { SettingsSection(stringResource(Res.string.settings_credits_data)) }
            item(key = "data") {
                SettingsCard {
                    OsmAttribution(Modifier.padding(horizontal = MaterialTheme.spacing.medium, vertical = MaterialTheme.spacing.small))
                    DataCredits.forEach { (label, url) -> LinkRow(stringResource(label), onClick = open(url)) }
                }
            }
            item(key = "libraries-title") { SettingsSection(stringResource(Res.string.settings_credits_libraries)) }
            item(key = "libraries") {
                SettingsCard {
                    LibraryCredits.forEach { LinkRow(it.name, detail = it.licence, onClick = open(it.url)) }
                }
            }
        }
    }
}

/** An open-source library: its name and licence are the same in every language. */
private data class LibraryCredit(val name: String, val licence: String, val url: String)

private const val APACHE = "Apache License 2.0"

private val DataCredits: List<Pair<StringResource, String>> = listOf(
    Res.string.settings_credit_routes to "https://openrouteservice.org",
    Res.string.settings_credit_photon to "https://photon.komoot.io",
    Res.string.settings_credit_commons to "https://commons.wikimedia.org",
    Res.string.settings_credit_timetables to "https://www.wienerlinien.at/open-data",
    Res.string.settings_credit_natural_earth to "https://www.naturalearthdata.com",
    Res.string.settings_credit_google_maps to "https://www.google.com/help/terms_maps/",
)

private val LibraryCredits = listOf(
    LibraryCredit("Kotlin and kotlinx", APACHE, "https://kotlinlang.org"),
    LibraryCredit("Compose Multiplatform", APACHE, "https://github.com/JetBrains/compose-multiplatform"),
    LibraryCredit("AndroidX (Room, Navigation, Lifecycle, CameraX, DataStore, Credentials)", APACHE, "https://developer.android.com/jetpack/androidx"),
    LibraryCredit("Ktor", APACHE, "https://ktor.io"),
    LibraryCredit("OkHttp", APACHE, "https://square.github.io/okhttp/"),
    LibraryCredit("Ktorfit", APACHE, "https://github.com/Foso/Ktorfit"),
    LibraryCredit("Koin", APACHE, "https://insert-koin.io"),
    LibraryCredit("Coil", APACHE, "https://coil-kt.github.io/coil/"),
    LibraryCredit("Haze by Chris Banes", APACHE, "https://github.com/chrisbanes/haze"),
    LibraryCredit("Maps Compose", APACHE, "https://github.com/googlemaps/android-maps-compose"),
    LibraryCredit("Firebase", APACHE, "https://github.com/firebase/firebase-android-sdk"),
    LibraryCredit("Google Sign-In for iOS", APACHE, "https://github.com/google/GoogleSignIn-iOS"),
    LibraryCredit("RevenueCat", "MIT License", "https://github.com/RevenueCat/purchases-kmp"),
    LibraryCredit("Manrope font", "SIL Open Font License 1.1", "https://fonts.google.com/specimen/Manrope"),
)

@Preview
@Composable
private fun CreditsSheetPreview() {
    TripinglyTheme { Column(Modifier.background(MaterialTheme.colorScheme.surfaceContainerLow)) { CreditsSheet(onClose = {}) } }
}

@Preview
@Composable
private fun CreditsSheetDarkPreview() {
    TripinglyTheme(darkTheme = true) { Column(Modifier.background(MaterialTheme.colorScheme.surfaceContainerLow)) { CreditsSheet(onClose = {}) } }
}
