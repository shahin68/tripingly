package com.falcon.tripingly.core.designsystem.component

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.falcon.tripingly.core.designsystem.generated.resources.Res
import com.falcon.tripingly.core.designsystem.generated.resources.text_count
import com.falcon.tripingly.core.designsystem.theme.spacing
import org.jetbrains.compose.resources.stringResource

/**
 * "12/200" under a description box with a character limit, at its end (Shahin, 2026-12-05: only descriptive boxes,
 * like the report's details; names, search and comments have none). The caller places it, e.g. `Modifier.align(End)`.
 */
@Composable
fun TextCount(count: Int, max: Int, modifier: Modifier = Modifier) {
    Text(
        stringResource(Res.string.text_count, count, max),
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier.padding(end = MaterialTheme.spacing.extraSmall),
    )
}
