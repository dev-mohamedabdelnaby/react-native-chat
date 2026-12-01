package com.labayhhealthcare.nativechat.chat

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/** The thread. Phase 0: text rows only, so the native pipeline can be verified end to end. */
@Composable
internal fun ChatList(messages: List<ChatMessage>, modifier: Modifier = Modifier) {
  LazyColumn(
    modifier = modifier.padding(16.dp),
    verticalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    // Keyed by id: list identity is what makes insert and delete animate later.
    items(messages, key = { it.id }) { message ->
      Text(
        text = message.text,
        modifier = Modifier
          .fillMaxWidth()
          .wrapContentWidth(if (message.mine) Alignment.End else Alignment.Start),
      )
    }
  }
}
