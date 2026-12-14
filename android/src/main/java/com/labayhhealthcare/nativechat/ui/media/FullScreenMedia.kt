package com.labayhhealthcare.nativechat.ui.media

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Constraints
import kotlin.math.roundToInt
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.util.lerp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlin.math.abs

/** iOS's `.spring(duration: 0.4, bounce: 0.12)`: a photo flying out of its tile. */
internal val HeroOpenSpring = spring<Float>(dampingRatio = 0.88f, stiffness = 247f)

/** iOS's `.spring(duration: 0.34, bounce: 0)`: and back into it. */
internal val HeroCloseSpring = spring<Float>(dampingRatio = 1f, stiffness = 341f)

/** The largest rect of [aspect] (width / height) that fits in [bounds], centred — iOS's `fittedRect`. */
internal fun fittedRect(aspect: Float, bounds: Rect): Rect {
    if (aspect <= 0f || bounds.width <= 0f || bounds.height <= 0f) return bounds
    var size = Size(bounds.width, bounds.width / aspect)
    if (size.height > bounds.height) size = Size(bounds.height * aspect, bounds.height)
    return Rect(Offset(bounds.center.x - size.width / 2, bounds.center.y - size.height / 2), size)
}

internal fun lerpRect(from: Rect, to: Rect, t: Float) = Rect(
    lerp(from.left, to.left, t),
    lerp(from.top, to.top, t),
    lerp(from.right, to.right, t),
    lerp(from.bottom, to.bottom, t),
)

/**
 * A window of its own over everything, sheets included, edge to edge: the full-screen media views
 * run their own hero animation, so the window neither dims nor animates.
 */
@Composable
internal fun FullScreenWindow(onDismissRequest: () -> Unit, content: @Composable () -> Unit) {
    Dialog(
        onDismissRequest = onDismissRequest,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        val window = (LocalView.current.parent as? DialogWindowProvider)?.window
        SideEffect {
            window?.setDimAmount(0f)
            window?.setWindowAnimations(0)
        }
        // Media is shown on black, as iOS's `.preferredColorScheme(.dark)`: Material's surfaces
        // follow, so the buttons and caption stay dark in a light app.
        val scheme = if (isSystemInDarkTheme()) MaterialTheme.colorScheme
        else darkColorScheme(primary = MaterialTheme.colorScheme.inversePrimary)
        MaterialTheme(colorScheme = scheme, content = content)
    }
}

/** Pinch and pan of one photo: up to 4×, double tap toggles 2.5×, as iOS's zoomable image. */
@Stable
internal class ZoomState(private val scope: CoroutineScope) {
    var scale by mutableFloatStateOf(1f)
        private set
    var offset by mutableStateOf(Offset.Zero)
        private set
    val isZoomed get() = scale > 1.01f
    private var size = IntSize.Zero

    internal fun transform(zoom: Float, pan: Offset, size: IntSize) {
        this.size = size
        scale = (scale * zoom).coerceIn(1f, 4f)
        offset = clamp(offset + pan)
    }

    private fun clamp(value: Offset): Offset {
        val maxX = size.width * (scale - 1f) / 2f
        val maxY = size.height * (scale - 1f) / 2f
        return Offset(value.x.coerceIn(-maxX, maxX), value.y.coerceIn(-maxY, maxY))
    }

    /** Double tap: back to fit, or 2.5× around the tapped point. */
    internal fun toggle(at: Offset, size: IntSize) {
        this.size = size
        val fromScale = scale
        val fromOffset = offset
        val toScale = if (isZoomed) 1f else 2.5f
        val center = Offset(size.width / 2f, size.height / 2f)
        val toOffset = if (toScale == 1f) Offset.Zero else (center - at) * (toScale - 1f)
        scope.launch {
            val t = Animatable(0f)
            t.animateTo(1f, spring(dampingRatio = 1f, stiffness = 341f)) {
                scale = lerp(fromScale, toScale, value)
                offset = Offset(lerp(fromOffset.x, toOffset.x, value), lerp(fromOffset.y, toOffset.y, value))
                offset = clamp(offset)
            }
        }
    }
}

@Composable
internal fun rememberZoomState(): ZoomState {
    val scope = rememberCoroutineScope()
    return androidx.compose.runtime.remember { ZoomState(scope) }
}

/**
 * The media views' gestures in one handler, so they never fight: two fingers or a zoomed photo
 * pinch and pan; otherwise a mostly vertical drag goes to [onDrag] (swipe to dismiss) and
 * anything else is left to whatever is underneath — a pager's swipe.
 */
internal fun Modifier.mediaGestures(
    zoom: ZoomState,
    onDrag: ((Float) -> Unit)? = null,
    onDragEnd: (() -> Unit)? = null,
): Modifier = this
    .pointerInput(zoom) {
        awaitEachGesture {
            awaitFirstDown(requireUnconsumed = false)
            var dragging = false
            var travelled = Offset.Zero
            do {
                val event = awaitPointerEvent()
                val fingers = event.changes.count { it.pressed }
                if (fingers > 1 || zoom.isZoomed) {
                    zoom.transform(event.calculateZoom(), event.calculatePan(), size)
                    event.changes.forEach { it.consume() }
                } else if (fingers == 1 && onDrag != null) {
                    val pan = event.calculatePan()
                    travelled += pan
                    if (!dragging && abs(travelled.y) > viewConfiguration.touchSlop && abs(travelled.y) > abs(travelled.x)) {
                        dragging = true
                        // The slop it took to tell the drag apart counts, so the photo stays under the finger.
                        onDrag(travelled.y - pan.y)
                    }
                    if (dragging) {
                        onDrag(pan.y)
                        event.changes.forEach { it.consume() }
                    }
                }
            } while (event.changes.any { it.pressed })
            if (dragging) onDragEnd?.invoke()
        }
    }
    .pointerInput(zoom) { detectTapGestures(onDoubleTap = { zoom.toggle(it, size) }) }
    .graphicsLayer {
        scaleX = zoom.scale
        scaleY = zoom.scale
        translationX = zoom.offset.x
        translationY = zoom.offset.y
    }

/**
 * Measured at exactly [rect]'s size and drawn at its place, in its parent's pixels. It takes the
 * whole parent and places with `place`, which never mirrors: a rect from the screen is a place
 * on the screen, in right-to-left as well.
 */
internal fun Modifier.placedAt(rect: androidx.compose.ui.geometry.Rect): Modifier = layout { measurable, constraints ->
    val width = rect.width.roundToInt().coerceAtLeast(1)
    val height = rect.height.roundToInt().coerceAtLeast(1)
    val placeable = measurable.measure(Constraints.fixed(width, height))
    layout(constraints.maxWidth, constraints.maxHeight) { placeable.place(rect.left.roundToInt(), rect.top.roundToInt()) }
}
