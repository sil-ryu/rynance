package com.rynance.app.data.remote

import com.rynance.app.data.remote.dto.ErrorEnvelope
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import retrofit2.HttpException
import java.io.IOException
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException

/** Turns exceptions and the `{ error: { code, message } }` envelope into [ApiError]s. */
class ErrorMapper(private val json: Json) {

    fun map(t: Throwable): ApiError = when (t) {
        is ApiException -> t.error
        is HttpException -> fromHttp(t.code(), readErrorBody(t))
        is SocketTimeoutException -> ApiError(
            ApiErrorCode.NETWORK,
            "The server took too long to answer. Try again in a moment.",
        )
        is UnknownHostException, is ConnectException -> ApiError(
            ApiErrorCode.NETWORK,
            "Can't reach the Rynance server. Check your connection or the server address.",
        )
        is IOException -> ApiError(
            ApiErrorCode.NETWORK,
            "Network error. Check your connection and try again.",
        )
        is SerializationException -> ApiError(
            ApiErrorCode.PARSE,
            "The server sent a response this app doesn't understand.",
        )
        else -> ApiError(ApiErrorCode.UNKNOWN, t.message ?: "Something went wrong.")
    }

    fun fromHttp(status: Int, body: String?): ApiError {
        val envelope = body
            ?.takeIf { it.isNotBlank() }
            ?.let { runCatching { json.decodeFromString(ErrorEnvelope.serializer(), it) }.getOrNull() }
        val code = ApiErrorCode.fromWire(envelope?.error?.code) ?: ApiErrorCode.fromHttpStatus(status)
        val message = envelope?.error?.message?.takeIf { it.isNotBlank() } ?: defaultMessage(code)
        return ApiError(code, message, status)
    }

    private fun readErrorBody(e: HttpException): String? =
        runCatching { e.response()?.errorBody()?.string() }.getOrNull()

    companion object {
        fun defaultMessage(code: ApiErrorCode): String = when (code) {
            ApiErrorCode.UNAUTHORIZED -> "Your session has ended. Please sign in again."
            ApiErrorCode.NOT_FOUND -> "That item no longer exists."
            ApiErrorCode.VALIDATION -> "Some of the values aren't valid."
            ApiErrorCode.CONFLICT -> "That conflicts with something that already exists."
            ApiErrorCode.RULE_VIOLATION -> "The vault rules don't allow this right now."
            ApiErrorCode.INTERNAL -> "The server hit an error. Try again later."
            ApiErrorCode.NETWORK -> "Network error. Check your connection and try again."
            ApiErrorCode.PARSE -> "The server sent a response this app doesn't understand."
            ApiErrorCode.UNKNOWN -> "Something went wrong."
        }
    }
}
