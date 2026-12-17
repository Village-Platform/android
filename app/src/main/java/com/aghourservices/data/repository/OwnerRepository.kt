package com.aghourservices.data.repository

import com.aghourservices.data.remote.AghourApi
import com.aghourservices.data.remote.ApiResult
import com.aghourservices.data.remote.ArticleDto
import com.aghourservices.data.remote.FirmDto
import com.aghourservices.data.remote.ListResponse
import com.aghourservices.data.remote.NotificationDto
import com.aghourservices.data.remote.safeApiCall
import kotlinx.serialization.json.Json

/** The signed-in user's own things: their firms and articles, notifications. */
class OwnerRepository(private val api: AghourApi, private val json: Json) {

    suspend fun myFirms(page: Int = 1, perPage: Int = 20): ApiResult<ListResponse<FirmDto>> =
        safeApiCall(json) { api.firms(mine = true, page = page, perPage = perPage) }

    /** The user's own articles in every review state, newest first. */
    suspend fun myArticles(page: Int = 1, perPage: Int = 20): ApiResult<ListResponse<ArticleDto>> =
        safeApiCall(json) { api.articles(mine = true, page = page, perPage = perPage) }

    suspend fun notifications(page: Int = 1, perPage: Int = 20): ApiResult<ListResponse<NotificationDto>> =
        safeApiCall(json) { api.notifications(page = page, perPage = perPage) }

    suspend fun markRead(id: Long): ApiResult<NotificationDto> =
        safeApiCall(json) { api.markNotificationRead(id).data }

    suspend fun markAllRead(): ApiResult<Unit> =
        safeApiCall(json) { api.markAllNotificationsRead(); Unit }
}
