package com.aghourservices.ui.components

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.material.icons.filled.Star
import androidx.compose.ui.graphics.Brush
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Chat
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.material.icons.filled.VolunteerActivism
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.ThumbUp
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import coil3.compose.AsyncImage
import coil3.compose.AsyncImagePainter
import com.aghourservices.R
import com.aghourservices.data.remote.ArticleDto
import com.aghourservices.data.remote.AttachmentDto
import com.aghourservices.data.remote.FirmDto
import com.aghourservices.ui.theme.Aghour

// ---------------------------------------------------------------- photos

/** First photo of a firm as an absolute URL, or null when it has none. */
val FirmDto.coverUrl: String? get() = attachments.firstOrNull()?.let { apiAssetUrl(it.url) }

/**
 * A photo slot. The app mark shows on a soft background when there is no photo ([url] null), while
 * it loads and when it fails, so a firm or post without photos still looks finished.
 */
@Composable
fun PhotoOrMark(url: String?, modifier: Modifier = Modifier, markFraction: Float = 0.42f) {
    var loaded by remember(url) { mutableStateOf(false) }
    BoxWithConstraints(modifier.background(Aghour.colors.surface2), contentAlignment = Alignment.Center) {
        if (!loaded) BrandMark(Modifier.size(minOf(maxWidth, maxHeight) * markFraction))
        if (url != null) {
            AsyncImage(
                model = url,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                onState = { loaded = it is AsyncImagePainter.State.Success },
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

// ---------------------------------------------------------------- favourites

/** Heart toggle. [overPhoto] draws it on a dark round backing so it reads on any image. */
@Composable
fun FavoriteButton(isFavorite: Boolean, onToggle: () -> Unit, modifier: Modifier = Modifier, overPhoto: Boolean = false, size: Dp = 40.dp) {
    val c = Aghour.colors
    val label = stringResource(if (isFavorite) R.string.favorite_remove else R.string.favorite_add)
    Box(
        modifier
            .size(size)
            .clip(CircleShape)
            .background(if (overPhoto) Color.Black.copy(alpha = 0.35f) else Color.Transparent)
            .clickable(onClick = onToggle),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            if (isFavorite) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
            contentDescription = label,
            tint = when {
                isFavorite -> FavoriteRed
                overPhoto -> Color.White
                else -> c.muted
            },
            modifier = Modifier.size(size * 0.55f),
        )
    }
}

private val FavoriteRed = Color(0xFFE0455A)

// ---------------------------------------------------------------- firms

/**
 * «إعلان»: a firm the server put first in its category because it has an active ad. A filled gold
 * label with a star, so a paid place reads as special at a glance (the card itself turns gold too).
 */
@Composable
fun AdBadge(modifier: Modifier = Modifier) {
    val c = Aghour.colors
    Row(
        modifier
            .background(Brush.horizontalGradient(listOf(c.gold, AdGoldLight)), RoundedCornerShape(50))
            .padding(horizontal = 8.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Filled.Star, contentDescription = null, tint = c.onGold, modifier = Modifier.size(12.dp))
        Spacer(Modifier.width(3.dp))
        Text(stringResource(R.string.ad_tag), color = c.onGold, fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1)
    }
}

/** The light end of the ad's gold: the label's sheen and the card's border. */
private val AdGoldLight = Color(0xFFE9C46A)

/**
 * Explore result: first photo (or the mark) with a photo count, name, category, address or hours,
 * a call button and WhatsApp / map as a secondary icon, and the favourite heart.
 */
@Composable
fun FirmCard(
    firm: FirmDto,
    isFavorite: Boolean,
    onToggleFavorite: () -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onCall: (String) -> Unit,
    onWhatsApp: (String) -> Unit,
    onMap: () -> Unit,
) {
    val c = Aghour.colors
    val shape = RoundedCornerShape(18.dp)
    val phone = firm.phone?.takeIf { it.isNotBlank() }
    val whatsapp = firm.whatsapp?.takeIf { it.isNotBlank() } ?: phone
    val hasCoords = firm.latitude != null && firm.longitude != null
    // An ad: a soft gold wash fading into the surface, framed in gold.
    val ad = firm.advertised
    Row(
        modifier
            .fillMaxWidth()
            .clip(shape)
            .then(
                if (ad) Modifier
                    .background(Brush.verticalGradient(listOf(c.highlight, c.surface)))
                    .border(1.5.dp, Brush.linearGradient(listOf(c.gold, AdGoldLight, c.gold)), shape)
                else Modifier.background(c.surface).border(1.dp, c.line, shape),
            )
            .clickable(onClick = onClick)
            .padding(10.dp),
    ) {
        val photoShape = RoundedCornerShape(14.dp)
        Box(
            Modifier
                .size(96.dp)
                .clip(photoShape)
                .then(if (ad) Modifier.border(1.5.dp, c.gold, photoShape) else Modifier),
        ) {
            PhotoOrMark(firm.coverUrl, Modifier.fillMaxSize())
            if (firm.attachments.size > 1) {
                Row(
                    Modifier
                        .align(Alignment.BottomStart)
                        .padding(6.dp)
                        .background(Color.Black.copy(alpha = 0.55f), RoundedCornerShape(10.dp))
                        .padding(horizontal = 7.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Outlined.PhotoLibrary, contentDescription = stringResource(R.string.photos_count, firm.attachments.size), tint = Color.White, modifier = Modifier.size(12.dp))
                    Spacer(Modifier.width(3.dp))
                    Text("${firm.attachments.size}", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.Top) {
                Row(Modifier.weight(1f).padding(top = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        firm.name,
                        style = MaterialTheme.typography.titleSmall,
                        color = c.ink,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false).asHeading(),
                    )
                    if (firm.verified) FirmVerifiedBadge(Modifier.padding(start = 4.dp))
                }
                FavoriteButton(isFavorite, onToggleFavorite, size = 32.dp)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (firm.advertised) AdBadge()
                Badge(firm.category.name, BadgeTone.Gray)
            }
            // The open / closed line from the firm's hours when it has them; otherwise the old
            // free-text hours, or the address.
            val hasStatus = !firm.statusText.isNullOrBlank()
            val (lineIcon, line) = when {
                hasStatus -> null to null
                !firm.workingHours.isNullOrBlank() -> Icons.Outlined.Schedule to firm.workingHours
                !firm.address.isNullOrBlank() -> Icons.Outlined.Place to firm.address
                else -> null to null
            }
            if (hasStatus) FirmStatusLine(firm)
            if (lineIcon != null && line != null) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(lineIcon, contentDescription = null, tint = c.muted, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(3.dp))
                    Text(line, style = MaterialTheme.typography.labelSmall, color = c.muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            Spacer(Modifier.height(2.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                if (phone != null) {
                    Row(
                        Modifier
                            .height(32.dp)
                            .clip(RoundedCornerShape(50))
                            .background(c.primary)
                            .clickable { onCall(phone) }
                            .padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Filled.Call, contentDescription = null, tint = c.onPrimary, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(stringResource(R.string.call), color = c.onPrimary, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                    }
                }
                when {
                    whatsapp != null -> RoundAction(painter = true, label = stringResource(R.string.whatsapp)) { onWhatsApp(whatsapp) }
                    hasCoords -> RoundAction(icon = Icons.Outlined.Map, label = stringResource(R.string.open_map), onClick = onMap)
                }
            }
        }
    }
}

/** Small round secondary action on a card: an icon, or the WhatsApp logo when [painter] is true. */
@Composable
private fun RoundAction(icon: ImageVector? = null, painter: Boolean = false, label: String, onClick: () -> Unit) {
    val c = Aghour.colors
    Box(
        Modifier.size(32.dp).clip(CircleShape).background(c.surface2).clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        if (painter) Icon(painterResource(R.drawable.ic_whatsapp), contentDescription = label, tint = WhatsAppGreen, modifier = Modifier.size(17.dp))
        else if (icon != null) Icon(icon, contentDescription = label, tint = c.brand, modifier = Modifier.size(17.dp))
    }
}

/** WhatsApp green, dark enough to read as an icon on the light surface and on the dark one. */
val WhatsAppGreen = Color(0xFF1FA855)

/** Photo-on-top card for horizontal rows and grids (Home featured, profile tabs). */
@Composable
fun FirmTile(
    firm: FirmDto,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    imageHeight: Dp = 118.dp,
    badge: @Composable () -> Unit = { Badge(firm.category.name, BadgeTone.Gray) },
) {
    val c = Aghour.colors
    val shape = RoundedCornerShape(16.dp)
    Column(
        modifier
            .clip(shape)
            .background(c.surface)
            .border(1.dp, c.line, shape)
            .clickable(onClick = onClick),
    ) {
        PhotoOrMark(firm.coverUrl, Modifier.fillMaxWidth().height(imageHeight))
        Column(Modifier.padding(horizontal = 10.dp, vertical = 9.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(firm.name, style = MaterialTheme.typography.titleSmall, color = c.ink, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                if (firm.verified) FirmVerifiedBadge(Modifier.padding(start = 4.dp), size = 14.dp)
            }
            badge()
        }
    }
}

// ---------------------------------------------------------------- news posts

/** The reactions the post bar offers; [key] is the API's (ArticleReaction kinds). */
enum class Reaction(val key: String, val icon: ImageVector, val label: Int, val color: Color) {
    Like("like", Icons.Filled.ThumbUp, R.string.react_like, Color(0xFF0E6648)),
    Love("love", Icons.Filled.Favorite, R.string.react_love, Color(0xFFD84B5B)),
    Pray("pray", Icons.Filled.VolunteerActivism, R.string.react_pray, Color(0xFFC48A34)),
    ;

    companion object {
        fun fromKey(key: String?): Reaction? = entries.firstOrNull { it.key == key }
    }
}

/**
 * A news item as a feed post: author and time, the title (when it has one) and text that folds after
 * a few lines, the photos (none, one, two, or a grid with "+N"), the reaction and comment counts, and
 * the action bar.
 *
 * The user's reaction and the counts come from [article] (the server). [onReact] and [onComment]
 * are null where the server's `can` closes them (and for guests, the caller passes a
 * sign-in prompt instead): their buttons are then left out. Share always works.
 */
@Composable
fun PostCard(
    article: ArticleDto,
    onOpen: () -> Unit,
    onShare: () -> Unit,
    modifier: Modifier = Modifier,
    onReact: ((Reaction?) -> Unit)? = null,
    onComment: (() -> Unit)? = null,
    /** Opens the author's public profile; null leaves the header plain. */
    onAuthorClick: (() -> Unit)? = null,
    /** The ⋮ for its author or a super admin (OwnerItemMenu), at the end of the header. */
    ownerMenu: (@Composable () -> Unit)? = null,
) {
    val myReaction = Reaction.fromKey(article.myReaction)
    val c = Aghour.colors
    var viewerStart by rememberSaveable { mutableStateOf<Int?>(null) }
    Column(
        modifier
            .fillMaxWidth()
            .background(c.surface)
            .clickable(onClick = onOpen),
    ) {
        HorizontalDivider(color = c.line)
        Row(
            Modifier
                .fillMaxWidth()
                .then(if (onAuthorClick != null) Modifier.clickable(onClick = onAuthorClick) else Modifier)
                .padding(start = 14.dp, end = 14.dp, top = 12.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.size(42.dp).clip(CircleShape)) { UserAvatar(article.author.name, article.author.avatarUrl, size = 42.dp) }
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(article.author.name, style = MaterialTheme.typography.titleSmall, color = c.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (article.author.verified) VerifiedBadge(Modifier.padding(start = 4.dp))
                }
                Text(relativeTime(article.publishedAt), style = MaterialTheme.typography.labelSmall, color = c.muted)
            }
            ownerMenu?.invoke()
        }
        if (article.hasTitle) {
            Text(
                article.title,
                style = MaterialTheme.typography.titleMedium,
                color = c.ink,
                modifier = Modifier.padding(horizontal = 14.dp).asHeading(),
            )
        }
        if (article.body.isNotBlank()) {
            ExpandableText(article.body, Modifier.padding(start = 14.dp, end = 14.dp, top = if (article.hasTitle) 4.dp else 0.dp))
        }
        Spacer(Modifier.height(10.dp))
        if (article.attachments.isNotEmpty()) {
            PostImages(article.attachments, onOpen = { viewerStart = it })
        }
        EngagementCounts(article, onComments = onComment)
        PostActionBar(
            onShare = onShare,
            myReaction = myReaction,
            onReact = onReact,
            onComment = onComment,
        )
        HorizontalDivider(color = c.line)
    }
    viewerStart?.let { start -> ImageViewer(article.attachments, start) { viewerStart = null } }
}

/** Text that folds after [collapsedLines]; "show more / show less" only when it actually overflows. */
@Composable
fun ExpandableText(text: String, modifier: Modifier = Modifier, collapsedLines: Int = 4) {
    val c = Aghour.colors
    var expanded by rememberSaveable(text) { mutableStateOf(false) }
    var overflows by remember(text) { mutableStateOf(false) }
    Column(modifier) {
        LinkifiedText(
            text,
            style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 24.sp),
            color = c.ink,
            maxLines = if (expanded) Int.MAX_VALUE else collapsedLines,
            overflow = TextOverflow.Ellipsis,
            onTextLayout = { if (it.hasVisualOverflow) overflows = true },
        )
        if (overflows) {
            Text(
                stringResource(if (expanded) R.string.show_less else R.string.show_more),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = c.muted,
                modifier = Modifier
                    .padding(top = 2.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .clickable { expanded = !expanded }
                    .padding(vertical = 4.dp),
            )
        }
    }
}

/** One photo full width, two side by side, three or more as one wide and two small with "+N". */
@Composable
fun PostImages(attachments: List<AttachmentDto>, onOpen: (Int) -> Unit, modifier: Modifier = Modifier) {
    val gap = 2.dp
    @Composable
    fun Cell(index: Int, cellModifier: Modifier, extra: Int = 0) {
        Box(cellModifier.clickable { onOpen(index) }) {
            PhotoOrMark(apiAssetUrl(attachments[index].url), Modifier.fillMaxSize(), markFraction = 0.3f)
            if (extra > 0) {
                Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.45f)), contentAlignment = Alignment.Center) {
                    Text(stringResource(R.string.more_images, extra), color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
    when (attachments.size) {
        0 -> Unit
        1 -> Cell(0, modifier.fillMaxWidth().aspectRatio(4f / 3f))
        2 -> Row(modifier.fillMaxWidth().aspectRatio(2f), horizontalArrangement = Arrangement.spacedBy(gap)) {
            Cell(0, Modifier.weight(1f).fillMaxHeight())
            Cell(1, Modifier.weight(1f).fillMaxHeight())
        }
        else -> Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(gap)) {
            Cell(0, Modifier.fillMaxWidth().aspectRatio(16f / 9f))
            Row(Modifier.fillMaxWidth().aspectRatio(2.4f), horizontalArrangement = Arrangement.spacedBy(gap)) {
                Cell(1, Modifier.weight(1f).fillMaxHeight())
                Cell(2, Modifier.weight(1f).fillMaxHeight(), extra = attachments.size - 3)
            }
        }
    }
}

/**
 * "👍❤ 12 · 3 تعليقات" under a post: the reactions used most, their total and the comment count.
 * Nothing when the post has neither.
 */
@Composable
fun EngagementCounts(article: ArticleDto, onComments: (() -> Unit)?, modifier: Modifier = Modifier) {
    if (article.reactionsCount == 0 && article.commentsCount == 0) return
    val c = Aghour.colors
    Row(
        modifier.fillMaxWidth().padding(start = 14.dp, end = 14.dp, top = 8.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (article.reactionsCount > 0) {
            article.reactions.entries.filter { it.value > 0 }.sortedByDescending { it.value }.take(3)
                .mapNotNull { Reaction.fromKey(it.key) }
                .forEach { reaction ->
                    Box(
                        Modifier.padding(end = 2.dp).size(18.dp).clip(CircleShape).background(reaction.color),
                        contentAlignment = Alignment.Center,
                    ) { Icon(reaction.icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(11.dp)) }
                }
            Spacer(Modifier.width(4.dp))
            Text(arabicNumber(article.reactionsCount.toLong()), style = MaterialTheme.typography.labelMedium, color = c.muted)
        }
        Spacer(Modifier.weight(1f))
        if (article.commentsCount > 0) {
            Text(
                pluralStringResource(R.plurals.comments_count, article.commentsCount, arabicNumber(article.commentsCount.toLong())),
                style = MaterialTheme.typography.labelMedium,
                color = c.muted,
                modifier = if (onComments != null) Modifier.clip(RoundedCornerShape(6.dp)).clickable(onClick = onComments) else Modifier,
            )
        }
    }
}

/** Like (long press: pick a reaction), comment and share. Missing callbacks = button left out. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun PostActionBar(
    onShare: () -> Unit,
    myReaction: Reaction?,
    onReact: ((Reaction?) -> Unit)?,
    onComment: (() -> Unit)?,
) {
    val c = Aghour.colors
    var picking by remember { mutableStateOf(false) }
    Box {
        Row(Modifier.fillMaxWidth().padding(horizontal = 6.dp)) {
            if (onReact != null) {
                val active = myReaction ?: Reaction.Like
                ActionCell(
                    icon = if (myReaction != null) active.icon else Icons.Outlined.ThumbUp,
                    label = stringResource(active.label),
                    tint = myReaction?.color ?: c.muted,
                    modifier = Modifier.weight(1f).combinedClickable(
                        onClick = { onReact(if (myReaction == null) Reaction.Like else null) },
                        onLongClick = { picking = true },
                    ),
                )
            }
            if (onComment != null) {
                ActionCell(Icons.AutoMirrored.Outlined.Chat, stringResource(R.string.comment), c.muted, Modifier.weight(1f).clickable(onClick = onComment))
            }
            ActionCell(Icons.Outlined.Share, stringResource(R.string.share), c.muted, Modifier.weight(1f).clickable(onClick = onShare))
        }
        if (picking && onReact != null) {
            Popup(alignment = Alignment.TopStart, onDismissRequest = { picking = false }) {
                Row(
                    Modifier
                        .padding(start = 12.dp)
                        .background(c.surface, RoundedCornerShape(50))
                        .border(1.dp, c.line, RoundedCornerShape(50))
                        .padding(6.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Reaction.entries.forEach { reaction ->
                        Box(
                            Modifier.size(40.dp).clip(CircleShape).background(reaction.color).clickable {
                                picking = false
                                onReact(reaction)
                            },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(reaction.icon, contentDescription = stringResource(reaction.label), tint = Color.White, modifier = Modifier.size(20.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ActionCell(icon: ImageVector, label: String, tint: Color, modifier: Modifier) {
    Row(
        modifier.height(44.dp).clip(RoundedCornerShape(10.dp)),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(6.dp))
        Text(label, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = tint)
    }
}
