package com.aghourservices.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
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
import com.aghourservices.ui.theme.accent
import com.aghourservices.ui.theme.categoryTone

/**
 * A category's image on its own soft colour (see categoryTone), or the logo without an image.
 * The default images are a black glyph on a light grey tile; they are redrawn in two tones (dark
 * pixels in the accent, light ones in the tile colour) so they sit on the tile in both themes.
 */
@Composable
fun CategoryTile(iconUrl: String?, iconKey: String?, size: Dp, modifier: Modifier = Modifier) {
    val tone = accent(categoryTone(iconKey))
    var loaded by remember(iconUrl) { mutableStateOf(false) }
    val filter = remember(tone) { duotone(dark = tone.fg, light = tone.bg) }
    Box(
        modifier.size(size).clip(RoundedCornerShape(size * 0.3f)).background(tone.bg),
        contentAlignment = Alignment.Center,
    ) {
        if (iconUrl != null) {
            AsyncImage(
                model = iconUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                colorFilter = filter,
                onState = { loaded = it is AsyncImagePainter.State.Success },
                modifier = Modifier.fillMaxSize(),
            )
        }
        if (!loaded) BrandMark(Modifier.size(size * 0.6f))
    }
}

/** Maps each pixel's brightness onto [dark]..[light]; the default tile grey (#EEEEEE) counts as fully light. */
private fun duotone(dark: Color, light: Color): ColorFilter {
    // Brightness of #EEEEEE is 0.933: scale so it reaches the light colour.
    val scale = 1f / 0.933f
    fun row(d: Float, l: Float) = floatArrayOf(
        (l - d) * 0.299f * scale, (l - d) * 0.587f * scale, (l - d) * 0.114f * scale, 0f, d * 255f,
    )
    return ColorFilter.colorMatrix(
        ColorMatrix(
            row(dark.red, light.red) + row(dark.green, light.green) + row(dark.blue, light.blue) +
                floatArrayOf(0f, 0f, 0f, 1f, 0f),
        ),
    )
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
 * The signed-in user's avatar (picture or first letter), or a person icon for a guest, with a
 * thin ring. [onClick] opens the profile; TalkBack reads [description].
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
    val shape = RoundedCornerShape(size * 0.33f)
    Box(
        modifier
            .border(2.dp, c.primary.copy(alpha = 0.35f), shape)
            .padding(3.dp)
            .clip(shape)
            .then(
                if (clickable) Modifier.clickable(role = Role.Button, onClickLabel = null, onClick = onClick)
                    .semantics { contentDescription = description }
                else Modifier
            ),
        contentAlignment = Alignment.Center,
    ) {
        if (name != null) {
            UserAvatar(name, avatarUrl, size = size - 6.dp)
        } else {
            Box(Modifier.size(size - 6.dp).background(c.primary, shape), contentAlignment = Alignment.Center) {
                Icon(Icons.Outlined.Person, contentDescription = null, tint = c.onPrimary, modifier = Modifier.size(size * 0.5f))
            }
        }
    }
}

/** Default spoken label for the profile button. */
@Composable
fun profileDescription(name: String?): String =
    if (name != null) stringResource(R.string.home_profile_description, name) else stringResource(R.string.tab_account)
