package com.labayhhealthcare.nativechat.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import com.labayhhealthcare.nativechat.ui.AppSheet
import kotlinx.coroutines.launch

private val Hues = (0..6).map { Color.hsv(it * 60f, 1f, 1f) }

/**
 * Any colour: saturation across and brightness down a square, hue on a bar under it. Closing the
 * sheet any way (Done, a swipe, back) reports the colour it shows.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ColorPickerSheet(title: String, initial: Color, onClose: (Color) -> Unit) {
    val start = remember { FloatArray(3).also { android.graphics.Color.colorToHSV(initial.toArgb(), it) } }
    var hue by remember { mutableFloatStateOf(start[0]) }
    var saturation by remember { mutableFloatStateOf(start[1]) }
    var brightness by remember { mutableFloatStateOf(start[2]) }
    val color = Color.hsv(hue, saturation, brightness)
    val sheet = rememberModalBottomSheetState()
    val scope = rememberCoroutineScope()

    AppSheet(onDismissRequest = { onClose(Color.hsv(hue, saturation, brightness)) }, sheetState = sheet) {
        Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(40.dp).background(color, CircleShape))
            Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Text(
                    String.format("#%06X", color.toArgb() and 0xFFFFFF),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            TextButton(onClick = {
                scope.launch { sheet.hide() }.invokeOnCompletion { onClose(Color.hsv(hue, saturation, brightness)) }
            }) { Text("Done") }
        }
        Column(Modifier.padding(top = 8.dp, bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(20.dp)) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .aspectRatio(1.4f)
                    .clip(RoundedCornerShape(16.dp))
                    .background(Brush.horizontalGradient(listOf(Color.White, Color.hsv(hue, 1f, 1f))))
                    .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black)))
                    .pointerInput(Unit) { track { x, y -> saturation = x; brightness = 1f - y } },
            ) { Thumb(saturation, 1f - brightness, color) }
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(28.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Brush.horizontalGradient(Hues))
                    .pointerInput(Unit) { track { x, _ -> hue = x * 360f } },
            ) { Thumb(hue / 360f, 0.5f, Color.hsv(hue, 1f, 1f)) }
            Spacer(Modifier.height(0.dp))
        }
    }
}

/** A white ring at a fraction of its parent, filled with the colour under it. */
@Composable
private fun Thumb(x: Float, y: Float, color: Color) = BoxWithConstraints(Modifier.fillMaxSize()) {
    Box(
        Modifier
            .offset(maxWidth * x - 13.dp, maxHeight * y - 13.dp)
            .size(26.dp)
            .border(3.dp, Color.White, CircleShape)
            .padding(3.dp)
            .background(color, CircleShape),
    )
}

/** Every touch and drag, as fractions of the area; taken here, so the sheet does not drag with it. */
private suspend fun PointerInputScope.track(onMove: (Float, Float) -> Unit) = awaitEachGesture {
    fun report(at: Offset) = onMove((at.x / size.width).coerceIn(0f, 1f), (at.y / size.height).coerceIn(0f, 1f))
    val down = awaitFirstDown()
    report(down.position)
    down.consume()
    drag(down.id) {
        report(it.position)
        it.consume()
    }
}
