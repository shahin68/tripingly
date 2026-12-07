package com.falcon.tripingly.core.designsystem.component

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import kotlin.test.Test
import kotlin.test.assertEquals

class PhotoViewerGeometryTest {
    private val tile = Rect(Offset(100f, 200f), Size(50f, 50f))

    @Test
    fun aDisplayCopyCoversTheTileFromItsMiddle() {
        assertEquals(Rect(75f, 200f, 175f, 250f), coverRect(Size(400f, 200f), tile))
    }

    @Test
    fun aMiddleThumbnailCutLinesUpLikeTheMiddle() {
        assertEquals(coverRect(Size(400f, 200f), tile), coverRect(Size(400f, 200f), tile, thumbCrop = 0.5f))
    }

    @Test
    fun aWidePictureCutAtTheRightEndsAtTheTilesRightEdge() {
        // 400 × 200 scaled to cover a 50 px square: 100 × 50, the last 50 px on the tile.
        assertEquals(Rect(50f, 200f, 150f, 250f), coverRect(Size(400f, 200f), tile, thumbCrop = 1f))
    }

    @Test
    fun aTallPictureCutAtTheTopStartsAtTheTilesTop() {
        assertEquals(Rect(100f, 200f, 150f, 300f), coverRect(Size(200f, 400f), tile, thumbCrop = 0f))
    }

    @Test
    fun aThumbnailInAWideTileIsItsSquareCoveringTheTile() {
        // The square is 80 px (the tile's long side), centred on the tile; the picture's cut sits on it.
        val wideTile = Rect(Offset(0f, 0f), Size(80f, 40f))
        assertEquals(Rect(0f, -20f, 80f, 140f), coverRect(Size(200f, 400f), wideTile, thumbCrop = 0f))
    }
}
