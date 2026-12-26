package com.pindover.core.storage

/**
 * The app's language picked in Settings, kept on the phone through sign-outs; null follows the phone's language
 * (Shahin, 2026-12-26). Kept where the phone's own settings keep the app's language too (Android 13+, iOS), so both
 * show the same choice.
 */
interface LanguageStore {
    /** A BCP 47 tag such as `fr`, or null for the phone's language. */
    fun read(): String?

    /** Also applies it at once to what reads the language outside the screens (the API's `Accept-Language`). */
    fun write(tag: String?)
}
