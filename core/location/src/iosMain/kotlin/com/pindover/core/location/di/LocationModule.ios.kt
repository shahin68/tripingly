package com.pindover.core.location.di

import com.pindover.core.location.IosLocationDataSource
import com.pindover.core.location.LocationDataSource
import org.koin.core.module.Module
import org.koin.core.module.dsl.singleOf
import org.koin.dsl.bind
import org.koin.dsl.module

internal actual val locationPlatformModule: Module = module {
    singleOf(::IosLocationDataSource) bind LocationDataSource::class
}
