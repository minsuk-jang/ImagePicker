package com.jms.imagePicker.ui

import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import coil.compose.AsyncImage
import coil.request.CachePolicy
import coil.request.ImageRequest
import coil.size.Scale
import com.jms.imagePicker.model.MediaContent
import java.util.Collections.emptyList
import kotlin.math.abs


/**
 * Selected media in a row. Tap an item to deselect it; long-press and drag it sideways
 * to change the selection order: it moves to where it is dropped.
 */
@Composable
internal fun ImagePreviewBar(
    modifier: Modifier = Modifier,
    mediaContents: List<MediaContent>,
    onClick: (MediaContent) -> Unit = {},
    onMove: (from: Int, to: Int) -> Unit = { _, _ -> },
) {
    val context = LocalContext.current
    val listState = rememberLazyListState()
    val currentMediaContents by rememberUpdatedState(mediaContents)
    val currentOnMove by rememberUpdatedState(onMove)
    var draggingUri by remember { mutableStateOf<Uri?>(null) }
    var dragOffset by remember { mutableFloatStateOf(0f) }

    LazyRow(
        state = listState,
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        contentPadding = PaddingValues(start = 10.dp, top = 1.dp, bottom = 5.dp, end = 10.dp)
    ) {
        items(
            items = mediaContents,
            key = { it.uri }
        ) { item ->
            val dragging = item.uri == draggingUri
            Box(
                modifier = Modifier
                    .size(54.dp)
                    .clickable { onClick(item) }
                    // On the item, not the row: the row's scrolling would otherwise take the drag.
                    .pointerInput(item.uri) {
                        fun reset() {
                            draggingUri = null
                            dragOffset = 0f
                        }
                        detectDragGesturesAfterLongPress(
                            onDragStart = {
                                draggingUri = item.uri
                                dragOffset = 0f
                            },
                            onDrag = { change, amount ->
                                change.consume()
                                dragOffset += amount.x
                            },
                            onDragEnd = {
                                val to = listState.dropIndex(
                                    key = item.uri,
                                    offset = dragOffset,
                                    items = currentMediaContents
                                )
                                val from = currentMediaContents.indexOfFirst { it.uri == item.uri }
                                if (from >= 0 && to != null) currentOnMove(from, to)
                                reset()
                            },
                            onDragCancel = { reset() }
                        )
                    }
                    .then(
                        if (dragging) Modifier
                            .zIndex(1f)
                            .graphicsLayer {
                                translationX = dragOffset
                                scaleX = 1.1f
                                scaleY = 1.1f
                            }
                        else Modifier.animateItem()
                    )
            ) {
                val request = remember(item.uri) {
                    ImageRequest.Builder(context)
                        .scale(Scale.FILL)
                        .memoryCachePolicy(CachePolicy.WRITE_ONLY)
                        .diskCachePolicy(CachePolicy.READ_ONLY)
                        .networkCachePolicy(CachePolicy.DISABLED)
                        .data(item.uri)
                        .build()
                }

                AsyncImage(
                    modifier = Modifier.matchParentSize(),
                    model = request,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                )

                Box(
                    modifier = Modifier
                        .size(16.dp)
                        .align(Alignment.TopEnd)
                        .background(color = Color.DarkGray.copy(alpha = 0.7f), shape = CircleShape)
                ) {
                    Icon(
                        modifier = Modifier
                            .size(12.dp)
                            .align(Alignment.Center),
                        imageVector = Icons.Default.Close, contentDescription = "close",
                        tint = Color.White
                    )
                }
            }
        }
    }
}

/**
 * Index in [items] of the visible item nearest to the center of the item with [key],
 * after it was dragged by [offset] pixels.
 */
private fun LazyListState.dropIndex(
    key: Uri,
    offset: Float,
    items: List<MediaContent>,
): Int? {
    val visible = layoutInfo.visibleItemsInfo
    val dragged = visible.firstOrNull { it.key == key } ?: return null
    val center = dragged.offset + dragged.size / 2 + offset.toInt()
    val target = visible.minBy { abs(it.offset + it.size / 2 - center) }
    return items.indexOfFirst { it.uri == target.key }.takeIf { it >= 0 }
}


@Preview(showBackground = true)
@Composable
private fun Preview_ImagePreviewBar() {
    ImagePreviewBar(mediaContents = emptyList())
}
