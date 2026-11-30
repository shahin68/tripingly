package com.falcon.tripingly.feature.map.presentation.map.ui

import androidx.compose.foundation.background
import com.falcon.tripingly.core.designsystem.component.compactCount
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material.icons.Icons
import androidx.compose.material3.Surface
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.falcon.tripingly.core.designsystem.component.ButtonSize
import com.falcon.tripingly.core.designsystem.component.MessageBannerHost
import com.falcon.tripingly.core.designsystem.component.OsmAttribution
import com.falcon.tripingly.core.designsystem.component.PhotoImage
import com.falcon.tripingly.core.designsystem.component.PhotoSize
import com.falcon.tripingly.core.designsystem.component.PrimaryButton
import com.falcon.tripingly.core.designsystem.component.SecondaryButton
import com.falcon.tripingly.core.designsystem.component.SheetHeader
import com.falcon.tripingly.core.designsystem.component.icon
import com.falcon.tripingly.core.designsystem.component.label
import com.falcon.tripingly.core.designsystem.component.verticalFadingEdge
import com.falcon.tripingly.core.designsystem.theme.TripinglyTheme
import com.falcon.tripingly.core.designsystem.theme.spacing
import com.falcon.tripingly.core.model.place.PlaceCategory
import com.falcon.tripingly.core.model.place.SimilarSpot
import com.falcon.tripingly.core.model.trip.UserSummary
import com.falcon.tripingly.core.ui.UiText
import com.falcon.tripingly.feature.map.generated.resources.Res
import com.falcon.tripingly.feature.map.generated.resources.map_in_trips
import com.falcon.tripingly.feature.map.generated.resources.map_similar_line
import com.falcon.tripingly.feature.map.generated.resources.map_similar_map_place
import com.falcon.tripingly.feature.map.generated.resources.map_similar_mine
import com.falcon.tripingly.feature.map.generated.resources.map_similar_mine_is_new
import com.falcon.tripingly.feature.map.generated.resources.map_similar_keep_mine
import com.falcon.tripingly.feature.map.generated.resources.map_similar_title
import com.falcon.tripingly.feature.map.generated.resources.map_similar_use
import com.falcon.tripingly.feature.map.generated.resources.map_spot_by
import com.falcon.tripingly.feature.map.presentation.map.MapAction
import com.falcon.tripingly.feature.map.presentation.map.SimilarSpotRow
import com.falcon.tripingly.feature.map.presentation.map.preview.previewPlace
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/**
 * Before a new spot goes on the map: spots nearby that may be the same one, my own first ("You already have this
 * spot"), each on a card of its own (board 3 of the custom spots canvas: the cards line up with the header, 12 dp inside
 * and between them, scrolling with the fading edge while Mine is new stays fixed at the bottom). It only asks: Use this
 * spot adds that one as the stop instead, Mine is new makes the new spot (never blocked). For a rename in Edit spot
 * ([isRename]) none can be used instead: Keep mine saves the name, back returns to the sheet.
 */
@Composable
internal fun SimilarSpotsSheet(matches: ImmutableList<SimilarSpotRow>, onAction: (MapAction) -> Unit, onClose: () -> Unit, isRename: Boolean = false) {
    Box {
        Column(Modifier.padding(bottom = MaterialTheme.spacing.large)) {
            SheetHeader(title = stringResource(Res.string.map_similar_title), subtitle = stringResource(Res.string.map_similar_line), onClose = onClose)
            // Too many to fit, the list scrolls: its edges fade where more wait.
            val listState = rememberLazyListState()
            LazyColumn(
                state = listState,
                modifier = Modifier.weight(1f, fill = false).verticalFadingEdge(listState),
                contentPadding = PaddingValues(horizontal = MaterialTheme.spacing.large),
                verticalArrangement = Arrangement.spacedBy(MatchInset),
            ) {
                items(matches, key = { it.spot.place.id }) { row ->
                    SimilarSpotCard(row, onUse = { onAction(MapAction.NewSpot.UseSimilar(row.spot)) }.takeUnless { isRename }, modifier = Modifier.animateItem())
                }
            }
            SecondaryButton(
                text = stringResource(if (isRename) Res.string.map_similar_keep_mine else Res.string.map_similar_mine_is_new),
                onClick = { onAction(if (isRename) MapAction.Spot.KeepName else MapAction.NewSpot.MineIsNew) },
                modifier = Modifier.fillMaxWidth().padding(horizontal = MaterialTheme.spacing.large).padding(top = MaterialTheme.spacing.medium),
            )
        }
        MessageBannerHost(Modifier.align(Alignment.TopCenter))
    }
}

/**
 * One match on its card: its picture, name, kind and distance ("Map place" for an OpenStreetMap place) with its flames at
 * the top end, its photos, description, trips and maker, the OpenStreetMap credit for a map place, and Use this spot
 * ([onUse]) across the card.
 */
@Composable
private fun SimilarSpotCard(row: SimilarSpotRow, onUse: (() -> Unit)?, modifier: Modifier = Modifier) {
    val match = row.spot
    val place = match.place
    Surface(modifier = modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainerLowest) {
        Column(Modifier.padding(MatchInset), verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(MatchInset)) {
                SimilarSpotImage(match)
                Column(Modifier.weight(1f)) {
                    Text(place.name, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Text(
                        text = listOfNotNull(
                            place.category.label(),
                            row.distance?.asString(),
                            stringResource(Res.string.map_similar_map_place).takeUnless { match.isSpot },
                        ).joinToString(" · "),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                // Its flames, also none, at the top end as on the board.
                Row(Modifier.align(Alignment.Top), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.extraSmall)) {
                    Icon(Icons.Outlined.LocalFireDepartment, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(FlameSize))
                    Text(compactCount(place.hotCount), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            if (match.isMine) {
                Text(stringResource(Res.string.map_similar_mine), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
            }
            if (match.photoThumbUrls.isNotEmpty()) {
                Row(horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small)) {
                    match.photoThumbUrls.take(MaxPhotos).forEachIndexed { index, url ->
                        PhotoImage(
                            photoId = "${place.id}-similar-$index",
                            url = url,
                            size = PhotoSize.Thumb,
                            contentDescription = null,
                            modifier = Modifier.size(PhotoTileSize).clip(MaterialTheme.shapes.small),
                        )
                    }
                }
            }
            match.description?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
            facts(match).takeIf { it.isNotEmpty() }?.let {
                Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            // Map places come from OpenStreetMap: credited on their card.
            if (!match.isSpot) OsmAttribution()
            onUse?.let { PrimaryButton(text = stringResource(Res.string.map_similar_use), onClick = it, size = ButtonSize.Small, modifier = Modifier.fillMaxWidth()) }
        }
    }
}

/** Its trips and maker in one line ("In 3 trips · Spot by @anna"), or empty when it has neither. */
@Composable
private fun facts(match: SimilarSpot): String = listOfNotNull(
    match.tripCount.takeIf { it > 0 }?.let { pluralStringResource(Res.plurals.map_in_trips, it, it) },
    match.addedBy?.let { stringResource(Res.string.map_spot_by, it.username) },
).joinToString(" · ")

/** Its cover or first photo in a circle, its kind's icon in one otherwise. */
@Composable
private fun SimilarSpotImage(match: SimilarSpot) {
    val url = match.place.coverThumbUrl ?: match.photoThumbUrls.firstOrNull()
    if (url != null) {
        PhotoImage(
            photoId = match.place.coverImageId ?: "${match.place.id}-similar-0",
            url = url,
            size = PhotoSize.Thumb,
            contentDescription = null,
            modifier = Modifier.size(ImageSize).clip(CircleShape),
        )
    } else {
        Box(Modifier.size(ImageSize).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceVariant), contentAlignment = Alignment.Center) {
            Icon(match.place.category.icon(), contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
        }
    }
}

/** As on Profile's person cards: 12 dp inside the card and between cards. */
private val MatchInset = 12.dp
private val FlameSize = 14.dp
private const val MaxPhotos = 3
private val ImageSize = 40.dp
private val PhotoTileSize = 56.dp

/** One of mine (private, no photos), a spot on the map with photos, trips and its maker, and a map place. */
private val previewMatches = persistentListOf(
    SimilarSpotRow(
        SimilarSpot(previewPlace.copy(id = "s-1", name = "Sunset bench", category = PlaceCategory("viewpoint"), hotCount = 0), description = "The bench above the vineyards", photoThumbUrls = emptyList(), tripCount = 0, isMine = true),
        UiText.Server("12 m"),
    ),
    SimilarSpotRow(
        SimilarSpot(
            previewPlace.copy(id = "s-2", name = "Sunset view", hotCount = 12),
            description = null,
            photoThumbUrls = listOf("https://example.com/1.jpg", "https://example.com/2.jpg"),
            tripCount = 3,
            addedBy = UserSummary("u-2", "anna", "Anna"),
        ),
        UiText.Server("32 m"),
    ),
    SimilarSpotRow(SimilarSpot(previewPlace.copy(id = "s-3", name = "Aussichtspunkt Kahlenberg", hotCount = 0), description = null, photoThumbUrls = emptyList(), tripCount = 0, isSpot = false), UiText.Server("45 m")),
)

@Composable
private fun SimilarSpotsSheetPreviewContent() {
    Column(Modifier.background(MaterialTheme.colorScheme.surface)) { SimilarSpotsSheet(previewMatches, onAction = {}, onClose = {}) }
}

@Preview(heightDp = 900)
@Composable
private fun SimilarSpotsSheetPreview() {
    TripinglyTheme { SimilarSpotsSheetPreviewContent() }
}

@Preview(heightDp = 900)
@Composable
private fun SimilarSpotsSheetDarkPreview() {
    TripinglyTheme(darkTheme = true) { SimilarSpotsSheetPreviewContent() }
}

@Preview(widthDp = 800, heightDp = 360)
@Composable
private fun SimilarSpotsSheetLandscapePreview() {
    TripinglyTheme { SimilarSpotsSheetPreviewContent() }
}
