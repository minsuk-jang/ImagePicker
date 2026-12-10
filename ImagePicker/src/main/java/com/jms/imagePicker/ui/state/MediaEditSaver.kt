package com.jms.imagePicker.ui.state

import androidx.compose.runtime.saveable.Saver
import com.jms.imagePicker.edit.AspectRatio
import com.jms.imagePicker.edit.CropRect
import com.jms.imagePicker.edit.MediaEdit

/** Saves a [MediaEdit] in a Bundle-friendly list. */
internal val MediaEditSaver: Saver<MediaEdit, Any> = Saver(
    save = { saveEdit(it) },
    restore = {
        @Suppress("UNCHECKED_CAST")
        restoreEdit(it as List<Any>)
    },
)

internal fun saveEdit(edit: MediaEdit): ArrayList<Any> = arrayListOf(
    edit.rotation, edit.flipHorizontal,
    edit.crop.left, edit.crop.top, edit.crop.right, edit.crop.bottom,
    edit.aspectRatio.width, edit.aspectRatio.height,
)

internal fun restoreEdit(saved: List<Any>): MediaEdit = MediaEdit(
    rotation = saved[0] as Int,
    flipHorizontal = saved[1] as Boolean,
    crop = CropRect(saved[2] as Float, saved[3] as Float, saved[4] as Float, saved[5] as Float),
    aspectRatio = AspectRatio(saved[6] as Int, saved[7] as Int),
)
