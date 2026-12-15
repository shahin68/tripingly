package com.falcon.tripingly.core.model.social

/**
 * The trusted star screen (`GET /me/star`, Shahin 2026-12-13): every word comes from the server, so what it lists
 * changes without an app update.
 */
data class StarScreen(
    val state: StarState,
    val title: String,
    val body: String,
    val perks: List<StarPerk>,
    val footer: String,
    val button: String,
)

/** Where my star is: [Shown] celebrates once; [Paused] and [None] draw an outlined star and dimmed perks. */
enum class StarState { Shown, Paused, None }

/** One thing the star gives. */
data class StarPerk(val icon: StarPerkIcon, val text: String)

/** The icons the server names; one this app doesn't know yet is drawn as [Check]. */
enum class StarPerkIcon { Star, Vote, Photo, Spot, Trip, Comment, Flame, Check }
