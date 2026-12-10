<h1 align = "center">ImagePicker</h1>

<p align = "center">
<img src = "https://github.com/user-attachments/assets/3dc78705-e90d-42e4-859c-79e9b28ff8b9" width="200"/>
<img src = "https://github.com/user-attachments/assets/2d6daad9-a499-443a-b7c7-282ad2c69177" width="200"/>
<img src = "https://github.com/user-attachments/assets/9531c4a4-9603-47b7-a716-d74aecf75c8f" width="200"/>
<img src = "https://github.com/user-attachments/assets/64724a9e-669a-4e8a-9bc7-773c440bc755" width="200"/>
</p>

<div align = "center">

[![API](https://img.shields.io/badge/API-21%2B-brightgreen.svg?style=flat)](https://android-arsenal.com/api?level=21)
[![](https://jitpack.io/v/minsuk-jang/ImagePicker.svg)](https://jitpack.io/#minsuk-jang/ImagePicker)
[![License: MIT](https://img.shields.io/badge/License-MIT-yellow.svg)](https://opensource.org/licenses/MIT)

### A fully customizable, DSL-based image picker for Jetpack Compose

ImagePicker is a Jetpack Compose library for displaying and selecting media from the device gallery.  
It uses a declarative DSL structure to define screens within a navigation graph, similar to `NavHost` in Jetpack Navigation.

</div>

---

## Features

- **DSL-based Navigation Graph** — Declare screens inside `ImagePickerNavHost` like `NavHost`
- **Fully customizable UI** — Control album selector, preview bar, image cells, and preview screen independently
- **Multi-selection with drag gesture** — Long-press and drag to batch-select images
- **Visual selection order** — Display selection index (1st, 2nd, ...) on each cell
- **Full preview screen** — Swipeable full-screen preview for selected images
- **Pagination** — Smooth loading of large galleries via Paging 3
- **Album filtering** — Dynamic album-based grouping and switching
- **Restorable selection** — Open the picker with an earlier selection; it survives rotation and process death
- **Reorderable selection** — Change the selection order from your preview bar
- **Selection limit feedback** — Get a callback when the user tries to select more than `max`
- **Camera cell** — Take a photo from the grid; it is saved to the gallery and selected
- **Android 14 partial access** — A slot shown while the user granted access to some photos only
- **Images and videos** — Choose what to show with `MediaFilter`; videos carry their duration
- **No image-loading dependency** — Thumbnails and previews use platform APIs; plug in Coil or Glide if you prefer
- **Grid layout and date headers** — Set columns and spacing; group media under (sticky) date headers
- **Pinch to zoom** — Zoom, pan and double tap in the preview
- **Album options** — Name the all-media album, sort albums, and show their cover
- **Built-in editor** — Crop (free or locked ratio), rotate and flip, without touching the original
- **Export** — Get edited images as files, with optional resizing, format conversion and EXIF stripping

---

## Installation

**Step 1.** Add JitPack to your root `settings.gradle`:
```gradle
dependencyResolutionManagement {
    repositories {
        maven { url 'https://jitpack.io' }
    }
}
```

**Step 2.** Add the dependency:
```gradle
dependencies {
    implementation 'com.github.minsuk-jang:ImagePicker:1.0.23'
}
```

---

## Permissions

Add the appropriate permissions to your `AndroidManifest.xml` based on the target API level:

```xml
<!-- API 32 and below -->
<uses-permission android:name="android.permission.READ_EXTERNAL_STORAGE" />

<!-- API 33 and above -->
<uses-permission android:name="android.permission.READ_MEDIA_IMAGES" />
```

> You should request these permissions at runtime before launching `ImagePickerNavHost`.

To show videos (see [`MediaFilter`](#mediafilter)), also declare and request `READ_MEDIA_VIDEO` on API 33+:

```xml
<uses-permission android:name="android.permission.READ_MEDIA_VIDEO" />
```

### Android 14+: partial access (optional)

On Android 14, users can grant access to **selected photos only**. To support it, declare:

```xml
<uses-permission android:name="android.permission.READ_MEDIA_VISUAL_USER_SELECTED" />
```

and request it together with `READ_MEDIA_IMAGES`. Open the picker when either is granted:
with partial access the picker shows only the photos the user chose, and displays your
[`limitedAccessContent`](#limitedaccesscontent--imagepickerlimitedaccessscope) slot so they can choose more.

---

## Concept

ImagePicker is built around three principles:

### 1. Declarative Navigation DSL
Screens are declared inside `ImagePickerNavHost { }`, just like Jetpack Navigation's `NavHost`:

```kotlin
ImagePickerNavHost(state = state) {
    ImagePickerScreen(...)
    PreviewScreen { ... }
}
```

### 2. Scoped Slot APIs
Each UI slot receives a dedicated scope that exposes only the data and actions relevant to that screen:

| Slot            | Scope                       | Responsibility                              |
|-----------------|-----------------------------|---------------------------------------------|
| `albumTopBar`   | `ImagePickerAlbumScope`     | Album list and selection                    |
| `previewTopBar` | `ImagePickerPreviewScope`   | Selected media preview, deselection, reordering |
| `limitedAccessContent` | `ImagePickerLimitedAccessScope` | Shown only with partial access (Android 14+) |
| `cameraContent` | `ImagePickerCameraScope` | Optional first grid cell that takes a photo |
| `cellContent`   | `ImagePickerCellScope`      | Image cell UI and navigation to preview     |
| `PreviewScreen` | `PreviewScreenScope`        | Full-screen preview actions                 |

### 3. Shared Picker State
`ImagePickerNavHostState` bridges the picker and your app, exposing the final selection result:

```kotlin
val state = rememberImagePickerNavHostState(max = 10)

// Read selected results anywhere in your composable
val selected = state.selectedMediaContents
```

---

## Quick Start

A complete example from setup to reading results:

```kotlin
// 1. Create state
val state = rememberImagePickerNavHostState(max = 10)

// 2. Declare the picker
ImagePickerNavHost(state = state) {
    ImagePickerScreen(
        albumTopBar = {
            // Show album selector using 'albums', 'selectedAlbum', 'onClick'
        },
        previewTopBar = {
            // Show selected thumbnails using 'selectedMediaContents', 'onDeselect'
        },
        cellContent = {
            // Render each cell using 'mediaContent', 'onNavigateToPreviewScreen'
        }
    )

    PreviewScreen {
        // Full-screen preview using 'mediaContent', 'onBack', 'onToggleSelection'
    }
}

// 3. Read selected results
val selected = state.selectedMediaContents
```

<p>
<img src = "https://github.com/user-attachments/assets/2d6daad9-a499-443a-b7c7-282ad2c69177" width="250"/>
<img src = "https://github.com/user-attachments/assets/dcf74aef-64ac-4552-a005-5f63721c65e7" width="250"/>
<img src = "https://github.com/user-attachments/assets/34a1a634-32b8-42e1-b519-134118118f6f" width="250"/>
</p>

---

## Slot APIs

### `albumTopBar` — `ImagePickerAlbumScope`

Renders the album selector UI. The scope provides:

| Property / Function       | Description                      |
|---------------------------|----------------------------------|
| `albums: List<Album>`     | All albums available on device   |
| `selectedAlbum: Album?`   | Currently selected album         |
| `onClick(album: Album)`   | Switch to the given album        |

```kotlin
albumTopBar = {
    var expanded by remember { mutableStateOf(false) }

    Box {
        Text(
            text = selectedAlbum?.name ?: "All",
            modifier = Modifier.clickable { expanded = true }
        )

        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false }
        ) {
            albums.forEach { album ->
                DropdownMenuItem(
                    text = { Text("${album.name} (${album.count})") },
                    onClick = {
                        expanded = false
                        onClick(album)
                    }
                )
            }
        }
    }
}
```

---

### `previewTopBar` — `ImagePickerPreviewScope`

Renders selected media in a preview bar. The scope provides:

| Property / Function                          | Description                      |
|----------------------------------------------|----------------------------------|
| `selectedMediaContents: List<MediaContent>`  | Currently selected media         |
| `onDeselect(mediaContent: MediaContent)`     | Deselect the given item          |
| `onMove(from: Int, to: Int)`                 | Move a selected item to another position in the selection order (indexes into `selectedMediaContents`) |

```kotlin
previewTopBar = {
    Row {
        selectedMediaContents.forEach { media ->
            AsyncImage(
                model = media.uri,
                contentDescription = null,
                modifier = Modifier.clickable { onDeselect(media) }
            )
        }
    }
}
```

---

### `limitedAccessContent` — `ImagePickerLimitedAccessScope`

Shown between the preview bar and the grid **only** while the user has granted access to some photos
only (Android 14+, see [Permissions](#android-14-partial-access-optional)). Nothing is shown otherwise.

| Function               | Description                                                                 |
|------------------------|-----------------------------------------------------------------------------|
| `onRequestMoreMedia()` | Shows the system dialog to choose more photos or allow all. The grid, albums and selection update afterwards. |

```kotlin
limitedAccessContent = {
    Row(Modifier.fillMaxWidth().padding(12.dp)) {
        Text("Only some of your photos are shown.", Modifier.weight(1f))
        Text("Manage", Modifier.clickable { onRequestMoreMedia() })
    }
}
```

---

### `cameraContent` — `ImagePickerCameraScope`

Optional. When set, it is shown as the **first cell of the grid**. Call `onCapture()` to open the
device's camera app. The photo is saved to the gallery, appears at the top of the grid and,
by default, is selected.

| Function      | Description                     |
|---------------|---------------------------------|
| `onCapture()` | Opens the camera app            |

Related parameters of `ImagePickerScreen`:

| Parameter        | Description                                                                 |
|------------------|-----------------------------------------------------------------------------|
| `captureOptions` | `CaptureOptions(autoSelect = true, relativePath = "DCIM/Camera")`: whether to select the photo, and the folder it is saved in |
| `onCaptureError` | Called when no photo could be taken or saved (no camera app, permission denied, ...) |

```kotlin
ImagePickerScreen(
    cameraContent = {
        Box(
            modifier = Modifier.fillMaxSize().clickable { onCapture() },
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Default.Add, contentDescription = "Take photo")
        }
    },
    captureOptions = CaptureOptions(relativePath = "Pictures/MyApp"),
    onCaptureError = { /* show a message */ },
    cellContent = { ... }
)
```

**Permissions**
- None on Android 10+.
- If your app declares `android.permission.CAMERA` (e.g. for its own camera screen), Android refuses
  the camera app until it is granted; the picker requests it when the user taps the camera cell.
- Android 9 and below: declare `WRITE_EXTERNAL_STORAGE` (`android:maxSdkVersion="28"`) to save to the
  gallery; the picker requests it when needed.

If the selection is already full, the photo is saved but not selected, and `onMaxSelectionExceeded` is called.

---

### `cellContent` — `ImagePickerCellScope`

Renders each image cell in the grid. The scope provides:

| Property / Function                                        | Description                                    |
|------------------------------------------------------------|------------------------------------------------|
| `mediaContent: MediaContent`                               | The media item for this cell                   |
| `onSelect()`                                               | Toggle the selection state of this cell        |
| `onNavigateToPreviewScreen(mediaContent: MediaContent)`    | Navigate to the full preview screen            |

> **Note:** Selection toggling is no longer handled internally. You must call `onSelect()` yourself (e.g. inside a `clickable` modifier) to toggle the selection state.

```kotlin
cellContent = {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .clickable { onSelect() }
    ) {
        // The thumbnail is drawn under this slot: draw only what goes on top of it.
        if (mediaContent.selected) {
            Text(
                text = "${mediaContent.selectedOrder + 1}",
                modifier = Modifier.align(Alignment.TopEnd)
            )
        }
    }
}
```

### Grid options of `ImagePickerScreen`

| Parameter           | Description |
|---------------------|-------------|
| `gridConfig`        | `GridConfig(columns = 3, spacing = 3.dp, dateUnit = DateUnit.Day, stickyDateHeader = true)` |
| `dateHeaderContent` | `@Composable (MediaDate) -> Unit`. Draws a header above the media of each date. `null` (default) shows none. |
| `thumbnailContent`  | `@Composable (MediaContent) -> Unit`. Draws each cell's media under `cellContent`. `null` (default) draws MediaStore thumbnails. |

Media are sorted by when they were taken (`DATE_TAKEN`), or when the file was last modified if that is
unknown, and the headers group by the same date in the device's time zone. `MediaDate` has `year`,
`month` (1–12) and `day`; with `DateUnit.Month` the day is always 1.

```kotlin
ImagePickerScreen(
    gridConfig = GridConfig(columns = 4, spacing = 2.dp, dateUnit = DateUnit.Day),
    dateHeaderContent = { date ->
        Text(
            text = "${date.year}.${date.month}.${date.day}",
            modifier = Modifier.fillMaxWidth().background(Color.White).padding(12.dp)
        )
    },
    cellContent = { ... }
)
```

### Using your own image loader

The library has no image-loading dependency: the grid draws MediaStore thumbnails (images and videos)
and the preview decodes the image at screen size. To use Coil, Glide or anything else instead:

```kotlin
ImagePickerScreen(
    thumbnailContent = { media ->
        AsyncImage(model = media.uri, contentDescription = null, contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize())
    },
    cellContent = { ... }
)
PreviewScreen(
    imageContent = { media -> AsyncImage(model = media.uri, contentDescription = null,
        modifier = Modifier.fillMaxSize()) }
) { ... }
```

`MediaThumbnail(mediaContent)` and `MediaThumbnail(uri)` draw the same thumbnails anywhere else,
such as in your preview bar or for an album's `coverUri`.

---

### `PreviewScreen` — `PreviewScreenScope`

Renders the full-screen swipeable preview. The scope provides:

| Property / Function                              | Description                                  |
|--------------------------------------------------|----------------------------------------------|
| `mediaContent: MediaContent`                     | The currently visible media item             |
| `onBack()`                                       | Navigate back to the picker screen           |
| `onToggleSelection(mediaContent: MediaContent)`  | Select or deselect the current item          |

| Parameter      | Description |
|----------------|-------------|
| `imageContent` | Draws each page's media. `null` (default) decodes it with platform APIs. |
| `zoomEnabled`  | Pinch to zoom, drag to pan and double tap to zoom (default `true`). Panning stops at the picture's edges. Paging pauses while a page is zoomed in. |

> **Note:** `PreviewScreen` must be explicitly declared inside `ImagePickerNavHost`.  
> Omitting it while calling `onNavigateToPreviewScreen()` from a cell will cause a runtime crash.

---

### `EditScreen` — `EditScreenScope`

Crops, rotates and flips an image. Open it with `onNavigateToEditScreen(mediaContent)` from
`previewTopBar` (`ImagePickerPreviewScope`) or `PreviewScreen` (`PreviewScreenScope`). Declare it in
the graph like `PreviewScreen`.

The editor shows the image under a crop frame:

- **Pinch** to zoom the image and **drag** to move it: the frame stays, so what it covers changes.
  The image always covers the frame.
- **Drag a corner or an edge** to resize the frame (only corners with a locked ratio). When you let go,
  the frame and the image grow back together to fill the screen, keeping the crop. The original is never changed: the edit is stored
with the selection (and survives process death), shown in thumbnails and the preview, and written to a
file by [`export`](#export). Finishing an edit selects the media.

| Parameter      | Description |
|----------------|-------------|
| `aspectRatios` | Ratios your bars offer (default `AspectRatio.Defaults`: Free, 1:1, 4:3, 3:4, 16:9). Any `AspectRatio(width, height)` works. |
| `initialAspectRatio` | The ratio the crop starts locked to, centered (default `AspectRatio.Free`). Media edited before keep their crop; `reset()` goes back to it. |
| `topBar`       | Drawn above the image |
| `bottomBar`    | Drawn below the image |

| Property / Function            | Description |
|--------------------------------|-------------|
| `mediaContent`, `edit`         | The media and the edit so far |
| `aspectRatios`                 | As given to `EditScreen` |
| `rotate(clockwise = false)`    | Quarter turn |
| `flipHorizontal()`             | Mirror left to right |
| `setAspectRatio(ratio)`        | Lock the crop to a ratio (`AspectRatio.Free` unlocks it) |
| `reset()`                      | Back to the start: the whole image, or the `initialAspectRatio` crop |
| `onDone()` / `onCancel()`      | Save and go back / go back |

```kotlin
EditScreen(
    topBar = {
        Row {
            TextButton(onClick = { onCancel() }) { Text("Cancel") }
            Spacer(Modifier.weight(1f))
            TextButton(onClick = { onDone() }) { Text("Done") }
        }
    },
    bottomBar = {
        Row {
            aspectRatios.forEach { ratio ->
                TextButton(onClick = { setAspectRatio(ratio) }) { Text(ratio.toString()) }
            }
            TextButton(onClick = { rotate() }) { Text("Rotate") }
            TextButton(onClick = { flipHorizontal() }) { Text("Flip") }
        }
    }
)
```

To require a ratio, e.g. a square profile photo, start with it and leave `Free` out of your bar:

```kotlin
EditScreen(
    aspectRatios = listOf(AspectRatio.Square),
    initialAspectRatio = AspectRatio.Square,
    ...
)
```

`MediaContent.edit` is the media's `MediaEdit` (rotation, flip, crop as fractions, aspect ratio), or
`null`; `state.edits` has them all by uri.

---

## ImagePickerNavHostState

`ImagePickerNavHostState` holds picker configuration and exposes the selection result to your app.

### Parameters

| Parameter | Description                                           |
|-----------|-------------------------------------------------------|
| `max`     | Maximum number of media items that can be selected    |
| `initialSelection` | Uris to show as already selected, e.g. an earlier result. Missing items are dropped; only the first `max` are kept. |
| `mediaFilter` | Which media to show. See [`MediaFilter`](#mediafilter). Default: images without GIFs. |
| `albumOptions` | `AlbumOptions(allAlbumName = "total", sort = AlbumSort.Recent)`. Name of the all-media album, and album order: `Recent`, `Name` or `Count`. |

### Properties

| Property                 | Type                  | Description                                |
|--------------------------|-----------------------|--------------------------------------------|
| `selectedMediaContents`  | `List<MediaContent>`  | Currently selected media items             |
| `selectedUris`           | `List<Uri>`           | Uris of the selected items, in order. Pass them back as `initialSelection` |

The selection and the edits are saved with `rememberSaveable`, so they survive configuration changes and process death.

### Export

`state.export(context, options)` gives the selection ready to use, as `List<PickedMedia>`. Edited images,
and images the options ask to process, are written to new files in the app's cache (shareable
`FileProvider` uris); others, videos and unedited GIFs keep their original uri.

```kotlin
val scope = rememberCoroutineScope()

Button(onClick = {
    scope.launch {
        val picked = state.export(
            context,
            ExportOptions(
                maxSize = 2048,                       // scale down larger images
                format = ExportFormat.Jpeg(quality = 85),
                keepExif = false,                     // default: no location in written files
                processAll = false,                   // true: write every image, e.g. to convert all
            )
        )
        picked.forEach { upload(it.uri, it.mimeType) }
        clearExportedMedia(context)                   // when done with the files
    }
}) { Text("Done") }
```

| `PickedMedia` | Description |
|---------------|-------------|
| `originalUri` | The MediaStore uri |
| `uri`         | Where to read it: the original, or the written file (`isWritten`) |
| `mimeType`, `mediaType`, `width`, `height` | Of `uri`; sizes are upright, `null` when unknown (videos) |
| `edit`        | The edit applied, or `null` |

Written images are decoded region by region at the size needed, so large photos don't run out of memory.

```kotlin
val state = rememberImagePickerNavHostState(max = 10)

// Pass state to the picker
ImagePickerNavHost(state = state) { ... }

// Read results
val selected = state.selectedMediaContents
```

```kotlin
// Re-open the picker with the previous result
val state = rememberImagePickerNavHostState(
    max = 10,
    initialSelection = previouslySelectedUris,
)
```

### MediaFilter

```kotlin
MediaFilter(
    mediaTypes = setOf(MediaType.Image, MediaType.Video),
    excludeMimeTypes = setOf("image/gif"),
    includeMimeTypes = emptySet(),        // if not empty, only these MIME types
    maxVideoDurationMillis = 60_000L,     // only videos up to a minute
)
// Presets: MediaFilter.ImageOnly (default), MediaFilter.VideoOnly, MediaFilter.All
```

Video items have `mediaType == MediaType.Video` and `durationMillis`. Albums have `coverUri`, the newest
media in them; the album with `id == null` holds all media.

---

## ImagePickerNavHost

| Parameter                | Description                                                                 |
|--------------------------|-----------------------------------------------------------------------------|
| `state`                  | The `ImagePickerNavHostState`                                               |
| `onMaxSelectionExceeded` | Called when the user tries to select more than `max` items. Once per gesture during a drag selection. |

```kotlin
ImagePickerNavHost(
    state = state,
    onMaxSelectionExceeded = {
        Toast.makeText(context, "You can select up to ${state.max} items", Toast.LENGTH_SHORT).show()
    }
) { ... }
```
