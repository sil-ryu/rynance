@file:OptIn(ExperimentalSerializationApi::class)

package com.rynance.app

import android.content.Context
import com.rynance.app.data.prefs.UserPreferences
import com.rynance.app.data.remote.ApiProvider
import com.rynance.app.data.remote.AuthInterceptor
import com.rynance.app.data.remote.ErrorMapper
import com.rynance.app.data.remote.UnauthorizedInterceptor
import com.rynance.app.data.repo.AuthRepository
import com.rynance.app.data.repo.FinanceRepository
import com.rynance.app.data.repo.SettingsRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import java.util.concurrent.TimeUnit

enum class AuthState { Loading, LoggedOut, LoggedIn }

/** Manual dependency container, created once in [RynanceApp]. */
class AppContainer(context: Context) {

    val appContext: Context = context.applicationContext

    /** Lives as long as the process; used for fire-and-forget work like clearing a dead session. */
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    val json: Json = Json {
        ignoreUnknownKeys = true
        explicitNulls = false
        coerceInputValues = true
    }

    val prefs = UserPreferences(appContext, BuildConfig.API_BASE_URL)

    private val okHttpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        // Runs on OkHttp's background threads; DataStore serves the cached value after first read.
        .addInterceptor(AuthInterceptor { runBlocking { prefs.currentToken() } })
        .addInterceptor(UnauthorizedInterceptor { appScope.launch { prefs.clearSession() } })
        .apply {
            if (BuildConfig.DEBUG) {
                addInterceptor(
                    HttpLoggingInterceptor().apply {
                        level = HttpLoggingInterceptor.Level.BODY
                        redactHeader("Authorization")
                    },
                )
            }
        }
        .build()

    val errorMapper = ErrorMapper(json)

    private val apiProvider = ApiProvider(
        client = okHttpClient,
        json = json,
        baseUrl = prefs.effectiveBaseUrl,
        fallbackBaseUrl = BuildConfig.API_BASE_URL,
    )

    val authRepository = AuthRepository(apiProvider, errorMapper, prefs)
    val financeRepository = FinanceRepository(apiProvider, errorMapper)
    val settingsRepository = SettingsRepository(apiProvider, errorMapper)

    val authState: StateFlow<AuthState> = prefs.token
        .map { if (it.isNullOrBlank()) AuthState.LoggedOut else AuthState.LoggedIn }
        .stateIn(appScope, SharingStarted.Eagerly, AuthState.Loading)
}
