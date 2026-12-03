package com.falcon.tripingly.feature.auth.presentation.suspended

import com.falcon.tripingly.core.common.error.DataError

/**
 * A suspended account's sign-in answer (ACCOUNT_SUSPENDED): no session, only a short-lived [appealToken] for the appeal
 * and for deletion, where its appeal stands ([appeal]), what it was about (the spot behind the latest strike, [about]) and
 * whose it is ([username]).
 */
internal data class Suspension(val appealToken: String, val appeal: SuspensionAppeal, val about: String?, val username: String?)

/** none: Appeal shows; open: Appeal sent; upheld: it stays suspended. */
internal enum class SuspensionAppeal { NONE, OPEN, UPHELD }

/** The suspension in an ACCOUNT_SUSPENDED answer; null without its appeal token (a refresh, or an older server). */
internal fun DataError.Network.Api.toSuspension(): Suspension? {
    val token = details["appealToken"] ?: return null
    val appeal = when (details["appealStatus"]) {
        "open" -> SuspensionAppeal.OPEN
        "upheld" -> SuspensionAppeal.UPHELD
        else -> SuspensionAppeal.NONE
    }
    return Suspension(token, appeal, about = details["about"], username = details["username"])
}
