package com.labayhhealthcare.nativechat.ui.chat

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.labayhhealthcare.nativechat.chat.ActionStyle
import com.labayhhealthcare.nativechat.chat.ChatMessage
import com.labayhhealthcare.nativechat.chat.Tone
import com.labayhhealthcare.nativechat.chat.cardIcon

/** An app-specific message drawn from data, in the bubble's own ink: the library knows no domain. */
@Composable
internal fun CardBody(card: ChatMessage.Payload.Card, ink: Color, accent: Color, onAction: (String) -> Unit) {
    val secondary = ink.copy(alpha = 0.7f)
    Column(Modifier.widthIn(min = 190.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            card.icon?.let { Icon(cardIcon(it), null, Modifier.size(18.dp), tint = toneColor(card.tone, accent)) }
            Text(card.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = ink)
        }
        card.lines.forEach { Text(it, style = MaterialTheme.typography.bodySmall, color = secondary) }
        if (card.actions.isNotEmpty()) {
            HorizontalDivider(color = secondary.copy(alpha = 0.35f))
            card.actions.forEach { action ->
                TextButton(onClick = { onAction(action.id) }, modifier = Modifier.fillMaxWidth()) {
                    Text(
                        action.label,
                        color = if (action.style == ActionStyle.DANGER) DangerRed else accent,
                        fontWeight = if (action.style == ActionStyle.PRIMARY) FontWeight.SemiBold else FontWeight.Normal,
                    )
                }
            }
        }
    }
}

private val DangerRed = Color(0xFFFF453A)

private fun toneColor(tone: Tone, accent: Color): Color = when (tone) {
    Tone.NEUTRAL, Tone.INFO -> accent
    Tone.WARNING -> Color(0xFFFF9F0A)
    Tone.DANGER -> DangerRed
}
