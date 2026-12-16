package com.falcon.tripingly.core.designsystem.component

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.pointer.PointerEvent
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.changedToDown
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.positionOnScreen
import androidx.compose.ui.node.CompositionLocalConsumerModifierNode
import androidx.compose.ui.node.GlobalPositionAwareModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.PointerInputModifierNode
import androidx.compose.ui.node.currentValueOf
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.toSize
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.navigationevent.compose.LocalNavigationEventDispatcherOwner

/**
 * Where a photo shown small sits on screen (see [photoOrigin]): the [PhotoViewer] grows out of it and shrinks back into
 * it. [bounds] are on the screen, not in a window: the viewer above a sheet is drawn in a window of its own, which
 * Android places below the status bar until the bars hide (Shahin, 2026-12-07: it started off the tile and snapped).
 */
internal class PhotoOrigin(
    val bounds: Rect,
    val cornerPx: Float,
    val url: String?,
    val size: PhotoSize,
    val owner: Any,
    /** The [AppBottomSheet] it sits in ([LocalPhotoViewerSheet]), or null. */
    val sheet: Any?,
)

/**
 * The layer at the app's root that holds the open [PhotoViewer] ([show]). The layer, not the screen that opened it, keeps
 * the viewer for as long as it's open: the screen's sheet slides away under it. [requestClose]: the app moved on to
 * another screen, so an open viewer closes.
 */
@Stable
class PhotoViewerLayer {
    internal class Entry(val key: Any, val sheet: Any?, val opener: Press?, val content: @Composable () -> Unit)

    /** A small photo just touched ([owner], its [photoOrigin] node) and the sheet it sits in, or null. */
    internal class Press(val owner: Any, val sheet: Any?)

    /** The small photo touched last, taken by the next [show]: the viewer grows out of that copy of the photo. */
    private var lastPress: Press? = null

    internal fun pressed(owner: Any, sheet: Any?) {
        lastPress = Press(owner, sheet)
    }

    internal var entry by mutableStateOf<Entry?>(null)
        private set

    /** Each photo shown small, by its id, as last laid out (one photo can show in a card and a sheet at once). */
    private val origins = mutableMapOf<String, List<PhotoOrigin>>()

    /**
     * Where [photoId] shows small: the copy that was tapped to open the viewer (one photo can show in a card and a sheet
     * at once, Shahin 2026-12-16: it must open and close where it was tapped); for another photo, one in the same place
     * (the same sheet, or outside any); for a viewer drawn above a sheet, that sheet's tile; otherwise the one laid out
     * last. Read only when the viewer opens or closes.
     */
    internal fun origin(photoId: String): PhotoOrigin? {
        val all = origins[photoId] ?: return null
        val opener = entry?.opener
        val sheet = entry?.sheet
        return all.firstOrNull { opener != null && it.owner === opener.owner }
            ?: all.lastOrNull { opener != null && it.sheet === opener.sheet }
            ?: all.lastOrNull { sheet != null && it.sheet === sheet }
            ?: all.lastOrNull()
    }

    internal fun register(photoId: String, origin: PhotoOrigin) {
        origins[photoId] = origins[photoId].orEmpty().filter { it.owner !== origin.owner } + origin
    }

    internal fun unregister(photoId: String, owner: Any) {
        val left = origins[photoId].orEmpty().filter { it.owner !== owner }
        if (left.isEmpty()) origins.remove(photoId) else origins[photoId] = left
    }

    internal var closeRequests by mutableIntStateOf(0)
        private set

    /** Goes up each time a viewer opens: sheets that were open before it hide (see [AppBottomSheet]). */
    internal var generation by mutableIntStateOf(0)
        private set

    val isOpen: Boolean get() = entry != null

    /**
     * Shows [content] (a screen's [PhotoViewer]) over everything, for [key]'s gallery, until the viewer has closed. Two
     * openers of the same gallery (a sheet sliding away and the one coming up) open it once. [sheet]: the
     * [AppBottomSheet] it opens from ([LocalPhotoViewerSheet]), when that sheet stays open under it; the viewer is then
     * drawn above that sheet instead of at the app's root, and no sheet hides.
     */
    fun show(key: Any, sheet: Any? = null, content: @Composable () -> Unit) {
        if (entry?.key == key) return
        entry = Entry(key, sheet, lastPress, content)
        lastPress = null
        closesInPlace = false
        generation++
    }

    /** Set by a close that fades the viewer where it is; a new viewer starts without it. */
    internal var closesInPlace by mutableStateOf(false)
        private set

    /**
     * An open viewer closes with its own animation, back into its photo. [inPlace]: it fades out where it is instead,
     * for a viewer button that opens another screen, which covers the photo it would shrink into (Shahin, 2026-12-13).
     */
    fun requestClose(inPlace: Boolean = false) {
        if (entry == null) return
        if (inPlace) closesInPlace = true
        closeRequests++
    }

    internal fun remove(entry: Entry?) {
        if (entry != null && this.entry === entry) this.entry = null
    }
}

/** The app's [PhotoViewerLayer]; `App` provides it and draws it with [PhotoViewerLayerHost]. */
val LocalPhotoViewerLayer = staticCompositionLocalOf { PhotoViewerLayer() }

internal val LocalViewerEntry = staticCompositionLocalOf<PhotoViewerLayer.Entry?> { null }

/** What the viewer drawn above a sheet keeps clear of: read outside its layer, which gets no insets of its own on Android. */
private val LocalViewerInsets = staticCompositionLocalOf<WindowInsets?> { null }

internal val currentViewerInsets: WindowInsets
    @Composable get() = LocalViewerInsets.current ?: viewerInsets

/**
 * The [AppBottomSheet] this sits in, or null: a token, handed to [PhotoViewerLayer.show] by a sheet that stays open
 * under its viewer (the Photos sheet).
 */
val LocalPhotoViewerSheet = staticCompositionLocalOf<Any?> { null }

/** Draws the open [PhotoViewer], if any, over everything placed before it, unless it opened above a sheet. */
@Composable
fun PhotoViewerLayerHost(layer: PhotoViewerLayer, modifier: Modifier = Modifier) {
    val entry = layer.entry?.takeIf { it.sheet == null } ?: return
    key(entry) {
        CompositionLocalProvider(LocalViewerEntry provides entry) {
            Box(modifier.fillMaxSize()) { entry.content() }
        }
    }
}

/**
 * Draws the open [PhotoViewer] when it opened above [sheet] (see [PhotoViewerLayer.show]): in a layer of its own over
 * the sheet's whole window, edge to edge.
 */
@Composable
internal fun SheetPhotoViewerHost(layer: PhotoViewerLayer, sheet: Any) {
    val entry = layer.entry?.takeIf { it.sheet === sheet } ?: return
    val density = LocalDensity.current
    // Read here, in the sheet: on Android the layer is a window of its own, with no insets, no say over the bars and
    // no way back (the sheet's back dispatcher isn't handed into it; the viewer's back handler crashed without one).
    val insets = viewerInsets
    val bars = currentBarsHost()
    val back = LocalNavigationEventDispatcherOwner.current
    val window = LocalWindowInfo.current.containerSize
    key(entry) {
        Popup(popupPositionProvider = WindowTopLeft, properties = viewerPopupProperties()) {
            val sheetLocals = listOfNotNull(
                LocalViewerEntry provides entry,
                LocalViewerInsets provides insets,
                LocalBarsHost provides bars,
                back?.let { LocalNavigationEventDispatcherOwner provides it },
            )
            CompositionLocalProvider(*sheetLocals.toTypedArray()) {
                Box(Modifier.size(with(density) { window.width.toDp() }, with(density) { window.height.toDp() })) { entry.content() }
            }
        }
    }
}

/** A layer placed at its window's top left corner. */
internal object WindowTopLeft : PopupPositionProvider {
    override fun calculatePosition(anchorBounds: IntRect, windowSize: IntSize, layoutDirection: LayoutDirection, popupContentSize: IntSize) =
        IntOffset.Zero
}

/**
 * Marks a photo shown small ([photoId], loaded at [size] from [url], clipped to [shape]) as the spot the [PhotoViewer]
 * grows out of when it opens on that photo, and shrinks back into when it closes on it, if it's still in sight then. A tile
 * in a sheet that slides away while the viewer is open isn't, so there the viewer fades out in the middle; the Photos
 * sheet stays open, so its tiles are.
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
) : Modifier.Node(), GlobalPositionAwareModifierNode, PointerInputModifierNode, CompositionLocalConsumerModifierNode {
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
        val origin = PhotoOrigin(Rect(coordinates.positionOnScreen(), size), corner, url, this.size, this, currentValueOf(LocalPhotoViewerSheet))
        layer.register(photoId, origin)
        registeredId = photoId
    }

    // Notes a touch before anything handles it, never consuming it: the viewer it opens grows out of this copy.
    override fun onPointerEvent(pointerEvent: PointerEvent, pass: PointerEventPass, bounds: IntSize) {
        if (pass == PointerEventPass.Initial && pointerEvent.changes.any { it.changedToDown() }) {
            currentValueOf(LocalPhotoViewerLayer).pressed(this, currentValueOf(LocalPhotoViewerSheet))
        }
    }

    override fun onCancelPointerInput() = Unit

    override fun onDetach() {
        registeredId?.let(::unregister)
        registeredId = null
    }

    private fun unregister(id: String) {
        layer?.unregister(id, this)
    }
}

/** A small photo at least this much in sight is where the viewer grows from or shrinks into. */
private const val MIN_VISIBLE = 0.5f
