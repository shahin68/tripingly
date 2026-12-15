package com.falcon.tripingly.feature.paywall.presentation

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.Crossfade
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.falcon.tripingly.core.designsystem.component.AppBottomSheet
import com.falcon.tripingly.core.designsystem.component.BackAction
import com.falcon.tripingly.core.designsystem.component.ErrorScreen
import com.falcon.tripingly.core.designsystem.component.FloatingTopBar
import com.falcon.tripingly.core.designsystem.component.Gliding
import com.falcon.tripingly.core.designsystem.component.LocalScreenArrived
import com.falcon.tripingly.core.designsystem.component.PrimaryButton
import com.falcon.tripingly.core.designsystem.component.RowFade
import com.falcon.tripingly.core.designsystem.component.RowGlide
import com.falcon.tripingly.core.designsystem.component.SecondaryButton
import com.falcon.tripingly.core.designsystem.component.SheetHeader
import com.falcon.tripingly.core.designsystem.component.ShowMessage
import com.falcon.tripingly.core.designsystem.component.Skeleton
import com.falcon.tripingly.core.designsystem.component.TripinlyIcons
import com.falcon.tripingly.core.designsystem.component.glassSource
import com.falcon.tripingly.core.designsystem.component.safeSides
import com.falcon.tripingly.core.designsystem.component.skeleton
import com.falcon.tripingly.core.designsystem.component.skeletonText
import com.falcon.tripingly.core.designsystem.component.verticalFadingEdge
import com.falcon.tripingly.core.designsystem.theme.TripinglyTheme
import com.falcon.tripingly.core.designsystem.theme.extendedColors
import com.falcon.tripingly.core.designsystem.theme.spacing
import com.falcon.tripingly.core.model.account.LegalDocumentType
import com.falcon.tripingly.core.model.account.ProOffer
import com.falcon.tripingly.core.model.account.ProPeriod
import com.falcon.tripingly.core.model.account.ProPerk
import com.falcon.tripingly.core.model.account.ProPerkLink
import com.falcon.tripingly.core.model.account.ProScreen
import com.falcon.tripingly.core.ui.UiText
import com.falcon.tripingly.feature.paywall.generated.resources.Res
import com.falcon.tripingly.feature.paywall.generated.resources.paywall_offers_failed
import com.falcon.tripingly.feature.paywall.generated.resources.paywall_retry
import com.falcon.tripingly.feature.paywall.generated.resources.paywall_title
import com.falcon.tripingly.feature.paywall.generated.resources.paywall_unavailable
import com.falcon.tripingly.feature.paywall.presentation.PaywallViewModel.Action
import com.falcon.tripingly.feature.paywall.presentation.PaywallViewModel.State
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun PaywallRoute(
    onBack: () -> Unit,
    viewModel: PaywallViewModel = koinViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    // The plans load only once the screen has slid in, so nothing lays out again mid-slide (Shahin, 2026-11-21).
    val arrived = LocalScreenArrived.current
    LaunchedEffect(arrived) { if (arrived) viewModel.onAction(Action.OnArrived) }
    PaywallScreen(state = state, onAction = viewModel::onAction, onBack = onBack)
}

/**
 * Tripinly Pro (Shahin, 2026-12-14, the canvas' final board): what it adds as a list that scrolls, and a bottom panel
 * that never scrolls with the plans, the button, what the picked plan charges and Restore · Terms · Privacy. In
 * landscape the list is on the left and the panel on the right. Every word comes from the server, every price from
 * the store.
 */
@Composable
internal fun PaywallScreen(state: State, onAction: (Action) -> Unit, onBack: () -> Unit) {
    val hasFailed = state.screen == null && state.hasOffersFailed
    Scaffold(
        topBar = {
            // In landscape the bar stays over the list and the panel runs the full height beside it.
            val window = LocalWindowInfo.current.containerSize
            val safeEnd = WindowInsets.safeSides.asPaddingValues().calculateEndPadding(LocalLayoutDirection.current)
            FloatingTopBar(
                title = state.screen?.title ?: stringResource(Res.string.paywall_title),
                navigationIcon = { BackAction(onBack) },
                modifier = if (window.width > window.height && !hasFailed) Modifier.padding(end = (PanelWidth - safeEnd).coerceAtLeast(0.dp)) else Modifier,
            )
        },
    ) { padding ->
        ShowMessage(
            message = state.message?.asString(),
            onShown = { onAction(Action.OnDismissMessage) },
            isError = state.message !is UiText.Note,
        )
        val screen = state.screen
        if (hasFailed) {
            ErrorScreen(
                onRetry = { onAction(Action.OnRetryOffers) },
                modifier = Modifier.glassSource(),
                message = stringResource(Res.string.paywall_offers_failed),
                retryLabel = stringResource(Res.string.paywall_retry),
                contentPadding = padding,
            )
        } else {
            PaywallContent(state, screen, onAction, padding)
        }
    }
    AppBottomSheet(value = state.perkLink, onDismiss = { onAction(Action.OnClosePerkLink) }, followsKeyboard = false) { link, close ->
        PerkLinkSheet(link, onClose = close)
    }
}

@Composable
private fun PaywallContent(state: State, screen: ProScreen?, onAction: (Action) -> Unit, padding: PaddingValues) {
    val onOpenLink = { link: ProPerkLink -> onAction(Action.OnOpenPerkLink(link)) }
    // What the floating top bar blurs: the whole screen.
    BoxWithConstraints(Modifier.fillMaxSize().glassSource()) {
        val layoutDirection = LocalLayoutDirection.current
        val sides = WindowInsets.safeSides.asPaddingValues()
        val start = sides.calculateStartPadding(layoutDirection) + MaterialTheme.spacing.medium
        val end = sides.calculateEndPadding(layoutDirection) + MaterialTheme.spacing.medium
        // The perks sit further in than the panel's plans (Shahin, 2026-12-14: "too close to the edge").
        val perksStart = sides.calculateStartPadding(layoutDirection) + MaterialTheme.spacing.large
        val perksEnd = sides.calculateEndPadding(layoutDirection) + MaterialTheme.spacing.large
        val bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
        val top = padding.calculateTopPadding()
        val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
        if (maxWidth > maxHeight) {
            Row(Modifier.fillMaxSize()) {
                Perks(
                    screen = screen,
                    onOpenLink = onOpenLink,
                    contentPadding = PaddingValues(start = perksStart, end = MaterialTheme.spacing.large, top = top + MaterialTheme.spacing.small, bottom = bottom + MaterialTheme.spacing.medium),
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                )
                Panel(
                    state = state,
                    onAction = onAction,
                    shape = RoundedCornerShape(topStart = PanelCorner, bottomStart = PanelCorner),
                    // Beside the bar, from the top to the home bar: it scrolls only where a short screen can't hold it.
                    contentPadding = PaddingValues(start = MaterialTheme.spacing.medium, end = end, top = statusTop + MaterialTheme.spacing.medium, bottom = bottom + MaterialTheme.spacing.medium),
                    modifier = Modifier.width(PanelWidth).fillMaxHeight(),
                    isFullHeight = true,
                )
            }
        } else {
            Column(Modifier.fillMaxSize()) {
                Perks(
                    screen = screen,
                    onOpenLink = onOpenLink,
                    contentPadding = PaddingValues(start = perksStart, end = perksEnd, top = top + MaterialTheme.spacing.small, bottom = MaterialTheme.spacing.medium),
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                )
                Panel(
                    state = state,
                    onAction = onAction,
                    shape = RoundedCornerShape(topStart = PanelCorner, topEnd = PanelCorner),
                    contentPadding = PaddingValues(start = start, end = end, top = MaterialTheme.spacing.medium, bottom = bottom + MaterialTheme.spacing.medium),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

/** What Pro adds, from the server, each with the same soft round icon. Shimmering rows until the words arrive. */
@Composable
private fun Perks(screen: ProScreen?, onOpenLink: (ProPerkLink) -> Unit, contentPadding: PaddingValues, modifier: Modifier = Modifier) {
    Box(modifier.verticalScroll(rememberScrollState()), contentAlignment = Alignment.TopCenter) {
        // The shimmering rows fade into the perks when the words arrive (Shahin, 2026-12-14: "it suddenly disappears").
        Crossfade(
            targetState = screen == null,
            modifier = Modifier.widthIn(max = ContentMaxWidth).fillMaxWidth().padding(contentPadding),
            animationSpec = RowFade,
            label = "perks",
        ) { loading ->
            Column(verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small + MaterialTheme.spacing.extraSmall)) {
                if (loading || screen == null) {
                    Skeleton { Column(verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small + MaterialTheme.spacing.extraSmall)) {
                        // Only shimmering bars show: the words are a stand-in for their length.
                        repeat(SKELETON_PERKS) { Perk(ProPerk("Walking, cycling and driving routes"), onOpenLink = {}) }
                    } }
                } else {
                    screen.perks.forEach { Perk(it, onOpenLink) }
                }
            }
        }
    }
}

/** A perk; one with more to say (public transport: where it works) has a small arrow at its end that opens [PerkLinkSheet]. */
@Composable
private fun Perk(perk: ProPerk, onOpenLink: (ProPerkLink) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.medium)) {
        PerkIcon()
        Text(perk.text, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f).skeletonText())
        perk.link?.let { link ->
            // As tall as the perk's circle, so this row stays as high as the others.
            Box(
                Modifier.size(PerkCircle).clip(CircleShape).clickable(onClickLabel = link.label, role = Role.Button) { onOpenLink(link) },
                contentAlignment = Alignment.Center,
            ) {
                Icon(TripinlyIcons.ChevronRight, contentDescription = link.label, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(PerkIconSize + 2.dp))
            }
        }
    }
}

/** Where a perk works (Shahin, 2026-12-15): one card per area with its name and what runs there, then the closing line. */
@Composable
private fun PerkLinkSheet(link: ProPerkLink, onClose: () -> Unit, modifier: Modifier = Modifier) {
    Column(modifier.padding(bottom = MaterialTheme.spacing.large)) {
        SheetHeader(title = link.title, onClose = onClose)
        val listState = rememberLazyListState()
        LazyColumn(
            state = listState,
            modifier = Modifier.verticalFadingEdge(listState),
            contentPadding = PaddingValues(horizontal = MaterialTheme.spacing.large, vertical = MaterialTheme.spacing.small),
            verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small),
        ) {
            items(link.areas, key = { it.name }) { area ->
                Column(
                    Modifier
                        .animateItem()
                        .fillMaxWidth()
                        .clip(MaterialTheme.shapes.large)
                        .background(MaterialTheme.extendedColors.controlFill)
                        .padding(MaterialTheme.spacing.medium),
                    verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.extraSmall),
                ) {
                    Text(area.name, style = MaterialTheme.typography.titleSmall)
                    Text(area.text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            item(key = "footer") {
                Text(
                    link.footer,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.animateItem().padding(top = MaterialTheme.spacing.small),
                )
            }
        }
    }
}

/**
 * One icon for every perk (the server sends only words; Shahin, 2026-12-14): a sparkle in a soft glassy circle, a faint
 * tint of the brand colour with a thin ring of it, the same in light and dark.
 */
@Composable
private fun PerkIcon() {
    val primary = MaterialTheme.colorScheme.primary
    Box(
        modifier = Modifier
            .size(PerkCircle)
            .skeleton(CircleShape)
            .clip(CircleShape)
            .background(primary.copy(alpha = PERK_FILL_ALPHA))
            .border(1.dp, primary.copy(alpha = PERK_RING_ALPHA), CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Icon(TripinlyIcons.Sparkle, contentDescription = null, tint = primary, modifier = Modifier.size(PerkIconSize))
    }
}

/** The bottom panel: never scrolls in portrait. Plans and buying, or that Pro is on, or that this build can't buy. */
@Composable
private fun Panel(
    state: State,
    onAction: (Action) -> Unit,
    shape: RoundedCornerShape,
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
    isFullHeight: Boolean = false,
) {
    Surface(shape = shape, color = MaterialTheme.colorScheme.surfaceContainerLow, shadowElevation = PanelShadow, modifier = modifier) {
        BoxWithConstraints { val panelHeight = maxHeight; Box(Modifier.verticalScroll(rememberScrollState()), contentAlignment = Alignment.TopCenter) {
            val phase = state.panelPhase()
            // One state to the next (loading, the plans, Pro bought…) cross-fades, the new one growing in a little from
            // the middle while the panel's height glides to it (Shahin, 2026-12-14: "it snaps").
            AnimatedContent(
                targetState = phase,
                transitionSpec = {
                    (fadeIn(RowFade) + scaleIn(RowFade, initialScale = BLOOM_FROM)) togetherWith fadeOut(RowFade) using
                        SizeTransform(clip = false) { _, _ -> RowGlide }
                },
                contentAlignment = Alignment.TopCenter,
                modifier = Modifier.widthIn(max = ContentMaxWidth).fillMaxWidth().padding(contentPadding),
                label = "paywall panel",
            ) { phase ->
                Column(verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small + MaterialTheme.spacing.extraSmall)) {
                    val screen = state.screen
                    when {
                        phase == PanelPhase.LOADING || screen == null -> PlansSkeleton()
                        phase == PanelPhase.ACTIVE -> Active(
                            state = state,
                            screen = screen,
                            // The panel's height inside its paddings, when it's as tall as the screen (landscape).
                            fillHeight = if (isFullHeight) {
                                panelHeight - contentPadding.calculateTopPadding() - contentPadding.calculateBottomPadding()
                            } else {
                                null
                            },
                        )
                        phase == PanelPhase.UNAVAILABLE -> Hint(stringResource(Res.string.paywall_unavailable))
                        phase == PanelPhase.OFFERS -> Offers(state, screen, onAction)
                        // Failed, or the store sold nothing: retry, and Restore stays (the stores ask for it on the paywall).
                        else -> {
                            Hint(stringResource(Res.string.paywall_offers_failed))
                            SecondaryButton(text = stringResource(Res.string.paywall_retry), onClick = { onAction(Action.OnRetryOffers) }, modifier = Modifier.fillMaxWidth())
                            Links(state, screen, onRestore = { onAction(Action.OnRestore) })
                        }
                    }
                }
            }
        } }
    }
}

/** What the panel shows: each change of it cross-fades in the panel. */
private enum class PanelPhase { LOADING, ACTIVE, UNAVAILABLE, OFFERS, FAILED }

private fun State.panelPhase() = when {
    screen == null -> PanelPhase.LOADING
    hasPro -> PanelPhase.ACTIVE
    !isAvailable -> PanelPhase.UNAVAILABLE
    offers.isNotEmpty() -> PanelPhase.OFFERS
    isLoadingOffers -> PanelPhase.LOADING
    else -> PanelPhase.FAILED
}

@Composable
private fun Active(state: State, screen: ProScreen, fillHeight: Dp?) {
    val uriHandler = LocalUriHandler.current
    // Bigger and bolder than the rest of the panel: it's the news (Shahin, 2026-12-14).
    val title = @Composable {
        Text(screen.activeTitle, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
    }
    val details = @Composable {
        Hint(screen.activeBody)
        state.managementUrl?.let { url ->
            SecondaryButton(text = screen.manage, onClick = { runCatching { uriHandler.openUri(url) } }, modifier = Modifier.fillMaxWidth())
        }
        Links(state, screen, onRestore = null)
    }
    if (fillHeight == null) {
        title()
        details()
    } else {
        // Landscape, where the panel is the screen's height: the title in the middle of the room above the note, the
        // links and Manage, which sit at its foot (Shahin, 2026-12-14); never over them on a short screen. Portrait stays.
        Column(
            modifier = Modifier.fillMaxWidth().heightIn(min = fillHeight),
            verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small + MaterialTheme.spacing.extraSmall),
        ) {
            Spacer(Modifier.weight(1f))
            title()
            Spacer(Modifier.weight(1f))
            details()
        }
    }
}

@Composable
private fun Offers(state: State, screen: ProScreen, onAction: (Action) -> Unit) {
    Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small)) {
        state.offers.forEach { offer ->
            OfferRow(
                offer = offer,
                screen = screen,
                selected = offer.id == state.selectedOfferId,
                enabled = !state.isBusy,
                onSelect = { onAction(Action.OnSelectOffer(offer.id)) },
            )
        }
    }
    PrimaryButton(
        text = screen.button,
        onClick = { onAction(Action.OnBuy) },
        enabled = state.selectedOfferId != null && !state.isBusy,
        isLoading = state.isBuying,
        modifier = Modifier.fillMaxWidth(),
    )
    // When and how often the picked plan charges, and how to cancel (the stores ask for it next to the button). Another
    // plan's line cross-fades in while its height glides, so the panel never jumps (Shahin, 2026-12-14).
    val billing = state.offers.firstOrNull { it.id == state.selectedOfferId }?.let { offer -> screen.plans[offer.period]?.billingFor(offer) }
    Gliding(billing) { line ->
        AnimatedContent(
            targetState = line,
            transitionSpec = { fadeIn(RowFade) togetherWith fadeOut(RowFade) using SizeTransform(clip = false) { _, _ -> RowGlide } },
            label = "billing line",
        ) { Hint(it) }
    }
    Links(state, screen, onRestore = { onAction(Action.OnRestore) })
}

/** The plans' rows while the words or the prices load: shimmering bars where the texts go. */
@Composable
private fun PlansSkeleton() {
    Skeleton { Column(verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small + MaterialTheme.spacing.extraSmall)) {
        Column(verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small)) {
            ProPeriod.entries.forEach { OfferRow(ProOffer(id = it.name, period = it, price = "€99,99"), screen = null, selected = false, enabled = false, onSelect = {}) }
        }
        Box(Modifier.fillMaxWidth().height(PrimaryButtonHeight).skeleton(CircleShape))
    } }
}

/**
 * One plan on one line: its name, a dot and a smaller note ("€6,67 a month"), then the store's price. The whole row
 * selects, so the target is large and screen readers read it as one radio button.
 */
@Composable
private fun OfferRow(offer: ProOffer, screen: ProScreen?, selected: Boolean, enabled: Boolean, onSelect: () -> Unit) {
    val texts = screen?.plans?.get(offer.period)
    val primary = MaterialTheme.colorScheme.primary
    val shape = MaterialTheme.shapes.large
    // The pick moves from row to row as a colour glide, not a switch.
    val fill by animateColorAsState(
        if (selected) primary.copy(alpha = PICKED_FILL_ALPHA) else MaterialTheme.colorScheme.onSurface.copy(alpha = ROW_FILL_ALPHA),
        RowColorFade,
    )
    val ring by animateColorAsState(
        if (selected) primary.copy(alpha = PICKED_RING_ALPHA) else MaterialTheme.colorScheme.outlineVariant.copy(alpha = ROW_RING_ALPHA),
        RowColorFade,
    )
    val ringWidth by animateDpAsState(if (selected) 1.5.dp else 1.dp, tween(RowColorFade.durationMillis))
    Surface(
        shape = shape,
        color = fill,
        border = BorderStroke(ringWidth, ring),
        modifier = Modifier.fillMaxWidth().clip(shape).selectable(selected = selected, enabled = enabled, role = Role.RadioButton, onClick = onSelect),
    ) {
        Row(
            modifier = Modifier.height(OfferHeight).padding(horizontal = OfferSidePadding),
            horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small + MaterialTheme.spacing.extraSmall),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            RadioButton(selected = selected, onClick = null, enabled = enabled, modifier = Modifier.skeleton(CircleShape))
            val note = texts?.noteFor(offer)
            val noteStyle = MaterialTheme.typography.bodySmall
            val noteColor = MaterialTheme.colorScheme.onSurfaceVariant
            Text(
                text = buildAnnotatedString {
                    append(texts?.name ?: offer.period.name)
                    if (note != null) {
                        withStyle(SpanStyle(fontSize = noteStyle.fontSize, fontWeight = FontWeight.Normal, color = noteColor)) { append("  ·  $note") }
                    }
                },
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f).skeletonText(),
            )
            Text(offer.price, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.skeletonText())
        }
    }
}

/** Restore purchases · Terms · Privacy in one row; [onRestore] null leaves Restore out (Pro is on). */
@Composable
private fun Links(state: State, screen: ProScreen, onRestore: (() -> Unit)?) {
    val uriHandler = LocalUriHandler.current
    val documents = state.legalDocuments.filter { it.type == LegalDocumentType.TERMS || it.type == LegalDocumentType.PRIVACY }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
        // Apple and Google both want earlier purchases restorable from the paywall.
        onRestore?.let { restore ->
            TextButton(onClick = restore, enabled = !state.isBusy) {
                if (state.isRestoring) {
                    CircularProgressIndicator(Modifier.size(RestoreSpinner), strokeWidth = 2.dp)
                } else {
                    Text(screen.restore, style = MaterialTheme.typography.labelLarge)
                }
            }
        }
        documents.forEachIndexed { index, document ->
            if (onRestore != null || index > 0) LinkDot()
            TextButton(onClick = { runCatching { uriHandler.openUri(document.url) } }) {
                Text(if (document.type == LegalDocumentType.TERMS) screen.terms else screen.privacy, style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

@Composable
private fun LinkDot() {
    Text("·", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun Hint(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth(),
    )
}

private const val SKELETON_PERKS = 6
private const val PERK_FILL_ALPHA = 0.12f
private const val PERK_RING_ALPHA = 0.28f
private const val PICKED_FILL_ALPHA = 0.14f
private const val PICKED_RING_ALPHA = 0.7f
private const val ROW_FILL_ALPHA = 0.04f
private const val ROW_RING_ALPHA = 0.6f
private val ContentMaxWidth = 600.dp
private val PanelWidth = 360.dp
/** A state's words grow in from 96 %: a soft bloom, not a pop. */
private const val BLOOM_FROM = 0.96f
private val RowColorFade = tween<Color>(durationMillis = 300, easing = CubicBezierEasing(0.2f, 0f, 0f, 1f))
private val PanelCorner = 28.dp
private val PanelShadow = 6.dp
private val PerkCircle = 36.dp
private val PerkIconSize = 18.dp
private val OfferHeight = 58.dp
private val OfferSidePadding = 18.dp
private val PrimaryButtonHeight = 56.dp
private val RestoreSpinner = 18.dp

@Preview
@Composable
private fun PaywallScreenPreview(@PreviewParameter(PaywallPreviewStates::class) state: State) {
    TripinglyTheme { PaywallScreen(state = state, onAction = {}, onBack = {}) }
}

@Preview
@Composable
private fun PaywallScreenDarkPreview() {
    TripinglyTheme(darkTheme = true) { PaywallScreen(state = PaywallPreviewStates().values.first(), onAction = {}, onBack = {}) }
}

@Preview(widthDp = 800, heightDp = 360)
@Composable
private fun PaywallScreenLandscapePreview() {
    TripinglyTheme(darkTheme = true) { PaywallScreen(state = PaywallPreviewStates().values.first(), onAction = {}, onBack = {}) }
}

/** The picked offer, another one, and one while a purchase is under way. */
@Preview
@Composable
private fun OfferRowPreview() {
    TripinglyTheme {
        Column(Modifier.background(MaterialTheme.colorScheme.surface).padding(MaterialTheme.spacing.medium), verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small)) {
            OfferRow(previewOffers[0], previewScreen, selected = true, enabled = true, onSelect = {})
            OfferRow(previewOffers[1], previewScreen, selected = false, enabled = true, onSelect = {})
            OfferRow(previewOffers[2], previewScreen, selected = false, enabled = false, onSelect = {})
        }
    }
}

@Preview
@Composable
private fun PerkPreview() {
    TripinglyTheme(darkTheme = true) {
        Column(Modifier.background(MaterialTheme.colorScheme.background).padding(MaterialTheme.spacing.medium)) {
            previewScreen.perks.forEach { Perk(it, onOpenLink = {}) }
            Spacer(Modifier.height(MaterialTheme.spacing.medium))
        }
    }
}
