package com.aghourservices.ui.news

import com.aghourservices.ui.components.VerifiedBadge
import androidx.compose.ui.text.style.TextOverflow
import com.aghourservices.data.analytics.AnalyticsEvent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.IconButton
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.sp
import com.aghourservices.ui.components.ImageViewer
import com.aghourservices.ui.components.UserAvatar
import androidx.compose.foundation.shape.RoundedCornerShape
import com.aghourservices.ui.components.PostCard
import com.aghourservices.ui.components.PostImages
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import android.widget.Toast
import androidx.compose.material3.HorizontalDivider
import com.aghourservices.ui.components.ContentAccess
import com.aghourservices.ui.components.OwnerItemMenu
import com.aghourservices.ui.components.SubmissionStatusCard
import com.aghourservices.ui.components.articleStatusBadge
import com.aghourservices.ui.components.isPublic
import com.aghourservices.R
import com.aghourservices.data.remote.ArticleDto
import com.aghourservices.ui.components.Badge
import com.aghourservices.ui.components.FilterChipsRow
import com.aghourservices.ui.components.ErrorBanner
import com.aghourservices.ui.components.MessageBox
import com.aghourservices.ui.components.ScreenTitle
import com.aghourservices.ui.components.SkeletonRows
import com.aghourservices.ui.components.appContainer
import com.aghourservices.ui.components.asHeading
import com.aghourservices.ui.components.formatDate
import com.aghourservices.ui.components.kindLabel
import com.aghourservices.ui.components.kindTone
import com.aghourservices.ui.components.shareText
import com.aghourservices.ui.theme.Aghour
import com.aghourservices.data.repository.FavoriteKind
import com.aghourservices.ui.components.EngagementCounts
import com.aghourservices.ui.components.PostActionBar
import com.aghourservices.ui.components.Reaction
import com.aghourservices.ui.components.displayTitle
import com.aghourservices.ui.components.rememberEngagementActions
import com.aghourservices.ui.components.withLiveEngagement
import androidx.compose.material3.HorizontalDivider
import androidx.compose.ui.focus.FocusRequester

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NewsScreen(
    onArticleClick: (ArticleDto) -> Unit,
    onOpenProfile: (Long) -> Unit,
    access: ContentAccess = ContentAccess.Guest,
    onEditArticle: (ArticleDto) -> Unit = {},
    /** Opens the article at its comments. */
    onComments: (ArticleDto) -> Unit = onArticleClick,
    onLogin: () -> Unit = {},
    bottomClearance: androidx.compose.ui.unit.Dp = 0.dp,
) {
    val container = appContainer()
    val actions = rememberEngagementActions(onLogin)
    val signedIn = container.auth.currentUser.collectAsStateWithLifecycle().value != null
    val vm: NewsViewModel = viewModel { NewsViewModel(container.catalog, container.admin, container.admin.changes, container.analytics) }
    val state by vm.state.collectAsStateWithLifecycle()
    val toastContext = LocalContext.current
    LaunchedEffect(state.actionError) {
        state.actionError?.let {
            Toast.makeText(toastContext, it, Toast.LENGTH_SHORT).show()
            vm.actionErrorShown()
        }
    }
    val listState = rememberLazyListState()

    val kinds = remember { listOf<String?>(null, "news", "deaths") }
    val pagerState = rememberPagerState(pageCount = { kinds.size })

    val targetIndex = kinds.indexOf(state.kind).coerceAtLeast(0)
    LaunchedEffect(targetIndex) {
        if (pagerState.currentPage != targetIndex) {
            pagerState.animateScrollToPage(targetIndex)
        }
    }
    LaunchedEffect(pagerState.settledPage) {
        val selectedKind = kinds.getOrNull(pagerState.settledPage)
        if (selectedKind != state.kind) {
            vm.selectKind(selectedKind)
        }
    }

    val reachedEnd by remember {
        derivedStateOf {
            val last = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            last >= listState.layoutInfo.totalItemsCount - 3
        }
    }
    LaunchedEffect(reachedEnd, state.canLoadMore) { if (reachedEnd && state.canLoadMore) vm.loadMore() }
    val c = Aghour.colors
    val context = LocalContext.current

    Column(Modifier.fillMaxSize().background(c.page)) {
        ScreenTitle(stringResource(R.string.news_title))
        FilterChipsRow(
            options = listOf<Pair<String?, String>>(
                null to stringResource(R.string.all),
                "news" to stringResource(R.string.filter_news),
                "deaths" to stringResource(R.string.filter_deaths),
            ),
            selected = state.kind,
            onSelect = vm::selectKind,
        )
        Spacer(Modifier.height(10.dp))

        HorizontalPager(state = pagerState, modifier = Modifier.fillMaxSize()) { _ ->
            PullToRefreshBox(isRefreshing = state.refreshing, onRefresh = vm::refresh, modifier = Modifier.fillMaxSize()) {
                when {
                    state.loading -> SkeletonRows(modifier = Modifier.padding(16.dp))
                    state.error != null && state.articles.isEmpty() -> MessageBox(state.error!!, onRetry = vm::reload)
                    state.articles.isEmpty() -> MessageBox(stringResource(R.string.no_news))
                    else -> LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(bottom = 24.dp + bottomClearance),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        // Posts run edge to edge, like a social feed. React / comment / save follow the
                        // server's `can`; a guest sees them and is asked to sign in.
                        items(state.articles, key = { it.id }) { item ->
                            val article = withLiveEngagement(item)
                            val open = !signedIn
                            PostCard(
                                article = article,
                                onOpen = { onArticleClick(article) },
                                onReact = if (open || article.can?.react == true) ({ r -> actions.react(article, r) }) else null,
                                onComment = if (open || article.can?.comment == true) ({ onComments(article) }) else null,
                                onFavorite = if (open || article.can?.favorite == true) ({
                                    actions.toggleFavorite(FavoriteKind.Article, article.id, article.isFavorite)
                                }) else null,
                                onAuthorClick = { onOpenProfile(article.author.id) },
                                onShare = {
                                    container.analytics.log(AnalyticsEvent.Share("article", article.id))
                                    context.shareText(articleShareText(article))
                                },
                                // Its author or a super admin: edit / delete, as on the post's page.
                                ownerMenu = if (access.canEdit(article) || access.canDelete(article)) ({
                                    if (state.deletingId == article.id) {
                                        CircularProgressIndicator(Modifier.padding(12.dp).size(20.dp), color = c.primary, strokeWidth = 2.dp)
                                    } else {
                                        OwnerItemMenu(
                                            description = stringResource(R.string.manage_article),
                                            deleteTitle = stringResource(R.string.delete_article_title),
                                            deleteBody = stringResource(R.string.delete_article_body, article.displayTitle),
                                            onEdit = if (access.canEdit(article)) ({ onEditArticle(article) }) else null,
                                            onDelete = if (access.canDelete(article)) ({ vm.delete(article.id) }) else null,
                                            enabled = state.deletingId == null,
                                        )
                                    }
                                }) else null,
                            )
                        }
                        if (state.loadingMore) {
                            item {
                                Box(Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
                                    CircularProgressIndicator(Modifier.size(28.dp), color = c.primary)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/** [access] (built in AppNavigation) decides whether the author's status card and edit / delete controls show. */
@Composable
fun ArticleScreen(
    articleId: Long,
    onBack: () -> Unit,
    access: ContentAccess = ContentAccess.Guest,
    onEdit: () -> Unit = {},
    onDeleted: () -> Unit = onBack,
    onOpenProfile: (Long) -> Unit = {},
    /** Opened from a post's comment button: scroll to the comments and focus the field. */
    focusComments: Boolean = false,
    onLogin: () -> Unit = {},
) {
    val container = appContainer()
    val actions = rememberEngagementActions(onLogin)
    val signedIn = container.auth.currentUser.collectAsStateWithLifecycle().value != null
    val vm: ArticleViewModel = viewModel { ArticleViewModel(container.catalog, container.admin, articleId, container.analytics) }
    val state by vm.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val article = state.article
    val c = Aghour.colors
    val deletedMessage = stringResource(R.string.article_deleted)

    LaunchedEffect(state.deleted) {
        if (state.deleted) {
            Toast.makeText(context, deletedMessage, Toast.LENGTH_SHORT).show()
            onDeleted()
        }
    }

    if (article == null) {
        Column(Modifier.fillMaxSize().background(c.page)) {
            ScreenTitle(title = stringResource(R.string.tab_news), onBack = onBack)
            if (state.loading) SkeletonRows(2, Modifier.padding(16.dp)) else MessageBox(state.error ?: "", onRetry = vm::load)
        }
        return
    }

    var viewerStart by rememberSaveable { mutableStateOf<Int?>(null) }
    val live = withLiveEngagement(article)
    val commentsVm: CommentsViewModel = viewModel(key = "comments-$articleId") {
        CommentsViewModel(container.engagement, articleId, article.commentsCount)
    }
    val comments by commentsVm.state.collectAsStateWithLifecycle()
    LaunchedEffect(comments.actionError) {
        comments.actionError?.let {
            Toast.makeText(context, it, Toast.LENGTH_SHORT).show()
            commentsVm.actionErrorShown()
        }
    }
    val scroll = rememberScrollState()
    val commentFocus = remember { FocusRequester() }
    var focused by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(focusComments, comments.loading) {
        if (focusComments && !focused && !comments.loading) {
            focused = true
            scroll.animateScrollTo(scroll.maxValue)
            if (signedIn && live.can?.comment == true) runCatching { commentFocus.requestFocus() }
        }
    }
    Column(Modifier.fillMaxSize().background(c.page)) {
        ScreenTitle(title = stringResource(R.string.tab_news), onBack = onBack) {
            IconButton(onClick = {
                container.analytics.log(AnalyticsEvent.Share("article", article.id))
                context.shareText(articleShareText(article))
            }) {
                Icon(Icons.Outlined.Share, stringResource(R.string.share), tint = c.ink)
            }
            // The author's edit / delete, in a ⋮ beside share (like a market listing).
            OwnerItemMenu(
                description = stringResource(R.string.manage_article),
                deleteTitle = stringResource(R.string.delete_article_title),
                deleteBody = stringResource(R.string.delete_article_body, article.displayTitle),
                onEdit = if (access.canEdit(article)) onEdit else null,
                onDelete = if (access.canDelete(article)) vm::delete else null,
                enabled = !state.busy,
                tint = c.ink,
            )
        }
        Column(
            Modifier.weight(1f).fillMaxWidth().verticalScroll(scroll).padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                // Only its author can open an article that is not public yet: say where it stands.
                if (!isPublic(article)) {
                    SubmissionStatusCard(articleStatusBadge(article), pending = article.reviewStatus == "pending", rejectionReason = article.rejectionReason)
                }
                Row(
                    Modifier.clip(RoundedCornerShape(12.dp)).clickable { onOpenProfile(article.author.id) },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(Modifier.size(44.dp).clip(CircleShape)) { UserAvatar(article.author.name, article.author.avatarUrl, size = 44.dp) }
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(article.author.name, style = MaterialTheme.typography.titleSmall, color = c.ink, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                            if (article.author.verified) VerifiedBadge()
                        }
                        Text(formatDate(article.publishedAt), style = MaterialTheme.typography.labelSmall, color = c.muted)
                    }
                }
                if (article.hasTitle) {
                    Text(article.title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Black, color = c.ink, modifier = Modifier.asHeading())
                }
                Text(article.body, style = MaterialTheme.typography.bodyLarge.copy(lineHeight = 28.sp), color = c.ink)
            }
            PostImages(article.attachments, onOpen = { viewerStart = it })
            if (state.actionError != null) {
                Box(Modifier.padding(horizontal = 16.dp)) { ErrorBanner(state.actionError) }
            }
            // Reactions, save and share, then the comments: only on a published article (`can`).
            if (isPublic(article)) {
                Column {
                    EngagementCounts(live, onComments = null)
                    PostActionBar(
                        onShare = {
                            container.analytics.log(AnalyticsEvent.Share("article", article.id))
                            context.shareText(articleShareText(article))
                        },
                        myReaction = Reaction.fromKey(live.myReaction),
                        onReact = if (!signedIn || live.can?.react == true) ({ r -> actions.react(live, r) }) else null,
                        onComment = if (!signedIn || live.can?.comment == true) ({
                            actions.requireSignIn { runCatching { commentFocus.requestFocus() } }
                        }) else null,
                        isFavorite = live.isFavorite,
                        onFavorite = if (!signedIn || live.can?.favorite == true) ({
                            actions.toggleFavorite(FavoriteKind.Article, article.id, live.isFavorite)
                        }) else null,
                    )
                    HorizontalDivider(color = c.line)
                }
                CommentsSection(
                    state = comments,
                    onRetry = commentsVm::load,
                    onLoadMore = commentsVm::loadMore,
                    onEdit = commentsVm::edit,
                    onDelete = commentsVm::delete,
                    onOpenProfile = onOpenProfile,
                )
            }
        }
        if (isPublic(article) && (!signedIn || live.can?.comment == true)) {
            CommentInputBar(
                sending = comments.sending,
                signedIn = signedIn,
                focusRequester = commentFocus,
                onRequireSignIn = { actions.requireSignIn {} },
                onSend = commentsVm::send,
            )
        }
    }
    viewerStart?.let { start -> ImageViewer(article.attachments, start) { viewerStart = null } }
}

private fun articleShareText(article: ArticleDto) =
    if (article.hasTitle) "${article.title}\n\n${article.body}" else article.body
