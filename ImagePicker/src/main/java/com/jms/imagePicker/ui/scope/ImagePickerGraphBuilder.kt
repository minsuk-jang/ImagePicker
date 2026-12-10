package com.jms.imagePicker.ui.scope

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.navigation.NavType
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import com.jms.imagePicker.ui.ImagePickerGraphContext
import com.jms.imagePicker.ui.Route
import com.jms.imagePicker.ui.picker.ImagePickerScaffold
import com.jms.imagePicker.ui.preview.PreviewScaffold
import com.jms.imagePicker.capture.CaptureOptions
import android.net.Uri
import com.jms.imagePicker.edit.AspectRatio
import com.jms.imagePicker.ui.edit.EditScaffold
import com.jms.imagePicker.model.GridConfig
import com.jms.imagePicker.model.MediaContent
import com.jms.imagePicker.model.MediaDate
import com.jms.imagePicker.ui.scope.picker.ImagePickerAlbumScope
import com.jms.imagePicker.ui.scope.picker.ImagePickerCameraScope
import com.jms.imagePicker.ui.scope.picker.ImagePickerLimitedAccessScope
import com.jms.imagePicker.ui.scope.picker.ImagePickerPreviewScope

@Stable
interface ImagePickerGraphBuilder

/**
 *
 * Declares an image picker screen in the navigation graph.
 *
 * @param albumTopBar: A composable slot for customizing the album selection top bar.
 * @param previewTopBar: A composable slot for showing selected media in the preview top bar.
 * @param limitedAccessContent: A composable shown above the grid only while the user has granted
 * access to some photos and videos only (Android 14+). Use it to let the user choose more.
 * @param cameraContent: A composable for the camera cell, shown as the first cell of the grid.
 * Call `onCapture()` from it to take a photo. Null, the default, shows no camera cell.
 * @param captureOptions: How photos taken from the camera cell are saved and selected.
 * @param onCaptureError: Called when a photo could not be taken or saved, for example when
 * there is no camera app or a permission is denied.
 * @param thumbnailContent: Draws the media of each cell, under [cellContent]. Null, the default,
 * draws MediaStore thumbnails with no extra dependency; pass your own to use an image loader
 * such as Coil or Glide.
 * @param gridConfig: Columns, spacing and date grouping of the grid.
 * @param dateHeaderContent: Draws a header above the media of each date, grouped by
 * [GridConfig.dateUnit] in the device's time zone. Null, the default, shows no headers. The date
 * is when the media was taken, or last modified if that is unknown: the grid's own order.
 * @param cellContent: A composable for rendering each image cell in the grid.
 */
fun ImagePickerGraphBuilder.ImagePickerScreen(
    albumTopBar: @Composable ImagePickerAlbumScope.() -> Unit = {},
    previewTopBar: @Composable ImagePickerPreviewScope.() -> Unit = {},
    limitedAccessContent: @Composable ImagePickerLimitedAccessScope.() -> Unit = {},
    cameraContent: (@Composable ImagePickerCameraScope.() -> Unit)? = null,
    captureOptions: CaptureOptions = CaptureOptions(),
    onCaptureError: (Throwable) -> Unit = {},
    thumbnailContent: (@Composable (MediaContent) -> Unit)? = null,
    gridConfig: GridConfig = GridConfig(),
    dateHeaderContent: (@Composable (MediaDate) -> Unit)? = null,
    cellContent: @Composable ImagePickerCellScope.() -> Unit = {}
) {
    this as? ImagePickerGraphContext
        ?: error("ImagePickerGraphBuilder is not ImagePickerGraphContext")

    builder.composable(
        route = Route.PICKER
    ) {
        ImagePickerScaffold(
            viewModel = viewModel,
            albumTopBar = albumTopBar,
            previewTopBar = previewTopBar,
            limitedAccessContent = limitedAccessContent,
            cameraContent = cameraContent,
            captureOptions = captureOptions,
            onCaptureError = onCaptureError,
            thumbnailContent = thumbnailContent,
            gridConfig = gridConfig,
            dateHeaderContent = dateHeaderContent,
            state = state,
            cellContent = cellContent,
            onNavigateToPreview = {
                navController.navigate(Route.preview(it)) {
                    launchSingleTop = true

                    popUpTo(Route.PICKER) {
                        saveState = true
                    }
                }
            },
            onNavigateToEdit = { navController.navigate(Route.edit(it.uri)) { launchSingleTop = true } },
        )
    }
}

/**
 * Displays the full preview screen for selected media.
 *
 * @param imageContent Draws each page's media. Null, the default, decodes the image with no
 * extra dependency; pass your own to use an image loader such as Coil or Glide.
 * @param zoomEnabled Pinch to zoom, drag to pan and double tap to zoom each page. Paging is
 * paused while a page is zoomed in; double tap or pinch out to page again.
 * @param content A composable for customizing the preview UI layout.
 */
fun ImagePickerGraphBuilder.PreviewScreen(
    imageContent: (@Composable (MediaContent) -> Unit)? = null,
    zoomEnabled: Boolean = true,
    content: @Composable PreviewScreenScope.() -> Unit = { }
){
    this as? ImagePickerGraphContext ?: error("ImagePickerGraphBuilder is not ImagePickerGraphContext")
    builder.composable(
        route = Route.PREVIEW,
        arguments = listOf(
            navArgument("index") {
                type = NavType.IntType
            }
        )
    ) {
        val initializeFirstVisibleItemIndex = it.arguments?.getInt("index") ?: 0

        PreviewScaffold(
            viewModel = viewModel,
            state = state,
            initializeFirstVisibleItemIndex = initializeFirstVisibleItemIndex,
            imageContent = imageContent,
            zoomEnabled = zoomEnabled,
            onNavigateToEdit = { navController.navigate(Route.edit(it.uri)) { launchSingleTop = true } },
            onBack = { navController.popBackStack() },
            content = content
        )
    }
}

/**
 * Crops, turns and mirrors one image. Opened from `onNavigateToEditScreen` of the preview bar
 * or the preview screen. The edit is saved with the selection, and written to a file by
 * `ImagePickerNavHostState.export`; the original is never changed.
 *
 * In the frame, drag a corner or an edge to resize the crop, or inside it to move it. With a
 * locked ratio only the corners resize.
 *
 * @param aspectRatios The crop ratios your bars offer, given back as `aspectRatios` in the scope.
 * @param initialAspectRatio The ratio the crop starts locked to, fitted and centered, for media
 * not edited before; media edited before keep their crop. To require a ratio, such as 1:1 for a
 * profile photo, start with it and leave [AspectRatio.Free] out of the ratios your bars offer.
 * @param topBar Drawn above the image, e.g. cancel and done buttons.
 * @param bottomBar Drawn below the image, e.g. rotate, flip and ratio buttons.
 */
fun ImagePickerGraphBuilder.EditScreen(
    aspectRatios: List<AspectRatio> = AspectRatio.Defaults,
    initialAspectRatio: AspectRatio = AspectRatio.Free,
    topBar: @Composable EditScreenScope.() -> Unit = {},
    bottomBar: @Composable EditScreenScope.() -> Unit = {},
) {
    this as? ImagePickerGraphContext ?: error("ImagePickerGraphBuilder is not ImagePickerGraphContext")
    builder.composable(
        route = Route.EDIT,
        arguments = listOf(navArgument(Route.EDIT_URI) { type = NavType.StringType })
    ) { entry ->
        val uri = entry.arguments?.getString(Route.EDIT_URI)?.let(Uri::parse) ?: return@composable
        EditScaffold(
            viewModel = viewModel,
            uri = uri,
            aspectRatios = aspectRatios,
            initialAspectRatio = initialAspectRatio,
            onClose = { navController.popBackStack() },
            topBar = topBar,
            bottomBar = bottomBar,
        )
    }
}
