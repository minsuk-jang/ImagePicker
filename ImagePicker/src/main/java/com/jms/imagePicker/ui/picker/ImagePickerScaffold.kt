package com.jms.imagePicker.ui.picker

import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import androidx.paging.LoadState
import androidx.paging.compose.LazyPagingItems
import androidx.paging.compose.collectAsLazyPagingItems
import androidx.paging.compose.itemKey
import com.jms.imagePicker.capture.CaptureOptions
import com.jms.imagePicker.capture.rememberCameraCapture
import com.jms.imagePicker.component.ImageCell
import com.jms.imagePicker.extensions.photoGridDragHandler
import com.jms.imagePicker.model.Album
import com.jms.imagePicker.model.MediaContent
import com.jms.imagePicker.ui.ImagePickerViewModel
import com.jms.imagePicker.ui.scope.ImagePickerCellScope
import com.jms.imagePicker.permission.MediaAccess
import com.jms.imagePicker.permission.rememberMediaAccess
import com.jms.imagePicker.ui.scope.picker.ImagePickerAlbumScope
import com.jms.imagePicker.ui.scope.picker.ImagePickerCameraScope
import com.jms.imagePicker.ui.scope.picker.ImagePickerLimitedAccessScope
import com.jms.imagePicker.ui.scope.picker.ImagePickerPreviewScope
import com.jms.imagePicker.ui.state.ImagePickerNavHostState
import com.jms.imagePicker.ui.state.rememberImagePickerNavHostState

@Composable
internal fun ImagePickerScaffold(
    state: ImagePickerNavHostState = rememberImagePickerNavHostState(),
    viewModel: ImagePickerViewModel,
    onNavigateToPreview: (Int) -> Unit = {},
    albumTopBar: @Composable ImagePickerAlbumScope.() -> Unit = {},
    previewTopBar: @Composable ImagePickerPreviewScope.() -> Unit = {},
    limitedAccessContent: @Composable ImagePickerLimitedAccessScope.() -> Unit = {},
    cameraContent: (@Composable ImagePickerCameraScope.() -> Unit)? = null,
    captureOptions: CaptureOptions = CaptureOptions(),
    onCaptureError: (Throwable) -> Unit = {},
    cellContent: @Composable ImagePickerCellScope.() -> Unit
) {
    val mediaContents = viewModel.mediaContents.collectAsLazyPagingItems()
    val mediaAccess = rememberMediaAccess(
        mediaTypes = viewModel.mediaTypes,
        onAccessChanged = {
            viewModel.refresh()
            mediaContents.refresh()
        }
    )
    val selectedImages by viewModel.selectedMediaContents.collectAsState()
    val selectedUris by viewModel.selectedUris.collectAsState()
    val albums by viewModel.albums.collectAsState()
    val selectedAlbum by viewModel.selectedAlbum.collectAsState()

    val currentSelectedUris = rememberUpdatedState(selectedUris)

    val previewScopeImpl = remember(viewModel) {
        object : ImagePickerPreviewScope {
            override val selectedMediaContents: List<MediaContent>
                get() = selectedImages

            override fun onDeselect(mediaContent: MediaContent) {
                viewModel.select(uri = mediaContent.uri)
            }

            override fun onMove(from: Int, to: Int) {
                viewModel.moveSelection(from = from, to = to)
            }
        }
    }

    val cameraCapture = rememberCameraCapture(
        options = captureOptions,
        onCaptured = { uri -> if (captureOptions.autoSelect) viewModel.selectCaptured(uri) },
        onError = onCaptureError,
    )
    val cameraScopeImpl = remember(cameraCapture) {
        object : ImagePickerCameraScope {
            override fun onCapture() {
                cameraCapture.capture()
            }
        }
    }

    val limitedAccessScopeImpl = remember(mediaAccess) {
        object : ImagePickerLimitedAccessScope {
            override fun onRequestMoreMedia() {
                mediaAccess.request()
            }
        }
    }

    val albumScopeImpl = remember(viewModel) {
        object : ImagePickerAlbumScope {
            override val albums: List<Album>
                get() = albums

            override val selectedAlbum: Album?
                get() = selectedAlbum

            override fun onClick(album: Album) {
                viewModel.selectedAlbum(album = album)
            }
        }
    }

    Column(
        modifier = Modifier.fillMaxSize()
    ) {
        albumScopeImpl.albumTopBar()
        previewScopeImpl.previewTopBar()
        if (mediaAccess.access == MediaAccess.Limited) {
            limitedAccessScopeImpl.limitedAccessContent()
        }

        ImagePickerContent(
            mediaContents = mediaContents,
            selectedUris = currentSelectedUris,
            headerContent = cameraContent?.let { content -> { cameraScopeImpl.content() } },
            onDragStart = {
                viewModel.startDrag(uri = it)
            },
            onDrag = { start, end, items ->
                if (start != null && end != null) {
                    viewModel.updateDragSelection(
                        start = start,
                        end = end,
                        mediaContents = items,
                    )
                }
            },
            onDragEnd = {
                viewModel.endDrag()
            },
            cellContent = {
                val cellScopeImpl = remember(it) {
                    object : ImagePickerCellScope {
                        override val mediaContent: MediaContent
                            get() = it

                        override fun onSelect() {
                            viewModel.select(uri = it.uri)
                        }

                        override fun onNavigateToPreviewScreen(mediaContent: MediaContent) {
                            val index =
                                mediaContents.itemSnapshotList.indexOfFirst { it?.uri == mediaContent.uri }
                                    .coerceAtLeast(0)
                            onNavigateToPreview(index)
                        }
                    }
                }

                cellContent(cellScopeImpl)
            }
        )
    }
}


@Composable
internal fun ImagePickerContent(
    modifier: Modifier = Modifier,
    mediaContents: LazyPagingItems<MediaContent>,
    selectedUris: State<List<Uri>>,
    onDragStart: (Uri) -> Unit,
    onDrag: (start: Int?, end: Int?, List<MediaContent>) -> Unit,
    onDragEnd: () -> Unit = {},
    headerContent: (@Composable () -> Unit)? = null,
    cellContent: @Composable (MediaContent) -> Unit
) {
    // Cells before the media (the camera cell): grid indexes are shifted by this much.
    // Read through State: the drag handler's pointerInput is created once and outlives recompositions.
    val headerCount by rememberUpdatedState(if (headerContent != null) 1 else 0)
    val currentOnDragStart by rememberUpdatedState(onDragStart)
    val currentOnDrag by rememberUpdatedState(onDrag)
    val currentOnDragEnd by rememberUpdatedState(onDragEnd)
    val gridState = rememberLazyGridState()

    // While a drag selects cells the grid must not scroll by itself: its scrolling would take
    // the vertical movement and cancel the drag. Auto-scroll near the edges still scrolls it,
    // since userScrollEnabled only turns off scrolling by touch.
    var dragSelecting by remember { mutableStateOf(false) }
    val autoScrollThreshold = with(LocalDensity.current) { 15.dp.toPx() }
    val screenWidthDp = LocalConfiguration.current.screenWidthDp
    val width = remember { screenWidthDp / 3 }

    if (mediaContents.loadState.refresh is LoadState.Loading) return

    LazyVerticalGrid(
        modifier = modifier
            .fillMaxSize()
            .photoGridDragHandler(
                lazyGridState = gridState,
                haptics = LocalHapticFeedback.current,
                autoScrollThreshold = autoScrollThreshold,
                onDragStart = {
                    dragSelecting = true
                    currentOnDragStart(it)
                },
                onDrag = { start, end ->
                    currentOnDrag(
                        start?.minus(headerCount),
                        end?.minus(headerCount),
                        mediaContents.itemSnapshotList.items
                    )
                },
                onDragEnd = {
                    dragSelecting = false
                    currentOnDragEnd()
                }
            ),
        state = gridState,
        userScrollEnabled = !dragSelecting,
        columns = GridCells.Fixed(3),
        verticalArrangement = Arrangement.spacedBy(3.dp),
        horizontalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        if (headerContent != null) {
            item(key = CAMERA_CELL_KEY, contentType = CAMERA_CELL_KEY) {
                Box(modifier = Modifier.aspectRatio(1f)) {
                    headerContent()
                }
            }
        }

        items(
            count = mediaContents.itemCount,
            key = mediaContents.itemKey { it.uri }
        ) { index ->
            mediaContents[index]?.let { rawContent ->
                val uris = selectedUris.value
                val order = uris.indexOf(rawContent.uri)
                val mediaContent = rawContent.copy(selectedOrder = order)
                Box(
                    modifier = Modifier.aspectRatio(1f)
                ) {
                    ImageCell(
                        modifier = Modifier.fillMaxSize(),
                        cellDp = width.dp,
                        mediaContent = mediaContent,
                    )

                    cellContent(mediaContent)
                }
            }
        }
    }
}

private const val CAMERA_CELL_KEY = "image_picker_camera_cell"
