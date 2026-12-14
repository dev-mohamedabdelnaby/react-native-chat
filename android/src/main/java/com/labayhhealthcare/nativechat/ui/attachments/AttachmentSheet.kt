package com.labayhhealthcare.nativechat.ui.attachments

import androidx.compose.material3.TextButton
import android.net.Uri
import android.provider.OpenableColumns
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionOnScreen
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.toSize
import coil3.compose.AsyncImage
import androidx.compose.animation.core.AnimationState
import androidx.compose.animation.core.animateDecay
import androidx.compose.animation.rememberSplineBasedDecay
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitVerticalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.gestures.verticalDrag
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.composed
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.findRootCoordinates
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import com.labayhhealthcare.nativechat.model.FileAttachment
import com.labayhhealthcare.nativechat.model.PendingAttachment
import com.labayhhealthcare.nativechat.model.VideoAttachment
import com.labayhhealthcare.nativechat.settings.GalleryFilter
import com.labayhhealthcare.nativechat.settings.GlassPart
import com.labayhhealthcare.nativechat.ui.chat.Frosted
import com.labayhhealthcare.nativechat.settings.GallerySelection
import com.labayhhealthcare.nativechat.ui.AppSheet

private val Tabs = listOf("Photos", "Files")

/** iOS's cap on one send. */
private const val MAX_SELECTION = 10

/**
 * Photos and Files, as two tabs of one sheet laid out like Android's own photo picker: pill tabs,
 * a three-column grid, and a floating bar for the selection. The gallery starts with the live camera,
 * then the device's photos (and videos, per [filter]). In [GallerySelection.Multiple] a tap
 * toggles a tile into a numbered selection and a long-press previews it; in Single both preview.
 *
 * If the person has not granted access — or has and has nothing — the four bundled samples stand
 * in, so the sheet is never a dead end. Nothing is sent from here: what is picked waits in the
 * chat input, and goes out with the text typed there.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AttachmentSheet(
    filter: GalleryFilter,
    selectionMode: GallerySelection,
    onDismiss: () -> Unit,
    /** What was picked, in order: it waits in the chat input and goes out with the text typed there. */
    onAttach: (List<PendingAttachment>) -> Unit,
) {
    var tab by remember { mutableIntStateOf(0) }
    // In selection order: the number on each tile.
    val selection = remember { mutableStateListOf<GridItem>() }
    var previewing by remember { mutableStateOf<GridItem?>(null) }
    val haptics = LocalHapticFeedback.current
    val multiple = selectionMode == GallerySelection.Multiple
    val photos = rememberDevicePhotos(filter)
    val items = attachmentGridItems(photos)
    // Where each tile is on screen, for the preview's flight out of it and back.
    val frames = remember { mutableStateMapOf<String, Rect>() }

    val toggle = { item: GridItem ->
        if (!selection.remove(item) && selection.size < MAX_SELECTION) selection += item
        haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
    }
    val attach = { picked: List<GridItem> ->
        onAttach(picked.mapNotNull { it.pending() })
        onDismiss()
    }

    val sheet = rememberModalBottomSheetState()
    val density = LocalDensity.current
    // How much of the sheet is below the screen's edge: all of it is laid out at full height, so at
    // the half detent the bottom half is off screen. The selection bar rides the visible edge and
    // the grid pads its end by as much, so both work without opening the sheet all the way.
    var hidden by remember { mutableFloatStateOf(0f) }
    // The sheet already keeps its content above the navigation bar; the visible edge is there.
    val navigationBar = WindowInsets.navigationBars.getBottom(density)

    Frosted(GlassPart.Sheet) {
    AppSheet(onDismissRequest = onDismiss, sheetState = sheet) {
        Column(
            Modifier
                .fillMaxSize()
                .onGloballyPositioned {
                    val screen = it.findRootCoordinates().size.height
                    hidden = (it.positionInRoot().y + it.size.height - (screen - navigationBar)).coerceAtLeast(0f)
                }
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            SheetHeader(tab, { tab = it }, onDismiss)
            if (tab == 0) {
                Box(Modifier.weight(1f).fillMaxWidth()) {
                    GalleryTab(
                        photos = photos,
                        items = items,
                        multiple = multiple,
                        selection = selection,
                        bottomPadding = with(density) { hidden.toDp() } + if (selection.isEmpty()) 0.dp else 76.dp,
                        onCameraPhoto = { onAttach(listOf(PendingAttachment.Photo(it))); onDismiss() },
                        onTap = { item -> if (multiple) toggle(item) else previewing = item },
                        onLongPress = { item ->
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            previewing = item
                        },
                        onToggle = toggle,
                        onPlaced = { key, rect -> frames[key] = rect },
                    )
                    SelectionBar(
                        count = selection.size,
                        modifier = Modifier.align(Alignment.BottomCenter).graphicsLayer { translationY = -hidden },
                        onClear = { selection.clear() },
                        onPreview = { previewing = selection.firstOrNull() },
                        onAttach = { attach(selection.toList()) },
                    )
                }
            } else {
                FilesTab(Modifier.weight(1f), bottomPadding = with(density) { hidden.toDp() }) { files ->
                    onAttach(files.map { PendingAttachment.Document(it) })
                    onDismiss()
                }
            }
        }
    }
    }

    previewing?.let { item ->
        MediaPreview(
            items = items.filter { it != GridItem.GrantMore },
            initial = item,
            multiple = multiple,
            selection = selection,
            sourceFrame = { frames[it.key] },
            onToggle = toggle,
            onAttach = attach,
            onClose = { previewing = null },
        )
    }
}

/** Close, and the photo picker's pill tabs centred: the chosen one filled, the other quiet. */
@Composable
private fun SheetHeader(tab: Int, onTab: (Int) -> Unit, onDismiss: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Box(Modifier.fillMaxWidth()) {
        Icon(
            Icons.Rounded.Close,
            "Close",
            Modifier
                .align(Alignment.CenterStart)
                .size(40.dp)
                .clip(CircleShape)
                .clickable(onClick = onDismiss)
                .padding(8.dp),
        )
        Row(Modifier.align(Alignment.Center), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Tabs.forEachIndexed { index, title ->
                val selected = index == tab
                Text(
                    title,
                    Modifier
                        .clip(CircleShape)
                        .background(if (selected) colors.primaryContainer else colors.surfaceContainerHighest)
                        .selectable(selected, role = Role.Tab) { onTab(index) }
                        .padding(horizontal = 26.dp, vertical = 10.dp),
                    color = if (selected) colors.onPrimaryContainer else colors.onSurface,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
    }
}

@Composable
private fun GalleryTab(
    photos: DevicePhotosState,
    items: List<GridItem>,
    multiple: Boolean,
    selection: List<GridItem>,
    bottomPadding: androidx.compose.ui.unit.Dp,
    onCameraPhoto: (Uri) -> Unit,
    onTap: (GridItem) -> Unit,
    onLongPress: (GridItem) -> Unit,
    onToggle: (GridItem) -> Unit,
    onPlaced: (String, Rect) -> Unit,
) {
    val denied = photos is DevicePhotosState.Denied

    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        // At the top, where a half-open sheet still shows it: the way back once access was refused.
        if (denied) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f), RoundedCornerShape(14.dp))
                    .padding(start = 14.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "Photo access is off. Turn it on in Settings to send photos from here.",
                    Modifier.weight(1f),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                TextButton(onClick = { (photos as DevicePhotosState.Denied).openSettings() }) {
                    Text("Open Settings", fontWeight = FontWeight.SemiBold)
                }
            }
        }
        val grid = rememberLazyGridState()
        LazyVerticalGrid(
            columns = GridCells.Fixed(3),
            modifier = Modifier.weight(1f).fillMaxWidth().scrollsBeforeTheSheet(grid),
            state = grid,
            userScrollEnabled = false,
            contentPadding = PaddingValues(bottom = bottomPadding),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            item(key = "camera") { CameraTile(onCameraPhoto) }
            items(items, key = { it.key }) { item ->
                if (item == GridItem.GrantMore) {
                    GrantMoreTile { (photos as? DevicePhotosState.Granted)?.requestMore?.invoke() }
                } else {
                    MediaTile(
                        item = item,
                        number = selection.indexOf(item).takeIf { it >= 0 }?.plus(1),
                        showsSelection = multiple,
                        onTap = { onTap(item) },
                        onLongPress = { onLongPress(item) },
                        onToggle = { onToggle(item) },
                        modifier = Modifier.onGloballyPositioned {
                            onPlaced(item.key, Rect(it.positionOnScreen(), it.size.toSize()))
                        },
                    )
                }
            }
        }
    }
}

/**
 * The photo picker's floating selection bar: clear, the count, Preview and Send. Sliding up once
 * something is selected; it keeps its last count while it slides away rather than reading 0.
 */
@Composable
private fun SelectionBar(
    count: Int,
    modifier: Modifier,
    onClear: () -> Unit,
    onPreview: () -> Unit,
    onAttach: () -> Unit,
) = AnimatedVisibility(
    count > 0,
    modifier,
    enter = slideInVertically { it } + fadeIn(),
    exit = slideOutVertically { it } + fadeOut(),
) {
    val shown = remember { mutableIntStateOf(count) }
    if (count > 0) shown.intValue = count
    val colors = MaterialTheme.colorScheme
    Row(
        Modifier
            .padding(horizontal = 8.dp, vertical = 10.dp)
            .fillMaxWidth()
            .shadow(6.dp, CircleShape)
            .background(colors.surfaceContainerHighest, CircleShape)
            .padding(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            Icons.Rounded.Close,
            "Clear selection",
            Modifier.size(44.dp).clip(CircleShape).clickable(onClick = onClear).padding(10.dp),
        )
        Text(
            "${shown.intValue}",
            Modifier.weight(1f).padding(start = 4.dp),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
        )
        Text(
            "Preview",
            Modifier.clip(CircleShape).clickable(onClick = onPreview).padding(horizontal = 16.dp, vertical = 12.dp),
            color = colors.primary,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
        )
        Text(
            "Attach",
            Modifier
                .clip(CircleShape)
                .background(SendGradient)
                .clickable(onClick = onAttach)
                .padding(horizontal = 26.dp, vertical = 12.dp),
            color = Color.White,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

/**
 * The grid scrolls under the finger at either detent. Left to the sheet, a drag up on the grid
 * first grows the sheet and only then scrolls; here the grid takes it, and the sheet is dragged
 * by its header. A drag that starts downward with the grid at its top is still the sheet's.
 */
private fun Modifier.scrollsBeforeTheSheet(state: LazyGridState): Modifier = composed {
    val scope = rememberCoroutineScope()
    val decay = rememberSplineBasedDecay<Float>()
    var fling by remember { mutableStateOf<Job?>(null) }
    pointerInput(state) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            fling?.cancel()
            val tracker = VelocityTracker().apply { addPosition(down.uptimeMillis, down.position) }
            var pulledDownAtTop = false
            val drag = awaitVerticalTouchSlopOrCancellation(down.id) { change, over ->
                if (over > 0 && !state.canScrollBackward) {
                    pulledDownAtTop = true
                } else if (!pulledDownAtTop) {
                    change.consume()
                    state.dispatchRawDelta(-over)
                }
            } ?: return@awaitEachGesture
            if (pulledDownAtTop) return@awaitEachGesture
            tracker.addPosition(drag.uptimeMillis, drag.position)
            verticalDrag(drag.id) { change ->
                tracker.addPosition(change.uptimeMillis, change.position)
                state.dispatchRawDelta(-change.positionChange().y)
                change.consume()
            }
            val velocity = -tracker.calculateVelocity().y
            fling = scope.launch {
                state.scroll {
                    var last = 0f
                    AnimationState(0f, velocity).animateDecay(decay) {
                        val delta = value - last
                        last = value
                        if (delta != 0f && scrollBy(delta) == 0f) cancelAnimation()
                    }
                }
            }
        }
    }
}

/** A picked document's name and size, which only the content resolver knows. */
internal fun fileAttachment(resolver: android.content.ContentResolver, uri: Uri): FileAttachment {
    var name = uri.lastPathSegment?.substringAfterLast('/') ?: "File"
    var size = 0L
    resolver.query(uri, null, null, null, null)?.use { cursor ->
        if (cursor.moveToFirst()) {
            cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                .takeIf { it >= 0 && !cursor.isNull(it) }
                ?.let { name = cursor.getString(it) }
            cursor.getColumnIndex(OpenableColumns.SIZE)
                .takeIf { it >= 0 && !cursor.isNull(it) }
                ?.let { size = cursor.getLong(it) }
        }
    }
    return FileAttachment(uri, name, size)
}

private fun GridItem.pending(): PendingAttachment? = when (this) {
    is GridItem.Sample -> PendingAttachment.Photo(res)
    is GridItem.Photo -> if (media.isVideo) {
        val aspect = if (media.width > 0 && media.height > 0) media.width.toFloat() / media.height else null
        PendingAttachment.Video(VideoAttachment(Uri.parse(media.uri), media.durationMs, aspect))
    } else {
        PendingAttachment.Photo(Uri.parse(media.uri))
    }
    GridItem.GrantMore -> null
}

internal val GridItem.key: String
    get() = when (this) {
        is GridItem.Photo -> media.uri
        is GridItem.Sample -> "sample-$res"
        GridItem.GrantMore -> "grant-more"
    }

/**
 * A photo, video or sample, as the photo picker draws them: a selected tile shrinks into rounded
 * corners with its number at the top start; a video carries its length and a play mark at the top
 * end.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MediaTile(
    item: GridItem,
    number: Int?,
    showsSelection: Boolean,
    onTap: () -> Unit,
    onLongPress: () -> Unit,
    onToggle: () -> Unit,
    modifier: Modifier,
) {
    val picked by animateFloatAsState(
        if (number == null) 0f else 1f,
        spring(dampingRatio = 1f, stiffness = Spring.StiffnessMediumLow),
        label = "tile selection",
    )
    val video = (item as? GridItem.Photo)?.media?.takeIf { it.isVideo }
    Box(
        modifier
            .aspectRatio(1f)
            .graphicsLayer {
                val scale = 1f - 0.12f * picked
                scaleX = scale
                scaleY = scale
                shape = RoundedCornerShape((16 * picked).dp)
                clip = true
            }
            .background(MaterialTheme.colorScheme.surfaceContainerHighest)
            .combinedClickable(
                onClickLabel = if (showsSelection) "Select" else "Preview",
                onLongClickLabel = "Preview",
                onLongClick = onLongPress,
                onClick = onTap,
            ),
    ) {
        when {
            video != null -> {
                val thumbnail by rememberVideoThumbnail(video.uri)
                thumbnail?.let {
                    Image(it.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                }
            }
            item is GridItem.Sample -> Image(painterResource(item.res), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            else -> AsyncImage(item.model, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        }
        if (video != null) {
            Row(
                Modifier.align(Alignment.TopEnd).padding(6.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    durationLabel(video.durationMs),
                    color = Color.White,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    style = MaterialTheme.typography.labelMedium.copy(shadow = Shadow(Color.Black.copy(alpha = 0.5f), blurRadius = 4f)),
                )
                Icon(Icons.Rounded.PlayCircle, "Video", Modifier.size(20.dp), tint = Color.White)
            }
        }
        if (showsSelection && number != null) {
            Box(
                Modifier
                    .align(Alignment.TopStart)
                    .clickable(onClickLabel = "Deselect", onClick = onToggle)
                    .padding(6.dp),
            ) { SelectionCircle(number) }
        }
    }
}

/** mm:ss, as the photo picker writes a video's length. */
internal fun durationLabel(ms: Long): String {
    val seconds = (ms / 1000).coerceAtLeast(0)
    return "%02d:%02d".format(seconds / 60, seconds % 60)
}

/** Android 14's "selected photos only": a way back to the picker without leaving the sheet. */
@Composable
private fun GrantMoreTile(onClick: () -> Unit) = Tile(onClick) {
    Column(
        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surfaceContainerHigh),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(Icons.Rounded.AddPhotoAlternate, null, Modifier.size(22.dp))
        Text("More", style = MaterialTheme.typography.labelSmall)
    }
}

@Composable
internal fun Tile(onClick: () -> Unit, content: @Composable () -> Unit) {
    Box(
        Modifier
            .aspectRatio(1f)
            .clickable(onClick = onClick),
    ) {
        content()
    }
}
