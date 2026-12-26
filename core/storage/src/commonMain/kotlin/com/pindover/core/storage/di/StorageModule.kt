package com.pindover.core.storage.di

import org.koin.core.module.Module
import org.koin.dsl.module

val storageModule = module {
    includes(storagePlatformModule)
}

/** Binds the platform's [com.pindover.core.storage.SecureStore] and [com.pindover.core.storage.LanguageStore]. */
internal expect val storagePlatformModule: Module
