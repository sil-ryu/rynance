package com.rynance.app.data.repo

import com.rynance.app.data.remote.ApiProvider
import com.rynance.app.data.remote.ApiResult
import com.rynance.app.data.remote.ErrorMapper
import com.rynance.app.data.remote.RynanceApi
import kotlinx.coroutines.CancellationException

abstract class BaseRepository(
    private val apiProvider: ApiProvider,
    private val errorMapper: ErrorMapper,
) {
    /** Runs [block] against the API, converting any failure into [ApiResult.Failure]. */
    protected suspend fun <T> call(block: suspend (RynanceApi) -> T): ApiResult<T> =
        try {
            ApiResult.Success(block(apiProvider.api()))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            ApiResult.Failure(errorMapper.map(e))
        }
}
