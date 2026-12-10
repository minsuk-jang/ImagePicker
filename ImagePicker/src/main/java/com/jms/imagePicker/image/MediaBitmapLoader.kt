package com.jms.imagePicker.image

import android.content.ContentResolver
import android.content.ContentUris
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.util.LruCache
import android.util.Size
import androidx.exifinterface.media.ExifInterface
import com.jms.imagePicker.model.MediaContent
import com.jms.imagePicker.model.MediaType
import kotlin.math.max

/**
 * Loads media into bitmaps with platform APIs only, so the library needs no image-loading
 * dependency of its own.
 *
 * - Thumbnails come from MediaStore's thumbnail cache, for images and videos alike, and are
 *   kept in a small in-memory cache shared by the whole process.
 * - Full images for the preview are decoded at about the requested size, upright.
 */
internal object MediaBitmapLoader {

    // 1/8 of the heap, in kilobytes: enough for several screens of grid thumbnails.
    private val thumbnails = object : LruCache<String, Bitmap>(
        (Runtime.getRuntime().maxMemory() / 1024 / 8).toInt()
    ) {
        override fun sizeOf(key: String, value: Bitmap) = value.byteCount / 1024
    }

    fun cachedThumbnail(uri: Uri, sizePx: Int): Bitmap? = thumbnails.get(thumbnailKey(uri, sizePx))

    fun loadThumbnail(context: Context, media: MediaContent, sizePx: Int): Bitmap? =
        loadThumbnail(context, media.uri, sizePx)

    /**
     * A thumbnail at least [sizePx] on its shorter side when the source allows. Blocking.
     * [uri] is a MediaStore image or video uri.
     */
    fun loadThumbnail(context: Context, uri: Uri, sizePx: Int): Bitmap? {
        val key = thumbnailKey(uri, sizePx)
        thumbnails.get(key)?.let { return it }

        val bitmap = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                context.contentResolver.loadThumbnail(uri, Size(sizePx, sizePx), null)
            } else {
                legacyThumbnail(context.contentResolver, uri)
            }
        }.getOrNull() ?: return null

        thumbnails.put(key, bitmap)
        return bitmap
    }

    /**
     * The full image, decoded so that it is at least [maxSizePx] on its longer side only when
     * needed, and turned upright. Videos give their thumbnail. Blocking.
     */
    fun loadImage(context: Context, media: MediaContent, maxSizePx: Int): Bitmap? = runCatching {
        if (media.mediaType == MediaType.Video) {
            return@runCatching loadThumbnail(context, media, maxSizePx)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            // ImageDecoder applies the EXIF orientation itself.
            val source = ImageDecoder.createSource(context.contentResolver, media.uri)
            ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                decoder.setTargetSampleSize(
                    sampleSize(info.size.width, info.size.height, maxSizePx)
                )
            }
        } else {
            legacyDecode(context.contentResolver, media, maxSizePx)
        }
    }.getOrNull()

    private fun thumbnailKey(uri: Uri, sizePx: Int) = "$uri#$sizePx"

    @Suppress("DEPRECATION")
    private fun legacyThumbnail(resolver: ContentResolver, uri: Uri): Bitmap? {
        val id = ContentUris.parseId(uri)
        // MediaStore uris name their collection: .../images/media/1 or .../video/media/1
        return if (uri.pathSegments.contains("video")) {
            MediaStore.Video.Thumbnails.getThumbnail(
                resolver, id, MediaStore.Video.Thumbnails.MINI_KIND, null
            )
        } else {
            // Image thumbnails are stored as the camera wrote them: turn them upright.
            MediaStore.Images.Thumbnails.getThumbnail(
                resolver, id, MediaStore.Images.Thumbnails.MINI_KIND, null
            )?.rotated(imageOrientation(resolver, uri))
        }
    }

    private fun legacyDecode(resolver: ContentResolver, media: MediaContent, maxSizePx: Int): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(media.uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        val options = BitmapFactory.Options().apply {
            inSampleSize = sampleSize(bounds.outWidth, bounds.outHeight, maxSizePx)
        }
        val bitmap = resolver.openInputStream(media.uri)?.use {
            BitmapFactory.decodeStream(it, null, options)
        } ?: return null
        val degrees = resolver.openInputStream(media.uri)?.use {
            ExifInterface(it).rotationDegrees
        } ?: 0
        return bitmap.rotated(degrees)
    }

    @Suppress("DEPRECATION")
    private fun imageOrientation(resolver: ContentResolver, uri: Uri): Int =
        resolver.query(
            uri, arrayOf(MediaStore.Images.ImageColumns.ORIENTATION), null, null, null
        )?.use { if (it.moveToFirst()) it.getInt(0) else 0 } ?: 0

    private fun Bitmap.rotated(degrees: Int): Bitmap {
        if (degrees % 360 == 0) return this
        val matrix = Matrix().apply { postRotate(degrees.toFloat()) }
        return Bitmap.createBitmap(this, 0, 0, width, height, matrix, true)
    }

    /** The largest power of two that keeps the longer side at least [maxSizePx]. */
    internal fun sampleSize(width: Int, height: Int, maxSizePx: Int): Int {
        if (width <= 0 || height <= 0 || maxSizePx <= 0) return 1
        var sample = 1
        while (max(width, height) / (sample * 2) >= maxSizePx) sample *= 2
        return sample
    }
}
