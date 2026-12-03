package com.falcon.tripingly.feature.trips.presentation.screen

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import com.falcon.tripingly.core.designsystem.component.AppTextField
import com.falcon.tripingly.core.designsystem.component.AppTextFieldStyle
import com.falcon.tripingly.core.designsystem.component.TabFabAction
import com.falcon.tripingly.feature.trips.generated.resources.Res
import com.falcon.tripingly.feature.trips.generated.resources.home_fab_add_trip
import com.falcon.tripingly.feature.trips.generated.resources.home_search_placeholder_trips
import com.falcon.tripingly.feature.trips.presentation.screen.HomeViewModel.Action
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

/*
 * The Trips tab's parts of the tab shell's shared bars. They use the same [HomeViewModel] as the tab itself (the
 * view model belongs to the shell's back stack entry).
 */

/** Searches My Trips as the user types; shown under the shell's top bar once its search button opens it, until [onClose]. */
@Composable
fun TripsSearchField(onClose: () -> Unit, modifier: Modifier = Modifier, viewModel: HomeViewModel = koinViewModel()) {
    AppTextField(
        state = viewModel.searchField,
        placeholder = stringResource(Res.string.home_search_placeholder_trips),
        onTextChange = { viewModel.onAction(Action.SearchQueryChanged(it)) },
        onClose = onClose,
        modifier = modifier.fillMaxWidth(),
        style = AppTextFieldStyle.Search,
    )
}

/**
 * The tab shell's floating button on the Trips tab: New trip opens the New trip sheet. It folds to its icon once the trips
 * are scrolled, back to "New trip" at the top, as Gmail's Compose (Shahin, 2026-11-08).
 */
@Composable
fun rememberAddTripFab(viewModel: HomeViewModel = koinViewModel()): TabFabAction {
    val expanded by remember(viewModel) { derivedStateOf { viewModel.tripList.firstVisibleItemIndex == 0 } }
    val label = stringResource(Res.string.home_fab_add_trip)
    return TabFabAction(key = "addTrip", label = label, icon = Icons.Default.Add, expanded = expanded, onClick = { viewModel.onAction(Action.Trips.Add) })
}
