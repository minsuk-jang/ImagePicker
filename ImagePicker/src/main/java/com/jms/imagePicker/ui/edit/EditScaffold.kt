package com.jms.imagePicker.ui.edit

import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import com.jms.imagePicker.edit.AspectRatio
import com.jms.imagePicker.edit.MediaEdit
import com.jms.imagePicker.edit.aspect
import com.jms.imagePicker.edit.flipped
import com.jms.imagePicker.edit.normalizedRatio
import com.jms.imagePicker.edit.orientation
import com.jms.imagePicker.edit.rotated
import com.jms.imagePicker.edit.startingEdit
import com.jms.imagePicker.edit.transformed
import com.jms.imagePicker.edit.withAspectRatio
import com.jms.imagePicker.image.MediaBitmapLoader
import com.jms.imagePicker.image.rememberScreenSizePx
import com.jms.imagePicker.model.MediaContent
import com.jms.imagePicker.ui.ImagePickerViewModel
import com.jms.imagePicker.ui.scope.EditScreenScope
import com.jms.imagePicker.ui.state.MediaEditSaver
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
internal fun EditScaffold(
    viewModel: ImagePickerViewModel,
    uri: Uri,
    aspectRatios: List<AspectRatio>,
    initialAspectRatio: AspectRatio,
    onClose: () -> Unit,
    topBar: @Composable EditScreenScope.() -> Unit,
    bottomBar: @Composable EditScreenScope.() -> Unit,
) {
    val context = LocalContext.current
    val maxSizePx = rememberScreenSizePx()
    val saved = remember(uri) { viewModel.edits.value[uri] }

    // The edit so far: what was saved for the media, or its starting edit once the image is in.
    var working by rememberSaveable(uri, stateSaver = MediaEditSaver) {
        mutableStateOf(saved ?: MediaEdit())
    }
    // Whether the starting edit still waits for the image's size, to fit the initial ratio.
    var started by rememberSaveable(uri) {
        mutableStateOf(saved != null || initialAspectRatio.isFree)
    }

    val mediaContent by produceState<MediaContent?>(null, uri) {
        value = viewModel.mediaContentOf(uri)
    }
    // The upright image, unedited: each edit is drawn from it.
    val upright by produceState<Bitmap?>(null, mediaContent, maxSizePx) {
        val media = mediaContent ?: return@produceState
        val bitmap = withContext(Dispatchers.IO) { MediaBitmapLoader.loadImage(context, media, maxSizePx) }
        // Fit the initial ratio before the image is first drawn, so the frame never jumps.
        if (bitmap != null && !started) {
            working = startingEdit(initialAspectRatio, bitmap.aspect)
            started = true
        }
        value = bitmap
    }
    // The upright image turned and flipped as edited, and cropped on screen by the frame.
    val shown = remember(upright, working.orientation) { upright?.transformed(working.orientation) }

    BackHandler { onClose() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        val scope = mediaContent?.let { media ->
            remember(media, working, shown, upright) {
                EditScope(
                    mediaContent = media,
                    edit = working,
                    aspectRatios = aspectRatios,
                    onEdit = { working = it },
                    shownAspect = shown?.aspect ?: 1f,
                    reset = { startingEdit(initialAspectRatio, upright?.aspect ?: 1f) },
                    onDone = {
                        viewModel.applyEdit(uri, working)
                        onClose()
                    },
                    onCancel = onClose,
                )
            }
        }

        scope?.topBar()
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            contentAlignment = Alignment.Center,
        ) {
            val image = shown
            if (image == null) {
                CircularProgressIndicator(color = Color.LightGray)
            } else {
                CropArea(
                    bitmap = image,
                    crop = working.crop,
                    ratio = normalizedRatio(working.aspectRatio, image.aspect),
                    onCropChange = { working = working.copy(crop = it) },
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
        scope?.bottomBar()
    }
}

/** The bars' view of the edit: each change goes to [onEdit]. */
private class EditScope(
    override val mediaContent: MediaContent,
    override val edit: MediaEdit,
    override val aspectRatios: List<AspectRatio>,
    private val onEdit: (MediaEdit) -> Unit,
    private val shownAspect: Float,
    private val reset: () -> MediaEdit,
    private val onDone: () -> Unit,
    private val onCancel: () -> Unit,
) : EditScreenScope {
    override fun rotate(clockwise: Boolean) = onEdit(edit.rotated(clockwise))

    override fun flipHorizontal() = onEdit(edit.flipped())

    override fun setAspectRatio(ratio: AspectRatio) = onEdit(edit.withAspectRatio(ratio, shownAspect))

    override fun reset() = onEdit(reset.invoke())

    override fun onDone() = onDone.invoke()

    override fun onCancel() = onCancel.invoke()
}
