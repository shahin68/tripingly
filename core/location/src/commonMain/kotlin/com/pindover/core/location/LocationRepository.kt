package com.pindover.core.location

import com.pindover.core.common.error.DataError
import com.pindover.core.common.result.AppResult
import com.pindover.core.location.model.Coordinates
import kotlinx.coroutines.flow.Flow

interface LocationRepository {
    fun getLocationStream(): Flow<AppResult<Coordinates, DataError.Location>>
}