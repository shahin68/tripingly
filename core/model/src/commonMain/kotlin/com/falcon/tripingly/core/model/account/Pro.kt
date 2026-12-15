package com.falcon.tripingly.core.model.account

/** One way to buy Tripinly Pro, as the store sells it. */
data class ProOffer(
    /** RevenueCat's package id, handed back to buy it. */
    val id: String,
    val period: ProPeriod,
    /** The store's price in the person's currency, formatted ("€4.99"). */
    val price: String,
    /** The store's price per month for a yearly plan, formatted ("€6.67"); null where the store gives none. */
    val pricePerMonth: String? = null,
)

/** In the paywall's order: yearly first (Shahin, 2026-12-14). */
enum class ProPeriod { Yearly, Monthly, Lifetime }

/**
 * The paywall's words (`GET /me/pro/screen`, Shahin 2026-12-14): every text comes from the server, so they change
 * without an app update. Prices are the store's, filled in with [ProPlanTexts.noteFor] and [ProPlanTexts.billingFor].
 */
data class ProScreen(
    val title: String,
    /** What Pro adds, in order; drawn with one icon for all. */
    val perks: List<ProPerk>,
    val plans: Map<ProPeriod, ProPlanTexts>,
    val button: String,
    val restore: String,
    val terms: String,
    val privacy: String,
    /** Shown instead of the plans while I have Pro. */
    val activeTitle: String,
    val activeBody: String,
    val manage: String,
)

/** One thing Pro adds; [link] is a tappable line under it that opens a sheet (public transport: where it works). */
data class ProPerk(val text: String, val link: ProPerkLink? = null)

/** The sheet behind a perk's link: one row per area, then a closing line (Shahin, 2026-12-15). */
data class ProPerkLink(val label: String, val title: String, val areas: List<ProPerkArea>, val footer: String)

data class ProPerkArea(val name: String, val text: String)

/** One plan's words; `{price}` and `{perMonth}` stand for the store's prices. */
data class ProPlanTexts(val name: String, val note: String, val billing: String) {
    /** Next to the name; null when it needs the price per month and the store gave none. */
    fun noteFor(offer: ProOffer): String? = note.fillPrices(offer)

    /** Under the button while this plan is picked: when and how often it charges, and how to cancel. */
    fun billingFor(offer: ProOffer): String? = billing.fillPrices(offer)
}

private fun String.fillPrices(offer: ProOffer): String? {
    if (PER_MONTH in this && offer.pricePerMonth == null) return null
    return replace(PRICE, offer.price).replace(PER_MONTH, offer.pricePerMonth.orEmpty())
}

private const val PRICE = "{price}"
private const val PER_MONTH = "{perMonth}"

/** Tripinly Pro unlocks every premium feature, so any entitlement means Pro. */
val Account.hasPro: Boolean get() = entitlements.isNotEmpty()
