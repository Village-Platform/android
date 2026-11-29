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
import com.aghourservices.ui.components.FormField
import com.aghourservices.ui.components.MutedText
import com.aghourservices.ui.components.Segmented
import com.aghourservices.ui.components.SwitchRow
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
    val title: String = "",
    val body: String = "",
    val kind: String = "news",
    val published: Boolean = true,
    val titleError: Int? = null,
    val bodyError: Int? = null,
    val submitting: Boolean = false,
    val error: String? = null,
    val savedId: Long? = null,
    val sentForReview: Boolean = false,
)

/** Submits a new article. Editing, publishing and deleting existing ones happen in the dashboard. */
class ArticleFormViewModel(private val admin: AdminRepository) : ViewModel() {
    private val _state = MutableStateFlow(ArticleFormUiState())
    val state: StateFlow<ArticleFormUiState> = _state.asStateFlow()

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
        // Published: now. Draft: no date.
        val publishedAt = if (s.published) OffsetDateTime.now().toString() else null
        val input = ArticleInput(s.title, s.body, s.kind, publishedAt)
        _state.update { it.copy(submitting = true) }
        viewModelScope.launch {
            when (val result = admin.createArticle(input)) {
                is ApiResult.Success -> _state.update {
                    it.copy(
                        submitting = false,
                        savedId = result.data.id,
                        sentForReview = result.data.reviewStatus == "pending" || result.data.publishedAt == null,
                    )
                }
                is ApiResult.Failure -> _state.update { it.copy(submitting = false, error = result.message) }
            }
        }
    }
}

/** Submit a news item / announcement / article for review. */
@Composable
fun ArticleFormScreen(onBack: () -> Unit, onSaved: (Long) -> Unit) {
    val container = appContainer()
    val vm: ArticleFormViewModel = viewModel { ArticleFormViewModel(container.admin) }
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
        title = stringResource(R.string.add_article),
        onBack = onBack,
        loading = false,
        loadError = null,
        onRetry = {},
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
        MutedText(stringResource(R.string.article_review_note))
        SwitchRow(stringResource(R.string.published), state.published, { v -> vm.update { copy(published = v) } })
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
