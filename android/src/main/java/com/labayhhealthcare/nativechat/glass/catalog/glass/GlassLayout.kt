package com.labayhhealthcare.nativechat.glass.catalog.glass

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.scaleIn
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.draw.shadow
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.labayhhealthcare.nativechat.glass.catalog.liquid.LiquidTabBar
import com.labayhhealthcare.nativechat.glass.catalog.liquid.LiquidTabItem
import androidx.compose.ui.unit.sp

/** The scrolling column most demo screens use, padded for the glass bars. */
@Composable
fun DemoColumn(
    padding: PaddingValues,
    modifier: Modifier = Modifier,
    spacing: Dp = 28.dp,
    horizontalAlignment: Alignment.Horizontal = Alignment.Start,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(padding)
            .padding(horizontal = 16.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(spacing),
        horizontalAlignment = horizontalAlignment,
        content = content,
    )
}

/** A titled group of demos. */
@Composable
fun DemoSection(title: String, modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (isMaterial) MaterialSectionHeader(title)
        else Text(title, Modifier.captionPlate(), style = MaterialTheme.typography.titleSmall, color = captionColors().first)
        content()
    }
}

/**
 * Grey secondary text straight on the page (captions, section headers): its colour and the plate under
 * it. Over a photo of any colour, a plate of the surface colour and a stronger grey keep it at 4.5:1 or
 * more over any pixel; a plain page (and Material's) needs neither.
 */
@Composable
internal fun captionColors(): Pair<Color, Color> {
    val colors = MaterialTheme.colorScheme
    return if (isMaterial || !LocalOnPhoto.current) colors.onSurfaceVariant to Color.Transparent
    else colors.onSurfaceVariant.copy(alpha = 0.85f) to colors.surface.copy(alpha = 0.8f)
}

/** [captionColors]' plate, padded a little around the text. */
@Composable
private fun Modifier.captionPlate(): Modifier {
    val plate = captionColors().second
    return if (plate == Color.Transparent) this else background(plate, RoundedCornerShape(8.dp)).padding(horizontal = 6.dp, vertical = 2.dp)
}

@Composable
fun Footnote(text: String, modifier: Modifier = Modifier, textAlign: TextAlign = TextAlign.Start) {
    Text(
        text,
        modifier = modifier.captionPlate(),
        style = MaterialTheme.typography.bodySmall,
        color = captionColors().first,
        textAlign = textAlign,
    )
}

/**
 * A segmented control as react-native-liquid's top tab bar: a glass capsule whose selection pill
 * lifts into a liquid drop under the finger and glides to the chosen option.
 */
@Composable
fun GlassSegmented(
    options: List<String>,
    selected: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    dropColor: Color? = null,
    // false: the thumb slides without the liquid drop; null follows Home's setting.
    liquid: Boolean? = null,
) = LiquidTabBar(selected, onSelect, options.map { LiquidTabItem(it) }, modifier.fillMaxWidth(), height = 32.dp, segmented = true, dropColor = dropColor, liquid = liquid)

/** A settings-style group: optional header and footer around rows on rounded glass. */
@Composable
fun GlassListSection(
    modifier: Modifier = Modifier,
    header: String? = null,
    footer: String? = null,
    glass: Boolean = true,
    content: @Composable ColumnScope.() -> Unit,
) {
    if (isMaterial) return MaterialListSection(modifier, header, footer, content)
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        header?.let {
            Text(
                // iOS 26 section headers: title case, headline weight.
                it,
                style = MaterialTheme.typography.titleMedium,
                color = captionColors().first,
                modifier = Modifier.padding(start = 16.dp).captionPlate(),
            )
        }
        // Opaque sections (like an iOS Form) keep a long settings page to a few live glass surfaces.
        val surface = if (glass) Modifier.glassEffect(Glass.Regular, RoundedCornerShape(26.dp))
        else Modifier.background(MaterialTheme.colorScheme.surface, RoundedCornerShape(26.dp))
        Column(Modifier.fillMaxWidth().then(surface), content = content)
        footer?.let { Footnote(it, Modifier.padding(horizontal = 16.dp)) }
    }
}

/** One row of a [GlassListSection]. */
@Composable
fun ListRow(
    modifier: Modifier = Modifier,
    divider: Boolean = true,
    content: @Composable RowScope.() -> Unit,
) {
    if (isMaterial) return MaterialListRow(modifier, content)
    Column(modifier) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 52.dp).padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            content = content,
        )
        // iOS 26 inset-grouped separators stop short of both edges.
        if (divider) HorizontalDivider(Modifier.padding(horizontal = 16.dp), thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant)
    }
}

@Composable
fun RowScope.Fill() = Spacer(Modifier.weight(1f))

/** An opaque row of an iOS-style grouped list: only the first and last rows round their corners. */
@Composable
fun Modifier.groupedRow(index: Int, count: Int, radius: Dp = 26.dp): Modifier {
    if (isMaterial) return materialSegment(index, count)
    val top = if (index == 0) radius else 0.dp
    val bottom = if (index == count - 1) radius else 0.dp
    return clip(RoundedCornerShape(top, top, bottom, bottom)).background(MaterialTheme.colorScheme.surface)
}

/**
 * Fades and scales [content] in when it first appears. A container morphs only the glass of a
 * member, so a member's label uses this to arrive with its morphing glass.
 */
@Composable
fun AppearAnimated(enabled: Boolean = true, content: @Composable () -> Unit) {
    val state = remember { MutableTransitionState(!enabled).apply { targetState = true } }
    AnimatedVisibility(state, enter = fadeIn(tween(220)) + scaleIn(initialScale = 0.6f), exit = ExitTransition.None) { content() }
}
