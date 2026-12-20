package com.pindover.core.database.di

import com.pindover.core.database.PindoverDatabase
import org.koin.core.module.Module
import org.koin.dsl.module

val databaseModule = module {
    includes(databasePlatformModule)
    single { get<PindoverDatabase>().tripDao() }
}

internal expect val databasePlatformModule: Module

internal const val DATABASE_NAME = "pindover.db"
