package com.falcon.tripingly.feature.social.presentation.star

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.falcon.tripingly.core.designsystem.component.GlassIconButton
import com.falcon.tripingly.core.designsystem.component.LoadStateContent
import com.falcon.tripingly.core.designsystem.component.PrimaryButton
import com.falcon.tripingly.core.designsystem.component.Skeleton
import com.falcon.tripingly.core.designsystem.component.TripinlyIcons
import com.falcon.tripingly.core.designsystem.component.TrustStar
import com.falcon.tripingly.core.designsystem.component.TrustStarDefaults
import com.falcon.tripingly.core.designsystem.component.skeleton
import com.falcon.tripingly.core.designsystem.component.skeletonText
import com.falcon.tripingly.core.designsystem.theme.TripinglyTheme
import com.falcon.tripingly.core.designsystem.theme.spacing
import com.falcon.tripingly.core.model.social.StarPerk
import com.falcon.tripingly.core.model.social.StarPerkIcon
import com.falcon.tripingly.core.model.social.StarScreen
import com.falcon.tripingly.core.model.social.StarState
import com.falcon.tripingly.feature.social.generated.resources.Res
import com.falcon.tripingly.feature.social.generated.resources.social_star_close
import com.falcon.tripingly.feature.social.presentation.star.TrustStarViewModel.Action
import com.falcon.tripingly.feature.social.presentation.star.TrustStarViewModel.State
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

/**
 * The trusted star screen (Shahin 2026-12-13, "A · Big star"): opened by the earned and back notices
 * (`tripinly://me/star`). Every word comes from the server.
 */
@Composable
fun TrustStarRoute(onClose: () -> Unit, viewModel: TrustStarViewModel = koinViewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    TrustStarScreen(state, viewModel::onAction, onClose)
}

/**
 * A big gold star with a few sparkles, a short title and line, what the star gives, and one button. A shown star pops
 * in once when the screen opens (never again, nothing keeps moving); a paused one or one not earned yet is an outline
 * with its perks dimmed, without the celebration.
 */
@Composable
internal fun TrustStarScreen(state: State, onAction: (Action) -> Unit, onClose: () -> Unit) {
    // Its own background, so the screen under it never shows through while it slides in or out (Shahin, 2026-12-14).
    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).windowInsetsPadding(WindowInsets.safeDrawing)) {
        LoadStateContent(
            isLoading = state.isLoading,
            errorMessage = state.error?.asString(),
            onRetry = { onAction(Action.Retry) },
            loading = { Skeleton { StarContent(PlaceholderScreen, celebrate = false, onClose = {}) } },
        ) {
            state.screen?.let { StarContent(it, celebrate = it.state != StarState.None, onClose = onClose) }
        }
        GlassIconButton(onClick = onClose, blur = false, modifier = Modifier.padding(MaterialTheme.spacing.medium)) {
            Icon(TripinlyIcons.Close, contentDescription = stringResource(Res.string.social_star_close))
        }
    }
}

@Composable
private fun StarContent(screen: StarScreen, celebrate: Boolean, onClose: () -> Unit) {
    // Played once per screen, not again after a rotation.
    var played by rememberSaveable { mutableStateOf(!celebrate) }
    // Whether this composition opens with the celebration: false again after a rotation, for the star too.
    val celebrating = remember { !played }
    val opening = remember { Animatable(if (played) 1f else 0f) }
    LaunchedEffect(Unit) {
        if (played) return@LaunchedEffect
        played = true
        opening.animateTo(1f, tween(OPENING_MILLIS))
    }
    // Each part's share of the opening: the star first, then the words one after another.
    // Every part has finished by the end, however many perks the server sends.
    val step = { start: Float -> ((opening.value - minOf(start, 1f - RISE_SHARE)) / RISE_SHARE).coerceIn(0f, 1f) }
    val isLit = screen.state == StarState.Shown

    Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = MaterialTheme.spacing.large)
                .padding(top = TopClearance),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Column(Modifier.widthIn(max = ContentMaxWidth), horizontalAlignment = Alignment.CenterHorizontally) {
                BigStar(state = screen.state, opening = { opening.value }, celebrate = celebrating)
                Text(
                    text = screen.title,
                    style = MaterialTheme.typography.headlineMedium,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(top = MaterialTheme.spacing.large).rise(step(0.3f)).semantics { heading() }.skeletonText(),
                )
                Text(
                    text = screen.body,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(top = MaterialTheme.spacing.small).rise(step(0.38f)).skeletonText(),
                )
                Column(
                    modifier = Modifier.fillMaxWidth().padding(top = MaterialTheme.spacing.extraLarge).alpha(if (isLit) 1f else DIMMED),
                    verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.medium),
                ) {
                    screen.perks.forEachIndexed { index, perk -> PerkRow(perk, Modifier.rise(step(0.5f + index * 0.08f))) }
                }
            }
        }
        Column(
            modifier = Modifier
                .widthIn(max = ContentMaxWidth)
                .fillMaxWidth()
                .padding(MaterialTheme.spacing.large)
                .rise(step(0.75f)),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.medium),
        ) {
            if (screen.footer.isNotBlank()) {
                Text(
                    text = screen.footer,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.skeletonText(),
                )
            }
            PrimaryButton(text = screen.button, onClick = onClose, modifier = Modifier.fillMaxWidth().skeleton(CircleShape))
        }
    }
}

/**
 * The star pops in turning (a soft spring) while four sparkles grow around it: gold when lit, grey when paused (Shahin
 * 2026-12-18: the same star and animation, only grey). No star yet: its outline, still.
 */
@Composable
private fun BigStar(state: StarState, opening: () -> Float, celebrate: Boolean) {
    val scale = remember { Animatable(if (celebrate) 0f else 1f) }
    LaunchedEffect(Unit) {
        if (scale.value < 1f) scale.animateTo(1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow))
    }
    val color = when (state) {
        StarState.Paused -> SolidColor(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = PAUSED_ALPHA))
        else -> TrustStarDefaults.Gold
    }
    Box(Modifier.size(StarBoxSize).skeleton(CircleShape), contentAlignment = Alignment.Center) {
        if (state != StarState.None) {
            Sparkles.forEach { sparkle ->
                Sparkle(
                    color,
                    Modifier.offset(sparkle.x, sparkle.y).size(sparkle.size).graphicsLayer {
                        val grown = ((opening() - sparkle.start) / RISE_SHARE).coerceIn(0f, 1f)
                        scaleX = grown
                        scaleY = grown
                        alpha = grown
                    },
                )
            }
        }
        TrustStar(
            color = color,
            outlined = state == StarState.None,
            modifier = Modifier.size(StarSize).graphicsLayer {
                scaleX = scale.value
                scaleY = scale.value
                rotationZ = (1f - scale.value) * START_TURN
            },
        )
    }
}

/** A four-pointed sparkle in the star's [color]. */
@Composable
private fun Sparkle(color: Brush, modifier: Modifier) {
    Canvas(modifier) {
        val c = center
        val r = size.minDimension / 2f
        val waist = r * SPARKLE_WAIST
        val path = Path().apply {
            for (i in 0 until 8) {
                val angle = i * PI / 4 - PI / 2
                val radius = if (i % 2 == 0) r else waist
                val point = Offset(c.x + (cos(angle) * radius).toFloat(), c.y + (sin(angle) * radius).toFloat())
                if (i == 0) moveTo(point.x, point.y) else lineTo(point.x, point.y)
            }
            close()
        }
        drawPath(path, color)
    }
}

/** One thing the star gives: its icon in a soft circle, and the server's words. */
@Composable
private fun PerkRow(perk: StarPerk, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth().heightIn(min = PerkIconSize), verticalAlignment = Alignment.CenterVertically) {
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            modifier = Modifier.size(PerkIconSize).skeleton(CircleShape),
        ) {
            Box(contentAlignment = Alignment.Center) { Icon(perk.icon.vector(), contentDescription = null, modifier = Modifier.size(PerkGlyphSize)) }
        }
        Text(
            text = perk.text,
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.padding(start = MaterialTheme.spacing.medium).weight(1f, fill = false).skeletonText(),
        )
    }
}

private fun StarPerkIcon.vector(): Painter = when (this) {
    StarPerkIcon.Star -> TripinlyIcons.Star
    StarPerkIcon.Vote -> TripinlyIcons.Vote
    StarPerkIcon.Photo -> TripinlyIcons.AddAPhoto
    StarPerkIcon.Spot -> TripinlyIcons.Place
    StarPerkIcon.Trip -> TripinlyIcons.Map
    StarPerkIcon.Comment -> TripinlyIcons.Comment
    StarPerkIcon.Flame -> TripinlyIcons.Flame
    StarPerkIcon.Check -> TripinlyIcons.Check
}

/** Rises a little and fades in as [progress] goes from 0 to 1. */
private fun Modifier.rise(progress: Float) = graphicsLayer {
    alpha = progress
    translationY = (1f - progress) * RISE_DP * density
}

/** Where a sparkle sits from the star's centre, how big it is and when in the opening it grows. */
private class SparkleSpot(val x: Dp, val y: Dp, val size: Dp, val start: Float)

private val Sparkles = listOf(
    SparkleSpot((-58).dp, (-46).dp, 22.dp, 0.18f),
    SparkleSpot(60.dp, (-56).dp, 16.dp, 0.24f),
    SparkleSpot(64.dp, 44.dp, 24.dp, 0.3f),
    SparkleSpot((-60).dp, 50.dp, 14.dp, 0.36f),
)

/** The look of the screen while it loads: grey blocks where the words will be. */
private val PlaceholderScreen = StarScreen(
    state = StarState.Shown,
    title = "You're a star!",
    body = "People trust your spots and photos.",
    perks = List(3) { StarPerk(StarPerkIcon.Check, "Everyone sees your star") },
    footer = "Keep sharing real places to keep it.",
    button = "Yay!",
)

private const val OPENING_MILLIS = 1100
private const val RISE_SHARE = 0.3f
private const val RISE_DP = 14f
private const val START_TURN = -40f
private const val DIMMED = 0.45f
/** The paused star's grey: the muted text colour, half see-through. */
private const val PAUSED_ALPHA = 0.5f
private const val SPARKLE_WAIST = 0.22f
private val StarBoxSize = 160.dp
private val StarSize = 132.dp
private val PerkIconSize = 40.dp
private val PerkGlyphSize = 22.dp
/** Room for the ✕ above the star. */
private val TopClearance = 72.dp
private val ContentMaxWidth = 480.dp

private val PreviewShown = StarScreen(
    state = StarState.Shown,
    title = "You're a star!",
    body = "People trust your spots and photos.",
    perks = listOf(
        StarPerk(StarPerkIcon.Star, "Everyone sees your star"),
        StarPerk(StarPerkIcon.Vote, "Your vote on new spots counts more"),
        StarPerk(StarPerkIcon.Photo, "Add photos to chain places"),
    ),
    footer = "Keep sharing real places to keep it.",
    button = "Yay!",
)

@Composable
private fun TrustStarPreviewContent(darkTheme: Boolean, screen: StarScreen = PreviewShown) {
    TripinglyTheme(darkTheme = darkTheme) {
        Surface { TrustStarScreen(State(isLoading = false, screen = screen), onAction = {}, onClose = {}) }
    }
}

@Preview
@Composable
private fun TrustStarPreview() = TrustStarPreviewContent(darkTheme = false)

@Preview
@Composable
private fun TrustStarDarkPreview() = TrustStarPreviewContent(darkTheme = true)

@Preview
@Composable
private fun TrustStarPausedPreview() = TrustStarPreviewContent(
    darkTheme = false,
    screen = PreviewShown.copy(state = StarState.Paused, title = "Your star is paused", body = "It comes back with time.", button = "Got it"),
)

@Preview(widthDp = 800, heightDp = 360)
@Composable
private fun TrustStarLandscapePreview() = TrustStarPreviewContent(darkTheme = false)
