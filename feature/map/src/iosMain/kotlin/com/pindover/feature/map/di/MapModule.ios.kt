package com.pindover.feature.map.di

import com.pindover.core.data.account.SignedInStart
import com.pindover.feature.map.presentation.component.GoogleMapListener
import com.pindover.feature.map.presentation.component.GoogleMapsSdk
import org.koin.core.module.Module
import org.koin.core.qualifier.named
import org.koin.dsl.module
import platform.darwin.dispatch_async
import platform.darwin.dispatch_get_main_queue

internal actual val mapPlatformModule: Module = module {
    single(named("mapWarmUp")) {
        // Apple's map, without the Google key, needs no warm-up.
        val googleMaps = getOrNull<GoogleMapsSdk>()
        SignedInStart {
            // After the current frame: making the first map takes the main thread for a moment.
            // Without a Map ID: this map is never shown, and Google bills each one that has one.
            if (googleMaps != null) dispatch_async(dispatch_get_main_queue()) { googleMaps.createMap(null, NoListener) }
        }
    }
}

/** The warm-up map is never shown, so nothing happens on it. */
private object NoListener : GoogleMapListener {
    override fun onCameraIdle(latitude: Double, longitude: Double, zoom: Float, south: Double, west: Double, north: Double, east: Double) = Unit
    override fun onGestureStart() = Unit
    override fun onCameraChange(zoom: Float, south: Double, west: Double, north: Double, east: Double) = Unit
    override fun onTap(latitude: Double, longitude: Double) = Unit
    override fun onLongPress(latitude: Double, longitude: Double, x: Double, y: Double) = false
    override fun onMarkerTap(key: String) = Unit
    override fun onPinTap(x: Double, y: Double) = false
    override fun onPinHoldMove(x: Double, y: Double) = Unit
    override fun onPinHoldEnd() = Unit
    override fun onBearingChange(bearing: Double) = Unit
}
