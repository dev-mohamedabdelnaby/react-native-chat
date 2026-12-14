package com.labayhhealthcare.nativechat.ui.media

import androidx.compose.foundation.layout.navigationBars

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.graphics.painter.ColorPainter
import androidx.compose.ui.layout.onSizeChanged
import com.labayhhealthcare.nativechat.ui.attachments.VideoPage
import com.labayhhealthcare.nativechat.ui.attachments.rememberVideoThumbnail
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.IosShare
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionOnScreen
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize
import androidx.core.content.FileProvider
import coil3.compose.AsyncImagePainter
import coil3.compose.rememberAsyncImagePainter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import com.labayhhealthcare.nativechat.model.Message
import com.labayhhealthcare.nativechat.ui.AppIconButton
import com.labayhhealthcare.nativechat.ui.AppScreen
import com.labayhhealthcare.nativechat.ui.appGlass
import com.labayhhealthcare.nativechat.ui.appIcon
import kotlinx.coroutines.launch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import coil3.SingletonImageLoader
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.toBitmap
import com.labayhhealthcare.nativechat.chatFilesAuthority
import java.io.File
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs

private val ViewerDateFormat = DateTimeFormatter.ofPattern("d MMM, h:mm a", Locale.getDefault())

/**
 * A chat photo full screen, as iOS's `ChatImageViewer`: it flies out of its bubble at [source]
 * (on screen; null when the bubble is gone, and then it fades in place) and back when it closes.
 * Pinch, double tap and pan zoom; a vertical swipe past 120 dp closes it.
 *
 * [onCovered] says when to hide the bubble's own photo: only once this window has drawn the
 * photo over it, and again before the window goes — the two windows draw on their own, and a
 * swap in one frame left neither on screen for a moment, a blink on the bubble.
 */
@Composable
internal fun ChatImageViewer(
    message: Message,
    /** Which photo: the message's one, or one of its album's. */
    photo: Any?,
    senderName: String,
    source: Rect?,
    onCovered: (Boolean) -> Unit,
    onClosed: () -> Unit,
) {
    val progress = remember { Animatable(0f) }
    var drag by remember { mutableFloatStateOf(0f) }
    var closing by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val zoom = rememberZoomState()
    val dismissDistance = with(LocalDensity.current) { 120.dp.toPx() }
    val video = message.video
    // A video flies as its poster, which its bubble already shows: the app's, or a frame of a
    // local file. A remote video with no poster flies as black.
    val frame by rememberVideoThumbnail(if (video?.poster == null) video?.uri?.toString().orEmpty() else "")
    val photoPainter = rememberAsyncImagePainter(if (video == null) photo else video.poster)
    val painter = when {
        video == null || video.poster != null -> photoPainter
        else -> frame?.let { remember(it) { BitmapPainter(it.asImageBitmap()) } } ?: ColorPainter(Color.Black)
    }
    // The video's first frame is on screen: the poster stops covering it.
    var videoShown by remember { mutableStateOf(false) }
    var captionHeight by remember { mutableIntStateOf(0) }
    val context = LocalContext.current

    LaunchedEffect(Unit) {
        // The photo is in memory already, from its bubble: wait for it, briefly, so the first
        // frame of this window holds it.
        withTimeoutOrNull(300) {
            if (video == null || video.poster != null) {
                photoPainter.state.first { it !is AsyncImagePainter.State.Loading && it !is AsyncImagePainter.State.Empty }
            } else {
                snapshotFlow { frame }.first { it != null }
            }
        }
        // One frame in place first, so the photo leaves its bubble rather than appearing mid-air.
        withFrameNanos { }
        onCovered(true)
        progress.animateTo(1f, HeroOpenSpring)
    }
    val close: () -> Unit = {
        if (!closing) {
            closing = true
            scope.launch {
                progress.animateTo(0f, HeroCloseSpring)
                onCovered(false)
                withFrameNanos { }
                withFrameNanos { }
                onClosed()
            }
        }
    }

    FullScreenWindow(onDismissRequest = close) {
        var origin by remember { mutableStateOf<Offset?>(null) }
        var screen by remember { mutableStateOf(Rect.Zero) }
        val p = progress.value
        val shown = p.coerceIn(0f, 1f)
        val fade = 1f - (abs(drag) / with(LocalDensity.current) { 400.dp.toPx() }).coerceAtMost(1f)
        val chrome = if (drag == 0f && !closing) shown else 0f

        AppScreen(
            title = "",
            showTopBar = false,
            photo = false,
            backdrop = { modifier -> Box(modifier.fillMaxSize().background(Color.Black.copy(alpha = shown * fade))) },
            overlay = {
                ViewerTopBar(senderName, message, chrome, onClose = close, onShare = { scope.launch { if (video != null) shareVideo(context, video.uri) else shareImage(context, photo) } })
                if (message.text.isNotEmpty()) {
                    Text(
                        message.text,
                        Modifier
                            .align(Alignment.BottomCenter)
                            .onSizeChanged { captionHeight = it.height }
                            .navigationBarsPadding()
                            .padding(horizontal = 16.dp, vertical = 8.dp)
                            .fillMaxWidth()
                            .graphicsLayer { alpha = chrome }
                            .appGlass(shape = RoundedCornerShape(18.dp))
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        color = Color.White,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            },
        ) { _ ->
            Box(
                Modifier
                    .fillMaxSize()
                    .onGloballyPositioned {
                        origin = it.positionOnScreen()
                        screen = Rect(Offset.Zero, it.size.toSize())
                    }
                    .mediaGestures(
                        zoom,
                        onDrag = { if (!closing) drag += it },
                        onDragEnd = {
                            if (abs(drag) > dismissDistance) {
                                close()
                            } else {
                                scope.launch {
                                    Animatable(drag).animateTo(0f, spring(dampingRatio = 1f, stiffness = 439f)) { drag = value }
                                }
                            }
                        },
                    ),
            ) {
                val at = origin ?: return@Box
                val intrinsic = painter.intrinsicSize
                val tile = source?.translate(-at)
                val aspect = when {
                    intrinsic.isSpecified() && intrinsic.height > 0f -> intrinsic.width / intrinsic.height
                    tile != null -> tile.width / tile.height
                    else -> 1f
                }
                val full = fittedRect(aspect, screen).translate(0f, drag)
                val rect = if (tile == null) full else lerpRect(tile, full, p)
                // Plays once the photo has arrived; the poster covers it till its first frame
                // and again on the way back.
                // Gone once closing starts: a video surface ignores fading, and would hold the
                // screen behind the poster on its way back.
                if (video != null && !closing && (p >= 0.99f || videoShown)) {
                    val bottom = if (captionHeight > 0) captionHeight else WindowInsets.navigationBars.getBottom(LocalDensity.current)
                    VideoPage(
                        video.uri.toString(),
                        isVisible = true,
                        bottomInset = bottom,
                        onShown = { videoShown = true },
                        modifier = Modifier.graphicsLayer { translationY = drag },
                    )
                }
                if (video == null || !videoShown || closing) Image(
                    painter,
                    null,
                    Modifier
                        .placedAt(rect)
                        .graphicsLayer { alpha = if (tile == null) shown else 1f }
                        // The bubble's corners at the start, none once it is full screen.
                        .clip(RoundedCornerShape(((1f - shown) * 15).dp)),
                    contentScale = ContentScale.Crop,
                )
            }
        }
    }
}

private fun androidx.compose.ui.geometry.Size.isSpecified() =
    this != androidx.compose.ui.geometry.Size.Unspecified && width > 0f

@Composable
private fun BoxScope.ViewerTopBar(
    senderName: String,
    message: Message,
    alpha: Float,
    onClose: () -> Unit,
    onShare: () -> Unit,
) {
    Row(
        Modifier
            .align(Alignment.TopCenter)
            .statusBarsPadding()
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .fillMaxWidth()
            .graphicsLayer { this.alpha = alpha },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        AppIconButton(appIcon("xmark", Icons.Rounded.Close), "Close", onClose, tint = Color.White)
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(senderName, color = Color.White, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Text(
                ViewerDateFormat.format(message.date.atZone(ZoneId.systemDefault())),
                color = Color.White.copy(alpha = 0.7f),
                style = MaterialTheme.typography.labelSmall,
            )
        }
        AppIconButton(appIcon("square.and.arrow.up", Icons.Outlined.IosShare), "Share", onShare, tint = Color.White)
    }
}

/** The system share sheet with a video: a local one as itself, a remote one as its link. */
private fun shareVideo(context: Context, uri: Uri) {
    val send = Intent(Intent.ACTION_SEND)
    if (uri.scheme == "content") {
        send.setType(context.contentResolver.getType(uri) ?: "video/*").putExtra(Intent.EXTRA_STREAM, uri)
    } else {
        // shortcut: a remote or file:// video goes as its link, not the file; upgrade when an
        // app needs the file itself shared (download it, as voice notes are).
        send.setType("text/plain").putExtra(Intent.EXTRA_TEXT, uri.toString())
    }
    context.startChooser(send)
}

/** The system share sheet with a photo, as a JPEG taken from the image cache its bubble filled. */
private suspend fun shareImage(context: Context, photo: Any?) {
    val file = withContext(Dispatchers.IO) { photo?.let { imageFile(context, it) } } ?: return
    val uri = FileProvider.getUriForFile(context, context.chatFilesAuthority, file)
    context.startChooser(Intent(Intent.ACTION_SEND).setType("image/jpeg").putExtra(Intent.EXTRA_STREAM, uri))
}

private fun Context.startChooser(send: Intent) = startActivity(
    Intent.createChooser(send.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION), null).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
)

/** [model] as a JPEG under the library's cache folder, which `clearChatCache()` removes. */
private suspend fun imageFile(context: Context, model: Any): File? {
    val result = SingletonImageLoader.get(context).execute(ImageRequest.Builder(context).data(model).build())
    val bitmap = (result as? SuccessResult)?.image?.toBitmap() ?: return null
    val file = File(context.cacheDir, "nativechat/shared").apply { mkdirs() }.resolve("photo-${model.hashCode()}.jpg")
    file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.JPEG, 90, it) }
    return file
}
