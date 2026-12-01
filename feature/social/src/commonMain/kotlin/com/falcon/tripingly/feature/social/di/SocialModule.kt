package com.falcon.tripingly.feature.social.di

import com.falcon.tripingly.core.common.di.ApplicationScope
import com.falcon.tripingly.core.data.account.LocalDataCleaner
import com.falcon.tripingly.feature.social.presentation.appeal.AppealViewModel
import com.falcon.tripingly.feature.social.presentation.explore.ExploreViewModel
import com.falcon.tripingly.feature.social.presentation.nearme.NearMe
import com.falcon.tripingly.feature.social.presentation.search.SearchViewModel
import com.falcon.tripingly.feature.social.presentation.people.PeopleViewModel
import com.falcon.tripingly.feature.social.presentation.profile.MyProfilePhotoViewModel
import com.falcon.tripingly.feature.social.presentation.profile.ProfileSpotsViewModel
import com.falcon.tripingly.feature.social.presentation.profile.ProfileViewModel
import org.koin.core.module.dsl.viewModel
import org.koin.core.module.dsl.viewModelOf
import org.koin.core.qualifier.named
import org.koin.dsl.module

val socialModule = module {
    // One Near me for the Explore and Search tabs, for as long as the app runs; it goes off at sign-out.
    single { NearMe(getCurrentLocation = get(), scope = get(ApplicationScope)) }
    single(named("nearMe")) {
        val nearMe = get<NearMe>()
        LocalDataCleaner { nearMe.turnOff() }
    }
    viewModelOf(::ExploreViewModel)
    viewModelOf(::SearchViewModel)
    viewModelOf(::MyProfilePhotoViewModel)
    viewModel { params ->
        ProfileViewModel(
            username = params.getOrNull(),
            userRepository = get(),
            socialRepository = get(),
            tripRepository = get(),
            sessionRepository = get(),
        )
    }
    viewModel { params -> PeopleViewModel(list = params.get(), userRepository = get()) }
    viewModel { params -> ProfileSpotsViewModel(username = params.getOrNull(), spotRepository = get(), tipRepository = get()) }
    viewModel { params -> AppealViewModel(placeId = params.get(), spotRepository = get(), placeRepository = get()) }
}
