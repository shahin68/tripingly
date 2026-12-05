package com.falcon.tripingly.core.designsystem.component

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.foundation.text.appendInlineContent
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.takeOrElse
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.Placeholder
import androidx.compose.ui.text.PlaceholderVerticalAlign
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.em
import com.falcon.tripingly.core.designsystem.theme.TripinglyTheme

/** Where [IconText] draws its icon: pass it as a string argument, e.g. "%1$s stays in your Spots as %2$s Private." */
const val INLINE_ICON = "￼"

/**
 * [text] with [icon] drawn in the line wherever it holds [INLINE_ICON], in the text's own colour: the lock before
 * "Private" in a dialog's sentence.
 */
@Composable
fun IconText(
    text: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    style: TextStyle = LocalTextStyle.current,
    color: Color = Color.Unspecified,
) {
    val tint = color.takeOrElse { style.color.takeOrElse { LocalContentColor.current } }
    val annotated = buildAnnotatedString {
        text.split(INLINE_ICON).forEachIndexed { index, part ->
            if (index > 0) appendInlineContent(ICON_ID)
            append(part)
        }
    }
    val inline = mapOf(
        ICON_ID to InlineTextContent(Placeholder(1.em, 1.em, PlaceholderVerticalAlign.TextCenter)) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.fillMaxSize())
        },
    )
    Text(annotated, modifier, color = color, style = style, inlineContent = inline)
}

private const val ICON_ID = "icon"

@Composable
private fun IconTextPreviewContent() {
    Column {
        IconText("Hello stays in your Spots as $INLINE_ICON Private.", Icons.Outlined.Lock, style = MaterialTheme.typography.bodyMedium)
    }
}

@Preview
@Composable
private fun IconTextPreview() {
    TripinglyTheme { IconTextPreviewContent() }
}

@Preview
@Composable
private fun IconTextDarkPreview() {
    TripinglyTheme(darkTheme = true) { IconTextPreviewContent() }
}
