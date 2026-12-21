package com.pindover.feature.map.presentation.component

/*
 * The map's look: "Deep graphite" (G2 on the map styles canvas, Shahin 2026-11-08), Google's monochrome made ours,
 * lives in Google Cloud Console (project pindover-ceb37) as two styles, "Pindover light" and "Pindover dark", tied to
 * one Map ID per platform; the phone's theme picks light or dark. Light: pale graphite land, white roads with graphite
 * edges, grey highways, very light blue-grey water. Dark: deep graphite land, roads like pencil strokes, black water.
 * Google's own points of interest are hidden: places on our map come from our server only. Buildings show only from
 * zoom 17 in, as flat footprints with soft outlines, the style itself fading them in (Shahin, 2026-12-08: further out
 * their outlines turned whole blocks dark grey, and swapping styles in the app flashed). The styles' JSON is kept in
 * docs/map-style/ (Cloud Console's format: keyzooms are "z00" to "z22"; Map Settings > Buildings: footprints, set by
 * hand).
 */

/** The Android Map ID (Google Cloud Console, type Android). Not a secret. */
internal const val ANDROID_MAP_ID = "cf655862c2db19b2a71ba583"

/** The iOS Map ID (Google Cloud Console, type iOS). Not a secret. */
internal const val IOS_MAP_ID = "cf655862c2db19b299a45df3"
