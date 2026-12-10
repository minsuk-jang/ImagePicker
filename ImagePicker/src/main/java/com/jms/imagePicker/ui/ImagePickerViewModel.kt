package com.jms.imagePicker.ui

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.paging.PagingData
import androidx.paging.cachedIn
import com.jms.imagePicker.data.LocalMediaContentsDataSource
import com.jms.imagePicker.edit.MediaEdit
import com.jms.imagePicker.model.Action
import com.jms.imagePicker.model.Album
import com.jms.imagePicker.model.AlbumOptions
import com.jms.imagePicker.model.MediaContent
import com.jms.imagePicker.model.MediaType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.max
import kotlin.math.min

internal class ImagePickerViewModel(
    private val localMediaContentsDataSource: LocalMediaContentsDataSource,
    private val max: Int,
    initialSelection: List<Uri> = emptyList(),
    private val albumOptions: AlbumOptions = AlbumOptions(),
    initialEdits: Map<Uri, MediaEdit> = emptyMap(),
) : ViewModel() {
    private var dragSnapshot: Set<Uri> = emptySet()
    private var dragAction: Action = Action.ADD
    private var dragLimitReported: Boolean = false

    private val _selectedUris: MutableStateFlow<List<Uri>> =
        MutableStateFlow(initialSelection.distinct().take(max))
    val selectedUris: StateFlow<List<Uri>> = _selectedUris.asStateFlow()

    private val _edits: MutableStateFlow<Map<Uri, MediaEdit>> = MutableStateFlow(initialEdits)

    /** Edits by media uri. Kept when a media is deselected, so selecting it again keeps them. */
    val edits: StateFlow<Map<Uri, MediaEdit>> = _edits.asStateFlow()

    private val _selectedMediaContents =
        MutableStateFlow<List<MediaContent>>(emptyList())
    val selectedMediaContents: StateFlow<List<MediaContent>> =
        combine(_selectedMediaContents, _edits) { contents, edits ->
            contents.map { it.copy(edit = edits[it.uri]) }
        }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    private val _albums: MutableStateFlow<List<Album>> = MutableStateFlow(mutableListOf())
    val albums: StateFlow<List<Album>> = _albums.asStateFlow()

    private val _selectedAlbum: MutableStateFlow<Album?> = MutableStateFlow(null)
    val selectedAlbum: StateFlow<Album?> = _selectedAlbum.asStateFlow()

    private val _maxSelectionExceeded = MutableSharedFlow<Unit>(
        extraBufferCapacity = 1,
        onBufferOverflow = BufferOverflow.DROP_OLDEST
    )

    /** Emits when the user tries to select more than [max] items. */
    val maxSelectionExceeded: SharedFlow<Unit> = _maxSelectionExceeded.asSharedFlow()

    private companion object {
        const val MEDIA_CHANGE_DEBOUNCE_MS = 300L
    }

    val mediaTypes: Set<MediaType> get() = localMediaContentsDataSource.mediaTypes

    val mediaContents: Flow<PagingData<MediaContent>> =
        _selectedAlbum.flatMapLatest {
            localMediaContentsDataSource.getMediaContents(
                albumId = it?.id
            )
        }.cachedIn(viewModelScope)

    init {
        loadAlbums()
        observeSelectedUris()
        observeMediaChanges()
        if (_selectedUris.value.isNotEmpty()) syncSelection()
    }

    /** Keeps album counts and the selection in step with the gallery (e.g. deleted items). */
    @OptIn(FlowPreview::class)
    private fun observeMediaChanges() {
        viewModelScope.launch {
            localMediaContentsDataSource.observeChanges()
                .debounce(MEDIA_CHANGE_DEBOUNCE_MS)
                .collect { refresh() }
        }
    }

    private fun loadAlbums() {
        viewModelScope.launch(Dispatchers.IO) {
            val albums = runCatching { localMediaContentsDataSource.getAlbums(albumOptions) }
                .getOrElse { return@launch }

            _albums.update { albums }
            _selectedAlbum.update { current ->
                // Keep the album the user is looking at, if it is still there.
                albums.firstOrNull { it.id == current?.id } ?: albums.getOrNull(0)
            }
        }
    }

    /**
     * Reloads what depends on which media is visible: the albums and the selection.
     * Call it when access to media changed, for example after a permission change.
     * The grid itself is refreshed by the caller through its paging items.
     */
    fun refresh() {
        loadAlbums()
        syncSelection()
    }

    /**
     * Replaces the selected uris with the picker's own uris for them and drops the ones that are
     * no longer visible (deleted, filtered out or not accessible). Uris given from outside may
     * use another form of the same item, which would otherwise never match a grid cell.
     */
    private fun syncSelection() {
        viewModelScope.launch(Dispatchers.IO) {
            val snapshot = _selectedUris.value
            val resolved = runCatching {
                localMediaContentsDataSource.getMediaContents(snapshot).map { it.uri }.take(max)
            }.getOrElse { return@launch }

            // If the user changed the selection meanwhile, their change wins.
            _selectedUris.compareAndSet(snapshot, resolved)
        }
    }

    fun selectedAlbum(album: Album) {
        _selectedAlbum.update { album }
    }

    fun select(uri: Uri) {
        viewModelScope.launch {
            val current = _selectedUris.value.toMutableList()
            val index = current.indexOf(uri)
            if (index == -1) {
                if (current.size < max) current.add(uri)
                else _maxSelectionExceeded.tryEmit(Unit)
            } else {
                current.removeAt(index)
            }
            _selectedUris.update { current }
        }
    }

    /**
     * Selects a photo just taken with the camera, unless the selection is full or the picker
     * does not show images. The grid shows it once MediaStore reports the change.
     */
    fun selectCaptured(uri: Uri) {
        if (MediaType.Image !in mediaTypes) return
        viewModelScope.launch {
            val current = _selectedUris.value
            if (uri in current) return@launch
            if (current.size >= max) {
                _maxSelectionExceeded.tryEmit(Unit)
                return@launch
            }
            _selectedUris.update { it + uri }
        }
    }

    /**
     * Moves the selected item at [from] to [to], both indexes into the selection order.
     */
    fun moveSelection(from: Int, to: Int) {
        viewModelScope.launch {
            _selectedUris.update { it.moved(from = from, to = to) }
        }
    }

    fun startDrag(uri: Uri) {
        viewModelScope.launch {
            dragLimitReported = false
            val current = _selectedUris.value.toMutableList()
            val index = current.indexOf(uri)
            if (index == -1) {
                dragAction = Action.ADD
                if (current.size < max) {
                    current.add(uri)
                } else {
                    reportDragLimit()
                }
            } else {
                current.removeAt(index)
                dragAction = Action.REMOVE
            }
            dragSnapshot = current.toSet()
            _selectedUris.update { current }
        }
    }

    /**
     * Applies the drag from the media [start] to the media [end], both included, in the order
     * of [mediaContents].
     */
    fun updateDragSelection(start: Uri, end: Uri, mediaContents: List<MediaContent>) {
        viewModelScope.launch {
            val startIndex = mediaContents.indexOfFirst { it.uri == start }
            val endIndex = mediaContents.indexOfFirst { it.uri == end }
            if (startIndex == -1 || endIndex == -1) return@launch
            val indexes = dragRange(start = startIndex, end = endIndex, size = mediaContents.size)
                ?: return@launch
            val range = indexes.map { mediaContents[it] }

            val newList = dragSnapshot.toMutableList()
            range.forEach { item ->
                when (dragAction) {
                    Action.ADD -> if (!dragSnapshot.contains(item.uri)) {
                        if (newList.size < max) newList.add(item.uri)
                        else reportDragLimit()
                    }

                    Action.REMOVE -> newList.remove(item.uri)
                }
            }

            _selectedUris.update { newList }
        }
    }

    fun endDrag() {
        viewModelScope.launch {
            dragSnapshot = emptySet()
        }
    }

    /**
     * Saves [edit] for [uri], or clears it when it changes nothing, and selects the media if it
     * is not yet: editing is a way of choosing it.
     */
    fun applyEdit(uri: Uri, edit: MediaEdit) {
        _edits.update { if (edit.isIdentity) it - uri else it + (uri to edit) }
        if (uri !in _selectedUris.value) select(uri)
    }

    /** The media at [uri], as the grid shows it, or null if it is not visible. */
    suspend fun mediaContentOf(uri: Uri): MediaContent? = withContext(Dispatchers.IO) {
        runCatching { localMediaContentsDataSource.getMediaContents(listOf(uri)) }
            .getOrNull()?.firstOrNull()
    }

    /** Reports the limit once per drag gesture, not once per cell crossed. */
    private fun reportDragLimit() {
        if (dragLimitReported) return
        dragLimitReported = true
        _maxSelectionExceeded.tryEmit(Unit)
    }

    private fun observeSelectedUris() {
        viewModelScope.launch(Dispatchers.IO) {
            _selectedUris.collectLatest { uris ->
                // Reordering or deselecting needs no query: only look up items not known yet.
                val known = _selectedMediaContents.value.associateBy { it.id }
                val missing = uris.filter { it.mediaId !in known }
                val fetched = if (missing.isEmpty()) emptyMap() else {
                    runCatching { localMediaContentsDataSource.getMediaContents(missing) }
                        .getOrElse { return@collectLatest }
                        .associateBy { it.id }
                }

                val newList = uris
                    .mapNotNull { uri -> uri.mediaId?.let { known[it] ?: fetched[it] } }
                    .mapIndexed { index, item -> item.copy(selectedOrder = index) }
                _selectedMediaContents.update { newList }
            }
        }
    }

}

/**
 * Indexes covered by a drag from [start] to [end] (both included) in a list of [size] items,
 * in the order the finger passed them. Null when the range lies outside the list.
 */
internal fun dragRange(start: Int, end: Int, size: Int): List<Int>? {
    val from = min(start, end).coerceAtLeast(0)
    val to = max(start, end).coerceAtMost(size - 1)
    if (from > to) return null
    return if (start <= end) (from..to).toList() else (to downTo from).toList()
}

private val Uri.mediaId: Long? get() = lastPathSegment?.toLongOrNull()

/**
 * Returns a copy of this list with the element at [from] moved to [to].
 * Out-of-range indexes leave the list unchanged.
 */
internal fun <T> List<T>.moved(from: Int, to: Int): List<T> {
    if (from !in indices || to !in indices || from == to) return this
    return toMutableList().apply { add(to, removeAt(from)) }
}
