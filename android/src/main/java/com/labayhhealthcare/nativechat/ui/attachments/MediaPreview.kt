package com.labayhhealthcare.nativechat.ui.attachments

import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import coil3.request.ImageRequest
import kotlin.math.abs
import android.net.Uri
import android.media.MediaPlayer
import android.widget.VideoView
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.shape.RoundedCornerShape
import com.labayhhealthcare.nativechat.ui.appGlass
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.snapshotFlow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import coil3.compose.AsyncImagePainter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.ExperimentalMaterial3Api
import kotlinx.coroutines.delay
import androidx.compose.runtime.getValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.graphics.painter.ColorPainter
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionOnScreen
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.labayhhealthcare.nativechat.model.ChatColors
import androidx.compose.ui.unit.toSize
import androidx.compose.ui.viewinterop.AndroidView
import coil3.compose.AsyncImage
import coil3.compose.rememberAsyncImagePainter
import com.labayhhealthcare.nativechat.ui.AppIconButton
import com.labayhhealthcare.nativechat.ui.AppScreen
import com.labayhhealthcare.nativechat.ui.AppSlider
import com.labayhhealthcare.nativechat.ui.appIcon
import com.labayhhealthcare.nativechat.ui.media.FullScreenWindow
import com.labayhhealthcare.nativechat.ui.media.HeroCloseSpring
import com.labayhhealthcare.nativechat.ui.media.HeroOpenSpring
import com.labayhhealthcare.nativechat.ui.media.fittedRect
import com.labayhhealthcare.nativechat.ui.media.lerpRect
import com.labayhhealthcare.nativechat.ui.media.mediaGestures
import com.labayhhealthcare.nativechat.ui.media.placedAt
import com.labayhhealthcare.nativechat.ui.media.rememberZoomState
import kotlinx.coroutines.launch

/** The gradient of the chat's one coloured control, the send button. */
internal val SendGradient = Brush.horizontalGradient(listOf(Color(0.68f, 0.45f, 1f), Color(0.47f, 0.22f, 0.96f)))

/** What Coil draws a grid item from. Videos have no Coil model: they use their thumbnail. */
internal val GridItem.model: Any?
    get() = when (this) {
        is GridItem.Photo -> media.uri.takeIf { !media.isVideo }
        is GridItem.Sample -> res
        GridItem.GrantMore -> null
    }

private enum class Phase { Opening, Open, Closing }

/**
 * A gallery item full screen before sending, as iOS's `MediaPreview`: it flies out of its tile,
 * then pages through the gallery. With [multiple] the top corner holds the item's selection
 * circle; Send sends the selection, or the item on screen when nothing is selected.
 */
@Composable
internal fun MediaPreview(
    items: List<GridItem>,
    initial: GridItem,
    multiple: Boolean,
    selection: List<GridItem>,
    sourceFrame: (GridItem) -> Rect?,
    onToggle: (GridItem) -> Unit,
    onAttach: (List<GridItem>) -> Unit,
    onClose: () -> Unit,
) {
    val pager = rememberPagerState(initialPage = items.indexOf(initial).coerceAtLeast(0)) { items.size }
    val progress = remember { Animatable(0f) }
    var phase by remember { mutableStateOf(Phase.Opening) }
    val scope = rememberCoroutineScope()
    val visible = items.getOrNull(pager.currentPage) ?: initial
    val toAttach = selection.ifEmpty { listOf(visible) }
    // The flying copy, and whether its pixels are in: it flies only once they are, or it would
    // cross the screen empty and pop in. It stays composed (hidden) while the pages show, so the
    // page on screen is already loaded for the flight back.
    val heroItem = if (phase == Phase.Opening) initial else visible
    var heroReady by remember { mutableStateOf(false) }
    // Pages whose photo (or video's first frame) is on screen: until then the hero covers them.
    val pagesShown = remember { mutableStateMapOf<String, Boolean>() }
    var barHeight by remember { mutableIntStateOf(0) }
    // A vertical swipe drags the item along and fades the black; past 120 dp it closes.
    var drag by remember { mutableFloatStateOf(0f) }
    val dismissDistance = with(LocalDensity.current) { 120.dp.toPx() }
    val fadeDistance = with(LocalDensity.current) { 400.dp.toPx() }

    LaunchedEffect(Unit) {
        // The tile's own pixels are in memory and stand in at once (see heroPainter), so this
        // is a frame or two, not a wait.
        withTimeoutOrNull(150) { snapshotFlow { heroReady }.first { it } }
        withFrameNanos { }
        progress.animateTo(1f, HeroOpenSpring)
        phase = Phase.Open
    }
    val close: () -> Unit = {
        if (phase == Phase.Open) {
            scope.launch {
                withTimeoutOrNull(150) { snapshotFlow { heroReady }.first { it } }
                phase = Phase.Closing
                progress.animateTo(0f, HeroCloseSpring)
                onClose()
            }
        }
    }
    val endDrag: () -> Unit = {
        if (abs(drag) > dismissDistance) {
            close()
        } else {
            scope.launch { Animatable(drag).animateTo(0f, spring(dampingRatio = 1f, stiffness = 439f)) { drag = value } }
        }
    }

    FullScreenWindow(onDismissRequest = close) {
        var origin by remember { mutableStateOf<Offset?>(null) }
        var screen by remember { mutableStateOf(Rect.Zero) }
        val shown = progress.value.coerceIn(0f, 1f)
        val fade = 1f - (abs(drag) / fadeDistance).coerceAtMost(1f)
        // Controls step aside while the item is dragged, as on iOS.
        val chrome = if (drag == 0f || phase != Phase.Open) shown else 0f
        AppScreen(
            title = "",
            showTopBar = false,
            photo = false,
            backdrop = { modifier -> Box(modifier.fillMaxSize().background(Color.Black.copy(alpha = shown * fade))) },
            overlay = {
                PreviewTopBar(multiple, selection.indexOf(visible).takeIf { it >= 0 }?.plus(1), chrome, close) { onToggle(visible) }
                PreviewAttachBar(
                    thumbnails = if (multiple) selection else emptyList(),
                    current = visible,
                    onPick = { item ->
                        items.indexOf(item).takeIf { it >= 0 }?.let { scope.launch { pager.animateScrollToPage(it) } }
                    },
                    onRemove = onToggle,
                    count = toAttach.size,
                    alpha = chrome,
                    onHeight = { barHeight = it },
                ) { onAttach(toAttach); close() }
            },
        ) { _ ->
            Box(
                Modifier
                    .fillMaxSize()
                    .onGloballyPositioned {
                        origin = it.positionOnScreen()
                        screen = Rect(Offset.Zero, it.size.toSize())
                    },
            ) {
                // Under the hero from the start: it uncovers a page once that page has drawn.
                HorizontalPager(
                    pager,
                    Modifier.fillMaxSize().graphicsLayer {
                        alpha = if (phase == Phase.Closing) 0f else 1f
                        translationY = drag
                    },
                    key = { items[it].key },
                ) { page ->
                    val item = items[page]
                    // Nothing while closing: a video's surface ignores the pager's fade.
                    if (phase == Phase.Closing) return@HorizontalPager
                    PreviewPage(
                        item,
                        isVisible = page == pager.currentPage && phase == Phase.Open,
                        bottomInset = barHeight,
                        onShown = { pagesShown[item.key] = true },
                        onDrag = { if (phase == Phase.Open) drag += it },
                        onDragEnd = endDrag,
                    )
                }
                val at = origin ?: return@Box
                val (painter, ready) = heroPainter(heroItem)
                SideEffect { heroReady = ready }
                val tile = sourceFrame(heroItem)?.translate(-at)
                val full = fittedRect(aspectOf(heroItem, painter, tile), screen).translate(0f, drag)
                val rect = if (tile == null) full else lerpRect(tile, full, progress.value)
                val covering = when (phase) {
                    Phase.Opening, Phase.Closing -> ready
                    Phase.Open -> pagesShown[heroItem.key] != true
                }
                Image(
                    painter,
                    null,
                    Modifier
                        .placedAt(rect)
                        .graphicsLayer { alpha = if (!covering) 0f else if (tile == null) shown else 1f }
                        .clip(RoundedCornerShape(((1f - shown) * 4).dp)),
                    contentScale = ContentScale.Crop,
                )
            }
        }
    }
}

/** The item's picture for the flight, and whether it has loaded. */
@Composable
private fun heroPainter(item: GridItem): Pair<Painter, Boolean> {
    if (item is GridItem.Photo && item.media.isVideo) {
        val thumbnail by rememberVideoThumbnail(item.media.uri)
        val bitmap = thumbnail ?: return ColorPainter(Color.Black) to false
        return remember(bitmap) { BitmapPainter(bitmap.asImageBitmap()) } to true
    }
    if (item is GridItem.Sample) return painterResource(item.res) to true
    val context = LocalContext.current
    val model = item.model
    // The grid tile's decoded pixels stand in while the full image loads, so it can fly at once.
    val request = remember(model) {
        ImageRequest.Builder(context).data(model).placeholderMemoryCacheKey(model?.toString()).build()
    }
    val painter = rememberAsyncImagePainter(request)
    val state by painter.state.collectAsState()
    val ready = when (val current = state) {
        is AsyncImagePainter.State.Success, is AsyncImagePainter.State.Error -> true
        is AsyncImagePainter.State.Loading -> current.painter != null
        else -> false
    }
    return painter to ready
}

/** Width over height: the library's own numbers, else the decoded image's, else the tile's. */
private fun aspectOf(item: GridItem, painter: Painter, tile: Rect?): Float {
    if (item is GridItem.Photo && item.media.width > 0 && item.media.height > 0) {
        return item.media.width.toFloat() / item.media.height
    }
    val size = painter.intrinsicSize
    if (size.isSpecified && size.width > 0f && size.height > 0f) return size.width / size.height
    return tile?.let { it.width / it.height } ?: 1f
}

/** One page: a zoomable photo, or a video that plays while it is the page on screen. */
@Composable
private fun PreviewPage(
    item: GridItem,
    isVisible: Boolean,
    bottomInset: Int,
    onShown: () -> Unit,
    onDrag: (Float) -> Unit,
    onDragEnd: () -> Unit,
) {
    if (item is GridItem.Photo && item.media.isVideo) {
        VideoPage(item.media.uri, isVisible, bottomInset, onShown, Modifier.verticalDrag(onDrag, onDragEnd))
        return
    }
    val zoom = rememberZoomState()
    val modifier = Modifier.fillMaxSize().mediaGestures(zoom, onDrag, onDragEnd)
    if (item is GridItem.Sample) {
        Image(painterResource(item.res), null, modifier, contentScale = ContentScale.Fit)
        SideEffect(onShown)
        return
    }
    AsyncImage(
        item.model,
        null,
        modifier,
        contentScale = ContentScale.Fit,
        onSuccess = { onShown() },
        onError = { onShown() },
    )
}

@Composable
private fun BoxScope.PreviewTopBar(
    multiple: Boolean,
    number: Int?,
    alpha: Float,
    onClose: () -> Unit,
    onToggle: () -> Unit,
) {
    Row(
        Modifier
            .align(Alignment.TopCenter)
            .statusBarsPadding()
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .fillMaxWidth()
            .graphicsLayer { this.alpha = alpha },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AppIconButton(appIcon("xmark", Icons.Rounded.Close), "Close", onClose, tint = Color.White)
        Spacer(Modifier.weight(1f))
        if (multiple) {
            Box(
                Modifier.size(44.dp).clickable(onClickLabel = if (number == null) "Select" else "Deselect", onClick = onToggle),
                contentAlignment = Alignment.Center,
            ) { SelectionCircle(number, 30) }
        }
    }
}

/**
 * The selection under the item (tap one to page to it, ✕ to drop it) and Attach at the end.
 * Attach hands the items to the chat input, where the message is typed.
 */
@Composable
private fun BoxScope.PreviewAttachBar(
    thumbnails: List<GridItem>,
    current: GridItem,
    onPick: (GridItem) -> Unit,
    onRemove: (GridItem) -> Unit,
    count: Int,
    alpha: Float,
    onHeight: (Int) -> Unit,
    onAttach: () -> Unit,
) {
    Row(
        Modifier
            .align(Alignment.BottomCenter)
            .fillMaxWidth()
            // Measured with the navigation bar under it: all a page must keep clear.
            .onSizeChanged { onHeight(it.height) }
            .navigationBarsPadding()
            .padding(horizontal = 12.dp, vertical = 10.dp)
            .graphicsLayer { this.alpha = alpha },
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        LazyRow(
            Modifier.weight(1f),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(top = 6.dp, end = 6.dp),
        ) {
            items(thumbnails, key = { it.key }) { item ->
                SelectedThumb(item, item == current, { onPick(item) }, { onRemove(item) })
            }
        }
        PreviewAttachButton(count, onAttach)
    }
}

/** A vertical drag, for the pages that have no zoom of their own: a video. */
private fun Modifier.verticalDrag(onDrag: (Float) -> Unit, onDragEnd: () -> Unit): Modifier =
    pointerInput(Unit) {
        detectVerticalDragGestures(onDragEnd = onDragEnd, onDragCancel = onDragEnd) { change, amount ->
            change.consume()
            onDrag(amount)
        }
    }

@Composable
private fun SelectedThumb(item: GridItem, isCurrent: Boolean, onClick: () -> Unit, onRemove: () -> Unit) {
    Box {
        Image(
            heroPainter(item).first,
            null,
            Modifier
                .size(60.dp)
                .clip(RoundedCornerShape(12.dp))
                .border(if (isCurrent) 2.dp else 0.5.dp, Color.White.copy(alpha = if (isCurrent) 1f else 0.3f), RoundedCornerShape(12.dp))
                .clickable(onClickLabel = "Show", onClick = onClick),
            contentScale = ContentScale.Crop,
        )
        Box(
            Modifier
                .align(Alignment.TopEnd)
                .offset(x = 6.dp, y = (-6).dp)
                .size(22.dp)
                .background(Color.Black.copy(alpha = 0.7f), CircleShape)
                .border(1.dp, Color.White, CircleShape)
                .clickable(onClickLabel = "Remove", onClick = onRemove),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Rounded.Close, "Remove", Modifier.size(13.dp), tint = Color.White)
        }
    }
}

@Composable
private fun PreviewAttachButton(count: Int, onAttach: () -> Unit) {
    Row(
        Modifier
            .height(44.dp)
            .clip(CircleShape)
            .background(SendGradient)
            .clickable(onClick = onAttach)
            .padding(horizontal = 20.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (count > 1) {
            Text(
                "$count",
                Modifier
                    .defaultMinSize(22.dp, 22.dp)
                    .background(Color.White, CircleShape)
                    .padding(horizontal = 6.dp),
                color = Color(0.47f, 0.22f, 0.96f),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
            )
        }
        Text("Attach", color = Color.White, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
    }
}

/** A numbered purple circle when selected, an empty white ring otherwise — iOS's `SelectionCircle`. */
@Composable
internal fun SelectionCircle(number: Int?, size: Int = 24) {
    Box(
        Modifier
            .size(size.dp)
            .then(
                if (number != null) Modifier.background(ChatColors.Purple, CircleShape)
                else Modifier.background(Color.Black.copy(alpha = 0.15f), CircleShape).border(1.5.dp, Color.White, CircleShape),
            ),
        contentAlignment = Alignment.Center,
    ) {
        if (number != null) {
            Text("$number", color = Color.White, fontSize = (size * 0.5f).sp, fontWeight = FontWeight.Bold)
        }
    }
}

/**
 * A video with the photo picker's controls, and the rest: play and pause in the middle, then a
 * scrubber with the time played and the length, and mute. A tap shows or hides them; they fade
 * on their own while it plays.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun VideoPage(uri: String, isVisible: Boolean, bottomInset: Int, onShown: () -> Unit, modifier: Modifier = Modifier) {
    var view by remember { mutableStateOf<VideoView?>(null) }
    var player by remember { mutableStateOf<MediaPlayer?>(null) }
    var playing by remember { mutableStateOf(false) }
    var position by remember { mutableIntStateOf(0) }
    var duration by remember { mutableIntStateOf(0) }
    var muted by remember { mutableStateOf(false) }
    var controls by remember { mutableStateOf(true) }
    var failed by remember { mutableStateOf(false) }
    val play = { view?.start(); playing = true }
    val pause = { view?.pause(); playing = false; controls = true }

    // Plays while it is the page on screen and the app is in front: a video left playing to
    // itself in the background is heard and not seen.
    val inFront by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    LaunchedEffect(isVisible, player, inFront) {
        if (player == null) return@LaunchedEffect
        if (isVisible && inFront.isAtLeast(Lifecycle.State.RESUMED)) play() else pause()
    }
    // Every frame, so the scrubber glides rather than stepping.
    LaunchedEffect(playing) {
        while (playing) {
            withFrameNanos { }
            position = view?.currentPosition ?: position
        }
    }
    LaunchedEffect(controls, playing) {
        if (controls && playing) {
            delay(2500)
            controls = false
        }
    }
    LaunchedEffect(muted, player) { player?.setVolume(if (muted) 0f else 1f, if (muted) 0f else 1f) }

    Box(
        modifier
            .fillMaxSize()
            .clickable(interactionSource = null, indication = null, onClickLabel = "Show controls") { controls = !controls },
        contentAlignment = Alignment.Center,
    ) {
        // Unconstrained, so VideoView measures to the video's own shape and the box centres it.
        AndroidView(
            factory = { context ->
                VideoView(context).apply {
                    setVideoURI(Uri.parse(uri))
                    setOnPreparedListener { mp ->
                        duration = mp.duration
                        player = mp
                        // The surface is black until the first frame: the hero covers it till then.
                        mp.setOnInfoListener { _, what, _ ->
                            if (what == MediaPlayer.MEDIA_INFO_VIDEO_RENDERING_START) onShown()
                            false
                        }
                    }
                    // Said in the page, not in the system's blocking "Can't play" dialog; the
                    // poster stays over the surface.
                    setOnErrorListener { _, _, _ ->
                        failed = true
                        playing = false
                        true
                    }
                    setOnCompletionListener {
                        playing = false
                        controls = true
                        position = duration
                    }
                    view = this
                }
            },
            onRelease = { it.stopPlayback() },
        )
        if (failed) {
            Text(
                "Can't play this video",
                Modifier.background(Color.Black.copy(alpha = 0.6f), CircleShape).padding(horizontal = 16.dp, vertical = 10.dp),
                color = Color.White,
                style = MaterialTheme.typography.bodyMedium,
            )
            return@Box
        }
        androidx.compose.animation.AnimatedVisibility(
            controls,
            Modifier.fillMaxSize(),
            enter = fadeIn(),
            exit = fadeOut(),
        ) {
            Box(Modifier.fillMaxSize()) {
                Box(
                    Modifier
                        .align(Alignment.Center)
                        .size(64.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.45f))
                        .clickable(onClickLabel = if (playing) "Pause" else "Play") {
                            if (playing) pause() else {
                                if (duration > 0 && position >= duration) view?.seekTo(0)
                                play()
                            }
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        null,
                        Modifier.size(34.dp),
                        tint = Color.White,
                    )
                }
                Row(
                    Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        // Clear of the bar below.
                        .padding(start = 16.dp, end = 8.dp, bottom = with(LocalDensity.current) { bottomInset.toDp() } + 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(durationLabel(position.toLong()), color = Color.White, style = MaterialTheme.typography.labelMedium)
                    // The style's own slider: the liquid lens while dragged, as iOS's player.
                    AppSlider(
                        value = if (duration > 0) position / duration.toFloat() else 0f,
                        onValueChange = {
                            position = (it * duration).toInt()
                            view?.seekTo(position)
                            controls = true
                        },
                        modifier = Modifier.weight(1f),
                        tint = Color.White,
                    )
                    Text(durationLabel(duration.toLong()), color = Color.White, style = MaterialTheme.typography.labelMedium)
                    AppIconButton(
                        appIcon(
                            if (muted) "speaker.slash.fill" else "speaker.wave.2.fill",
                            if (muted) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
                        ),
                        if (muted) "Unmute" else "Mute",
                        { muted = !muted },
                        tint = Color.White,
                    )
                }
            }
        }
    }
}

