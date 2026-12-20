package com.falcon.tripingly.shell

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.graphics.painter.Painter
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.falcon.tripingly.core.data.push.NotificationCenterRepository
import com.falcon.tripingly.core.designsystem.component.AnimatedTopBar
import com.falcon.tripingly.core.designsystem.component.FloatingNavigationBar
import com.falcon.tripingly.core.designsystem.component.LivingLogoState
import com.falcon.tripingly.core.designsystem.component.LocalLogoReactions
import com.falcon.tripingly.core.designsystem.component.LogoReaction
import com.falcon.tripingly.core.designsystem.component.NavBarItem
import com.falcon.tripingly.core.designsystem.component.SearchSettingsPill
import com.falcon.tripingly.core.designsystem.component.TabFab
import com.falcon.tripingly.core.designsystem.component.TripinlyIcons
import com.falcon.tripingly.core.designsystem.component.safeSides
import com.falcon.tripingly.core.designsystem.theme.spacing
import com.falcon.tripingly.core.model.place.AppealItem
import com.falcon.tripingly.deeplink.DeepLinks
import com.falcon.tripingly.feature.social.presentation.explore.ExploreRoute
import com.falcon.tripingly.feature.social.presentation.explore.ExploreSearchField
import com.falcon.tripingly.feature.social.presentation.explore.rememberSpotlightFab
import com.falcon.tripingly.feature.social.presentation.profile.ProfileRoute
import com.falcon.tripingly.feature.trips.presentation.screen.HomeRoute
import com.falcon.tripingly.feature.trips.presentation.screen.TripsSearchField
import com.falcon.tripingly.feature.trips.presentation.screen.rememberAddTripFab
import com.falcon.tripingly.shared.generated.resources.Res
import com.falcon.tripingly.shared.generated.resources.tab_explore
import com.falcon.tripingly.shared.generated.resources.tab_profile
import com.falcon.tripingly.shared.generated.resources.tab_trips
import com.falcon.tripingly.shared.generated.resources.tab_trips_title
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject

/** The three tabs, in the bottom bar's order, with the title each shows in the top bar. */
internal enum class MainTab(val label: StringResource, val icon: Painter, val selectedIcon: Painter, val title: StringResource = label, val hasSearch: Boolean = false) {
    Trips(Res.string.tab_trips, TripinlyIcons.Trip, TripinlyIcons.TripOn, Res.string.tab_trips_title, hasSearch = true),
    Explore(Res.string.tab_explore, TripinlyIcons.Explore, TripinlyIcons.ExploreOn, hasSearch = true),
    Profile(Res.string.tab_profile, TripinlyIcons.Person, TripinlyIcons.PersonOn),
}

/**
 * The tab shell: one floating top bar and one floating bottom bar over the tabs, which the user swipes between
 * like pages or picks in the bottom bar (tap, or drag its selection; a tap on a far tab jumps there without passing the tabs in between). The top bar animates to the page shown: its
 * title and the search button in the Settings pill (Trips, Explore). The button (and Explore's people tip) opens the tab's
 * search field with the keyboard; the field's ✕ closes both. A tab keeps its search open while another is shown, like its
 * scroll position. The floating button ([TabFab]) is New trip on Trips, Spotlight on Explore (two worlds, Shahin
 * 2026-12-13) and shrinks away on Profile. Every tab keeps its scroll position and view models while another is shown
 * (they live as long as this screen); content scrolls behind both bars. Profile has a red dot while something new
 * waits in the notification center.
 */
@Composable
internal fun MainTabs(
    onOpenTrip: (tripId: String) -> Unit,
    onOpenStop: (tripId: String, stopId: String) -> Unit,
    onOpenProfile: (username: String) -> Unit,
    onOpenSpot: (placeId: String) -> Unit,
    /** Explore's Spotlight button: the map of every public spot. */
    onOpenSpotlight: () -> Unit,
    onOpenAppeal: (AppealItem) -> Unit,
    onOpenSettings: () -> Unit,
    onOpenNotifications: () -> Unit,
    onOpenStar: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val tabs = MainTab.entries
    val pagerState = rememberPagerState { tabs.size }
    val tabStates = rememberSaveableStateHolder()
    val notificationCenter = koinInject<NotificationCenterRepository>()
    val hasUnseenNotifications by notificationCenter.hasUnseen.collectAsStateWithLifecycle()
    val deepLinks = koinInject<DeepLinks>()
    // A link about several new followers: the Profile tab shows them.
    val showFollowers by deepLinks.followersRequested.collectAsStateWithLifecycle()
    LaunchedEffect(showFollowers) { if (showFollowers) pagerState.scrollToPage(MainTab.Profile.ordinal) }
    // A link about one of my photos: the Profile tab opens it.
    val showPhotoId by deepLinks.photoRequested.collectAsStateWithLifecycle()
    LaunchedEffect(showPhotoId) { if (showPhotoId != null) pagerState.scrollToPage(MainTab.Profile.ordinal) }
    val items = tabs.map { NavBarItem(stringResource(it.label), it.icon, it.selectedIcon, hasBadge = it == MainTab.Profile && hasUnseenNotifications) }
    val shown = tabs[pagerState.currentPage]
    var searching by rememberSaveable { mutableStateOf(emptySet<MainTab>()) }
    // Only a tap on the search button brings the keyboard, not a swipe back to a tab whose search is open.
    val searchFocus = remember { FocusRequester() }
    var focusSearch by remember { mutableStateOf(false) }
    LaunchedEffect(focusSearch) {
        if (!focusSearch) return@LaunchedEffect
        withFrameNanos {} // the Scaffold composes the top bar while laying out, so the field exists a frame later
        searchFocus.requestFocus()
        focusSearch = false
    }
    // The search button, and Explore's people tip.
    val openSearch = { tab: MainTab ->
        searching += tab
        focusSearch = true
    }
    // The living logo in the top bar, and where the tabs' screens send it what happens (loaded, failed, pulled...).
    val logo = remember { LivingLogoState() }
    val react = remember(logo) { { reaction: LogoReaction -> logo.react(reaction) } }
    val scrollGlance = remember(logo) { LogoScrollGlance(logo) }
    LaunchedEffect(pagerState, logo) { glanceAtTabs(pagerState, logo) }
    CompositionLocalProvider(LocalLogoReactions provides react) {
        Scaffold(
            modifier = modifier.fillMaxSize(),
            contentWindowInsets = WindowInsets(0),
            topBar = {
                AnimatedTopBar(
                    page = shown,
                    title = { stringResource(it.title) },
                    navigationIcon = { TabsLogo(logo) },
                    actions = {
                        val canSearch = shown.hasSearch && shown !in searching
                        SearchSettingsPill(onSearch = if (canSearch) ({ openSearch(shown) }) else null, onSettings = onOpenSettings)
                    },
                    search = { tab ->
                        val onClose = { searching -= tab }
                        when (tab) {
                            MainTab.Trips -> { { TripsSearchField(onClose, Modifier.focusRequester(searchFocus)) } }
                            MainTab.Explore -> { { ExploreSearchField(onClose, Modifier.focusRequester(searchFocus)) } }
                            else -> null
                        }
                    },
                    isSearchOpen = { it in searching },
                )
            },
            bottomBar = {
                FloatingNavigationBar(items = items, pagerState = pagerState)
            },
            // 8 dp closer to the bottom bar than the Scaffold's spacing (Shahin, 2026-11-08).
            floatingActionButton = {
                val action = when (shown) {
                    MainTab.Trips -> rememberAddTripFab()
                    MainTab.Explore -> rememberSpotlightFab(onOpenSpotlight)
                    MainTab.Profile -> null
                }
                TabFab(action, Modifier.windowInsetsPadding(WindowInsets.safeSides).offset(y = MaterialTheme.spacing.small))
            },
        ) { barsPadding ->
            HorizontalPager(state = pagerState, modifier = Modifier.nestedScroll(scrollGlance), key = { tabs[it].name }) { page ->
                val tab = tabs[page]
                // Explore loads once the pager has settled on it, never while a swipe passes (Shahin, 2026-12-02).
                val isSettled = pagerState.settledPage == page
                tabStates.SaveableStateProvider(tab.name) {
                    when (tab) {
                        MainTab.Trips -> HomeRoute(onNavigateToMap = onOpenTrip, onOpenProfile = onOpenProfile, barsPadding = barsPadding)
                        MainTab.Explore -> ExploreRoute(
                            onOpenTrip = onOpenTrip,
                            onOpenProfile = onOpenProfile,
                            onOpenSpot = onOpenSpot,
                            onOpenSearch = { openSearch(MainTab.Explore) },
                            isShown = isSettled,
                            barsPadding = barsPadding,
                        )
                        MainTab.Profile -> ProfileRoute(
                            username = null,
                            onBack = {},
                            onOpenTrip = onOpenTrip,
                            onOpenProfile = onOpenProfile,
                            onOpenSpot = onOpenSpot,
                            onOpenStop = onOpenStop,
                            onOpenAppeal = onOpenAppeal,
                            barsPadding = barsPadding,
                            onOpenNotifications = onOpenNotifications,
                            hasUnseenNotifications = hasUnseenNotifications,
                            onOpenStar = onOpenStar,
                            showFollowers = showFollowers,
                            onFollowersShown = deepLinks::followersShown,
                            showPhotoId = showPhotoId,
                            onPhotoShown = deepLinks::photoShown,
                        )
                    }
                }
            }
        }
    }
}
