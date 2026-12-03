package com.falcon.tripingly.feature.social.presentation.explore

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.falcon.tripingly.core.common.util.NumberUtils
import com.falcon.tripingly.core.designsystem.component.BannerCount
import com.falcon.tripingly.core.designsystem.component.PhotoBanner
import com.falcon.tripingly.core.designsystem.component.PhotoImage
import com.falcon.tripingly.core.designsystem.component.PhotoSize
import com.falcon.tripingly.core.designsystem.component.PinMark
import com.falcon.tripingly.core.designsystem.component.label
import com.falcon.tripingly.core.designsystem.component.skeleton
import com.falcon.tripingly.core.designsystem.theme.TripinglyTheme
import com.falcon.tripingly.core.designsystem.theme.spacing
import com.falcon.tripingly.core.model.social.NearbyPlace
import com.falcon.tripingly.core.ui.UiText
import com.falcon.tripingly.feature.social.generated.resources.Res
import com.falcon.tripingly.feature.social.generated.resources.social_nearby_distance_km
import com.falcon.tripingly.feature.social.generated.resources.social_nearby_distance_m
import com.falcon.tripingly.feature.social.presentation.component.previewNearbyPlaces

/**
 * A spot: the pin card's photo banner (Shahin, 2026-11-23), its name and city · distance (or either, or kind) at the bottom
 * start and its flame at the bottom end; without a photo, the tinted panel with its kind's mark.
 */
@Composable
internal fun SpotTile(place: NearbyPlace, onOpen: () -> Unit, modifier: Modifier = Modifier) {
    PhotoBanner(
        title = place.name,
        // Near me on: "Wien · 1.2 km"; off: "Wien"; no city: just the distance, else the kind (Shahin, 2026-12-02).
        subtitle = AnnotatedString(
            listOfNotNull(place.city, place.distanceMeters?.let { distanceText(it).asString() })
                .joinToString(" · ")
                .ifEmpty { place.category.label() },
        ),
        image = coverOf(place),
        modifier = modifier.skeleton(MaterialTheme.shapes.large),
        height = Dp.Unspecified,
        titleStyle = MaterialTheme.typography.titleSmall,
        titleMaxLines = 2,
        onClick = onOpen,
        mark = { PinMark(place.category, isStop = false) },
        trailing = { if (place.hotCount > 0) BannerCount(Icons.Outlined.LocalFireDepartment, place.hotCount) },
    )
}

/** The spot's cover filling its tile; null without one. */
private fun coverOf(place: NearbyPlace): (@Composable BoxScope.() -> Unit)? = place.coverImageId?.let { id ->
    { PhotoImage(photoId = id, url = place.coverThumbUrl, size = PhotoSize.Thumb, contentDescription = null, modifier = Modifier.fillMaxSize()) }
}

/** "350 m" or "2.4 km" from me. */
internal fun distanceText(meters: Int): UiText =
    if (meters < 1000) {
        UiText.Resource(Res.string.social_nearby_distance_m, meters)
    } else {
        UiText.Resource(Res.string.social_nearby_distance_km, NumberUtils.kilometers(meters))
    }

/** Tiles with a photo's place and without one. */
@Composable
private fun SpotTilePreviewContent() {
    Row(
        modifier = Modifier.background(MaterialTheme.colorScheme.background).padding(MaterialTheme.spacing.medium),
        horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small),
    ) {
        previewNearbyPlaces.take(3).forEach { place ->
            SpotTile(place, onOpen = {}, modifier = Modifier.size(width = 112.dp, height = 157.dp))
        }
    }
}

@Preview
@Composable
private fun SpotTilePreview() {
    TripinglyTheme { SpotTilePreviewContent() }
}

@Preview
@Composable
private fun SpotTileDarkPreview() {
    TripinglyTheme(darkTheme = true) { SpotTilePreviewContent() }
}
