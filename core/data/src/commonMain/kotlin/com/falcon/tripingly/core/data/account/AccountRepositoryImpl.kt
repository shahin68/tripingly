package com.falcon.tripingly.core.data.account

import com.falcon.tripingly.core.common.error.DataError
import com.falcon.tripingly.core.common.result.AppResult
import com.falcon.tripingly.core.common.result.map
import com.falcon.tripingly.core.data.LatestToggles
import com.falcon.tripingly.core.data.config.AppConfigRepository
import com.falcon.tripingly.core.data.photos.PhotoPreparer
import com.falcon.tripingly.core.model.account.Account
import com.falcon.tripingly.core.model.account.DataExport
import com.falcon.tripingly.core.model.account.IdentityProof
import com.falcon.tripingly.core.model.account.LegalDocument
import com.falcon.tripingly.core.model.account.ProScreen
import com.falcon.tripingly.core.model.account.NotificationSettings
import com.falcon.tripingly.core.model.account.NotificationType
import com.falcon.tripingly.core.model.account.ProfileUpdate
import com.falcon.tripingly.core.model.account.SignOutReason
import com.falcon.tripingly.core.model.account.TripVisibility
import com.falcon.tripingly.core.model.account.UsernameAvailability
import com.falcon.tripingly.core.model.photo.PickedImage
import com.falcon.tripingly.core.network.account.AccountApi
import com.falcon.tripingly.core.network.model.UploadUrlRequestDto
import com.falcon.tripingly.core.network.photos.PhotosApi
import com.falcon.tripingly.core.network.photos.StorageClient
import com.falcon.tripingly.core.network.baseLanguageTag
import com.falcon.tripingly.core.network.model.ConfirmedDeletionDto
import com.falcon.tripingly.core.network.model.RecordConsentDto
import com.falcon.tripingly.core.network.model.UpdateMeDto
import com.falcon.tripingly.core.network.model.UpdateNotificationSettingsDto
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlin.time.Duration.Companion.seconds

internal class AccountRepositoryImpl(
    private val api: AccountApi,
    private val session: SessionRepositoryImpl,
    private val photosApi: PhotosApi,
    private val storage: StorageClient,
    private val config: AppConfigRepository,
    private val preparer: PhotoPreparer,
) : AccountRepository {

    override suspend fun checkUsername(username: String): AppResult<UsernameAvailability, DataError.Network> =
        api.checkUsername(username).map { it.toAvailability() }

    override suspend fun updateProfile(update: ProfileUpdate): AppResult<Account, DataError.Network> {
        val result = api.updateMe(
            UpdateMeDto(
                displayName = update.displayName,
                username = update.username,
                birthDate = update.birthDate?.toString(),
            ),
        )
        when (result) {
            is AppResult.Success -> session.onAccountChanged(result.data)
            is AppResult.Error -> {
                val error = result.error
                if (error is DataError.Network.Api && error.code == AGE_REQUIREMENT_NOT_MET) {
                    // The server has deleted the account; keep nothing.
                    session.forget(SignOutReason.UNDER_AGE)
                }
            }
        }
        return result.map { it.toAccount() }
    }

    override suspend fun setProfilePhoto(image: PickedImage): AppResult<Account, DataError.Network> {
        val settings = config.config.value
        val jpeg = withContext(Dispatchers.Default) {
            image.bytes()?.let { preparer.prepare(it, settings.photoMaxEdgePx, settings.photoJpegQuality) }
        } ?: return AppResult.Error(DataError.Network.Unknown("The picked image can't be read"))
        val request = UploadUrlRequestDto(UploadUrlRequestDto.MimeType.IMAGE_SLASH_JPEG, jpeg.size.toDouble())
        val ticket = when (val result = photosApi.profilePhotoUploadUrl(request)) {
            is AppResult.Error -> return result
            is AppResult.Success -> result.data
        }
        storage.upload(ticket.uploadUrl, ticket.uploadHeaders, jpeg, onProgress = {}).let { if (it is AppResult.Error) return it }
        photosApi.complete(ticket.photo.id).let { if (it is AppResult.Error) return it }
        // The server makes it my avatar once processed, usually within a second or two.
        var account = session.refreshAccount()
        for (wait in PROFILE_PHOTO_CHECKS) {
            if (account !is AppResult.Success || account.data.photo?.id == ticket.photo.id) break
            delay(wait)
            account = session.refreshAccount()
        }
        return account
    }

    override suspend fun removeProfilePhoto(): AppResult<Account, DataError.Network> =
        when (val result = photosApi.removeProfilePhoto()) {
            is AppResult.Error -> result
            is AppResult.Success -> session.refreshAccount()
        }

    override suspend fun proScreen(): AppResult<ProScreen, DataError.Network> = api.proScreen().map { it.toProScreen() }

    override suspend fun legalDocuments(locale: String): AppResult<List<LegalDocument>, DataError.Network> =
        // Compose and platform locales can carry extensions (en-US-u-mu-celsius) the API rejects.
        api.legalDocuments(locale.baseLanguageTag()).map { dto -> dto.items.map { it.toLegalDocument() } }

    override suspend fun accept(documents: List<LegalDocument>): AppResult<Account, DataError.Network> {
        for (document in documents) {
            val recorded = api.recordConsent(
                RecordConsentDto(
                    documentType = document.type.toConsentType(),
                    version = document.version,
                    locale = document.locale,
                    granted = true,
                ),
            )
            if (recorded is AppResult.Error) return recorded
        }
        return session.refreshAccount()
    }

    /** Per switch: the last tap wins, one request at a time (see [LatestToggles]). */
    private val visibilityToggles = LatestToggles<Account> { it.defaultTripVisibility == TripVisibility.PUBLIC }
    private val notificationToggles = NotificationType.entries.associateWith { type -> LatestToggles<NotificationSettings> { type in it.enabled } }

    // Settings' switches are sent to their end even when Settings closes on the way, like a like (see setLiked):
    // what the switch showed is what the server keeps.
    override suspend fun setDefaultTripVisibility(visibility: TripVisibility): AppResult<Account, DataError.Network> = withContext(NonCancellable) {
        visibilityToggles.set(VISIBILITY, on = visibility == TripVisibility.PUBLIC) { public ->
            api.updateMe(
                UpdateMeDto(defaultTripVisibility = if (public) UpdateMeDto.DefaultTripVisibility.PUBLIC else UpdateMeDto.DefaultTripVisibility.PRIVATE),
            ).also { result ->
                if (result is AppResult.Success) session.onAccountChanged(result.data)
            }.map { it.toAccount() }
        }
    }

    override suspend fun notificationSettings(): AppResult<NotificationSettings, DataError.Network> =
        api.notificationSettings().map { it.toNotificationSettings() }

    override suspend fun setNotification(type: NotificationType, enabled: Boolean): AppResult<NotificationSettings, DataError.Network> = withContext(NonCancellable) {
        notificationToggles.getValue(type).set(type.name, enabled) { on ->
            api.updateNotificationSettings(
                when (type) {
                    NotificationType.COMMENTS -> UpdateNotificationSettingsDto(commentOnMarker = on)
                    NotificationType.ADDED_TO_TRIP -> UpdateNotificationSettingsDto(addedToTrip = on)
                    NotificationType.TRIP_CHANGES -> UpdateNotificationSettingsDto(tripChangedByCollaborator = on)
                    NotificationType.LIKES -> UpdateNotificationSettingsDto(likesGrouped = on)
                    NotificationType.JOIN_REQUESTS -> UpdateNotificationSettingsDto(joinRequested = on)
                    NotificationType.NEW_FOLLOWERS -> UpdateNotificationSettingsDto(newFollowers = on)
                },
            ).map { it.toNotificationSettings() }
        }
    }

    override suspend fun dataExport(): AppResult<DataExport?, DataError.Network> =
        when (val result = api.dataExport()) {
            is AppResult.Success -> AppResult.Success(result.data.toDataExport())
            is AppResult.Error -> {
                val error = result.error
                if (error is DataError.Network.Api && error.status == 404) AppResult.Success(null) else result
            }
        }

    override suspend fun requestDataExport(): AppResult<DataExport, DataError.Network> =
        api.requestDataExport().map { it.toDataExport() }

    override suspend fun deleteAccount(): AppResult<Unit, DataError.Network> = signOutOnceDeleted(api.deleteAccount())

    override suspend fun confirmAccountDeletion(proof: IdentityProof): AppResult<Unit, DataError.Network> {
        val body = when (proof) {
            is IdentityProof.Google -> ConfirmedDeletionDto(provider = ConfirmedDeletionDto.Provider.GOOGLE, token = proof.idToken)
            is IdentityProof.Apple -> ConfirmedDeletionDto(provider = ConfirmedDeletionDto.Provider.APPLE, token = proof.identityToken)
        }
        return signOutOnceDeleted(api.confirmAccountDeletion(body))
    }

    private suspend fun signOutOnceDeleted(result: AppResult<*, DataError.Network>): AppResult<Unit, DataError.Network> {
        if (result is AppResult.Error) return result
        // The server has closed every session already; keep nothing.
        session.forget(SignOutReason.ACCOUNT_DELETED)
        return AppResult.Success(Unit)
    }

    private companion object {
        const val AGE_REQUIREMENT_NOT_MET = "AGE_REQUIREMENT_NOT_MET"
        const val VISIBILITY = "visibility"

        /** Waits between checks for a new profile photo; after them it shows on the next refresh. */
        val PROFILE_PHOTO_CHECKS = listOf(1.seconds, 1.seconds, 2.seconds, 3.seconds)
    }
}
