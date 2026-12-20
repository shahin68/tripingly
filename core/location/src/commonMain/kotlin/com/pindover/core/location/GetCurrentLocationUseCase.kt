package com.pindover.core.location

import com.pindover.core.common.error.DataError
import com.pindover.core.common.result.AppResult
import com.pindover.core.location.LocationRepository
import com.pindover.core.location.model.Coordinates
import kotlinx.coroutines.flow.Flow

class GetCurrentLocationUseCase(
    private val locationRepository: LocationRepository
) {
    operator fun invoke(): Flow<AppResult<Coordinates, DataError.Location>> {
        return locationRepository.getLocationStream()
    }
}
