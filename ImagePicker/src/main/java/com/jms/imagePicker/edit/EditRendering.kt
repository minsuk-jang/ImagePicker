package com.jms.imagePicker.edit

import android.graphics.Bitmap
import android.graphics.Matrix
import kotlin.math.roundToInt

/** Width over height. */
internal val Bitmap.aspect: Float get() = width.toFloat() / height

/** The bitmap flipped, then turned, as [orientation] says. */
internal fun Bitmap.transformed(orientation: Orientation): Bitmap {
    if (orientation == Orientation.Identity) return this
    val matrix = Matrix().apply {
        if (orientation.flip) postScale(-1f, 1f)
        postRotate(orientation.rotation.toFloat())
    }
    return Bitmap.createBitmap(this, 0, 0, width, height, matrix, true)
}

/** The part of the bitmap inside [rect]. */
internal fun Bitmap.cropped(rect: CropRect): Bitmap {
    if (rect == CropRect.Full) return this
    val l = (rect.left * width).roundToInt().coerceIn(0, width - 1)
    val t = (rect.top * height).roundToInt().coerceIn(0, height - 1)
    val r = (rect.right * width).roundToInt().coerceIn(l + 1, width)
    val b = (rect.bottom * height).roundToInt().coerceIn(t + 1, height)
    return Bitmap.createBitmap(this, l, t, r - l, b - t)
}

/** An upright bitmap of the media, as [edit] shows it. For drawing only: exports decode again. */
internal fun Bitmap.edited(edit: MediaEdit?): Bitmap {
    if (edit == null || edit.isIdentity) return this
    return transformed(edit.orientation).cropped(edit.crop)
}
