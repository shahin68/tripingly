package com.falcon.tripingly.feature.social.presentation.explore

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.NearMe
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import com.falcon.tripingly.core.designsystem.component.AppTextField
import com.falcon.tripingly.core.designsystem.component.AppTextFieldStyle
import com.falcon.tripingly.core.designsystem.component.SheetHeader
import com.falcon.tripingly.core.designsystem.component.SuggestionItem
import com.falcon.tripingly.core.designsystem.component.icon
import com.falcon.tripingly.core.designsystem.component.verticalFadingEdge
import com.falcon.tripingly.core.designsystem.theme.TripinglyTheme
import com.falcon.tripingly.core.designsystem.theme.spacing
import com.falcon.tripingly.core.model.place.PlaceSearchResult
import com.falcon.tripingly.feature.social.generated.resources.Res
import com.falcon.tripingly.feature.social.generated.resources.social_error_search
import com.falcon.tripingly.feature.social.generated.resources.social_near_me
import com.falcon.tripingly.feature.social.generated.resources.social_search_none
import com.falcon.tripingly.feature.social.generated.resources.social_where_hint
import com.falcon.tripingly.feature.social.generated.resources.social_where_near_me_hint
import com.falcon.tripingly.feature.social.generated.resources.social_where_title
import com.falcon.tripingly.feature.social.generated.resources.social_where_worldwide
import com.falcon.tripingly.feature.social.generated.resources.social_where_worldwide_hint
import com.falcon.tripingly.feature.social.presentation.component.EmptyText
import com.falcon.tripingly.feature.social.presentation.component.previewPickedPlace
import com.falcon.tripingly.feature.social.presentation.explore.ExploreViewModel.Where
import kotlinx.collections.immutable.persistentListOf
import org.jetbrains.compose.resources.stringResource

/**
 * Where Explore looks (Shahin, 2026-12-03): a field for a city, region or country; while it's empty, Near me, Worldwide and
 * the places picked last ([WhereViewModel.State.recents]); typed, what it finds. A row picks ([onPick]) and the sheet closes.
 */
@Composable
internal fun WhereSheet(
    state: WhereViewModel.State,
    queryField: TextFieldState,
    onQueryChange: (String) -> Unit,
    onPick: (Where) -> Unit,
    onClose: () -> Unit,
) {
    val list = rememberLazyListState()
    Column(Modifier.fillMaxWidth()) {
        SheetHeader(title = stringResource(Res.string.social_where_title), onClose = onClose)
        AppTextField(
            state = queryField,
            placeholder = stringResource(Res.string.social_where_hint),
            onTextChange = onQueryChange,
            isLoading = state.isSearching,
            style = AppTextFieldStyle.Search,
            modifier = Modifier.fillMaxWidth().padding(horizontal = MaterialTheme.spacing.medium),
        )
        // A list inside a sheet: it fades where more of it is hidden.
        LazyColumn(
            state = list,
            modifier = Modifier.verticalFadingEdge(list),
            contentPadding = PaddingValues(top = MaterialTheme.spacing.small, bottom = MaterialTheme.spacing.large),
        ) {
            if (!state.isTyped) {
                item(key = "nearMe") {
                    SuggestionItem(
                        title = stringResource(Res.string.social_near_me),
                        subtitle = stringResource(Res.string.social_where_near_me_hint),
                        icon = Icons.Outlined.NearMe,
                        onClick = { onPick(Where.NearMe) },
                        modifier = Modifier.animateItem(),
                    )
                }
                item(key = "worldwide") {
                    SuggestionItem(
                        title = stringResource(Res.string.social_where_worldwide),
                        subtitle = stringResource(Res.string.social_where_worldwide_hint),
                        icon = Icons.Outlined.Public,
                        onClick = { onPick(Where.Worldwide) },
                        modifier = Modifier.animateItem(),
                    )
                }
                places(state.recents, keyPrefix = "recent", onPick)
            } else {
                places(state.results, keyPrefix = "result", onPick)
                if (!state.isSearching && state.results.isEmpty()) {
                    item(key = "none") {
                        EmptyText(stringResource(if (state.hasFailed) Res.string.social_error_search else Res.string.social_search_none), Modifier.animateItem())
                    }
                }
            }
        }
    }
}

private fun LazyListScope.places(places: List<PlaceSearchResult>, keyPrefix: String, onPick: (Where) -> Unit) {
    // Two places can share a name (Frankfurt in Hesse and in Brandenburg): their address tells them apart; the view model
    // keeps one of each name and address.
    items(places, key = { "$keyPrefix:${it.name}:${it.address}" }) { place ->
        SuggestionItem(
            title = place.name,
            subtitle = place.address,
            icon = place.icon(),
            onClick = { onPick(Where.Place(place)) },
            modifier = Modifier.animateItem(),
        )
    }
}

@Composable
private fun WhereSheetPreviewContent() {
    Column(Modifier.background(MaterialTheme.colorScheme.surface)) {
        WhereSheet(
            state = WhereViewModel.State(recents = persistentListOf(previewPickedPlace)),
            queryField = TextFieldState(),
            onQueryChange = {},
            onPick = {},
            onClose = {},
        )
    }
}

@Preview
@Composable
private fun WhereSheetPreview() {
    TripinglyTheme { WhereSheetPreviewContent() }
}

@Preview
@Composable
private fun WhereSheetDarkPreview() {
    TripinglyTheme(darkTheme = true) { WhereSheetPreviewContent() }
}
