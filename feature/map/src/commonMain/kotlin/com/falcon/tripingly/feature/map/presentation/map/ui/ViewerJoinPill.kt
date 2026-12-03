package com.falcon.tripingly.feature.map.presentation.map.ui

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.HowToReg
import androidx.compose.material.icons.outlined.PersonAdd
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.falcon.tripingly.core.designsystem.component.GlassButtonDefaults
import com.falcon.tripingly.core.designsystem.component.GlassSurface
import com.falcon.tripingly.core.designsystem.component.InviteButton
import com.falcon.tripingly.feature.map.generated.resources.Res
import com.falcon.tripingly.feature.map.generated.resources.map_join_public_note
import com.falcon.tripingly.feature.map.generated.resources.map_join_sent
import com.falcon.tripingly.feature.map.generated.resources.map_join_trip
import com.falcon.tripingly.feature.map.presentation.map.JoinButton
import com.falcon.tripingly.feature.map.presentation.map.MapAction
import org.jetbrains.compose.resources.stringResource
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.runtime.remember
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.falcon.tripingly.core.designsystem.theme.TripinglyTheme
import com.falcon.tripingly.core.designsystem.theme.spacing

/**
 * Someone else's trip: Ask to join under the map's header at the end and as high as the header (Shahin, 2026-11-22);
 * the trip's heart is in the title pill (Shahin, 2026-11-30). Tapped, it spins until the server answers, then turns
 * into "Request sent", which stays until the owner decides (also next time the trip opens); a tap on that withdraws the
 * request the same way, as ⋮ does (Shahin, 2026-12-01). While it spins ([isSending]) it keeps its state and takes no tap.
 */
@Composable
internal fun ViewerJoinPill(joinButton: JoinButton, onAction: (MapAction) -> Unit, modifier: Modifier = Modifier, isSending: Boolean = false) {
    val isSent = joinButton == JoinButton.Sent
    InviteButton(
        text = stringResource(if (isSent) Res.string.map_join_sent else Res.string.map_join_trip),
        icon = if (isSent) Icons.Outlined.HowToReg else Icons.Outlined.PersonAdd,
        onClick = { onAction(if (isSent) MapAction.Header.CancelJoinRequest else MapAction.Header.RequestToJoin) }.takeUnless { isSending },
        isLoading = isSending,
        height = GlassButtonDefaults.HeaderSize,
        modifier = modifier,
    )
}

/**
 * At the start of Ask to join on someone else's trip (always a public one): what joining it means (Shahin, 2026-12-03).
 * The map shows it only while the pill says Ask to join, so it goes once the request is sent and is back when it's
 * withdrawn; it has no ✕. At least as tall as the pill, its text wraps in full. It is a speech bubble: the gap to the
 * pill is part of it (the tail's length plus a little clearance), and its tail reaches into that gap at the pill's
 * middle (Shahin, 2026-12-03).
 */
@Composable
internal fun ViewerJoinNote(modifier: Modifier = Modifier) {
    val gap = TailLength + TailClearance
    val corners = MaterialTheme.shapes.large
    val shape = remember(corners, gap) { SpeechBubbleShape(corners, gap = gap, tailCenterY = GlassButtonDefaults.HeaderSize / 2) }
    GlassSurface(modifier = modifier, shape = shape, blur = false) {
        Box(Modifier.heightIn(min = GlassButtonDefaults.HeaderSize).padding(end = gap), contentAlignment = Alignment.CenterStart) {
            Text(
                text = stringResource(Res.string.map_join_public_note),
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(horizontal = MaterialTheme.spacing.medium, vertical = MaterialTheme.spacing.small),
            )
        }
    }
}

/**
 * A [corners] card that ends a [gap] short of the shape's end, with a tail on its end edge centred [tailCenterY] from
 * the top. The tail reaches into the gap and stops [TailClearance] short of what is beside it. One outline (the union),
 * so the glass's shadow, clip and edge follow the tail too.
 */
private class SpeechBubbleShape(private val corners: CornerBasedShape, private val gap: Dp, private val tailCenterY: Dp) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline = with(density) {
        val isRtl = layoutDirection == LayoutDirection.Rtl
        val gapPx = gap.toPx()
        val card = Path().apply {
            addOutline(corners.createOutline(Size(size.width - gapPx, size.height), layoutDirection, density))
            if (isRtl) translate(Offset(gapPx, 0f))
        }
        val edge = if (isRtl) gapPx else size.width - gapPx
        val reach = (gapPx - TailClearance.toPx()) * if (isRtl) -1f else 1f
        val half = TailHalfBase.toPx()
        val y = tailCenterY.toPx()
        val tail = Path().apply {
            moveTo(edge, y - half)
            lineTo(edge + reach, y)
            lineTo(edge, y + half)
            close()
        }
        Outline.Generic(Path.combine(PathOperation.Union, card, tail))
    }
}

private val TailHalfBase = 6.dp

/** How far the tail reaches out of the card (Shahin, 2026-12-03: 4 dp longer than the first 6 dp). */
private val TailLength = 10.dp
private val TailClearance = 2.dp

/** Ask to join, sending, and sent; the note beside Ask to join. */
@Composable
private fun ViewerJoinPillPreviewContent() {
    Column(
        modifier = Modifier.background(MaterialTheme.colorScheme.surfaceContainerHigh).padding(MaterialTheme.spacing.medium),
        verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small),
        horizontalAlignment = Alignment.End,
    ) {
        ViewerJoinPill(JoinButton.Ask, onAction = {})
        ViewerJoinPill(JoinButton.Ask, onAction = {}, isSending = true)
        ViewerJoinPill(JoinButton.Sent, onAction = {})
        ViewerJoinNote()
    }
}

@Preview
@Composable
private fun ViewerJoinPillPreview() {
    TripinglyTheme { ViewerJoinPillPreviewContent() }
}

@Preview
@Composable
private fun ViewerJoinPillDarkPreview() {
    TripinglyTheme(darkTheme = true) { ViewerJoinPillPreviewContent() }
}
