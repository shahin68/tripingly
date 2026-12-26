package com.pindover.core.model.account

import com.pindover.core.model.trip.ProfilePhoto
import kotlin.time.Instant
import kotlinx.datetime.LocalDate

/** The signed-in user as `GET /me` describes them. */
data class Account(
    val id: String,
    val username: String?,
    val displayName: String?,
    /** My profile photo, optional; null shows my initial. */
    val photo: ProfilePhoto? = null,
    /** Never shown to other users. */
    val birthDate: LocalDate?,
    val locale: String,
    val isAdmin: Boolean,
    val onboarding: OnboardingState,
    /** Premium features; paid UI follows this, never a local flag. */
    val entitlements: Set<String>,
    /** When [entitlements] end; null when they never do (lifetime) or there are none. Pro ends locally at this time. */
    val proExpiresAt: Instant? = null,
    /** In the week after my first spot on the map: days until I can share another; null when I can. */
    val spotShareWaitDays: Int? = null,
    /** An admin restored my suspended account: greet me once. */
    val welcomeBack: Boolean = false,
    /** My trust star (Two worlds, 2026-12-13). */
    val trusted: Boolean = false,
    /** Most days in a trip I own (higher with Pro); null from a server that doesn't say, then app-config's `tripMaxDays`. */
    val tripMaxDays: Int? = null,
)

enum class TripVisibility { PUBLIC, PRIVATE }

data class OnboardingState(
    val completed: Boolean,
    val missingProfileFields: Set<ProfileField>,
    val missingConsents: Set<LegalDocumentType>,
)

enum class ProfileField { USERNAME, DISPLAY_NAME, BIRTH_DATE }

enum class LegalDocumentType { TERMS, PRIVACY, MARKETING }

data class LegalDocument(
    val type: LegalDocumentType,
    val version: String,
    val locale: String,
    val url: String,
    /** Must be accepted before the app can be used. */
    val required: Boolean,
)

enum class UsernameAvailability { AVAILABLE, TAKEN, INVALID }

/** What the profile step sends; null fields stay unchanged. */
data class ProfileUpdate(
    val displayName: String? = null,
    val username: String? = null,
    val birthDate: LocalDate? = null,
    /** The app's language (BCP 47), for what the server sends outside the app: emails. */
    val locale: String? = null,
)

/** The minimum age to use Pindover; the server decides, this is for the quick local message. */
const val MINIMUM_AGE = 16

fun LocalDate.isAtLeast(age: Int, today: LocalDate): Boolean {
    val years = today.year - year
    val hadBirthday = today.month.ordinal > month.ordinal ||
        (today.month == month && today.day >= day)
    return (if (hadBirthday) years else years - 1) >= age
}

private val USERNAME_FORMAT = Regex("^[a-z0-9_](?:[a-z0-9_]|\\.(?!\\.)){1,28}[a-z0-9_]$")

/**
 * The username format (3–30 of `a-z 0-9 . _`, no leading/trailing or double dot),
 * checked before asking the server, which also rejects reserved names.
 */
fun String.isUsernameFormatValid(): Boolean = USERNAME_FORMAT.matches(this)
