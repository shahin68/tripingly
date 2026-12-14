package com.falcon.tripingly.core.designsystem.component

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.graphics.vector.ImageVector
import com.falcon.tripingly.core.model.place.PlaceSearchResult
import com.falcon.tripingly.core.model.place.SearchResultType

/**
 * What a search result is, at a glance (Shahin, 2026-11-20: several "Bratislava" results looked the same): our
 * places by their category, as on their pins; addresses, streets, towns, regions and countries by their kind.
 */
@Composable
@ReadOnlyComposable
fun PlaceSearchResult.icon(): ImageVector = place?.category?.icon() ?: type.icon

private val SearchResultType.icon: ImageVector
    get() = when (this) {
        SearchResultType.House -> TripinlyIcons.House
        SearchResultType.Street -> TripinlyIcons.Street
        SearchResultType.Locality -> TripinlyIcons.Village
        SearchResultType.District -> TripinlyIcons.District
        SearchResultType.City -> TripinlyIcons.City
        SearchResultType.County, SearchResultType.State -> TripinlyIcons.Map
        SearchResultType.Country -> TripinlyIcons.Public
        SearchResultType.Place, SearchResultType.Other -> appIcon(null)
    }
