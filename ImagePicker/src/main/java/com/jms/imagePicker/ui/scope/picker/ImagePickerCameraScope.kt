package com.jms.imagePicker.ui.scope.picker

import androidx.compose.runtime.Stable

/** Scope of the camera cell, the first cell of the grid. */
@Stable
interface ImagePickerCameraScope {
    /**
     * Opens the device's camera app. The photo is saved to the gallery, appears in the grid
     * and, by default, is selected.
     */
    fun onCapture()
}
