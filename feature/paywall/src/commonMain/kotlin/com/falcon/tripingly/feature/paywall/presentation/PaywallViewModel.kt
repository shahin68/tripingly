package com.falcon.tripingly.feature.paywall.presentation

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.falcon.tripingly.core.common.error.DataError
import com.falcon.tripingly.core.common.result.AppResult
import com.falcon.tripingly.core.data.account.AccountRepository
import com.falcon.tripingly.core.data.billing.ProRepository
import com.falcon.tripingly.core.data.billing.PurchaseOutcome
import com.falcon.tripingly.core.model.account.LegalDocument
import com.falcon.tripingly.core.model.account.ProOffer
import com.falcon.tripingly.core.model.account.ProPeriod
import com.falcon.tripingly.core.model.account.ProPerkLink
import com.falcon.tripingly.core.model.account.ProScreen
import com.falcon.tripingly.core.ui.UiText
import com.falcon.tripingly.feature.paywall.generated.resources.Res
import com.falcon.tripingly.feature.paywall.generated.resources.paywall_confirming
import com.falcon.tripingly.feature.paywall.generated.resources.paywall_error_no_internet
import com.falcon.tripingly.feature.paywall.generated.resources.paywall_error_not_allowed
import com.falcon.tripingly.feature.paywall.generated.resources.paywall_error_purchase
import com.falcon.tripingly.feature.paywall.generated.resources.paywall_error_restore
import com.falcon.tripingly.feature.paywall.generated.resources.paywall_nothing_to_restore
import com.falcon.tripingly.feature.paywall.generated.resources.paywall_pending
import com.falcon.tripingly.feature.paywall.generated.resources.paywall_welcome
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.StringResource

/**
 * Tripinly Pro: what it unlocks, the store's offers, buying and restoring. Pro shows as active exactly while
 * [ProRepository.isPro] says so, the app's one answer.
 */
class PaywallViewModel(
    private val proRepository: ProRepository,
    private val accountRepository: AccountRepository,
    private val languageTag: () -> String,
) : ViewModel() {

    // Pro is read at once; the plans show as loading until the screen has slid in (see Action.OnArrived).
    private val _uiState = MutableStateFlow(
        State(isAvailable = proRepository.isAvailable, hasPro = proRepository.isPro.value, isLoadingOffers = true),
    )
    val uiState: StateFlow<State> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            proRepository.isPro.collect { hasPro ->
                _uiState.update { it.copy(hasPro = hasPro) }
                if (hasPro && hasArrived) loadManagementUrl()
            }
        }
    }

    private var hasArrived = false

    /**
     * The screen has slid in: only now the words, the plans and the links load (remote data, fresh on every open), so nothing lays
     * out again mid-slide (Shahin, 2026-11-21). Once per screen, also across a rotation.
     */
    private fun onArrived() {
        if (hasArrived) return
        hasArrived = true
        loadOffers()
        if (_uiState.value.hasPro) loadManagementUrl()
    }

    fun onAction(action: Action) {
        when (action) {
            Action.OnArrived -> onArrived()
            is Action.OnSelectOffer -> _uiState.update { it.copy(selectedOfferId = action.offerId) }
            Action.OnBuy -> buy()
            Action.OnRestore -> restore()
            Action.OnRetryOffers -> loadOffers()
            Action.OnDismissMessage -> _uiState.update { it.copy(message = null) }
            is Action.OnOpenPerkLink -> _uiState.update { it.copy(perkLink = action.link) }
            Action.OnClosePerkLink -> _uiState.update { it.copy(perkLink = null) }
        }
    }

    /**
     * The server's words, the store's offers and the Terms and Privacy links shown with them, retried together:
     * nothing is sold without the words and the links. A build without purchases loads only the words and links.
     */
    private fun loadOffers() {
        _uiState.update { it.copy(isLoadingOffers = true, hasOffersFailed = false) }
        viewModelScope.launch {
            val documents = async { _uiState.value.legalDocuments.ifEmpty { legalDocuments() } }
            val texts = async { _uiState.value.screen ?: (accountRepository.proScreen() as? AppResult.Success)?.data }
            val loaded = if (proRepository.isAvailable) {
                (proRepository.offers() as? AppResult.Success)?.data?.sortedBy { it.period.ordinal }
            } else {
                emptyList()
            }
            val legal = documents.await()
            val screen = texts.await()
            val offers = loaded?.takeIf { legal.isNotEmpty() && screen != null }
            _uiState.update { state ->
                state.copy(
                    screen = screen,
                    offers = offers.orEmpty().toImmutableList(),
                    // Yearly comes first and is picked (Shahin, 2026-12-14).
                    selectedOfferId = state.selectedOfferId ?: (offers?.firstOrNull { it.period == ProPeriod.Yearly } ?: offers?.firstOrNull())?.id,
                    legalDocuments = legal.toImmutableList(),
                    isLoadingOffers = false,
                    hasOffersFailed = offers == null,
                )
            }
        }
    }

    private suspend fun legalDocuments(): List<LegalDocument> =
        (accountRepository.legalDocuments(languageTag()) as? AppResult.Success)?.data.orEmpty()

    private fun buy() {
        val state = _uiState.value
        if (state.isBusy) return
        val offer = state.offers.firstOrNull { it.id == state.selectedOfferId } ?: return
        _uiState.update { it.copy(isBuying = true) }
        viewModelScope.launch {
            val result = proRepository.buy(offer)
            _uiState.update { it.copy(isBuying = false, message = result.message(failed = Res.string.paywall_error_purchase)) }
        }
    }

    private fun restore() {
        if (_uiState.value.isBusy) return
        _uiState.update { it.copy(isRestoring = true) }
        viewModelScope.launch {
            val result = proRepository.restore()
            _uiState.update { it.copy(isRestoring = false, message = result.message(failed = Res.string.paywall_error_restore)) }
        }
    }

    private fun loadManagementUrl() {
        if (_uiState.value.managementUrl != null) return
        viewModelScope.launch {
            val url = proRepository.managementUrl()
            _uiState.update { it.copy(managementUrl = url) }
        }
    }

    private fun AppResult<PurchaseOutcome, DataError.Purchase>.message(failed: StringResource): UiText? = when (this) {
        is AppResult.Success -> when (data) {
            PurchaseOutcome.Active -> UiText.Note(UiText.Resource(Res.string.paywall_welcome))
            PurchaseOutcome.Confirming -> UiText.Note(UiText.Resource(Res.string.paywall_confirming))
            PurchaseOutcome.NothingToRestore -> UiText.Note(UiText.Resource(Res.string.paywall_nothing_to_restore))
            PurchaseOutcome.Cancelled -> null
        }
        is AppResult.Error -> when (val error = error) {
            DataError.Purchase.Pending -> UiText.Note(UiText.Resource(Res.string.paywall_pending))
            DataError.Purchase.NotAllowed -> UiText.Resource(Res.string.paywall_error_not_allowed)
            DataError.Purchase.NoInternet -> UiText.Joined(UiText.Resource(failed), UiText.Resource(Res.string.paywall_error_no_internet))
            DataError.Purchase.Unavailable -> UiText.Resource(failed)
            // The store's own explanation, already in the person's language.
            is DataError.Purchase.Store -> error.message?.let { UiText.Joined(UiText.Resource(failed), UiText.Server(it)) } ?: UiText.Resource(failed)
        }
    }

    @Immutable
    data class State(
        /** False where this build has no purchases. */
        val isAvailable: Boolean,
        val hasPro: Boolean = false,
        /** The server's words: title, perks, plan names and billing lines. Null until loaded. */
        val screen: ProScreen? = null,
        val offers: ImmutableList<ProOffer> = persistentListOf(),
        val selectedOfferId: String? = null,
        val isLoadingOffers: Boolean = false,
        val hasOffersFailed: Boolean = false,
        val isBuying: Boolean = false,
        val isRestoring: Boolean = false,
        /** The store's page to manage or cancel the subscription, once Pro is on. */
        val managementUrl: String? = null,
        val legalDocuments: ImmutableList<LegalDocument> = persistentListOf(),
        val message: UiText? = null,
        /** The sheet a perk's link opened (public transport: where it works); null while closed. */
        val perkLink: ProPerkLink? = null,
    ) {
        val isBusy: Boolean get() = isBuying || isRestoring
    }

    sealed interface Action {
        /** The screen has finished sliding in. */
        data object OnArrived : Action
        data class OnSelectOffer(val offerId: String) : Action
        data object OnBuy : Action
        data object OnRestore : Action
        data object OnRetryOffers : Action
        data object OnDismissMessage : Action
        data class OnOpenPerkLink(val link: ProPerkLink) : Action
        data object OnClosePerkLink : Action
    }
}
