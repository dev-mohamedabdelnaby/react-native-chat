package com.labayhhealthcare.nativechat.chat

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage

/**
 * The chat bar: back, avatar, title and presence line.
 *
 * Material 3 surface, not glass. Android gets the platform's own language here; Liquid Glass is
 * the iOS side of the same bar.
 */
@Composable
internal fun ChatHeader(
  title: String,
  subtitle: String,
  avatarUri: String,
  onBack: (() -> Unit)?,
) {
  Row(
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(10.dp),
    modifier = Modifier
      .fillMaxWidth()
      .background(MaterialTheme.colorScheme.surfaceContainer)
      .padding(horizontal = 6.dp, vertical = 6.dp),
  ) {
    if (onBack != null) {
      IconButton(onClick = onBack) {
        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
      }
    }
    Avatar(avatarUri, title)
    Column(Modifier.padding(start = 2.dp)) {
      Text(title, style = MaterialTheme.typography.titleMedium, maxLines = 1)
      if (subtitle.isNotEmpty()) {
        Text(
          subtitle,
          style = MaterialTheme.typography.labelMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 1,
        )
      }
    }
  }
}

@Composable
private fun Avatar(uri: String, title: String) {
  val initials = title.split(" ").take(2).mapNotNull { it.firstOrNull() }.joinToString("").uppercase()
  Box(
    modifier = Modifier
      .size(34.dp)
      .clip(CircleShape)
      .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.22f)),
    contentAlignment = Alignment.Center,
  ) {
    if (uri.isNotEmpty()) {
      AsyncImage(
        model = uri,
        contentDescription = null,
        contentScale = ContentScale.Crop,
        modifier = Modifier.size(34.dp),
      )
    } else {
      Text(
        initials,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.primary,
      )
    }
  }
}
