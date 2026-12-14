package com.labayhhealthcare.nativechat.ui.chat

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.labayhhealthcare.nativechat.model.ChatColors
import com.labayhhealthcare.nativechat.model.Message
import com.labayhhealthcare.nativechat.settings.GlassPart
import com.labayhhealthcare.nativechat.settings.LocalAppearance
import com.labayhhealthcare.nativechat.ui.AppFrosted
import com.labayhhealthcare.nativechat.ui.appGlass
import java.util.Locale

/** Where a message sits in a run of consecutive messages from the same group member. */
internal enum class RunPosition { First, Middle, Last, Only }

/**
 * One position per message, parallel to [messages]. Outgoing messages break a run and are
 * [RunPosition.Only]; the chat only draws a name and an avatar for incoming ones.
 */
internal fun senderRuns(messages: List<Message>): List<RunPosition> = messages.mapIndexed { index, message ->
    if (message.isOutgoing) return@mapIndexed RunPosition.Only
    fun sameSender(other: Message?) = other != null && !other.isOutgoing && other.authorName == message.authorName
    val first = !sameSender(messages.getOrNull(index - 1))
    val last = !sameSender(messages.getOrNull(index + 1))
    when {
        first && last -> RunPosition.Only
        first -> RunPosition.First
        last -> RunPosition.Last
        else -> RunPosition.Middle
    }
}

/** Everything inside is frosted when [part] is one of the parts the settings frost. */
@Composable
internal fun Frosted(part: GlassPart, content: @Composable () -> Unit) =
    AppFrosted(part in LocalAppearance.current.frosted, content)

/** A floating day pill: the `label` of a `day` row, as the app wrote it. */
@Composable
internal fun DateChip(label: String) = Frosted(GlassPart.DateChip) {
    Box(Modifier.fillMaxWidth().padding(vertical = 6.dp), contentAlignment = Alignment.Center) {
        Text(
            label,
            Modifier.appGlass().padding(horizontal = 12.dp, vertical = 5.dp),
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

/** A `system` row: centred, quieter than a day pill, wrapping when long. */
@Composable
internal fun SystemNote(text: String) = Frosted(GlassPart.DateChip) {
    Box(Modifier.fillMaxWidth().padding(horizontal = 40.dp, vertical = 4.dp), contentAlignment = Alignment.Center) {
        Text(
            text,
            Modifier.appGlass().padding(horizontal = 12.dp, vertical = 5.dp),
            style = MaterialTheme.typography.labelMedium,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
        )
    }
}

/**
 * The pinned-message bar: tapping it jumps to the pin it shows and steps back to the previous
 * one, as Telegram's does. [index] is which pin it shows, newest last.
 */
@Composable
internal fun PinnedBanner(
    messages: List<Message>,
    index: Int,
    onTap: () -> Unit,
    onUnpin: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (messages.isEmpty()) return
    val shown = messages[index.coerceIn(messages.indices)]
    Frosted(GlassPart.PinnedBanner) {
    Row(
        modifier
            .padding(horizontal = 10.dp)
            .padding(top = 4.dp)
            .fillMaxWidth()
            .appGlass(shape = RoundedCornerShape(18.dp))
            .clickable(onClick = onTap)
            .padding(start = 12.dp, end = 6.dp)
            .padding(vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PinIndicator(messages.size, index.coerceIn(messages.indices))
        Column(Modifier.weight(1f)) {
            Text(
                if (messages.size > 1) "Pinned Message #${index + 1}" else "Pinned Message",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = LocalAppearance.current.pinColor ?: Color(0.78f, 0.65f, 1f),
            )
            Text(
                shown.previewText,
                style = MaterialTheme.typography.bodySmall,
                color = LocalAppearance.current.pinText ?: Color.Unspecified,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Icon(
            Icons.Rounded.PushPin,
            "Unpin",
            Modifier
                .size(34.dp)
                .clickable(onClick = onUnpin)
                .padding(7.dp)
                .alpha(0.6f),
        )
    }
    }
}

/** Up to four segments showing which pin the banner is on. */
@Composable
private fun PinIndicator(count: Int, index: Int) {
    val segments = minOf(count, 4)
    val highlighted = if (count <= 4) index else index * 4 / count
    Column(Modifier.width(3.dp).height(34.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        repeat(segments) { segment ->
            Box(
                Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .background(
                        (LocalAppearance.current.pinColor ?: ChatColors.Purple).copy(alpha = if (segment == highlighted) 1f else 0.35f),
                        CircleShape,
                    ),
            )
        }
    }
}

/** Three bouncing dots while the other side is typing. */
@Composable
internal fun TypingBubble() {
    val transition = rememberInfiniteTransition("typing")
    Row(
        Modifier
            .background(Color(0.22f, 0.22f, 0.22f), RoundedCornerShape(18.dp))
            .padding(horizontal = 14.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        repeat(3) { index ->
            val phase by transition.animateFloat(
                initialValue = 0f,
                targetValue = 1f,
                animationSpec = infiniteRepeatable(
                    tween(450, delayMillis = index * 150),
                    RepeatMode.Reverse,
                ),
                label = "dot $index",
            )
            Box(
                Modifier
                    .offset(y = (-3 * phase).dp)
                    .size(7.dp)
                    .graphicsLayer { alpha = 0.4f + 0.6f * phase }
                    .background(Color.White.copy(alpha = 0.85f), CircleShape),
            )
        }
    }
}
