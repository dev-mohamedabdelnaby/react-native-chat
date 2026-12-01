package com.labayhhealthcare.nativechat.chat

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

/**
 * One message. Draws its own background, reply quote, body, footer and reactions; the list only
 * places it and decides the gap above it.
 */
@Composable
internal fun ChatBubble(
  message: ChatMessage,
  /** The last of its group: the only one that shows the time. */
  endsGroup: Boolean,
  onAction: (ChatAction) -> Unit,
) {
  val mine = message.mine
  Column(
    horizontalAlignment = if (mine) Alignment.End else Alignment.Start,
    verticalArrangement = Arrangement.spacedBy(4.dp),
  ) {
    Column(
      horizontalAlignment = if (mine) Alignment.End else Alignment.Start,
      verticalArrangement = Arrangement.spacedBy(6.dp),
      modifier = Modifier
        .clip(RoundedCornerShape(ChatTheme.bubbleRadius))
        .background(ChatTheme.bubbleBackground(mine))
        .padding(horizontal = 12.dp, vertical = 8.dp),
    ) {
      message.replyTo?.let { Quote(it, mine) { onAction(ChatAction.JumpTo(it.id)) } }
      Body(message, onAction)
      if (endsGroup) Footer(message, mine)
    }
    if (message.reactions.isNotEmpty()) Reactions(message, onAction)
  }
}

@Composable
private fun Body(message: ChatMessage, onAction: (ChatAction) -> Unit) {
  val mine = message.mine
  val color = ChatTheme.bubbleForeground(mine)
  when (val payload = message.payload) {
    is ChatMessage.Payload.Text ->
      Text(payload.text, style = MaterialTheme.typography.bodyMedium, color = color)

    is ChatMessage.Payload.Image -> Media(message, payload.uri, 1f, payload.caption, null, onAction)

    is ChatMessage.Payload.Video -> Media(
      message, payload.poster ?: payload.uri, 1f, payload.caption,
      { PlayBadge(payload.duration) }, onAction,
    )

    // Phase 1 draws the first item with a count; the mosaic comes with albums in Phase 4.
    is ChatMessage.Payload.Album -> Media(
      message, payload.items.first().uri, 1f, payload.caption,
      { CountBadge(payload.items.size) }, onAction,
    )

    is ChatMessage.Payload.Voice ->
      VoiceBubbleBody(payload.duration, payload.waveform, payload.played, mine)

    is ChatMessage.Payload.File -> FileBubbleBody(payload.name, payload.size, mine)

    is ChatMessage.Payload.Card -> CardBubbleBody(payload, mine) {
      onAction(ChatAction.Card(message.id, it))
    }

    is ChatMessage.Payload.Deleted -> DeletedBubbleBody(payload.text, mine)

    // Separators never reach a bubble; the list draws them itself.
    is ChatMessage.Payload.Day, is ChatMessage.Payload.System -> Unit
  }
}

@Composable
private fun Media(
  message: ChatMessage,
  uri: String,
  aspect: Float,
  caption: String?,
  overlay: @Composable (() -> Unit)?,
  onAction: (ChatAction) -> Unit,
) {
  Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
    MediaThumb(
      uri = uri,
      aspect = aspect,
      progress = message.progress,
      overlay = overlay,
      onTap = { onAction(ChatAction.OpenMedia(message.id)) },
      onRetry = { onAction(ChatAction.Retry(message.id)) },
    )
    if (!caption.isNullOrEmpty()) {
      Text(
        caption,
        style = MaterialTheme.typography.bodyMedium,
        color = ChatTheme.bubbleForeground(message.mine),
      )
    }
  }
}

@Composable
private fun Quote(reply: ReplyRef, mine: Boolean, onTap: () -> Unit) {
  Row(
    horizontalArrangement = Arrangement.spacedBy(8.dp),
    modifier = Modifier.height(IntrinsicSize.Min).clickable(onClick = onTap),
  ) {
    Box(
      Modifier
        .width(3.dp)
        .fillMaxHeight()
        .clip(RoundedCornerShape(2.dp))
        .background(ChatTheme.bubbleForeground(mine).copy(alpha = 0.6f)),
    )
    Column {
      reply.senderLabel?.let {
        Text(
          it,
          style = MaterialTheme.typography.labelMedium,
          fontWeight = FontWeight.Bold,
          color = ChatTheme.bubbleForeground(mine),
        )
      }
      Text(
        reply.preview,
        style = MaterialTheme.typography.labelMedium,
        maxLines = 1,
        color = ChatTheme.secondaryForeground(mine),
      )
    }
  }
}

@Composable
private fun Footer(message: ChatMessage, mine: Boolean) {
  Row(
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(3.dp),
  ) {
    if (message.edited) {
      Text("edited", style = MaterialTheme.typography.labelSmall, color = ChatTheme.secondaryForeground(mine))
    }
    Text(
      message.at.chatClock(),
      style = MaterialTheme.typography.labelSmall,
      color = ChatTheme.secondaryForeground(mine),
    )
    if (mine && message.receipt != null) ReceiptTicks(message.receipt, mine)
  }
}

@Composable
private fun ReceiptTicks(receipt: Receipt, mine: Boolean) {
  val tint = ChatTheme.secondaryForeground(mine)
  val size = Modifier.size(14.dp)
  when (receipt) {
    Receipt.SENDING -> Icon(Icons.Filled.AccessTime, "Sending", size, tint)
    Receipt.SENT -> Icon(Icons.Filled.Check, "Sent", size, tint)
    Receipt.DELIVERED -> Icon(Icons.Filled.DoneAll, "Delivered", size, tint)
    Receipt.READ -> Icon(Icons.Filled.DoneAll, "Read", size, MaterialTheme.colorScheme.inversePrimary)
    Receipt.FAILED -> Icon(Icons.Filled.ErrorOutline, "Failed", size, MaterialTheme.colorScheme.error)
  }
}

@Composable
private fun Reactions(message: ChatMessage, onAction: (ChatAction) -> Unit) {
  Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
    message.reactions.forEach { reaction ->
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        modifier = Modifier
          .clip(CircleShape)
          .background(
            if (reaction.mine) MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)
            else MaterialTheme.colorScheme.surfaceVariant,
          )
          .clickable { onAction(ChatAction.React(message.id, reaction.emoji)) }
          .padding(horizontal = 7.dp, vertical = 3.dp),
      ) {
        Text(reaction.emoji, style = MaterialTheme.typography.labelMedium)
        if (reaction.count > 1) {
          Text("${reaction.count}", style = MaterialTheme.typography.labelSmall)
        }
      }
    }
  }
}

@Composable
private fun PlayBadge(duration: Double) {
  Row(
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(4.dp),
    modifier = Modifier
      .clip(CircleShape)
      .background(Color.Black.copy(alpha = 0.55f))
      .padding(horizontal = 7.dp, vertical = 3.dp),
  ) {
    Icon(Icons.Filled.PlayArrow, null, Modifier.size(12.dp), Color.White)
    Text(duration.asDurationLabel(), style = MaterialTheme.typography.labelSmall, color = Color.White)
  }
}

@Composable
private fun CountBadge(count: Int) {
  Text(
    "$count",
    style = MaterialTheme.typography.labelSmall,
    fontWeight = FontWeight.Bold,
    color = Color.White,
    modifier = Modifier
      .clip(CircleShape)
      .background(Color.Black.copy(alpha = 0.55f))
      .padding(horizontal = 7.dp, vertical = 3.dp),
  )
}
