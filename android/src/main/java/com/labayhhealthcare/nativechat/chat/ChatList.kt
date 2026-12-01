package com.labayhhealthcare.nativechat.chat

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.derivedStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

/**
 * The thread: separators, grouped bubbles, and a list that stays pinned to the newest row.
 *
 * Not reversed. A reversed list is the usual trick for chat, but it flips every row and fights
 * RTL, and it makes the delete animation harder to reason about.
 */
@Composable
internal fun ChatList(
  messages: List<ChatMessage>,
  modifier: Modifier = Modifier,
  onAction: (ChatAction) -> Unit,
) {
  val state = rememberLazyListState()
  val newestId = messages.lastOrNull()?.id

  LaunchedEffect(newestId) {
    if (messages.isNotEmpty()) state.animateScrollToItem(messages.lastIndex)
  }

  // Asking for older messages once, when the top of the loaded window is actually reached.
  val atTop by remember {
    derivedStateOf { state.firstVisibleItemIndex == 0 && messages.isNotEmpty() }
  }
  LaunchedEffect(atTop) { if (atTop) onAction(ChatAction.LoadMore) }

  BoxWithConstraints(modifier) {
    val sideGap = maxWidth * (1 - ChatTheme.BUBBLE_MAX_WIDTH_FRACTION)
    LazyColumn(
      state = state,
      modifier = Modifier.fillMaxWidth(),
      contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 10.dp, vertical = 8.dp),
    ) {
      // Keyed by id: list identity is what makes insert and delete animate.
      itemsIndexed(messages) { index, message ->
        val previous = messages.getOrNull(index - 1)
        val next = messages.getOrNull(index + 1)
        when (val payload = message.payload) {
          is ChatMessage.Payload.Day ->
            SeparatorPill(payload.label, strong = true, Modifier.padding(vertical = 8.dp))
          is ChatMessage.Payload.System ->
            SeparatorPill(payload.text, strong = false, Modifier.padding(vertical = 6.dp))
          else -> Row(
            modifier = Modifier
              .fillMaxWidth()
              .padding(top = if (message.continues(previous)) ChatTheme.tightGap else ChatTheme.looseGap),
            horizontalArrangement = if (message.mine) Arrangement.End else Arrangement.Start,
          ) {
            // The gap, not a width cap: a cap would stretch flexible content to it.
            if (message.mine) Spacer(Modifier.widthIn(min = sideGap))
            ChatBubble(message, endsGroup = !(next?.continues(message) ?: false), onAction = onAction)
            if (!message.mine) Spacer(Modifier.widthIn(min = sideGap))
          }
        }
      }
    }
  }
}

/** A day marker or a system line: a centred capsule, never a bubble. */
@Composable
internal fun SeparatorPill(text: String, strong: Boolean, modifier: Modifier = Modifier) {
  Box(modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
    Text(
      text,
      style = MaterialTheme.typography.labelMedium,
      fontWeight = if (strong) FontWeight.SemiBold else FontWeight.Normal,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
      modifier = Modifier
        .clip(CircleShape)
        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.8f))
        .padding(horizontal = 10.dp, vertical = 4.dp),
    )
  }
}
