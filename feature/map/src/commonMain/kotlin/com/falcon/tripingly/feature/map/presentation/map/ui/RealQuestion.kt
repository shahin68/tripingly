package com.falcon.tripingly.feature.map.presentation.map.ui

import androidx.compose.animation.AnimatedContent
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
import com.falcon.tripingly.core.designsystem.component.PrimaryButton
import com.falcon.tripingly.core.designsystem.theme.TripinglyTheme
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
 * Once answered the same box thanks me and says what I said, and never asks again; the answer shows at once and goes back
 * only on an error, with the Error Banner (optimistic rule). Built from shared parts; nothing shared changes.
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
                        // Both answers look the same: a fair question, not a warning (Shahin, 2026-12-13).
                        PrimaryButton(
                            stringResource(Res.string.map_spot_real_no),
                            onClick = { onVote(false) },
                            enabled = question.canVote,
                            size = ButtonSize.Small,
                            modifier = Modifier.weight(1f),
                        )
                        PrimaryButton(
                            stringResource(Res.string.map_spot_real_yes),
                            onClick = { onVote(true) },
                            enabled = question.canVote,
                            size = ButtonSize.Small,
                            modifier = Modifier.weight(1f),
                        )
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
