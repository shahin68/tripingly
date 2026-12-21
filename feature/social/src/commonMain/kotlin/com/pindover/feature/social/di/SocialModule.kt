package com.pindover.feature.social.di

import com.pindover.feature.social.presentation.appeal.AppealViewModel
import com.pindover.feature.social.presentation.explore.ExploreViewModel
import com.pindover.feature.social.presentation.explore.WhereViewModel
import com.pindover.feature.social.presentation.people.PeopleViewModel
import com.pindover.feature.social.presentation.profile.MyProfilePhotoViewModel
import com.pindover.feature.social.presentation.profile.ProfilePhotosViewModel
import com.pindover.feature.social.presentation.profile.ProfileSpotsViewModel
import com.pindover.feature.social.presentation.profile.ProfileViewModel
import com.pindover.feature.social.presentation.star.TrustStarViewModel
import org.koin.core.module.dsl.viewModel
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.module

val socialModule = module {
    viewModelOf(::ExploreViewModel)
    viewModelOf(::WhereViewModel)
    viewModelOf(::MyProfilePhotoViewModel)
    viewModelOf(::TrustStarViewModel)
    viewModel { params ->
        ProfileViewModel(
            username = params.getOrNull(),
            userRepository = get(),
            socialRepository = get(),
            tripRepository = get(),
            sessionRepository = get(),
        )
    }
    viewModel { params -> PeopleViewModel(list = params.get(), userRepository = get(), sessionRepository = get()) }
    viewModel { params -> ProfileSpotsViewModel(username = params.getOrNull(), spotRepository = get()) }
    viewModel { params -> ProfilePhotosViewModel(username = params.getOrNull(), photoRepository = get(), spotRepository = get()) }
    viewModel { params -> AppealViewModel(item = params.get(), spotRepository = get(), placeRepository = get()) }
}
