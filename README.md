<h1 align = "center">ImagePicker</h1>

<p align = "center">
<img src = "docs/gifs/select.gif" width="200" alt="Tap to select, in order"/>
<img src = "docs/gifs/drag.gif" width="200" alt="Long-press and drag to select many"/>
<img src = "docs/gifs/preview.gif" width="200" alt="Preview with pinch to zoom"/>
<img src = "docs/gifs/edit.gif" width="200" alt="Crop, zoom and move in the editor"/>
</p>

<div align = "center">

[![API](https://img.shields.io/badge/API-21%2B-brightgreen.svg?style=flat)](https://android-arsenal.com/api?level=21)
[![](https://jitpack.io/v/minsuk-jang/ImagePicker.svg)](https://jitpack.io/#minsuk-jang/ImagePicker)
[![License: MIT](https://img.shields.io/badge/License-MIT-yellow.svg)](https://opensource.org/licenses/MIT)

### A fully customizable, DSL-based media picker for Jetpack Compose

Pick photos and videos from the gallery, preview and edit them, and get the result as files.  
Declare the screens like a `NavHost` and draw every part of the UI yourself, or keep the defaults.

</div>

---

## Contents

- [Features](#features)
- [Getting started](#getting-started): [Requirements](#requirements) · [Installation](#installation) · [Permissions](#permissions) · [Quick start](#quick-start)
- [How it works](#how-it-works)
- [Guides](#guides)
  - [Album selector](#album-selector) · [Preview bar](#preview-bar) · [Grid cells](#grid-cells) · [Grid layout and date headers](#grid-layout-and-date-headers)
  - [Camera cell](#camera-cell) · [Partial access (Android 14+)](#partial-access-android-14) · [Images and videos](#images-and-videos)
  - [Preview screen](#preview-screen) · [Edit screen](#edit-screen)
  - [Getting the result](#getting-the-result) · [Exporting files](#exporting-files) · [Using your own image loader](#using-your-own-image-loader)
- [API reference](#api-reference)
- [Migrating from 1.x](#migrating-from-1x)

---

## Features

**Picking**
- Tap to select, with the selection order on each cell; long-press and drag to select many
- Albums to switch between, named and sorted as you like, with cover images
- Images and videos, filtered by type, MIME type or video length
- A camera cell that takes a photo, saves it to the gallery and selects it
- A selection limit, with a callback when the user goes over it
- A selection that can be restored, reordered, and survives rotation and process death
- Android 14 partial access ("selected photos only")

**Viewing**
- Paged grid for large galleries, with columns, spacing and (sticky) date headers
- Full-screen swipeable preview with pinch to zoom, pan and double tap

**Editing and export**
- Built-in editor: crop (free or locked ratio), rotate and flip, without touching the original
- Export to files, with resizing, format conversion (JPEG, WebP, PNG) and EXIF stripping

**Customization**
- Every part of the UI is a slot with its own scope: draw only what you need
- No image-loading dependency; plug in Coil or Glide if you prefer

---

## Getting started

### Requirements

| | |
|---|---|
| Min SDK | 21 |
| Compile SDK | 35 or higher |
| UI | Jetpack Compose (foundation 1.8+) |

### Installation

**1.** Add JitPack to your `settings.gradle`:

```gradle
dependencyResolutionManagement {
    repositories {
        maven { url 'https://jitpack.io' }
    }
}
```

**2.** Add the dependency:

```gradle
dependencies {
    implementation 'com.github.minsuk-jang:ImagePicker:2.0.0'
}
```

### Permissions

Declare what you show in `AndroidManifest.xml`, and **request it at runtime before opening the picker**.

```xml
<!-- Android 12L (API 32) and below -->
<uses-permission android:name="android.permission.READ_EXTERNAL_STORAGE" android:maxSdkVersion="32" />

<!-- Android 13 (API 33) and above -->
<uses-permission android:name="android.permission.READ_MEDIA_IMAGES" />
<uses-permission android:name="android.permission.READ_MEDIA_VIDEO" />                   <!-- only to show videos -->
<uses-permission android:name="android.permission.READ_MEDIA_VISUAL_USER_SELECTED" />   <!-- optional, Android 14+ -->
```

| Permission | When |
|---|---|
| `READ_EXTERNAL_STORAGE` | Android 12L and below |
| `READ_MEDIA_IMAGES` | Android 13+ |
| `READ_MEDIA_VIDEO` | Android 13+, when the picker [shows videos](#images-and-videos) |
| `READ_MEDIA_VISUAL_USER_SELECTED` | Optional, Android 14+: lets users grant [some photos only](#partial-access-android-14) |

The [camera cell](#camera-cell) needs no extra permission on Android 10+.

### Quick start

A working picker with selection numbers, a preview screen and the result:

```kotlin
@Composable
fun PickerScreen(onPicked: (List<MediaContent>) -> Unit) {
    // 1. The picker's state: configuration in, selection out.
    val state = rememberImagePickerNavHostState(max = 10)

    Column {
        Button(onClick = { onPicked(state.selectedMediaContents) }) {
            Text("Done (${state.selectedUris.size})")
        }

        // 2. The screens. The grid draws the thumbnails; slots draw what goes on top.
        ImagePickerNavHost(state = state) {
            ImagePickerScreen(
                cellContent = {
                    Box(Modifier.fillMaxSize().clickable { onSelect() }) {
                        if (mediaContent.selected) {
                            Text(
                                text = "${mediaContent.selectedOrder + 1}",
                                modifier = Modifier.align(Alignment.TopEnd).padding(4.dp),
                            )
                        }
                    }
                }
            )

            PreviewScreen {
                IconButton(onClick = { onBack() }) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                }
            }
        }
    }
}
```

The picker's imports:

```kotlin
import com.jms.imagePicker.ui.ImagePickerNavHost
import com.jms.imagePicker.ui.scope.ImagePickerScreen
import com.jms.imagePicker.ui.scope.PreviewScreen
import com.jms.imagePicker.ui.scope.EditScreen
import com.jms.imagePicker.ui.state.rememberImagePickerNavHostState
import com.jms.imagePicker.model.MediaContent
```

The [sample app](app/src/main/java/com/jms/imagePicker/MainActivity.kt) uses every slot:

<p>
<img src = "docs/gifs/album.gif" width="250" alt="Switch albums"/>
<img src = "docs/gifs/reorder.gif" width="250" alt="Reorder and remove in the preview bar"/>
<img src = "docs/gifs/dates.gif" width="250" alt="Sticky date headers and videos"/>
</p>

---

## How it works

**Screens are declared like a `NavHost`.** `ImagePickerNavHost` holds up to three screens, and the picker
moves between them for you:

```kotlin
ImagePickerNavHost(state = state) {
    ImagePickerScreen(...)  // the grid (required)
    PreviewScreen { ... }   // full-screen preview: declare it to open it from a cell
    EditScreen(...)         // editor: declare it to open it from the preview bar or the preview
}
```

**Each slot gets a scope.** A slot draws one part of the UI, and its scope gives it the data and actions
for that part only, such as `mediaContent` and `onSelect()` in a cell:

| Slot | Scope | What it is for |
|---|---|---|
| `albumTopBar` | `ImagePickerAlbumScope` | Album list and switching |
| `previewTopBar` | `ImagePickerPreviewScope` | The selection: show, deselect, reorder, edit |
| `limitedAccessContent` | `ImagePickerLimitedAccessScope` | Shown only with partial access (Android 14+) |
| `cameraContent` | `ImagePickerCameraScope` | Optional first grid cell that takes a photo |
| `cellContent` | `ImagePickerCellScope` | What goes on top of each thumbnail; select, open the preview |
| `PreviewScreen { }` | `PreviewScreenScope` | Controls over the full-screen preview |
| `EditScreen(topBar, bottomBar)` | `EditScreenScope` | The editor's buttons |

**The state connects the picker to your app.** `ImagePickerNavHostState` takes the configuration (`max`,
`mediaFilter`, ...) and exposes the result (`selectedMediaContents`, `edits`, `export()`).

---

## Guides

### Album selector

`albumTopBar` — `ImagePickerAlbumScope`: `albums`, `selectedAlbum`, `onClick(album)`.

```kotlin
ImagePickerScreen(
    albumTopBar = {
        var expanded by remember { mutableStateOf(false) }
        Box {
            Text(
                text = "${selectedAlbum?.name} (${selectedAlbum?.count})",
                modifier = Modifier.clickable { expanded = true }.padding(12.dp),
            )
            DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                albums.forEach { album ->
                    DropdownMenuItem(
                        leadingIcon = { album.coverUri?.let { MediaThumbnail(uri = it, modifier = Modifier.size(36.dp)) } },
                        text = { Text("${album.name} (${album.count})") },
                        onClick = { expanded = false; onClick(album) },
                    )
                }
            }
        }
    },
    cellContent = { ... }
)
```

The first album (`id == null`) holds all media. Name it and order the others with
`rememberImagePickerNavHostState(albumOptions = AlbumOptions(allAlbumName = "All", sort = AlbumSort.Name))`.
`sort` is `Recent` (default), `Name` or `Count`.

### Preview bar

`previewTopBar` — `ImagePickerPreviewScope`: `selectedMediaContents`, `onDeselect(media)`,
`onMove(from, to)` and `onNavigateToEditScreen(media)`.

```kotlin
previewTopBar = {
    LazyRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        items(selectedMediaContents, key = { it.uri }) { media ->
            Box(Modifier.size(64.dp).clickable { onNavigateToEditScreen(media) }) {
                MediaThumbnail(mediaContent = media, modifier = Modifier.fillMaxSize())
                Icon(
                    Icons.Default.Close, contentDescription = "Remove",
                    modifier = Modifier.align(Alignment.TopEnd).clickable { onDeselect(media) },
                )
            }
        }
    }
}
```

`onMove(from, to)` changes the selection order (indexes into `selectedMediaContents`), e.g. from a
long-press drag. The sample's [`ImagePreviewBar`](app/src/main/java/com/jms/imagePicker/ui/ImagePreviewBar.kt) does this.

### Grid cells

`cellContent` — `ImagePickerCellScope`: `mediaContent`, `onSelect()`, `onNavigateToPreviewScreen(media)`.

The thumbnail is drawn under the slot, so draw only what goes on top of it. **Call `onSelect()`
yourself**, e.g. in `clickable`. Long-press and drag selection works without it.

```kotlin
cellContent = {
    Box(Modifier.fillMaxSize().clickable { onSelect() }) {
        if (mediaContent.selected) {
            Text("${mediaContent.selectedOrder + 1}", Modifier.align(Alignment.TopEnd))
        }
        Icon(
            Icons.Default.Search, contentDescription = "Preview",
            modifier = Modifier.align(Alignment.BottomStart).clickable { onNavigateToPreviewScreen(mediaContent) },
        )
        mediaContent.durationMillis?.let { millis ->
            Text("${millis / 60_000}:%02d".format(millis / 1000 % 60), Modifier.align(Alignment.BottomEnd))
        }
    }
}
```

### Grid layout and date headers

```kotlin
ImagePickerScreen(
    gridConfig = GridConfig(columns = 4, spacing = 2.dp, dateUnit = DateUnit.Day, stickyDateHeader = true),
    dateHeaderContent = { date ->
        Text(
            text = "${date.year}.${date.month}.${date.day}",
            modifier = Modifier.fillMaxWidth().background(Color.White).padding(12.dp),
        )
    },
    cellContent = { ... }
)
```

- Date headers show only when you pass `dateHeaderContent`.
- `DateUnit.Day` or `DateUnit.Month`. With `Month`, `MediaDate.day` is always 1.
- Media are sorted by when they were taken (`DATE_TAKEN`), or last modified when that is unknown.
  Headers use the device's time zone.

### Camera cell

`cameraContent` — `ImagePickerCameraScope`: `onCapture()`. When set, it is the grid's first cell.
The photo is saved to the gallery, shows at the top of the grid and is selected.

```kotlin
ImagePickerScreen(
    cameraContent = {
        Box(Modifier.fillMaxSize().clickable { onCapture() }, contentAlignment = Alignment.Center) {
            Icon(Icons.Default.Add, contentDescription = "Take photo")
        }
    },
    captureOptions = CaptureOptions(autoSelect = true, relativePath = "Pictures/MyApp"),
    onCaptureError = { /* no camera app, permission denied, ... */ },
    cellContent = { ... }
)
```

- `relativePath`: the folder the photo is saved in, `DCIM/Camera` by default. Its last segment is the
  album it appears in.
- If the selection is full, the photo is saved but not selected, and `onMaxSelectionExceeded` is called.

**Permissions**
- No extra permission is needed on Android 10+.
- If your app declares `CAMERA` (e.g. for its own camera screen), Android blocks the camera app until
  it is granted. The picker requests it when the user taps the cell.
- Android 9 and below: declare `WRITE_EXTERNAL_STORAGE` with `android:maxSdkVersion="28"`. The picker
  requests it when needed.

### Partial access (Android 14+)

Users can grant access to **selected photos only**. To support it:

1. Declare `READ_MEDIA_VISUAL_USER_SELECTED`.
2. Request it together with `READ_MEDIA_IMAGES`.
3. Open the picker when either is granted.

The picker then shows the chosen photos and your `limitedAccessContent` slot, where users can choose more.

```kotlin
limitedAccessContent = {
    Row(Modifier.fillMaxWidth().padding(12.dp)) {
        Text("Only some of your photos are shown.", Modifier.weight(1f))
        Text("Manage", Modifier.clickable { onRequestMoreMedia() })
    }
}
```

`onRequestMoreMedia()` opens the system dialog. The grid, albums and selection update afterwards.

### Images and videos

By default the picker shows images without GIFs. Choose with `mediaFilter`:

```kotlin
val state = rememberImagePickerNavHostState(
    mediaFilter = MediaFilter(
        mediaTypes = setOf(MediaType.Image, MediaType.Video),
        excludeMimeTypes = setOf("image/gif"),
        includeMimeTypes = emptySet(),        // if not empty, only these MIME types
        maxVideoDurationMillis = 60_000L,     // only videos up to a minute
    )
)
// Presets: MediaFilter.ImageOnly (default), MediaFilter.VideoOnly, MediaFilter.All
```

Videos have `mediaType == MediaType.Video` and `durationMillis`. Showing videos needs `READ_MEDIA_VIDEO`
on Android 13+.

### Preview screen

`PreviewScreen { }` — `PreviewScreenScope`: `mediaContent` (the page shown), `onBack()`,
`onToggleSelection(media)`, `onNavigateToEditScreen(media)`.

```kotlin
PreviewScreen(zoomEnabled = true) {
    Row(Modifier.fillMaxWidth().padding(8.dp)) {
        IconButton(onClick = { onBack() }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") }
        Spacer(Modifier.weight(1f))
        IconButton(onClick = { onNavigateToEditScreen(mediaContent) }) { Icon(Icons.Default.Edit, "Edit") }
        Checkbox(checked = mediaContent.selected, onCheckedChange = { onToggleSelection(mediaContent) })
    }
}
```

- Swipe between media, pinch or double tap to zoom, and drag to pan.
- Panning stops at the picture's edges. Paging pauses while a page is zoomed in.
- `zoomEnabled = false` turns zoom off.

> **Declare `PreviewScreen`** if a cell calls `onNavigateToPreviewScreen()`: opening an undeclared
> screen crashes. The same goes for `EditScreen`.

### Edit screen

`EditScreen(topBar, bottomBar)` — `EditScreenScope`. Open it with `onNavigateToEditScreen(media)` from the
preview bar or the preview screen.

```kotlin
EditScreen(
    topBar = {
        Row {
            TextButton(onClick = { onCancel() }) { Text("Cancel") }
            Spacer(Modifier.weight(1f))
            TextButton(onClick = { reset() }) { Text("Reset") }
            TextButton(onClick = { onDone() }) { Text("Done") }
        }
    },
    bottomBar = {
        Row {
            aspectRatios.forEach { ratio ->
                FilterChip(
                    selected = edit.aspectRatio == ratio,
                    onClick = { setAspectRatio(ratio) },
                    label = { Text(ratio.toString()) },
                )
            }
            TextButton(onClick = { rotate() }) { Text("Rotate") }
            TextButton(onClick = { flipHorizontal() }) { Text("Flip") }
        }
    }
)
```

**Using the editor**
- **Pinch** to zoom the image and **drag** to move it under the crop frame. The image always covers the frame.
- **Drag a corner or an edge** to resize the frame. With a locked ratio, only the corners resize. When you
  let go, the frame and the image grow back to fill the screen, and the crop stays the same.

**Ratios**
- `aspectRatios` sets the ratios offered. The default, `AspectRatio.Defaults`, is Free, 1:1, 4:3, 3:4 and 16:9.
  Any `AspectRatio(width, height)` works.
- `initialAspectRatio` is the ratio the crop starts locked to, centered. Media edited before keep their crop.
- To **require** a ratio, e.g. a square profile photo, start with it and leave `Free` out:

  ```kotlin
  EditScreen(aspectRatios = listOf(AspectRatio.Square), initialAspectRatio = AspectRatio.Square, ...)
  ```

**What happens to the edit**
- The original is never changed. The edit is kept with the selection (it survives process death) and
  shown in thumbnails and the preview.
- Finishing an edit selects the media.
- [`export`](#exporting-files) writes edited images to files.
- `mediaContent.edit` is the media's `MediaEdit` (rotation, flip, crop, ratio), or `null`.
  `state.edits` has all of them by uri.

### Getting the result

```kotlin
val state = rememberImagePickerNavHostState(max = 10)

state.selectedMediaContents   // List<MediaContent>, in selection order
state.selectedUris            // List<Uri>, in selection order
state.edits                   // Map<Uri, MediaEdit>
```

The selection and the edits survive configuration changes and process death.

**Open the picker with an earlier selection:**

```kotlin
val state = rememberImagePickerNavHostState(max = 10, initialSelection = previousUris)
```

Media that no longer exist are dropped, and only the first `max` are kept.

**React when the user goes over `max`:**

```kotlin
ImagePickerNavHost(
    state = state,
    onMaxSelectionExceeded = { Toast.makeText(context, "Up to ${state.max} items", Toast.LENGTH_SHORT).show() },
) { ... }
```

During a drag selection it is called once per gesture.

### Exporting files

`state.export(context, options)` returns the selection ready to use, as `List<PickedMedia>`.
- Edited images, and images the options ask to process, are written to new files in the app's cache,
  with shareable `FileProvider` uris.
- Other media, including videos and unedited GIFs, keep their original uri.

```kotlin
val scope = rememberCoroutineScope()

Button(onClick = {
    scope.launch {
        val picked = state.export(
            context,
            ExportOptions(
                maxSize = 2048,                            // scale down larger images
                format = ExportFormat.Jpeg(quality = 85),  // or ExportFormat.Webp(), ExportFormat.Png
                keepExif = false,                          // default: no location in written files
                processAll = false,                        // true: write every image, e.g. to convert all
            )
        )
        picked.forEach { upload(it.uri, it.mimeType) }
        clearExportedMedia(context)                        // when you are done with the files
    }
}) { Text("Done") }
```

| `PickedMedia` | |
|---|---|
| `originalUri` | The MediaStore uri |
| `uri` | Where to read it: the original, or the written file (`isWritten`) |
| `mimeType`, `mediaType`, `width`, `height` | Of `uri`. Sizes are upright; `null` when unknown (videos) |
| `edit` | The edit applied, or `null` |

Large photos are decoded region by region at the size needed, so they don't run out of memory.

### Using your own image loader

The library has no image-loading dependency: the grid draws MediaStore thumbnails, and the preview
decodes the image at screen size. To use Coil, Glide or anything else:

```kotlin
ImagePickerScreen(
    thumbnailContent = { media ->
        AsyncImage(model = media.uri, contentDescription = null, contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize())
    },
    cellContent = { ... }
)

PreviewScreen(
    imageContent = { media ->
        AsyncImage(model = media.uri, contentDescription = null, modifier = Modifier.fillMaxSize())
    }
) { ... }
```

`MediaThumbnail(mediaContent)` and `MediaThumbnail(uri)` draw the picker's own thumbnails anywhere, such
as in your preview bar or for an album's `coverUri`. With `mediaContent`, edits are shown.

---

## API reference

### `rememberImagePickerNavHostState`

| Parameter | Default | Description |
|---|---|---|
| `max` | `30` | Most items that can be selected |
| `initialSelection` | empty | Uris to show as selected |
| `mediaFilter` | `MediaFilter.ImageOnly` | Which media to show |
| `albumOptions` | `AlbumOptions("total", AlbumSort.Recent)` | Name of the all-media album, and album order |

| Property / function | Description |
|---|---|
| `selectedMediaContents` | Selected media, in order |
| `selectedUris` | Their uris, in order |
| `edits` | Edits by uri |
| `suspend export(context, options)` | Writes the selection to files when needed. See [Exporting files](#exporting-files) |

### `ImagePickerNavHost`

| Parameter | Description |
|---|---|
| `state` | The `ImagePickerNavHostState` |
| `onMaxSelectionExceeded` | Called when the user tries to select more than `max` |

### `ImagePickerScreen`

| Parameter | Default | Description |
|---|---|---|
| `albumTopBar` | empty | [Album selector](#album-selector) |
| `previewTopBar` | empty | [Preview bar](#preview-bar) |
| `limitedAccessContent` | empty | [Partial access](#partial-access-android-14) banner |
| `cameraContent` | `null` | [Camera cell](#camera-cell). `null`: no camera cell |
| `captureOptions` | `CaptureOptions()` | Select the photo after it is taken, and where it is saved |
| `onCaptureError` | no-op | Called when no photo could be taken or saved |
| `thumbnailContent` | `null` | [Your own thumbnails](#using-your-own-image-loader) |
| `gridConfig` | `GridConfig()` | [Columns, spacing, date unit, sticky headers](#grid-layout-and-date-headers) |
| `dateHeaderContent` | `null` | Date headers. `null`: none |
| `cellContent` | empty | [On top of each thumbnail](#grid-cells) |

### `PreviewScreen`

| Parameter | Default | Description |
|---|---|---|
| `imageContent` | `null` | [Your own image](#using-your-own-image-loader) |
| `zoomEnabled` | `true` | Pinch, pan and double tap |
| `content` | empty | [Controls over the preview](#preview-screen) |

### `EditScreen`

| Parameter | Default | Description |
|---|---|---|
| `aspectRatios` | `AspectRatio.Defaults` | Ratios your bars offer |
| `initialAspectRatio` | `AspectRatio.Free` | Ratio the crop starts locked to |
| `topBar` / `bottomBar` | empty | [The editor's buttons](#edit-screen) |

| `EditScreenScope` | Description |
|---|---|
| `mediaContent`, `edit`, `aspectRatios` | The media, the edit so far, and the ratios given |
| `rotate(clockwise = false)` | Quarter turn |
| `flipHorizontal()` | Mirror left to right |
| `setAspectRatio(ratio)` | Lock the crop to a ratio; `AspectRatio.Free` unlocks it |
| `reset()` | Back to the start: the whole image, or the `initialAspectRatio` crop |
| `onDone()` / `onCancel()` | Save and go back / go back |

### `MediaContent`

| Property | Description |
|---|---|
| `uri`, `mimeType`, `title` | The media |
| `mediaType` | `MediaType.Image` or `MediaType.Video` |
| `durationMillis` | Video length, or `null` |
| `dateTakenMillis` | When it was taken (or last modified) |
| `album`, `albumId` | Its album |
| `selected`, `selectedOrder` | Whether it is selected, and its 0-based place in the selection |
| `edit` | The user's edit, or `null` |

---

## Migrating from 1.x

2.0.0 has breaking changes:

- **compileSdk 35** (Compose foundation 1.8) is required.
- **Coil is no longer included.** Add it to your app if you used it through ImagePicker, or use
  `MediaThumbnail` instead.
- `MediaContent` and `Album` have new fields (`mediaType`, `durationMillis`, `dateTakenMillis`, `edit`,
  `coverUri`), which breaks binary compatibility. Code that only reads them is unaffected.
- The grid is ordered by **date taken** (falling back to date modified) instead of date modified.

---

## License

ImagePicker is available under the [MIT License](LICENSE).
