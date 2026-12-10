package com.jms.imagePicker.ui.scope.picker

import androidx.compose.runtime.Stable

/**
 * Scope of the slot shown when the user granted access to only some photos and videos
 * (Android 14+, "Select photos and videos").
 */
@Stable
interface ImagePickerLimitedAccessScope {
    /**
     * Asks the system again which photos and videos the picker may show.
     * The grid, the albums and the selection update when the user returns.
     */
    fun onRequestMoreMedia()
}
