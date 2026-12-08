package com.falcon.tripingly.feature.map.presentation.map.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.falcon.tripingly.core.designsystem.component.PillChip
import com.falcon.tripingly.core.designsystem.component.horizontalFadingEdge
import com.falcon.tripingly.core.designsystem.component.icon
import com.falcon.tripingly.core.designsystem.component.label
import com.falcon.tripingly.core.designsystem.theme.spacing
import com.falcon.tripingly.core.model.place.PlaceCategory
import com.falcon.tripingly.feature.map.generated.resources.Res
import com.falcon.tripingly.feature.map.generated.resources.map_new_spot_public
import kotlinx.collections.immutable.ImmutableList
import org.jetbrains.compose.resources.stringResource

/*
 * The rows a spot's own form shares: the new spot card and Edit spot.
 */

/**
 * "Public" with its [line] ("Share it on the map for everyone") and its switch; the whole row toggles. When it can't
 * switch ([enabled] false) its icon and texts dim and the switch fades; the caller shows why in a NoteCard under it.
 * [contentPadding] sits inside the tappable area, so a row at its container's edge ripples right up to it. The ripple
 * takes [shape]: rounded on its own, square where the container already clips it (Shahin, 2026-12-08).
 */
@Composable
internal fun PublicRow(
    isPublic: Boolean,
    line: String,
    enabled: Boolean,
    onPublic: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(horizontal = MaterialTheme.spacing.medium, vertical = MaterialTheme.spacing.extraSmall),
    shape: Shape = MaterialTheme.shapes.medium,
) {
    Row(
        modifier
            .fillMaxWidth()
            .clip(shape)
            .toggleable(value = isPublic, enabled = enabled, role = Role.Switch, onValueChange = onPublic)
            .padding(contentPadding),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small),
    ) {
        val alpha = if (enabled) 1f else DIMMED_ALPHA
        Icon(
            Icons.Outlined.Public,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(FormIconSize).alpha(alpha),
        )
        Column(Modifier.weight(1f).alpha(alpha)) {
            Text(stringResource(Res.string.map_new_spot_public), style = MaterialTheme.typography.bodyLarge)
            Text(line, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = isPublic, onCheckedChange = null, enabled = enabled)
    }
}

/**
 * The kinds people can pick (the server's list, in its order) in one sideways row; it scrolls out to its container's
 * edges and starts [inset] in, scrolled so the picked kind is in sight when it shows again (e.g. after rotation).
 */
@Composable
internal fun CategoryRow(
    categories: ImmutableList<PlaceCategory>,
    selected: PlaceCategory,
    onPick: (PlaceCategory) -> Unit,
    modifier: Modifier = Modifier,
    inset: Dp = MaterialTheme.spacing.small,
) {
    val state = rememberLazyListState(initialFirstVisibleItemIndex = categories.indexOf(selected).coerceAtLeast(0))
    // No touch margins, so the row sits as far from its neighbours as every other row (taps still reach each chip over 48 dp).
    CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides Dp.Unspecified) {
        LazyRow(
            state = state,
            modifier = modifier.fillMaxWidth().horizontalFadingEdge(state),
            contentPadding = PaddingValues(horizontal = inset),
            horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small),
        ) {
            items(categories, key = { it.key }) { category ->
                PillChip(
                    label = category.label(),
                    onClick = { onPick(category) },
                    selected = category == selected,
                    leading = { Icon(category.icon(), contentDescription = null, modifier = Modifier.padding(start = MaterialTheme.spacing.small).size(FormIconSize)) },
                    modifier = Modifier.animateItem(),
                )
            }
        }
    }
}

private val FormIconSize = 18.dp

/** How far a row that can't be used dims, like a disabled chip. */
private const val DIMMED_ALPHA = 0.38f
