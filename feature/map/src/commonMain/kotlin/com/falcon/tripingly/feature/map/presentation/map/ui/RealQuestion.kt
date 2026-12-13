package com.falcon.tripingly.feature.map.presentation.map.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import com.falcon.tripingly.core.designsystem.component.PillChip
import com.falcon.tripingly.core.designsystem.theme.TripinglyTheme
import com.falcon.tripingly.core.designsystem.theme.spacing
import com.falcon.tripingly.core.model.place.RealQuestion
import com.falcon.tripingly.feature.map.generated.resources.Res
import com.falcon.tripingly.feature.map.generated.resources.map_spot_real_no
import com.falcon.tripingly.feature.map.generated.resources.map_spot_real_question
import com.falcon.tripingly.feature.map.generated.resources.map_spot_real_yes
import org.jetbrains.compose.resources.stringResource

/**
 * "Is this spot real?" on a spot on Spotlight not yet approved, for someone who may answer (Two worlds, 2026-12-13):
 * Yes and No as two [PillChip]s, my answer picked. Once, so after it both stay as they are; the answer shows at once and
 * goes back only on an error, with the Error Banner (optimistic rule). A small part of this feature: nothing shared
 * changes.
 */
@Composable
internal fun RealQuestion(question: RealQuestion, onVote: (real: Boolean) -> Unit, modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small)) {
        Text(stringResource(Res.string.map_spot_real_question), style = MaterialTheme.typography.titleSmall)
        Row(horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small)) {
            PillChip(
                stringResource(Res.string.map_spot_real_yes),
                onClick = { onVote(true) }.takeIf { question.canVote },
                selected = question.myVote == true,
            )
            PillChip(
                stringResource(Res.string.map_spot_real_no),
                onClick = { onVote(false) }.takeIf { question.canVote },
                selected = question.myVote == false,
            )
        }
    }
}

@Composable
private fun RealQuestionPreviewContent() {
    Column(
        Modifier.background(MaterialTheme.colorScheme.surfaceContainerLow).padding(MaterialTheme.spacing.large),
        verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.large),
    ) {
        RealQuestion(RealQuestion(canVote = true, myVote = null), onVote = {})
        RealQuestion(RealQuestion(canVote = false, myVote = true), onVote = {})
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
