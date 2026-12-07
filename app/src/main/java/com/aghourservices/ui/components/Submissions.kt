package com.aghourservices.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.aghourservices.R
import com.aghourservices.data.remote.ArticleDto
import com.aghourservices.data.remote.FirmDto
import com.aghourservices.ui.theme.Aghour

/**
 * Which edit / delete controls to show on a firm or an article: its owner / author, and a super admin
 * (FirmPolicy / ArticlePolicy: `super_admin? || owner?`). The server's `can`, computed for the signed-in
 * user, decides when it is sent; an older API without `can` falls back to ownership alone. A UI hint
 * only: the server still checks every request.
 */
data class ContentAccess(val userId: Long?) {
    private fun isMe(id: Long?) = userId != null && id == userId

    fun canEdit(firm: FirmDto): Boolean = userId != null && (firm.can?.update ?: isMe(firm.ownerId))
    fun canDelete(firm: FirmDto): Boolean = userId != null && (firm.can?.destroy ?: isMe(firm.ownerId))
    fun canEdit(article: ArticleDto): Boolean = userId != null && (article.can?.update ?: isMe(article.author.id))
    fun canDelete(article: ArticleDto): Boolean = userId != null && (article.can?.destroy ?: isMe(article.author.id))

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

/**
 * The owner's ⋮ menu on any of their records (firm, post, listing), in their lists and on the record's
 * own page: edit, and delete after a confirmation. Each item shows only when its callback is set, so
 * the server's `can` still decides; nothing shows when both are null. [overPhoto] draws the button
 * like the other round buttons over a photo header; otherwise it is a plain icon in [tint].
 */
@Composable
fun OwnerItemMenu(
    description: String,
    deleteTitle: String,
    deleteBody: String,
    onEdit: (() -> Unit)?,
    onDelete: (() -> Unit)?,
    enabled: Boolean = true,
    overPhoto: Boolean = false,
    tint: Color = Aghour.colors.muted,
) {
    if (onEdit == null && onDelete == null) return
    val c = Aghour.colors
    var open by rememberSaveable { mutableStateOf(false) }
    var confirmDelete by rememberSaveable { mutableStateOf(false) }
    Box {
        if (overPhoto) {
            OverlayIconButton({ if (enabled) open = true }) {
                Icon(Icons.Filled.MoreVert, contentDescription = description, tint = Color.White)
            }
        } else {
            IconButton(onClick = { open = true }, enabled = enabled) {
                Icon(Icons.Filled.MoreVert, contentDescription = description, tint = tint)
            }
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }, containerColor = c.surface) {
            if (onEdit != null) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.edit), color = c.ink) },
                    leadingIcon = { Icon(Icons.Outlined.Edit, contentDescription = null, tint = c.ink) },
                    onClick = { open = false; onEdit() },
                )
            }
            if (onDelete != null) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.delete), color = c.bad) },
                    leadingIcon = { Icon(Icons.Outlined.DeleteOutline, contentDescription = null, tint = c.bad) },
                    onClick = { open = false; confirmDelete = true },
                )
            }
        }
    }
    if (confirmDelete && onDelete != null) {
        ConfirmDeleteDialog(
            title = deleteTitle,
            body = deleteBody,
            onConfirm = { confirmDelete = false; onDelete() },
            onDismiss = { confirmDelete = false },
        )
    }
}
