package com.falcon.tripingly.feature.map.presentation.photos

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TextButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.falcon.tripingly.core.designsystem.component.PhotoCornerBadge
import com.falcon.tripingly.core.designsystem.component.PhotoImage
import com.falcon.tripingly.core.designsystem.component.PhotoSize
import com.falcon.tripingly.core.designsystem.component.photoOrigin
import com.falcon.tripingly.core.designsystem.component.SkeletonBox
import com.falcon.tripingly.core.designsystem.theme.TripinglyTheme
import com.falcon.tripingly.core.designsystem.theme.spacing
import com.falcon.tripingly.core.model.photo.Photo
import com.falcon.tripingly.core.model.photo.PhotoOwner
import com.falcon.tripingly.core.model.photo.PhotoStatus
import com.falcon.tripingly.core.model.place.AppealItem
import com.falcon.tripingly.core.ui.photos.rememberPhotoPicker
import com.falcon.tripingly.feature.map.generated.resources.Res
import com.falcon.tripingly.feature.map.generated.resources.map_photos_add_first
import com.falcon.tripingly.feature.map.generated.resources.map_photos_more
import com.falcon.tripingly.feature.map.generated.resources.map_spot_hidden
import com.falcon.tripingly.feature.map.generated.resources.map_stop_no_photos
import com.falcon.tripingly.feature.map.presentation.photos.PhotosViewModel.Action
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

/**
 * The first photos of [owner] in a row, for its details sheet: a tapped one opens full screen in the same viewer as the
 * Photos sheet's, above the details sheet, which stays open under it, the last shows how many more there are and opens them all ([onShowAll]). [onReport] reports the photo
 * open in the viewer. Without photos, whoever may add some ([canAdd]) gets "Add the first photo": the picked ones upload
 * and the Photos sheet opens to show them. [isTripOwner] is the Photos sheet's, so the viewer shows the same Remove and
 * Delete as there. [onAppeal]: Appeal on my photo hidden after reports.
 */
@Composable
fun PhotoStripRoute(
    owner: PhotoOwner,
    canAdd: Boolean,
    onShowAll: () -> Unit,
    onReport: (Photo) -> Unit,
    modifier: Modifier = Modifier,
    isTripOwner: Boolean = false,
    onAppeal: (AppealItem) -> Unit = {},
    viewModel: PhotosViewModel = koinViewModel(key = "photos:$owner") { parametersOf(owner) },
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val pickPhotos = rememberPhotoPicker { images ->
        viewModel.onAction(Action.OnAddPhotos(images))
        onShowAll()
    }
    PhotoStrip(state.viewable, isLoading = state.isLoading, onShowAll = onShowAll, onAction = viewModel::onAction, onAddFirst = pickPhotos.takeIf { canAdd }, modifier = modifier)
    // The details sheet stays open under the viewer, as the Photos sheet does (Shahin, 2026-12-07).
    GalleryViewerOpener(viewModel, isTripOwner = isTripOwner, onReport = onReport, aboveSheet = true, onAppeal = onAppeal)
}

/**
 * Up to [STRIP_TILES] of the ready [photos] side by side, the last "+N" when there are more; skeletons while loading
 * ([isLoading]). Without photos, "No photos yet" with [onAddFirst] as a text button after it, when set.
 */
@Composable
internal fun PhotoStrip(
    photos: List<Photo>,
    isLoading: Boolean,
    onShowAll: () -> Unit,
    onAction: (Action) -> Unit,
    modifier: Modifier = Modifier,
    onAddFirst: (() -> Unit)? = null,
) {
    val ready = photos.filter { it.status == PhotoStatus.Ready }
    when {
        isLoading && ready.isEmpty() -> PhotoStripSkeleton(modifier)
        ready.isEmpty() -> Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                stringResource(Res.string.map_stop_no_photos),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f),
            )
            onAddFirst?.let { TextButton(onClick = it) { Text(stringResource(Res.string.map_photos_add_first)) } }
        }
        else -> Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(TileGap)) {
            val shown = ready.take(STRIP_TILES)
            val more = ready.size - STRIP_TILES + 1
            shown.forEachIndexed { index, photo ->
                val isMore = index == STRIP_TILES - 1 && more > 1
                Box(
                    Modifier
                        .weight(1f)
                        .height(TileHeight)
                        .photoOrigin(photo.id, photo.thumbUrl, PhotoSize.Thumb, MaterialTheme.shapes.small)
                        .clip(MaterialTheme.shapes.small)
                        .clickable { if (isMore) onShowAll() else onAction(Action.OnOpenPhoto(photo.id)) },
                ) {
                    PhotoImage(photoId = photo.id, url = photo.thumbUrl, size = PhotoSize.Thumb, contentDescription = null, modifier = Modifier.fillMaxSize())
                    if (photo.hidden != null && !isMore) PhotoCornerBadge(Icons.Outlined.VisibilityOff, stringResource(Res.string.map_spot_hidden), Modifier.align(Alignment.TopStart))
                    if (isMore) {
                        Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.4f)), contentAlignment = Alignment.Center) {
                            Text(stringResource(Res.string.map_photos_more, more), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = Color.White)
                        }
                    }
                }
            }
            // A short row keeps its tiles the same size as a full one's.
            repeat(STRIP_TILES - shown.size) { Box(Modifier.weight(1f)) }
        }
    }
}

/** The strip's tiles while its photos aren't there yet, as high as the photos. */
@Composable
fun PhotoStripSkeleton(modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(TileGap)) {
        repeat(STRIP_TILES) { SkeletonBox(Modifier.weight(1f).height(TileHeight)) }
    }
}

private const val STRIP_TILES = 4
private val TileHeight = 74.dp
private val TileGap = 6.dp

@Composable
private fun PhotoStripPreviewContent() {
    val states = PhotosPreviewStates().values.toList()
    Column(
        Modifier.background(MaterialTheme.colorScheme.surface).padding(MaterialTheme.spacing.medium),
        verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.medium),
    ) {
        states.forEach { PhotoStrip(it.viewable, isLoading = it.isLoading, onShowAll = {}, onAction = {}, onAddFirst = {}) }
    }
}

@Preview
@Composable
private fun PhotoStripPreview() {
    TripinglyTheme { PhotoStripPreviewContent() }
}

@Preview
@Composable
private fun PhotoStripDarkPreview() {
    TripinglyTheme(darkTheme = true) { PhotoStripPreviewContent() }
}
