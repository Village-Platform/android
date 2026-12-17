package com.aghourservices.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aghourservices.R
import com.aghourservices.data.remote.ArticleDto
import com.aghourservices.data.remote.FirmDto
import com.aghourservices.ui.theme.Aghour
import com.aghourservices.ui.theme.LightPalette

/** Marks a title for TalkBack, so screen-reader users can jump between headings. */
fun Modifier.asHeading(): Modifier = semantics { this.heading() }

/** News row: mark tile, title, optional description preview, author and relative time. */
@Composable
fun NewsRow(
    article: ArticleDto,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    showDescription: Boolean = false,
) {
    val c = Aghour.colors
    val hasDescription = showDescription && article.body.isNotBlank()
    Column(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(c.surface)
            .border(1.dp, c.line, RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            MarkTile(size = 50.dp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(article.displayTitle, style = MaterialTheme.typography.titleSmall, color = c.ink, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.asHeading())
                if (!hasDescription) {
                    ArticleMetadata(article)
                }
            }
        }
        if (hasDescription) {
            Text(
                article.body,
                modifier = Modifier.fillMaxWidth(),
                style = MaterialTheme.typography.bodySmall.copy(lineHeight = 18.sp),
                color = c.muted,
                textAlign = TextAlign.Start,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            ArticleMetadata(article)
        }
    }
}

@Composable
private fun ArticleMetadata(article: ArticleDto) {
    val c = Aghour.colors
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(article.author.name, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = c.ink, maxLines = 1)
        Text(" · ", style = MaterialTheme.typography.labelSmall, color = c.muted)
        Text(relativeTime(article.publishedAt), style = MaterialTheme.typography.labelSmall, color = c.muted)
    }
}
