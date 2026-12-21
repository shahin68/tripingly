package com.pindover.core.location

import com.pindover.core.common.coroutines.CoroutineDispatchers
import com.pindover.core.common.error.DataError
import com.pindover.core.common.result.AppResult
import com.pindover.core.location.LocationDataSource
import com.pindover.core.location.LocationRepository
import com.pindover.core.location.model.Coordinates
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOn

class LocationRepositoryImpl(
    private val locationDataSource: LocationDataSource,
    private val dispatchers: CoroutineDispatchers
) : LocationRepository {

    override fun getLocationStream(): Flow<AppResult<Coordinates, DataError.Location>> {
        return locationDataSource.getLocationUpdatesStream()
            .flowOn(dispatchers.io)
    }
}
