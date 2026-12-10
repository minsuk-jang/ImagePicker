package com.jms.imagePicker.capture

import android.os.Environment
import androidx.compose.runtime.Immutable

/**
 * How photos taken from the picker are saved.
 *
 * @param autoSelect Select the photo after it is taken. If the selection is already full,
 * the photo is only saved and `onMaxSelectionExceeded` is called.
 * @param relativePath Folder of shared storage the photo is saved in, such as `DCIM/Camera`
 * or `Pictures/MyApp`. Its last segment is the album the photo appears in.
 */
@Immutable
data class CaptureOptions(
    val autoSelect: Boolean = true,
    val relativePath: String = Environment.DIRECTORY_DCIM + "/Camera",
)
