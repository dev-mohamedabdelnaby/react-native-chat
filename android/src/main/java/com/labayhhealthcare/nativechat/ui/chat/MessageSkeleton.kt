package com.labayhhealthcare.nativechat.ui.chat

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import com.labayhhealthcare.nativechat.settings.LocalAppearance
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

/** Width, height and side of each placeholder bubble, repeating — the iOS app's shapes. */
private val Shapes = listOf(
    Triple(190, 38, false), Triple(140, 38, false), Triple(230, 58, true), Triple(120, 38, true),
    Triple(250, 160, false), Triple(170, 38, true), Triple(210, 58, false), Triple(100, 38, true),
)

/**
 * Placeholder bubbles while messages load: the whole chat on first open, a few rows when paging.
 * They wear the chat's own bubble colours and spacing, so the messages arrive into them rather
 * than replacing another screen.
 */
@Composable
internal fun MessageSkeleton(rows: Int = 8, showsAvatars: Boolean = false, modifier: Modifier = Modifier) {
    val ink = MaterialTheme.colorScheme.onSurface
    val appearance = LocalAppearance.current
    val dark = isSystemInDarkTheme()
    Column(
        modifier
            .fillMaxWidth()
            .shimmering()
            .semantics { contentDescription = "Loading messages" },
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        repeat(rows) { index ->
            val (width, height, outgoing) = Shapes[index % Shapes.size]
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp, if (outgoing) Alignment.End else Alignment.Start),
                verticalAlignment = Alignment.Bottom,
            ) {
                if (outgoing) Spacer(Modifier.width(60.dp))
                if (showsAvatars && !outgoing) {
                    Box(Modifier.size(30.dp).background(ink.copy(alpha = 0.12f), CircleShape))
                }
                Box(
                    Modifier
                        .size(width.dp, height.dp)
                        .background(appearance.bubbleColor(outgoing, dark).copy(alpha = 0.7f), RoundedCornerShape(18.dp)),
                )
                if (!outgoing) Spacer(Modifier.width(60.dp))
            }
        }
    }
}

/**
 * iOS's shimmer: a soft white band, 0.6 of the width, sweeps across what is drawn every 1.3 s in
 * the reading direction, lighting only the shapes themselves.
 */
private fun Modifier.shimmering(): Modifier = composed {
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val cycle by rememberInfiniteTransition(label = "shimmer").animateFloat(
        0f,
        1f,
        infiniteRepeatable(tween(1300, easing = LinearEasing), RepeatMode.Restart),
        label = "shimmer cycle",
    )
    graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
        .drawWithContent {
            drawContent()
            val band = size.width * 0.6f
            val start = (cycle * 1.6f - 0.6f) * size.width
            val left = if (rtl) size.width - start - band else start
            drawRect(
                Brush.horizontalGradient(
                    listOf(Color.Transparent, Color.White.copy(alpha = 0.28f), Color.Transparent),
                    startX = left,
                    endX = left + band,
                ),
                topLeft = Offset(left, 0f),
                size = androidx.compose.ui.geometry.Size(band, size.height),
                blendMode = BlendMode.SrcAtop,
            )
        }
}
