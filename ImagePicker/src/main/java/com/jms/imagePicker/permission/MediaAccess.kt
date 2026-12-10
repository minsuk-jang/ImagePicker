package com.jms.imagePicker.permission

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import com.jms.imagePicker.model.MediaType

/** How much of the device's media the app may read. */
internal enum class MediaAccess {
    /** All photos (and videos) of the requested types. */
    Full,

    /** Only the items the user picked in the system dialog (Android 14+). */
    Limited,

    /** Nothing. */
    Denied,
}

internal const val READ_MEDIA_VISUAL_USER_SELECTED =
    "android.permission.READ_MEDIA_VISUAL_USER_SELECTED"

/** The read permissions that give full access to [mediaTypes] on this API level. */
internal fun fullAccessPermissions(mediaTypes: Set<MediaType>): List<String> =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        mediaTypes.map {
            when (it) {
                MediaType.Image -> Manifest.permission.READ_MEDIA_IMAGES
                MediaType.Video -> Manifest.permission.READ_MEDIA_VIDEO
            }
        }
    } else {
        listOf(Manifest.permission.READ_EXTERNAL_STORAGE)
    }

/**
 * Permissions to request so the user can change which media the app may read.
 * On Android 14+ this shows the dialog with "Select photos and videos".
 */
internal fun mediaAccessRequestPermissions(mediaTypes: Set<MediaType>): Array<String> {
    val permissions = fullAccessPermissions(mediaTypes)
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
        (permissions + READ_MEDIA_VISUAL_USER_SELECTED).toTypedArray()
    } else {
        permissions.toTypedArray()
    }
}

internal fun Context.mediaAccess(mediaTypes: Set<MediaType>): MediaAccess {
    fun granted(permission: String) =
        ContextCompat.checkSelfPermission(this, permission) == PackageManager.PERMISSION_GRANTED

    val permissions = fullAccessPermissions(mediaTypes)
    return when {
        permissions.all(::granted) -> MediaAccess.Full
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE &&
                granted(READ_MEDIA_VISUAL_USER_SELECTED) -> MediaAccess.Limited
        permissions.any(::granted) -> MediaAccess.Full
        else -> MediaAccess.Denied
    }
}
