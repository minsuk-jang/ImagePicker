package com.jms.imagePicker.edit

import android.content.ContentResolver
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BitmapRegionDecoder
import android.graphics.Rect
import android.net.Uri
import android.os.Build
import androidx.core.content.FileProvider
import androidx.exifinterface.media.ExifInterface
import com.jms.imagePicker.capture.MediaCapture
import com.jms.imagePicker.image.MediaBitmapLoader
import com.jms.imagePicker.model.MediaContent
import com.jms.imagePicker.model.MediaType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID
import kotlin.coroutines.coroutineContext
import kotlin.math.max
import kotlin.math.roundToInt

/** Writes edited and post-processed images to the app's cache. */
internal class MediaExporter(private val context: Context) {
    private val resolver: ContentResolver get() = context.contentResolver

    suspend fun export(
        media: List<MediaContent>,
        edits: Map<Uri, MediaEdit>,
        options: ExportOptions,
    ): List<PickedMedia> = withContext(Dispatchers.IO) {
        media.map { item ->
            coroutineContext.ensureActive()
            exportOne(item, edits[item.uri]?.takeUnless { it.isIdentity }, options)
        }
    }

    private fun exportOne(item: MediaContent, edit: MediaEdit?, options: ExportOptions): PickedMedia {
        if (item.mediaType == MediaType.Video) {
            return PickedMedia(item.uri, item.uri, item.mimeType, item.mediaType, null, null, null)
        }

        val source = SourceImage.read(resolver, item.uri)
        // Decoding a GIF keeps only its first frame: write it only when the user edited it.
        val isGif = item.mimeType == "image/gif"
        val tooLarge = options.maxSize != null && source != null &&
                max(source.width, source.height) > options.maxSize
        val write = edit != null || (!isGif && (options.processAll || tooLarge))

        if (!write || source == null) {
            val upright = source?.let { it.orientation.swapsSides }
            return PickedMedia(
                originalUri = item.uri,
                uri = item.uri,
                mimeType = item.mimeType,
                mediaType = item.mediaType,
                width = source?.let { if (upright == true) it.height else it.width },
                height = source?.let { if (upright == true) it.width else it.height },
                edit = null,
            )
        }

        val bitmap = render(item.uri, source, edit, options.maxSize)
        val file = write(bitmap, options)
        if (options.keepExif && options.format is ExportFormat.Jpeg) copyExif(item.uri, file)
        val result = PickedMedia(
            originalUri = item.uri,
            uri = FileProvider.getUriForFile(context, MediaCapture.authority(context), file),
            mimeType = options.format.mimeType,
            mediaType = item.mediaType,
            width = bitmap.width,
            height = bitmap.height,
            edit = edit,
        )
        bitmap.recycle()
        return result
    }

    /**
     * Decodes only the cropped part of the stored image, as small as [maxSize] allows, then
     * turns it upright and as edited.
     */
    private fun render(uri: Uri, source: SourceImage, edit: MediaEdit?, maxSize: Int?): Bitmap {
        val toDisplay = source.orientation.then(edit?.orientation ?: Orientation.Identity)
        val stored = toDisplay.inverse().map(edit?.crop ?: CropRect.Full)
        val region = Rect(
            (stored.left * source.width).roundToInt(),
            (stored.top * source.height).roundToInt(),
            (stored.right * source.width).roundToInt(),
            (stored.bottom * source.height).roundToInt(),
        ).apply { intersect(0, 0, source.width, source.height) }

        val sample = if (maxSize == null) 1
        else MediaBitmapLoader.sampleSize(region.width(), region.height(), maxSize)
        val decoded = decodeRegion(uri, region, sample)
            ?: error("Could not decode $uri")

        var bitmap = decoded.transformed(toDisplay)
        if (maxSize != null && max(bitmap.width, bitmap.height) > maxSize) {
            val scale = maxSize.toFloat() / max(bitmap.width, bitmap.height)
            bitmap = Bitmap.createScaledBitmap(
                bitmap,
                (bitmap.width * scale).roundToInt().coerceAtLeast(1),
                (bitmap.height * scale).roundToInt().coerceAtLeast(1),
                true
            )
        }
        return edit?.aspectRatio?.value?.let { bitmap.trimmedTo(it) } ?: bitmap
    }

    private fun decodeRegion(uri: Uri, region: Rect, sample: Int): Bitmap? {
        val options = BitmapFactory.Options().apply { inSampleSize = sample }
        val fromRegion = runCatching {
            resolver.openInputStream(uri)?.use { stream ->
                val decoder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    BitmapRegionDecoder.newInstance(stream)
                } else {
                    @Suppress("DEPRECATION")
                    BitmapRegionDecoder.newInstance(stream, false)
                }
                try {
                    decoder?.decodeRegion(region, options)
                } finally {
                    decoder?.recycle()
                }
            }
        }.getOrNull()
        if (fromRegion != null) return fromRegion

        // Formats the region decoder cannot read: decode the whole image, then crop.
        val whole = resolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, options)
        } ?: return null
        val l = (region.left / sample).coerceIn(0, whole.width - 1)
        val t = (region.top / sample).coerceIn(0, whole.height - 1)
        val w = (region.width() / sample).coerceIn(1, whole.width - l)
        val h = (region.height() / sample).coerceIn(1, whole.height - t)
        return Bitmap.createBitmap(whole, l, t, w, h)
    }

    private fun write(bitmap: Bitmap, options: ExportOptions): File {
        val dir = exportDir(context).apply { mkdirs() }
        val file = File(dir, "IMG_${UUID.randomUUID()}.${options.format.extension}")
        val (format, quality) = when (val f = options.format) {
            is ExportFormat.Jpeg -> Bitmap.CompressFormat.JPEG to f.quality
            is ExportFormat.Png -> Bitmap.CompressFormat.PNG to 100
            is ExportFormat.Webp -> webpFormat() to f.quality
        }
        file.outputStream().use { bitmap.compress(format, quality.coerceIn(0, 100), it) }
        return file
    }

    @Suppress("DEPRECATION")
    private fun webpFormat(): Bitmap.CompressFormat =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) Bitmap.CompressFormat.WEBP_LOSSY
        else Bitmap.CompressFormat.WEBP

    /** Copies the original's EXIF data, except what no longer describes the written pixels. */
    private fun copyExif(source: Uri, target: File) {
        runCatching {
            val from = resolver.openInputStream(source)?.use { ExifInterface(it) } ?: return
            val to = ExifInterface(target)
            COPIED_EXIF_TAGS.forEach { tag -> from.getAttribute(tag)?.let { to.setAttribute(tag, it) } }
            to.setAttribute(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL.toString())
            to.saveAttributes()
        }
    }

    /** What the stored image is: its size as stored, and how to turn it upright. */
    private class SourceImage(val width: Int, val height: Int, val orientation: Orientation) {
        companion object {
            fun read(resolver: ContentResolver, uri: Uri): SourceImage? {
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
                if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
                val exif = runCatching {
                    resolver.openInputStream(uri)?.use {
                        ExifInterface(it).getAttributeInt(
                            ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL
                        )
                    }
                }.getOrNull() ?: ExifInterface.ORIENTATION_NORMAL
                return SourceImage(bounds.outWidth, bounds.outHeight, Orientation.fromExif(exif))
            }
        }
    }

    companion object {
        private const val EXPORT_DIR = "imagepicker_export"

        internal fun exportDir(context: Context) = File(context.cacheDir, EXPORT_DIR)

        private val COPIED_EXIF_TAGS = listOf(
            ExifInterface.TAG_DATETIME,
            ExifInterface.TAG_DATETIME_ORIGINAL,
            ExifInterface.TAG_DATETIME_DIGITIZED,
            ExifInterface.TAG_OFFSET_TIME,
            ExifInterface.TAG_OFFSET_TIME_ORIGINAL,
            ExifInterface.TAG_MAKE,
            ExifInterface.TAG_MODEL,
            ExifInterface.TAG_GPS_LATITUDE,
            ExifInterface.TAG_GPS_LATITUDE_REF,
            ExifInterface.TAG_GPS_LONGITUDE,
            ExifInterface.TAG_GPS_LONGITUDE_REF,
            ExifInterface.TAG_GPS_ALTITUDE,
            ExifInterface.TAG_GPS_ALTITUDE_REF,
            ExifInterface.TAG_EXPOSURE_TIME,
            ExifInterface.TAG_F_NUMBER,
            ExifInterface.TAG_PHOTOGRAPHIC_SENSITIVITY,
            ExifInterface.TAG_FOCAL_LENGTH,
        )
    }
}

/**
 * Trims the pixel or two that rounding the crop's edges may leave, so a locked ratio comes out
 * exact: 1:1 as a square, not 1082 by 1081.
 */
internal fun Bitmap.trimmedTo(ratio: Float): Bitmap {
    val (w, h) = exactSize(width, height, ratio)
    if (w == width && h == height) return this
    return Bitmap.createBitmap(this, (width - w) / 2, (height - h) / 2, w, h)
}

/** The largest size of [ratio] within width by height. */
internal fun exactSize(width: Int, height: Int, ratio: Float): Pair<Int, Int> {
    val h = (width / ratio).roundToInt()
    return if (h <= height) width to h.coerceAtLeast(1)
    else (height * ratio).roundToInt().coerceIn(1, width) to height
}

/**
 * Deletes the files written by `ImagePickerNavHostState.export`. Call it once you have copied
 * or uploaded them; the system may also remove them, as they live in the cache.
 */
fun clearExportedMedia(context: Context) {
    MediaExporter.exportDir(context).listFiles()?.forEach { it.delete() }
}
