package com.pindover.core.location.di

import com.pindover.core.location.AndroidLocationDataSource
import com.pindover.core.location.LocationDataSource
import org.koin.core.module.Module
import org.koin.dsl.bind
import org.koin.dsl.module

internal actual val locationPlatformModule: Module = module {
    single { AndroidLocationDataSource(get()) } bind LocationDataSource::class
}
