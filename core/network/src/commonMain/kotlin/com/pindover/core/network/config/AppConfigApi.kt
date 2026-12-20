package com.pindover.core.network.config

import com.pindover.core.common.error.DataError
import com.pindover.core.common.result.AppResult
import com.pindover.core.network.model.AppConfigDto
import de.jensklingenberg.ktorfit.http.GET

/** Settings the server sends to steer the app. */
interface AppConfigApi {
    /** Public; read once per launch. */
    @GET("app-config")
    suspend fun appConfig(): AppResult<AppConfigDto, DataError.Network>
}
