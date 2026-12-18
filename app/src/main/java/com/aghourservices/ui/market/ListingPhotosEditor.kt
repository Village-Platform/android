package com.aghourservices.ui.market

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AddAPhoto
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import coil3.compose.AsyncImage
import com.aghourservices.R
import com.aghourservices.ui.components.apiAssetUrl
import com.aghourservices.ui.components.arabicNumber
import com.aghourservices.ui.theme.Aghour
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

private val TileSize = 84.dp
private val TileGap = 10.dp
private val TileShape = RoundedCornerShape(14.dp)

/**
 * The add tile ("n/5", gallery or camera) and the photos in order: the first is the cover. A long
 * press then a drag moves a photo; TalkBack gets "move earlier / later" actions instead.
 */
@Composable
fun ListingPhotosEditor(
    photos: List<FormPhoto>,
    onPickGallery: () -> Unit,
    onPickCamera: () -> Unit,
    onRemove: (FormPhoto) -> Unit,
    onMove: (from: Int, to: Int) -> Unit,
    max: Int = MAX_LISTING_PHOTOS,
) {
    val c = Aghour.colors
    val stepPx = with(LocalDensity.current) { (TileSize + TileGap).toPx() }
    // In RTL the row runs right to left: a drag to the right moves a photo towards the start.
    val direction = if (LocalLayoutDirection.current == LayoutDirection.Rtl) -1 else 1
    var dragged by remember { mutableIntStateOf(-1) }
    var dragOffset by remember { mutableFloatStateOf(0f) }

    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(TileGap)) {
        if (photos.size < max) AddTile(photos.size, max, onPickGallery, onPickCamera)
        photos.forEachIndexed { index, photo ->
            // The gesture below is keyed by the photo, so it outlives a move: read the current values.
            val currentIndex by rememberUpdatedState(index)
            val lastIndex by rememberUpdatedState(photos.lastIndex)
            val move by rememberUpdatedState(onMove)
            val isDragged = index == dragged
            val moveEarlier = stringResource(R.string.listing_form_move_earlier)
            val moveLater = stringResource(R.string.listing_form_move_later)
            val label = stringResource(R.string.listing_form_photo_label, arabicNumber(index + 1L))
            Box(
                Modifier
                    .zIndex(if (isDragged) 1f else 0f)
                    .graphicsLayer {
                        translationX = if (isDragged) dragOffset else 0f
                        scaleX = if (isDragged) 1.06f else 1f
                        scaleY = if (isDragged) 1.06f else 1f
                    }
                    .size(TileSize)
                    .clip(TileShape)
                    .background(c.surface2)
                    .pointerInput(photo.key) {
                        detectDragGesturesAfterLongPress(
                            onDragStart = { dragged = currentIndex; dragOffset = 0f },
                            onDrag = { change, amount ->
                                change.consume()
                                dragOffset += amount.x
                            },
                            onDragEnd = {
                                val from = currentIndex
                                val target = (from + (dragOffset / stepPx).roundToInt() * direction).coerceIn(0, lastIndex)
                                dragged = -1
                                dragOffset = 0f
                                move(from, target)
                            },
                            onDragCancel = { dragged = -1; dragOffset = 0f },
                        )
                    }
                    .semantics {
                        contentDescription = label
                        customActions = buildList {
                            if (index > 0) add(CustomAccessibilityAction(moveEarlier) { onMove(index, index - 1); true })
                            if (index < photos.lastIndex) add(CustomAccessibilityAction(moveLater) { onMove(index, index + 1); true })
                        }
                    },
            ) {
                PhotoThumb(photo)
                if (index == 0) {
                    Text(
                        stringResource(R.string.listing_form_cover),
                        color = c.onPrimary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(6.dp)
                            .background(c.primary, RoundedCornerShape(50))
                            .padding(horizontal = 7.dp, vertical = 1.dp),
                    )
                }
                Box(
                    Modifier
                        .align(Alignment.TopEnd)
                        .size(36.dp)
                        .clickable(role = Role.Button) { onRemove(photo) },
                    contentAlignment = Alignment.Center,
                ) {
                    Box(Modifier.size(24.dp).clip(CircleShape).background(Color.Black.copy(alpha = 0.6f)), contentAlignment = Alignment.Center) {
                        Icon(
                            Icons.Outlined.Close,
                            contentDescription = stringResource(R.string.listing_form_remove_photo, arabicNumber(index + 1L)),
                            tint = Color.White,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AddTile(count: Int, max: Int, onPickGallery: () -> Unit, onPickCamera: () -> Unit) {
    val c = Aghour.colors
    var menu by remember { mutableStateOf(false) }
    Box {
        Column(
            Modifier
                .size(TileSize)
                .clip(TileShape)
                .background(c.surface)
                .border(1.5.dp, c.line, TileShape)
                .clickable(role = Role.Button) { menu = true }
                .semantics(mergeDescendants = true) {},
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Icon(Icons.Outlined.AddAPhoto, contentDescription = stringResource(R.string.listing_form_add_photo), tint = c.brand, modifier = Modifier.size(24.dp))
            Text(
                stringResource(R.string.listing_form_photo_count, arabicNumber(count.toLong()), arabicNumber(max.toLong())),
                color = c.muted,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
            )
        }
        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }, containerColor = c.surface) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.listing_form_from_gallery), color = c.ink) },
                leadingIcon = { Icon(Icons.Outlined.PhotoLibrary, null, tint = c.brand) },
                onClick = { menu = false; onPickGallery() },
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.listing_form_from_camera), color = c.ink) },
                leadingIcon = { Icon(Icons.Outlined.PhotoCamera, null, tint = c.brand) },
                onClick = { menu = false; onPickCamera() },
            )
        }
    }
}

@Composable
private fun PhotoThumb(photo: FormPhoto) {
    val c = Aghour.colors
    when (photo) {
        is FormPhoto.Existing -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Icon(Icons.Outlined.Image, contentDescription = null, tint = c.muted, modifier = Modifier.size(28.dp))
            AsyncImage(model = apiAssetUrl(photo.url), contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        }
        is FormPhoto.Picked -> {
            val bitmap by produceState<ImageBitmap?>(null, photo.path) { value = loadThumbnail(photo.path) }
            bitmap?.let { Image(it, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize()) }
        }
    }
}

/** A small decode of a picked photo's file, for its tile. */
private suspend fun loadThumbnail(path: String): ImageBitmap? = withContext(Dispatchers.IO) {
    runCatching {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(path, bounds)
        var sample = 1
        while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= 256) sample *= 2
        BitmapFactory.decodeFile(path, BitmapFactory.Options().apply { inSampleSize = sample })?.asImageBitmap()
    }.getOrNull()
}
