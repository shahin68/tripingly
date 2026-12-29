package com.pindover.core.designsystem.theme

import androidx.compose.ui.graphics.Color

// Ivy: one calm dark leaf green as the brand, everything else neutral (redesign, 2026-10-26).

// Light
internal val IvyLight = Color(0xFF2E5E3E)
internal val OnIvyLight = Color(0xFFFFFFFF)
internal val IvyContainerLight = Color(0xFFDCE7DF)
internal val OnIvyContainerLight = Color(0xFF0F2A18)
internal val SecondaryLight = Color(0xFF4E5A52)
internal val SecondaryContainerLight = Color(0xFFE2E7E3)
internal val OnSecondaryContainerLight = Color(0xFF1B231E)
// The window behind every screen: in light the soft grey from before 2026-12-05 (Shahin took the deeper E8EAE7 back,
// 2026-12-06); in dark a step lighter than the cards, so they stand apart.
internal val BackgroundLight = Color(0xFFF1F2F0)
internal val OnBackgroundLight = Color(0xFF15171C)
internal val OnSurfaceVariantLight = Color(0xFF555B66)
internal val SurfaceContainerLowestLight = Color(0xFFFFFFFF)
internal val SurfaceContainerLowLight = Color(0xFFF7F8F6)
internal val SurfaceContainerLight = Color(0xFFEBECEA)
internal val SurfaceContainerHighLight = Color(0xFFDEE0DD)
internal val SurfaceContainerHighestLight = Color(0xFFD8DAD7)
// A letter avatar on the SurfaceContainerHigh pill: a step darker than the Highest grey so it stands out (Shahin, 2026-12-13).
internal val AvatarOnContainerLight = Color(0xFFC9CCC8)
internal val OutlineLight = Color(0xFF8A8F8B)
internal val OutlineVariantLight = Color(0xFFD5D8D5)
internal val ErrorLight = Color(0xFFC22A1E)
internal val ErrorContainerLight = Color(0xFFFCE3E0)
// Attention: something on that didn't work and can be tried again (the Route button's Retry), orange, not alarming red.
internal val AttentionLight = Color(0xFFC8661A)
internal val OnAttentionLight = Color(0xFFFFFFFF)
internal val OnErrorContainerLight = Color(0xFF5C0E08)

// Dark
internal val IvyDark = Color(0xFF86C79A)
internal val OnIvyDark = Color(0xFF062512)
// The one deep green, for icons on the light dark-theme stop green that should still read green (Shahin, 2026-11-16).
internal val IvyDeepDark = Color(0xFF14512B)
internal val IvyContainerDark = Color(0xFF213A2A)
internal val OnIvyContainerDark = Color(0xFFCDEBD6)
internal val SecondaryDark = Color(0xFFB4C0B7)
internal val SecondaryContainerDark = Color(0xFF2A322D)
internal val OnSecondaryContainerDark = Color(0xFFD9E2DB)
internal val BackgroundDark = Color(0xFF121413)
internal val OnBackgroundDark = Color(0xFFEEF0EE)
internal val OnSurfaceVariantDark = Color(0xFFA9AFA9)
internal val SurfaceContainerLowestDark = Color(0xFF0A0B0B)
internal val SurfaceContainerLowDark = Color(0xFF161917)
internal val SurfaceContainerDark = Color(0xFF1B1E1C)
internal val SurfaceContainerHighDark = Color(0xFF232725)
internal val SurfaceContainerHighestDark = Color(0xFF2C302E)
internal val AvatarDark = Color(0xFF6B726D)
internal val OnAvatarDark = Color(0xFFF5F7F5)
internal val OutlineDark = Color(0xFF6F7570)
internal val OutlineVariantDark = Color(0xFF353A37)
internal val ErrorDark = Color(0xFFFFB4AB)
internal val ErrorContainerDark = Color(0xFF5C1A14)
internal val AttentionDark = Color(0xFFF2A65E)
internal val OnAttentionDark = Color(0xFF3A1E00)
internal val OnErrorContainerDark = Color(0xFFFFDAD5)

// What is picked (a selected chip, the open stop in the plan, a lit filter): a lighter ivy that stands out of a chip's
// grey in both themes (Shahin, 2026-11-17: the container green was too hard to see).
internal val HighlightLight = Color(0xFFB9DCC4)
internal val OnHighlightLight = Color(0xFF0F2A18)
internal val HighlightDark = Color(0xFF3E7A53)
internal val OnHighlightDark = Color(0xFFE6F5EA)

// A control's fill on a card in the dark theme (a toggle's track, a pill button): lighter than the card, so it reads as
// something to tap (Shahin, 2026-11-16). The light theme keeps its surfaceVariant.
internal val ControlFillDark = Color(0xFF3A403C)

// A place's pin on the dark map: softer than the secondary grey, so the stops lead.
internal val MapPlaceDark = Color(0xFF8E9A92)

// A public transport line without a colour of its own in the dark theme: white grey, as our slate all but vanished on the
// dark map (Shahin, 2026-12-29).
internal val TransitDark = Color(0xFFD8D8D8)
internal val OnTransitDark = Color(0xFF141414)

// Glass: the floating bars, sheets and cards (their see-through comes from GlassDefaults.TintAlpha).
internal val GlassLight = Color(0x9EFFFFFF)
internal val GlassDark = Color(0x99181A19)
// 10 % ink, menus included (Shahin, 2026-12-19: a touch less grey than the menus' old 12 %).
internal val GlassEdgeLight = Color(0x1A15171C)
internal val GlassEdgeDark = Color(0x14FFFFFF)

/**
 * What the map draws the same in light and dark: the new dot and the routes. Stops, the plan line and places
 * follow the theme ([ExtendedColors.stop], [ExtendedColors.place]).
 */
object MapColors {
    /** The dot on a stop (and its day tab) with something I haven't seen: the accent red, in a white ring on pins. */
    val NewActivity = Color(0xFFE53935)

    /** The one thin ring round every pin on the map (stops, places, photos, clusters, dots): change it here for all. */
    val PinStroke = Color.White

    /**
     * The icon on a custom spot's pin badges, white in both themes (custom spots canvas, boards 2 and 4): the globe of a
     * stop whose spot is on the map, and the flame of a new spot, in the attention orange of a lit flame.
     */
    val SpotBadge = Color(0xFFC8661A)

    /** Our compass needle's north tip, the classic red (its south tip takes the map buttons' icon colour). */
    val CompassNorth = Color(0xFFE53935)
    /** Routes: one sharp jewel colour per way of travelling (emerald, amber, sapphire), plain solid lines. */
    val Walk = Color(0xFF1E9E6A)
    val Bike = Color(0xFFE07B1F)
    val Car = Color(0xFF3355CC)
    /**
     * Public transport: its rides are drawn in their lines' own colours (Shahin, 2026-11-15); this slate is for a line the
     * timetable gives no colour, and the route's ends. The dark theme lightens it ([ExtendedColors.transit]).
     */
    val Transit = Color(0xFF55606E)
}

// The invite button: black in light, white in dark, no gradient (Shahin, 2026-11-19); its hairline edge catches light on
// top as glass does.
internal val InviteLight = Color(0xFF000000)
internal val OnInviteLight = Color(0xFFFFFFFF)
internal val InviteEdgeLight = Color(0x59FFFFFF)
internal val InviteDark = Color(0xFFFFFFFF)
internal val OnInviteDark = Color(0xFF000000)

// The logo in the app (Logo board, Shahin 2026-12-20): ivy in light, white in dark; the living logo's eyes in the other colour.
internal val LogoLight = Color(0xFF1F5A37)
internal val LogoDark = Color(0xFFFFFFFF)
internal val LogoEyeLight = Color(0xFFFFFFFF)
internal val LogoEyeDark = Color(0xFF000000)
internal val InviteEdgeDark = Color(0x33000000)
