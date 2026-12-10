package com.jms.imagePicker.edit

import android.net.Uri
import androidx.compose.runtime.Immutable
import com.jms.imagePicker.model.MediaType

/**
 * How `ImagePickerNavHostState.export` writes the selected media.
 *
 * An image is written to a new file when it was edited, when it is larger than [maxSize], or
 * for every image when [processAll] is set. Others, videos and unedited GIFs are passed through
 * as they are, with their original uri.
 *
 * @param maxSize The longest side of written images, in pixels. Larger images are scaled
 * down; smaller ones are never scaled up. Null keeps their size.
 * @param format The format of written images.
 * @param keepExif Whether written JPEGs keep the original's EXIF data, such as the date and
 * location. Off by default, so no location leaves the device by accident.
 * @param processAll Whether to write every image, edited or not: to convert them all to
 * [format] or strip their EXIF data.
 */
@Immutable
data class ExportOptions(
    val maxSize: Int? = null,
    val format: ExportFormat = ExportFormat.Jpeg(),
    val keepExif: Boolean = false,
    val processAll: Boolean = false,
) {
    init {
        require(maxSize == null || maxSize > 0) { "maxSize must be positive" }
    }
}

/** The format of written images. */
sealed class ExportFormat(internal val mimeType: String, internal val extension: String) {
    /** @param quality 0 to 100. */
    data class Jpeg(val quality: Int = 90) : ExportFormat("image/jpeg", "jpg")

    /** @param quality 0 to 100, lossy. */
    data class Webp(val quality: Int = 90) : ExportFormat("image/webp", "webp")

    data object Png : ExportFormat("image/png", "png")
}

/**
 * A selected media, ready to use.
 *
 * @param originalUri The media's MediaStore uri.
 * @param uri Where to read it: [originalUri] when passed through, or a file this app owns,
 * shareable like any `FileProvider` uri, when written. Written files live in the app's cache
 * until [clearExportedMedia] or the system removes them: copy them if you need them longer.
 * @param mimeType The MIME type of [uri].
 * @param width Width in pixels, upright, when known.
 * @param height Height in pixels, upright, when known.
 * @param edit The edit applied, or null if none was.
 */
@Immutable
data class PickedMedia(
    val originalUri: Uri,
    val uri: Uri,
    val mimeType: String,
    val mediaType: MediaType,
    val width: Int?,
    val height: Int?,
    val edit: MediaEdit?,
) {
    /** Whether [uri] is a new file rather than the original. */
    val isWritten: Boolean get() = uri != originalUri
}
