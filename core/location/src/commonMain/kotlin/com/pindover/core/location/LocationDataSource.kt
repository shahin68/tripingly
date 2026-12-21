package com.pindover.core.location

import com.pindover.core.common.error.DataError
import com.pindover.core.common.result.AppResult
import com.pindover.core.location.model.Coordinates
import kotlinx.coroutines.flow.Flow

/**
 * Platform-agnostic low-level data source interface for acquiring device coordinates.
 */
interface LocationDataSource {
    fun getLocationUpdatesStream(): Flow<AppResult<Coordinates, DataError.Location>>
}
