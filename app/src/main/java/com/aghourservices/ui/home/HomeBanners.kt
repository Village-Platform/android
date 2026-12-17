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
 * «الإعلانات الرئيسية» at the top of Home: the dashboard's images, sliding on their own every few
 * seconds when there is more than one, with dots. A tap opens the banner's [BannerTarget].
 */
@Composable
fun HomeBannerCarousel(banners: List<HomeBannerDto>, onOpen: (BannerTarget) -> Unit, modifier: Modifier = Modifier) {
    if (banners.isEmpty()) return
    val c = Aghour.colors
    val pager = rememberPagerState { banners.size }
    if (banners.size > 1) {
        // Restarts after a swipe, so a banner the user just moved to gets its full time.
        LaunchedEffect(pager.settledPage, banners.size) {
            delay(SLIDE_MS)
            pager.animateScrollToPage((pager.settledPage + 1) % banners.size)
        }
    }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        HorizontalPager(
            state = pager,
            contentPadding = PaddingValues(horizontal = 16.dp),
            pageSpacing = 10.dp,
            modifier = Modifier.fillMaxWidth(),
        ) { page ->
            val banner = banners[page]
            val target = bannerTarget(banner.destination)
            Box(
                Modifier
                    .fillMaxWidth()
                    .aspectRatio(2f)
                    .clip(RoundedCornerShape(16.dp))
                    .then(if (target != null) Modifier.clickable { onOpen(target) } else Modifier)
                    .semantics { contentDescription = banner.title },
            ) {
                PhotoOrMark(apiAssetUrl(banner.imageUrl), Modifier.fillMaxSize(), markFraction = 0.3f)
            }
        }
        if (banners.size > 1) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                repeat(banners.size) { index ->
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
