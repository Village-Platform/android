package com.aghourservices.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.layout.ContentScale
import coil3.compose.AsyncImage
import coil3.compose.AsyncImagePainter
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.aghourservices.R
import com.aghourservices.data.remote.FirmDto
import com.aghourservices.ui.theme.Aghour

/**
 * Category tile (design system): a rounded square in `primary` at 10 % behind the category image
 * from the API (padding 8 %, contained), radius 32 % of the size. No image, or still loading,
 * shows the app mark at 66 %. [iconKey] is unused since tiles stopped having per-category colours.
 */
@Composable
@Suppress("UNUSED_PARAMETER")
fun CategoryTile(iconUrl: String?, iconKey: String?, size: Dp, modifier: Modifier = Modifier) {
    val c = Aghour.colors
    var loaded by remember(iconUrl) { mutableStateOf(false) }
    Box(
        modifier.size(size).clip(RoundedCornerShape(size * 0.32f)).background(c.primary.copy(alpha = 0.10f)),
        contentAlignment = Alignment.Center,
    ) {
        if (iconUrl != null) {
            AsyncImage(
                model = iconUrl,
                contentDescription = null,
                contentScale = ContentScale.Fit,
                onState = { loaded = it is AsyncImagePainter.State.Success },
                modifier = Modifier.fillMaxSize().padding(size * 0.08f),
            )
        }
        if (!loaded) BrandMark(Modifier.size(size * 0.66f))
    }
}

/**
 * The firm's open / closed line from the server ("مفتوح · يقفل ١٢ بالليل"): green while open, red
 * while closed, muted for a note with unknown hours. Nothing when the server sent no text.
 */
@Composable
fun FirmStatusLine(firm: FirmDto, modifier: Modifier = Modifier) {
    val text = firm.statusText?.takeIf { it.isNotBlank() } ?: return
    val c = Aghour.colors
    Text(
        text,
        modifier = modifier,
        color = when (firm.isOpenNow) {
            true -> c.ok
            false -> c.bad
            null -> c.muted
        },
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.Bold,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}

/**
 * The signed-in user's picture (or letter avatar) in a circle, or for a guest a person icon on
 * `surface2` (design system, Home header). [onClick] opens the profile; TalkBack reads [description].
 */
@Composable
fun ProfileAvatar(
    name: String?,
    avatarUrl: String?,
    size: Dp,
    description: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    clickable: Boolean = true,
) {
    val c = Aghour.colors
    Box(
        modifier
            .size(size)
            .clip(CircleShape)
            .then(
                if (clickable) Modifier.clickable(role = Role.Button, onClick = onClick)
                    .semantics { contentDescription = description }
                else Modifier
            ),
        contentAlignment = Alignment.Center,
    ) {
        if (name != null) {
            UserAvatar(name, avatarUrl, size = size)
        } else {
            Box(Modifier.size(size).background(c.surface2, CircleShape), contentAlignment = Alignment.Center) {
                Icon(Icons.Outlined.Person, contentDescription = null, tint = c.muted, modifier = Modifier.size(size * 0.5f))
            }
        }
    }
}

/** Default spoken label for the profile button. */
@Composable
fun profileDescription(name: String?): String =
    if (name != null) stringResource(R.string.home_profile_description, name) else stringResource(R.string.tab_account)
