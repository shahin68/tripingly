package com.falcon.tripingly.feature.map.presentation.map.ui

import com.falcon.tripingly.core.model.place.PlaceDetails
import com.falcon.tripingly.core.designsystem.component.BannerHotButton
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import androidx.compose.ui.unit.dp
import com.falcon.tripingly.core.designsystem.component.PhotoImage
import com.falcon.tripingly.core.designsystem.component.PhotoSize
import com.falcon.tripingly.core.designsystem.component.photoOrigin
import com.falcon.tripingly.core.designsystem.theme.TripinglyTheme
import com.falcon.tripingly.core.model.place.PlaceCategory
import com.falcon.tripingly.core.model.place.PlaceImage
import com.falcon.tripingly.feature.map.generated.resources.Res
import com.falcon.tripingly.feature.map.generated.resources.map_place_images
import com.falcon.tripingly.core.designsystem.component.photoByText
import com.falcon.tripingly.feature.map.presentation.map.preview.previewPlaceImages
import org.jetbrains.compose.resources.stringResource
import com.falcon.tripingly.core.designsystem.component.PhotoBanner
import com.falcon.tripingly.core.designsystem.component.PinMark
import com.falcon.tripingly.core.designsystem.component.BannerCount
import com.falcon.tripingly.core.designsystem.component.BannerCountButton
import com.falcon.tripingly.core.designsystem.component.JoinedButtonSlot
import com.falcon.tripingly.core.designsystem.component.JoinedButtons
import androidx.compose.material.icons.automirrored.outlined.Comment
import com.falcon.tripingly.feature.map.generated.resources.map_stop_comment

/**
 * The top of the place card: its images swiped through in a photo banner ([pagerState]), with its name, its [subtitle],
 * which image shows ("1 / 2") and who took it ("Photo by @handle"), and on their right its flame and its [comments], as on
 * a stop (Shahin, 2026-12-13). A tapped
 * image opens full screen ([onOpen]). [images] is null while the place loads; a place without images is a tinted panel,
 * whose tap opens its photos ([onOpenPhotos]).
 */
@Composable
internal fun PlaceBanner(
    name: String,
    subtitle: String,
    category: PlaceCategory,
    /** Its flame on the photo; null where it has none (an address, a spot nobody can flame) or it shows elsewhere. */
    flame: PlaceFlame?,
    images: List<PlaceImage>?,
    pagerState: PagerState,
    onOpen: (index: Int) -> Unit,
    onOpenPhotos: (() -> Unit)?,
    modifier: Modifier = Modifier,
    /** Its comments next to the flame, as on a stop; null where it has none (only custom spots on Spotlight). */
    comments: PlaceComments? = null,
) {
    val position = imagePosition(images.orEmpty().size, pagerState.currentPage)
    val photoBy = images?.getOrNull(pagerState.currentPage)?.uploader?.photoByText()
    val description = stringResource(Res.string.map_place_images)
    // One slot while the images stay the same, so a swipe or a card update doesn't run the pager again.
    val currentOnOpen by rememberUpdatedState(onOpen)
    val pager = remember(images, pagerState, description) { pagerImages(images, pagerState, description) { currentOnOpen(it) } }
    PhotoBanner(
        title = name,
        subtitle = AnnotatedString(listOfNotNull(subtitle, position, photoBy).joinToString(" · ")),
        modifier = modifier,
        // Loading, the photo's grey waits; a place without images has none to wait for.
        image = if (images?.isEmpty() == true) null else pager,
        onClick = onOpenPhotos.takeIf { images?.isEmpty() == true },
        mark = { PinMark(category, isStop = false) },
        trailing = {
            // One joined group of glass pills, as on a stop: the flame I can give, then the comments. My own spot's
            // flames are plain, as only what can be tapped gets a pill.
            if (flame != null && flame.onToggle == null) BannerCount(Icons.Outlined.LocalFireDepartment, flame.count)
            val commentsLabel = stringResource(Res.string.map_stop_comment)
            val onToggle = flame?.onToggle
            val hot: JoinedButtonSlot? = if (flame != null && onToggle != null) {
                { shape -> BannerHotButton(flame.hot, flame.count, onToggle, shape = shape) }
            } else {
                null
            }
            val comment: JoinedButtonSlot? = if (comments != null) {
                { shape -> BannerCountButton(Icons.AutoMirrored.Outlined.Comment, commentsLabel, comments.count, onClick = comments.onOpen, shape = shape) }
            } else {
                null
            }
            val pills = listOfNotNull(hot, comment)
            if (pills.isNotEmpty()) JoinedButtons(pills)
        },
    )
}

/**
 * A place's flame on its photo, 0 too, on any spot or place anyone can flame (Shahin, 2026-11-30): [onToggle] gives
 * or takes mine back; null on my own spot, which shows its count only.
 */
internal data class PlaceFlame(val count: Int, val hot: Boolean, val onToggle: (() -> Unit)?)

/** A custom spot's comments on its photo: their [count], 0 too, and [onOpen] opens them (Shahin, 2026-12-13). */
internal data class PlaceComments(val count: Int, val onOpen: () -> Unit)

/** [PlaceDetails]' flame, where anyone can give one; null while they load. */
internal fun PlaceDetails?.flame(onToggle: () -> Unit): PlaceFlame? =
    if (this == null || !showsHot) null else PlaceFlame(hotCount, hotByMe, onToggle.takeIf { canMarkHot })

/**
 * [images] swiped through (a place's, or a stop's cover then its place's); while they load (null), the photo's grey
 * waits. An image with only a thumbnail (a stop's own cover) shows that.
 */
internal fun pagerImages(images: List<PlaceImage>?, pagerState: PagerState, description: String, onOpen: (index: Int) -> Unit): @Composable BoxScope.() -> Unit = {
    if (images != null) {
        HorizontalPager(state = pagerState, modifier = Modifier.fillMaxSize(), key = { images[it].id }) { page ->
            // The display size: a thumbnail is too small for the card, and the viewer opens from cache.
            val image = images[page]
            val url = image.displayUrl ?: image.thumbUrl
            val size = if (image.displayUrl != null) PhotoSize.Display else PhotoSize.Thumb
            PhotoImage(
                photoId = image.id,
                url = url,
                size = size,
                contentDescription = description,
                // The viewer grows out of it, and shrinks back into it.
                modifier = Modifier.fillMaxSize().photoOrigin(image.id, url, size, MaterialTheme.shapes.large).clickable { onOpen(page) },
            )
        }
    }
}

/** Loading, a place without images (its category icon), and a place with images. */
internal class PlaceImageStripPreviewStates : PreviewParameterProvider<List<PlaceImage>?> {
    override val values = sequenceOf(null, emptyList(), previewPlaceImages)
}

@Preview
@Composable
private fun PlaceBannerPreview(@PreviewParameter(PlaceImageStripPreviewStates::class) images: List<PlaceImage>?) {
    TripinglyTheme {
        PlaceBanner("Peterskirche", "Attraction · Innere Stadt", PlaceCategory("attraction"), PlaceFlame(2_300, hot = true, onToggle = {}), images, rememberPagerState { images.orEmpty().size }, onOpen = {}, onOpenPhotos = {}, modifier = Modifier.width(320.dp))
    }
}

@Preview
@Composable
private fun PlaceBannerDarkPreview() {
    TripinglyTheme(darkTheme = true) {
        PlaceBanner("Peterskirche", "Attraction", PlaceCategory("attraction"), PlaceFlame(0, hot = false, onToggle = null), emptyList(), rememberPagerState { 0 }, onOpen = {}, onOpenPhotos = {}, modifier = Modifier.width(320.dp))
    }
}
