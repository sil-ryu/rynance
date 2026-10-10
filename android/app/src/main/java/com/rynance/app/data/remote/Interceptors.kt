package com.rynance.app.data.remote

import okhttp3.Interceptor
import okhttp3.Response

private fun isAuthEndpoint(path: String): Boolean = path.contains("/auth/")

/** Adds `Authorization: Bearer <token>` to every request except the auth endpoints. */
class AuthInterceptor(private val tokenProvider: () -> String?) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        if (isAuthEndpoint(request.url.encodedPath)) return chain.proceed(request)
        val token = tokenProvider()
        if (token.isNullOrBlank()) return chain.proceed(request)
        return chain.proceed(
            request.newBuilder().header("Authorization", "Bearer $token").build(),
        )
    }
}

/** Signals an expired/invalid session (401 on an authenticated endpoint). */
class UnauthorizedInterceptor(private val onUnauthorized: () -> Unit) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        val response = chain.proceed(request)
        if (response.code == 401 && !isAuthEndpoint(request.url.encodedPath)) {
            onUnauthorized()
        }
        return response
    }
}
