package com.aghourservices.ui.news

import com.aghourservices.ui.components.LinkifiedText
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.aghourservices.R
import com.aghourservices.data.remote.ApiResult
import com.aghourservices.data.remote.CommentDto
import com.aghourservices.data.repository.EngagementRepository
import com.aghourservices.ui.components.OwnerItemMenu
import com.aghourservices.ui.components.UserAvatar
import com.aghourservices.ui.components.VerifiedBadge
import com.aghourservices.ui.components.relativeTime
import com.aghourservices.ui.theme.Aghour
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class CommentsUiState(
    val comments: List<CommentDto> = emptyList(),
    val loading: Boolean = true,
    val loadingMore: Boolean = false,
    val page: Int = 0,
    val canLoadMore: Boolean = false,
    val error: String? = null,
    val sending: Boolean = false,
    /** A failed send / edit / delete, shown once as a toast. */
    val actionError: String? = null,
    /** Ids being edited or deleted, to disable their menu. */
    val busyIds: Set<Long> = emptySet(),
)

/** An article's comments, oldest first, paged; writing goes through EngagementRepository. */
class CommentsViewModel(
    private val engagement: EngagementRepository,
    private val articleId: Long,
    /** The count the article came with; the repository keeps the live one for the feed. */
    private var count: Int,
) : ViewModel() {
    private val _state = MutableStateFlow(CommentsUiState())
    val state: StateFlow<CommentsUiState> = _state.asStateFlow()

    init { load() }

    fun load() {
        _state.update { it.copy(loading = true, error = null) }
        viewModelScope.launch { fetch(1) }
    }

    fun loadMore() {
        val s = _state.value
        if (!s.canLoadMore || s.loadingMore) return
        _state.update { it.copy(loadingMore = true) }
        viewModelScope.launch { fetch(s.page + 1) }
    }

    private suspend fun fetch(page: Int) {
        when (val r = engagement.comments(articleId, page)) {
            is ApiResult.Success -> _state.update {
                val merged = if (page == 1) r.data.data else (it.comments + r.data.data).distinctBy { c -> c.id }
                it.copy(comments = merged, loading = false, loadingMore = false, page = page, canLoadMore = page < r.data.meta.totalPages)
            }
            is ApiResult.Failure -> _state.update {
                if (page == 1) it.copy(loading = false, error = r.message) else it.copy(loadingMore = false, actionError = r.message)
            }
        }
    }

    /** Returns true when sent, so the field is cleared only then. */
    fun send(body: String, onSent: () -> Unit) {
        val text = body.trim()
        if (text.isEmpty() || _state.value.sending) return
        _state.update { it.copy(sending = true) }
        viewModelScope.launch {
            when (val r = engagement.addComment(articleId, text, count)) {
                is ApiResult.Success -> {
                    count += 1
                    _state.update { it.copy(sending = false, comments = it.comments + r.data) }
                    onSent()
                }
                is ApiResult.Failure -> _state.update { it.copy(sending = false, actionError = r.message) }
            }
        }
    }

    fun edit(comment: CommentDto, body: String) {
        val text = body.trim()
        if (text.isEmpty() || text == comment.body) return
        _state.update { it.copy(busyIds = it.busyIds + comment.id) }
        viewModelScope.launch {
            when (val r = engagement.editComment(articleId, comment.id, text)) {
                is ApiResult.Success -> _state.update { s ->
                    s.copy(busyIds = s.busyIds - comment.id, comments = s.comments.map { if (it.id == comment.id) r.data else it })
                }
                is ApiResult.Failure -> _state.update { it.copy(busyIds = it.busyIds - comment.id, actionError = r.message) }
            }
        }
    }

    fun delete(comment: CommentDto) {
        _state.update { it.copy(busyIds = it.busyIds + comment.id) }
        viewModelScope.launch {
            when (val r = engagement.deleteComment(articleId, comment.id, count)) {
                is ApiResult.Success -> {
                    count = (count - 1).coerceAtLeast(0)
                    _state.update { s -> s.copy(busyIds = s.busyIds - comment.id, comments = s.comments.filterNot { it.id == comment.id }) }
                }
                is ApiResult.Failure -> _state.update { it.copy(busyIds = it.busyIds - comment.id, actionError = r.message) }
            }
        }
    }

    fun actionErrorShown() = _state.update { it.copy(actionError = null) }
}

/** The comments under an article: each with its author, time, and the ⋮ its `can` allows. */
@Composable
fun CommentsSection(
    state: CommentsUiState,
    onRetry: () -> Unit,
    onLoadMore: () -> Unit,
    onEdit: (CommentDto, String) -> Unit,
    onDelete: (CommentDto) -> Unit,
    onOpenProfile: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = Aghour.colors
    var editing by rememberSaveable { mutableStateOf<Long?>(null) }
    Column(modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(stringResource(R.string.comments_title), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = c.ink)
        when {
            state.loading -> CircularProgressIndicator(Modifier.size(24.dp), color = c.primary, strokeWidth = 2.dp)
            state.error != null -> Text(
                state.error,
                color = c.bad,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.clickable(onClick = onRetry),
            )
            state.comments.isEmpty() -> Text(stringResource(R.string.comments_empty), color = c.muted, style = MaterialTheme.typography.bodyMedium)
            else -> state.comments.forEach { comment ->
                CommentRow(
                    comment = comment,
                    busy = comment.id in state.busyIds,
                    onEdit = { editing = comment.id },
                    onDelete = { onDelete(comment) },
                    onOpenProfile = onOpenProfile,
                )
            }
        }
        if (state.canLoadMore) {
            TextButton(onClick = onLoadMore, enabled = !state.loadingMore) {
                Text(stringResource(R.string.comments_load_more), color = c.brand, fontWeight = FontWeight.Bold)
            }
        }
    }
    state.comments.firstOrNull { it.id == editing }?.let { comment ->
        EditCommentDialog(comment, onDismiss = { editing = null }, onSave = { body -> editing = null; onEdit(comment, body) })
    }
}

@Composable
private fun CommentRow(comment: CommentDto, busy: Boolean, onEdit: () -> Unit, onDelete: () -> Unit, onOpenProfile: (Long) -> Unit) {
    val c = Aghour.colors
    val author = comment.author
    val name = author?.name ?: stringResource(R.string.comment_removed_user)
    // A full-width card: header (avatar, name, time, ⋮ at the top end), then the body.
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(c.surface2)
            .padding(start = 12.dp, end = 4.dp, top = 8.dp, bottom = 12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(36.dp).clip(CircleShape)
                    .then(if (author != null) Modifier.clickable { onOpenProfile(author.id) } else Modifier),
            ) { UserAvatar(name, author?.avatarUrl, size = 36.dp) }
            Spacer(Modifier.width(8.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(name, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = c.ink)
                    if (author?.verified == true) VerifiedBadge(Modifier.padding(start = 4.dp))
                }
                Row {
                    Text(relativeTime(comment.createdAt), style = MaterialTheme.typography.labelSmall, color = c.muted)
                    if (comment.edited) {
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.comment_edited), style = MaterialTheme.typography.labelSmall, color = c.muted)
                    }
                }
            }
            // Edit for its author, delete for its author or a reviewer: the server's `can`.
            OwnerItemMenu(
                description = stringResource(R.string.comment),
                deleteTitle = stringResource(R.string.comment_delete_title),
                deleteBody = stringResource(R.string.comment_delete_body),
                onEdit = if (comment.can?.update == true) onEdit else null,
                onDelete = if (comment.can?.destroy == true) onDelete else null,
                enabled = !busy,
            )
        }
        Spacer(Modifier.height(8.dp))
        LinkifiedText(
            comment.body,
            style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 22.sp),
            color = c.ink,
            modifier = Modifier.padding(end = 8.dp),
        )
    }
}

@Composable
private fun EditCommentDialog(comment: CommentDto, onDismiss: () -> Unit, onSave: (String) -> Unit) {
    var text by rememberSaveable(comment.id) { mutableStateOf(comment.body) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Aghour.colors.surface,
        title = { Text(stringResource(R.string.comment_edit_title)) },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it.take(COMMENT_MAX) },
                modifier = Modifier.fillMaxWidth().heightIn(min = 96.dp),
            )
        },
        confirmButton = {
            TextButton(onClick = { onSave(text) }, enabled = text.isNotBlank()) { Text(stringResource(R.string.save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

/**
 * The write-a-comment bar pinned under the article. A guest sees it too: tapping it asks them to sign
 * in ([onRequireSignIn]); it is left out only where the server closes comments.
 */
@Composable
fun CommentInputBar(
    sending: Boolean,
    signedIn: Boolean,
    focusRequester: FocusRequester,
    onRequireSignIn: () -> Unit,
    onSend: (String, () -> Unit) -> Unit,
) {
    val c = Aghour.colors
    var text by rememberSaveable { mutableStateOf("") }
    Column(Modifier.fillMaxWidth().background(c.page).imePadding().navigationBarsPadding()) {
        HorizontalDivider(color = c.line)
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f)) {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it.take(COMMENT_MAX) },
                    placeholder = { Text(stringResource(R.string.comment_hint), color = c.muted) },
                    enabled = signedIn,
                    maxLines = 4,
                    shape = RoundedCornerShape(22.dp),
                    textStyle = MaterialTheme.typography.bodyMedium.copy(color = c.ink),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = c.primary,
                        unfocusedBorderColor = c.line,
                        disabledBorderColor = c.line,
                        focusedContainerColor = c.surface,
                        unfocusedContainerColor = c.surface,
                        disabledContainerColor = c.surface,
                        cursorColor = c.primary,
                    ),
                    modifier = Modifier.fillMaxWidth().focusRequester(focusRequester),
                )
                // A guest's tap on the disabled field asks them to sign in.
                if (!signedIn) Box(Modifier.matchParentSize().clip(RoundedCornerShape(22.dp)).clickable(onClick = onRequireSignIn))
            }
            if (sending) {
                CircularProgressIndicator(Modifier.padding(12.dp).size(22.dp), color = c.primary, strokeWidth = 2.dp)
            } else {
                IconButton(onClick = { onSend(text) { text = "" } }, enabled = signedIn && text.isNotBlank()) {
                    Icon(
                        Icons.AutoMirrored.Filled.Send,
                        contentDescription = stringResource(R.string.comment_send),
                        tint = if (text.isNotBlank()) c.primary else c.muted,
                    )
                }
            }
        }
    }
}

/** The server's limit (Comment::MAX_LENGTH). */
private const val COMMENT_MAX = 1000
