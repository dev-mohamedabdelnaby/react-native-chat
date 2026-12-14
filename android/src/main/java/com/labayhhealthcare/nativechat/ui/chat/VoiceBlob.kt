package com.labayhhealthcare.nativechat.ui.chat

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.lerp
import androidx.compose.runtime.withFrameNanos
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * iOS's `VoiceBlobView`: soft organic blobs that keep wobbling while you are silent and swell
 * with your voice, around a solid core. It is what makes the mic look like it is listening.
 *
 * Give it a box about 150.dp across; the drawing is sized from that, so the blobs spill well
 * past the 44.dp button they sit behind, as they do on iOS.
 */
@Composable
internal fun VoiceBlob(
    level: Float,
    modifier: Modifier = Modifier,
    color: Color = Color(0.58f, 0.3f, 0.98f),
    showsCore: Boolean = true,
) {
    val target by rememberUpdatedState(level)
    var smoothed by remember { mutableFloatStateOf(0f) }
    var time by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(Unit) {
        val start = withFrameNanos { it }
        while (true) {
            withFrameNanos { now ->
                time = (now - start) / 1_000_000_000f
                // Rises quickly and falls slowly: that lag is what reads as listening.
                smoothed += (target - smoothed) * if (target > smoothed) 0.3f else 0.06f
            }
        }
    }

    Canvas(modifier) {
        val loud = smoothed
        val now = time
        val center = Offset(size.width / 2, size.height / 2)
        val unit = min(size.width, size.height) / 150f

        drawPath(
            blob(center, 46f * unit * (1 + loud * 0.55f), 0.06f + loud * 0.12f, now, 0f),
            color.copy(alpha = 0.22f),
        )
        // The middle blob turns the other way, so the two never beat together.
        drawPath(
            blob(center, 40f * unit * (1 + loud * 0.32f), 0.045f + loud * 0.08f, -now * 1.2f, 2.4f),
            color.copy(alpha = 0.35f),
        )
        if (showsCore) {
            val radius = 33f * unit * (1 + loud * 0.08f)
            drawCircle(
                Brush.linearGradient(
                    listOf(lerp(color, Color.White, 0.2f), color),
                    start = Offset(center.x - radius, center.y - radius),
                    end = Offset(center.x + radius, center.y + radius),
                ),
                radius = radius,
                center = center,
            )
        }
    }
}

/** A closed wobbly circle made of a few sine waves travelling around it. */
private fun blob(center: Offset, radius: Float, wobble: Float, time: Float, seed: Float): Path {
    val path = Path()
    val steps = 96
    for (step in 0..steps) {
        val angle = step.toFloat() / steps * 2f * PI.toFloat()
        val wave = sin(3 * angle + time * 1.7f + seed) * 0.5f +
            sin(5 * angle - time * 2.3f + seed * 1.3f) * 0.3f +
            sin(2 * angle + time * 1.1f + seed * 0.7f) * 0.2f
        val distance = radius * (1 + wobble * wave)
        val x = center.x + distance * cos(angle)
        val y = center.y + distance * sin(angle)
        if (step == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    path.close()
    return path
}
