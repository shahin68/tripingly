package com.pindover.feature.social.presentation.explore

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.pindover.core.designsystem.component.PhotoImage
import com.pindover.core.designsystem.component.PhotoSize

/** A cover on an Explore card: the 640 px copy, or the thumb until the server has made it. */
@Composable
internal fun CardCover(photoId: String, cardUrl: String?, thumbUrl: String?, modifier: Modifier = Modifier) {
    PhotoImage(
        photoId = photoId,
        url = cardUrl ?: thumbUrl,
        size = if (cardUrl != null) PhotoSize.Card else PhotoSize.Thumb,
        contentDescription = null,
        modifier = modifier,
    )
}
