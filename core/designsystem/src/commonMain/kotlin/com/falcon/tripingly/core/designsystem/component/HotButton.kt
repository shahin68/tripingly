package com.falcon.tripingly.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.getValue
import androidx.compose.material3.ripple
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.falcon.tripingly.core.designsystem.generated.resources.Res
import com.falcon.tripingly.core.designsystem.generated.resources.mark_hot
import com.falcon.tripingly.core.designsystem.theme.TripinglyTheme
import com.falcon.tripingly.core.designsystem.theme.spacing
import org.jetbrains.compose.resources.stringResource

/**
 * A flame with a place's hot count, in the same quiet color as every count; filled while I marked it hot, and marking
 * it pops the flame with a burst of dots. No padding at the start, so the flame lines up with the text above it.
 * Never a like. [tint] is the flame's colour (e.g. on a photo, white, or the flame's own colour once marked).
 */
@Composable
fun HotButton(
    hot: Boolean,
    count: Int,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color = if (hot) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
    /** Inside the tap area, e.g. a pill's sides when [modifier] gives it a container. */
    contentPadding: PaddingValues = PaddingValues(),
    /** False on my own spot: greyed like a button that can't be tapped, its count still read. */
    enabled: Boolean = true,
) {
    var burst by remember { mutableIntStateOf(0) }
    val haptics = rememberHaptics()
    Row(
        modifier = modifier
            .toggleable(
                value = hot,
                interactionSource = null,
                indication = ripple(bounded = false),
                enabled = enabled,
                role = Role.Checkbox,
                onValueChange = { markHot ->
                    if (markHot) burst++
                    haptics.toggle(markHot)
                    onToggle()
                },
            )
            .height(LikeButtonHeight)
            .padding(contentPadding)
            .alpha(if (enabled) 1f else DISABLED_ALPHA),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BurstIcon(
            icon = if (hot) Icons.Filled.LocalFireDepartment else Icons.Outlined.LocalFireDepartment,
            contentDescription = stringResource(Res.string.mark_hot),
            tint = tint,
            burst = burst,
            modifier = Modifier.size(20.dp).skeleton(CircleShape),
        )
        // Always shown, 0 too: every count reads the same, tappable or not.
        Text(text = compactCount(count), style = MaterialTheme.typography.labelLarge, modifier = Modifier.skeletonText())
    }
}

@Preview
@Composable
private fun HotButtonPreview() {
    TripinglyTheme {
        Row {
            HotButton(hot = true, count = 12, onToggle = {})
            HotButton(hot = false, count = 0, onToggle = {})
        }
    }
}

@Preview
@Composable
private fun HotButtonDarkPreview() {
    TripinglyTheme(darkTheme = true) {
        Row(Modifier.background(MaterialTheme.colorScheme.surface)) {
            HotButton(hot = true, count = 1_204, onToggle = {})
            HotButton(hot = false, count = 3, onToggle = {})
        }
    }
}
