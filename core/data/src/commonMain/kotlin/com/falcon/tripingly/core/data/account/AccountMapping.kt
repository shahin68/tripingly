package com.falcon.tripingly.core.data.account

import com.falcon.tripingly.core.data.trips.profilePhotoOf
import com.falcon.tripingly.core.model.account.Account
import com.falcon.tripingly.core.model.account.DataExport
import com.falcon.tripingly.core.model.account.DataExportStatus
import com.falcon.tripingly.core.model.account.LegalDocument
import com.falcon.tripingly.core.model.account.LegalDocumentType
import com.falcon.tripingly.core.model.account.NotificationSettings
import com.falcon.tripingly.core.model.account.NotificationType
import com.falcon.tripingly.core.model.account.OnboardingState
import com.falcon.tripingly.core.model.account.ProPeriod
import com.falcon.tripingly.core.model.account.ProPerk
import com.falcon.tripingly.core.model.account.ProPerkArea
import com.falcon.tripingly.core.model.account.ProPerkLink
import com.falcon.tripingly.core.model.account.ProPlanTexts
import com.falcon.tripingly.core.model.account.ProScreen
import com.falcon.tripingly.core.model.account.ProfileField
import com.falcon.tripingly.core.model.account.SessionState
import com.falcon.tripingly.core.model.account.TripVisibility
import com.falcon.tripingly.core.model.account.UsernameAvailability
import com.falcon.tripingly.core.network.model.DataExportDto
import com.falcon.tripingly.core.network.model.LegalDocumentDto
import com.falcon.tripingly.core.network.model.MeDto
import com.falcon.tripingly.core.network.model.NotificationSettingsDto
import com.falcon.tripingly.core.network.model.OnboardingStateDto
import com.falcon.tripingly.core.network.model.ProPlanTextsDto
import com.falcon.tripingly.core.network.model.ProScreenDto
import com.falcon.tripingly.core.network.model.RecordConsentDto
import com.falcon.tripingly.core.network.model.UsernameAvailabilityDto
import kotlinx.datetime.LocalDate

internal fun MeDto.toAccount() = Account(
    id = id,
    username = username,
    displayName = displayName,
    photo = profilePhotoOf(avatarPhotoId, avatarThumbUrl),
    birthDate = birthDate?.let { runCatching { LocalDate.parse(it) }.getOrNull() },
    locale = locale,
    defaultTripVisibility = when (defaultTripVisibility) {
        MeDto.DefaultTripVisibility.PUBLIC -> TripVisibility.PUBLIC
        MeDto.DefaultTripVisibility.PRIVATE -> TripVisibility.PRIVATE
    },
    isAdmin = role == MeDto.Role.ADMIN,
    onboarding = onboarding.toOnboardingState(),
    entitlements = entitlements.toSet(),
    proExpiresAt = proExpiresAt,
    spotShareWaitDays = spotShareWaitDays?.toInt(),
    welcomeBack = welcomeBack == true,
    trusted = trusted == true,
    tripMaxDays = tripMaxDays?.toInt(),
)

private fun OnboardingStateDto.toOnboardingState() = OnboardingState(
    completed = completed,
    missingProfileFields = missingProfileFields.mapTo(mutableSetOf()) {
        when (it) {
            OnboardingStateDto.MissingProfileFields.USERNAME -> ProfileField.USERNAME
            OnboardingStateDto.MissingProfileFields.DISPLAY_NAME -> ProfileField.DISPLAY_NAME
            OnboardingStateDto.MissingProfileFields.BIRTH_DATE -> ProfileField.BIRTH_DATE
        }
    },
    missingConsents = missingConsents.mapTo(mutableSetOf()) {
        when (it) {
            OnboardingStateDto.MissingConsents.TERMS -> LegalDocumentType.TERMS
            OnboardingStateDto.MissingConsents.PRIVACY -> LegalDocumentType.PRIVACY
            OnboardingStateDto.MissingConsents.MARKETING -> LegalDocumentType.MARKETING
        }
    },
)

internal fun Account.toSessionState(): SessionState =
    if (onboarding.completed) SessionState.SignedIn(this) else SessionState.Onboarding(this)

internal fun LegalDocumentDto.toLegalDocument() = LegalDocument(
    type = when (documentType) {
        LegalDocumentDto.DocumentType.TERMS -> LegalDocumentType.TERMS
        LegalDocumentDto.DocumentType.PRIVACY -> LegalDocumentType.PRIVACY
        LegalDocumentDto.DocumentType.MARKETING -> LegalDocumentType.MARKETING
    },
    version = version,
    locale = locale,
    url = url,
    required = required,
)

internal fun LegalDocumentType.toConsentType() = when (this) {
    LegalDocumentType.TERMS -> RecordConsentDto.DocumentType.TERMS
    LegalDocumentType.PRIVACY -> RecordConsentDto.DocumentType.PRIVACY
    LegalDocumentType.MARKETING -> RecordConsentDto.DocumentType.MARKETING
}

internal fun UsernameAvailabilityDto.toAvailability() = when {
    available -> UsernameAvailability.AVAILABLE
    reason == UsernameAvailabilityDto.Reason.INVALID -> UsernameAvailability.INVALID
    else -> UsernameAvailability.TAKEN
}

internal fun NotificationSettingsDto.toNotificationSettings() = NotificationSettings(
    enabled = buildSet {
        if (commentOnMarker) add(NotificationType.COMMENTS)
        if (addedToTrip) add(NotificationType.ADDED_TO_TRIP)
        if (tripChangedByCollaborator) add(NotificationType.TRIP_CHANGES)
        if (likesGrouped) add(NotificationType.LIKES)
        if (joinRequested) add(NotificationType.JOIN_REQUESTS)
        if (newFollowers) add(NotificationType.NEW_FOLLOWERS)
    },
)

internal fun DataExportDto.toDataExport() = DataExport(
    status = when (status) {
        DataExportDto.Status.PENDING -> DataExportStatus.PENDING
        DataExportDto.Status.READY -> DataExportStatus.READY
        DataExportDto.Status.FAILED -> DataExportStatus.FAILED
        DataExportDto.Status.EXPIRED -> DataExportStatus.EXPIRED
    },
    downloadUrl = downloadUrl,
    expiresAt = expiresAt,
)

internal fun ProScreenDto.toProScreen() = ProScreen(
    title = title,
    perks = perks.map { perk ->
        ProPerk(
            text = perk.text,
            link = perk.link?.let { link ->
                ProPerkLink(link.label, link.title, link.areas.map { ProPerkArea(it.name, it.text) }, link.footer)
            },
        )
    },
    plans = mapOf(
        ProPeriod.Yearly to plans.yearly.toProPlanTexts(),
        ProPeriod.Monthly to plans.monthly.toProPlanTexts(),
        ProPeriod.Lifetime to plans.lifetime.toProPlanTexts(),
    ),
    button = button,
    restore = restore,
    terms = terms,
    privacy = privacy,
    activeTitle = activeTitle,
    activeBody = activeBody,
    manage = manage,
)

private fun ProPlanTextsDto.toProPlanTexts() = ProPlanTexts(name = name, note = note, billing = billing)
