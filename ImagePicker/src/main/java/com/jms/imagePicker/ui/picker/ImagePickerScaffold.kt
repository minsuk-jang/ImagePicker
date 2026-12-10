package com.jms.imagePicker.ui.picker

import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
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
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.paging.LoadState
import androidx.paging.compose.LazyPagingItems
import androidx.paging.compose.collectAsLazyPagingItems
import androidx.paging.compose.itemKey
import com.jms.imagePicker.capture.CaptureOptions
import com.jms.imagePicker.capture.rememberCameraCapture
import com.jms.imagePicker.image.MediaThumbnail
import com.jms.imagePicker.extensions.photoGridDragHandler
import com.jms.imagePicker.edit.MediaEdit
import com.jms.imagePicker.model.Album
import com.jms.imagePicker.model.GridConfig
import com.jms.imagePicker.model.MediaContent
import com.jms.imagePicker.model.MediaDate
import kotlinx.coroutines.flow.map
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
    onNavigateToEdit: (MediaContent) -> Unit = {},
    albumTopBar: @Composable ImagePickerAlbumScope.() -> Unit = {},
    previewTopBar: @Composable ImagePickerPreviewScope.() -> Unit = {},
    limitedAccessContent: @Composable ImagePickerLimitedAccessScope.() -> Unit = {},
    cameraContent: (@Composable ImagePickerCameraScope.() -> Unit)? = null,
    captureOptions: CaptureOptions = CaptureOptions(),
    onCaptureError: (Throwable) -> Unit = {},
    thumbnailContent: (@Composable (MediaContent) -> Unit)? = null,
    gridConfig: GridConfig = GridConfig(),
    dateHeaderContent: (@Composable (MediaDate) -> Unit)? = null,
    cellContent: @Composable ImagePickerCellScope.() -> Unit
) {
    val dateUnit = if (dateHeaderContent != null) gridConfig.dateUnit else null
    val gridItems = remember(viewModel, dateUnit) {
        viewModel.mediaContents.map { it.toGridItems(dateUnit) }
    }.collectAsLazyPagingItems()
    val mediaAccess = rememberMediaAccess(
        mediaTypes = viewModel.mediaTypes,
        onAccessChanged = {
            viewModel.refresh()
            gridItems.refresh()
        }
    )
    val selectedImages by viewModel.selectedMediaContents.collectAsState()
    val selectedUris by viewModel.selectedUris.collectAsState()
    val edits = viewModel.edits.collectAsState()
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

            override fun onNavigateToEditScreen(mediaContent: MediaContent) {
                onNavigateToEdit(mediaContent)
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
            gridItems = gridItems,
            gridConfig = gridConfig,
            dateHeaderContent = dateHeaderContent,
            selectedUris = currentSelectedUris,
            edits = edits,
            headerContent = cameraContent?.let { content -> { cameraScopeImpl.content() } },
            thumbnailContent = thumbnailContent,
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
                            // The preview pages through the media alone, without headers.
                            val index = gridItems.itemSnapshotList.items
                                .filterIsInstance<GridItem.Media>()
                                .indexOfFirst { it.content.uri == mediaContent.uri }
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
    gridItems: LazyPagingItems<GridItem>,
    selectedUris: State<List<Uri>>,
    edits: State<Map<Uri, MediaEdit>>,
    onDragStart: (Uri) -> Unit,
    onDrag: (start: Uri, end: Uri, List<MediaContent>) -> Unit,
    onDragEnd: () -> Unit = {},
    gridConfig: GridConfig = GridConfig(),
    headerContent: (@Composable () -> Unit)? = null,
    dateHeaderContent: (@Composable (MediaDate) -> Unit)? = null,
    thumbnailContent: (@Composable (MediaContent) -> Unit)? = null,
    cellContent: @Composable (MediaContent) -> Unit
) {
    // Read through State: the drag handler's pointerInput is created once and outlives recompositions.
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
    val cellSize = (screenWidthDp / gridConfig.columns).dp

    if (gridItems.loadState.refresh is LoadState.Loading) return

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
                    val media = gridItems.itemSnapshotList.items
                        .filterIsInstance<GridItem.Media>()
                        .map { it.content }
                    currentOnDrag(start, end, media)
                },
                onDragEnd = {
                    dragSelecting = false
                    currentOnDragEnd()
                }
            ),
        state = gridState,
        userScrollEnabled = !dragSelecting,
        columns = GridCells.Fixed(gridConfig.columns),
        verticalArrangement = Arrangement.spacedBy(gridConfig.spacing),
        horizontalArrangement = Arrangement.spacedBy(gridConfig.spacing),
    ) {
        if (headerContent != null) {
            item(key = CAMERA_CELL_KEY, contentType = CAMERA_CELL_KEY) {
                Box(modifier = Modifier.aspectRatio(1f)) {
                    headerContent()
                }
            }
        }

        if (dateHeaderContent == null) {
            // No headers: every cell is a media, so one items() block is enough.
            items(
                count = gridItems.itemCount,
                key = gridItems.itemKey { it.key },
                contentType = { MEDIA_CONTENT_TYPE },
            ) { index ->
                (gridItems[index] as? GridItem.Media)?.let {
                    MediaCell(it.content, selectedUris, edits, cellSize, thumbnailContent, cellContent)
                }
            }
            return@LazyVerticalGrid
        }

        // With headers each cell is declared on its own, since a header spans the row or sticks.
        // peek() reads the loaded item without asking for more pages; the cell's content asks.
        for (index in 0 until gridItems.itemCount) {
            when (val item = gridItems.peek(index)) {
                is GridItem.Header -> {
                    val header: @Composable () -> Unit = {
                        // Fetching the header loads pages around it, as a cell would.
                        val date = (gridItems[index] as? GridItem.Header)?.date ?: item.date
                        dateHeaderContent(date)
                    }
                    if (gridConfig.stickyDateHeader) {
                        stickyHeader(key = item.key, contentType = HEADER_CONTENT_TYPE) { header() }
                    } else {
                        item(
                            key = item.key,
                            span = { GridItemSpan(maxLineSpan) },
                            contentType = HEADER_CONTENT_TYPE,
                        ) { header() }
                    }
                }

                is GridItem.Media -> item(key = item.key, contentType = MEDIA_CONTENT_TYPE) {
                    val content = (gridItems[index] as? GridItem.Media)?.content ?: item.content
                    MediaCell(content, selectedUris, edits, cellSize, thumbnailContent, cellContent)
                }

                null -> Unit
            }
        }
    }
}

@Composable
private fun MediaCell(
    rawContent: MediaContent,
    selectedUris: State<List<Uri>>,
    edits: State<Map<Uri, MediaEdit>>,
    cellSize: Dp,
    thumbnailContent: (@Composable (MediaContent) -> Unit)?,
    cellContent: @Composable (MediaContent) -> Unit,
) {
    val order = selectedUris.value.indexOf(rawContent.uri)
    val mediaContent = rawContent.copy(selectedOrder = order, edit = edits.value[rawContent.uri])
    Box(
        modifier = Modifier.aspectRatio(1f)
    ) {
        if (thumbnailContent != null) {
            thumbnailContent(mediaContent)
        } else {
            MediaThumbnail(
                mediaContent = mediaContent,
                modifier = Modifier.fillMaxSize(),
                size = cellSize,
            )
        }

        cellContent(mediaContent)
    }
}

private const val CAMERA_CELL_KEY = "image_picker_camera_cell"
private const val HEADER_CONTENT_TYPE = "image_picker_date_header"
private const val MEDIA_CONTENT_TYPE = "image_picker_media"
