package com.pindover.core.designsystem.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/** Colors Material's scheme has no role for: the glass tint and its edge (the map's own are [MapColors]). */
@Immutable
data class ExtendedColors(
    /** The glass colour, drawn at [com.pindover.core.designsystem.component.GlassDefaults.TintAlpha]. */
    val glass: Color,
    /** The thin edge that sets glass apart from what's behind it (dark in light mode, light in dark mode). */
    val glassEdge: Color,
    /**
     * A stop's pin and the plan line joining a day's stops: the brand green, light on the dark map (Shahin's "Ivy
     * stops" on the graphite map, 2026-11-08).
     */
    val stop: Color,
    /** A stop's number and ring. */
    val onStop: Color,
    /** An icon on [stop] that keeps a green tint: white in light, the one deep green in dark (the drag handle's arrow). */
    val onStopIcon: Color,
    /** A place's pin (and a hot spot's) on the map: slate grey, softer on the dark map. */
    val place: Color,
    /** Public transport without a colour of its own ([MapColors.Transit]), white grey in dark; lines' own colours never change. */
    val transit: Color,
    /** A line's name on [transit], and the middle of its rings on the map. */
    val onTransit: Color,
    /** The fill of a tappable pill on a card (a toggle's track, the Leave at and legs buttons): stands out of the card in both themes. */
    val controlFill: Color,
    /** What is picked: a selected chip, the open stop in the plan, the lit filter circle; [onHighlight] on it. */
    val highlight: Color,
    val onHighlight: Color,
    /** Something switched on that failed and can be tried again: orange, with [onAttention] on it. */
    val attention: Color,
    val onAttention: Color,
    /**
     * An avatar without a photo, its letter in [onAvatar]: a quiet grey in light, a lighter grey in dark so faces stand out
     * on the dark map and glass (Shahin, 2026-11-17).
     */
    val avatar: Color,
    val onAvatar: Color,
    /** [avatar] where it sits on a grey container as light as it (the trip card's members pill): a step darker in light. */
    val avatarOnContainer: Color,
    /**
     * The one invitation a screen pushes (`InviteButton`, Ask to join on someone's trip): [invite] (black in light, white
     * in dark), [onInvite] on it, edged in [inviteEdge] like glass (Shahin, 2026-11-19).
     */
    val invite: Color,
    val onInvite: Color,
    val inviteEdge: Color,
    /** The app's logo in the app (sign-in, the Pro row in Settings): ivy in light, white in dark (Logo board, 2026-12-20). */
    val logo: Color,
    /** The living logo's eyes (`LivingLogo`): white on the ivy pin, black on the white pin. */
    val logoEye: Color,
    /** Whether these are the dark theme's colours: picks the dark file of a picture that can't be tinted (`Illustration`). */
    val isDark: Boolean,
)

internal val LightExtendedColors = ExtendedColors(
    glass = GlassLight,
    // Darker than the old white edge, so solid white glass stands out on light screens (Shahin, 2026-12-19).
    glassEdge = GlassEdgeLight,
    stop = IvyLight,
    onStop = OnIvyLight,
    onStopIcon = OnIvyLight,
    place = SecondaryLight,
    transit = MapColors.Transit,
    onTransit = Color.White,
    controlFill = SurfaceContainerHighLight,
    highlight = HighlightLight,
    onHighlight = OnHighlightLight,
    attention = AttentionLight,
    onAttention = OnAttentionLight,
    avatar = SurfaceContainerHighestLight,
    onAvatar = OnSurfaceVariantLight,
    avatarOnContainer = AvatarOnContainerLight,
    invite = InviteLight,
    onInvite = OnInviteLight,
    inviteEdge = InviteEdgeLight,
    logo = LogoLight,
    logoEye = LogoEyeLight,
    isDark = false,
)
internal val DarkExtendedColors = ExtendedColors(
    glass = GlassDark,
    glassEdge = GlassEdgeDark,
    stop = IvyDark,
    onStop = OnIvyDark,
    onStopIcon = IvyDeepDark,
    place = MapPlaceDark,
    transit = TransitDark,
    onTransit = OnTransitDark,
    controlFill = ControlFillDark,
    highlight = HighlightDark,
    onHighlight = OnHighlightDark,
    attention = AttentionDark,
    onAttention = OnAttentionDark,
    avatar = AvatarDark,
    onAvatar = OnAvatarDark,
    avatarOnContainer = AvatarDark,
    invite = InviteDark,
    onInvite = OnInviteDark,
    inviteEdge = InviteEdgeDark,
    logo = LogoDark,
    logoEye = LogoEyeDark,
    isDark = true,
)

val LocalExtendedColors = staticCompositionLocalOf { LightExtendedColors }

val MaterialTheme.extendedColors: ExtendedColors
    @Composable
    @ReadOnlyComposable
    get() = LocalExtendedColors.current
