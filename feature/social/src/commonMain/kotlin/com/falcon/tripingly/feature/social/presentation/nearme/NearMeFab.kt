package com.falcon.tripingly.feature.social.presentation.nearme

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.NearMe
import androidx.compose.material.icons.outlined.NearMe
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.falcon.tripingly.core.designsystem.component.ShowMessage
import com.falcon.tripingly.core.designsystem.component.TabFabAction
import com.falcon.tripingly.core.designsystem.component.rememberHaptics
import com.falcon.tripingly.core.location.permission.rememberLocationPermissionController
import com.falcon.tripingly.core.ui.ObserveAsEvents
import com.falcon.tripingly.core.ui.UiText
import com.falcon.tripingly.feature.social.generated.resources.Res
import com.falcon.tripingly.feature.social.generated.resources.social_near_me
import com.falcon.tripingly.feature.social.presentation.nearme.NearMe.Event
import com.falcon.tripingly.feature.social.presentation.nearme.NearMe.State
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject

/**
 * The tab shell's floating button as Near me ([NearMe]), the map's location icons on it: outlined while off, filled while on,
 * a spinner while the location is found. It asks for the permission, says why it couldn't turn on, and goes off when the
 * permission ended while the app was away (checked on every return and whenever a tab with it shows). [expanded]: the tab's
 * list is at its top.
 */
@Composable
internal fun rememberNearMeFab(expanded: Boolean, nearMe: NearMe = koinInject()): TabFabAction {
    val state by nearMe.state.collectAsStateWithLifecycle()
    val message by nearMe.message.collectAsStateWithLifecycle()
    val haptics = rememberHaptics()
    val permission = rememberLocationPermissionController(onResult = nearMe::onPermissionAnswer)
    LifecycleResumeEffect(permission) {
        nearMe.onResume(permission.status())
        onPauseOrDispose {}
    }
    ObserveAsEvents(nearMe.events) { event ->
        when (event) {
            Event.RequestPermission -> permission.request()
        }
    }
    ShowMessage(message = message?.asString(), onShown = nearMe::messageShown, isError = message !is UiText.Note)
    val isOn = state is State.On
    return TabFabAction(
        key = "nearMe",
        label = stringResource(Res.string.social_near_me),
        icon = if (isOn) Icons.Filled.NearMe else Icons.Outlined.NearMe,
        expanded = expanded,
        isBusy = state == State.Locating,
        selected = isOn,
        onClick = {
            if (state != State.Locating) haptics.toggle(on = !isOn)
            nearMe.onTap(permission.status())
        },
    )
}
