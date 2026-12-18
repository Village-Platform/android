package com.aghourservices.data.repository

import com.aghourservices.data.analytics.AnalyticsEvent
import com.aghourservices.data.analytics.AnalyticsEvent.Action
import com.aghourservices.data.analytics.AnalyticsEvent.Entity
import com.aghourservices.data.analytics.AnalyticsService
import com.aghourservices.data.remote.AghourApi
import com.aghourservices.data.remote.ApiResult
import com.aghourservices.data.remote.ArticleDto
import com.aghourservices.data.remote.FirmDto
import com.aghourservices.data.remote.safeApiCall
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.toRequestBody
import retrofit2.HttpException
import retrofit2.Response

/**
 * Firm fields from the form. Blank text is sent as null so a field can be cleared.
 * No status: the server sets it (review), and moderation happens in the dashboard.
 */
data class FirmInput(
    val categoryId: Long,
    val name: String,
    val description: String,
    val phone: String,
    val whatsapp: String,
    val address: String,
    val latitude: Double?,
    val longitude: Double?,
    val workingHours: String,
    /** The weekly hours; sends only what changed (see [FirmHoursDraft.writeTo]). */
    val hours: FirmHoursDraft = FirmHoursDraft(),
)

/** [publishedAt] null = not sent: the server keeps the article's date (or sets it on approval). */
data class ArticleInput(val title: String, val body: String, val kind: String, val publishedAt: String?)

/**
 * End users' writes: their own firms and articles. Moderation and categories are managed in the
 * dashboard. The server's policies decide what is allowed; this class only sends.
 * [changes] goes up after every successful write, so any screen showing server data can reload.
 */
class AdminRepository(
    private val api: AghourApi,
    private val json: Json,
    private val analytics: AnalyticsService,
) {

    private val _changes = MutableStateFlow(0)
    val changes: StateFlow<Int> = _changes.asStateFlow()

    // ---- Firms ----

    suspend fun createFirm(input: FirmInput): ApiResult<FirmDto> =
        write(Entity.Firm, Action.Create) { api.createFirm(input.toBody()).data }

    suspend fun updateFirm(id: Long, input: FirmInput): ApiResult<FirmDto> =
        write(Entity.Firm, Action.Update) { api.updateFirm(id, input.toBody()).data }

    suspend fun deleteFirm(id: Long): ApiResult<Unit> =
        write(Entity.Firm, Action.Delete) { api.deleteFirm(id).orThrow() }

    suspend fun addFirmAttachment(id: Long, jpeg: ByteArray): ApiResult<FirmDto> =
        write(Entity.Firm, Action.Update) { api.addFirmAttachment(id, jpeg.imagePart()).data }

    suspend fun deleteFirmAttachment(id: Long, attachmentId: Long): ApiResult<FirmDto> =
        write(Entity.Firm, Action.Update) { api.deleteFirmAttachment(id, attachmentId).data }

    // ---- Articles ----

    suspend fun createArticle(input: ArticleInput): ApiResult<ArticleDto> =
        write(Entity.Article, Action.Create) { api.createArticle(input.toBody()).data }

    suspend fun updateArticle(id: Long, input: ArticleInput): ApiResult<ArticleDto> =
        write(Entity.Article, Action.Update) { api.updateArticle(id, input.toBody()).data }

    suspend fun deleteArticle(id: Long): ApiResult<Unit> =
        write(Entity.Article, Action.Delete) { api.deleteArticle(id).orThrow() }

    suspend fun addArticleAttachment(id: Long, jpeg: ByteArray): ApiResult<ArticleDto> =
        write(Entity.Article, Action.Update) { api.addArticleAttachment(id, jpeg.imagePart()).data }

    suspend fun deleteArticleAttachment(id: Long, attachmentId: Long): ApiResult<ArticleDto> =
        write(Entity.Article, Action.Update) { api.deleteArticleAttachment(id, attachmentId).data }

    /** Runs a write; on success tells the screens to reload and records it for analytics. */
    private suspend fun <T> write(
        entity: Entity,
        action: Action,
        block: suspend () -> T,
    ): ApiResult<T> =
        safeApiCall(json, block).also {
            if (it is ApiResult.Success) {
                _changes.update { n -> n + 1 }
                analytics.log(AnalyticsEvent.ManageContent(entity, action))
            }
        }
}

private fun FirmInput.toBody(): JsonObject = buildJsonObject {
    put(
        "firm",
        buildJsonObject {
            put("category_id", categoryId)
            put("name", name.trim())
            put("description", description.trim().ifEmpty { null })
            put("phone", phone.trim().ifEmpty { null })
            put("whatsapp", whatsapp.trim().ifEmpty { null })
            put("address", address.trim().ifEmpty { null })
            put("latitude", latitude)
            put("longitude", longitude)
            put("working_hours", workingHours.trim().ifEmpty { null })
            hours.writeTo(this)
        },
    )
}

private fun ArticleInput.toBody(): JsonObject = buildJsonObject {
    put(
        "article",
        buildJsonObject {
            put("title", title.trim())
            put("body", body.trim())
            put("kind", kind)
            publishedAt?.let { put("published_at", it) }
        },
    )
}

/**
 * One picked image (already scaled down and re-encoded by loadPhotoForUpload): WebP on Android 11+,
 * JPEG before. The type is read from the bytes so the label always matches what is sent.
 */
internal fun ByteArray.imagePart(name: String = "file"): MultipartBody.Part {
    val webp = size >= 12 && String(copyOfRange(0, 4), Charsets.US_ASCII) == "RIFF" &&
        String(copyOfRange(8, 12), Charsets.US_ASCII) == "WEBP"
    val (fileName, type) = if (webp) "image.webp" to "image/webp" else "image.jpg" to "image/jpeg"
    return MultipartBody.Part.createFormData(name, fileName, toRequestBody(type.toMediaType()))
}

/** Turns a non-2xx Response into the HttpException that safeApiCall knows how to read. */
internal fun Response<Unit>.orThrow() {
    if (!isSuccessful) throw HttpException(this)
}
