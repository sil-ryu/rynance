package com.rynance.app.domain.model

import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

/** Normalizes a user-typed server address into a Retrofit base URL ending in `/api/v1/`. */
object BaseUrl {
    private const val API_PATH = "api/v1/"

    /**
     * "192.168.1.20:3000"                -> "http://192.168.1.20:3000/api/v1/"
     * "http://10.0.2.2:3000/api/v1"      -> "http://10.0.2.2:3000/api/v1/"
     * "https://x.example.com/"           -> "https://x.example.com/api/v1/"
     * Returns null when the result is not a valid http(s) URL.
     */
    fun normalize(raw: String?): String? {
        var s = raw?.trim().orEmpty()
        if (s.isEmpty()) return null
        if (!s.startsWith("http://", ignoreCase = true) && !s.startsWith("https://", ignoreCase = true)) {
            s = "http://$s"
        }
        if (!s.endsWith("/")) s += "/"
        if (!s.endsWith(API_PATH)) s += API_PATH
        val url = s.toHttpUrlOrNull() ?: return null
        return url.toString()
    }
}
