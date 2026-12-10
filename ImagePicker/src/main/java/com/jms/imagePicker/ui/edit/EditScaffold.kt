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
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.jms.imagePicker.edit.AspectRatio
import com.jms.imagePicker.edit.CropRect
import com.jms.imagePicker.edit.MediaEdit
import com.jms.imagePicker.edit.fitRatio
import com.jms.imagePicker.edit.flipped
import com.jms.imagePicker.edit.normalizedRatio
import com.jms.imagePicker.edit.orientation
import com.jms.imagePicker.edit.rotated
import com.jms.imagePicker.edit.startingEdit
import com.jms.imagePicker.edit.transformed
import com.jms.imagePicker.image.MediaBitmapLoader
import com.jms.imagePicker.model.MediaContent
import com.jms.imagePicker.ui.ImagePickerViewModel
import com.jms.imagePicker.ui.scope.EditScreenScope
import com.jms.imagePicker.ui.state.restoreEdit
import com.jms.imagePicker.ui.state.saveEdit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.max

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
    val configuration = LocalConfiguration.current
    val maxSizePx = with(LocalDensity.current) {
        max(configuration.screenWidthDp, configuration.screenHeightDp).dp.roundToPx()
    }

    val mediaContent by produceState<MediaContent?>(null, uri) {
        value = viewModel.mediaContentOf(uri)
    }
    // The upright image, unedited: each edit is drawn from it.
    var working by rememberSaveable(uri, stateSaver = EditSaver) {
        mutableStateOf(viewModel.edits.value[uri] ?: MediaEdit())
    }
    // Whether the starting edit still waits for the image's size, to fit the initial ratio.
    var started by rememberSaveable(uri) {
        mutableStateOf(viewModel.edits.value[uri] != null || initialAspectRatio.isFree)
    }

    val upright by produceState<Bitmap?>(null, mediaContent, maxSizePx) {
        val media = mediaContent ?: return@produceState
        val bitmap = withContext(Dispatchers.IO) { MediaBitmapLoader.loadImage(context, media, maxSizePx) }
        // Fit the initial ratio before the image is first drawn, so the frame never jumps.
        if (bitmap != null && !started) {
            working = startingEdit(null, initialAspectRatio, bitmap.width.toFloat() / bitmap.height)
            started = true
        }
        value = bitmap
    }

    BackHandler { onClose() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        val media = mediaContent
        val source = upright
        val shown = remember(source, working.rotation, working.flipHorizontal) {
            source?.transformed(working.orientation)
        }
        val scope = media?.let {
            remember(it, working, shown, source) {
                val imageAspect = shown?.let { b -> b.width.toFloat() / b.height } ?: 1f
                object : EditScreenScope {
                    override val mediaContent: MediaContent get() = it
                    override val edit: MediaEdit get() = working
                    override val aspectRatios: List<AspectRatio> get() = aspectRatios

                    override fun rotate(clockwise: Boolean) {
                        working = working.rotated(clockwise)
                    }

                    override fun flipHorizontal() {
                        working = working.flipped()
                    }

                    override fun setAspectRatio(ratio: AspectRatio) {
                        working = working.copy(
                            aspectRatio = ratio,
                            crop = if (ratio.isFree) working.crop
                            else CropRect.Full.fitRatio(normalizedRatio(ratio, imageAspect)),
                        )
                    }

                    override fun reset() {
                        val aspect = source?.let { b -> b.width.toFloat() / b.height } ?: 1f
                        working = startingEdit(null, initialAspectRatio, aspect)
                    }

                    override fun onDone() {
                        viewModel.applyEdit(uri, working)
                        onClose()
                    }

                    override fun onCancel() {
                        onClose()
                    }
                }
            }
        }

        scope?.topBar()
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            contentAlignment = Alignment.Center,
        ) {
            if (shown == null) {
                CircularProgressIndicator(color = Color.LightGray)
            } else {
                val imageAspect = shown.width.toFloat() / shown.height
                CropArea(
                    bitmap = shown,
                    crop = working.crop,
                    ratio = normalizedRatio(working.aspectRatio, imageAspect),
                    onCropChange = { working = working.copy(crop = it) },
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
        scope?.bottomBar()
    }
}

private val EditSaver: Saver<MediaEdit, Any> = Saver(
    save = { saveEdit(Uri.EMPTY, it) },
    restore = {
        @Suppress("UNCHECKED_CAST")
        restoreEdit(it as List<Any>).second
    },
)
