package com.labayhhealthcare.nativechat.ui.chat

import android.net.Uri

import androidx.compose.ui.layout.LastBaseline
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionOnScreen
import androidx.compose.ui.unit.toSize
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Error
import androidx.compose.material.icons.rounded.InsertDriveFile
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.material3.LocalContentColor
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.key
import com.labayhhealthcare.nativechat.model.AlbumPhoto
import com.labayhhealthcare.nativechat.chat.ChatMessage
import com.labayhhealthcare.nativechat.chat.ReplyRef
import com.labayhhealthcare.nativechat.model.ChatColors
import androidx.compose.ui.text.font.FontStyle
import com.labayhhealthcare.nativechat.model.DeliveryStatus
import com.labayhhealthcare.nativechat.model.Message
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.collectAsState
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import com.labayhhealthcare.nativechat.model.VoiceNote
import com.labayhhealthcare.nativechat.model.voiceTime
import com.labayhhealthcare.nativechat.voice.LocalVoicePlayer
import com.labayhhealthcare.nativechat.voice.VoiceNoteStore
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.runtime.getValue
import com.labayhhealthcare.nativechat.model.VideoAttachment
import com.labayhhealthcare.nativechat.ui.attachments.durationLabel
import com.labayhhealthcare.nativechat.ui.attachments.rememberVideoThumbnail
import com.labayhhealthcare.nativechat.settings.LocalAppearance
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val BubbleShape = RoundedCornerShape(18.dp)
private val PhotoShape = RoundedCornerShape(15.dp)
private const val PHOTO_WIDTH = 250
private const val PHOTO_MIN_HEIGHT = 150
private const val PHOTO_MAX_HEIGHT = 330
private const val ALBUM_TILE_HEIGHT = 156
/** Only a caption can take a voice bubble this wide; the player alone decides the rest. */
private const val VOICE_MAX_WIDTH = 270
private const val ALBUM_GAP = 6
private val AlbumTileShape = RoundedCornerShape(12.dp)

/**
 * One message. The colour picked in Chat Settings is the base: dark mode uses it as it is with
 * white text, light mode a soft tint of it with near-black text.
 */
@Composable
internal fun MessageBubble(
    message: Message,
    contactName: String,
    onReplyTap: () -> Unit,
    modifier: Modifier = Modifier,
    // Where each photo is on screen, for the viewer to fly out of; hidden while the viewer shows it.
    onPhotoPlaced: (index: Int, Rect) -> Unit = { _, _ -> },
    hiddenPhoto: Int? = null,
    // An album photo tapped; a lone photo opens through the bubble's own tap.
    onOpenPhoto: (index: Int) -> Unit = {},
    onCardAction: (actionId: String) -> Unit = {},
) {
    val appearance = LocalAppearance.current
    val dark = isSystemInDarkTheme()
    val colors = BubbleColors(
        fill = appearance.bubbleColor(message.isOutgoing, dark),
        ink = appearance.ink(message.isOutgoing, dark),
        accent = appearance.accent(message.isOutgoing, dark),
    )
    val meta = @Composable { onPhoto: Boolean -> MetaRow(message, message.pinned, colors, onPhoto) }
    val replyTo = message.replyTo

    when {
        message.deleted -> DeletedBubble(message, colors, meta, modifier)
        message.card != null -> CardBubble(message, message.card, replyTo, colors, contactName, onReplyTap, meta, onCardAction, modifier)
        message.hasImage -> PhotoBubble(message, replyTo, colors, contactName, onReplyTap, meta, onPhotoPlaced, hiddenPhoto, onOpenPhoto, modifier)
        message.voices.isNotEmpty() -> VoiceBubble(message, replyTo, colors, contactName, onReplyTap, meta, modifier)
        message.file != null -> FileBubble(message, replyTo, colors, contactName, onReplyTap, meta, modifier)
        else -> TextBubble(message, replyTo, colors, contactName, onReplyTap, meta, modifier)
    }
}

private data class BubbleColors(val fill: Color, val ink: Color, val accent: Color)

/** A `card` row: the app's domain message drawn from data, its buttons reported by id. */
@Composable
private fun CardBubble(
    message: Message,
    card: ChatMessage.Payload.Card,
    replyTo: ReplyRef?,
    colors: BubbleColors,
    contactName: String,
    onReplyTap: () -> Unit,
    meta: @Composable (Boolean) -> Unit,
    onAction: (String) -> Unit,
    modifier: Modifier,
) {
    Column(
        modifier
            .widthIn(max = 280.dp)
            .background(colors.fill, BubbleShape)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (replyTo != null) ReplyQuote(replyTo, colors, contactName, true, onReplyTap)
        CardBody(card, colors.ink, colors.accent, onAction)
        Box(Modifier.align(Alignment.End)) { meta(false) }
        Reactions(message, colors)
    }
}

/** A `deleted` row: its text, or the standard line, quietly in italics. */
@Composable
private fun DeletedBubble(message: Message, colors: BubbleColors, meta: @Composable (Boolean) -> Unit, modifier: Modifier) {
    Row(
        modifier
            .background(colors.fill, BubbleShape)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.Bottom,
    ) {
        Text(
            message.text.ifEmpty { "This message was deleted" },
            Modifier.weight(1f, fill = false).alignBy(LastBaseline),
            color = colors.ink.copy(alpha = 0.7f),
            fontStyle = FontStyle.Italic,
        )
        Box(Modifier.alignBy(LastBaseline)) { meta(false) }
    }
}

@Composable
private fun TextBubble(
    message: Message,
    replyTo: ReplyRef?,
    colors: BubbleColors,
    contactName: String,
    onReplyTap: () -> Unit,
    meta: @Composable (Boolean) -> Unit,
    modifier: Modifier,
) {
    Column(
        modifier
            .background(colors.fill, BubbleShape)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (replyTo != null) ReplyQuote(replyTo, colors, contactName, false, onReplyTap)
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.Bottom,
        ) {
            // The text gives the time and its ticks their width first, then takes the rest;
            // without that a long message squeezes them to nothing. It fills that rest only when
            // a quote above it already set the bubble's width, so the time ends up at the
            // bubble's end rather than stranded beside a short reply.
            // The time sits on the last line's baseline, as iOS's .lastTextBaseline: aligning
            // bottoms lifted the smaller time above the text.
            Text(message.text, Modifier.weight(1f, fill = replyTo != null).alignBy(LastBaseline), color = colors.ink)
            Box(Modifier.alignBy(LastBaseline)) { meta(false) }
        }
        Reactions(message, colors)
    }
}

@Composable
private fun PhotoBubble(
    message: Message,
    replyTo: ReplyRef?,
    colors: BubbleColors,
    contactName: String,
    onReplyTap: () -> Unit,
    meta: @Composable (Boolean) -> Unit,
    onPhotoPlaced: (Int, Rect) -> Unit,
    hiddenPhoto: Int?,
    onOpenPhoto: (Int) -> Unit,
    modifier: Modifier,
) {
    val hasFooter = message.reactions.isNotEmpty() || message.voices.isNotEmpty() || message.text.isNotEmpty()
    Column(
        modifier
            .width((PHOTO_WIDTH + 6).dp)
            .background(colors.fill, BubbleShape)
            .padding(3.dp)
            .padding(bottom = if (hasFooter) 5.dp else 0.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (replyTo != null) {
            Box(Modifier.padding(horizontal = 6.dp).padding(top = 4.dp)) {
                ReplyQuote(replyTo, colors, contactName, true, onReplyTap)
            }
        }
        // The count sits over an album; the caption goes underneath it all, as iOS places it.
        if (message.album.isNotEmpty()) {
            Text(
                "${message.album.size} attachments",
                Modifier.padding(horizontal = 9.dp),
                color = colors.ink.copy(alpha = 0.7f),
                style = MaterialTheme.typography.labelMedium,
            )
        }
        Box {
            if (message.album.isNotEmpty()) {
                AlbumGrid(message.album, hiddenPhoto, onPhotoPlaced, onOpenPhoto)
            } else {
                // Fixed width, the photo's own ratio for the height, clamped at both ends.
                Photo(
                    message,
                    Modifier
                        .width(PHOTO_WIDTH.dp)
                        .then(
                            (message.imageAspect ?: message.video?.aspect)?.let { Modifier.height((PHOTO_WIDTH / it).coerceIn(PHOTO_MIN_HEIGHT.toFloat(), PHOTO_MAX_HEIGHT.toFloat()).dp) }
                                ?: Modifier.heightIn(PHOTO_MIN_HEIGHT.dp, PHOTO_MAX_HEIGHT.dp),
                        )
                        .onGloballyPositioned { onPhotoPlaced(0, Rect(it.positionOnScreen(), it.size.toSize())) }
                        .graphicsLayer { alpha = if (hiddenPhoto == 0) 0f else 1f },
                )
            }
            if (message.progress != null || message.status == DeliveryStatus.Sending) {
                val ring = Modifier
                    .align(Alignment.Center)
                    .size(48.dp)
                    .background(Color.Black.copy(alpha = 0.45f), CircleShape)
                    .padding(12.dp)
                val progress = message.progress
                if (progress != null) CircularProgressIndicator({ progress }, ring, color = Color.White)
                else CircularProgressIndicator(ring, color = Color.White)
            }
            // With no caption under it to carry the time, it sits on the photo, on a dark capsule.
            if (message.text.isEmpty()) {
                Box(Modifier.align(Alignment.BottomEnd).padding(8.dp)) { meta(true) }
            }
        }
        if (message.text.isNotEmpty()) {
            Row(
                Modifier.padding(horizontal = 9.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.Bottom,
            ) {
                // The photo already set the bubble's width, so the caption takes the rest and
                // the time lands at the bubble's end, on the last line's baseline (iOS's
                // .lastTextBaseline; aligning bottoms lifted the smaller time above the text).
                Text(message.text, Modifier.weight(1f).alignBy(LastBaseline), color = colors.ink)
                Box(Modifier.alignBy(LastBaseline)) { meta(false) }
            }
        }
        message.voices.forEach { VoiceCard(it, colors.ink, colors.accent, colors.fill) }
        Box(Modifier.padding(horizontal = 6.dp)) { Reactions(message, colors) }
    }
}

/**
 * Several photos as Slack shows them: two to a row, each its own rounded tile, an odd last one
 * alone at the start. Each opens on its own.
 */
@Composable
private fun AlbumGrid(
    photos: List<AlbumPhoto>,
    hiddenPhoto: Int?,
    onPhotoPlaced: (Int, Rect) -> Unit,
    onOpenPhoto: (Int) -> Unit,
) {
    Column(Modifier.width(PHOTO_WIDTH.dp), verticalArrangement = Arrangement.spacedBy(ALBUM_GAP.dp)) {
        photos.indices.chunked(2).forEach { row ->
            Row(Modifier.height(ALBUM_TILE_HEIGHT.dp), horizontalArrangement = Arrangement.spacedBy(ALBUM_GAP.dp)) {
                row.forEach { index ->
                    val photo = photos[index]
                    val tile = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .onGloballyPositioned { onPhotoPlaced(index, Rect(it.positionOnScreen(), it.size.toSize())) }
                        .graphicsLayer { alpha = if (hiddenPhoto == index) 0f else 1f }
                        .clip(AlbumTileShape)
                        .clickable(
                            interactionSource = null,
                            indication = null,
                            onClickLabel = "Open ${if (photo.isVideo) "video" else "photo"} ${index + 1}",
                        ) { onOpenPhoto(index) }
                    // A video tile reads as one at a glance: its frame (local files), the play
                    // mark and its length, as a lone video's bubble shows them.
                    if (photo.isVideo) {
                        VideoPoster(VideoAttachment(Uri.parse(photo.model.toString()), photo.durationMs), tile)
                    } else {
                        AsyncImage(model = photo.model, contentDescription = null, modifier = tile, contentScale = ContentScale.Crop)
                    }
                }
                if (row.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun Photo(message: Message, modifier: Modifier) {
    val shape = Modifier.clip(PhotoShape)
    val video = message.video
    when {
        video != null -> VideoPoster(video, modifier.then(shape))
        else -> {
            // A photo that fails to load offers a retry instead of leaving an empty box.
            var failed by remember(message.id) { mutableStateOf(false) }
            var attempt by remember(message.id) { mutableIntStateOf(0) }
            Box(modifier.then(shape), contentAlignment = Alignment.Center) {
                key(attempt) {
                    AsyncImage(
                        model = message.photoModel(),
                        contentDescription = null,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop,
                        onLoading = { failed = false },
                        onError = { failed = true },
                    )
                }
                if (failed) {
                    Box(
                        Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.45f))
                            .clickable(onClickLabel = "Retry loading photo") { attempt++ },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Rounded.Refresh, "Retry loading photo", Modifier.size(26.dp), tint = Color.White)
                    }
                }
            }
        }
    }
}

/** Voice recordings: a player per note, and the caption under them, as iOS places it. */
@Composable
private fun VoiceBubble(
    message: Message,
    replyTo: ReplyRef?,
    colors: BubbleColors,
    contactName: String,
    onReplyTap: () -> Unit,
    meta: @Composable (Boolean) -> Unit,
    modifier: Modifier,
) {
    Column(
        modifier
            .widthIn(max = VOICE_MAX_WIDTH.dp)
            .background(colors.fill, BubbleShape)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (replyTo != null) ReplyQuote(replyTo, colors, contactName, true, onReplyTap)
        message.voices.forEach { VoiceCard(it, colors.ink, colors.accent, colors.fill) }
        // No caption to carry the time: it goes under the players, at the end.
        if (message.text.isEmpty()) Box(Modifier.align(Alignment.End)) { meta(false) }
        if (message.text.isNotEmpty()) {
            Row(
                Modifier.padding(horizontal = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.Bottom,
            ) {
                // The players already set the bubble's width, so the caption takes the rest and
                // the time lands at the bubble's end, on the last line's baseline (iOS's
                // .lastTextBaseline; aligning bottoms lifted the smaller time above the text).
                Text(message.text, Modifier.weight(1f).alignBy(LastBaseline), color = colors.ink)
                Box(Modifier.alignBy(LastBaseline)) { meta(false) }
            }
        }
        Reactions(message, colors)
    }
}

/**
 * One recording's player, laid out as iOS lays it out: the play button, and beside it the
 * waveform (tap it to jump) with the time under it. The speed appears only on the note that is
 * playing, so a thread of voices is not a row of dead "1x" badges.
 */
@Composable
internal fun VoiceCard(
    voice: VoiceNote,
    ink: Color,
    accent: Color,
    onAccent: Color,
    modifier: Modifier = Modifier,
    // The composer's card: a shorter waveform so it fits beside the photos waiting there.
    compact: Boolean = false,
) {
    val player = LocalVoicePlayer.current
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val states by player.store.states.collectAsState()
    val stored = remember(voice.id, states) { player.store.state(voice) }
    val isCurrent = player.currentId == voice.id
    val playing = isCurrent && player.isPlaying
    val busy = player.preparingId == voice.id || stored == VoiceNoteStore.State.Downloading
    var live by remember { mutableLongStateOf(0L) }
    LaunchedEffect(isCurrent, playing) {
        live = player.positionMs(voice)
        while (playing) {
            withFrameNanos { }
            live = player.positionMs(voice)
        }
    }
    // The loaded note is polled every frame; the rest read the place they were left at, which
    // is state, so a note that loses the player keeps its filled waveform.
    val position = if (isCurrent) live else player.positionMs(voice)
    val progress = if (voice.durationMs > 0) (position / voice.durationMs.toFloat()).coerceIn(0f, 1f) else 0f
    Row(
        modifier,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(32.dp)
                .clip(CircleShape)
                .background(accent)
                .clickable(onClickLabel = if (playing || busy) "Pause" else "Play") { player.toggle(voice) },
            contentAlignment = Alignment.Center,
        ) {
            when {
                busy -> CircularProgressIndicator(Modifier.size(16.dp), color = onAccent, strokeWidth = 2.dp)
                playing -> Icon(Icons.Rounded.Pause, null, Modifier.size(18.dp), tint = onAccent)
                stored == VoiceNoteStore.State.Failed -> Icon(Icons.Rounded.Refresh, "Retry download", Modifier.size(18.dp), tint = onAccent)
                stored == VoiceNoteStore.State.Remote -> Icon(Icons.Rounded.ArrowDownward, "Download", Modifier.size(18.dp), tint = onAccent)
                else -> Icon(Icons.Rounded.PlayArrow, null, Modifier.size(18.dp), tint = onAccent)
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Waveform(
                voice.waveform,
                progress,
                ink,
                Modifier
                    .width(if (compact) 96.dp else WaveformWidth)
                    .height(18.dp)
                    .pointerInput(voice.id, rtl) {
                        detectTapGestures {
                            // The waveform is drawn mirrored in right-to-left: so is the tap.
                            val fraction = (it.x / size.width).let { f -> if (rtl) 1f - f else f }.coerceIn(0f, 1f)
                            player.seek(voice, fraction)
                            if (player.currentId == voice.id) live = (voice.durationMs * fraction).toLong()
                        }
                    },
            )
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    // A note left part-way shows where it was left, not its length.
                    voiceTime(if (position > 0) position else voice.durationMs),
                    color = ink.copy(alpha = 0.7f),
                    style = MaterialTheme.typography.labelSmall,
                )
                if (isCurrent) {
                    Text(
                        "${player.rate.toString().removeSuffix(".0")}×",
                        Modifier
                            .clip(CircleShape)
                            .background(ink.copy(alpha = 0.15f))
                            .clickable(onClickLabel = "Playback speed") { player.cycleRate() }
                            .padding(horizontal = 5.dp, vertical = 1.dp),
                        color = ink.copy(alpha = 0.7f),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }
    }
}

/** A fixed width, as iOS pins it, so every note in a thread lines up. */
// Wide enough to read and to aim a seek at; with the 32 dp button it still fits a photo bubble.
private val WaveformWidth = 186.dp

/** The recording's loudness as rounded bars, the played part solid and the rest faint. */
@Composable
internal fun Waveform(bars: List<Float>, progress: Float, color: Color, modifier: Modifier) {
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    Canvas(modifier) {
        if (bars.isEmpty()) return@Canvas
        val step = size.width / bars.size
        val barWidth = (step * 0.55f).coerceAtLeast(1.5f)
        bars.forEachIndexed { index, level ->
            val height = (size.height * level).coerceAtLeast(barWidth)
            val fraction = (index + 0.5f) / bars.size
            val x = step * index + (step - barWidth) / 2
            drawRoundRect(
                color = if (fraction <= progress) color else color.copy(alpha = 0.35f),
                topLeft = Offset(if (rtl) size.width - x - barWidth else x, (size.height - height) / 2),
                size = Size(barWidth, height),
                cornerRadius = CornerRadius(barWidth / 2),
            )
        }
    }
}

/** A video in the chat: its first frame, a play mark, and its length in the corner. */
@Composable
private fun VideoPoster(video: VideoAttachment, modifier: Modifier) {
    // The app's poster when it gave one; otherwise a frame of the video, for a local file.
    val frame by rememberVideoThumbnail(if (video.poster == null) video.uri.toString() else "")
    Box(modifier.background(Color.Black), contentAlignment = Alignment.Center) {
        if (video.poster != null) {
            AsyncImage(video.poster, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        } else {
            frame?.let { Image(it.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) }
        }
        Box(
            Modifier.size(48.dp).background(Color.Black.copy(alpha = 0.45f), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Rounded.PlayArrow, "Play video", Modifier.size(30.dp), tint = Color.White)
        }
        if (video.durationMs > 0) {
            Text(
                durationLabel(video.durationMs),
                Modifier
                    .align(Alignment.TopStart)
                    .padding(8.dp)
                    .background(Color.Black.copy(alpha = 0.45f), CircleShape)
                    .padding(horizontal = 7.dp, vertical = 2.dp),
                color = Color.White,
                style = MaterialTheme.typography.labelSmall,
            )
        }
    }
}

@Composable
private fun FileBubble(
    message: Message,
    replyTo: ReplyRef?,
    colors: BubbleColors,
    contactName: String,
    onReplyTap: () -> Unit,
    meta: @Composable (Boolean) -> Unit,
    modifier: Modifier,
) {
    val file = message.file ?: return
    Column(
        modifier
            .width(220.dp)
            .background(colors.fill, BubbleShape)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (replyTo != null) ReplyQuote(replyTo, colors, contactName, true, onReplyTap)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(44.dp).background(colors.ink.copy(alpha = 0.15f), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                val progress = message.progress
                if (progress != null) {
                    CircularProgressIndicator({ progress }, Modifier.size(20.dp), color = colors.ink, strokeWidth = 2.dp)
                } else if (message.status == DeliveryStatus.Sending) {
                    CircularProgressIndicator(Modifier.size(20.dp), color = colors.ink, strokeWidth = 2.dp)
                } else {
                    Icon(Icons.Rounded.InsertDriveFile, null, Modifier.size(18.dp), tint = colors.ink)
                }
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    file.name,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.ink,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.Bottom) {
                    Text(
                        fileSize(file.size),
                        Modifier.weight(1f),
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.ink.copy(alpha = 0.7f),
                    )
                    meta(false)
                }
            }
        }
        if (message.text.isNotEmpty()) Text(message.text, color = colors.ink)
        Reactions(message, colors)
    }
}

/** A file's size the way the platform writes it ("1.2 MB"). */
@Composable
private fun fileSize(bytes: Long): String =
    android.text.format.Formatter.formatFileSize(LocalContext.current, bytes)

/** The quoted message a reply sits on: an accent bar, the sender, and the app's one-line preview. */
@Composable
private fun ReplyQuote(
    original: ReplyRef,
    colors: BubbleColors,
    contactName: String,
    fillsWidth: Boolean,
    onTap: () -> Unit,
) {
    Row(
        Modifier
            .then(if (fillsWidth) Modifier.fillMaxWidth() else Modifier)
            .height(IntrinsicSize.Min)
            .clip(RoundedCornerShape(6.dp))
            .background(colors.accent.copy(alpha = 0.15f))
            .clickable(onClick = onTap),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // The accent bar runs the quote's full height, as a quotation rule does.
        Box(Modifier.width(3.dp).fillMaxHeight().background(colors.accent))
        Column(Modifier.padding(start = 3.dp, end = 8.dp, top = 4.dp, bottom = 4.dp)) {
            Text(
                original.senderLabel ?: contactName,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = colors.accent,
            )
            Text(
                original.preview,
                style = MaterialTheme.typography.labelMedium,
                color = colors.ink.copy(alpha = 0.85f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun Reactions(message: Message, colors: BubbleColors) {
    val chips = message.reactions
    if (chips.isEmpty()) return
    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        chips.forEach { chip ->
            Row(
                Modifier
                    .background(colors.ink.copy(alpha = if (chip.mine) 0.25f else 0.12f), CircleShape)
                    .padding(horizontal = 8.dp, vertical = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(3.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(chip.emoji, color = colors.ink)
                if (chip.count > 1) {
                    Text(
                        "${chip.count}",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.ink,
                    )
                }
            }
        }
    }
}

/** Pin, time and — on my own messages — delivery status. White on a dark capsule over a photo. */
@Composable
private fun MetaRow(message: Message, isPinned: Boolean, colors: BubbleColors, onPhoto: Boolean) {
    val ink = if (onPhoto) Color.White else colors.ink.copy(alpha = 0.65f)
    Row(
        if (onPhoto) {
            Modifier
                .background(Color.Black.copy(alpha = 0.45f), CircleShape)
                .padding(horizontal = 6.dp, vertical = 2.dp)
        } else {
            Modifier
        },
        horizontalArrangement = Arrangement.spacedBy(3.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (isPinned) {
            Icon(Icons.Rounded.PushPin, "Pinned", Modifier.size(9.dp), tint = ink)
        }
        if (message.edited) Text("edited", fontSize = 11.sp, color = ink)
        Text(timeLabel(message), fontSize = 11.sp, color = ink)
        if (message.isOutgoing) message.status?.let { StatusIcon(it, ink) }
    }
}

@Composable
private fun StatusIcon(status: DeliveryStatus, ink: Color) = when (status) {
    DeliveryStatus.Sending -> Tick(Icons.Rounded.Schedule, "Sending", ink)
    DeliveryStatus.Sent -> Tick(Icons.Rounded.Check, "Sent", ink)
    // Delivered is the double tick, read the same in the accent: the second overlaps the first.
    DeliveryStatus.Delivered, DeliveryStatus.Read -> Row {
        val tint = if (status == DeliveryStatus.Read) ChatColors.Blue else ink
        Tick(Icons.Rounded.Check, status.name, tint)
        Tick(Icons.Rounded.Check, null, tint, Modifier.offset(x = (-5).dp))
    }
    DeliveryStatus.Failed -> Icon(Icons.Rounded.Error, "Failed", Modifier.size(11.dp), tint = Color.Red)
}

@Composable
private fun Tick(icon: ImageVector, description: String?, ink: Color, modifier: Modifier = Modifier) =
    Icon(icon, description, modifier.size(10.dp), tint = ink)

private val TimeFormat = DateTimeFormatter.ofPattern("h:mm a", Locale.getDefault())

private fun timeLabel(message: Message): String =
    TimeFormat.format(message.date.atZone(ZoneId.systemDefault()))
