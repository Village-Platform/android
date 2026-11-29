package com.aghourservices.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.aghourservices.R
import com.aghourservices.data.remote.ArticleDto
import com.aghourservices.data.remote.FirmDto
import com.aghourservices.ui.theme.Aghour

/**
 * Which edit / delete controls to show on a firm or an article: its owner / author only, so a staff
 * account sees the same page as everyone else (moderation is in the dashboard). The server's `can`
 * (FirmPolicy / ArticlePolicy) can still narrow it; an older API without `can` falls back to
 * ownership alone. A UI hint only: the server still decides every request.
 */
data class ContentAccess(val userId: Long?) {
    private fun isMe(id: Long?) = userId != null && id == userId

    fun canEdit(firm: FirmDto): Boolean = isMe(firm.ownerId) && firm.can?.update != false
    fun canDelete(firm: FirmDto): Boolean = isMe(firm.ownerId) && firm.can?.destroy != false
    fun canEdit(article: ArticleDto): Boolean = isMe(article.author.id) && article.can?.update != false
    fun canDelete(article: ArticleDto): Boolean = isMe(article.author.id) && article.can?.destroy != false

    companion object {
        val Guest = ContentAccess(userId = null)
    }
}

/**
 * Where the author's submission stands, shown above its content while it is not plainly public:
 * waiting for review (only they can see it, and they may still edit or delete it) or rejected (the
 * reviewer's reason, and that an edit resubmits it).
 */
@Composable
fun SubmissionStatusCard(badge: Pair<String, BadgeTone>, pending: Boolean, rejectionReason: String?) {
    SurfaceCard {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Badge(badge.first, badge.second)
            when {
                !rejectionReason.isNullOrBlank() -> {
                    Text(
                        stringResource(R.string.rejection_reason, rejectionReason),
                        style = MaterialTheme.typography.bodyMedium,
                        color = Aghour.colors.ink,
                    )
                    MutedText(stringResource(R.string.rejected_fix_body))
                }
                pending -> MutedText(stringResource(R.string.pending_review_body))
            }
        }
    }
}

/** "Manage" heading with edit and delete (after a confirmation); each shows only when its callback is set. */
@Composable
fun ManageControls(
    title: String,
    busy: Boolean,
    error: String?,
    deleteTitle: String,
    deleteBody: String,
    onEdit: (() -> Unit)?,
    onDelete: (() -> Unit)?,
) {
    var confirmDelete by rememberSaveable { mutableStateOf(false) }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(title, style = MaterialTheme.typography.titleSmall, color = Aghour.colors.ink, modifier = Modifier.asHeading())
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (onEdit != null) GhostButton(stringResource(R.string.edit), onEdit, Modifier.weight(1f))
            if (onDelete != null) DangerButton(stringResource(R.string.delete), { if (!busy) confirmDelete = true }, Modifier.weight(1f))
        }
        ErrorBanner(error)
    }

    if (confirmDelete && onDelete != null) {
        ConfirmDeleteDialog(
            title = deleteTitle,
            body = deleteBody,
            onConfirm = {
                confirmDelete = false
                onDelete()
            },
            onDismiss = { confirmDelete = false },
        )
    }
}
