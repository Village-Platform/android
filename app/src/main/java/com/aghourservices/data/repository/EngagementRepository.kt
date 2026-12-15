package com.aghourservices.data.repository

import com.aghourservices.data.remote.AghourApi
import com.aghourservices.data.remote.ApiResult
import com.aghourservices.data.remote.ArticleDto
import com.aghourservices.data.remote.CommentDto
import com.aghourservices.data.remote.CommentRequest
import com.aghourservices.data.remote.FirmDto
import com.aghourservices.data.remote.ListResponse
import com.aghourservices.data.remote.ReactionRequest
import com.aghourservices.data.remote.ReactionStateDto
import com.aghourservices.data.remote.safeApiCall
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.serialization.json.Json

/** What a user can save to their favorites. Matches the server's Favorite::FAVORITABLE_TYPES. */
enum class FavoriteKind { Firm, Article, Listing }

/**
 * Favorites, reactions and comments. The server is the source of truth: every DTO carries
 * `is_favorite`, `my_reaction` and the counts. What the user changes in this run is kept here as
 * overrides, so a heart tapped on one screen shows on every other screen at once (optimistic, and
 * put back if the request fails). Cleared on sign-in / sign-out ([reset]).
 */
class EngagementRepository(private val api: AghourApi, private val json: Json) {

    private val _favorites = MutableStateFlow<Map<Pair<FavoriteKind, Long>, Boolean>>(emptyMap())
    /** Favorite changes made in this run, by kind and id. Read through [isFavorite]. */
    val favorites: StateFlow<Map<Pair<FavoriteKind, Long>, Boolean>> = _favorites.asStateFlow()

    private val _reactions = MutableStateFlow<Map<Long, ReactionStateDto>>(emptyMap())
    /** An article's reaction state after the user reacted in this run, by article id. */
    val reactions: StateFlow<Map<Long, ReactionStateDto>> = _reactions.asStateFlow()

    private val _commentCounts = MutableStateFlow<Map<Long, Int>>(emptyMap())
    /** An article's comment count after the user commented or deleted one in this run. */
    val commentCounts: StateFlow<Map<Long, Int>> = _commentCounts.asStateFlow()

    fun reset() {
        _favorites.value = emptyMap()
        _reactions.value = emptyMap()
        _commentCounts.value = emptyMap()
    }

    // ---- Favorites ----

    /** Saves or removes, optimistically: the override shows at once and is put back on failure. */
    suspend fun setFavorite(kind: FavoriteKind, id: Long, favorite: Boolean): ApiResult<Boolean> {
        val key = kind to id
        val before = _favorites.value[key]
        _favorites.update { it + (key to favorite) }
        val result = safeApiCall(json) {
            when (kind) {
                FavoriteKind.Firm -> if (favorite) api.favoriteFirm(id) else api.unfavoriteFirm(id)
                FavoriteKind.Article -> if (favorite) api.favoriteArticle(id) else api.unfavoriteArticle(id)
                FavoriteKind.Listing ->
                    return@safeApiCall (if (favorite) api.favoriteListing(id) else api.unfavoriteListing(id)).data.isFavorite
            }.data.isFavorite
        }
        when (result) {
            is ApiResult.Success -> _favorites.update { it + (key to result.data) }
            is ApiResult.Failure -> _favorites.update { if (before == null) it - key else it + (key to before) }
        }
        return result
    }

    suspend fun favoriteFirms(page: Int, perPage: Int = 20): ApiResult<ListResponse<FirmDto>> =
        safeApiCall(json) { api.favoriteFirms(page = page, perPage = perPage) }

    suspend fun favoriteArticles(page: Int, perPage: Int = 20): ApiResult<ListResponse<ArticleDto>> =
        safeApiCall(json) { api.favoriteArticles(page = page, perPage = perPage) }

    // ---- Reactions ----

    /** [kind] like / love / pray, or null to take the reaction back. */
    suspend fun react(articleId: Long, kind: String?): ApiResult<ReactionStateDto> =
        safeApiCall(json) {
            if (kind == null) api.unreact(articleId).data else api.react(articleId, ReactionRequest(kind)).data
        }.also { result ->
            if (result is ApiResult.Success) _reactions.update { it + (articleId to result.data) }
        }

    // ---- Comments ----

    suspend fun comments(articleId: Long, page: Int): ApiResult<ListResponse<CommentDto>> =
        safeApiCall(json) { api.articleComments(articleId, page) }

    suspend fun addComment(articleId: Long, body: String, countBefore: Int): ApiResult<CommentDto> =
        safeApiCall(json) { api.addArticleComment(articleId, CommentRequest(body)).data }.also { result ->
            if (result is ApiResult.Success) _commentCounts.update { it + (articleId to countBefore + 1) }
        }

    suspend fun editComment(articleId: Long, commentId: Long, body: String): ApiResult<CommentDto> =
        safeApiCall(json) { api.updateArticleComment(articleId, commentId, CommentRequest(body)).data }

    suspend fun deleteComment(articleId: Long, commentId: Long, countBefore: Int): ApiResult<Unit> =
        safeApiCall(json) { api.deleteArticleComment(articleId, commentId).orThrow() }.also { result ->
            if (result is ApiResult.Success) _commentCounts.update { it + (articleId to (countBefore - 1).coerceAtLeast(0)) }
        }
}

/** The favorite state to show: this run's change if any, else the server's. */
fun Map<Pair<FavoriteKind, Long>, Boolean>.isFavorite(kind: FavoriteKind, id: Long, server: Boolean): Boolean =
    this[kind to id] ?: server

/** An article with this run's reaction and comment changes applied. */
fun ArticleDto.withEngagement(
    reactions: Map<Long, ReactionStateDto>,
    commentCounts: Map<Long, Int>,
    favorites: Map<Pair<FavoriteKind, Long>, Boolean>,
): ArticleDto {
    val r = reactions[id]
    return copy(
        reactions = r?.reactions ?: this.reactions,
        reactionsCount = r?.reactionsCount ?: reactionsCount,
        myReaction = if (r != null) r.myReaction else myReaction,
        commentsCount = commentCounts[id] ?: commentsCount,
        isFavorite = favorites.isFavorite(FavoriteKind.Article, id, isFavorite),
    )
}
