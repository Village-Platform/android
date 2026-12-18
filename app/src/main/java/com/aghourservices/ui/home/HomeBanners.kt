package com.aghourservices.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import kotlinx.coroutines.launch
import com.aghourservices.R
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.material3.Text
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Icon
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.Icons
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.aghourservices.data.remote.HomeBannerDto
import com.aghourservices.ui.components.PhotoOrMark
import com.aghourservices.ui.components.apiAssetUrl
import com.aghourservices.ui.theme.Aghour
import kotlinx.coroutines.delay

/** Where a tap on a main banner goes: its dashboard `destination`, read by [bannerTarget]. */
sealed interface BannerTarget {
    data class Web(val url: String) : BannerTarget
    data class Firm(val id: Long) : BannerTarget
    data class Article(val id: Long) : BannerTarget
    data class Listing(val id: Long) : BannerTarget
    data class Category(val id: Long) : BannerTarget
}

private val SCREEN = Regex("""(firm|article|listing|category):(\d+)""")

/**
 * The server's formats (HomeBanner::DESTINATION): an http(s) link, or `firm:12`, `article:5`,
 * `listing:7`, `category:3`. Anything else, or nothing, leaves the banner untappable.
 */
fun bannerTarget(destination: String?): BannerTarget? {
    val value = destination?.trim().orEmpty()
    if (value.startsWith("https://") || value.startsWith("http://")) return BannerTarget.Web(value)
    val match = SCREEN.matchEntire(value) ?: return null
    val id = match.groupValues[2].toLongOrNull() ?: return null
    return when (match.groupValues[1]) {
        "firm" -> BannerTarget.Firm(id)
        "article" -> BannerTarget.Article(id)
        "listing" -> BannerTarget.Listing(id)
        else -> BannerTarget.Category(id)
    }
}

private const val SLIDE_MS = 5_000L

/**
 * «الإعلانات الرئيسية» at the top of Home: the dashboard's banners, sliding on their own when there
 * is more than one, with dots. A tap opens the banner's [BannerTarget].
 *
 * A banner can be an image or a short video ([BannerVideo]): the video plays on the current page
 * only, muted, by itself on Wi-Fi and after a tap on the play button on mobile data. A page whose
 * video is playing moves on when the clip ends rather than after [SLIDE_MS]. The banner's
 * description, when it has one, is written over the bottom of it.
 *
 * [leading] is an app-made page shown first, before the dashboard's banners (food delivery's slide).
 * It is drawn in the same frame (size, corners) and slides with them.
 */
@Composable
fun HomeBannerCarousel(
    banners: List<HomeBannerDto>,
    onOpen: (BannerTarget) -> Unit,
    modifier: Modifier = Modifier,
    leading: (@Composable () -> Unit)? = null,
) {
    val offset = if (leading != null) 1 else 0
    val count = banners.size + offset
    if (count == 0) return
    val c = Aghour.colors
    val context = LocalContext.current
    val pager = rememberPagerState { count }
    val scope = rememberCoroutineScope()
    // Banners whose video the user started by hand (on mobile data). Kept while Home is alive.
    var playRequested by rememberSaveable { mutableStateOf(setOf<Long>()) }
    val autoplay = remember(banners) { banners.associate { it.id to context.mayAutoplayVideo(it.videoUrl) } }
    fun playsVideo(banner: HomeBannerDto) = !banner.videoUrl.isNullOrBlank() && (autoplay[banner.id] == true || banner.id in playRequested)
    fun next() {
        if (count > 1) scope.launch { pager.animateScrollToPage((pager.settledPage + 1) % count) }
    }

    val current = banners.getOrNull(pager.settledPage - offset)
    if (count > 1 && (current == null || !playsVideo(current))) {
        // Restarts after a swipe, so a banner the user just moved to gets its full time.
        LaunchedEffect(pager.settledPage, count) {
            delay(SLIDE_MS)
            next()
        }
    }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        HorizontalPager(
            state = pager,
            contentPadding = PaddingValues(horizontal = 16.dp),
            pageSpacing = 10.dp,
            modifier = Modifier.fillMaxWidth(),
        ) { page ->
            if (leading != null && page == 0) {
                Box(Modifier.fillMaxWidth().aspectRatio(2f).clip(RoundedCornerShape(16.dp))) { leading() }
                return@HorizontalPager
            }
            val banner = banners[page - offset]
            val target = bannerTarget(banner.destination)
            val video = apiAssetUrl(banner.videoUrl)
            val description = bannerDescription(banner.description)
            Box(
                Modifier
                    .fillMaxWidth()
                    .aspectRatio(2f)
                    .clip(RoundedCornerShape(16.dp))
                    .then(if (target != null) Modifier.clickable { onOpen(target) } else Modifier)
                    .semantics { contentDescription = listOfNotNull(banner.title, description).joinToString("، ") },
            ) {
                val poster: @Composable () -> Unit = {
                    PhotoOrMark(apiAssetUrl(banner.imageUrl), Modifier.fillMaxSize(), markFraction = 0.3f)
                }
                if (video != null && page == pager.settledPage && playsVideo(banner)) {
                    BannerVideo(url = video, loop = count == 1, onEnded = ::next, modifier = Modifier.fillMaxSize(), poster = poster)
                } else {
                    poster()
                }
                if (description != null) {
                    // Text over a photo: fixed white on a dark fade, whatever the app theme.
                    Text(
                        description,
                        color = Color.White,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.65f))))
                            .padding(start = 14.dp, end = 14.dp, top = 22.dp, bottom = 10.dp),
                    )
                }
                if (video != null && !playsVideo(banner)) {
                    // On mobile data: the user decides whether to spend data on the clip.
                    Box(
                        Modifier
                            .align(Alignment.TopStart)
                            .padding(10.dp)
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.55f))
                            .clickable(onClickLabel = stringResource(R.string.banner_play_video)) { playRequested = playRequested + banner.id },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Filled.PlayArrow, contentDescription = stringResource(R.string.banner_play_video), tint = Color.White)
                    }
                }
            }
        }
        if (count > 1) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                repeat(count) { index ->
                    val selected = index == pager.currentPage
                    Box(
                        Modifier
                            .height(6.dp)
                            .width(if (selected) 18.dp else 6.dp)
                            .clip(CircleShape)
                            .background(if (selected) c.primary else c.line),
                    )
                }
            }
        }
    }
}
