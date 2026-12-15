package com.falcon.tripingly.core.data.account

import com.falcon.tripingly.core.common.error.DataError
import com.falcon.tripingly.core.common.result.AppResult
import com.falcon.tripingly.core.model.account.Account
import com.falcon.tripingly.core.model.account.DataExport
import com.falcon.tripingly.core.model.account.DataExportStatus
import com.falcon.tripingly.core.model.account.IdentityProof
import com.falcon.tripingly.core.model.account.LegalDocument
import com.falcon.tripingly.core.model.account.LegalDocumentType
import com.falcon.tripingly.core.model.account.MINIMUM_AGE
import com.falcon.tripingly.core.model.account.NotificationSettings
import com.falcon.tripingly.core.model.account.NotificationType
import com.falcon.tripingly.core.model.account.OnboardingState
import com.falcon.tripingly.core.model.account.ProPeriod
import com.falcon.tripingly.core.model.account.ProPerk
import com.falcon.tripingly.core.model.account.ProPlanTexts
import com.falcon.tripingly.core.model.account.ProScreen
import com.falcon.tripingly.core.model.account.ProfileField
import com.falcon.tripingly.core.model.account.ProfileUpdate
import com.falcon.tripingly.core.model.account.SessionState
import com.falcon.tripingly.core.model.account.SignOutReason
import com.falcon.tripingly.core.model.account.TripVisibility
import com.falcon.tripingly.core.model.account.UsernameAvailability
import com.falcon.tripingly.core.model.account.isAtLeast
import com.falcon.tripingly.core.model.account.isUsernameFormatValid
import com.falcon.tripingly.core.model.photo.PickedImage
import com.falcon.tripingly.core.model.trip.ProfilePhoto
import kotlin.time.Instant
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.datetime.LocalDate

/**
 * In-memory sign-in and onboarding for tests: any sign-in starts a new account that needs onboarding; the username
 * `taken` is taken. Accounts have [entitlements] (Tripinly Pro features).
 */
class FakeAccountBackend(
    private val today: () -> LocalDate,
    private val cleaners: () -> List<LocalDataCleaner> = { emptyList() },
    private val entitlements: Set<String> = emptySet(),
) : SessionRepository, AccountRepository {

    private val state = MutableStateFlow<SessionState>(SessionState.Restoring)
    override val session: StateFlow<SessionState> = state.asStateFlow()
    override val developerSignInAvailable = true

    private var account: Account? = null

    /** Every sign-in fails with this while set (e.g. ACCOUNT_SUSPENDED). */
    var signInError: DataError.Network? = null
    private var signIns = 0
    private val accepted = mutableSetOf<LegalDocumentType>()
    private var notifications = NotificationSettings()
    private var export: DataExport? = null

    override suspend fun restore(): AppResult<Unit, DataError.Network> {
        state.value = account?.toSessionState() ?: SessionState.SignedOut()
        return AppResult.Success(Unit)
    }

    override suspend fun signInWithGoogle(idToken: String) = signIn(name = null)

    override suspend fun signInWithApple(
        identityToken: String,
        authorizationCode: String,
        givenName: String?,
        familyName: String?,
    ) = signIn(listOfNotNull(givenName, familyName).joinToString(" ").ifBlank { null })

    override suspend fun signInForDevelopment(subject: String, name: String?) = signIn(name)

    override suspend fun refreshAccount(): AppResult<Account, DataError.Network> =
        account?.let { AppResult.Success(it) } ?: AppResult.Error(DataError.Network.Unauthorized)

    override fun updatePro(entitlements: Set<String>, proExpiresAt: Instant?) {
        account?.let { publish(it.copy(entitlements = entitlements, proExpiresAt = proExpiresAt)) }
    }

    /** Pro as the store has it; set it with [updatePro]. */
    override suspend fun syncPro(): AppResult<Unit, DataError.Network> =
        if (account != null) AppResult.Success(Unit) else AppResult.Error(DataError.Network.Unauthorized)

    override suspend fun signOut(reason: SignOutReason?) {
        account = null
        accepted.clear()
        cleaners().forEach { it.clear() }
        state.value = SessionState.SignedOut(reason)
    }

    override suspend fun checkUsername(username: String): AppResult<UsernameAvailability, DataError.Network> =
        AppResult.Success(
            when {
                !username.trim().lowercase().isUsernameFormatValid() -> UsernameAvailability.INVALID
                username.trim().lowercase() == "taken" -> UsernameAvailability.TAKEN
                else -> UsernameAvailability.AVAILABLE
            },
        )

    override suspend fun updateProfile(update: ProfileUpdate): AppResult<Account, DataError.Network> {
        val current = account ?: return AppResult.Error(DataError.Network.Unauthorized)
        val birthDate = update.birthDate
        if (birthDate != null && !birthDate.isAtLeast(MINIMUM_AGE, today())) {
            signOut(SignOutReason.UNDER_AGE)
            return AppResult.Error(
                DataError.Network.Api(422, "AGE_REQUIREMENT_NOT_MET", "You must be at least 16 to use Tripinly."),
            )
        }
        return AppResult.Success(
            publish(
                current.copy(
                    displayName = update.displayName ?: current.displayName,
                    username = update.username?.trim()?.lowercase() ?: current.username,
                    birthDate = update.birthDate ?: current.birthDate,
                ),
            ),
        )
    }

    /** The next profile photo's number: photo-1, photo-2 … */
    private var photos = 0

    override suspend fun setProfilePhoto(image: PickedImage): AppResult<Account, DataError.Network> {
        val current = account ?: return AppResult.Error(DataError.Network.Unauthorized)
        val id = "photo-${++photos}"
        return AppResult.Success(publish(current.copy(photo = ProfilePhoto(id, "https://example.com/$id/thumb.webp"))))
    }

    override suspend fun removeProfilePhoto(): AppResult<Account, DataError.Network> {
        val current = account ?: return AppResult.Error(DataError.Network.Unauthorized)
        return AppResult.Success(publish(current.copy(photo = null)))
    }

    override suspend fun proScreen(): AppResult<ProScreen, DataError.Network> = AppResult.Success(FakeProScreen)

    override suspend fun legalDocuments(locale: String): AppResult<List<LegalDocument>, DataError.Network> =
        AppResult.Success(
            listOf(
                LegalDocument(LegalDocumentType.TERMS, "2026-09-01", "en", "https://example.com/terms", required = true),
                LegalDocument(LegalDocumentType.PRIVACY, "2026-09-01", "en", "https://example.com/privacy", required = true),
            ),
        )

    override suspend fun accept(documents: List<LegalDocument>): AppResult<Account, DataError.Network> {
        val current = account ?: return AppResult.Error(DataError.Network.Unauthorized)
        accepted += documents.map { it.type }
        return AppResult.Success(publish(current))
    }

    /** New versions of the terms and privacy policy: the account has to accept them again. */
    fun newTerms() {
        accepted.clear()
        account?.let { publish(it) }
    }

    override suspend fun setDefaultTripVisibility(visibility: TripVisibility): AppResult<Account, DataError.Network> {
        val current = account ?: return AppResult.Error(DataError.Network.Unauthorized)
        return AppResult.Success(publish(current.copy(defaultTripVisibility = visibility)))
    }

    override suspend fun notificationSettings(): AppResult<NotificationSettings, DataError.Network> =
        AppResult.Success(notifications)

    override suspend fun setNotification(type: NotificationType, enabled: Boolean): AppResult<NotificationSettings, DataError.Network> {
        notifications = NotificationSettings(if (enabled) notifications.enabled + type else notifications.enabled - type)
        return AppResult.Success(notifications)
    }

    override suspend fun dataExport(): AppResult<DataExport?, DataError.Network> = AppResult.Success(export)

    /** Ready at once, with a link that goes nowhere. */
    override suspend fun requestDataExport(): AppResult<DataExport, DataError.Network> {
        val ready = DataExport(DataExportStatus.READY, downloadUrl = "https://example.com/export.zip", expiresAt = null)
        export = ready
        return AppResult.Success(ready)
    }

    override suspend fun deleteAccount(): AppResult<Unit, DataError.Network> {
        export = null
        notifications = NotificationSettings()
        signOut(SignOutReason.ACCOUNT_DELETED)
        return AppResult.Success(Unit)
    }

    override suspend fun confirmAccountDeletion(proof: IdentityProof): AppResult<Unit, DataError.Network> = deleteAccount()

    private fun signIn(name: String?): AppResult<Unit, DataError.Network> {
        signInError?.let { return AppResult.Error(it) }
        signIns++
        publish(
            Account(
                id = "00000000-0000-4000-8000-" + signIns.toString().padStart(12, '0'),
                username = null,
                displayName = name,
                birthDate = null,
                locale = "en",
                defaultTripVisibility = TripVisibility.PUBLIC,
                isAdmin = false,
                onboarding = OnboardingState(false, emptySet(), emptySet()),
                entitlements = entitlements,
            ),
        )
        return AppResult.Success(Unit)
    }

    /** The server changed my account on its own (e.g. `spotShareWaitDays` once my first spot is on the map). */
    fun serverChanged(change: (Account) -> Account) {
        account?.let { publish(change(it)) }
    }

    /** Recomputes the onboarding state like the server does and updates the session. */
    private fun publish(account: Account): Account {
        val missingFields = buildSet {
            if (account.username == null) add(ProfileField.USERNAME)
            if (account.displayName == null) add(ProfileField.DISPLAY_NAME)
            if (account.birthDate == null) add(ProfileField.BIRTH_DATE)
        }
        val missingConsents = setOf(LegalDocumentType.TERMS, LegalDocumentType.PRIVACY) - accepted
        val updated = account.copy(
            onboarding = OnboardingState(
                completed = missingFields.isEmpty() && missingConsents.isEmpty(),
                missingProfileFields = missingFields,
                missingConsents = missingConsents,
            ),
        )
        this.account = updated
        state.value = updated.toSessionState()
        return updated
    }
}

private fun Account.toSessionState(): SessionState =
    if (onboarding.completed) SessionState.SignedIn(this) else SessionState.Onboarding(this)

/** The paywall's words as the server writes them in English. */
val FakeProScreen = ProScreen(
    title = "Tripinly Pro",
    perks = listOf(ProPerk("Walking, cycling and driving routes"), ProPerk("Travel time for each part of your day")),
    plans = mapOf(
        ProPeriod.Yearly to ProPlanTexts("Yearly", "{perMonth} a month", "{price} today, then every year."),
        ProPeriod.Monthly to ProPlanTexts("Monthly", "Every month", "{price} today, then every month."),
        ProPeriod.Lifetime to ProPlanTexts("Lifetime", "Once, never renews", "{price} once. It never renews."),
    ),
    button = "Continue",
    restore = "Restore purchases",
    terms = "Terms",
    privacy = "Privacy",
    activeTitle = "You have Tripinly Pro",
    activeBody = "Everything above is on for your account.",
    manage = "Manage subscription",
)
