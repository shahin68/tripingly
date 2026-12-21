package com.pindover.core.designsystem.component

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.graphics.painter.Painter
import com.pindover.core.model.place.PlaceSearchResult
import com.pindover.core.model.place.SearchResultType

/**
 * What a search result is, at a glance (Shahin, 2026-11-20: several "Bratislava" results looked the same): our
 * places by their category, as on their pins; addresses, streets, towns, regions and countries by their kind.
 */
@Composable
@ReadOnlyComposable
fun PlaceSearchResult.icon(): Painter = place?.category?.icon() ?: type.icon

private val SearchResultType.icon: Painter
    get() = when (this) {
        SearchResultType.House -> PindoverIcons.House
        SearchResultType.Street -> PindoverIcons.Street
        SearchResultType.Locality -> PindoverIcons.Village
        SearchResultType.District -> PindoverIcons.District
        SearchResultType.City -> PindoverIcons.City
        SearchResultType.County, SearchResultType.State -> PindoverIcons.Map
        SearchResultType.Country -> PindoverIcons.Public
        SearchResultType.Place, SearchResultType.Other -> appIcon(null)
    }
