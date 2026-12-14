package com.labayhhealthcare.nativechat.ui.chat

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.togetherWith
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.core.EaseOut
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.runtime.key
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.IntOffset
import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Spacer
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.LayoutDirection
import androidx.core.content.ContextCompat
import com.labayhhealthcare.nativechat.model.voiceTime
import com.labayhhealthcare.nativechat.voice.LocalVoicePlayer
import androidx.lifecycle.ProcessLifecycleOwner
import com.labayhhealthcare.nativechat.voice.VoiceRecorder

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Reply
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.labayhhealthcare.nativechat.model.Message
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import coil3.compose.AsyncImage
import com.labayhhealthcare.nativechat.model.PendingAttachment
import com.labayhhealthcare.nativechat.ui.attachments.FileTypeIcon
import com.labayhhealthcare.nativechat.ui.attachments.rememberVideoThumbnail
import com.labayhhealthcare.nativechat.settings.GlassPart
import com.labayhhealthcare.nativechat.ui.appGlass
import kotlinx.coroutines.delay

private val FieldShape = RoundedCornerShape(20.dp)
private const val FIELD_HEIGHT = 44

/** iOS's `.spring(duration: 0.35, bounce: 0.35)`: the mic leaving and the send button arriving. */
private val SwapSpring = spring<Float>(dampingRatio = 0.55f, stiffness = Spring.StiffnessMediumLow)

/**
 * The width the mic gives back to the field, on the same stiffness but without the bounce: a
 * bouncing width makes the field's text re-wrap back and forth as it settles, which flickers.
 */
private val SwapSizeSpring = spring<IntSize>(dampingRatio = 1f, stiffness = Spring.StiffnessMediumLow)

/** iOS's `.snappy(duration: 0.25)` for the reply bar and the hint: a settle with no overshoot. */
private val SnappySpring = spring<IntSize>(dampingRatio = 1f, stiffness = Spring.StiffnessMedium)

/**
 * Attach, a field that grows from one line to five, and send — or the mic when there is nothing
 * to send. Deliberately colourless apart from the send button: an accent here would fight every
 * bubble colour the chat settings offer.
 */
@Composable
internal fun Composer(
    draft: String,
    onDraftChange: (String) -> Unit,
    replyingTo: Message?,
    contactName: String,
    onCancelReply: () -> Unit,
    onAttach: () -> Unit,
    onSend: () -> Unit,
    modifier: Modifier = Modifier,
    /** Picked in the attachment sheet: shown in the field, they go out with the text. */
    attachments: List<PendingAttachment> = emptyList(),
    onRemoveAttachment: (PendingAttachment) -> Unit = {},
    /** A finished voice recording: it goes out at once, or waits here beside attachments already waiting. */
    onVoiceRecorded: (VoiceRecorder.Recording) -> Unit = {},
    /** The empty field's hint: the `placeholder` prop. */
    placeholder: String = "Message",
    /** [replyingTo] is the message being edited, not quoted. */
    editing: Boolean = false,
    /** The field's, for the `focusComposer` command. */
    focusRequester: FocusRequester = remember { FocusRequester() },
) {
    val player = LocalVoicePlayer.current
    val hasText = draft.isNotBlank() || attachments.isNotEmpty()
    var hint by remember { mutableStateOf<String?>(null) }
    val context = LocalContext.current
    val recorder = remember { VoiceRecorder(context) }
    DisposableEffect(recorder) { onDispose { recorder.cancel() } }
    LaunchedEffect(recorder.isRecording) {
        while (recorder.isRecording) {
            recorder.sample()
            delay(50)
        }
    }
    // How far the finger has slid toward the start while recording; past CancelSlide it cancels.
    var slide by remember { mutableFloatStateOf(0f) }
    // How far it has slid up, toward the lock; past LockSlide the recording carries on hands-free.
    var lift by remember { mutableFloatStateOf(0f) }
    var locked by remember { mutableStateOf(false) }
    val haptics = LocalHapticFeedback.current
    fun finish() {
        slide = 0f
        lift = 0f
        locked = false
        val recording = recorder.stop()
        if (recording != null) onVoiceRecorded(recording) else hint = "Hold to record, release to send"
    }
    // A recording the app has walked away from is silence: Android cuts a background app off
    // the microphone anyway. Throw it away rather than send four seconds of nothing.
    LifecycleEventEffect(Lifecycle.Event.ON_STOP, ProcessLifecycleOwner.get()) {
        if (recorder.isRecording) recorder.cancel()
        slide = 0f
        lift = 0f
        locked = false
    }
    val askMic = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        hint = if (granted) "Hold to record, release to send" else "Allow microphone access to record"
    }
    // The hint says its piece and goes, as a toast would.
    LaunchedEffect(hint) {
        if (hint != null) {
            delay(2500)
            hint = null
        }
    }

    Frosted(GlassPart.Composer) {
    Column(
        modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // No fade on glass: a fading layer hides the backdrop, so the glass would show as a flat tint.
        AnimatedVisibility(hint != null, enter = expandVertically(SnappySpring), exit = shrinkVertically(SnappySpring)) {
            Text(
                hint.orEmpty(),
                Modifier.appGlass().padding(horizontal = 14.dp, vertical = 8.dp),
                style = MaterialTheme.typography.bodySmall,
            )
        }

        AnimatedVisibility(replyingTo != null, enter = expandVertically(SnappySpring), exit = shrinkVertically(SnappySpring)) {
            replyingTo?.let { ReplyPreviewBar(it, contactName, editing, onCancelReply) }
        }

        // The gaps beside the mic and the send button live inside them: a Row's spacing would vanish
        // in one frame when they finish leaving, and the field would jump at the end of the swap.
        Row(verticalAlignment = Alignment.Bottom) {
            when {
                // Locked: the finger is off the mic and the recording runs on until it is sent
                // or thrown away, so the bar carries both of those as buttons.
                recorder.isRecording && locked -> LockedRecordingBar(
                    recorder.elapsedMs,
                    recorder.levels,
                    onDiscard = { recorder.cancel(); locked = false; slide = 0f; lift = 0f },
                    modifier = Modifier.weight(1f),
                )
                recorder.isRecording -> RecordingBar(recorder.elapsedMs, recorder.levels, slide, Modifier.weight(1f))
                else -> {
                    RoundButton(Icons.Rounded.AttachFile, "Attach", onAttach)
                    MessageField(draft, onDraftChange, hasText, onSend, attachments, onRemoveAttachment, placeholder, focusRequester, Modifier.weight(1f).padding(start = 8.dp))
                }
            }
            if (recorder.isRecording && locked) {
                Box(Modifier.padding(start = 8.dp)) {
                    LockedSendButton(recorder.levels.lastOrNull() ?: 0f) { finish() }
                }
            } else
            // Anything waiting to go out - typed or attached - puts the field's own send button
            // in charge, so the mic leaves and the field takes the width back.
            AnimatedVisibility(
                // Only typing takes the mic: a recording can still join photos waiting here.
                draft.isBlank(),
                // The mic also gives its width back on the same spring, so the field grows into
                // the space instead of jumping once the scale has finished.
                enter = scaleIn(SwapSpring, initialScale = 0.3f) + fadeIn(SwapSpring) + expandHorizontally(SwapSizeSpring, clip = false),
                exit = scaleOut(SwapSpring, targetScale = 0.3f) + fadeOut(SwapSpring) + shrinkHorizontally(SwapSizeSpring, clip = false),
            ) {
                Box(Modifier.padding(start = 8.dp)) {
                    MicButton(
                        recording = recorder.isRecording,
                        level = recorder.levels.lastOrNull() ?: 0f,
                        slide = slide,
                        lift = lift,
                        onPress = {
                            if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
                                askMic.launch(Manifest.permission.RECORD_AUDIO)
                                false
                            } else {
                                // A voice message playing would be picked up by the microphone.
                                player.pause()
                                recorder.start().also { if (!it) hint = "Couldn't start recording" }
                            }
                        },
                        onSlide = { slide = it },
                        onLift = { lift = it },
                        onLock = {
                            locked = true
                            slide = 0f
                            lift = 0f
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        },
                        onCancel = { recorder.cancel(); slide = 0f; lift = 0f },
                        onRelease = { finish() },
                    )
                }
            }
        }
    }
    }
}

/** How far toward the start a recording finger slides to throw the recording away. */
/** The box the listening blob is drawn in; it is bigger than the mic on purpose. */
private val BlobSize = 150.dp

/** iOS's recording lilac: the live waveform, against the glass. */
private val WaveColor = Color(0.78f, 0.65f, 1f)

private val CancelSlide = 110.dp

/** How far up it slides instead to lock the recording, so it carries on without the finger. */
private val LockSlide = 80.dp

/**
 * iOS's hold-to-record mic: press to record, release to keep, slide toward the start to throw
 * it away. While recording it grows and breathes with the voice, and follows the finger.
 */
@Composable
private fun MicButton(
    recording: Boolean,
    level: Float,
    slide: Float,
    lift: Float,
    onPress: () -> Boolean,
    onSlide: (Float) -> Unit,
    onLift: (Float) -> Unit,
    onLock: () -> Unit,
    onCancel: () -> Unit,
    onRelease: () -> Unit,
) {
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val press by rememberUpdatedState(onPress)
    val move by rememberUpdatedState(onSlide)
    val raise by rememberUpdatedState(onLift)
    val lock by rememberUpdatedState(onLock)
    val cancel by rememberUpdatedState(onCancel)
    val release by rememberUpdatedState(onRelease)
    val glass by animateFloatAsState(
        if (recording) 0f else 1f,
        spring(dampingRatio = 0.9f, stiffness = Spring.StiffnessMedium),
        label = "glass",
    )
    val grow by animateFloatAsState(
        if (recording) 1f else 0.3f,
        spring(dampingRatio = 0.6f, stiffness = Spring.StiffnessMedium),
        label = "blob",
    )
    // The touch target stays put and the picture moves inside it. A node that follows the
    // finger reports pointer positions in its own moved coordinates, so the finger never gets
    // far from it and no threshold is ever crossed; iOS tracks the drag in global space for
    // the same reason.
    Box(
        Modifier
            .size(44.dp)
            .semantics { contentDescription = "Hold to record a voice message" }
            .pointerInput(rtl) {
                awaitEachGesture {
                    val down = awaitFirstDown()
                    down.consume()
                    val started = press()
                    var cancelled = false
                    var locked = false
                    do {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        change.consume()
                        if (!started || cancelled || locked) continue
                        val dx = change.position.x - down.position.x
                        val toStart = (if (rtl) dx else -dx).coerceAtLeast(0f)
                        val up = (down.position.y - change.position.y).coerceAtLeast(0f)
                        // Cancel wins a diagonal drag: throwing the recording away is the one
                        // of the two that cannot be undone from the next screen.
                        when {
                            toStart > CancelSlide.toPx() -> {
                                cancelled = true
                                cancel()
                            }
                            up > LockSlide.toPx() -> {
                                locked = true
                                lock()
                            }
                            else -> {
                                move(toStart)
                                raise(up)
                            }
                        }
                    } while (change.pressed)
                    // A locked recording keeps going once the finger leaves.
                    if (started && !cancelled && !locked) release()
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        // Only the backing changes when recording starts: the glass circle fades out and the
        // listening blob swells in its place, well past the button, as it does on iOS.
        Box(
            Modifier.graphicsLayer {
                translationX = if (rtl) slide else -slide
                translationY = -lift
            },
            contentAlignment = Alignment.Center,
        ) {
            Box(Modifier.size(44.dp).graphicsLayer { alpha = glass }.appGlass())
            if (recording || grow > 0.31f) {
                VoiceBlob(
                    level,
                    Modifier
                        .wrapContentSize(unbounded = true)
                        .size(BlobSize)
                        .graphicsLayer { scaleX = grow; scaleY = grow; alpha = 1f - glass },
                )
            }
            Icon(
                Icons.Rounded.Mic,
                null,
                Modifier.size(if (recording) 24.dp else 20.dp),
                tint = if (recording) Color.White else LocalContentColor.current,
            )
        }
    }
    if (recording) LockHint(progress = (lift / with(LocalDensity.current) { LockSlide.toPx() }).coerceIn(0f, 1f))
}

/**
 * iOS's lock pip: it floats above the mic while a finger is recording and says, without words,
 * that sliding up lets go. It closes its shackle as the finger gets there.
 */
@Composable
private fun LockHint(progress: Float) {
    Column(
        Modifier
            .offset(y = -96.dp)
            .graphicsLayer { translationY = -progress * 16.dp.toPx() }
            .width(40.dp)
            .appGlass()
            .padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Icon(
            if (progress > 0.95f) Icons.Rounded.Lock else Icons.Rounded.LockOpen,
            "Slide up to lock the recording",
            Modifier.size(18.dp),
            tint = LocalContentColor.current.copy(alpha = 0.7f),
        )
        Icon(
            Icons.Rounded.KeyboardArrowUp,
            null,
            Modifier.size(14.dp).graphicsLayer { alpha = 1f - progress },
            tint = LocalContentColor.current.copy(alpha = 0.7f),
        )
    }
}

/**
 * In the field's place once the recording is locked: throw it away on the left, the running
 * time, and the voice itself as it arrives. No "slide to cancel" — the finger has gone.
 */
@Composable
private fun LockedRecordingBar(
    elapsedMs: Long,
    levels: List<Float>,
    onDiscard: () -> Unit,
    modifier: Modifier,
) {
    Row(
        modifier
            .height(FIELD_HEIGHT.dp)
            .appGlass(shape = FieldShape)
            .padding(horizontal = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            Icons.Outlined.Delete,
            "Discard recording",
            Modifier.size(30.dp).clip(CircleShape).clickable(onClick = onDiscard).padding(6.dp),
            tint = Color(0xFFFF3B30),
        )
        RecordingTime(elapsedMs)
        Waveform(
            liveSamples(levels),
            progress = 1f,
            color = WaveColor,
            modifier = Modifier.weight(1f).height(26.dp),
        )
    }
}

/**
 * The newest levels, left-padded so the bars arrive from the end and scroll away. Stretched the
 * way iOS stretches them, so ordinary speech fills the height instead of hugging the floor.
 */
private fun liveSamples(levels: List<Float>, count: Int = 32): List<Float> {
    val tail = levels.takeLast(count).map { ((it - 0.2f) / 0.55f).coerceIn(0.12f, 1f) }
    return List(count - tail.size) { 0.12f } + tail
}

/** iOS's recording clock: seconds large, tenths small and dim so the fast digit does not flicker. */
@Composable
private fun RecordingTime(elapsedMs: Long) {
    // iOS's dot: solid, with a soft halo swelling out of it and fading, rather than a blink.
    val halo by rememberInfiniteTransition(label = "rec").animateFloat(
        0f,
        1f,
        infiniteRepeatable(tween(900, easing = EaseOut)),
        label = "halo",
    )
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(8.dp)) {
            Box(
                Modifier
                    .matchParentSize()
                    .graphicsLayer {
                        val scale = 0.8f + 1.4f * halo
                        scaleX = scale
                        scaleY = scale
                        alpha = 1f - halo
                    }
                    .background(Color(0xFFFF3B30).copy(alpha = 0.35f), CircleShape),
            )
            Box(Modifier.matchParentSize().background(Color(0xFFFF3B30), CircleShape))
        }
        Row(verticalAlignment = Alignment.Bottom) {
            // The whole seconds roll, as iOS's numericText does; the tenths just change, so the
            // fast digit doesn't flicker.
            RollingDigits(
                voiceTime(elapsedMs),
                MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold, fontFeatureSettings = "tnum"),
            )
            Text(
                ",${(elapsedMs / 100) % 10}",
                style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                color = LocalContentColor.current.copy(alpha = 0.6f),
            )
        }
    }
}

/**
 * Text whose changed characters roll up into place, as SwiftUI's `.numericText()`: only the
 * digit that changed moves. Keyed from the end, so a new minute digit doesn't shift the seconds.
 */
@Composable
private fun RollingDigits(text: String, style: TextStyle) {
    Row {
        text.forEachIndexed { index, char ->
            key(text.length - index) {
                AnimatedContent(
                    char,
                    transitionSpec = {
                        (slideInVertically(DigitRoll) { it / 2 } + fadeIn(DigitFade)) togetherWith
                            (slideOutVertically(DigitRoll) { -it / 2 } + fadeOut(DigitFade)) using
                            SizeTransform(clip = false)
                    },
                    label = "digit",
                ) { Text(it.toString(), style = style) }
            }
        }
    }
}

/** iOS's `.snappy(duration: 0.25)`. */
private val DigitRoll = spring(dampingRatio = 0.85f, stiffness = 900f, visibilityThreshold = IntOffset.VisibilityThreshold)
private val DigitFade = tween<Float>(180)

/**
 * The send button while a locked recording runs: it breathes with the voice, so the bar is
 * visibly still listening even though nothing is being held.
 */
@Composable
private fun LockedSendButton(level: Float, onClick: () -> Unit) {
    Box(Modifier.size(44.dp), contentAlignment = Alignment.Center) {
        VoiceBlob(level, Modifier.wrapContentSize(unbounded = true).size(120.dp), showsCore = false)
        Box(
            Modifier
                .size(44.dp)
                .clip(CircleShape)
                .background(Brush.linearGradient(listOf(Color(0.68f, 0.45f, 1f), Color(0.47f, 0.22f, 0.96f))))
                .border(0.5.dp, Color.White.copy(alpha = 0.25f), CircleShape)
                .clickable(onClick = onClick),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Rounded.ArrowUpward, "Send recording", Modifier.size(20.dp), tint = Color.White)
        }
    }
}

/** In the field's place while recording: a blinking dot, the time, and "slide to cancel". */
@Composable
private fun RecordingBar(elapsedMs: Long, levels: List<Float>, slide: Float, modifier: Modifier) {
    val cancelAt = with(LocalDensity.current) { CancelSlide.toPx() }
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    Row(
        modifier
            .height(FIELD_HEIGHT.dp)
            .appGlass(shape = FieldShape)
            .padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RecordingTime(elapsedMs)
        // The voice arriving, between the clock and the way out: the same bars the bubble will keep.
        Waveform(
            liveSamples(levels, count = 18),
            progress = 1f,
            color = WaveColor,
            modifier = Modifier
                .weight(1f)
                .height(26.dp)
                .graphicsLayer { alpha = 1f - (slide / cancelAt).coerceIn(0f, 1f) },
        )
        Row(
            Modifier.graphicsLayer {
                translationX = (if (rtl) slide else -slide) * 0.5f
                alpha = 1f - (slide / cancelAt).coerceIn(0f, 1f)
            },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, null, Modifier.size(18.dp), tint = LocalContentColor.current.copy(alpha = 0.6f))
            Text("Slide to cancel", color = LocalContentColor.current.copy(alpha = 0.6f), style = MaterialTheme.typography.bodyMedium, maxLines = 1)
        }
    }
}

@Composable
private fun RoundButton(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, onClick: () -> Unit) {
    Box(
        Modifier
            .size(44.dp)
            .appGlass()
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, label, Modifier.size(20.dp))
    }
}

@Composable
private fun MessageField(
    draft: String,
    onDraftChange: (String) -> Unit,
    hasText: Boolean,
    onSend: () -> Unit,
    attachments: List<PendingAttachment>,
    onRemoveAttachment: (PendingAttachment) -> Unit,
    placeholder: String,
    focusRequester: FocusRequester,
    modifier: Modifier,
) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    // Focus shows as a breath, not a colour: the field sits over every bubble colour there is.
    val scale by animateFloatAsState(
        if (focused) 1f else 0.985f,
        spring(dampingRatio = 1f, stiffness = Spring.StiffnessMediumLow),
        label = "field focus",
    )
    val inset = ((FIELD_HEIGHT - 32) / 2).dp

    // The last list shown, so the strip keeps its thumbnails while it folds away.
    var shownAttachments by remember { mutableStateOf(attachments) }
    if (attachments.isNotEmpty()) shownAttachments = attachments

    Column(
        modifier
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .appGlass(shape = FieldShape),
    ) {
    AnimatedVisibility(attachments.isNotEmpty(), enter = expandVertically(SnappySpring) + fadeIn(), exit = shrinkVertically(SnappySpring) + fadeOut()) {
        AttachmentStrip(shownAttachments, onRemoveAttachment)
    }
    Row(
        Modifier
            .heightIn(min = FIELD_HEIGHT.dp)
            .padding(start = 14.dp, end = inset),
        verticalAlignment = Alignment.Bottom,
    ) {
        Box(Modifier.weight(1f).padding(top = 11.dp, bottom = 11.dp, end = 8.dp), contentAlignment = Alignment.CenterStart) {
            BasicTextField(
                value = draft,
                onValueChange = onDraftChange,
                modifier = Modifier.fillMaxWidth().focusRequester(focusRequester),
                maxLines = 5,
                textStyle = LocalTextStyle.current.copy(color = LocalContentColor.current),
                cursorBrush = SolidColor(LocalContentColor.current),
                interactionSource = interaction,
            )
            if (draft.isEmpty()) {
                Text(placeholder, color = LocalContentColor.current.copy(alpha = 0.6f))
            }
        }
        AnimatedVisibility(
            hasText,
            Modifier.padding(bottom = inset),
            enter = scaleIn(SwapSpring, initialScale = 0.2f) + fadeIn(SwapSpring) + expandHorizontally(SwapSizeSpring, clip = false),
            exit = scaleOut(SwapSpring, targetScale = 0.2f) + fadeOut(SwapSpring) + shrinkHorizontally(SwapSizeSpring, clip = false),
        ) {
            SendButton(onSend)
        }
    }
    }
}

/** What waits to go out with the text, as Slack's composer shows it: a row of thumbnails, each with ✕. */
@Composable
private fun AttachmentStrip(attachments: List<PendingAttachment>, onRemove: (PendingAttachment) -> Unit) {
    LazyRow(
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(start = 10.dp, end = 10.dp, top = 12.dp, bottom = 2.dp),
    ) {
        itemsIndexed(attachments, key = { index, item -> "$index$item" }) { _, item ->
            Box {
                AttachmentThumb(
                    item,
                    Modifier
                        .width(if (item is PendingAttachment.Voice) 176.dp else 58.dp)
                        .height(58.dp)
                        .clip(RoundedCornerShape(12.dp)),
                )
                Box(
                    Modifier
                        .align(Alignment.TopEnd)
                        .offset(x = 5.dp, y = (-5).dp)
                        .size(22.dp)
                        .background(Color.Black.copy(alpha = 0.7f), CircleShape)
                        .border(1.dp, Color.White, CircleShape)
                        .clickable(onClickLabel = "Remove") { onRemove(item) },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Rounded.Close, "Remove", Modifier.size(13.dp), tint = Color.White)
                }
            }
        }
    }
}

@Composable
private fun AttachmentThumb(item: PendingAttachment, modifier: Modifier) {
    when (item) {
        is PendingAttachment.Photo -> {
            val res = item.model as? Int
            if (res != null) {
                Image(painterResource(res), null, modifier, contentScale = ContentScale.Crop)
            } else {
                AsyncImage(item.model, null, modifier, contentScale = ContentScale.Crop)
            }
        }
        is PendingAttachment.Video -> Box(modifier.background(Color.Black), contentAlignment = Alignment.Center) {
            val poster by rememberVideoThumbnail(item.video.uri.toString())
            poster?.let { Image(it.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) }
            Icon(Icons.Rounded.PlayCircle, null, Modifier.size(22.dp), tint = Color.White)
        }
        is PendingAttachment.Document -> Box(
            modifier.background(LocalContentColor.current.copy(alpha = 0.12f)),
            contentAlignment = Alignment.Center,
        ) { FileTypeIcon(item.file.name) }
        // The bubble's own player, small: play, waveform and length; its ✕ is the strip's.
        is PendingAttachment.Voice -> Box(
            modifier.background(LocalContentColor.current.copy(alpha = 0.12f)).padding(horizontal = 10.dp),
            contentAlignment = Alignment.CenterStart,
        ) {
            val ink = LocalContentColor.current
            VoiceCard(item.note, ink, ink.copy(alpha = 0.85f), Color.Black, compact = true)
        }
    }
}

/** The one coloured thing in the composer. */
@Composable
private fun SendButton(onClick: () -> Unit) {
    Box(
        Modifier
            .size(32.dp)
            .clip(CircleShape)
            .background(
                Brush.linearGradient(listOf(Color(0.68f, 0.45f, 1f), Color(0.47f, 0.22f, 0.96f))),
            )
            .border(0.5.dp, Color.White.copy(alpha = 0.25f), CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(Icons.Rounded.ArrowUpward, "Send", Modifier.size(16.dp), tint = Color.White)
    }
}

/** What you are replying to, in the composer's own neutral colours. */
@Composable
private fun ReplyPreviewBar(message: Message, contactName: String, editing: Boolean, onCancel: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .appGlass(shape = RoundedCornerShape(18.dp))
            .padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            if (editing) Icons.Rounded.Edit else Icons.AutoMirrored.Rounded.Reply,
            null,
            Modifier.size(20.dp),
            tint = LocalContentColor.current.copy(alpha = 0.6f),
        )
        Row(
            Modifier.weight(1f).height(IntrinsicSize.Min),
            horizontalArrangement = Arrangement.spacedBy(9.dp),
        ) {
            Box(
                Modifier
                    .width(3.dp)
                    .fillMaxHeight()
                    .background(LocalContentColor.current.copy(alpha = 0.6f), CircleShape),
            )
            Column {
                Text(
                    if (editing) "Edit message" else "Reply to ${message.senderName(contactName)}",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    message.previewText,
                    style = MaterialTheme.typography.bodySmall,
                    color = LocalContentColor.current.copy(alpha = 0.6f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Icon(
            Icons.Rounded.Close,
            if (editing) "Cancel edit" else "Cancel reply",
            Modifier.size(30.dp).clickable(onClick = onCancel).padding(7.dp),
            tint = LocalContentColor.current.copy(alpha = 0.6f),
        )
    }
}
