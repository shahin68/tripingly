package com.falcon.tripingly.feature.paywall

import com.falcon.tripingly.core.common.error.DataError
import com.falcon.tripingly.core.common.result.AppResult
import com.falcon.tripingly.core.data.account.AccountRepository
import com.falcon.tripingly.core.data.account.FakeAccountBackend
import com.falcon.tripingly.core.data.account.FakeProScreen
import com.falcon.tripingly.core.data.billing.FakeProRepository
import com.falcon.tripingly.core.data.billing.ProRepository
import com.falcon.tripingly.core.data.billing.PurchaseOutcome
import com.falcon.tripingly.core.model.account.LegalDocument
import com.falcon.tripingly.core.model.account.ProOffer
import com.falcon.tripingly.core.model.account.ProPerkArea
import com.falcon.tripingly.core.model.account.ProPerkLink
import com.falcon.tripingly.core.model.account.ProPeriod
import com.falcon.tripingly.core.model.account.ProScreen
import com.falcon.tripingly.core.model.account.ProfileUpdate
import com.falcon.tripingly.core.ui.UiText
import com.falcon.tripingly.feature.paywall.presentation.PaywallViewModel
import com.falcon.tripingly.feature.paywall.presentation.PaywallViewModel.Action
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.datetime.LocalDate
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

@OptIn(ExperimentalCoroutinesApi::class)
class PaywallViewModelTest {

    @BeforeTest
    fun setUp() = Dispatchers.setMain(StandardTestDispatcher())

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    private val monthly = ProOffer("\$rc_monthly", ProPeriod.Monthly, "€3.99")
    private val yearly = ProOffer("\$rc_annual", ProPeriod.Yearly, "€24.99")
    private val lifetime = ProOffer("\$rc_lifetime", ProPeriod.Lifetime, "€59.99")

    /** The store; its Pro follows its own signed-in account with [entitlements]. */
    private suspend fun TestScope.fakePro(
        isAvailable: Boolean = true,
        offers: AppResult<List<ProOffer>, DataError.Purchase> = AppResult.Success(emptyList()),
        outcome: AppResult<PurchaseOutcome, DataError.Purchase> = AppResult.Success(PurchaseOutcome.Active),
        entitlements: Set<String> = emptySet(),
    ) = FakeProRepository(signedIn(entitlements), backgroundScope, isAvailable = isAvailable, offers = offers, outcome = outcome)

    /** Onboarded, so the session is SignedIn; [entitlements] are its Pro features. */
    private suspend fun signedIn(entitlements: Set<String> = emptySet()) =
        FakeAccountBackend(today = { LocalDate(2026, 10, 20) }, entitlements = entitlements).also {
            it.signInForDevelopment("me", "Me")
            it.updateProfile(ProfileUpdate(username = "me", birthDate = LocalDate(1990, 1, 1)))
            it.accept((it.legalDocuments("en") as AppResult.Success).data)
        }

    /** The paywall once it has slid in ([arrived]), when its plans load. */
    private suspend fun viewModel(pro: ProRepository, account: FakeAccountBackend? = null, arrived: Boolean = true) =
        PaywallViewModel(proRepository = pro, accountRepository = account ?: signedIn(), languageTag = { "en" })
            .also { if (arrived) it.onAction(Action.OnArrived) }

    @Test
    fun whileSlidingIn_nothingLoads_untilItHasArrived() = runTest {
        val pro = fakePro(offers = AppResult.Success(listOf(monthly, yearly)))
        val viewModel = viewModel(pro, arrived = false)
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.isLoadingOffers, "the skeleton shows")
        assertTrue(viewModel.uiState.value.offers.isEmpty() && viewModel.uiState.value.legalDocuments.isEmpty())
        assertNull(viewModel.uiState.value.screen)

        viewModel.onAction(Action.OnArrived)
        advanceUntilIdle()
        assertEquals(listOf(yearly, monthly), viewModel.uiState.value.offers)
        assertEquals(FakeProScreen, viewModel.uiState.value.screen)

        // Arriving again (a rotation) loads nothing more.
        viewModel.onAction(Action.OnArrived)
        assertFalse(viewModel.uiState.value.isLoadingOffers)
    }

    @Test
    fun aPerksLink_opensItsSheet_andClosesIt() = runTest {
        val link = ProPerkLink("Where it works", "Public transport in Tripinly", listOf(ProPerkArea("Vienna city", "U-Bahn, trams and buses.")), "Everywhere else, Open in Google Maps.")
        val viewModel = viewModel(fakePro())
        advanceUntilIdle()
        assertNull(viewModel.uiState.value.perkLink)

        viewModel.onAction(Action.OnOpenPerkLink(link))
        assertEquals(link, viewModel.uiState.value.perkLink)

        viewModel.onAction(Action.OnClosePerkLink)
        assertNull(viewModel.uiState.value.perkLink)
    }

    @Test
    fun opening_showsTheOffers_yearlyFirstAndPicked() = runTest {
        val viewModel = viewModel(fakePro(offers = AppResult.Success(listOf(lifetime, monthly, yearly))))
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals(listOf(yearly, monthly, lifetime), state.offers)
        assertEquals(FakeProScreen, state.screen)
        assertEquals(yearly.id, state.selectedOfferId)
        assertFalse(state.hasPro)
        assertTrue(state.legalDocuments.isNotEmpty())
    }

    @Test
    fun buying_theChosenOffer_welcomesToPro() = runTest {
        val pro = fakePro(offers = AppResult.Success(listOf(monthly, yearly)))
        val viewModel = viewModel(pro)
        advanceUntilIdle()

        viewModel.onAction(Action.OnSelectOffer(monthly.id))
        viewModel.onAction(Action.OnBuy)
        assertTrue(viewModel.uiState.value.isBuying)
        advanceUntilIdle()

        assertEquals(listOf(monthly), pro.bought)
        assertFalse(viewModel.uiState.value.isBuying)
        assertIs<UiText.Note>(viewModel.uiState.value.message)
    }

    @Test
    fun aSecondTapWhileBuying_buysOnce() = runTest {
        val pro = fakePro(offers = AppResult.Success(listOf(yearly)))
        val viewModel = viewModel(pro)
        advanceUntilIdle()

        viewModel.onAction(Action.OnBuy)
        viewModel.onAction(Action.OnBuy)
        viewModel.onAction(Action.OnRestore)
        advanceUntilIdle()

        assertEquals(1, pro.bought.size)
        assertEquals(0, pro.restores)
    }

    @Test
    fun closingTheStoreSheet_saysNothing() = runTest {
        val pro = fakePro(offers = AppResult.Success(listOf(yearly)), outcome = AppResult.Success(PurchaseOutcome.Cancelled))
        val viewModel = viewModel(pro)
        advanceUntilIdle()

        viewModel.onAction(Action.OnBuy)
        advanceUntilIdle()

        assertNull(viewModel.uiState.value.message)
    }

    @Test
    fun aPendingPayment_isANote_andARefusalAnError() = runTest {
        val pro = fakePro(offers = AppResult.Success(listOf(yearly)), outcome = AppResult.Error(DataError.Purchase.Pending))
        val viewModel = viewModel(pro)
        advanceUntilIdle()

        viewModel.onAction(Action.OnBuy)
        advanceUntilIdle()
        assertIs<UiText.Note>(viewModel.uiState.value.message)

        viewModel.onAction(Action.OnDismissMessage)
        pro.outcome = AppResult.Error(DataError.Purchase.NotAllowed)
        viewModel.onAction(Action.OnRestore)
        advanceUntilIdle()
        assertIs<UiText.Resource>(viewModel.uiState.value.message)
    }

    @Test
    fun pricesThatFailToLoad_canBeRetried() = runTest {
        val pro = fakePro(offers = AppResult.Error(DataError.Purchase.NoInternet))
        val viewModel = viewModel(pro)
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.hasOffersFailed)

        pro.offers = AppResult.Success(listOf(yearly))
        viewModel.onAction(Action.OnRetryOffers)
        advanceUntilIdle()

        assertFalse(viewModel.uiState.value.hasOffersFailed)
        assertEquals(listOf(yearly), viewModel.uiState.value.offers)
    }

    @Test
    fun termsThatFailToLoad_holdBackTheOffers_untilARetryBringsBoth() = runTest {
        val account = signedIn()
        var legalFails = true
        val legal = object : AccountRepository by account {
            override suspend fun legalDocuments(locale: String): AppResult<List<LegalDocument>, DataError.Network> =
                if (legalFails) AppResult.Error(DataError.Network.NoInternet) else account.legalDocuments(locale)
        }
        val viewModel = PaywallViewModel(fakePro(offers = AppResult.Success(listOf(yearly))), legal, languageTag = { "en" }).also { it.onAction(Action.OnArrived) }
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.hasOffersFailed)
        assertTrue(viewModel.uiState.value.offers.isEmpty())

        legalFails = false
        viewModel.onAction(Action.OnRetryOffers)
        advanceUntilIdle()

        assertFalse(viewModel.uiState.value.hasOffersFailed)
        assertTrue(viewModel.uiState.value.legalDocuments.isNotEmpty())
        assertEquals(listOf(yearly), viewModel.uiState.value.offers)
    }

    @Test
    fun wordsThatFailToLoad_holdBackTheOffers_untilARetryBringsThem() = runTest {
        val account = signedIn()
        var wordsFail = true
        val words = object : AccountRepository by account {
            override suspend fun proScreen(): AppResult<ProScreen, DataError.Network> =
                if (wordsFail) AppResult.Error(DataError.Network.NoInternet) else account.proScreen()
        }
        val viewModel = PaywallViewModel(fakePro(offers = AppResult.Success(listOf(yearly))), words, languageTag = { "en" }).also { it.onAction(Action.OnArrived) }
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.hasOffersFailed)
        assertNull(viewModel.uiState.value.screen)
        assertTrue(viewModel.uiState.value.offers.isEmpty())

        wordsFail = false
        viewModel.onAction(Action.OnRetryOffers)
        advanceUntilIdle()

        assertFalse(viewModel.uiState.value.hasOffersFailed)
        assertEquals(FakeProScreen, viewModel.uiState.value.screen)
        assertEquals(listOf(yearly), viewModel.uiState.value.offers)
    }

    @Test
    fun thePlansWords_takeTheStoresPrices() {
        val yearlyTexts = FakeProScreen.plans.getValue(ProPeriod.Yearly)
        assertEquals("€2.08 a month", yearlyTexts.noteFor(yearly.copy(pricePerMonth = "€2.08")))
        assertEquals("€24.99 today, then every year.", yearlyTexts.billingFor(yearly))
        // Without the store's price per month the note is left out, never shown with a gap.
        assertNull(yearlyTexts.noteFor(yearly))
        assertEquals("Every month", FakeProScreen.plans.getValue(ProPeriod.Monthly).noteFor(monthly))
    }

    @Test
    fun aProAccount_seesItActive_withTheStoresManagePage() = runTest {
        val viewModel = viewModel(fakePro(entitlements = setOf("routes")))
        advanceUntilIdle()

        assertTrue(viewModel.uiState.value.hasPro)
        assertEquals("https://play.google.com/store/account/subscriptions", viewModel.uiState.value.managementUrl)
    }

    @Test
    fun aProAccount_seesItActive_fromTheFirstFrame() = runTest {
        val pro = fakePro(entitlements = setOf("routes"))
        runCurrent()

        // Read at once, so the screen doesn't swap the offers for "active" while it slides in.
        assertTrue(viewModel(pro).uiState.value.hasPro)
    }

    @Test
    fun proEndingWhileOpen_showsTheOffersAgain_atOnce() = runTest {
        val account = signedIn(entitlements = setOf("routes"))
        val start = Instant.parse("2026-11-21T10:00:00Z")
        val clock = object : Clock {
            override fun now() = start + testScheduler.currentTime.milliseconds
        }
        account.updatePro(setOf("routes"), proExpiresAt = start + 1.minutes)
        val viewModel = viewModel(FakeProRepository(account, backgroundScope, clock))
        advanceTimeBy(59.seconds)
        assertTrue(viewModel.uiState.value.hasPro)

        // Ends on time, with nothing asked.
        advanceTimeBy(2.seconds)
        assertFalse(viewModel.uiState.value.hasPro)

        // Renewed (pro.changed): active again.
        account.updatePro(setOf("routes"), proExpiresAt = start + 31.days)
        runCurrent()
        assertTrue(viewModel.uiState.value.hasPro)
    }

    @Test
    fun aBuildWithoutPurchases_loadsNoOffers() = runTest {
        val viewModel = viewModel(fakePro(isAvailable = false))
        advanceUntilIdle()

        assertFalse(viewModel.uiState.value.isAvailable)
        assertFalse(viewModel.uiState.value.isLoadingOffers)
        assertTrue(viewModel.uiState.value.offers.isEmpty())
        // The words and links still load: the screen says what Pro is, and that this build can't buy it.
        assertEquals(FakeProScreen, viewModel.uiState.value.screen)
    }
}
