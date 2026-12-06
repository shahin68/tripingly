package com.falcon.tripingly.feature.social.presentation.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.staggeredgrid.LazyStaggeredGridState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import com.falcon.tripingly.core.designsystem.theme.TripinglyTheme
import com.falcon.tripingly.core.designsystem.theme.spacing
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull

/**
 * Asks for the next page once the list is scrolled to within a few items of its end, and again whenever the list's
 * length changes while its end is still in view (a page that didn't fill the screen, or another segment shown in the
 * same list). Always the latest [onLoadMore].
 */
@Composable
internal fun LoadMoreAtEnd(listState: LazyListState, onLoadMore: () -> Unit) {
    val currentOnLoadMore by rememberUpdatedState(onLoadMore)
    LaunchedEffect(listState) {
        snapshotFlow {
            val info = listState.layoutInfo
            lengthAtEnd(info.totalItemsCount, last = info.visibleItemsInfo.lastOrNull()?.index ?: -1)
        }.distinctUntilChanged().filterNotNull().collect { currentOnLoadMore() }
    }
}

/** [LoadMoreAtEnd] for a staggered grid, whose last visible card isn't always the last one laid out. */
@Composable
internal fun LoadMoreAtEnd(gridState: LazyStaggeredGridState, onLoadMore: () -> Unit) {
    val currentOnLoadMore by rememberUpdatedState(onLoadMore)
    LaunchedEffect(gridState) {
        snapshotFlow {
            val info = gridState.layoutInfo
            lengthAtEnd(info.totalItemsCount, last = info.visibleItemsInfo.maxOfOrNull { it.index } ?: -1)
        }.distinctUntilChanged().filterNotNull().collect { currentOnLoadMore() }
    }
}

/** The list's length while [last] (the last item in view) is near its end, else null. */
private fun lengthAtEnd(total: Int, last: Int): Int? = total.takeIf { it > 0 && last >= it - LOAD_MORE_THRESHOLD }

/** A list's quiet "nothing here" line. */
@Composable
internal fun EmptyText(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        textAlign = TextAlign.Center,
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier.fillMaxWidth().padding(MaterialTheme.spacing.extraLarge),
    )
}

private const val LOAD_MORE_THRESHOLD = 3

@Preview
@Composable
private fun EmptyTextPreview() {
    TripinglyTheme { EmptyText("Nobody found by that name.", Modifier.background(MaterialTheme.colorScheme.background)) }
}

@Preview
@Composable
private fun EmptyTextDarkPreview() {
    TripinglyTheme(darkTheme = true) { EmptyText("Nobody found by that name.", Modifier.background(MaterialTheme.colorScheme.background)) }
}
