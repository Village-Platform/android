package com.aghourservices.data.remote

import kotlinx.serialization.SerializationException
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive
import retrofit2.HttpException
import java.io.IOException

sealed interface ApiResult<out T> {
    data class Success<T>(val data: T) : ApiResult<T>
    data class Failure(
        val message: String,
        val code: String? = null,
        val httpStatus: Int? = null,
        /** Validation errors by field (the server's `details`), first message each, for forms that show them in place. */
        val fieldErrors: Map<String, String> = emptyMap(),
    ) : ApiResult<Nothing>
}

/**
 * Where [safeApiCall] sends failures that are bugs rather than bad luck (a response the DTOs can't
 * decode). Set once by AppContainer, so the data layer never depends on Crashlytics directly.
 */
object ApiErrorReporter {
    @Volatile var report: (Throwable) -> Unit = {}
}

private const val NETWORK_ERROR = "تعذّر الاتصال بالخادم. تأكد من الإنترنت وحاول مرة أخرى."
private const val UNEXPECTED_ERROR = "حدث خطأ غير متوقع. حاول مرة أخرى."

/**
 * Runs an API call and turns every failure into a readable Arabic message.
 * The server already sends Arabic messages in { "error": { "message", "details" } }.
 */
suspend fun <T> safeApiCall(json: Json, block: suspend () -> T): ApiResult<T> =
    try {
        ApiResult.Success(block())
    } catch (e: HttpException) {
        parseHttpError(json, e)
    } catch (e: IOException) {
        ApiResult.Failure(NETWORK_ERROR)
    } catch (e: SerializationException) {
        // Client and server disagree on a response shape: worth a non-fatal report.
        ApiErrorReporter.report(e)
        ApiResult.Failure(UNEXPECTED_ERROR)
    }

private fun parseHttpError(json: Json, e: HttpException): ApiResult.Failure {
    val raw = runCatching { e.response()?.errorBody()?.string() }.getOrNull()
    val body = raw?.let { runCatching { json.decodeFromString<ErrorEnvelope>(it).error }.getOrNull() }
        ?: return ApiResult.Failure(UNEXPECTED_ERROR, httpStatus = e.code())

    // Validation errors: the first message of each field (already full Arabic sentences from Rails).
    // Other codes put something else in details (a 400 names the bad parameter): keep their message.
    val details = if (body.code == "validation_failed") body.details.orEmpty() else emptyMap()
    val fieldErrors = details.mapNotNull { (field, value) ->
        val messages = if (value is JsonArray) value.toList() else listOf(value)
        messages.firstNotNullOfOrNull { (it as? JsonPrimitive)?.content }?.let { field to it }
    }.toMap()

    return ApiResult.Failure(fieldErrors.values.firstOrNull() ?: body.message, code = body.code, httpStatus = e.code(), fieldErrors = fieldErrors)
}
