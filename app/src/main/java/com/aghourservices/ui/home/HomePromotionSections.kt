package com.aghourservices.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.aghourservices.R
import com.aghourservices.data.remote.FirmDto
import com.aghourservices.ui.components.Badge
import com.aghourservices.ui.components.FirmRow
import com.aghourservices.ui.components.SectionHeader
import com.aghourservices.ui.components.firmIconUrl
import com.aghourservices.ui.theme.Aghour

/** Presentation data for a future Home banner feed; this is not an API response model. */
data class HomeBannerItem(
    val id: String,
    val imageUrl: String,
    val title: String,
    val description: String? = null,
    val destination: String? = null,
)

/** Presentation data for a firm shown in the dedicated Home ads section. */
data class HomeAdItem(val firm: FirmDto)

@Composable
fun HomeBannersSection(
    banners: List<HomeBannerItem>,
    onBannerClick: (String?) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (banners.isEmpty()) return

    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SectionHeader(stringResource(R.string.home_banners))
        banners.forEach { banner ->
            Box(
                Modifier
                    .fillMaxWidth()
                    .aspectRatio(2f)
                    .clip(RoundedCornerShape(16.dp))
                    .background(Aghour.colors.surface2)
                    .clickable(onClickLabel = stringResource(R.string.open_home_banner)) {
                        onBannerClick(banner.destination)
                    },
            ) {
                AsyncImage(
                    model = banner.imageUrl,
                    contentDescription = listOfNotNull(
                        banner.title.takeIf(String::isNotBlank),
                        banner.description?.takeIf(String::isNotBlank),
                    ).joinToString(". ").ifBlank { null },
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.72f)),
                            ),
                        )
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = banner.title,
                        color = Color.White,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    banner.description?.takeIf(String::isNotBlank)?.let { description ->
                        Text(
                            text = description,
                            color = Color.White,
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun HomeAdsSection(
    ads: List<HomeAdItem>,
    onFirmClick: (FirmDto) -> Unit,
    categories: List<com.aghourservices.data.remote.CategoryDto>,
    modifier: Modifier = Modifier,
) {
    if (ads.isEmpty()) return

    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SectionHeader(stringResource(R.string.home_ads))
        ads.distinctBy { it.firm.id }.forEach { ad ->
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Badge(
                    text = stringResource(R.string.home_ad_label),
                    modifier = Modifier.align(Alignment.End),
                )
                FirmRow(
                    firm = ad.firm,
                    iconUrl = firmIconUrl(ad.firm, categories),
                    onClick = { onFirmClick(ad.firm) },
                )
            }
        }
    }
}
