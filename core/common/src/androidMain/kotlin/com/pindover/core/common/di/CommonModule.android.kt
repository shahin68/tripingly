package com.pindover.core.common.di

import com.pindover.core.common.util.AndroidShareManager
import com.pindover.core.common.util.ShareManager
import org.koin.core.module.Module
import org.koin.dsl.module

internal actual val commonPlatformModule: Module = module {
    single<ShareManager> { AndroidShareManager(get()) }
}
