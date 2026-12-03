package com.falcon.tripingly.feature.social.presentation.explore

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.falcon.tripingly.core.designsystem.component.ButtonSize
import com.falcon.tripingly.core.designsystem.component.Illustration
import com.falcon.tripingly.core.designsystem.component.PrimaryButton
import com.falcon.tripingly.core.designsystem.component.SecondaryButton
import com.falcon.tripingly.core.designsystem.theme.TripinglyTheme
import com.falcon.tripingly.core.designsystem.theme.spacing
import com.falcon.tripingly.core.location.permission.LocationPermission
import com.falcon.tripingly.core.location.permission.LocationPermissionController
import com.falcon.tripingly.core.location.permission.rememberLocationPermissionController
import com.falcon.tripingly.feature.social.generated.resources.Res
import com.falcon.tripingly.feature.social.generated.resources.social_location_allow
import com.falcon.tripingly.feature.social.generated.resources.social_location_off_message
import com.falcon.tripingly.feature.social.generated.resources.social_location_off_title
import com.falcon.tripingly.feature.social.generated.resources.social_location_open_settings
import com.falcon.tripingly.feature.social.generated.resources.social_location_pick_place
import com.falcon.tripingly.feature.social.generated.resources.social_location_turn_on
import com.falcon.tripingly.feature.social.presentation.explore.ExploreViewModel.LocationNeed
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource

/**
 * While Near me is picked ([isNearMe]): what the location is missing, checked on the pick, on every return to the app,
 * after the system's prompt and whenever the phone's location is switched, sent to [onChecked] (null: it can be read).
 * The returned controller's buttons fix it ([fix]).
 */
@Composable
internal fun rememberNearMeCheck(isNearMe: Boolean, onChecked: (LocationNeed?) -> Unit): LocationPermissionController {
    var changes by remember { mutableIntStateOf(0) }
    // Android reads a "no" for good as never asked: only the prompt's answer tells, so it's kept until the next answer.
    var isBlocked by remember { mutableStateOf(false) }
    val location = rememberLocationPermissionController(
        onResult = { permission ->
            isBlocked = permission == LocationPermission.Blocked
            changes++
        },
        onLocationSwitched = { changes++ },
    )
    val scope = rememberCoroutineScope()
    val currentOnChecked by rememberUpdatedState(onChecked)
    if (isNearMe) {
        LifecycleResumeEffect(location, changes) {
            val check = scope.launch { currentOnChecked(location.need(isBlocked)) }
            onPauseOrDispose { check.cancel() }
        }
    }
    return location
}

/**
 * What stands between Near me and the location: the permission, asked or only in Settings ([isBlocked]: the last prompt
 * came straight back), or the phone's location.
 */
private suspend fun LocationPermissionController.need(isBlocked: Boolean): LocationNeed? = when (status()) {
    LocationPermission.Granted -> if (isLocationOn()) null else LocationNeed.TurnOn
    LocationPermission.Blocked -> LocationNeed.OpenSettings
    LocationPermission.NotAsked, LocationPermission.ShouldExplain -> if (isBlocked) LocationNeed.OpenSettings else LocationNeed.Allow
}

/** The button of the Allow location screen: the system's prompt, the app's Settings or the switch for the phone's location. */
internal fun LocationPermissionController.fix(need: LocationNeed) = when (need) {
    LocationNeed.Allow -> request()
    LocationNeed.OpenSettings -> openSettings()
    LocationNeed.TurnOn -> turnOnLocation()
}

/**
 * Near me without the location (R13, Shahin 2026-12-03): Near me stays picked and this shows instead of the list, with
 * the one button that fixes [need] and Pick a place, which opens the Where sheet. Laid out as the error screen: centred
 * between the bars, the picture beside the words in landscape.
 */
@Composable
internal fun AllowLocation(
    need: LocationNeed,
    onFix: () -> Unit,
    onPickPlace: () -> Unit,
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
) {
    BoxWithConstraints(modifier.fillMaxSize()) {
        val isLandscape = maxWidth > maxHeight
        Box(
            modifier = Modifier
                .verticalScroll(rememberScrollState())
                .sizeIn(minWidth = maxWidth, minHeight = maxHeight)
                .padding(contentPadding)
                .padding(horizontal = MaterialTheme.spacing.extraLarge, vertical = MaterialTheme.spacing.large),
            contentAlignment = Alignment.Center,
        ) {
            if (isLandscape) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.large)) {
                    Illustration(Illustration.LocationAsk)
                    AllowLocationWords(need, onFix, onPickPlace, Modifier.weight(1f, fill = false))
                }
            } else {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.medium)) {
                    Illustration(Illustration.LocationAsk)
                    AllowLocationWords(need, onFix, onPickPlace)
                }
            }
        }
    }
}

@Composable
private fun AllowLocationWords(need: LocationNeed, onFix: () -> Unit, onPickPlace: () -> Unit, modifier: Modifier = Modifier) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small)) {
        Text(stringResource(Res.string.social_location_off_title), style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
        Text(
            stringResource(Res.string.social_location_off_message),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Row(
            modifier = Modifier.padding(top = MaterialTheme.spacing.small),
            horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small),
        ) {
            PrimaryButton(text = stringResource(need.fixLabel), onClick = onFix, size = ButtonSize.Medium)
            SecondaryButton(text = stringResource(Res.string.social_location_pick_place), onClick = onPickPlace, size = ButtonSize.Medium)
        }
    }
}

private val LocationNeed.fixLabel
    get() = when (this) {
        LocationNeed.Allow -> Res.string.social_location_allow
        LocationNeed.OpenSettings -> Res.string.social_location_open_settings
        LocationNeed.TurnOn -> Res.string.social_location_turn_on
    }

@Composable
private fun AllowLocationPreviewContent() {
    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        AllowLocation(LocationNeed.Allow, onFix = {}, onPickPlace = {}, contentPadding = PaddingValues(top = 64.dp))
    }
}

@Preview
@Composable
private fun AllowLocationPreview() {
    TripinglyTheme { AllowLocationPreviewContent() }
}

@Preview
@Composable
private fun AllowLocationDarkPreview() {
    TripinglyTheme(darkTheme = true) { AllowLocationPreviewContent() }
}

@Preview(widthDp = 800, heightDp = 360)
@Composable
private fun AllowLocationLandscapePreview() {
    TripinglyTheme { AllowLocationPreviewContent() }
}
