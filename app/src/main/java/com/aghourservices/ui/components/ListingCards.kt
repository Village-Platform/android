package com.aghourservices.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import kotlinx.coroutines.delay
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.key
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import coil3.compose.AsyncImagePainter
import androidx.compose.material.icons.filled.Verified
import androidx.compose.ui.res.stringResource
import com.aghourservices.R
import com.aghourservices.data.remote.DealType
import com.aghourservices.data.remote.ListingCondition
import com.aghourservices.data.remote.ListingDto
import com.aghourservices.ui.theme.Aghour

private val CardShape = RoundedCornerShape(16.dp)
private val ImageHeight = 120.dp

/**
 * A listing in the market grid, the Home row and favorites: cover photo with the condition on it,
 * the title on two lines, the price in green and how long ago it was posted.
 */
@Composable
fun ListingCard(listing: ListingDto, onClick: () -> Unit, modifier: Modifier = Modifier) =
    ListingCard(
        title = listing.displayTitle,
        coverThumbUrl = listing.coverThumbUrl,
        price = listing.price,
        priceType = listing.priceType,
        condition = listing.conditionEnum,
        createdAt = listing.createdAt,
        onClick = onClick,
        modifier = modifier,
        realEstate = listing.takeIf { it.isRealEstate }?.let {
            RealEstateCardInfo(
                deal = it.dealTypeEnum,
                priceText = it.priceText.orEmpty(),
                facts = it.facts.take(2).joinToString(" · "),
                inspected = it.isInspected,
            )
        },
    )

/** What a real estate card shows instead of the condition and the plain price. */
data class RealEstateCardInfo(val deal: DealType?, val priceText: String, val facts: String, val inspected: Boolean)

@Composable
fun dealLabel(deal: DealType): String = stringResource(if (deal == DealType.RENT) R.string.real_estate_for_rent else R.string.real_estate_for_sale)

/** [ListingCard] from its fields, for payloads lighter than [ListingDto] (Home's market row). */
@Composable
fun ListingCard(
    title: String,
    coverThumbUrl: String?,
    price: Int?,
    priceType: String,
    condition: ListingCondition?,
    createdAt: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    realEstate: RealEstateCardInfo? = null,
) {
    val c = Aghour.colors
    val spokenPrice = realEstate?.priceText ?: listingPriceSpoken(price, priceType)
    Column(
        modifier
            .clip(CardShape)
            .background(c.surface)
            .border(1.dp, c.line, CardShape)
            .clickable(role = Role.Button, onClick = onClick),
    ) {
        Box(Modifier.fillMaxWidth().height(ImageHeight)) {
            ListingCover(apiAssetUrl(coverThumbUrl))
            val tag = realEstate?.deal?.let { dealLabel(it) } ?: condition?.let { conditionLabel(it) }
            tag?.let { tag ->
                Text(
                    tag,
                    color = c.ink,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(8.dp)
                        .background(c.page.copy(alpha = 0.85f), RoundedCornerShape(50))
                        .padding(horizontal = 8.dp, vertical = 2.dp),
                )
            }
            if (realEstate?.inspected == true) {
                Icon(
                    Icons.Filled.Verified,
                    contentDescription = stringResource(R.string.real_estate_inspected),
                    tint = c.brand,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(8.dp)
                        .background(c.page.copy(alpha = 0.85f), RoundedCornerShape(50))
                        .padding(3.dp)
                        .size(16.dp),
                )
            }
        }
        Column(Modifier.padding(start = 12.dp, end = 12.dp, top = 10.dp, bottom = 12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                title,
                color = c.ink,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                lineHeight = 20.sp,
                minLines = 2,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (realEstate != null) {
                Text(
                    realEstate.priceText,
                    color = c.brand,
                    fontSize = 14.sp,
                    lineHeight = 19.sp,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (realEstate.facts.isNotEmpty()) Text(realEstate.facts, color = c.ink, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            } else Text(
                // The card is too narrow for the negotiable note; the details page shows it.
                listingPrice(price, priceType, withNegotiableNote = false),
                modifier = Modifier.semantics { contentDescription = spokenPrice },
                color = c.brand,
                fontSize = 16.sp,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(relativeTime(createdAt), color = c.muted, fontSize = 12.sp, maxLines = 1)
        }
    }
}

/**
 * The cover photo, with a neutral tile and a picture icon while it loads, when it fails, or without
 * one. A failed load (a weak village connection) is tried again a few times, a little later each time.
 */
@Composable
private fun ListingCover(url: String?) {
    val c = Aghour.colors
    var loaded by remember(url) { mutableStateOf(false) }
    var attempt by remember(url) { mutableIntStateOf(0) }
    var failed by remember(url) { mutableStateOf(false) }
    LaunchedEffect(failed, attempt) {
        if (failed && attempt < MAX_IMAGE_RETRIES) {
            delay((attempt + 1) * 2_000L)
            failed = false
            attempt++
        }
    }
    Box(Modifier.fillMaxSize().background(c.surface2), contentAlignment = Alignment.Center) {
        if (!loaded) Icon(Icons.Outlined.Image, contentDescription = null, tint = c.muted, modifier = Modifier.size(34.dp))
        if (url != null) {
            // A new key makes a new request: Coil does not try a failed one again by itself.
            key(attempt) {
                AsyncImage(
                    model = url,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    onState = {
                        loaded = it is AsyncImagePainter.State.Success
                        if (it is AsyncImagePainter.State.Error) failed = true
                    },
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
    }
}

private const val MAX_IMAGE_RETRIES = 3

/** Placeholder cards shaped like [ListingCard], in rows of [columns]. */
@Composable
fun ListingGridSkeleton(modifier: Modifier = Modifier, rows: Int = 3, columns: Int = 2) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        repeat(rows) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                repeat(columns) { ListingCardSkeleton(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
fun ListingCardSkeleton(modifier: Modifier = Modifier, width: Dp? = null) {
    val c = Aghour.colors
    Column(
        modifier
            .then(if (width != null) Modifier.width(width) else Modifier)
            .clip(CardShape)
            .background(c.surface)
            .border(1.dp, c.line, CardShape),
    ) {
        Box(Modifier.fillMaxWidth().height(ImageHeight).shimmer())
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(Modifier.fillMaxWidth().height(14.dp).clip(RoundedCornerShape(6.dp)).shimmer())
            Box(Modifier.width(70.dp).height(14.dp).clip(RoundedCornerShape(6.dp)).shimmer())
            Box(Modifier.width(50.dp).height(10.dp).clip(RoundedCornerShape(6.dp)).shimmer())
        }
    }
}
