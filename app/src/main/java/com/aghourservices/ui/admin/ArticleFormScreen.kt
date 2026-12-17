package com.aghourservices.ui.admin

import android.widget.Toast
import androidx.compose.foundation.layout.Row
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.aghourservices.R
import com.aghourservices.data.remote.ApiResult
import com.aghourservices.data.repository.AdminRepository
import com.aghourservices.data.repository.ArticleInput
import com.aghourservices.data.repository.CatalogRepository
import com.aghourservices.ui.components.AttachmentsDraft
import com.aghourservices.ui.components.AttachmentsEditor
import com.aghourservices.ui.components.FormField
import com.aghourservices.ui.components.applyAttachments
import com.aghourservices.ui.components.MutedText
import com.aghourservices.ui.components.Segmented
import com.aghourservices.ui.components.SubmissionSentScreen
import com.aghourservices.ui.components.appContainer
import com.aghourservices.ui.components.kindLabel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.OffsetDateTime

/** Article kinds the server accepts (Article#kind). */
/** What a post can be: news or a death notice (older `article` / `announcement` posts edit as news). */
private val ArticleKinds = listOf("news", "deaths")

data class ArticleFormUiState(
    val loading: Boolean = false,
    val loadError: String? = null,
    val title: String = "",
    val body: String = "",
    val kind: String = "news",
    /** The loaded article's publish date (edit only): picks the review note. Never sent on an edit. */
    val publishedAt: String? = null,
    /** The loaded article's review state (edit only): picks the review note. */
    val reviewStatus: String? = null,
    /** Images: sent after the article itself is saved (one request each). */
    val attachments: AttachmentsDraft = AttachmentsDraft(),
    val imageError: Int? = null,
    val titleError: Int? = null,
    val bodyError: Int? = null,
    val submitting: Boolean = false,
    val error: String? = null,
    val savedId: Long? = null,
    val sentForReview: Boolean = false,
)

/**
 * Create ([articleId] null) or edit the user's own article, in any review state. The server decides
 * the review state: an edit of an approved or rejected article goes back to review.
 */
class ArticleFormViewModel(
    private val catalog: CatalogRepository,
    private val admin: AdminRepository,
    private val articleId: Long?,
    /** A new article's kind, picked before the form opened (the add sheet); the user can still change it. */
    initialKind: String? = null,
) : ViewModel() {
    private val _state = MutableStateFlow(
        ArticleFormUiState(loading = articleId != null, kind = initialKind?.takeIf { it in ArticleKinds } ?: "news"),
    )
    val state: StateFlow<ArticleFormUiState> = _state.asStateFlow()

    /** The article on the server: set after a create, so a retry after a failed upload edits it instead. */
    private var savedArticleId: Long? = articleId

    init {
        if (articleId != null) load()
    }

    fun load() {
        val id = articleId ?: return
        _state.update { it.copy(loading = true, loadError = null) }
        viewModelScope.launch {
            when (val r = catalog.article(id)) {
                is ApiResult.Success -> _state.update {
                    it.copy(
                        loading = false,
                        title = r.data.title,
                        body = r.data.body,
                        kind = r.data.kind,
                        publishedAt = r.data.publishedAt,
                        attachments = AttachmentsDraft(existing = r.data.attachments),
                        reviewStatus = r.data.reviewStatus,
                    )
                }
                is ApiResult.Failure -> _state.update { it.copy(loading = false, loadError = r.message) }
            }
        }
    }

    fun update(transform: ArticleFormUiState.() -> ArticleFormUiState) =
        _state.update { it.transform().copy(error = null, titleError = null, bodyError = null, imageError = null) }

    fun onImagesUnreadable() = _state.update { it.copy(imageError = R.string.error_image_unreadable) }

    /** "Add another" on the sent screen: an empty form, keeping the kind just used. */
    fun startOver() {
        savedArticleId = null
        _state.update { ArticleFormUiState(kind = it.kind) }
    }

    fun submit() {
        val s = _state.value
        if (s.submitting) return
        // The title is optional: the feed leads with the text when there is none.
        val titleError: Int? = null
        val bodyError = if (s.body.isBlank()) R.string.error_required else null
        if (titleError != null || bodyError != null) {
            _state.update { it.copy(titleError = titleError, bodyError = bodyError) }
            return
        }
        // Users don't pick a status: the server's review decides when it goes live. A new article asks
        // to be published now (an author who publishes directly would otherwise make a hidden draft;
        // approval keeps this date). An edit sends no date, so the server keeps its own.
        val publishedAt = if (articleId == null) OffsetDateTime.now().toString() else null
        val input = ArticleInput(s.title, s.body, s.kind, publishedAt)
        _state.update { it.copy(submitting = true) }
        viewModelScope.launch {
            val id = savedArticleId
            val article = when (val r = if (id == null) admin.createArticle(input) else admin.updateArticle(id, input)) {
                is ApiResult.Success -> r.data
                is ApiResult.Failure -> return@launch _state.update { it.copy(submitting = false, error = r.message) }
            }
            savedArticleId = article.id
            // The article is saved; now its images. An added image may send it back to review.
            val sync = applyAttachments(
                _state.value.attachments,
                remove = { admin.deleteArticleAttachment(article.id, it) },
                add = { admin.addArticleAttachment(article.id, it) },
                attachmentsOf = { it.attachments },
            )
            val latest = sync.last ?: article
            _state.update {
                if (sync.error != null) {
                    it.copy(submitting = false, attachments = sync.draft, error = sync.error)
                } else {
                    it.copy(
                        submitting = false,
                        attachments = sync.draft,
                        savedId = latest.id,
                        sentForReview = latest.reviewStatus == "pending",
                    )
                }
            }
        }
    }
}

/** Create ([articleId] null) or edit the user's own news item / announcement / article. */
@Composable
fun ArticleFormScreen(
    articleId: Long?,
    onBack: () -> Unit,
    onSaved: (Long) -> Unit,
    initialKind: String? = null,
    onHome: () -> Unit = onBack,
) {
    val container = appContainer()
    val vm: ArticleFormViewModel = viewModel { ArticleFormViewModel(container.catalog, container.admin, articleId, initialKind) }
    val state by vm.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val savedMessage = stringResource(R.string.saved)
    val sentForReview = stringResource(R.string.article_sent_for_review)

    // A new article that waits for review gets the sent screen, so the user sees what happened.
    // Otherwise (an edit, or an author who publishes directly) open the article with a toast.
    val showSent = articleId == null && state.sentForReview
    LaunchedEffect(state.savedId) {
        val id = state.savedId ?: return@LaunchedEffect
        if (showSent) return@LaunchedEffect
        Toast.makeText(context, if (state.sentForReview) sentForReview else savedMessage, Toast.LENGTH_LONG).show()
        onSaved(id)
    }
    val sentId = state.savedId
    if (showSent && sentId != null) {
        val pending = stringResource(R.string.listing_form_done_pending)
        SubmissionSentScreen(
            title = stringResource(R.string.article_sent_title),
            body = stringResource(R.string.article_sent_body, pending),
            highlight = pending,
            primaryLabel = stringResource(R.string.article_sent_view),
            onPrimary = { onSaved(sentId) },
            secondaryLabel = stringResource(R.string.article_sent_add_another),
            onSecondary = vm::startOver,
            onHome = onHome,
            onClose = onBack,
        )
        return
    }

    AdminFormScaffold(
        title = stringResource(if (articleId == null) R.string.add_article else R.string.edit_article),
        onBack = onBack,
        loading = state.loading,
        loadError = state.loadError,
        onRetry = vm::load,
        error = state.error,
        submitting = state.submitting,
        onSave = vm::submit,
    ) {
        FormField(
            label = stringResource(R.string.article_title),
            value = state.title,
            onChange = { v -> vm.update { copy(title = v) } },
            error = state.titleError,
        )
        FieldLabel(stringResource(R.string.article_kind))
        Row {
            Segmented(
                options = ArticleKinds.map { it to kindLabel(it) },
                selected = state.kind,
                onSelect = { k -> vm.update { copy(kind = k) } },
            )
        }
        if (articleId == null) {
            // A new article waits for review in the dashboard.
            MutedText(stringResource(R.string.article_review_note))
        } else if (state.reviewStatus == "approved" && state.publishedAt != null) {
            // The server sends an author's edit of a published article back for review (Articles::Update).
            MutedText(stringResource(R.string.article_edit_review_note))
        }
        FormField(
            label = stringResource(R.string.article_body),
            value = state.body,
            onChange = { v -> vm.update { copy(body = v) } },
            error = state.bodyError,
            imeAction = ImeAction.Default,
            multiline = true,
        )
        AttachmentsEditor(
            draft = state.attachments,
            onAdd = { images -> vm.update { copy(attachments = attachments.add(images)) } },
            onUnreadable = vm::onImagesUnreadable,
            onRemoveExisting = { id -> vm.update { copy(attachments = attachments.removeExisting(id)) } },
            onRemoveAdded = { i -> vm.update { copy(attachments = attachments.removeAdded(i)) } },
        )
        FieldError(state.imageError)
    }
}
