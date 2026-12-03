package com.falcon.tripingly.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.HourglassEmpty
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.falcon.tripingly.core.designsystem.theme.TripinglyTheme
import com.falcon.tripingly.core.designsystem.theme.spacing

/**
 * A short note in its own soft box with an [icon] at its start: why something can't happen yet, or what stays
 * private. It sits inside a card or sheet, under the part it explains.
 */
@Composable
fun NoteCard(icon: ImageVector, text: String, modifier: Modifier = Modifier) {
    Surface(modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainerHigh) {
        Row(Modifier.padding(MaterialTheme.spacing.medium), horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small)) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(NoteIconSize))
            Text(text, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

private val NoteIconSize = 20.dp

@Composable
private fun NoteCardPreviewContent() {
    Column(
        Modifier.background(MaterialTheme.colorScheme.surface).padding(MaterialTheme.spacing.medium),
        verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small),
    ) {
        NoteCard(Icons.Outlined.HourglassEmpty, "You’ve shared your first spot. To keep our community safe, you can share more after a week.")
        NoteCard(Icons.Outlined.Lock, "Your trip, its other stops, dates and members stay private.")
    }
}

@Preview
@Composable
private fun NoteCardPreview() {
    TripinglyTheme { NoteCardPreviewContent() }
}

@Preview
@Composable
private fun NoteCardDarkPreview() {
    TripinglyTheme(darkTheme = true) { NoteCardPreviewContent() }
}
