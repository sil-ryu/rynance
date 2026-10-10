package com.rynance.app.data.remote

import com.rynance.app.domain.model.BaseUrl
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory

/**
 * Builds (and caches) the Retrofit API for the currently configured base URL, so the server
 * address can be changed at runtime from Codex (e.g. a LAN IP for a physical phone).
 */
class ApiProvider(
    private val client: OkHttpClient,
    private val json: Json,
    private val baseUrl: Flow<String>,
    private val fallbackBaseUrl: String,
) {
    private data class Cached(val url: String, val api: RynanceApi)

    @Volatile
    private var cached: Cached? = null

    suspend fun api(): RynanceApi {
        val url = BaseUrl.normalize(baseUrl.first())
            ?: BaseUrl.normalize(fallbackBaseUrl)
            ?: fallbackBaseUrl
        cached?.let { if (it.url == url) return it.api }
        val api = Retrofit.Builder()
            .baseUrl(url)
            .client(client)
            .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
            .build()
            .create(RynanceApi::class.java)
        cached = Cached(url, api)
        return api
    }
}
