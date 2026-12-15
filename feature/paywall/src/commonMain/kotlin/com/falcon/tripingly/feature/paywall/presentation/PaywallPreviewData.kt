package com.falcon.tripingly.feature.paywall.presentation

import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import com.falcon.tripingly.core.model.account.LegalDocument
import com.falcon.tripingly.core.model.account.LegalDocumentType
import com.falcon.tripingly.core.model.account.ProOffer
import com.falcon.tripingly.core.model.account.ProPerk
import com.falcon.tripingly.core.model.account.ProPerkArea
import com.falcon.tripingly.core.model.account.ProPerkLink
import com.falcon.tripingly.core.model.account.ProPeriod
import com.falcon.tripingly.core.model.account.ProPlanTexts
import com.falcon.tripingly.core.model.account.ProScreen
import com.falcon.tripingly.core.ui.UiText
import com.falcon.tripingly.feature.paywall.generated.resources.Res
import com.falcon.tripingly.feature.paywall.generated.resources.paywall_error_purchase
import com.falcon.tripingly.feature.paywall.presentation.PaywallViewModel.State
import kotlinx.collections.immutable.persistentListOf

internal val previewOffers = persistentListOf(
    ProOffer("\$rc_annual", ProPeriod.Yearly, "€79,99", pricePerMonth = "€6,67"),
    ProOffer("\$rc_monthly", ProPeriod.Monthly, "€9,99"),
    ProOffer("\$rc_lifetime", ProPeriod.Lifetime, "€99,99"),
)

/** The paywall's words as the server writes them in English. */
internal val previewScreen = ProScreen(
    title = "Tripinly Pro",
    perks = listOf(
        ProPerk("Walking, cycling and driving routes"),
        ProPerk(
            "U-Bahn, trams and buses in Vienna city",
            ProPerkLink(
                label = "Where it works",
                title = "Public transport in Tripinly",
                areas = listOf(ProPerkArea("Vienna city", "U-Bahn, trams and buses of Wiener Linien. Not S-Bahn or regional trains yet.")),
                footer = "Everywhere else, Open in Google Maps shows public transport.",
            ),
        ),
        ProPerk("Travel time for each part of your day"),
        ProPerk("Places worth a stop along the way"),
        ProPerk("Longer trips with more people"),
        ProPerk("More photos for every stop and place"),
    ),
    plans = mapOf(
        ProPeriod.Yearly to ProPlanTexts("Yearly", "{perMonth} a month", "{price} today, then every year. Cancel any time in your store settings, at least a day before it renews."),
        ProPeriod.Monthly to ProPlanTexts("Monthly", "Every month", "{price} today, then every month. Cancel any time in your store settings, at least a day before it renews."),
        ProPeriod.Lifetime to ProPlanTexts("Lifetime", "Once, never renews", "{price} once. It never renews."),
    ),
    button = "Continue",
    restore = "Restore purchases",
    terms = "Terms",
    privacy = "Privacy",
    activeTitle = "You have Tripinly Pro",
    activeBody = "Everything above is on for your account, on every device you sign in to.",
    manage = "Manage subscription",
)

private val offering = State(
    isAvailable = true,
    screen = previewScreen,
    offers = previewOffers,
    selectedOfferId = "\$rc_annual",
    legalDocuments = persistentListOf(
        LegalDocument(LegalDocumentType.TERMS, "2026-09-01", "en", "https://example.com/terms", true),
        LegalDocument(LegalDocumentType.PRIVACY, "2026-09-01", "en", "https://example.com/privacy", true),
    ),
)

/**
 * The offers, loading the words, loading the prices, the words that failed to load, prices that failed, buying with
 * an error, Pro already on, and a build without purchases.
 */
internal class PaywallPreviewStates : PreviewParameterProvider<State> {
    override val values = sequenceOf(
        offering,
        State(isAvailable = true, isLoadingOffers = true),
        State(isAvailable = true, screen = previewScreen, isLoadingOffers = true),
        State(isAvailable = true, hasOffersFailed = true),
        State(isAvailable = true, screen = previewScreen, hasOffersFailed = true),
        offering.copy(isBuying = true, message = UiText.Resource(Res.string.paywall_error_purchase)),
        offering.copy(hasPro = true, managementUrl = "https://play.google.com"),
        State(isAvailable = false, screen = previewScreen),
    )
}
