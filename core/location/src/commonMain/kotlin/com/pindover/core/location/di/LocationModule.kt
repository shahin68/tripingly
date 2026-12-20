package com.pindover.core.location.di

import com.pindover.core.location.GetCurrentLocationUseCase
import com.pindover.core.location.LocationRepository
import com.pindover.core.location.LocationRepositoryImpl
import org.koin.core.module.Module
import org.koin.core.module.dsl.factoryOf
import org.koin.core.module.dsl.singleOf
import org.koin.dsl.bind
import org.koin.dsl.module

val locationModule = module {
    includes(locationPlatformModule)
    singleOf(::LocationRepositoryImpl) bind LocationRepository::class
    factoryOf(::GetCurrentLocationUseCase)
}

/** Binds the platform's [com.pindover.core.location.LocationDataSource]. */
internal expect val locationPlatformModule: Module
