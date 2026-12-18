package com.falcon.tripingly.core.designsystem.component

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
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
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import kotlin.math.roundToInt
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionOnScreen
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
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
import kotlinx.coroutines.flow.first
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
 * The one exception is the Photos sheet (Shahin, 2026-12-07): it stays open, and the viewer opened from it is drawn
 * in a full-screen layer above that sheet ([PhotoViewerLayer.show]'s sheet), growing out of its tile and shrinking
 * back into it.
 */

/**
 * [photos] full screen, opened on [openPhotoId], over the whole app. Call it only from content handed to
 * [PhotoViewerLayer.show]. While the photo isn't in [photos] yet and [isFinding], the photo it grew out of shows; not
 * found at all, the viewer closes. It closes when [openPhotoId] becomes null, and by ✕, back, a swipe down or a new
 * screen; [onClosed] tells the caller once it has (unless [openPhotoId] already went null).
 *
 * The bars (Shahin, 2026-12-06): a tap shows or hides them; zooming in hides them, and a tap brings them back while the
 * photo stays zoomed; the whole photo again shows them. Pages swipe only while the photo is whole. The bottom card has
 * the photo's credit, its heart ([onToggleLike]) followed by [actions] (Report), and [endActions] at the end (cover, delete).
 * Buttons that come or go between photos bloom in and out by their [ViewerAction.key] (Shahin, 2026-12-07).
 */
@Composable
fun PhotoViewer(
    photos: List<Photo>,
    openPhotoId: String?,
    isFinding: Boolean,
    onToggleLike: (Photo) -> Unit,
    onClosed: () -> Unit,
    actions: (Photo) -> List<ViewerAction> = { emptyList() },
    endActions: (Photo) -> List<ViewerAction> = { emptyList() },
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
    var spot by remember { mutableStateOf(firstId?.let { layer.origin(it) }) }
    var closing by remember { mutableStateOf(false) }
    var dragY by remember { mutableFloatStateOf(0f) }
    var isDragging by remember { mutableStateOf(false) }
    var barsShown by remember { mutableStateOf(true) }
    val shownId = remember { arrayOfNulls<String>(1) }
    // The shown page's zoom: closing while zoomed in eases it back to the whole photo alongside the close.
    val shownZoom = remember { arrayOfNulls<ZoomState>(1) }

    // Set once its own close has run to the end.
    val finished = remember { BooleanArray(1) }
    // toItsPhoto: it shrinks back into the photo it showed; else it fades out where it is (no photo to go back to).
    val closeTo: (toItsPhoto: Boolean) -> Unit = { toItsPhoto ->
        if (!closing) {
            closing = true
            scope.launch {
                spot = if (toItsPhoto) shownId[0]?.let { layer.origin(it) } else null
                val spec = tween<Float>(CLOSE_MILLIS, easing = EmphasizedEasing)
                shownZoom[0]?.takeUnless { it.isWhole }?.launch(this) { zoomOut(spec) }
                progress.animateTo(0f, spec)
                finished[0] = true
                if (latestOpenId != null) currentOnClosed()
                layer.remove(entry)
            }
        }
    }
    val close: () -> Unit = { closeTo(true) }
    // Gone before its close ran to the end (the sheet it was drawn above left with its screen): the layer is free for
    // the next one. The caller isn't told: the whole app may be building itself anew (a rotation), and its photo opens
    // again then.
    DisposableEffect(Unit) {
        onDispose { if (!finished[0]) layer.remove(entry) }
    }

    // It starts growing only once it's laid out and on screen, wherever it opens from: a new layer (above a sheet,
    // a window of its own on Android) takes a few frames to show, and an animation started at once was already far
    // along by then, so it looked like a jump instead of growing out of the photo (Shahin, 2026-12-07).
    var placed by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        snapshotFlow { placed }.first { it }
        repeat(SHOWN_FRAMES) { withFrameNanos {} }
        if (!closing) progress.animateTo(1f, tween(OPEN_MILLIS, easing = EmphasizedEasing))
    }
    LaunchedEffect(openPhotoId, isFound, isFinding, photos.isEmpty()) {
        val gone = openPhotoId == null || (!isFound && !isFinding) || (isFound && photos.isEmpty())
        if (gone) close()
    }
    val closeRequests = remember { layer.closeRequests }
    LaunchedEffect(layer.closeRequests) { if (layer.closeRequests != closeRequests) closeTo(!layer.closesInPlace) }
    NavigationBackHandler(rememberNavigationEventState(NavigationEventInfo.None), onBackCompleted = close)
    // The phone's bars stay; their icons are light over the black while it's open.
    LightSystemBarIcons(light = !closing)

    val glass = rememberHazeState()
    val pxPerDp = LocalDensity.current.density
    CompositionLocalProvider(LocalGlass provides glass) {
        // Where the viewer itself is on the screen: the small photos' places are measured there too.
        var viewerOnScreen by remember { mutableStateOf(Offset.Zero) }
        BoxWithConstraints(Modifier.fillMaxSize().onGloballyPositioned {
                viewerOnScreen = it.positionOnScreen()
                placed = true
            }) {
            val screen = Size(constraints.maxWidth.toFloat(), constraints.maxHeight.toFloat())
            val dragFraction = { (abs(dragY) / (screen.height * DRAG_FULL)).coerceIn(0f, 1f) }

            // The page on show: the pager's, or while it's still being looked for, the photo it grew out of.
            val pagerState = if (isFound) rememberPagerState(initialPage = startIndex[0]) { photos.size } else null
            val current: Photo? = pagerState?.let { photos.getOrNull(it.currentPage) }
            val currentId = current?.id ?: firstId
            shownId[0] = currentId
            val zoom = remember(currentId) { ZoomState() }
            shownZoom[0] = zoom
            LaunchedEffect(zoom) { snapshotFlow { zoom.isWhole }.drop(1).collect { barsShown = it } }
            val currentAspect = current?.aspect() ?: currentId?.let { layer.origin(it) }?.bounds?.aspect()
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
                                val fromBounds = from.bounds.translate(-viewerOnScreen)
                                val fit = fitRect(currentAspect, screen)
                                val target = rectAround(fit.center + Offset(0f, dragY), fit.width * dragScale, fit.height * dragScale)
                                // A thumbnail shows the square the server cut, not always the middle: the photo grows from there.
                                // Only once the photo's own shape is known; until then the picture is the tile's shape.
                                val thumbCrop = if (from.size == PhotoSize.Thumb && current?.aspect() != null) current.thumbCrop ?: 0.5f else null
                                val picture = lerp(coverRect(fit.size, fromBounds, thumbCrop), target, p)
                                val k = picture.width / fit.width
                                val translation = picture.center - screen.center()
                                scaleX = k
                                scaleY = k
                                translationX = translation.x
                                translationY = translation.y
                                alpha = 1f
                                // The window it shows through: the small photo's, opening to the whole (pulled) screen.
                                val window = lerp(fromBounds, rectAround(screen.center() + Offset(0f, dragY), screen.width * dragScale, screen.height * dragScale), p)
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
                                image = PageImage(
                                    photo.id,
                                    photo.displayUrl,
                                    PhotoSize.Display,
                                    photo.aspect(),
                                    placeholderKey(layer, photo.id),
                                    // The square thumb stands in where the server cut it (the middle when it didn't say).
                                    thumbCrop = (photo.thumbCrop ?: 0.5f).takeIf { (layer.origin(photo.id)?.size ?: PhotoSize.Thumb) == PhotoSize.Thumb },
                                ),
                                zoom = if (page == pagerState.currentPage) zoom else own,
                                onTap = onTap,
                            )
                        }
                    } else {
                        val from = firstId?.let { layer.origin(it) }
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
                    val like = ViewerAction("like") { shape -> LikeJoinedButton(current, shape) { onToggleLike(current) } }
                    ViewerBottomCard(
                        photo = current,
                        startButtons = listOf(like) + actions(current),
                        endButtons = endActions(current),
                        modifier = barsModifier.align(Alignment.BottomCenter),
                    )
                }
            }
            // Full screen, so the viewer shows the app's messages itself, below its top bar.
            MessageBannerHost(
                Modifier
                    .align(Alignment.TopCenter)
                    .windowInsetsPadding(currentViewerInsets.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
                    .padding(top = GlassButtonDefaults.Size + MaterialTheme.spacing.medium),
            )
        }
    }
}

/**
 * One page's picture: [url] at [size], [aspect] (width / height) when known, and the smaller copy already in memory to
 * show first; [thumbCrop] when that copy is the square thumb, cut from there along the photo's long side (0 start, 1 end).
 */
private data class PageImage(
    val id: String,
    val url: String?,
    val size: PhotoSize,
    val aspect: Float?,
    val placeholderKey: String?,
    val thumbCrop: Float? = null,
)

/**
 * One photo, as large as fits, zoomed by [zoom]. It never fades in and never shimmers: the copy already on screen (the
 * tapped tile's) shows at once and the full photo replaces it when it's there, opening out from the tile's square
 * (Shahin, 2026-12-18); with none, the page stays black until then (Shahin, 2026-12-06). Couldn't load: a picture and Try again.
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
                modifier = Modifier.windowInsetsPadding(currentViewerInsets),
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
        // Until the full photo is there, the tile's square thumb sits in the square it was cut from, not in the middle,
        // so the photo grows out of the tile and the full one lands on it with no jump (Shahin, 2026-12-13).
        val standIn = image.thumbCrop?.takeIf { state is AsyncImagePainter.State.Loading && image.aspect != null }
        // Opened on the square: when the full photo lands it opens out from that square to the whole photo, never
        // popping in (Shahin, 2026-12-18). A photo already loaded when the page opens shows whole at once.
        // Remembered from the frame the square shows: the painter starts Empty, before it's Loading.
        var unfolds by remember(image.id) { mutableStateOf(false) }
        if (standIn != null) SideEffect { unfolds = true }
        val unfold = remember(image.id) { Animatable(0f) }
        LaunchedEffect(state is AsyncImagePainter.State.Success) {
            if (unfolds && state is AsyncImagePainter.State.Success) unfold.animateTo(1f, tween(UNFOLD_MILLIS, easing = EmphasizedEasing))
        }
        Box(
            Modifier
                .size(with(density) { fit.width.toDp() }, with(density) { fit.height.toDp() })
                .graphicsLayer {
                    scaleX = zoom.scale
                    scaleY = zoom.scale
                    translationX = zoom.offset.x
                    translationY = zoom.offset.y
                },
        ) {
            Image(
                painter = painter,
                contentDescription = null,
                contentScale = if (standIn != null) ContentScale.Crop else ContentScale.Fit,
                modifier = when {
                    standIn != null -> Modifier.thumbSquare(fit, standIn)
                    unfolds && image.thumbCrop != null -> Modifier.fillMaxSize().unfoldFrom(squareIn(fit, image.thumbCrop)) { unfold.value }
                    else -> Modifier.fillMaxSize()
                },
            )
        }
    }
}

/** The thumb in the square it was cut from a [fit]-sized photo ([squareIn]). */
private fun Modifier.thumbSquare(fit: Size, crop: Float) = layout { measurable, constraints ->
    val square = squareIn(fit, crop)
    val placeable = measurable.measure(Constraints.fixed(square.width.roundToInt(), square.height.roundToInt()))
    layout(constraints.maxWidth, constraints.maxHeight) { placeable.place(square.left.roundToInt(), square.top.roundToInt()) }
}

/** The square a thumb was cut from a [fit]-sized photo: its short side, slid along the long side by [crop]. */
private fun squareIn(fit: Size, crop: Float): Rect {
    val side = minOf(fit.width, fit.height)
    val slide = crop.coerceIn(0f, 1f) * (maxOf(fit.width, fit.height) - side)
    val origin = if (fit.width > fit.height) Offset(slide, 0f) else Offset(0f, slide)
    return Rect(origin, Size(side, side))
}

/** The whole photo, shown only inside [square] at first and opening out to all of it as [progress] goes to 1. */
private fun Modifier.unfoldFrom(square: Rect, progress: () -> Float) = drawWithContent {
    val shown = lerp(square, Rect(Offset.Zero, size), progress())
    clipRect(shown.left, shown.top, shown.right, shown.bottom) { this@drawWithContent.drawContent() }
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
    "photo:$photoId:${(layer.origin(photoId)?.size ?: PhotoSize.Thumb).key}"

/** ✕ at the start, "2 / 5" in the middle (with more than one photo). */
@Composable
private fun ViewerTopBar(position: Int?, count: Int, onClose: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier
            .fillMaxWidth()
            .windowInsetsPadding(currentViewerInsets.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
            .padding(MaterialTheme.spacing.medium),
    ) {
        GlassIconButton(onClick = onClose, modifier = Modifier.align(Alignment.CenterStart)) {
            Icon(TripinlyIcons.Close, contentDescription = stringResource(Res.string.photo_viewer_close))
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
    startButtons: List<ViewerAction>,
    endButtons: List<ViewerAction>,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier
            .fillMaxWidth()
            .windowInsetsPadding(currentViewerInsets.only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal))
            .padding(MaterialTheme.spacing.medium),
        contentAlignment = Alignment.BottomCenter,
    ) {
        // Bottom corners concentric with the buttons' round ends plus the card's padding; the top ones small, as the
        // buttons' inner corners plus that padding (Shahin, 2026-12-07).
        val round = JoinedButtonDefaults.Height / 2 + MaterialTheme.spacing.small
        val small = JoinedButtonDefaults.InnerCorner + MaterialTheme.spacing.small
        GlassSurface(
            shape = RoundedCornerShape(topStart = small, topEnd = small, bottomStart = round, bottomEnd = round),
            modifier = Modifier.widthIn(max = CardMaxWidth).fillMaxWidth(),
        ) {
            // Its height glides as the credit's lines change from photo to photo.
            Column(
                Modifier.animateContentSize(tween(BLOOM_IN_MILLIS, easing = EmphasizedEasing)).padding(MaterialTheme.spacing.small),
                verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small),
            ) {
                AnimatedContent(
                    targetState = photo,
                    contentKey = { it.credit to it.uploader?.id },
                    transitionSpec = { fadeIn(tween(BLOOM_IN_MILLIS)) togetherWith fadeOut(tween(BLOOM_OUT_MILLIS)) using SizeTransform(clip = false) },
                ) { shown ->
                    val creditModifier = Modifier.padding(horizontal = MaterialTheme.spacing.small)
                    val credit = shown.credit
                    val uploader = shown.uploader
                    when {
                        // The main text colour, not the quiet grey: over glass on a light photo the grey is hard to read
                        // (Shahin, 2026-12-07).
                        credit != null -> CommonsCredit(credit = credit, cropped = false, maxLines = 2, color = MaterialTheme.colorScheme.onSurface, modifier = creditModifier)
                        uploader != null -> Text(
                            text = uploader.photoByText(),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = creditModifier,
                        )
                    }
                }
                // The buttons are a faint shade of the text colour over the card's glass, as on the canvas, so the blurred
                // photo shows through them while their text keeps the glass's contrast on any photo (Shahin, 2026-12-07).
                // Delete keeps its own red.
                val scheme = MaterialTheme.colorScheme
                MaterialTheme(colorScheme = scheme.copy(surfaceVariant = scheme.onSurface.copy(alpha = VIEWER_BUTTON_ALPHA))) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        BloomingButtons(startButtons)
                        BloomingButtons(endButtons)
                    }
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
                icon = if (photo.likedByMe) TripinlyIcons.HeartOn else TripinlyIcons.Heart,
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

/**
 * A picture shaped like [picture] lined up with [box] the way the small photo shows it: covering the box from its
 * middle, or for a square thumbnail ([thumbCrop] set) from where the server cut it along the long side, 0 left or top
 * to 1 right or bottom, with that square covering the box.
 */
internal fun coverRect(picture: Size, box: Rect, thumbCrop: Float? = null): Rect {
    if (picture.width <= 0f || picture.height <= 0f) return box
    if (thumbCrop == null) {
        val k = maxOf(box.width / picture.width, box.height / picture.height)
        return rectAround(box.center, picture.width * k, picture.height * k)
    }
    val side = maxOf(box.width, box.height)
    val k = side / minOf(picture.width, picture.height)
    val width = picture.width * k
    val height = picture.height * k
    val left = box.center.x - side / 2f - thumbCrop * (width - side)
    val top = box.center.y - side / 2f - thumbCrop * (height - side)
    return Rect(left, top, left + width, top + height)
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
internal val EmphasizedEasing = CubicBezierEasing(0.2f, 0f, 0f, 1f)
private const val OPEN_MILLIS = 350
private const val CLOSE_MILLIS = 300

/** How long the full photo takes to open out from the thumb's square once it's there. */
private const val UNFOLD_MILLIS = 250

/** Frames it waits, once laid out, before it grows: its layer is then on screen. */
private const val SHOWN_FRAMES = 2
private const val BARS_MILLIS = 200
private const val FADE_START_SCALE = 0.9f

/** Pulled down this far (of the screen's height), or flung, it closes; less springs back. */
private const val CLOSE_DRAG = 0.2f
private const val CLOSE_FLING_DP_PER_S = 1000f

/** Pulled down half the screen, the photo is as small as it gets (by [DRAG_SHRINK]) and the black is gone. */
private const val DRAG_FULL = 0.5f
private const val DRAG_SHRINK = 0.3f

/** The bottom card's widest (landscape, tablets). */
private val CardMaxWidth = 480.dp

/** The card buttons' shade of the text colour over the glass (the canvas's 7 to 9 %). */
private const val VIEWER_BUTTON_ALPHA = 0.08f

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
        actions = { _ -> listOf(ViewerAction("report") { shape -> JoinedButton(TripinlyIcons.Flag, "Report", shape, onClick = {}) }) },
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
