package com.pindover.core.designsystem.component

import androidx.compose.foundation.clickable
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.tooling.preview.Preview
import com.pindover.core.designsystem.theme.PindoverTheme
import com.pindover.core.designsystem.theme.spacing

/**
 * One search suggestion, e.g. a place with its address, on whatever surface holds the list; [icon] tells what it is
 * (a café, a street, a city).
 */
@Composable
fun SuggestionItem(
    title: String,
    subtitle: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: Painter? = null,
) {
    ListItem(
        leadingContent = icon?.let { { Icon(it, contentDescription = null, modifier = Modifier.padding(end = MaterialTheme.spacing.extraSmall)) } },
        supportingContent = subtitle?.let { { Text(it) } },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        modifier = modifier.clickable(onClick = onClick),
        contentPadding = PaddingValues(horizontal = MaterialTheme.spacing.medium, vertical = MaterialTheme.spacing.small),
        content = { Text(title) },
    )
}

@Composable
private fun SuggestionItemPreviewContent() {
    Column(Modifier.background(MaterialTheme.colorScheme.surface)) {
        SuggestionItem(title = "Eiffel Tower", subtitle = "Avenue Gustave Eiffel, Paris, France", onClick = {})
        SuggestionItem(title = "Paris", subtitle = null, onClick = {}, icon = PindoverIcons.City)
        SuggestionItem(
            title = "Musée national des Arts asiatiques – Guimet, the long name of a museum",
            subtitle = "6 Place d'Iéna, 75116 Paris, Île-de-France, France",
            onClick = {},
            icon = appIcon(null),
        )
    }
}

@Preview
@Composable
private fun SuggestionItemPreview() {
    PindoverTheme { SuggestionItemPreviewContent() }
}

@Preview
@Composable
private fun SuggestionItemDarkPreview() {
    PindoverTheme(darkTheme = true) { SuggestionItemPreviewContent() }
}
