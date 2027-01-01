package com.pindover.feature.paywall.di

import com.pindover.core.network.AppLanguage
import com.pindover.feature.paywall.presentation.PaywallViewModel
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module

val paywallModule = module {
    viewModel {
        PaywallViewModel(
            proRepository = get(),
            accountRepository = get(),
            languageTag = get<AppLanguage>()::tag,
        )
    }
}
