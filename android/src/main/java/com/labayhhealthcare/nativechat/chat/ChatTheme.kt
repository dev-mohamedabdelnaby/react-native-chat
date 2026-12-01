package com.labayhhealthcare.nativechat.chat

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import java.text.DateFormat
import java.util.Date

/**
 * Colours and metrics for the chat. Bubbles stay solid -- Material 3 containers here, Liquid Glass
 * on iOS -- because a message has to stay readable over any wallpaper.
 */
internal object ChatTheme {
  val bubbleRadius = 18.dp
  val tightGap = 2.dp
  val looseGap = 8.dp
  /** The share of the width a bubble may not cross. */
  const val BUBBLE_MAX_WIDTH_FRACTION = 0.78f
  /** Consecutive messages from the same side inside this window are one group (milliseconds). */
  const val GROUP_WINDOW_MS = 5 * 60 * 1000.0

  @Composable @ReadOnlyComposable
  fun bubbleBackground(mine: Boolean): Color =
    if (mine) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant

  @Composable @ReadOnlyComposable
  fun bubbleForeground(mine: Boolean): Color =
    if (mine) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant

  @Composable @ReadOnlyComposable
  fun secondaryForeground(mine: Boolean): Color = bubbleForeground(mine).copy(alpha = 0.7f)

  @Composable @ReadOnlyComposable
  fun toneColor(tone: Tone): Color = when (tone) {
    Tone.NEUTRAL -> MaterialTheme.colorScheme.onSurfaceVariant
    Tone.INFO -> MaterialTheme.colorScheme.primary
    Tone.WARNING -> MaterialTheme.colorScheme.tertiary
    Tone.DANGER -> MaterialTheme.colorScheme.error
  }
}

/** `HH:mm` in the user's locale, from milliseconds since the epoch. */
internal fun Double.chatClock(): String =
  DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(toLong()))

/** `m:ss`, as a media duration in seconds. */
internal fun Double.asDurationLabel(): String {
  val total = this.toInt()
  return "%d:%02d".format(total / 60, total % 60)
}

/** A short byte size: `820 KB`, `4.2 MB`. */
internal fun Double.asByteLabel(): String {
  val units = listOf("B", "KB", "MB", "GB")
  var value = maxOf(this, 0.0)
  var unit = 0
  while (value >= 1024 && unit < units.lastIndex) {
    value /= 1024
    unit++
  }
  return if (unit == 0) "%.0f %s".format(value, units[unit]) else "%.1f %s".format(value, units[unit])
}

/** Whether this row continues [previous]: same side, same sender, inside the group window. */
internal fun ChatMessage.continues(previous: ChatMessage?): Boolean {
  if (previous == null || previous.isSeparator || isSeparator) return false
  if (previous.mine != mine || previous.senderLabel != senderLabel) return false
  return at - previous.at <= ChatTheme.GROUP_WINDOW_MS
}
