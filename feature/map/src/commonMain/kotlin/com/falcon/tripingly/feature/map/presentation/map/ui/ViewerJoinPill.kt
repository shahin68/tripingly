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
 * withdrawn; it has no ✕. At least as tall as the pill, its text wraps in full.
 */
@Composable
internal fun ViewerJoinNote(modifier: Modifier = Modifier) {
    GlassSurface(modifier = modifier, shape = MaterialTheme.shapes.large, blur = false) {
        Box(Modifier.heightIn(min = GlassButtonDefaults.HeaderSize), contentAlignment = Alignment.CenterStart) {
            Text(
                text = stringResource(Res.string.map_join_public_note),
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(horizontal = MaterialTheme.spacing.medium, vertical = MaterialTheme.spacing.small),
            )
        }
    }
}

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
