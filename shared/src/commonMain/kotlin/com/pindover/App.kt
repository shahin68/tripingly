package com.pindover

import com.pindover.core.data.account.SessionRepository
import com.pindover.core.model.account.SessionState
import com.pindover.core.designsystem.component.LocalLogoAnimations
import com.pindover.core.designsystem.component.LocalMyUserId
import com.pindover.core.designsystem.component.LocalOpenPaywall
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.scene.Scene
import androidx.navigation3.ui.LocalNavAnimatedContentScope
import androidx.navigation3.ui.NavDisplay
import coil3.ImageLoader
import coil3.compose.setSingletonImageLoaderFactory
import com.pindover.core.common.result.AppResult
import com.pindover.core.data.account.SignedInStart
import com.pindover.core.data.billing.ProRepository
import com.pindover.core.data.config.AppConfigRepository
import com.pindover.core.data.language.AppLanguageRepository
import com.pindover.core.data.push.PushNotifications
import com.pindover.core.data.realtime.LiveUpdates
import com.pindover.core.data.trips.MarkerRepository
import com.pindover.core.designsystem.browser.rememberInAppUriHandler
import com.pindover.core.designsystem.component.LocalPlaceKinds
import com.pindover.core.designsystem.component.LocalReportNoteMaxChars
import com.pindover.core.designsystem.component.LocalTripMaxDays
import com.pindover.core.designsystem.component.LocalAppealMaxChars
import com.pindover.core.designsystem.component.LocalReportReasons
import com.pindover.core.designsystem.component.LocalScreenArrived
import com.pindover.core.designsystem.component.LocalScreenOnTop
import com.pindover.core.designsystem.component.LocalMessageBanner
import com.pindover.core.designsystem.component.MessageBannerHost
import com.pindover.core.designsystem.component.LocalPhotoViewerLayer
import com.pindover.core.designsystem.component.PhotoViewerLayer
import com.pindover.core.designsystem.component.PhotoViewerLayerHost
import com.pindover.core.designsystem.component.safeTopAndSides
import com.pindover.core.designsystem.language.AppLanguageProvider
import com.pindover.core.designsystem.theme.PindoverTheme
import com.pindover.core.model.place.AppealItem
import com.pindover.core.model.place.AppealTarget
import com.pindover.core.navigation.AppealKind
import com.pindover.core.network.ApiConfig
import com.pindover.core.network.auth.SessionEvents
import com.pindover.shell.UpdateRequired
import com.pindover.core.navigation.Home
import com.pindover.core.navigation.NavConfig
import com.pindover.core.navigation.Notifications
import com.pindover.core.navigation.Appeal
import com.pindover.core.navigation.Paywall
import com.pindover.core.navigation.Profile
import com.pindover.core.navigation.Settings
import com.pindover.core.navigation.TripMap
import com.pindover.core.navigation.TrustStar
import com.pindover.core.navigation.openOnce
import com.pindover.deeplink.DeepLink
import com.pindover.deeplink.DeepLinks
import com.pindover.feature.auth.presentation.gate.AuthGate
import com.pindover.feature.map.presentation.map.MapRoute
import com.pindover.feature.notifications.presentation.NotificationCenterRoute
import com.pindover.feature.social.presentation.appeal.AppealRoute
import com.pindover.feature.paywall.presentation.PaywallRoute
import com.pindover.feature.settings.presentation.SettingsRoute
import com.pindover.feature.social.presentation.profile.ProfileRoute
import com.pindover.feature.social.presentation.star.TrustStarRoute
import com.pindover.feature.trips.presentation.members.TripMembersSheets
import com.pindover.shell.KeepMapSceneStrategy
import com.pindover.shell.entryKey
import com.pindover.shell.rememberAwakeMapsNavEntryDecorator
import com.pindover.shell.MainTabs
import com.pindover.shell.ScreenTransitions
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlin.time.Duration.Companion.milliseconds
import org.koin.compose.getKoin
import org.koin.compose.koinInject
import com.pindover.core.navigation.SpotMap
import com.pindover.core.navigation.Spotlight
import com.pindover.feature.map.presentation.component.LocalMapIdsEnabled
import com.pindover.feature.map.presentation.spot.SpotMapRoute
import com.pindover.feature.map.presentation.spotlight.SpotlightRoute

/** [onStarted]: the first real screen is on (Android lets its splash go then). */
@Composable
fun App(onStarted: () -> Unit = {}) {
    val imageLoader = koinInject<ImageLoader>()
    setSingletonImageLoaderFactory { imageLoader }
    // The language picked in Settings, or the phone's. The phone's own settings can change it too (Android 13+).
    val languages = koinInject<AppLanguageRepository>()
    val language by languages.chosen.collectAsState()
    LifecycleResumeEffect(languages) {
        languages.reload()
        onPauseOrDispose {}
    }
    // The server's lists are labelled in the app's language: a new language reads them again.
    val appConfig = koinInject<AppConfigRepository>()
    LaunchedEffect(appConfig, language) { appConfig.refreshIfLanguageChanged() }
    val config by appConfig.config.collectAsState()
    // A trip I own may be longer with Pro: GET /me says how long (Two worlds, 2026-12-13). Without Pro (also the moment
    // it ends here, before the server is asked again) and before sign-in, app-config's free number.
    val session by koinInject<SessionRepository>().session.collectAsState()
    val isPro by koinInject<ProRepository>().isPro.collectAsState()
    val tripMaxDays = (session as? SessionState.SignedIn)?.account?.tripMaxDays?.takeIf { isPro } ?: config.tripMaxDays
    val sessionEvents = koinInject<SessionEvents>()
    val apiConfig = koinInject<ApiConfig>()
    AppLanguageProvider(language) {
        PindoverTheme {
            // The full-screen photo viewer is drawn over every screen, in the same window (see PhotoViewer).
            val photoViewerLayer = remember { PhotoViewerLayer() }
            // Links (legal documents and others) open in an in-app browser, not the external one.
            // Text and icons without a colour of their own take the background's "on" colour everywhere, also where no
            // Surface, Scaffold or sheet sets one, so nothing falls back to black in dark mode.
            // Place kinds and report reasons are named (and kinds drawn) from the server's lists, like string resources.
            CompositionLocalProvider(
                LocalUriHandler provides rememberInAppUriHandler(),
                LocalContentColor provides MaterialTheme.colorScheme.onBackground,
                LocalPlaceKinds provides config.placeKinds,
                LocalReportReasons provides config.reportReasons,
                LocalReportNoteMaxChars provides config.reportNoteMaxChars,
                LocalAppealMaxChars provides config.appealMaxChars,
                LocalTripMaxDays provides tripMaxDays,
                LocalLogoAnimations provides config.logoAnimationsEnabled,
                LocalMapIdsEnabled provides config.mapIdsEnabled,
                LocalPhotoViewerLayer provides photoViewerLayer,
            ) {
                // Every screen's errors and notes show in one floating banner (see MessageBanner).
                // The window behind is the theme's background too: a screen shrinking back under another shows no edge.
                Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
                    // A build the server no longer serves asks for an update instead of showing screens that can't load.
                    val updateRequired by sessionEvents.updateRequired.collectAsState()
                    if (updateRequired) {
                        // Refused at start, before any screen: this is the first one, so the splash goes.
                        LaunchedEffect(Unit) { onStarted() }
                        UpdateRequired(apiConfig.storeUrl)
                    } else {
                        AuthGate(onStarted = onStarted) { MainNavigation() }
                    }
                    PhotoViewerLayerHost(photoViewerLayer)
                    MessageBannerHost(
                        Modifier
                            .align(Alignment.TopCenter)
                            .windowInsetsPadding(WindowInsets.safeTopAndSides),
                    )
                }
            }
        }
    }
}

@Composable
private fun MainNavigation() {
    // Signed in from here on: live updates while the app is in the foreground.
    val liveUpdates = koinInject<LiveUpdates>()
    LifecycleStartEffect(liveUpdates) {
        liveUpdates.start()
        onStopOrDispose { liveUpdates.stop() }
    }
    // And whatever else each part of the app starts once signed in.
    val koin = getKoin()
    LaunchedEffect(koin) { koin.getAll<SignedInStart>().forEach { it.start() } }
    val backStack = rememberNavBackStack(NavConfig, Home)
    // An open photo viewer belongs to the screen it was opened on: another screen (a push, a profile), or signing out, closes it.
    val photoViewerLayer = LocalPhotoViewerLayer.current
    LaunchedEffect(backStack.lastOrNull()) { photoViewerLayer.requestClose() }
    DisposableEffect(photoViewerLayer) { onDispose { photoViewerLayer.requestClose() } }
    // Wherever the app names a person, it names me "You".
    val session by koinInject<SessionRepository>().session.collectAsState()
    val myUserId = (session as? SessionState.SignedIn)?.account?.id
    val goBack = { if (backStack.size > 1) backStack.removeAt(backStack.size - 1) }
    val openAppeal: (AppealItem) -> Unit = { backStack.openOnce(it.toRoute()) }
    // A screen that is done closes first; its note shows on the banner once the screen under it is back (board 7).
    val banner = LocalMessageBanner.current
    val scope = rememberCoroutineScope()
    val goBackWithNote: (String) -> Unit = { note ->
        goBack()
        scope.launch {
            delay(ScreenTransitions.BACK_MILLIS.milliseconds)
            banner.show(note, isError = false)
        }
    }

    // A tapped push opens what it's about, once signed in.
    val deepLinks = koinInject<DeepLinks>()
    val markers = koinInject<MarkerRepository>()
    val push = koinInject<PushNotifications>()
    LaunchedEffect(deepLinks) {
        deepLinks.next.filterNotNull().collect {
            val link = deepLinks.take() ?: return@collect
            link.notificationId?.let { launch { push.opened(it) } }
            val route = when (link) {
                is DeepLink.Trip -> TripMap(link.tripId)
                is DeepLink.Marker ->
                    (markers.tripIdOfMarker(link.markerId) as? AppResult.Success)?.data?.let { TripMap(it, stopId = link.markerId, showComments = link.showComments) }
                is DeepLink.Members -> TripMap(link.tripId, showMembers = true)
                is DeepLink.Place -> SpotMap(link.placeId, showComments = link.showComments)
                is DeepLink.User -> Profile(link.username)
                // My Followers are on the Profile tab: back to the tabs, which switch to it.
                is DeepLink.Followers -> {
                    while (backStack.size > 1) backStack.removeAt(backStack.lastIndex)
                    deepLinks.showFollowers()
                    null
                }
                // My Photos are on the Profile tab too.
                is DeepLink.MyPhoto -> {
                    while (backStack.size > 1) backStack.removeAt(backStack.lastIndex)
                    deepLinks.showPhoto(link.photoId)
                    null
                }
                is DeepLink.Star -> TrustStar
                is DeepLink.Notifications -> Notifications
                is DeepLink.Settings -> Settings
                is DeepLink.Home -> null
            }
            // The same trip already open opens again on what this push is about.
            if (route != null) backStack.openOnce(route)
        }
    }

    NavDisplay(
        backStack = backStack,
        onBack = { goBack() },
        // Each screen's ViewModels live while it is on the back stack; leaving it, or signing out
        // (this whole display goes away), clears them. Rotation keeps them. Only the last three maps keep theirs.
        entryDecorators = listOf(
            rememberSaveableStateHolderNavEntryDecorator(),
            rememberAwakeMapsNavEntryDecorator(backStack),
        ),
        // The trip map stays composed under the screens opened over it, so going back to it is instant.
        sceneStrategies = listOf(remember { KeepMapSceneStrategy<NavKey>() }),
        transitionSpec = ScreenTransitions.push(),
        // The trip map leaves to the right; every other screen slides down.
        popTransitionSpec = {
            if (KeepMapSceneStrategy.isMap(initialState)) ScreenTransitions.mapPop<Scene<NavKey>>().invoke(this) else ScreenTransitions.pop<Scene<NavKey>>().invoke(this)
        },
        predictivePopTransitionSpec = { edge ->
            if (KeepMapSceneStrategy.isMap(initialState)) {
                ScreenTransitions.mapPredictivePop<Scene<NavKey>>().invoke(this, edge)
            } else {
                ScreenTransitions.predictivePop<Scene<NavKey>>().invoke(this, edge)
            }
        },
    ) { route ->
        NavEntry(route, contentKey = route.entryKey(), metadata = if (route is TripMap || route is SpotMap || route is Spotlight) KeepMapSceneStrategy.keepUnder else emptyMap()) { key ->
            // Once this screen's slide in has ended, and from then on.
            val transition = LocalNavAnimatedContentScope.current.transition
            val arrived by produceState(false, transition) {
                snapshotFlow { transition.currentState == transition.targetState }.first { it }
                value = true
            }
            // Only the top screen shows its sheets: under the screen a back swipe leaves, they'd cover it.
            // A banner's Get Pro (a free limit Pro lifts) opens the paywall over this screen; its sheets come back after.
            val openPaywall = remember(backStack) { { backStack.openOnce(Paywall) } }
            CompositionLocalProvider(
                LocalScreenOnTop provides (key == backStack.lastOrNull()),
                LocalScreenArrived provides arrived,
                LocalMyUserId provides myUserId,
                LocalOpenPaywall provides openPaywall,
            ) {
                when (key) {
                    is Home -> MainTabs(
                        onOpenTrip = { backStack.openOnce(TripMap(it)) },
                        onOpenStop = { tripId, stopId -> backStack.openOnce(TripMap(tripId, stopId)) },
                        onOpenProfile = { backStack.openOnce(Profile(it)) },
                        onOpenSpot = { backStack.openOnce(SpotMap(it)) },
                        onOpenSpotlight = { backStack.openOnce(Spotlight) },
                        onOpenAppeal = openAppeal,
                        onOpenSettings = { backStack.openOnce(Settings) },
                        onOpenNotifications = { backStack.openOnce(Notifications) },
                        onOpenStar = { backStack.openOnce(TrustStar) },
                    )
                    is TripMap -> {
                        MapRoute(
                            tripId = key.tripId,
                            stopId = key.stopId,
                            showMembers = key.showMembers,
                            showComments = key.showComments,
                            onNavigateBack = { goBack() },
                            onOpenProfile = { backStack.openOnce(Profile(it)) },
                            onOpenAppeal = openAppeal,
                            onOpenTrip = { backStack.openOnce(TripMap(it)) },
                            onOpenPaywall = { backStack.openOnce(Paywall) },
                            membersContent = { tripId, onDismiss -> TripMembersSheets(tripId = tripId, onDismiss = onDismiss, onOpenProfile = { backStack.openOnce(Profile(it)) }) },
                        )
                    }
                    is SpotMap -> SpotMapRoute(
                        placeId = key.placeId,
                        showComments = key.showComments,
                        onNavigateBack = { goBack() },
                        onOpenProfile = { backStack.openOnce(Profile(it)) },
                        onOpenAppeal = openAppeal,
                        onOpenTrip = { backStack.openOnce(TripMap(it)) },
                        onOpenPaywall = { backStack.openOnce(Paywall) },
                    )
                    is Spotlight -> SpotlightRoute(
                        onNavigateBack = { goBack() },
                        onOpenProfile = { backStack.openOnce(Profile(it)) },
                        onOpenAppeal = openAppeal,
                        onOpenTrip = { backStack.openOnce(TripMap(it)) },
                        onOpenPaywall = { backStack.openOnce(Paywall) },
                    )
                    is Profile -> ProfileRoute(
                        username = key.username,
                        onBack = { goBack() },
                        onOpenTrip = { backStack.openOnce(TripMap(it)) },
                        onOpenProfile = { backStack.openOnce(Profile(it)) },
                        onOpenSpot = { backStack.openOnce(SpotMap(it)) },
                        onOpenStop = { tripId, stopId -> backStack.openOnce(TripMap(tripId, stopId)) },
                    )
                    // A tap opens what it's about the way a tapped push does.
                    is Notifications -> NotificationCenterRoute(onBack = { goBack() }, onOpen = { link, id -> deepLinks.open(DeepLink.parse(link, id)) })
                    is Appeal -> AppealRoute(item = key.toItem(), onBack = { goBack() }, onSent = goBackWithNote)
                    is Settings -> SettingsRoute(onBack = { goBack() }, onOpenPro = { backStack.openOnce(Paywall) })
                    is Paywall -> PaywallRoute(onBack = { goBack() })
                    is TrustStar -> TrustStarRoute(onClose = { goBack() })
                }
            }
        }
    }
}

private fun AppealItem.toRoute() = Appeal(
    kind = when (target) {
        is AppealTarget.Spot -> AppealKind.Spot
        is AppealTarget.Photo -> AppealKind.Photo
        is AppealTarget.Trip -> AppealKind.Trip
        is AppealTarget.Stop -> AppealKind.Stop
        is AppealTarget.Comment -> AppealKind.Comment
    },
    id = target.id,
    name = name,
    photoUrl = photoUrl,
)

private fun Appeal.toItem() = AppealItem(
    target = when (kind) {
        AppealKind.Spot -> AppealTarget.Spot(id)
        AppealKind.Photo -> AppealTarget.Photo(id)
        AppealKind.Trip -> AppealTarget.Trip(id)
        AppealKind.Stop -> AppealTarget.Stop(id)
        AppealKind.Comment -> AppealTarget.Comment(id)
    },
    name = name,
    photoUrl = photoUrl,
)
