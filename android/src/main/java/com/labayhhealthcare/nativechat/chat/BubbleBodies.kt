package com.labayhhealthcare.nativechat.chat

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImagePainter
import coil3.compose.rememberAsyncImagePainter

/** A photo or a video poster inside a bubble. Coil handles the fetch and the memory/disk cache. */
@Composable
internal fun MediaThumb(
  uri: String,
  /** Width over height. */
  aspect: Float,
  progress: Double?,
  overlay: @Composable (() -> Unit)?,
  onTap: () -> Unit,
  onRetry: () -> Unit,
) {
  val width = 216.dp
  val height = (216f / aspect).dp
  val painter = rememberAsyncImagePainter(uri)
  val state by painter.state.collectAsState()

  Box(
    modifier = Modifier
      .width(width)
      .height(height)
      .clip(RoundedCornerShape(12.dp))
      .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f))
      .clickable(onClick = onTap),
    contentAlignment = Alignment.Center,
  ) {
    when (state) {
      // A URL that never loads must offer a way out. A bare spinner here reads as a hang.
      is AsyncImagePainter.State.Error -> TextButton(onClick = onRetry) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
          Icon(Icons.Filled.Refresh, contentDescription = null)
          Text("Retry", style = MaterialTheme.typography.labelMedium)
        }
      }
      is AsyncImagePainter.State.Success -> Image(
        painter = painter,
        contentDescription = null,
        contentScale = ContentScale.Crop,
        modifier = Modifier.fillMaxWidth().height(height),
      )
      else -> CircularProgressIndicator(modifier = Modifier.size(28.dp))
    }

    if (progress != null) UploadRing(progress)
    if (overlay != null) Box(Modifier.align(Alignment.BottomStart).padding(6.dp)) { overlay() }
  }
}

/** The cancellable progress ring Telegram draws over a sending photo. */
@Composable
internal fun UploadRing(progress: Double) {
  Box(
    modifier = Modifier
      .size(46.dp)
      .clip(CircleShape)
      .background(Color.Black.copy(alpha = 0.45f))
      .semantics { contentDescription = "Sending, ${(progress * 100).toInt()} percent. Tap to cancel." },
    contentAlignment = Alignment.Center,
  ) {
    CircularProgressIndicator(
      progress = { progress.coerceIn(0.02, 1.0).toFloat() },
      modifier = Modifier.size(38.dp),
      color = Color.White,
      strokeWidth = 2.5.dp,
    )
    Icon(Icons.Filled.Close, contentDescription = null, tint = Color.White, modifier = Modifier.size(14.dp))
  }
}

/** A voice note. Phase 1 draws it; playback and seeking land in Phase 2. */
@Composable
internal fun VoiceBubbleBody(duration: Double, waveform: List<Double>, played: Boolean, mine: Boolean) {
  Row(
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(10.dp),
    modifier = Modifier.widthIn(min = 160.dp),
  ) {
    Box(
      modifier = Modifier
        .size(34.dp)
        .clip(CircleShape)
        .background(if (mine) Color.White.copy(alpha = 0.22f) else MaterialTheme.colorScheme.primary),
      contentAlignment = Alignment.Center,
    ) {
      Icon(Icons.Filled.PlayArrow, contentDescription = "Play", tint = Color.White, modifier = Modifier.size(18.dp))
    }
    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
      Waveform(waveform, mine)
      Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        Text(
          duration.asDurationLabel(),
          style = MaterialTheme.typography.labelSmall,
          color = ChatTheme.secondaryForeground(mine),
        )
        if (!played) {
          Box(Modifier.size(5.dp).clip(CircleShape).background(ChatTheme.secondaryForeground(mine)))
        }
      }
    }
  }
}

/**
 * The amplitude bars. An empty list draws a flat line rather than nothing, so a voice note whose
 * waveform the app could not compute still looks like a voice note.
 */
@Composable
internal fun Waveform(bars: List<Double>, mine: Boolean) {
  val values = if (bars.isEmpty()) List(28) { 0.15 } else bars
  val color = if (mine) Color.White.copy(alpha = 0.85f) else MaterialTheme.colorScheme.primary
  Row(
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(2.dp),
    modifier = Modifier.height(22.dp),
  ) {
    values.take(48).forEach { value ->
      Box(
        Modifier
          .width(2.5.dp)
          .height((value.coerceIn(0.0, 1.0) * 22).dp.coerceAtLeast(3.dp))
          .clip(RoundedCornerShape(2.dp))
          .background(color),
      )
    }
  }
}

@Composable
internal fun FileBubbleBody(name: String, size: Double, mine: Boolean) {
  Row(
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(10.dp),
    modifier = Modifier.widthIn(min = 150.dp),
  ) {
    Box(
      modifier = Modifier
        .size(36.dp)
        .clip(CircleShape)
        .background(if (mine) Color.White.copy(alpha = 0.22f) else MaterialTheme.colorScheme.primary),
      contentAlignment = Alignment.Center,
    ) {
      Icon(Icons.Filled.Description, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
    }
    Column {
      Text(name, style = MaterialTheme.typography.bodyMedium, maxLines = 1)
      Text(size.asByteLabel(), style = MaterialTheme.typography.labelSmall, color = ChatTheme.secondaryForeground(mine))
    }
  }
}

/** An app-specific message drawn from data. Keeps the library free of any one app's domain. */
@Composable
internal fun CardBubbleBody(
  card: ChatMessage.Payload.Card,
  mine: Boolean,
  onAction: (String) -> Unit,
) {
  Column(
    verticalArrangement = Arrangement.spacedBy(8.dp),
    modifier = Modifier.widthIn(min = 190.dp),
  ) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
      if (card.icon != null) {
        Icon(
          imageVector = cardIcon(card.icon),
          contentDescription = null,
          tint = if (mine) Color.White else ChatTheme.toneColor(card.tone),
          modifier = Modifier.size(18.dp),
        )
      }
      Text(card.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
    }
    card.lines.forEach {
      Text(it, style = MaterialTheme.typography.bodySmall, color = ChatTheme.secondaryForeground(mine))
    }
    if (card.actions.isNotEmpty()) {
      HorizontalDivider(color = ChatTheme.secondaryForeground(mine).copy(alpha = 0.35f))
      card.actions.forEach { action ->
        TextButton(onClick = { onAction(action.id) }, modifier = Modifier.fillMaxWidth()) {
          Text(
            action.label,
            // On the sender's own bubble the primary colour IS the background, so an
            // accent-coloured button would be invisible.
            color = cardActionColor(action.style, mine),
            fontWeight = if (action.style == ActionStyle.PRIMARY) FontWeight.SemiBold else FontWeight.Normal,
          )
        }
      }
    }
  }
}

@Composable
private fun cardActionColor(style: ActionStyle, mine: Boolean): Color = when {
  !mine && style == ActionStyle.DANGER -> MaterialTheme.colorScheme.error
  !mine -> MaterialTheme.colorScheme.primary
  style == ActionStyle.DANGER -> Color(0xFFFFC2BA)
  else -> Color.White
}

@Composable
internal fun DeletedBubbleBody(text: String, mine: Boolean) {
  Text(
    text.ifEmpty { "This message was deleted" },
    style = MaterialTheme.typography.bodyMedium,
    fontStyle = FontStyle.Italic,
    color = ChatTheme.secondaryForeground(mine),
  )
}
