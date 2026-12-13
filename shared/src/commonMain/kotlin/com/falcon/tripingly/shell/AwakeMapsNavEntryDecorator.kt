package com.falcon.tripingly.shell

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.lifecycle.viewmodel.compose.rememberViewModelStoreProvider
import androidx.lifecycle.viewmodel.navigation3.ViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.runtime.NavEntryDecorator
import androidx.navigation3.runtime.NavKey
import com.falcon.tripingly.core.navigation.SpotMap
import com.falcon.tripingly.core.navigation.Spotlight
import com.falcon.tripingly.core.navigation.TripMap

/**
 * Each screen's ViewModels, as the standard ViewModel store decorator keeps them (they live while the screen is on the
 * back stack, leave with it and survive rotation), except for maps: only the [awakeMaps] maps nearest the top of
 * [backStack] keep theirs. A map further down lets its ViewModels go (Shahin, 2026-12-09: maps open maps, and each one
 * kept its trip, its live updates and its loads), while its place in the stack, its key and its saved state stay. When
 * back brings it near the top again it gets a new ViewModel, which opens the trip on the day and Route button it was
 * left with and the camera where it was ([TripMap] carries nothing for that: the map keeps it, see MapRoute).
 *
 * Entries must be made with [entryKey] as their content key, so the stores found here are the entries' own.
 */
@Composable
fun rememberAwakeMapsNavEntryDecorator(backStack: List<NavKey>, awakeMaps: Int = AWAKE_MAPS): NavEntryDecorator<NavKey> {
    val stores = rememberViewModelStoreProvider()
    val asleep = backStack.filter { it is TripMap || it is SpotMap || it is Spotlight }.dropLast(awakeMaps).map { it.entryKey() }
    // A store still in use (its map leaving on screen) is cleared once it's let go.
    LaunchedEffect(stores, asleep) { asleep.forEach(stores::clearKey) }
    return remember(stores) { ViewModelStoreNavEntryDecorator(stores) }
}

/** The [NavEntry.contentKey] of [this] screen's entry: one per screen, as the back stack holds each screen once. */
fun NavKey.entryKey(): String = toString()

/** The maps whose ViewModels stay while further maps open over them: the one on screen and the two before it. */
private const val AWAKE_MAPS = 3
