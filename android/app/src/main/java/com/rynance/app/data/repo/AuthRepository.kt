package com.rynance.app.data.repo

import com.rynance.app.data.prefs.UserPreferences
import com.rynance.app.data.remote.ApiProvider
import com.rynance.app.data.remote.ApiResult
import com.rynance.app.data.remote.ErrorMapper
import com.rynance.app.data.remote.dto.LoginRequest
import com.rynance.app.data.remote.dto.RegisterRequest
import com.rynance.app.data.remote.dto.UserDto

class AuthRepository(
    apiProvider: ApiProvider,
    errorMapper: ErrorMapper,
    private val prefs: UserPreferences,
) : BaseRepository(apiProvider, errorMapper) {

    suspend fun login(email: String, password: String): ApiResult<UserDto> {
        val result = call { it.login(LoginRequest(email.trim(), password)) }
        if (result is ApiResult.Success) prefs.saveSession(result.data.token, result.data.user.name)
        return when (result) {
            is ApiResult.Success -> ApiResult.Success(result.data.user)
            is ApiResult.Failure -> result
        }
    }

    suspend fun register(
        email: String,
        password: String,
        name: String,
        occupation: String?,
    ): ApiResult<UserDto> {
        val body = RegisterRequest(
            email = email.trim(),
            password = password,
            name = name.trim(),
            occupation = occupation?.trim()?.takeIf { it.isNotEmpty() },
        )
        val result = call { it.register(body) }
        if (result is ApiResult.Success) prefs.saveSession(result.data.token, result.data.user.name)
        return when (result) {
            is ApiResult.Success -> ApiResult.Success(result.data.user)
            is ApiResult.Failure -> result
        }
    }

    suspend fun checkHealth(): ApiResult<String> = when (val r = call { it.health() }) {
        is ApiResult.Success -> ApiResult.Success(r.data.version ?: "unknown")
        is ApiResult.Failure -> r
    }

    suspend fun logout() = prefs.clearSession()
}
