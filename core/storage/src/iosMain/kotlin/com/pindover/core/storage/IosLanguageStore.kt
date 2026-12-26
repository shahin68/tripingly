package com.pindover.core.storage

import platform.Foundation.NSBundle
import platform.Foundation.NSUserDefaults

/**
 * The app's own `AppleLanguages`, which the phone's Settings > Pindover > Language sets too. `NSLocale.preferredLanguages`
 * (the app's texts and the API's `Accept-Language`) follows it at once.
 */
internal class IosLanguageStore : LanguageStore {

    private val defaults = NSUserDefaults.standardUserDefaults

    // The app's own domain only: the plain key also reads the phone's list of languages.
    override fun read(): String? {
        val domain = NSBundle.mainBundle.bundleIdentifier?.let(defaults::persistentDomainForName) ?: return null
        return (domain[KEY] as? List<*>)?.firstOrNull() as? String
    }

    override fun write(tag: String?) {
        if (tag == null) defaults.removeObjectForKey(KEY) else defaults.setObject(listOf(tag), KEY)
    }

    private companion object {
        const val KEY = "AppleLanguages"
    }
}
