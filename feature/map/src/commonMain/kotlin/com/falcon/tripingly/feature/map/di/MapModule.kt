package com.falcon.tripingly.feature.map.di

import com.falcon.tripingly.core.common.coroutines.CoroutineDispatchers
import com.falcon.tripingly.feature.map.presentation.comments.StopCommentsViewModel
import com.falcon.tripingly.feature.map.presentation.map.MapViewModel
import com.falcon.tripingly.feature.map.presentation.photos.PhotosViewModel
import com.falcon.tripingly.feature.map.presentation.spot.SpotMapViewModel
import com.falcon.tripingly.feature.map.presentation.spotlight.SpotlightViewModel
import org.koin.core.module.Module
import org.koin.core.module.dsl.viewModel
import com.falcon.tripingly.feature.map.presentation.spot.SpotTripsViewModel
import org.koin.dsl.module

val mapModule = module {
    includes(mapPlatformModule)
    viewModel { params ->
        MapViewModel(
            tripId = params[0],
            stopId = params[1],
            showMembers = params[2],
            showComments = params[3],
            keptCamera = params[4],
            tripRepository = get(),
            markerRepository = get(),
            placeRepository = get(),
            spotRepository = get(),
            routeRepository = get(),
            socialRepository = get(),
            appConfigRepository = get(),
            mapViews = get(),
            sessionRepository = get(),
            proRepository = get(),
            getCurrentLocationUseCase = get(),
            newActivityRepository = get(),
            photoRepository = get(),
            computation = get<CoroutineDispatchers>().default,
        )
    }
    viewModel { params ->
        SpotMapViewModel(
            placeId = params[0],
            showComments = params.getOrNull<Boolean>() ?: false,
            placeRepository = get(),
            socialRepository = get(),
            spotRepository = get(),
            tripRepository = get(),
            markerRepository = get(),
            routeRepository = get(),
            appConfigRepository = get(),
            sessionRepository = get(),
            proRepository = get(),
            getCurrentLocationUseCase = get(),
            photoRepository = get(),
            computation = get<CoroutineDispatchers>().default,
        )
    }
    viewModel { params ->
        SpotlightViewModel(
            keptCamera = params[0],
            placeRepository = get(),
            socialRepository = get(),
            spotRepository = get(),
            tripRepository = get(),
            markerRepository = get(),
            routeRepository = get(),
            appConfigRepository = get(),
            sessionRepository = get(),
            proRepository = get(),
            getCurrentLocationUseCase = get(),
            photoRepository = get(),
            computation = get<CoroutineDispatchers>().default,
        )
    }
    viewModel { params -> PhotosViewModel(owner = params.get(), photoRepository = get(), socialRepository = get(), sessionRepository = get()) }
    viewModel { params -> SpotTripsViewModel(placeId = params[0], tripId = params[1], spotRepository = get(), socialRepository = get()) }
    viewModel { params -> StopCommentsViewModel(target = params[0], mentionable = params[1], socialRepository = get(), userRepository = get(), sessionRepository = get(), spotRepository = get()) }
}

/**
 * The map's warm-up, a `SignedInStart`: once the signed-in app is idle, one native map is made and dropped, so the SDK
 * has loaded its code, renderer and style before the first trip opens and that map is made as fast as any later one.
 */
internal expect val mapPlatformModule: Module
