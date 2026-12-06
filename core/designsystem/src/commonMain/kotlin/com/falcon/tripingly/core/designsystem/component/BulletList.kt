package com.falcon.tripingly.core.designsystem.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import com.falcon.tripingly.core.designsystem.theme.TripinglyTheme
import com.falcon.tripingly.core.designsystem.theme.spacing

/**
 * A short [title] over its [items], one bullet each, in a dialog's text: what a delete takes and what stays. A long
 * item wraps under its own words, not under the bullet.
 */
@Composable
fun BulletList(title: String, items: List<String>, modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.extraSmall)) {
        Text(title, style = MaterialTheme.typography.labelLarge)
        items.forEach { item ->
            Row(horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small)) {
                Text("•", style = MaterialTheme.typography.bodyMedium)
                Text(item, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

@Composable
private fun BulletListPreviewContent() {
    Surface {
        BulletList("These are deleted", listOf("Your profile", "Your trips, for everyone in them", "Your photos, comments and likes"))
    }
}

@Preview
@Composable
private fun BulletListPreview() {
    TripinglyTheme { BulletListPreviewContent() }
}

@Preview
@Composable
private fun BulletListDarkPreview() {
    TripinglyTheme(darkTheme = true) { BulletListPreviewContent() }
}
