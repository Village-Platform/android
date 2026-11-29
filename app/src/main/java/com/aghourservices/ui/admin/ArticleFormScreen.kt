package com.aghourservices.ui.admin

import android.widget.Toast
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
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
import com.aghourservices.ui.components.FormField
import com.aghourservices.ui.components.MutedText
import com.aghourservices.ui.components.Segmented
import com.aghourservices.ui.components.appContainer
import com.aghourservices.ui.components.kindLabel
import com.aghourservices.ui.theme.Aghour
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.OffsetDateTime

/** Article kinds the server accepts (Article#kind). */
private val ArticleKinds = listOf("news", "announcement", "article")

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
) : ViewModel() {
    private val _state = MutableStateFlow(ArticleFormUiState(loading = articleId != null))
    val state: StateFlow<ArticleFormUiState> = _state.asStateFlow()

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
                        reviewStatus = r.data.reviewStatus,
                    )
                }
                is ApiResult.Failure -> _state.update { it.copy(loading = false, loadError = r.message) }
            }
        }
    }

    fun update(transform: ArticleFormUiState.() -> ArticleFormUiState) =
        _state.update { it.transform().copy(error = null, titleError = null, bodyError = null) }

    fun submit() {
        val s = _state.value
        if (s.submitting) return
        val titleError = if (s.title.isBlank()) R.string.error_required else null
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
            val result = if (articleId == null) admin.createArticle(input) else admin.updateArticle(articleId, input)
            when (result) {
                is ApiResult.Success -> _state.update {
                    it.copy(
                        submitting = false,
                        savedId = result.data.id,
                        sentForReview = result.data.reviewStatus == "pending",
                    )
                }
                is ApiResult.Failure -> _state.update { it.copy(submitting = false, error = result.message) }
            }
        }
    }
}

/** Create ([articleId] null) or edit the user's own news item / announcement / article. */
@Composable
fun ArticleFormScreen(articleId: Long?, onBack: () -> Unit, onSaved: (Long) -> Unit) {
    val container = appContainer()
    val vm: ArticleFormViewModel = viewModel { ArticleFormViewModel(container.catalog, container.admin, articleId) }
    val state by vm.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val savedMessage = stringResource(R.string.saved)
    var showReviewDialog by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(state.savedId) {
        val id = state.savedId ?: return@LaunchedEffect
        if (state.sentForReview) {
            showReviewDialog = true
        } else {
            Toast.makeText(context, savedMessage, Toast.LENGTH_SHORT).show()
            onSaved(id)
        }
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
    }

    if (showReviewDialog && state.savedId != null) {
        val savedId = state.savedId!!
        val c = Aghour.colors
        AlertDialog(
            onDismissRequest = {
                showReviewDialog = false
                onSaved(savedId)
            },
            title = { Text(stringResource(R.string.submission_success_title), fontWeight = FontWeight.Bold, color = c.ink) },
            text = { Text(stringResource(R.string.article_sent_for_review_message), color = c.muted) },
            confirmButton = {
                TextButton(onClick = {
                    showReviewDialog = false
                    onSaved(savedId)
                }) {
                    Text(stringResource(R.string.ok), color = c.goldInk)
                }
            },
        )
    }
}
