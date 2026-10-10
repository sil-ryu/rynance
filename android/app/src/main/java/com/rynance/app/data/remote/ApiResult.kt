package com.rynance.app.data.remote

/** Outcome of an API call. Failures carry a user-readable message. */
sealed interface ApiResult<out T> {
    data class Success<T>(val data: T) : ApiResult<T>
    data class Failure(val error: ApiError) : ApiResult<Nothing>
}

/** Server codes from the error envelope, plus client-side NETWORK / PARSE / UNKNOWN. */
enum class ApiErrorCode {
    UNAUTHORIZED,
    NOT_FOUND,
    VALIDATION,
    CONFLICT,
    RULE_VIOLATION,
    INTERNAL,
    NETWORK,
    PARSE,
    UNKNOWN;

    companion object {
        fun fromWire(raw: String?): ApiErrorCode? = entries.firstOrNull { it.name == raw }

        fun fromHttpStatus(status: Int): ApiErrorCode = when (status) {
            400 -> VALIDATION
            401 -> UNAUTHORIZED
            404 -> NOT_FOUND
            409 -> CONFLICT
            422 -> RULE_VIOLATION
            in 500..599 -> INTERNAL
            else -> UNKNOWN
        }
    }
}

data class ApiError(
    val code: ApiErrorCode,
    val message: String,
    val httpStatus: Int? = null,
) {
    val isRuleViolation: Boolean get() = code == ApiErrorCode.RULE_VIOLATION
}

class ApiException(val error: ApiError) : Exception(error.message)

inline fun <T, R> ApiResult<T>.map(transform: (T) -> R): ApiResult<R> = when (this) {
    is ApiResult.Success -> ApiResult.Success(transform(data))
    is ApiResult.Failure -> this
}

fun <T> ApiResult<T>.getOrNull(): T? = (this as? ApiResult.Success<T>)?.data

fun <T> ApiResult<T>.errorOrNull(): ApiError? = (this as? ApiResult.Failure)?.error

fun <T> ApiResult<T>.getOrThrow(): T = when (this) {
    is ApiResult.Success -> data
    is ApiResult.Failure -> throw ApiException(error)
}
