package com.pindover.feature.notifications.di

import com.pindover.feature.notifications.presentation.NotificationCenterViewModel
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.module

val notificationsModule = module {
    viewModelOf(::NotificationCenterViewModel)
}
