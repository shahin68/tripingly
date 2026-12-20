package com.falcon.tripingly.core.designsystem.component

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.falcon.tripingly.core.designsystem.generated.resources.Res
import com.falcon.tripingly.core.designsystem.generated.resources.common_back
import com.falcon.tripingly.core.designsystem.generated.resources.common_search
import com.falcon.tripingly.core.designsystem.generated.resources.common_settings
import com.falcon.tripingly.core.designsystem.theme.TripinglyTheme
import com.falcon.tripingly.core.designsystem.theme.spacing
import org.jetbrains.compose.resources.stringResource

/**
 * The floating glass header of a screen: a large [title] with [actions] on the right (usually [SettingsAction]),
 * an optional [navigationIcon] (usually [BackAction]) and an optional [search] field below. Use it as a
 * `Scaffold`'s `topBar` and draw the content behind it with the scaffold's padding as content padding. A new
 * title animates in like the tabs' shared bar ([AnimatedTopBar]).
 */
@Composable
fun FloatingTopBar(
    title: String,
    modifier: Modifier = Modifier,
    navigationIcon: (@Composable () -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
    search: (@Composable () -> Unit)? = null,
) {
    AnimatedTopBar(page = title, title = { it }, modifier = modifier, navigationIcon = navigationIcon, actions = actions, search = { search })
}

/**
 * The floating glass header shared by several pages (the tabs), showing what [page] asks for. When the page
 * changes it animates: the old [title] fades out and the new one fades in rising a little ([titleStyle], smaller on
 * the tabs), the page's own [pageActions] cross-fade (the shared [actions] stay put), and the [search] row (shown while
 * [isSearchOpen] says so, so a page can open and close it) grows out of the top end, where the search button is, and
 * shrinks back into it, or cross-fades to the new page's field. Like the trip card's content, a field coming in slides
 * down a little while it fades in, and one going away only fades, while the row grows or shrinks with one easing.
 */
@Composable
fun <T> AnimatedTopBar(
    page: T,
    title: @Composable (T) -> String,
    modifier: Modifier = Modifier,
    navigationIcon: (@Composable () -> Unit)? = null,
    pageActions: @Composable RowScope.(T) -> Unit = {},
    actions: @Composable RowScope.() -> Unit = {},
    search: (T) -> (@Composable () -> Unit)? = { null },
    isSearchOpen: (T) -> Boolean = { true },
    titleStyle: TextStyle = MaterialTheme.typography.headlineSmall,
) {
    GlassSurface(
        modifier = modifier
            .windowInsetsPadding(WindowInsets.safeTopAndSides)
            .padding(horizontal = MaterialTheme.spacing.medium, vertical = MaterialTheme.spacing.small)
            .fillMaxWidth(),
        shape = MaterialTheme.shapes.extraLarge,
    ) {
        Column(Modifier.padding(TopBarDefaults.InnerPadding)) {
            Row(
                modifier = Modifier.heightIn(min = TopBarDefaults.RowHeight),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (navigationIcon != null) navigationIcon() else Spacer(Modifier.width(MaterialTheme.spacing.small))
                // Always the full width the row leaves it, so its size never animates.
                // One title with a quick dip (Shahin, 2026-12-20: the roll was too expensive): the old one fades out,
                // the text swaps once, the new one fades in rising a little. Moved only in graphicsLayer, so nothing is
                // measured again while it moves; a change mid-way cancels the last, so fast swipes show only the end.
                var shownTitle by remember { mutableStateOf(page) }
                val dip = remember { Animatable(1f) }
                LaunchedEffect(page) {
                    if (page == shownTitle) return@LaunchedEffect
                    dip.animateTo(0f, tween(TopBarDefaults.TITLE_OUT_MILLIS))
                    shownTitle = page
                    dip.animateTo(1f, tween(TopBarDefaults.TITLE_IN_MILLIS))
                }
                Text(
                    text = title(shownTitle),
                    style = titleStyle,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f).graphicsLayer {
                        alpha = dip.value
                        translationY = (1f - dip.value) * TopBarDefaults.TitleRise.toPx()
                    },
                )
                AnimatedContent(
                    targetState = page,
                    transitionSpec = { fadeIn(TopBarDefaults.Fade) togetherWith fadeOut(TopBarDefaults.Fade) using SizeTransform(clip = false) },
                    contentAlignment = Alignment.CenterEnd,
                ) { shown -> Row(verticalAlignment = Alignment.CenterVertically) { pageActions(shown) } }
                actions()
            }
            // The page whose field shows, or null for no row at all; a field going away keeps drawing while it fades. The
            // row grows out of the top end, where the search button is, and shrinks back into it (Shahin, 2026-11-24).
            AnimatedContent(
                targetState = page.takeIf { search(it) != null && isSearchOpen(it) },
                // At the bar's end, so its growing width opens from the right, not the left.
                modifier = Modifier.align(Alignment.End),
                contentAlignment = Alignment.TopEnd,
                transitionSpec = { SearchIn togetherWith SearchOut using SizeTransform(clip = true) { _, _ -> SearchResize } },
            ) { shown ->
                shown?.let(search)?.let { field -> Box(Modifier.padding(top = MaterialTheme.spacing.small)) { field() } }
            }
        }
    }
}

/**
 * The tabs' filled pill at the right of the top bar: a search button, a thin line and Settings. The search half shows
 * while [onSearch] is set (a tab with search, closed) and folds away to the right when it isn't, leaving Settings
 * round in the pill (Shahin's E1, 2026-11-08).
 */
@Composable
fun SearchSettingsPill(onSearch: (() -> Unit)?, onSettings: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AnimatedVisibility(visible = onSearch != null, enter = SearchButtonIn, exit = SearchButtonOut) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { onSearch?.invoke() }) {
                    Icon(TripinlyIcons.Search, contentDescription = stringResource(Res.string.common_search))
                }
                GlassButtonDivider()
            }
        }
        SettingsAction(onSettings)
    }
}

/** The top bar's Settings button: a gear that opens Settings straight away. */
@Composable
fun SettingsAction(onClick: () -> Unit, modifier: Modifier = Modifier) {
    IconButton(onClick = onClick, modifier = modifier) {
        Icon(TripinlyIcons.Settings, contentDescription = stringResource(Res.string.common_settings))
    }
}

/** The top bar's back button. */
@Composable
fun BackAction(onClick: () -> Unit, modifier: Modifier = Modifier) {
    IconButton(onClick = onClick, modifier = modifier) {
        Icon(TripinlyIcons.Back, contentDescription = stringResource(Res.string.common_back))
    }
}

private object TopBarDefaults {
    val InnerPadding = 8.dp
    val RowHeight = 48.dp
    val Fade = tween<Float>(durationMillis = 220)
    /** The title's dip on a page change: out, then in rising [TitleRise]. */
    const val TITLE_OUT_MILLIS = 100
    const val TITLE_IN_MILLIS = 150
    val TitleRise = 4.dp
}

/**
 * The tab shell's floating button ([TabFab]) rolls its icon and text with these: the new one up from below while the old
 * one rolls out upwards, together, one and a half heights.
 */
private val TitleRoll = tween<IntOffset>(durationMillis = 300, easing = CubicBezierEasing(0.2f, 0f, 0f, 1f))
internal val TitleIn = slideInVertically(TitleRoll) { it * 3 / 2 } + fadeIn(tween(300))
internal val TitleOut = slideOutVertically(TitleRoll) { -it * 3 / 2 } + fadeOut(tween(200))

/** The search row, as the trip card's content: in, it slides down a quarter of its height and fades; out, it only fades. */
private val Emphasized = CubicBezierEasing(0.2f, 0f, 0f, 1f)
private val SearchResize = tween<IntSize>(durationMillis = 300, easing = Emphasized)
private val SearchIn = slideInVertically(tween(300, easing = Emphasized)) { -it / 4 } + fadeIn(tween(220))
private val SearchOut = fadeOut(tween(90))

/**
 * The pill's search half folds into its right edge (towards Settings) and unfolds from it. Tapped, the icon shrinks
 * down out of its bottom, into the search row opening below; when the search closes it comes back up out of the
 * bottom, as if from the search row (Shahin, 2026-11-24). Not clipped, so it can go below the pill.
 */
private val BottomMiddle = TransformOrigin(0.5f, 1f)
private val SearchButtonIn = expandHorizontally(tween(300, easing = Emphasized), expandFrom = Alignment.End, clip = false) +
    scaleIn(tween(300, easing = Emphasized), transformOrigin = BottomMiddle) +
    slideInVertically(tween(300, easing = Emphasized)) { it / 3 } + fadeIn(tween(220))
private val SearchButtonOut = shrinkHorizontally(tween(300, easing = Emphasized), shrinkTowards = Alignment.End, clip = false) +
    scaleOut(tween(300, easing = Emphasized), transformOrigin = BottomMiddle) +
    slideOutVertically(tween(300, easing = Emphasized)) { it / 3 } + fadeOut(tween(150))

@Composable
private fun FloatingTopBarPreviewContent() {
    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Column {
            FloatingTopBar(title = "My Trips", actions = { SearchSettingsPill(onSearch = null, onSettings = {}) }, search = {
                AppTextField(rememberTextFieldState(), "Search trips…", Modifier.fillMaxWidth(), style = AppTextFieldStyle.Search)
            })
            FloatingTopBar(title = "Profile", actions = { SearchSettingsPill(onSearch = {}, onSettings = {}) })
            FloatingTopBar(title = "Search", actions = { SearchSettingsPill(onSearch = null, onSettings = {}) })
            FloatingTopBar(title = "@anna", navigationIcon = { BackAction({}) })
            Spacer(Modifier.height(MaterialTheme.spacing.medium))
        }
    }
}

@Preview
@Composable
private fun FloatingTopBarPreview() {
    TripinglyTheme { FloatingTopBarPreviewContent() }
}

@Preview
@Composable
private fun FloatingTopBarDarkPreview() {
    TripinglyTheme(darkTheme = true) { FloatingTopBarPreviewContent() }
}
