package com.aghourservices.data.remote

import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.Buffer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.HttpException
import retrofit2.Response

class ApiResultTest {

    private val json = Json { ignoreUnknownKeys = true }

    private fun failing(status: Int, body: String): ApiResult.Failure = runBlocking {
        safeApiCall(json) {
            throw HttpException(Response.error<Unit>(status, body.toResponseBody("application/json".toMediaType())))
        } as ApiResult.Failure
    }

    @Test
    fun keepsEveryFieldErrorOfAValidationFailure() {
        val failure = failing(
            422,
            """{"error":{"code":"validation_failed","message":"البيانات المدخلة غير صحيحة.",
               "details":{"title":["محتوى العنوان أقصر من اللّازم"],"images":["لازم تضيف صورة واحدة على الأقل"]}}}""",
        )

        assertEquals("validation_failed", failure.code)
        assertEquals(mapOf("title" to "محتوى العنوان أقصر من اللّازم", "images" to "لازم تضيف صورة واحدة على الأقل"), failure.fieldErrors)
        assertEquals("محتوى العنوان أقصر من اللّازم", failure.message)
    }

    @Test
    fun keepsTheMessageOfOtherErrors() {
        val badRequest = failing(400, """{"error":{"code":"bad_request","message":"بيانات ناقصة أو غير صحيحة.","details":{"param":"images"}}}""")
        assertEquals("بيانات ناقصة أو غير صحيحة.", badRequest.message)
        assertTrue(badRequest.fieldErrors.isEmpty())

        val limit = failing(403, """{"error":{"code":"listing_limit_reached","message":"وصلت للحد الأقصى ٥ إعلانات. بيع أو امسح إعلان الأول."}}""")
        assertEquals("listing_limit_reached", limit.code)
        assertEquals(403, limit.httpStatus)
        assertEquals("وصلت للحد الأقصى ٥ إعلانات. بيع أو امسح إعلان الأول.", limit.message)
    }

    @Test
    fun reportsUploadProgressAcrossBodies() {
        val seen = mutableListOf<Float>()
        val progress = UploadProgress(total = 10) { seen += it }
        val first = CountingRequestBody(ByteArray(4).toRequestBody(), progress)
        val second = CountingRequestBody(ByteArray(6).toRequestBody(), progress)

        first.writeTo(Buffer())
        second.writeTo(Buffer())
        second.writeTo(Buffer()) // a retry writes again

        assertEquals(0.4f, seen.first(), 0.001f)
        assertEquals(1f, seen.last(), 0.001f)
        assertTrue(seen.all { it <= 1f })
    }
}
