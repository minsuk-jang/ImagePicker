package com.jms.imagePicker

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.graphics.Color.Companion.Gray
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.jms.imagePicker.image.MediaThumbnail
import com.jms.imagePicker.model.AlbumOptions
import com.jms.imagePicker.model.AlbumSort
import com.jms.imagePicker.model.DateUnit
import com.jms.imagePicker.model.GridConfig
import com.jms.imagePicker.model.MediaFilter
import com.jms.imagePicker.ui.ImagePickerNavHost
import com.jms.imagePicker.ui.ImagePreviewBar
import com.jms.imagePicker.ui.scope.ImagePickerScreen
import com.jms.imagePicker.ui.scope.PreviewScreen
import com.jms.imagePicker.edit.AspectRatio
import com.jms.imagePicker.edit.ExportOptions
import com.jms.imagePicker.edit.PickedMedia
import com.jms.imagePicker.model.MediaType
import com.jms.imagePicker.ui.scope.EditScreen
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import androidx.compose.runtime.Composable
import androidx.compose.material3.TextButton
import androidx.compose.material3.AlertDialog
import androidx.compose.material.icons.filled.Edit
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.layout.PaddingValues
import com.jms.imagePicker.ui.state.rememberImagePickerNavHostState
import com.jms.imagePicker.ui.theme.ImagePickerTheme

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            ImagePickerTheme(
                darkTheme = false
            ) {
                // A surface container using the 'background' color from the theme

                val iconOfExpandContent = rememberVectorPainter(
                    ImageVector.vectorResource(R.drawable.expand_content)
                )

                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {

                    val permissions = when {
                        Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE -> arrayOf(
                            Manifest.permission.READ_MEDIA_IMAGES,
                            Manifest.permission.READ_MEDIA_VIDEO,
                            Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED
                        )

                        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU -> arrayOf(
                            Manifest.permission.READ_MEDIA_IMAGES,
                            Manifest.permission.READ_MEDIA_VIDEO
                        )

                        else -> arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)
                    }

                    // Full or limited ("Select photos") access both open the picker.
                    fun hasAccess() = permissions.any {
                        ContextCompat.checkSelfPermission(this, it) ==
                                PackageManager.PERMISSION_GRANTED
                    }

                    var granted by remember { mutableStateOf(hasAccess()) }
                    val permissionLauncher = rememberLauncherForActivityResult(
                        ActivityResultContracts.RequestMultiplePermissions()
                    ) { granted = hasAccess() }

                    LaunchedEffect(Unit) {
                        if (!granted) permissionLauncher.launch(permissions)
                    }

                    if (granted) {
                        val context = LocalContext.current
                        val state = rememberImagePickerNavHostState(
                            max = 30,
                            mediaFilter = MediaFilter.All,
                            albumOptions = AlbumOptions(allAlbumName = "All", sort = AlbumSort.Recent),
                        )

                        var expand by remember {
                            mutableStateOf(false)
                        }
                        val scope = rememberCoroutineScope()
                        var exporting by remember { mutableStateOf(false) }
                        var exported by remember { mutableStateOf<List<PickedMedia>?>(null) }

                        exported?.let { results ->
                            ExportResultDialog(results = results, onDismiss = { exported = null })
                        }


                        ImagePickerNavHost(
                            state = state,
                            onMaxSelectionExceeded = {
                                Toast.makeText(
                                    context,
                                    "You can select up to ${state.max} items",
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        ) {
                            ImagePickerScreen(
                                albumTopBar = {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Spacer(modifier = Modifier.width(10.dp))
                                        Text(
                                            modifier = Modifier
                                                .height(48.dp)
                                                .clickable {
                                                    expand = true
                                                }
                                                .wrapContentHeight(Alignment.CenterVertically),
                                            text = "${selectedAlbum?.name}(${selectedAlbum?.count})",
                                            fontSize = 20.sp,
                                            color = Color.Black,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        DropdownMenu(
                                            modifier = Modifier.wrapContentSize(),
                                            expanded = expand, onDismissRequest = { }) {
                                            albums.forEach {
                                                DropdownMenuItem(
                                                    leadingIcon = {
                                                        it.coverUri?.let { cover ->
                                                            MediaThumbnail(
                                                                uri = cover,
                                                                modifier = Modifier
                                                                    .size(36.dp)
                                                                    .clip(RoundedCornerShape(4.dp)),
                                                                size = 36.dp,
                                                            )
                                                        }
                                                    },
                                                    text = {
                                                        Text(text = "${it.name}(${it.count})")
                                                    },
                                                    onClick = {
                                                        expand = false
                                                        onClick(it)
                                                    }
                                                )
                                            }
                                        }
                                        Spacer(modifier = Modifier.weight(1f))
                                        TextButton(
                                            enabled = !exporting,
                                            onClick = {
                                                scope.launch {
                                                    exporting = true
                                                    exported = state.export(
                                                        context,
                                                        ExportOptions(maxSize = 2048),
                                                    )
                                                    exporting = false
                                                }
                                            }
                                        ) {
                                            Text(if (exporting) "Exporting…" else "Done(${state.selectedUris.size})")
                                        }
                                    }
                                },
                                previewTopBar = {
                                    ImagePreviewBar(
                                        mediaContents = selectedMediaContents,
                                        onClick = { onNavigateToEditScreen(it) },
                                        onRemove = { onDeselect(it) },
                                        onMove = { from, to -> onMove(from, to) }
                                    )
                                },
                                limitedAccessContent = {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .background(Color(0xFFF1F3F4))
                                            .padding(horizontal = 12.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            modifier = Modifier.weight(1f),
                                            text = "Only some of your photos are shown.",
                                            fontSize = 13.sp,
                                            color = Color.DarkGray
                                        )
                                        Text(
                                            modifier = Modifier.clickable { onRequestMoreMedia() },
                                            text = "Manage",
                                            fontSize = 13.sp,
                                            color = Color.Blue,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                },
                                cameraContent = {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .background(Color(0xFFE8EAED))
                                            .clickable { onCapture() },
                                        verticalArrangement = Arrangement.Center,
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Add,
                                            contentDescription = "take photo",
                                            tint = Color.DarkGray
                                        )
                                        Text(text = "Camera", fontSize = 13.sp, color = Color.DarkGray)
                                    }
                                },
                                onCaptureError = {
                                    Toast.makeText(context, "Could not take a photo", Toast.LENGTH_SHORT)
                                        .show()
                                },
                                gridConfig = GridConfig(columns = 3, spacing = 3.dp, dateUnit = DateUnit.Day),
                                dateHeaderContent = { date ->
                                    Text(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .background(Color.White)
                                            .padding(horizontal = 12.dp, vertical = 8.dp),
                                        text = "${date.year}.${date.month}.${date.day}",
                                        fontWeight = FontWeight.SemiBold
                                    )
                                },
                                cellContent = {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .clickable { onSelect() }
                                    ) {
                                        Row(
                                            modifier = Modifier.align(Alignment.BottomStart)
                                        ) {
                                            Spacer(modifier = Modifier.width(3.dp))
                                            Column {
                                                Icon(
                                                    modifier = Modifier
                                                        .size(18.dp)
                                                        .background(
                                                            color = Color.Black.copy(alpha = 0.5f),
                                                            shape = RoundedCornerShape(5.dp)
                                                        )
                                                        .clickable {
                                                            onNavigateToPreviewScreen(mediaContent)
                                                        },
                                                    painter = iconOfExpandContent,
                                                    contentDescription = "expand_content",
                                                    tint = Color.White
                                                )
                                                Spacer(modifier = Modifier.height(3.dp))
                                            }
                                        }
                                        mediaContent.durationMillis?.let { duration ->
                                            Text(
                                                modifier = Modifier
                                                    .align(Alignment.BottomEnd)
                                                    .padding(4.dp)
                                                    .background(
                                                        Color.Black.copy(alpha = 0.6f),
                                                        RoundedCornerShape(4.dp)
                                                    )
                                                    .padding(horizontal = 4.dp),
                                                text = formatDuration(duration),
                                                fontSize = 11.sp,
                                                color = Color.White
                                            )
                                        }
                                        if (mediaContent.selected) {
                                            Column(
                                                modifier = Modifier
                                                    .align(Alignment.TopEnd)
                                            ) {
                                                Spacer(Modifier.height(5.dp))
                                                Row {
                                                    Icon(
                                                        imageVector = Icons.Default.CheckCircle,
                                                        contentDescription = "",
                                                        tint = Color.Blue
                                                    )
                                                    Spacer(Modifier.width(5.dp))
                                                }
                                            }
                                        }
                                    }

                                }
                            )

                            PreviewScreen {
                                Box(
                                    modifier = Modifier.fillMaxSize()
                                ) {
                                    Icon(
                                        modifier = Modifier
                                            .align(Alignment.TopStart)
                                            .padding(start = 15.dp, top = 20.dp)
                                            .clickable {
                                                onBack()
                                            },
                                        imageVector = Icons.Default.ArrowBack,
                                        contentDescription = "back",
                                        tint = Color.White
                                    )
                                    Row(
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                    ) {
                                        if (mediaContent.mediaType == MediaType.Image) {
                                            Column {
                                                Spacer(modifier = Modifier.height(20.dp))
                                                Icon(
                                                    modifier = Modifier
                                                        .size(40.dp)
                                                        .background(Color.DarkGray.copy(alpha = 0.5f), CircleShape)
                                                        .clickable { onNavigateToEditScreen(mediaContent) }
                                                        .padding(9.dp),
                                                    imageVector = Icons.Default.Edit,
                                                    contentDescription = "edit",
                                                    tint = Color.White
                                                )
                                            }
                                            Spacer(Modifier.width(12.dp))
                                        }
                                        Column {
                                            Spacer(modifier = Modifier.height(20.dp))
                                            Box(
                                                modifier = Modifier
                                                    .size(40.dp)
                                                    .background(
                                                        color = when (mediaContent.selected) {
                                                            true -> Color.Green.copy(alpha = 0.9f)
                                                            false -> Color.DarkGray.copy(alpha = 0.5f)
                                                        },
                                                        shape = CircleShape
                                                    )
                                                    .border(
                                                        border = BorderStroke(
                                                            width = 3.dp,
                                                            color = when (mediaContent.selected) {
                                                                true -> Color.Green.copy(alpha = 0.9f)
                                                                false -> Color.LightGray
                                                            }
                                                        ),
                                                        shape = CircleShape
                                                    )
                                                    .clickable {
                                                        onToggleSelection(mediaContent)
                                                    }
                                            ) {
                                                if (mediaContent.selected) {
                                                    Text(
                                                        modifier = Modifier
                                                            .align(Alignment.Center),
                                                        text = "${mediaContent.selectedOrder + 1}",
                                                        style = TextStyle(
                                                            fontWeight = FontWeight.W500,
                                                            color = Color.Black,
                                                            fontSize = 15.sp
                                                        )
                                                    )
                                                }
                                            }
                                        }

                                        Spacer(Modifier.width(15.dp))
                                    }
                                }

                            }

                            EditScreen(
                                initialAspectRatio = AspectRatio.Square,
                                topBar = {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 8.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        TextButton(onClick = { onCancel() }) {
                                            Text("Cancel", color = Color.White)
                                        }
                                        Spacer(Modifier.weight(1f))
                                        TextButton(onClick = { reset() }) {
                                            Text("Reset", color = Color.White)
                                        }
                                        TextButton(onClick = { onDone() }) {
                                            Text("Done", color = Color(0xFF8AB4F8), fontWeight = FontWeight.SemiBold)
                                        }
                                    }
                                },
                                bottomBar = {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(bottom = 24.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        LazyRow(
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            contentPadding = PaddingValues(horizontal = 16.dp)
                                        ) {
                                            items(aspectRatios) { ratio ->
                                                val selected = edit.aspectRatio == ratio
                                                Text(
                                                    modifier = Modifier
                                                        .background(
                                                            if (selected) Color.White else Color.DarkGray,
                                                            RoundedCornerShape(16.dp)
                                                        )
                                                        .clickable { setAspectRatio(ratio) }
                                                        .padding(horizontal = 14.dp, vertical = 6.dp),
                                                    text = ratio.toString(),
                                                    color = if (selected) Color.Black else Color.White
                                                )
                                            }
                                        }
                                        Spacer(Modifier.height(12.dp))
                                        Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                                            TextButton(onClick = { rotate() }) {
                                                Text("Rotate ⟲", color = Color.White)
                                            }
                                            TextButton(onClick = { flipHorizontal() }) {
                                                Text("Flip ⇋", color = Color.White)
                                            }
                                        }
                                    }
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun formatDuration(millis: Long): String {
    val totalSeconds = millis / 1000
    return "%d:%02d".format(totalSeconds / 60, totalSeconds % 60)
}

@Composable
private fun ExportResultDialog(results: List<PickedMedia>, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = { TextButton(onClick = onDismiss) { Text("OK") } },
        title = { Text("Exported ${results.size}") },
        text = {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(results) { media ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        MediaThumbnail(
                            uri = media.uri,
                            modifier = Modifier
                                .size(56.dp)
                                .clip(RoundedCornerShape(4.dp)),
                            size = 56.dp,
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = buildString {
                                append(if (media.isWritten) "written" else "original")
                                if (media.edit != null) append(", edited")
                                append("\n${media.width ?: "?"}×${media.height ?: "?"} ${media.mimeType}")
                            },
                            fontSize = 13.sp
                        )
                    }
                }
            }
        }
    )
}
