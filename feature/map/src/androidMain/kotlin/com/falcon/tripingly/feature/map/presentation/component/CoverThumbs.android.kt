package com.falcon.tripingly.feature.map.presentation.component

import android.graphics.Bitmap
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import coil3.Image
import coil3.request.ImageRequest
import coil3.request.allowHardware
import coil3.toBitmap

// Pins are drawn on a software canvas, which can't read hardware bitmaps. Pin requests ask for software ones
// ([softwareBitmap]); the copy is only a fallback.
internal actual fun Image.toPinBitmap(): ImageBitmap =
    toBitmap().let { if (it.config == Bitmap.Config.HARDWARE) it.copy(Bitmap.Config.ARGB_8888, false) else it }.asImageBitmap()

internal actual fun ImageRequest.Builder.softwareBitmap(): ImageRequest.Builder = allowHardware(false)
