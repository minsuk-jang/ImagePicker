package com.jms.imagePicker.ui.preview

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.paging.LoadState
import androidx.paging.compose.LazyPagingItems
import androidx.paging.compose.collectAsLazyPagingItems
import com.jms.imagePicker.edit.MediaEdit
import com.jms.imagePicker.image.MediaFullImage
import com.jms.imagePicker.model.MediaContent
import com.jms.imagePicker.ui.ImagePickerViewModel
import com.jms.imagePicker.ui.scope.PreviewScreenScope
import com.jms.imagePicker.ui.state.ImagePickerNavHostState


@Composable
internal fun PreviewScaffold(
    viewModel: ImagePickerViewModel,
    state: ImagePickerNavHostState,
    onBack: () -> Unit = {},
    initializeFirstVisibleItemIndex: Int = 0,
    imageContent: (@Composable (MediaContent) -> Unit)? = null,
    zoomEnabled: Boolean = true,
    onNavigateToEdit: (MediaContent) -> Unit = {},
    content: @Composable PreviewScreenScope.() -> Unit = {}
) {
    val mediaContents = viewModel.mediaContents.collectAsLazyPagingItems()
    val selectedUris by viewModel.selectedUris.collectAsState()
    val edits by viewModel.edits.collectAsState()

    BackHandler {
        onBack()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(color = Color.Black)
    ) {
        if (mediaContents.loadState.refresh is LoadState.Loading) {
            CircularProgressIndicator(
                modifier = Modifier.align(Alignment.Center),
                color = Color.LightGray
            )

            return
        }

        PreviewContent(
            mediaContents = mediaContents,
            selectedUris = selectedUris,
            edits = edits,
            imageContent = imageContent,
            zoomEnabled = zoomEnabled,
            initializeFirstVisibleItemIndex = initializeFirstVisibleItemIndex,
        ) {
            val impl: PreviewScreenScope = remember(viewModel, state, it) {
                object : PreviewScreenScope {
                    override val mediaContent: MediaContent
                        get() = it

                    override fun onBack() {
                        onBack()
                    }

                    override fun onToggleSelection(mediaContent: MediaContent) {
                        viewModel.select(uri = mediaContent.uri)
                    }

                    override fun onNavigateToEditScreen(mediaContent: MediaContent) {
                        onNavigateToEdit(mediaContent)
                    }
                }
            }

            content(impl)
        }
    }
}


@Composable
private fun PreviewContent(
    mediaContents: LazyPagingItems<MediaContent>,
    selectedUris: List<Uri>,
    edits: Map<Uri, MediaEdit>,
    imageContent: (@Composable (MediaContent) -> Unit)? = null,
    zoomEnabled: Boolean = true,
    initializeFirstVisibleItemIndex: Int = 0,
    content: @Composable (MediaContent) -> Unit = {}
) {
    // Pages zoomed in: the pager does not swipe while the current one is.
    val zoomedPages = remember { mutableStateMapOf<Int, Boolean>() }

    val listState = rememberPagerState(
        initialPage = initializeFirstVisibleItemIndex
    ) { mediaContents.itemCount }

    HorizontalPager(
        modifier = Modifier.fillMaxSize(),
        state = listState,
        userScrollEnabled = zoomedPages[listState.currentPage] != true,
    ) { page ->
        val zoomState = rememberZoomState()
        LaunchedEffect(zoomState) {
            snapshotFlow { zoomState.isZoomed }.collect { zoomedPages[page] = it }
        }
        DisposableEffect(page) { onDispose { zoomedPages.remove(page) } }

        mediaContents[page]?.let { raw ->
            val it = raw.copy(edit = edits[raw.uri])
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .zoomable(zoomState, enabled = zoomEnabled)
            ) {
                if (imageContent != null) {
                    imageContent(it)
                } else {
                    MediaFullImage(
                        mediaContent = it,
                        onAspectRatio = { aspect -> zoomState.contentAspect = aspect },
                        modifier = Modifier
                            .matchParentSize()
                            .align(Alignment.Center),
                    )
                }
            }
        }
    }


    // Paging items carry no selection: add it, as the grid does, so the slot sees `selected`.
    mediaContents[listState.currentPage]?.let {
        content(it.copy(selectedOrder = selectedUris.indexOf(it.uri), edit = edits[it.uri]))
    }
}