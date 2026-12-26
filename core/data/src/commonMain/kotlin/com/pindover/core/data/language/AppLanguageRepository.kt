package com.pindover.core.data.language

import com.pindover.core.storage.LanguageStore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** The app's language picked in Settings; the app follows the phone's language until one is picked (Shahin, 2026-12-26). */
interface AppLanguageRepository {
    /** A BCP 47 tag such as `fr`, or null for the phone's language. */
    val chosen: StateFlow<String?>

    fun choose(tag: String?)

    /** Reads the choice again: the phone's own settings may have changed it while the app was away. */
    fun reload()
}

internal class DefaultAppLanguageRepository(private val store: LanguageStore) : AppLanguageRepository {

    private val _chosen = MutableStateFlow(store.read())
    override val chosen: StateFlow<String?> = _chosen.asStateFlow()

    override fun choose(tag: String?) {
        store.write(tag)
        _chosen.value = tag
    }

    override fun reload() {
        _chosen.value = store.read()
    }
}
