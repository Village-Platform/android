package com.aghourservices.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Matrix
import android.os.Build
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.RotateRight
import androidx.compose.material.icons.outlined.AddPhotoAlternate
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlin.math.min
import androidx.core.graphics.createBitmap
import androidx.exifinterface.media.ExifInterface
import coil3.compose.AsyncImage
import com.aghourservices.R
import com.aghourservices.data.remote.ApiResult
import com.aghourservices.data.remote.AttachmentDto
import com.aghourservices.ui.theme.Aghour
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import kotlin.math.max

/** Mirrors ImageAttachments::MAX on the server; the server still enforces it (422). */
const val MAX_ATTACHMENTS = 5

/** A server path (attachment or avatar url) as an absolute URL on the API host. */
fun apiAssetUrl(path: String?): String? = categoryIconUrl(path)

// ---------------------------------------------------------------- loading a picked photo

private const val PHOTO_MAX_PX = 1920

/** Start here; step down only while the encoded photo is over [PHOTO_TARGET_BYTES]. */
private const val PHOTO_QUALITY = 90
private const val PHOTO_MIN_QUALITY = 80
private const val PHOTO_TARGET_BYTES = 1_000_000

/**
 * Reads a picked photo and re-encodes it for upload: at most 1920px on its long side (Full HD,
 * sharp on any phone screen), turned upright, WebP on Android 11+ and JPEG before that. A phone
 * photo of several MB comes out at a few hundred KB, far under the server's 4MB cap and cheap on
 * a village mobile connection.
 *
 * Quality starts at 90 and steps down by 5, never below 80, only while the result is over 1MB.
 * WebP at the same quality is about a quarter smaller than JPEG, so newer phones keep more detail
 * per byte. Re-encoding also drops the original's metadata, GPS location included, which must
 * never leave the phone inside a public image.
 *
 * Decoded with inSampleSize, so a big photo never loads at full size. null = unreadable.
 * [imagePart] reads the format back from the bytes.
 */
suspend fun loadPhotoForUpload(context: Context, uri: Uri, maxPx: Int = PHOTO_MAX_PX): ByteArray? = withContext(Dispatchers.IO) {
    runCatching {
        val resolver = context.contentResolver
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        val largest = max(bounds.outWidth, bounds.outHeight)
        if (largest <= 0) return@runCatching null

        var sample = 1
        while (largest / (sample * 2) >= maxPx) sample *= 2
        val decoded = resolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample })
        } ?: return@runCatching null

        val scale = (maxPx.toFloat() / max(decoded.width, decoded.height)).coerceAtMost(1f)
        val rotation = resolver.openInputStream(uri)?.use { exifRotation(it) } ?: 0
        encodeForUpload(upright(decoded, scale, rotation))
    }.getOrNull()
}

/** Degrees the camera recorded the photo turned by; BitmapFactory ignores this tag. */
private fun exifRotation(input: java.io.InputStream): Int =
    when (ExifInterface(input).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
        ExifInterface.ORIENTATION_ROTATE_90, ExifInterface.ORIENTATION_TRANSPOSE -> 90
        ExifInterface.ORIENTATION_ROTATE_180 -> 180
        ExifInterface.ORIENTATION_ROTATE_270, ExifInterface.ORIENTATION_TRANSVERSE -> 270
        else -> 0
    }

/** Scales and rotates in one filtered pass, so the photo is resampled only once. */
private fun upright(bitmap: Bitmap, scale: Float, rotation: Int): Bitmap {
    if (scale >= 1f && rotation == 0) return bitmap
    val matrix = Matrix().apply {
        postScale(scale, scale)
        postRotate(rotation.toFloat())
    }
    return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
}

private fun encodeForUpload(photo: Bitmap): ByteArray {
    val webp = Build.VERSION.SDK_INT >= Build.VERSION_CODES.R
    // JPEG has no transparency: without a white backing, a transparent PNG turns black.
    val source = if (!webp && photo.hasAlpha()) onWhite(photo) else photo
    @Suppress("NewApi") // only reached on Android 11+, where WEBP_LOSSY exists
    val format = if (webp) Bitmap.CompressFormat.WEBP_LOSSY else Bitmap.CompressFormat.JPEG
    var quality = PHOTO_QUALITY
    while (true) {
        val bytes = ByteArrayOutputStream().use { out ->
            source.compress(format, quality, out)
            out.toByteArray()
        }
        if (bytes.size <= PHOTO_TARGET_BYTES || quality <= PHOTO_MIN_QUALITY) return bytes
        quality -= 5
    }
}

private fun onWhite(photo: Bitmap): Bitmap =
    createBitmap(photo.width, photo.height).also {
        AndroidCanvas(it).apply {
            drawColor(android.graphics.Color.WHITE)
            drawBitmap(photo, 0f, 0f, null)
        }
    }

// ---------------------------------------------------------------- editing (forms)

/**
 * The images of a firm or article while its form is open. Nothing is sent until Save: then
 * [applyAttachments] removes [removed] and uploads [added], one request per image.
 */
data class AttachmentsDraft(
    val existing: List<AttachmentDto> = emptyList(),
    val removed: Set<Long> = emptySet(),
    val added: List<ByteArray> = emptyList(),
) {
    val kept: List<AttachmentDto> get() = existing.filter { it.id !in removed }
    val count: Int get() = kept.size + added.size
    val remaining: Int get() = (MAX_ATTACHMENTS - count).coerceAtLeast(0)
    val hasChanges: Boolean get() = removed.isNotEmpty() || added.isNotEmpty()

    fun add(images: List<ByteArray>) = copy(added = added + images.take(remaining))
    fun removeExisting(id: Long) = copy(removed = removed + id)
    fun removeAdded(index: Int) = copy(added = added.filterIndexed { i, _ -> i != index })
}

/** Where [applyAttachments] stopped: [draft] holds what is still to do, [error] the server's message. */
data class AttachmentsResult<T>(val draft: AttachmentsDraft, val last: T?, val error: String?)

/**
 * Sends a draft for a saved record: removals first (they free slots), then each new image.
 * Stops at the first failure and returns what is left, so pressing Save again retries only that.
 * [last] is the record as the server returned it after the last successful call: an added image
 * may have sent it back to review.
 */
suspend fun <T> applyAttachments(
    draft: AttachmentsDraft,
    remove: suspend (Long) -> ApiResult<T>,
    add: suspend (ByteArray) -> ApiResult<T>,
    attachmentsOf: (T) -> List<AttachmentDto>,
): AttachmentsResult<T> {
    var left = draft
    var last: T? = null
    for (id in draft.removed) {
        when (val r = remove(id)) {
            is ApiResult.Success -> {
                last = r.data
                left = left.copy(existing = attachmentsOf(r.data), removed = left.removed - id)
            }
            is ApiResult.Failure -> return AttachmentsResult(left, last, r.message)
        }
    }
    for (image in draft.added) {
        when (val r = add(image)) {
            is ApiResult.Success -> {
                last = r.data
                left = left.copy(existing = attachmentsOf(r.data), added = left.added.drop(1))
            }
            is ApiResult.Failure -> return AttachmentsResult(left, last, r.message)
        }
    }
    return AttachmentsResult(left, last, null)
}

/** Thumbnails of a draft with remove buttons, and an add tile while there is room (system photo picker). */
@Composable
fun AttachmentsEditor(
    draft: AttachmentsDraft,
    onAdd: (List<ByteArray>) -> Unit,
    onUnreadable: () -> Unit,
    onRemoveExisting: (Long) -> Unit,
    onRemoveAdded: (Int) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val c = Aghour.colors
    val handle: (List<Uri>) -> Unit = { uris ->
        if (uris.isNotEmpty()) scope.launch {
            val images = uris.map { loadPhotoForUpload(context, it) }
            if (images.any { it == null }) onUnreadable()
            onAdd(images.filterNotNull())
        }
    }
    // PickMultipleVisualMedia needs a limit of at least 2.
    val pickMany = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(MAX_ATTACHMENTS), handle)
    val pickOne = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri -> handle(listOfNotNull(uri)) }

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            stringResource(R.string.attachments_label, draft.count, MAX_ATTACHMENTS),
            style = MaterialTheme.typography.labelMedium,
            color = c.muted,
        )
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(vertical = 2.dp)) {
            itemsIndexed(draft.kept, key = { _, a -> "e${a.id}" }) { _, attachment ->
                Thumb(onRemove = { onRemoveExisting(attachment.id) }) {
                    AsyncImage(
                        model = apiAssetUrl(attachment.url),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
            itemsIndexed(draft.added) { index, bytes ->
                Thumb(onRemove = { onRemoveAdded(index) }) {
                    val bitmap = remember(bytes) { BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap() }
                    if (bitmap != null) Image(bitmap, null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                }
            }
            if (draft.remaining > 0) {
                item(key = "add") {
                    Box(
                        Modifier.size(84.dp).clip(RoundedCornerShape(14.dp)).background(c.surface2)
                            .border(1.dp, c.line, RoundedCornerShape(14.dp))
                            .clickable {
                                val request = PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                if (draft.remaining >= 2) pickMany.launch(request) else pickOne.launch(request)
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Outlined.AddPhotoAlternate, stringResource(R.string.add_images), tint = c.brand)
                    }
                }
            }
        }
    }
}

@Composable
private fun Thumb(onRemove: () -> Unit, content: @Composable () -> Unit) {
    Box(Modifier.size(84.dp).clip(RoundedCornerShape(14.dp)).background(Aghour.colors.surface2)) {
        content()
        Box(
            Modifier.align(Alignment.TopEnd).padding(4.dp).size(24.dp).clip(CircleShape)
                .background(Color.Black.copy(alpha = 0.55f)).clickable(onClick = onRemove),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Outlined.Close, stringResource(R.string.remove_image), tint = Color.White, modifier = Modifier.size(16.dp))
        }
    }
}

// ---------------------------------------------------------------- showing (detail screens)

/** A row of a firm's or article's images; a tap opens them full screen. Nothing when there are none. */
@Composable
fun AttachmentsGallery(attachments: List<AttachmentDto>, modifier: Modifier = Modifier, height: Dp = 150.dp) {
    if (attachments.isEmpty()) return
    var opened by rememberSaveable { mutableStateOf<Int?>(null) }
    LazyRow(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        itemsIndexed(attachments, key = { _, a -> a.id }) { index, attachment ->
            AsyncImage(
                model = apiAssetUrl(attachment.url),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.size(width = height * 1.3f, height = height).clip(RoundedCornerShape(16.dp))
                    .background(Aghour.colors.surface2).clickable { opened = index },
            )
        }
    }
    opened?.let { start -> ImageViewer(attachments, start) { opened = null } }
}

@Composable
private fun ImageViewer(attachments: List<AttachmentDto>, start: Int, onClose: () -> Unit) {
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        val pager = rememberPagerState(initialPage = start) { attachments.size }
        Box(Modifier.fillMaxSize().background(Color.Black)) {
            HorizontalPager(pager, Modifier.fillMaxSize()) { page ->
                AsyncImage(
                    model = apiAssetUrl(attachments[page].url),
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize(),
                )
            }
            Box(
                Modifier.align(Alignment.TopStart).padding(16.dp).size(40.dp).clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.15f)).clickable(onClick = onClose),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Outlined.Close, stringResource(R.string.close), tint = Color.White)
            }
            Text(
                stringResource(R.string.image_counter, pager.currentPage + 1, attachments.size),
                color = Color.White,
                modifier = Modifier.align(Alignment.BottomCenter).padding(24.dp),
            )
        }
    }
}

/** The user's picture, or the letter avatar when there is none (or it fails to load). */
@Composable
fun UserAvatar(
    name: String,
    avatarUrl: String?,
    size: Dp = 56.dp,
    onClick: (() -> Unit)? = null,
) {
    val url = apiAssetUrl(avatarUrl)
    val shape = RoundedCornerShape(size * 0.28f)
    val baseModifier = Modifier
        .size(size)
        .clip(shape)
        .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)

    if (url == null) {
        Box(baseModifier) {
            LetterAvatar(name, size)
        }
        return
    }
    Box(baseModifier) {
        LetterAvatar(name, size)
        AsyncImage(model = url, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
    }
}

/** Decodes a Uri into an upright Bitmap (max 2048px) for cropping/editing. */
suspend fun loadBitmapFromUri(context: Context, uri: Uri, maxPx: Int = 2048): Bitmap? = withContext(Dispatchers.IO) {
    runCatching {
        val resolver = context.contentResolver
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        val largest = max(bounds.outWidth, bounds.outHeight)
        if (largest <= 0) return@runCatching null

        var sample = 1
        while (largest / (sample * 2) >= maxPx) sample *= 2
        val decoded = resolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample })
        } ?: return@runCatching null

        val rotation = resolver.openInputStream(uri)?.use { exifRotation(it) } ?: 0
        upright(decoded, 1f, rotation)
    }.getOrNull()
}

/** Full-screen viewer for a single image (e.g. avatar) with pinch-to-zoom and pan. */
@Composable
fun SingleImageViewer(imageUrl: String?, onClose: () -> Unit) {
    val url = apiAssetUrl(imageUrl) ?: return
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        var scale by remember { mutableFloatStateOf(1f) }
        var offset by remember { mutableStateOf(Offset.Zero) }

        Box(
            Modifier
                .fillMaxSize()
                .background(Color.Black)
                .statusBarsPadding()
                .navigationBarsPadding()
                .pointerInput(Unit) {
                    detectTransformGestures { _, pan, zoom, _ ->
                        scale = (scale * zoom).coerceIn(1f, 4f)
                        if (scale == 1f) {
                            offset = Offset.Zero
                        } else {
                            offset += pan
                        }
                    }
                },
            contentAlignment = Alignment.Center,
        ) {
            AsyncImage(
                model = url,
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer(
                        scaleX = scale,
                        scaleY = scale,
                        translationX = offset.x,
                        translationY = offset.y,
                    ),
            )
            Box(
                Modifier
                    .align(Alignment.TopStart)
                    .padding(16.dp)
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.2f))
                    .clickable(onClick = onClose),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Outlined.Close, stringResource(R.string.close), tint = Color.White)
            }
        }
    }
}

@Composable
fun AvatarCropDialog(
    bitmap: Bitmap,
    onConfirm: (ByteArray) -> Unit,
    onCancel: () -> Unit,
) {
    var rotationDegrees by remember { mutableIntStateOf(0) }
    var userScale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    var processing by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val c = Aghour.colors

    val rotatedBitmap = remember(bitmap, rotationDegrees) {
        if (rotationDegrees % 360 == 0) bitmap
        else {
            val matrix = Matrix().apply { postRotate(rotationDegrees.toFloat()) }
            Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
        }
    }

    Dialog(
        onDismissRequest = onCancel,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        BoxWithConstraints(
            Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.95f))
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            val screenWidthPx = constraints.maxWidth.toFloat()
            val screenHeightPx = constraints.maxHeight.toFloat()
            val cropSizePx = (min(screenWidthPx, screenHeightPx) * 0.75f).coerceAtMost(320.dp.value * density.density)

            val bmpW = rotatedBitmap.width.toFloat()
            val bmpH = rotatedBitmap.height.toFloat()

            val baseScale = max(cropSizePx / bmpW, cropSizePx / bmpH)
            val currentTotalScale = baseScale * userScale

            val dispW = bmpW * currentTotalScale
            val dispH = bmpH * currentTotalScale

            val maxOffsetX = max(0f, (dispW - cropSizePx) / 2f)
            val maxOffsetY = max(0f, (dispH - cropSizePx) / 2f)

            val clampedOffset = Offset(
                x = offset.x.coerceIn(-maxOffsetX, maxOffsetX),
                y = offset.y.coerceIn(-maxOffsetY, maxOffsetY),
            )

            Column(Modifier.fillMaxSize()) {
                // Header
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = onCancel) {
                        Icon(Icons.Outlined.Close, contentDescription = stringResource(R.string.close), tint = Color.White)
                    }
                    Text(
                        stringResource(R.string.crop_photo),
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                    )
                    Spacer(Modifier.width(48.dp))
                }

                // Interactive Crop Area
                Box(
                    Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .pointerInput(rotatedBitmap) {
                            detectTransformGestures { _, pan, zoom, _ ->
                                userScale = (userScale * zoom).coerceIn(1f, 4f)
                                offset += pan
                            }
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Image(
                        bitmap = rotatedBitmap.asImageBitmap(),
                        contentDescription = null,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .size((cropSizePx / density.density).dp)
                            .graphicsLayer(
                                scaleX = userScale,
                                scaleY = userScale,
                                translationX = clampedOffset.x,
                                translationY = clampedOffset.y,
                            ),
                    )

                    Canvas(Modifier.fillMaxSize()) {
                        val centerX = size.width / 2f
                        val centerY = size.height / 2f
                        val radius = cropSizePx / 2f

                        val circlePath = Path().apply {
                            addOval(Rect(center = Offset(centerX, centerY), radius = radius))
                        }
                        clipPath(circlePath, clipOp = ClipOp.Difference) {
                            drawRect(Color.Black.copy(alpha = 0.7f))
                        }

                        drawCircle(
                            color = Color.White.copy(alpha = 0.8f),
                            radius = radius,
                            center = Offset(centerX, centerY),
                            style = Stroke(width = 2.dp.toPx()),
                        )
                    }
                }

                // Controls Footer
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 20.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TextButton(onClick = {
                        rotationDegrees = (rotationDegrees + 90) % 360
                        userScale = 1f
                        offset = Offset.Zero
                    }) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.AutoMirrored.Outlined.RotateRight, contentDescription = null, tint = Color.White)
                            Spacer(Modifier.width(6.dp))
                            Text(stringResource(R.string.rotate), color = Color.White)
                        }
                    }

                    if (processing) {
                        CircularProgressIndicator(color = c.primary)
                    } else {
                        GoldButton(
                            text = stringResource(R.string.confirm),
                            onClick = {
                                processing = true
                                scope.launch(Dispatchers.Default) {
                                    val bytes = cropBitmapAndEncode(
                                        rotatedBitmap = rotatedBitmap,
                                        userScale = userScale,
                                        offset = clampedOffset,
                                        cropSizePx = cropSizePx,
                                    )
                                    withContext(Dispatchers.Main) {
                                        processing = false
                                        if (bytes != null) onConfirm(bytes) else onCancel()
                                    }
                                }
                            },
                            modifier = Modifier.width(130.dp),
                        )
                    }
                }
            }
        }
    }
}

private fun cropBitmapAndEncode(
    rotatedBitmap: Bitmap,
    userScale: Float,
    offset: Offset,
    cropSizePx: Float,
): ByteArray? {
    return runCatching {
        val bmpW = rotatedBitmap.width.toFloat()
        val bmpH = rotatedBitmap.height.toFloat()

        val baseScale = max(cropSizePx / bmpW, cropSizePx / bmpH)
        val totalScale = baseScale * userScale

        val dispW = bmpW * totalScale
        val dispH = bmpH * totalScale

        val dispX = (cropSizePx - dispW) / 2f + offset.x
        val dispY = (cropSizePx - dispH) / 2f + offset.y

        val cropW = (cropSizePx / totalScale).coerceAtMost(bmpW)
        val cropH = (cropSizePx / totalScale).coerceAtMost(bmpH)

        val cropX = (-dispX / totalScale).coerceIn(0f, bmpW - cropW)
        val cropY = (-dispY / totalScale).coerceIn(0f, bmpH - cropH)

        val intX = cropX.toInt().coerceIn(0, rotatedBitmap.width - 1)
        val intY = cropY.toInt().coerceIn(0, rotatedBitmap.height - 1)
        val intW = cropW.toInt().coerceIn(1, rotatedBitmap.width - intX)
        val intH = cropH.toInt().coerceIn(1, rotatedBitmap.height - intY)

        val cropped = Bitmap.createBitmap(rotatedBitmap, intX, intY, intW, intH)

        val maxPx = 512f
        val scale = (maxPx / max(cropped.width, cropped.height)).coerceAtMost(1f)
        val scaled = if (scale < 1f) {
            Bitmap.createScaledBitmap(cropped, (cropped.width * scale).toInt(), (cropped.height * scale).toInt(), true)
        } else {
            cropped
        }

        encodeForUpload(scaled)
    }.getOrNull()
}
