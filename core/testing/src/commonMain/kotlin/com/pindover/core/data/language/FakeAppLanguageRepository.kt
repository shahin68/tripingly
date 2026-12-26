package com.pindover.core.data.language

import kotlinx.coroutines.flow.MutableStateFlow

/** The language picked in Settings, kept in memory; null follows the phone. */
class FakeAppLanguageRepository(initial: String? = null) : AppLanguageRepository {
    override val chosen = MutableStateFlow(initial)

    override fun choose(tag: String?) {
        chosen.value = tag
    }

    override fun reload() = Unit
}
