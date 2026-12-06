package com.falcon.tripingly.feature.map.presentation.map.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import coil3.SingletonImageLoader
import coil3.compose.LocalPlatformContext
import coil3.compose.asPainter
import coil3.memory.MemoryCache
import coil3.request.ImageRequest
import coil3.size.Scale
import com.falcon.tripingly.core.model.photo.PickedImage
import coil3.Image as CoilImage

/**
 * A photo just picked (not uploaded yet) as a small preview of [size], cropped to fill it. The file (often 3 to 12 MB)
 * is read once to make it and let go right after; the preview stays in the image cache, so the same pick shown again
 * (the new spot's button and the What goes public sheet) isn't read again.
 */
@Composable
internal fun PickedPhotoPreview(picked: PickedImage, size: Dp, modifier: Modifier = Modifier) {
    val context = LocalPlatformContext.current
    val px = with(LocalDensity.current) { size.roundToPx() }
    val image by produceState<CoilImage?>(null, picked, px) {
        val key = MemoryCache.Key("picked:${picked.hashCode()}:$px")
        val loader = SingletonImageLoader.get(context)
        value = loader.memoryCache?.get(key)?.image ?: run {
            val bytes = picked.bytes() ?: return@produceState
            loader.execute(ImageRequest.Builder(context).data(bytes).memoryCacheKey(key).size(px).scale(Scale.FILL).build()).image
        }
    }
    val painter = remember(image) { image?.asPainter(context) }
    if (painter == null) Box(modifier) else Image(painter, contentDescription = null, contentScale = ContentScale.Crop, modifier = modifier)
}
