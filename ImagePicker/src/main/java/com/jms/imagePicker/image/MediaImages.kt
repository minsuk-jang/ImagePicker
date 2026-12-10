package com.jms.imagePicker.image

import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.jms.imagePicker.edit.MediaEdit
import com.jms.imagePicker.edit.aspect
import com.jms.imagePicker.edit.edited
import com.jms.imagePicker.model.Album
import com.jms.imagePicker.model.MediaContent
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.max

/**
 * A thumbnail of an image or video, cropped to fill its bounds. It is what the grid shows by
 * default; use it anywhere else, such as in a preview bar, without an image-loading library.
 *
 * Thumbnails come from MediaStore's thumbnail cache and are kept in memory for the process.
 * A media the user edited is shown edited.
 *
 * @param size About the size the thumbnail is drawn at, to load it sharp but small.
 */
@Composable
fun MediaThumbnail(
    mediaContent: MediaContent,
    modifier: Modifier = Modifier,
    size: Dp = 128.dp,
) = Thumbnail(uri = mediaContent.uri, edit = mediaContent.edit, modifier = modifier, size = size)

/**
 * A thumbnail of the MediaStore image or video at [uri], such as an [Album]'s `coverUri`,
 * cropped to fill its bounds.
 *
 * @param size About the size the thumbnail is drawn at, to load it sharp but small.
 */
@Composable
fun MediaThumbnail(
    uri: Uri,
    modifier: Modifier = Modifier,
    size: Dp = 128.dp,
) = Thumbnail(uri = uri, edit = null, modifier = modifier, size = size)

@Composable
private fun Thumbnail(uri: Uri, edit: MediaEdit?, modifier: Modifier, size: Dp) {
    val context = LocalContext.current
    val sizePx = with(LocalDensity.current) { size.roundToPx() }
    val bitmap by produceState(
        // A cached thumbnail shows in the first frame, so scrolling back never flashes.
        initialValue = MediaBitmapLoader.cachedThumbnail(uri, sizePx),
        uri,
        sizePx
    ) {
        if (value == null) {
            value = withContext(Dispatchers.IO) {
                MediaBitmapLoader.loadThumbnail(context, uri, sizePx)
            }
        }
    }
    val shown = remember(bitmap, edit) { bitmap?.edited(edit) }
    BitmapImage(bitmap = shown, contentScale = ContentScale.Crop, modifier = modifier)
}

/** The preview's default image: the whole picture, as edited, fitted to the screen. */
@Composable
internal fun MediaFullImage(
    mediaContent: MediaContent,
    modifier: Modifier = Modifier,
    onAspectRatio: (Float) -> Unit = {},
) {
    val context = LocalContext.current
    val maxSizePx = rememberScreenSizePx()
    val bitmap by produceState<Bitmap?>(null, mediaContent.uri, maxSizePx) {
        value = withContext(Dispatchers.IO) {
            MediaBitmapLoader.loadImage(context, mediaContent, maxSizePx)
        }
    }
    val shown = remember(bitmap, mediaContent.edit) { bitmap?.edited(mediaContent.edit) }
    LaunchedEffect(shown) { shown?.let { onAspectRatio(it.aspect) } }
    BitmapImage(
        bitmap = shown,
        contentScale = ContentScale.Fit,
        filterQuality = FilterQuality.High,
        modifier = modifier,
    )
}

/** The screen's longer side in pixels: large enough to load a full-screen image sharp. */
@Composable
internal fun rememberScreenSizePx(): Int {
    val configuration = LocalConfiguration.current
    return with(LocalDensity.current) {
        max(configuration.screenWidthDp, configuration.screenHeightDp).dp.roundToPx()
    }
}

@Composable
private fun BitmapImage(
    bitmap: Bitmap?,
    contentScale: ContentScale,
    modifier: Modifier,
    filterQuality: FilterQuality = FilterQuality.Low,
) {
    if (bitmap == null) {
        Box(modifier)
        return
    }
    Image(
        bitmap = bitmap.asImageBitmap(),
        contentDescription = null,
        contentScale = contentScale,
        filterQuality = filterQuality,
        modifier = modifier,
    )
}
