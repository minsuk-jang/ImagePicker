package com.jms.imagePicker.ui

import android.os.Build
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.rememberNavController
import com.jms.imagePicker.data.LocalMediaContentsDataSource
import com.jms.imagePicker.manager.API21MediaContentManager
import com.jms.imagePicker.manager.API29MediaContentManager
import com.jms.imagePicker.manager.MediaQuery
import com.jms.imagePicker.ui.scope.ImagePickerGraphBuilder
import com.jms.imagePicker.ui.state.ImagePickerNavHostState
import com.jms.imagePicker.ui.state.rememberImagePickerNavHostState
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

internal object Route {
    const val GRAPH = "graph_image_picker"
    const val PICKER = "route_image_list"
    const val PREVIEW = "route_preview?{index}"
    const val EDIT_URI = "uri"
    const val EDIT = "route_edit?$EDIT_URI={$EDIT_URI}"

    fun preview(index: Int) = "route_preview?$index"
    fun edit(uri: android.net.Uri) = "route_edit?$EDIT_URI=${android.net.Uri.encode(uri.toString())}"
}

/**
 * Hosts the picker's screens, declared in [builder].
 *
 * @param state Holds the configuration and the selection result.
 * @param onMaxSelectionExceeded Called when the user tries to select more than
 * [ImagePickerNavHostState.max] items, for example to show a message.
 * During a drag selection it is called once per gesture.
 * @param builder Declares the screens: `ImagePickerScreen` and optionally `PreviewScreen`.
 */
@Composable
fun ImagePickerNavHost(
    state: ImagePickerNavHostState = rememberImagePickerNavHostState(),
    onMaxSelectionExceeded: () -> Unit = {},
    builder: ImagePickerGraphBuilder.() -> Unit
) {
    val context = LocalContext.current
    val navController = rememberNavController()
    val viewModel: ImagePickerViewModel = viewModel {
        val query = MediaQuery(filter = state.mediaFilter)
        ImagePickerViewModel(
            localMediaContentsDataSource = LocalMediaContentsDataSource(
                contentManager = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    API29MediaContentManager(context = context.applicationContext, query = query)
                } else
                    API21MediaContentManager(context = context.applicationContext, query = query)
            ),
            max = state.max,
            initialSelection = state.selectedUris,
            albumOptions = state.albumOptions,
            initialEdits = state.edits,
        )
    }
    val currentOnMaxSelectionExceeded by rememberUpdatedState(onMaxSelectionExceeded)

    LaunchedEffect(viewModel) {
        launch {
            viewModel.selectedUris.collect {
                state.updateSelectedUris(uris = it)
            }
        }
        launch {
            viewModel.selectedMediaContents.collectLatest {
                state.updateMediaContents(mediaContents = it)
            }
        }
        launch {
            viewModel.edits.collect { state.updateEdits(it) }
        }
        launch {
            viewModel.maxSelectionExceeded.collect {
                currentOnMaxSelectionExceeded()
            }
        }
    }

    NavHost(
        modifier = Modifier
            .fillMaxSize(),
        navController = navController,
        startDestination = Route.PICKER,
        route = Route.GRAPH,
        enterTransition = { EnterTransition.None },
        exitTransition = { ExitTransition.None }
    ) {
        val ctxImpl = ImagePickerGraphContext(
            viewModel = viewModel,
            navController = navController,
            state = state,
            builder = this
        )

        ctxImpl.builder()
    }
}

internal class ImagePickerGraphContext(
    val builder: NavGraphBuilder,
    val navController: NavController,
    val viewModel: ImagePickerViewModel,
    val state: ImagePickerNavHostState,
) : ImagePickerGraphBuilder