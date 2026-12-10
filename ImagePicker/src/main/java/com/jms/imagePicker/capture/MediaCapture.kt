package com.jms.imagePicker.capture

import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.annotation.RequiresApi
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * A photo being taken. It is saved across process death, since the camera app may outlive
 * the picker's process.
 *
 * @param outputUri The uri given to the camera app: a FileProvider uri of [cacheFilePath].
 * @param cacheFilePath Where the camera app writes the photo, until it is copied to the gallery.
 */
internal data class PendingCapture(
    val outputUri: Uri,
    val displayName: String,
    val cacheFilePath: String,
)

/**
 * Saves photos taken from the picker into the gallery.
 *
 * The camera app writes to a private cache file, never straight into MediaStore: a pending
 * MediaStore row can only be opened by its owner, so other apps' cameras cannot write to it.
 * Once the photo is taken, it is copied into the gallery; until then nothing is visible in the
 * gallery or in the picker's grid, and a cancelled photo leaves nothing behind.
 */
internal class MediaCapture(context: Context) {
    private val context = context.applicationContext
    private val cacheDir get() = File(context.cacheDir, CACHE_DIR)

    /** Creates the file the camera app will write the photo to. */
    suspend fun prepare(): PendingCapture = withContext(Dispatchers.IO) {
        // Only one photo is taken at a time: anything left here is from an abandoned one.
        cacheDir.listFiles()?.forEach { it.delete() }
        cacheDir.mkdirs()

        val name = "IMG_" + SimpleDateFormat(FILE_DATE_PATTERN, Locale.US).format(Date()) + ".jpg"
        val file = File(cacheDir, name)
        PendingCapture(
            outputUri = FileProvider.getUriForFile(context, authority(context), file),
            displayName = name,
            cacheFilePath = file.absolutePath,
        )
    }

    /**
     * Copies the taken photo into the gallery and returns its uri, in the form the picker uses.
     * Fails if the camera app wrote nothing. The cache file is removed either way.
     */
    suspend fun complete(
        capture: PendingCapture,
        options: CaptureOptions,
    ): Uri = withContext(Dispatchers.IO) {
        val source = File(capture.cacheFilePath)
        try {
            if (source.length() <= 0L) throw IOException("The camera app did not save a photo")
            val uri = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                insertToGallery(source, capture.displayName, options.relativePath)
            } else {
                insertToGalleryLegacy(source, capture.displayName, options.relativePath)
            }
            ContentUris.withAppendedId(
                MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                ContentUris.parseId(uri)
            )
        } finally {
            source.delete()
        }
    }

    /** Removes the cache file, when no photo was taken. */
    suspend fun discard(capture: PendingCapture) = withContext(Dispatchers.IO) {
        File(capture.cacheFilePath).delete()
        Unit
    }

    /**
     * Inserts the row as pending, so the gallery (and the grid) sees the photo only once it is
     * fully written, then publishes it. Inserting into the app's own media needs no permission.
     */
    @RequiresApi(Build.VERSION_CODES.Q)
    private fun insertToGallery(source: File, name: String, relativePath: String): Uri {
        val resolver = context.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, name)
            put(MediaStore.MediaColumns.MIME_TYPE, MIME_TYPE_JPEG)
            put(MediaStore.MediaColumns.RELATIVE_PATH, relativePath)
            put(MediaStore.MediaColumns.DATE_TAKEN, source.lastModified())
            put(MediaStore.MediaColumns.IS_PENDING, 1)
        }
        val uri = resolver.insert(
            MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY),
            values
        ) ?: throw IOException("Could not create a MediaStore entry for the photo")

        try {
            resolver.openOutputStream(uri)?.use { output ->
                source.inputStream().use { it.copyTo(output) }
            } ?: throw IOException("Could not write the photo to $uri")
            resolver.update(
                uri,
                ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) },
                null,
                null
            )
        } catch (e: Exception) {
            resolver.delete(uri, null, null)
            throw e
        }
        return uri
    }

    /** API 28 and below: needs WRITE_EXTERNAL_STORAGE to add a file to shared storage. */
    @Suppress("DEPRECATION")
    private fun insertToGalleryLegacy(source: File, name: String, relativePath: String): Uri {
        val dir = Environment.getExternalStoragePublicDirectory(relativePath)
        if (!dir.exists() && !dir.mkdirs()) throw IOException("Could not create $dir")
        val target = File(dir, name)
        source.copyTo(target, overwrite = false)

        val now = System.currentTimeMillis()
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DATA, target.absolutePath)
            put(MediaStore.MediaColumns.DISPLAY_NAME, name)
            put(MediaStore.MediaColumns.TITLE, target.nameWithoutExtension)
            put(MediaStore.MediaColumns.MIME_TYPE, MIME_TYPE_JPEG)
            put(MediaStore.Images.ImageColumns.DATE_TAKEN, now)
            put(MediaStore.MediaColumns.DATE_ADDED, now / 1000)
            put(MediaStore.MediaColumns.DATE_MODIFIED, now / 1000)
        }
        return context.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
            ?: run {
                target.delete()
                throw IOException("Could not add the photo to the gallery")
            }
    }

    companion object {
        private const val CACHE_DIR = "imagepicker_capture"
        private const val FILE_DATE_PATTERN = "yyyyMMdd_HHmmss_SSS"
        private const val MIME_TYPE_JPEG = "image/jpeg"

        fun authority(context: Context) = "${context.packageName}.imagepicker.fileprovider"
    }
}
