package com.pindover.core.common.util

import platform.Foundation.NSLocale
import platform.Foundation.currentLocale
import platform.Foundation.localeIdentifier
import platform.Foundation.preferredLanguages

/**
 * The language the app shows (the Settings pick, else the phone's). `NSLocale.currentLocale` keeps the language the
 * app started with until the next launch, while `preferredLanguages` follows a pick at once.
 */
internal fun appLocaleIdentifier(): String = NSLocale.preferredLanguages.firstOrNull() as? String ?: NSLocale.currentLocale.localeIdentifier

internal fun appLocale(): NSLocale = NSLocale(localeIdentifier = appLocaleIdentifier())
