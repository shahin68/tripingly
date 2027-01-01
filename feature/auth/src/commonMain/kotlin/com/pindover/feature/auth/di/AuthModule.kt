package com.pindover.feature.auth.di

import com.pindover.core.network.AppLanguage
import com.pindover.feature.auth.presentation.gate.AuthGateViewModel
import com.pindover.feature.auth.presentation.onboarding.OnboardingViewModel
import com.pindover.feature.auth.presentation.signin.SignInViewModel
import com.pindover.feature.auth.presentation.suspended.SuspendedViewModel
import kotlin.time.Clock
import kotlinx.datetime.TimeZoneContext
import kotlinx.datetime.todayIn
import org.koin.core.module.Module
import org.koin.core.module.dsl.viewModel
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.module

val authModule = module {
    includes(authPlatformModule)
    viewModelOf(::AuthGateViewModel)
    viewModelOf(::SignInViewModel)
    viewModel { params -> SuspendedViewModel(suspension = params.get(), spotRepository = get()) }
    viewModel {
        OnboardingViewModel(
            sessionRepository = get(),
            accountRepository = get(),
            today = { Clock.System.todayIn(TimeZoneContext.System.currentTimeZone()) },
            languageTag = get<AppLanguage>()::tag,
        )
    }
}

/** Binds the platform's [com.pindover.core.data.account.SocialSignIn]. */
internal expect val authPlatformModule: Module
