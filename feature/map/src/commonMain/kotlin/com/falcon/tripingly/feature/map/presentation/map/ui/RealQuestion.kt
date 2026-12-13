package com.falcon.tripingly.feature.map.presentation.map.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.falcon.tripingly.core.designsystem.component.ButtonSize
import com.falcon.tripingly.core.designsystem.component.GlassDefaults
import com.falcon.tripingly.core.designsystem.component.SecondaryButton
import com.falcon.tripingly.core.designsystem.theme.TripinglyTheme
import com.falcon.tripingly.core.designsystem.theme.extendedColors
import com.falcon.tripingly.core.designsystem.theme.spacing
import com.falcon.tripingly.core.model.place.RealQuestion
import com.falcon.tripingly.feature.map.generated.resources.Res
import com.falcon.tripingly.feature.map.generated.resources.map_spot_real_hint
import com.falcon.tripingly.feature.map.generated.resources.map_spot_real_no
import com.falcon.tripingly.feature.map.generated.resources.map_spot_real_question
import com.falcon.tripingly.feature.map.generated.resources.map_spot_real_said_no
import com.falcon.tripingly.feature.map.generated.resources.map_spot_real_said_yes
import com.falcon.tripingly.feature.map.generated.resources.map_spot_real_thanks
import com.falcon.tripingly.feature.map.generated.resources.map_spot_real_yes
import org.jetbrains.compose.resources.stringResource

/**
 * "Is this spot real?" on a spot on Spotlight not yet approved, for someone who may answer (Two worlds, 2026-12-13): in
 * its own soft box like a [com.falcon.tripingly.core.designsystem.component.NoteCard], right under "Spot by" (board "A
 * new spot" of the Two worlds canvas; Shahin, 2026-12-13), with a line on why it matters and No and Yes side by side.
 * Once answered the same box thanks me and says what I said, and never asks again; the tapped answer spins until the
 * server has it (Shahin, 2026-12-13), an error puts the question back with the Error Banner.
 */
@Composable
internal fun RealQuestion(question: RealQuestion, onVote: (real: Boolean) -> Unit, modifier: Modifier = Modifier) {
    Surface(modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainerHigh) {
        AnimatedContent(question.myVote, Modifier.padding(MaterialTheme.spacing.medium), label = "real question") { vote ->
            if (vote == null) {
                Column(verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small)) {
                    Column {
                        Text(stringResource(Res.string.map_spot_real_question), style = MaterialTheme.typography.titleSmall)
                        Text(stringResource(Res.string.map_spot_real_hint), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small)) {
                        // Both answers look the same, in the soft green of a chosen chip with the glass's thin edge: a fair
                        // question, not a warning or the card's main action (Shahin, 2026-12-13). The tapped one spins until
                        // the server has it.
                        val edge = BorderStroke(GlassDefaults.Edge, MaterialTheme.extendedColors.glassEdge)
                        listOf(false to Res.string.map_spot_real_no, true to Res.string.map_spot_real_yes).forEach { (real, label) ->
                            SecondaryButton(
                                stringResource(label),
                                onClick = { onVote(real) },
                                enabled = question.canVote,
                                isLoading = question.sending == real,
                                size = ButtonSize.Small,
                                containerColor = MaterialTheme.extendedColors.highlight,
                                contentColor = MaterialTheme.extendedColors.onHighlight,
                                border = edge,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.medium), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(ThanksIconSize))
                    Column {
                        Text(stringResource(Res.string.map_spot_real_thanks), style = MaterialTheme.typography.titleSmall)
                        Text(
                            stringResource(if (vote) Res.string.map_spot_real_said_yes else Res.string.map_spot_real_said_no),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

private val ThanksIconSize = 24.dp

@Composable
private fun RealQuestionPreviewContent() {
    Column(
        Modifier.background(MaterialTheme.colorScheme.surfaceContainerLow).padding(MaterialTheme.spacing.large),
        verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.large),
    ) {
        RealQuestion(RealQuestion(canVote = true, myVote = null), onVote = {})
        RealQuestion(RealQuestion(canVote = false, myVote = null, sending = true), onVote = {})
        RealQuestion(RealQuestion(canVote = false, myVote = true), onVote = {})
        RealQuestion(RealQuestion(canVote = false, myVote = false), onVote = {})
    }
}

@Preview
@Composable
private fun RealQuestionPreview() {
    TripinglyTheme { RealQuestionPreviewContent() }
}

@Preview
@Composable
private fun RealQuestionDarkPreview() {
    TripinglyTheme(darkTheme = true) { RealQuestionPreviewContent() }
}
