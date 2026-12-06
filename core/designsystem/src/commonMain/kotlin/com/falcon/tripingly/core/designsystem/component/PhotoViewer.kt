package com.falcon.tripingly.core.designsystem.component

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.node.CompositionLocalConsumerModifierNode
import androidx.compose.ui.node.GlobalPositionAwareModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.currentValueOf
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import coil3.compose.AsyncImagePainter
import coil3.compose.LocalPlatformContext
import coil3.compose.rememberAsyncImagePainter
import coil3.request.ImageRequest
import coil3.request.crossfade
import com.falcon.tripingly.core.designsystem.generated.resources.Res
import com.falcon.tripingly.core.designsystem.generated.resources.like
import com.falcon.tripingly.core.designsystem.generated.resources.photo_viewer_close
import com.falcon.tripingly.core.designsystem.generated.resources.photo_viewer_error_message
import com.falcon.tripingly.core.designsystem.generated.resources.photo_viewer_error_title
import com.falcon.tripingly.core.designsystem.generated.resources.photo_viewer_photo
import com.falcon.tripingly.core.designsystem.generated.resources.photo_viewer_position
import com.falcon.tripingly.core.designsystem.theme.TripinglyTheme
import com.falcon.tripingly.core.designsystem.theme.spacing
import com.falcon.tripingly.core.model.photo.Photo
import com.falcon.tripingly.core.model.photo.PhotoOwner
import com.falcon.tripingly.core.model.photo.PhotoStatus
import com.falcon.tripingly.core.model.place.ImageCredit
import com.falcon.tripingly.core.model.trip.UserSummary
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource
import kotlin.math.abs

/*
 * The app's one full-screen photo viewer (Shahin's picks, 2026-12-06; canvas "Photo viewer"): Look B, Ivy glass bars over
 * the photo; it grows out of the photo that was tapped and shrinks back into it (O1), the black behind it fading in and
 * out; the standard page swipe with no gap; our own zoom (PhotoZoom.kt); a swipe down closes it.
 *
 * It isn't a Dialog: a Dialog's window stops at the iPhone's status and home bars, and swapping one Dialog for another
 * blinked black. The viewer is drawn by [PhotoViewerLayerHost] at the app's root, over every screen, edge to edge, in
 * the same window. Sheets are windows of their own above that root, so a sheet open when the viewer opens slides down
 * while it shows (see [AppBottomSheet]) and comes back after; one opened from the viewer (Report) shows over it.
 */

/** Where a photo shown small sits on screen (see [photoOrigin]): the [PhotoViewer] grows out of it and shrinks back into it. */
internal class PhotoOrigin(
    val bounds: Rect,
    val cornerPx: Float,
    val url: String?,
    val size: PhotoSize,
    val owner: Any,
)

/**
 * The layer at the app's root that holds the open [PhotoViewer] ([show]). The layer, not the screen that opened it, keeps
 * the viewer for as long as it's open: the screen's sheet slides away under it. [requestClose]: the app moved on to
 * another screen, so an open viewer closes.
 */
@Stable
class PhotoViewerLayer {
    internal class Entry(val key: Any, val content: @Composable () -> Unit)

    internal var entry by mutableStateOf<Entry?>(null)
        private set

    /** Each photo shown small, by its id, as last laid out. Read only when the viewer opens or closes. */
    internal val origins = mutableMapOf<String, PhotoOrigin>()

    internal var closeRequests by mutableIntStateOf(0)
        private set

    /** Goes up each time a viewer opens: sheets that were open before it hide (see [AppBottomSheet]). */
    internal var generation by mutableIntStateOf(0)
        private set

    val isOpen: Boolean get() = entry != null

    /**
     * Shows [content] (a screen's [PhotoViewer]) over everything, for [key]'s gallery, until the viewer has closed. Two
     * openers of the same gallery (a sheet sliding away and the one coming up) open it once.
     */
    fun show(key: Any, content: @Composable () -> Unit) {
        if (entry?.key == key) return
        entry = Entry(key, content)
        generation++
    }

    /** An open viewer closes (with its own animation). */
    fun requestClose() {
        if (entry != null) closeRequests++
    }

    internal fun remove(entry: Entry?) {
        if (entry != null && this.entry === entry) this.entry = null
    }
}

/** The app's [PhotoViewerLayer]; `App` provides it and draws it with [PhotoViewerLayerHost]. */
val LocalPhotoViewerLayer = staticCompositionLocalOf { PhotoViewerLayer() }

private val LocalViewerEntry = staticCompositionLocalOf<PhotoViewerLayer.Entry?> { null }

/** Draws the open [PhotoViewer], if any, over everything placed before it. */
@Composable
fun PhotoViewerLayerHost(layer: PhotoViewerLayer, modifier: Modifier = Modifier) {
    val entry = layer.entry ?: return
    key(entry) {
        CompositionLocalProvider(LocalViewerEntry provides entry) {
            Box(modifier.fillMaxSize()) { entry.content() }
        }
    }
}

/**
 * Marks a photo shown small ([photoId], loaded at [size] from [url], clipped to [shape]) as the spot the [PhotoViewer]
 * grows out of when it opens on that photo, and shrinks back into when it closes on it, if it's still in sight then. A tile
 * in a sheet isn't: the sheet slides away while the viewer is open and comes back after, so there the viewer fades out
 * in the middle.
 */
fun Modifier.photoOrigin(photoId: String, url: String?, size: PhotoSize, shape: CornerBasedShape): Modifier =
    this then PhotoOriginElement(photoId, url, size, shape)

private data class PhotoOriginElement(
    val photoId: String,
    val url: String?,
    val size: PhotoSize,
    val shape: CornerBasedShape,
) : ModifierNodeElement<PhotoOriginNode>() {
    override fun create() = PhotoOriginNode(photoId, url, size, shape)

    override fun update(node: PhotoOriginNode) {
        node.photoId = photoId
        node.url = url
        node.size = size
        node.shape = shape
    }
}

private class PhotoOriginNode(
    var photoId: String,
    var url: String?,
    var size: PhotoSize,
    var shape: CornerBasedShape,
) : Modifier.Node(), GlobalPositionAwareModifierNode, CompositionLocalConsumerModifierNode {
    private var layer: PhotoViewerLayer? = null
    private var registeredId: String? = null

    override fun onGloballyPositioned(coordinates: LayoutCoordinates) {
        val layer = currentValueOf(LocalPhotoViewerLayer).also { layer = it }
        val size = coordinates.size.toSize()
        // Mostly out of sight (scrolled away, or a neighbour page of a banner): nothing to grow from or shrink into.
        val visible = coordinates.boundsInWindow()
        if (size.width < 1f || size.height < 1f || visible.width * visible.height < size.width * size.height * MIN_VISIBLE) {
            registeredId?.let(::unregister)
            registeredId = null
            return
        }
        val corner = shape.topStart.toPx(size, currentValueOf(LocalDensity))
        registeredId?.takeIf { it != photoId }?.let(::unregister)
        layer.origins[photoId] = PhotoOrigin(Rect(coordinates.positionInWindow(), size), corner, url, this.size, this)
        registeredId = photoId
    }

    override fun onDetach() {
        registeredId?.let(::unregister)
        registeredId = null
    }

    private fun unregister(id: String) {
        val origins = layer?.origins ?: return
        if (origins[id]?.owner === this) origins.remove(id)
    }
}

/**
 * [photos] full screen, opened on [openPhotoId], over the whole app. Call it only from content handed to
 * [PhotoViewerLayer.show]. While the photo isn't in [photos] yet and [isFinding], the photo it grew out of shows; not
 * found at all, the viewer closes. It closes when [openPhotoId] becomes null, and by ✕, back, a swipe down or a new
 * screen; [onClosed] tells the caller once it has (unless [openPhotoId] already went null).
 *
 * The bars (Shahin, 2026-12-06): a tap shows or hides them; zooming in hides them, and a tap brings them back while the
 * photo stays zoomed; the whole photo again shows them. Pages swipe only while the photo is whole. The bottom card has
 * the photo's credit, its heart ([onToggleLike]) followed by [actions] (Report), and [endActions] at the end (cover, delete).
 */
@Composable
fun PhotoViewer(
    photos: List<Photo>,
    openPhotoId: String?,
    isFinding: Boolean,
    onToggleLike: (Photo) -> Unit,
    onClosed: () -> Unit,
    actions: (Photo) -> List<JoinedButtonSlot> = { emptyList() },
    endActions: (Photo) -> List<JoinedButtonSlot> = { emptyList() },
) {
    val layer = LocalPhotoViewerLayer.current
    val entry = LocalViewerEntry.current
    val scope = rememberCoroutineScope()
    val haptics = rememberHaptics()
    val currentOnClosed by rememberUpdatedState(onClosed)
    val latestOpenId by rememberUpdatedState(openPhotoId)

    // The photo it opened on, found in [photos] once (its index stays the pager's first page).
    val firstId = remember { openPhotoId }
    val startIndex = remember { IntArray(1) { -1 } }
    if (startIndex[0] < 0) startIndex[0] = photos.indexOfFirst { it.id == firstId }
    val isFound = startIndex[0] >= 0

    // 0: the photo sits where it was tapped; 1: full screen. Its spot: where it grows from, or shrinks back to.
    val inspection = LocalInspectionMode.current
    val progress = remember { Animatable(if (inspection) 1f else 0f) }
    var spot by remember { mutableStateOf(firstId?.let { layer.origins[it] }) }
    var closing by remember { mutableStateOf(false) }
    var dragY by remember { mutableFloatStateOf(0f) }
    var isDragging by remember { mutableStateOf(false) }
    var barsShown by remember { mutableStateOf(true) }
    val shownId = remember { arrayOfNulls<String>(1) }

    val close: () -> Unit = {
        if (!closing) {
            closing = true
            scope.launch {
                spot = shownId[0]?.let { layer.origins[it] }
                progress.animateTo(0f, tween(CLOSE_MILLIS, easing = EmphasizedEasing))
                if (latestOpenId != null) currentOnClosed()
                layer.remove(entry)
            }
        }
    }

    LaunchedEffect(Unit) { progress.animateTo(1f, tween(OPEN_MILLIS, easing = EmphasizedEasing)) }
    LaunchedEffect(openPhotoId, isFound, isFinding, photos.isEmpty()) {
        val gone = openPhotoId == null || (!isFound && !isFinding) || (isFound && photos.isEmpty())
        if (gone) close()
    }
    val closeRequests = remember { layer.closeRequests }
    LaunchedEffect(layer.closeRequests) { if (layer.closeRequests != closeRequests) close() }
    NavigationBackHandler(rememberNavigationEventState(NavigationEventInfo.None), onBackCompleted = close)
    // Full screen means the photo alone: the phone's own bars hide while it's open and come back as it closes.
    HideSystemBars(hidden = !closing)

    val glass = rememberHazeState()
    val pxPerDp = LocalDensity.current.density
    CompositionLocalProvider(LocalGlass provides glass) {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val screen = Size(constraints.maxWidth.toFloat(), constraints.maxHeight.toFloat())
            val dragFraction = { (abs(dragY) / (screen.height * DRAG_FULL)).coerceIn(0f, 1f) }

            // The page on show: the pager's, or while it's still being looked for, the photo it grew out of.
            val pagerState = if (isFound) rememberPagerState(initialPage = startIndex[0]) { photos.size } else null
            val current: Photo? = pagerState?.let { photos.getOrNull(it.currentPage) }
            val currentId = current?.id ?: firstId
            shownId[0] = currentId
            val zoom = remember(currentId) { ZoomState() }
            LaunchedEffect(zoom) { snapshotFlow { zoom.isWhole }.drop(1).collect { barsShown = it } }
            val currentAspect = current?.aspect() ?: currentId?.let { layer.origins[it] }?.bounds?.aspect()
            val onTap = { barsShown = !barsShown }

            Box(Modifier.fillMaxSize().hazeSource(glass)) {
                // The black fades in as it opens, and out as it closes or is pulled down.
                Box(Modifier.fillMaxSize().graphicsLayer { alpha = progress.value * (1f - dragFraction()) }.background(Color.Black))
                Box(
                    Modifier
                        .fillMaxSize()
                        .draggable(
                            state = rememberDraggableState { delta ->
                                val wasPast = abs(dragY) > screen.height * CLOSE_DRAG
                                dragY += delta
                                if (!wasPast && abs(dragY) > screen.height * CLOSE_DRAG) haptics.threshold()
                            },
                            orientation = Orientation.Vertical,
                            enabled = zoom.isWhole && !closing,
                            onDragStarted = { isDragging = true },
                            onDragStopped = { velocity ->
                                isDragging = false
                                if (abs(dragY) > screen.height * CLOSE_DRAG || abs(velocity) > CLOSE_FLING_DP_PER_S * pxPerDp) {
                                    close()
                                } else {
                                    animate(dragY, 0f, animationSpec = spring()) { value, _ -> dragY = value }
                                }
                            },
                        )
                        .graphicsLayer {
                            val p = progress.value
                            val dragScale = 1f - DRAG_SHRINK * dragFraction()
                            val from = spot
                            if (from == null) {
                                // Nowhere to grow from (or shrink to): it fades and scales in the middle.
                                val k = (FADE_START_SCALE + (1f - FADE_START_SCALE) * p) * dragScale
                                scaleX = k
                                scaleY = k
                                translationY = dragY
                                alpha = p
                                clip = false
                            } else {
                                val fit = fitRect(currentAspect, screen)
                                val target = rectAround(fit.center + Offset(0f, dragY), fit.width * dragScale, fit.height * dragScale)
                                val picture = lerp(coverRect(fit.size, from.bounds), target, p)
                                val k = picture.width / fit.width
                                val translation = picture.center - screen.center()
                                scaleX = k
                                scaleY = k
                                translationX = translation.x
                                translationY = translation.y
                                alpha = 1f
                                // The window it shows through: the small photo's, opening to the whole (pulled) screen.
                                val window = lerp(from.bounds, rectAround(screen.center() + Offset(0f, dragY), screen.width * dragScale, screen.height * dragScale), p)
                                val pivot = screen.center()
                                fun toLocal(point: Offset) = (point - translation - pivot) / k + pivot
                                shape = RoundRectShape(Rect(toLocal(window.topLeft), toLocal(window.bottomRight)), from.cornerPx * (1f - p) / k)
                                clip = p < 1f
                            }
                        },
                ) {
                    if (pagerState != null) {
                        HorizontalPager(
                            state = pagerState,
                            modifier = Modifier.fillMaxSize(),
                            key = { photos[it].id },
                            userScrollEnabled = zoom.isWhole && !closing,
                            beyondViewportPageCount = 1,
                        ) { page ->
                            val photo = photos[page]
                            val own = remember { ZoomState() }
                            ViewerPage(
                                image = PageImage(photo.id, photo.displayUrl, PhotoSize.Display, photo.aspect(), placeholderKey(layer, photo.id)),
                                zoom = if (page == pagerState.currentPage) zoom else own,
                                onTap = onTap,
                            )
                        }
                    } else {
                        val from = firstId?.let { layer.origins[it] }
                        if (firstId != null && from != null) {
                            ViewerPage(PageImage(firstId, from.url, from.size, from.bounds.aspect(), null), zoom, onTap)
                        }
                    }
                }
            }

            // The bars: hidden by a tap, while zoomed in, pulled down or closing; they fade in with the photo.
            val barsAlpha by animateFloatAsState(if (barsShown && !closing && !isDragging) 1f else 0f, tween(BARS_MILLIS))
            if (barsAlpha > 0f) {
                val barsModifier = Modifier.graphicsLayer { alpha = barsAlpha * progress.value }
                ViewerTopBar(
                    position = pagerState?.let { it.currentPage + 1 },
                    count = photos.size,
                    onClose = close,
                    modifier = barsModifier.align(Alignment.TopCenter),
                )
                if (current != null) {
                    ViewerBottomCard(
                        photo = current,
                        startButtons = listOf<JoinedButtonSlot>({ shape -> LikeJoinedButton(current, shape) { onToggleLike(current) } }) + actions(current),
                        endButtons = endActions(current),
                        modifier = barsModifier.align(Alignment.BottomCenter),
                    )
                }
            }
            // Full screen, so the viewer shows the app's messages itself, below its top bar.
            MessageBannerHost(
                Modifier
                    .align(Alignment.TopCenter)
                    .windowInsetsPadding(viewerInsets.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
                    .padding(top = GlassButtonDefaults.Size + MaterialTheme.spacing.medium),
            )
        }
    }
}

/** One page's picture: [url] at [size], [aspect] (width / height) when known, and the smaller copy already in memory to show first. */
private data class PageImage(val id: String, val url: String?, val size: PhotoSize, val aspect: Float?, val placeholderKey: String?)

/**
 * One photo, as large as fits, zoomed by [zoom]. It never fades in and never shimmers: the copy already on screen (the
 * tapped tile's) shows at once and the full photo replaces it when it's there; with none, the page stays black until
 * then (Shahin, 2026-12-06). Couldn't load: a picture and Try again.
 */
@Composable
private fun ViewerPage(image: PageImage, zoom: ZoomState, onTap: () -> Unit) {
    val context = LocalPlatformContext.current
    val request = remember(context, image) { viewerRequest(context, image) }
    val painter = rememberAsyncImagePainter(request)
    val state by painter.state.collectAsState()
    if (state is AsyncImagePainter.State.Error || image.url == null) {
        // Always on black, so its colours are dark ones.
        TripinglyTheme(darkTheme = true) {
            ErrorScreen(
                onRetry = { painter.restart() }.takeIf { image.url != null },
                title = stringResource(Res.string.photo_viewer_error_title),
                message = stringResource(Res.string.photo_viewer_error_message),
                illustration = Illustration.PhotoError,
                contentPadding = PaddingValues(vertical = GlassButtonDefaults.Size + MaterialTheme.spacing.medium),
                modifier = Modifier.windowInsetsPadding(viewerInsets),
            )
        }
        return
    }
    BoxWithConstraints(Modifier.fillMaxSize().photoZoom(zoom, onTap), contentAlignment = Alignment.Center) {
        val page = Size(constraints.maxWidth.toFloat(), constraints.maxHeight.toFloat())
        val fit = fitRect(image.aspect, page).size
        SideEffect {
            zoom.layoutSize = page
            zoom.contentSize = fit
        }
        val density = LocalDensity.current
        Image(
            painter = painter,
            contentDescription = null,
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .size(with(density) { fit.width.toDp() }, with(density) { fit.height.toDp() })
                .graphicsLayer {
                    scaleX = zoom.scale
                    scaleY = zoom.scale
                    translationX = zoom.offset.x
                    translationY = zoom.offset.y
                },
        )
    }
}

/**
 * The photo's request, under the same memory key as everywhere ([photoRequest]), so a photo already loaded shows at
 * once. The copy on screen when it was tapped ([PageImage.placeholderKey]) shows until it's there. No crossfade (the
 * image loader's default): a fade from the smaller copy read as a blink. Full size, for zooming in.
 */
private fun viewerRequest(context: coil3.PlatformContext, image: PageImage): ImageRequest {
    val key = "photo:${image.id}:${image.size.key}"
    return ImageRequest.Builder(context)
        .data(image.url)
        .memoryCacheKey(key)
        .diskCacheKey(key)
        .placeholderMemoryCacheKey(image.placeholderKey?.takeIf { it != key })
        .crossfade(false)
        .size(coil3.size.Size.ORIGINAL)
        .build()
}

/** The copy of [photoId] most likely in memory: the one its tile shows, or else its thumbnail (the gallery's grid). */
private fun placeholderKey(layer: PhotoViewerLayer, photoId: String): String =
    "photo:$photoId:${(layer.origins[photoId]?.size ?: PhotoSize.Thumb).key}"

/** ✕ at the start, "2 / 5" in the middle (with more than one photo). */
@Composable
private fun ViewerTopBar(position: Int?, count: Int, onClose: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier
            .fillMaxWidth()
            .windowInsetsPadding(viewerInsets.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
            .padding(MaterialTheme.spacing.medium),
    ) {
        GlassIconButton(onClick = onClose, modifier = Modifier.align(Alignment.CenterStart)) {
            Icon(Icons.Default.Close, contentDescription = stringResource(Res.string.photo_viewer_close))
        }
        if (position != null && count > 1) {
            val spoken = stringResource(Res.string.photo_viewer_photo, position, count)
            GlassSurface(
                shape = CircleShape,
                modifier = Modifier.align(Alignment.Center).height(GlassButtonDefaults.Size).semantics { contentDescription = spoken },
            ) {
                Box(Modifier.fillMaxHeight().padding(horizontal = MaterialTheme.spacing.medium), contentAlignment = Alignment.Center) {
                    Text(stringResource(Res.string.photo_viewer_position, position, count), style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}

/**
 * One glass card at the bottom, at most [CardMaxWidth] wide (landscape): the credit (a Commons image's author and
 * licence, or who uploaded the photo), then [startButtons] at the start and [endButtons] at the end, each joined.
 */
@Composable
private fun ViewerBottomCard(
    photo: Photo,
    startButtons: List<JoinedButtonSlot>,
    endButtons: List<JoinedButtonSlot>,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier
            .fillMaxWidth()
            .windowInsetsPadding(viewerInsets.only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal))
            .padding(MaterialTheme.spacing.medium),
        contentAlignment = Alignment.BottomCenter,
    ) {
        // Concentric: the buttons' round ends plus the card's padding.
        GlassSurface(
            shape = RoundedCornerShape(JoinedButtonDefaults.Height / 2 + MaterialTheme.spacing.small),
            modifier = Modifier.widthIn(max = CardMaxWidth).fillMaxWidth(),
        ) {
            Column(Modifier.padding(MaterialTheme.spacing.small), verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small)) {
                val creditModifier = Modifier.padding(horizontal = MaterialTheme.spacing.small)
                val credit = photo.credit
                val uploader = photo.uploader
                when {
                    credit != null -> CommonsCredit(credit = credit, cropped = false, maxLines = 2, modifier = creditModifier)
                    uploader != null -> Text(
                        text = uploader.photoByText(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = creditModifier,
                    )
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    JoinedButtons(startButtons)
                    if (endButtons.isNotEmpty()) JoinedButtons(endButtons)
                }
            }
        }
    }
}

/** The photo's heart in a [JoinedButtons] group, as [HotJoinedButton] is the flame's: filled red while I like it, popping when I do. */
@Composable
private fun LikeJoinedButton(photo: Photo, shape: Shape, onToggle: () -> Unit) {
    var burst by remember { mutableIntStateOf(0) }
    val haptics = rememberHaptics()
    Surface(
        checked = photo.likedByMe,
        onCheckedChange = { like ->
            if (like) burst++
            haptics.toggle(like)
            onToggle()
        },
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceVariant,
        contentColor = MaterialTheme.colorScheme.onSurface,
    ) {
        Row(
            modifier = Modifier.padding(JoinedButtonDefaults.Padding),
            horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.extraSmall),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BurstIcon(
                icon = if (photo.likedByMe) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                contentDescription = stringResource(Res.string.like),
                tint = if (photo.likedByMe) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
                burst = burst,
                modifier = Modifier.size(JoinedButtonDefaults.IconSize),
            )
            Text(compactCount(photo.likeCount), style = MaterialTheme.typography.labelLarge)
        }
    }
}

/** A photo's heart on a small pill so it reads on any photo: the gallery grid's tiles. */
@Composable
fun PhotoLike(photo: Photo, onToggle: () -> Unit, modifier: Modifier = Modifier) {
    // A see-through colour isn't one of the theme's, so Surface can't tell its content colour by itself: the count was black in dark mode.
    Surface(shape = CircleShape, color = MaterialTheme.colorScheme.surface.copy(alpha = 0.9f), contentColor = MaterialTheme.colorScheme.onSurface, modifier = modifier) {
        LikeButton(liked = photo.likedByMe, count = photo.likeCount, onToggle = onToggle, modifier = Modifier.padding(horizontal = MaterialTheme.spacing.small))
    }
}

/** A rounded window at [rect] (in the layer's own pixels), for the viewer's clip while it grows or shrinks. */
private class RoundRectShape(private val rect: Rect, private val radius: Float) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline =
        Outline.Rounded(RoundRect(rect, CornerRadius(radius)))
}

private fun Photo.aspect(): Float? {
    val w = width ?: return null
    val h = height ?: return null
    return if (w > 0 && h > 0) w.toFloat() / h else null
}

private fun Rect.aspect(): Float? = if (width > 0f && height > 0f) width / height else null

private fun Size.center() = Offset(width / 2f, height / 2f)

/** A picture of [aspect] as large as fits in [box], in its middle; the whole box when the aspect isn't known. */
private fun fitRect(aspect: Float?, box: Size): Rect {
    if (aspect == null || box.height <= 0f) return Rect(Offset.Zero, box)
    val size = if (box.width / box.height > aspect) Size(box.height * aspect, box.height) else Size(box.width, box.width / aspect)
    return rectAround(box.center(), size.width, size.height)
}

/** A picture shaped like [picture] covering [box] (cropped, as the small photo shows it), on the box's middle. */
private fun coverRect(picture: Size, box: Rect): Rect {
    if (picture.width <= 0f || picture.height <= 0f) return box
    val k = maxOf(box.width / picture.width, box.height / picture.height)
    return rectAround(box.center, picture.width * k, picture.height * k)
}

/** A [width] × [height] rectangle with its middle at [center]. */
private fun rectAround(center: Offset, width: Float, height: Float) =
    Rect(center.x - width / 2f, center.y - height / 2f, center.x + width / 2f, center.y + height / 2f)

private fun lerp(from: Rect, to: Rect, t: Float) = Rect(
    left = from.left + (to.left - from.left) * t,
    top = from.top + (to.top - from.top) * t,
    right = from.right + (to.right - from.right) * t,
    bottom = from.bottom + (to.bottom - from.bottom) * t,
)

/** Material's emphasized decelerate, both ways: it opens and closes slowing down (as the trip card does). */
private val EmphasizedEasing = CubicBezierEasing(0.2f, 0f, 0f, 1f)
private const val OPEN_MILLIS = 350
private const val CLOSE_MILLIS = 300
private const val BARS_MILLIS = 200
private const val FADE_START_SCALE = 0.9f

/** Pulled down this far (of the screen's height), or flung, it closes; less springs back. */
private const val CLOSE_DRAG = 0.2f
private const val CLOSE_FLING_DP_PER_S = 1000f

/** Pulled down half the screen, the photo is as small as it gets (by [DRAG_SHRINK]) and the black is gone. */
private const val DRAG_FULL = 0.5f
private const val DRAG_SHRINK = 0.3f

/** A small photo at least this much in sight is where the viewer grows from or shrinks into. */
private const val MIN_VISIBLE = 0.5f

/** The bottom card's widest (landscape, tablets). */
private val CardMaxWidth = 480.dp

private fun previewPhoto(id: String, likes: Int, liked: Boolean, credit: ImageCredit? = null, uploader: UserSummary? = null) = Photo(
    id = id,
    owner = PhotoOwner.Place("place"),
    status = PhotoStatus.Ready,
    thumbUrl = null,
    displayUrl = null,
    width = 1600,
    height = 1200,
    likeCount = likes,
    likedByMe = liked,
    uploader = uploader,
    credit = credit,
)

private val previewViewerPhotos = listOf(
    previewPhoto(
        id = "1",
        likes = 12,
        liked = true,
        credit = ImageCredit(
            author = "Benh Lieu Song",
            title = null,
            license = "CC BY-SA 3.0",
            licenseUrl = null,
            sourceUrl = "https://commons.wikimedia.org/wiki/File:Tour_Eiffel.jpg",
        ),
    ),
    previewPhoto(id = "2", likes = 0, liked = false, uploader = UserSummary(id = "u1", username = "anna", displayName = "Anna")),
)

/** The bars over a photo that couldn't load (previews have no network), in both themes. */
@Composable
private fun PhotoViewerPreviewContent(openPhotoId: String) {
    PhotoViewer(
        photos = previewViewerPhotos,
        openPhotoId = openPhotoId,
        isFinding = false,
        onToggleLike = {},
        onClosed = {},
        actions = { _ -> listOf<JoinedButtonSlot>({ shape -> JoinedButton(Icons.Outlined.Flag, "Report", shape, onClick = {}) }) },
    )
}

@Preview
@Composable
private fun PhotoViewerPreview() {
    TripinglyTheme { PhotoViewerPreviewContent("1") }
}

@Preview(widthDp = 800, heightDp = 360)
@Composable
private fun PhotoViewerLandscapeDarkPreview() {
    TripinglyTheme(darkTheme = true) { PhotoViewerPreviewContent("2") }
}

@Composable
private fun PhotoLikePreviewContent() {
    Row(Modifier.background(Color.DarkGray).padding(8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        PhotoLike(photo = previewViewerPhotos[0], onToggle = {})
        PhotoLike(photo = previewViewerPhotos[1], onToggle = {})
    }
}

@Preview
@Composable
private fun PhotoLikePreview() {
    TripinglyTheme { PhotoLikePreviewContent() }
}

@Preview
@Composable
private fun PhotoLikeDarkPreview() {
    TripinglyTheme(darkTheme = true) { PhotoLikePreviewContent() }
}
