package com.jms.imagePicker.capture

import androidx.core.content.FileProvider

/** A FileProvider of the library's own, so its manifest entry never merges with the app's. */
internal class ImagePickerFileProvider : FileProvider()
