package com.labayhhealthcare.nativechat.glass.catalog.glass

import com.labayhhealthcare.nativechat.glass.catalog.liquid.glassSurfaceColor
import com.labayhhealthcare.nativechat.glass.catalog.liquid.menuBlur
import android.os.Build
import android.view.View
import android.view.WindowManager
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MenuDefaults
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.withFrameNanos
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.util.lerp
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntSize
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.foundation.layout.Box
import kotlin.math.roundToInt
import com.labayhhealthcare.nativechat.glass.catalog.liquid.backdrop.effects.blur
import com.labayhhealthcare.nativechat.glass.catalog.liquid.backdrop.effects.lens
import com.labayhhealthcare.nativechat.glass.catalog.liquid.backdrop.effects.vibrancy
import com.labayhhealthcare.nativechat.glass.catalog.liquid.backdrop.backdrops.emptyBackdrop
import com.labayhhealthcare.nativechat.glass.catalog.liquid.backdrop.highlight.Highlight
import com.labayhhealthcare.nativechat.glass.catalog.liquid.backdrop.shadow.Shadow
import com.labayhhealthcare.nativechat.glass.catalog.liquid.isGlassEffectSupported
import com.labayhhealthcare.nativechat.glass.catalog.liquid.backdrop.drawBackdrop
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Alignment
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionOnScreen
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import com.labayhhealthcare.nativechat.glass.catalog.liquid.LiquidMenuPanel
import com.labayhhealthcare.nativechat.glass.catalog.liquid.LiquidMenuRow
import com.labayhhealthcare.nativechat.glass.catalog.liquid.LiquidMenuSeparator
import com.labayhhealthcare.nativechat.glass.catalog.liquid.LiquidMenuTitle
import com.labayhhealthcare.nativechat.glass.catalog.liquid.menuSourceAlpha
import com.labayhhealthcare.nativechat.glass.catalog.ui.theme.GlassWindow

/**
 * A glass menu that grows out of its anchor, the parent `Box` this is placed in, like a drop.
 * [offset] is kept for `DropdownMenu` compatibility and ignored: the menu opens over its anchor.
 */
@Composable
fun GlassDropdownMenu(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    @Suppress("UNUSED_PARAMETER") offset: DpOffset = DpOffset(0.dp, 8.dp),
    content: @Composable ColumnScope.() -> Unit,
) = if (isMaterial) MaterialDropdownMenu(expanded, onDismissRequest, modifier, offset, content)
else LiquidDropdown(expanded, onDismissRequest, modifier, onProgress = {}, onClosed = {}, content = content)

/**
 * SwiftUI's `Menu { } label: { }`: [anchor] gets `open`, [items] get `dismiss`. With a [preview]
 * it is the iOS chat's context menu: the screen blurs, the preview rises until its menu fits
 * under it, [accessory] (a reaction bar) grows above it and the menu grows below it.
 */
@Composable
fun GlassMenu(
    modifier: Modifier = Modifier,
    preview: (@Composable () -> Unit)? = null,
    // Once the menu has gone and the anchor is in its place again.
    onClosed: () -> Unit = {},
    accessory: (@Composable (dismiss: () -> Unit) -> Unit)? = null,
    // The anchor draws itself, not the engine's glass button: the drop then has no circle to grow
    // out of, so it fades in over the anchor instead of replacing it.
    plainAnchor: Boolean = false,
    anchor: @Composable (open: () -> Unit) -> Unit,
    items: @Composable ColumnScope.(dismiss: () -> Unit) -> Unit,
) {
    if (preview != null) return ContextMenu(modifier, preview, onClosed, accessory, anchor, items)
    // A plain menu in Material is Material's dropdown.
    if (isMaterial) return MaterialMenu(modifier, onClosed, anchor, items)
    var expanded by remember { mutableStateOf(false) }
    // The anchor fades as the drop covers it, and back as the menu shrinks into it.
    var anchorAlpha by remember { mutableFloatStateOf(1f) }
    Box(modifier.graphicsLayer { alpha = anchorAlpha }) {
        anchor { expanded = true }
        LiquidDropdown(
            expanded,
            { expanded = false },
            Modifier,
            plainAnchor = plainAnchor,
            onProgress = { anchorAlpha = if (plainAnchor) 1f else menuSourceAlpha(it) },
            onClosed = { anchorAlpha = 1f; onClosed() },
        ) { items { expanded = false } }
    }
}

/** The lib's MenuOverlay: a full-screen popup hosting the panel while it opens and closes. */
@Composable
private fun LiquidDropdown(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    modifier: Modifier,
    plainAnchor: Boolean = false,
    onProgress: (Float) -> Unit,
    onClosed: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    // On screen, since the popup is another window.
    var anchor by remember { mutableStateOf(Rect.Zero) }
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(expanded) { if (expanded) shown = true }
    Box(Modifier.onGloballyPositioned { c -> c.parentLayoutCoordinates?.let { anchor = Rect(it.positionOnScreen(), it.size.toSize()) } })
    if (!expanded && !shown) return

    // Dismiss requests while the menu shrinks back are dropped, like the lib's close().
    val dismiss = { if (expanded) onDismissRequest() }
    GlassOverlay {
        Popup(onDismissRequest = dismiss, properties = PopupProperties(focusable = true)) {
            GlassWindow {
            var origin by remember { mutableStateOf<Offset?>(null) }
            Box(Modifier.fillMaxSize().onGloballyPositioned { origin = it.positionOnScreen() }) {
                origin?.let { origin ->
                    LiquidMenuPanel(
                        trigger = anchor.translate(-origin),
                        open = expanded,
                        onDismissRequest = dismiss,
                        onProgress = onProgress,
                        onClosed = { shown = false; onClosed() },
                        modifier = modifier,
                        plainAnchor = plainAnchor,
                        content = content,
                    )
                }
            }
            }
        }
    }
}

/** iOS's `.spring(duration: 0.4, bounce: 0.25)`: the context menu opening. */
private val ContextOpenSpring = spring<Float>(dampingRatio = 0.75f, stiffness = 247f)

/**
 * iOS's `.smooth(duration: 0.35)`: the preview glides back into its place and settles with no
 * bounce. A 0.2 s ease-out was the iOS figure, but here it read as a snap.
 */
private val ContextCloseCurve = spring<Float>(dampingRatio = 1f, stiffness = 322f, visibilityThreshold = 0.001f)

private const val CONTEXT_MENU_WIDTH = 250
private const val CONTEXT_SPACING = 10

/**
 * The iOS chat's context menu, in both styles. The anchor hides while a copy of it, [preview], is
 * drawn over the dimmed and blurred screen: it moves from its place to where [accessory] fits above
 * it and the menu below it, and both grow from 0.4 out of the corner nearest the preview's outer
 * edge. Closing runs the same way back and calls [onClosed] once the preview is in its place.
 */
@Composable
private fun ContextMenu(
    modifier: Modifier,
    preview: @Composable () -> Unit,
    onClosed: () -> Unit,
    accessory: (@Composable (dismiss: () -> Unit) -> Unit)?,
    anchor: @Composable (open: () -> Unit) -> Unit,
    items: @Composable ColumnScope.(dismiss: () -> Unit) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    var shown by remember { mutableStateOf(false) }
    // Hidden only once the popup is on screen, so neither is ever missing for a frame.
    var covered by remember { mutableStateOf(false) }
    // On screen, since the popup is another window.
    var bounds by remember { mutableStateOf(Rect.Zero) }
    val density = LocalDensity.current
    // The screen's own window, which draws the anchor.
    val host = LocalView.current
    val top = WindowInsets.statusBars.getTop(density)
    val bottom = WindowInsets.navigationBars.getBottom(density)

    // One node for the caller's layout: the popup beside the anchor in a spaced Column would add a
    // gap and lift the bubble while the menu is open, so it dropped back into place on close.
    Box {
        Box(
            modifier
                .onGloballyPositioned { bounds = Rect(it.positionOnScreen(), it.size.toSize()) }
                .graphicsLayer { alpha = if (covered) 0f else 1f },
        ) {
            anchor { expanded = true; shown = true }
        }
        if (!shown) return@Box

        val dismiss = { if (expanded) expanded = false }
        GlassOverlay {
            Popup(onDismissRequest = dismiss, properties = PopupProperties(focusable = true)) {
                GlassWindow {
                ContextMenuLayer(
                    bounds, top, bottom, expanded, dismiss,
                    host = host,
                    onCovered = { covered = it },
                    onClosed = { shown = false; onClosed() },
                    preview, accessory?.let { { it(dismiss) } },
                ) { items(dismiss) }
                }
            }
        }
    }
}

@Composable
private fun ContextMenuLayer(
    anchor: Rect,
    topInset: Int,
    bottomInset: Int,
    expanded: Boolean,
    dismiss: () -> Unit,
    host: View,
    onCovered: (Boolean) -> Unit,
    onClosed: () -> Unit,
    preview: @Composable () -> Unit,
    accessory: (@Composable () -> Unit)?,
    items: @Composable ColumnScope.() -> Unit,
) {
    val progress = remember { Animatable(0f) }
    var origin by remember { mutableStateOf<Offset?>(null) }
    var width by remember { mutableIntStateOf(0) }
    val popup = LocalView.current
    LaunchedEffect(expanded) {
        // The popup and the screen are two windows that reach the display on their own: a swap
        // between them waits until the window taking over has a frame on screen, or for a moment
        // neither shows the bubble — a blink, plainest on a photo.
        if (expanded) {
            // The preview at rest over its anchor first; the spring starts from there.
            popup.awaitFrameOnScreen()
            onCovered(true)
            progress.animateTo(1f, ContextOpenSpring)
        } else {
            progress.animateTo(0f, ContextCloseCurve)
            onCovered(false)
            host.awaitFrameOnScreen()
            onClosed()
        }
    }
    val backdrop = LocalGlassBackdrop.current
    val dark = isSystemInDarkTheme()
    val material = isMaterial
    // Frosted glass (the settings' liquid off) has no lens.
    val settings = LocalGlassSettings.current
    val liquid = settings.liquid
    // The system blurs the whole window behind the popup where it can: bars and floating controls
    // included, which the screen's recorded backdrop does not hold — blurring that copy instead
    // made the chat's composer vanish under the scrim and pop back after.
    val view = LocalView.current
    val windowBlur = remember(view) { WindowBlurBehind.of(view) }
    val blurRadius = with(LocalDensity.current) { 16.dp.toPx() }
    if (windowBlur != null) {
        LaunchedEffect(windowBlur) {
            snapshotFlow { progress.value.coerceIn(0f, 1f) }.collect { windowBlur.set(blurRadius * it) }
        }
    }
    // The preview's outer edge: menus and accessory align to it, as iOS aligns them to the bubble's.
    val local = origin?.let { anchor.translate(-it) } ?: anchor
    val alignEnd = width > 0 && width - local.right < local.left
    val corner = if (alignEnd) 1f else 0f

    Box(
        Modifier
            .fillMaxSize()
            .onGloballyPositioned { origin = it.positionOnScreen(); width = it.size.width },
    ) {
        // iOS's material and dim, faded rather than blurred in, so the blur is made once.
        Box(
            Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = progress.value.coerceIn(0f, 1f) }
                .then(
                    if (backdrop == null || windowBlur != null) Modifier
                    else Modifier.drawBackdrop(backdrop, { RectangleShape }, { blur(12.dp.toPx()) }, highlight = null, shadow = null),
                )
                .background(Color.Black.copy(alpha = if (dark) 0.35f else 0.2f))
                .pointerInput(Unit) { detectTapGestures { dismiss() } }
                .semantics {
                    contentDescription = "Dismiss menu"
                    onClick { dismiss(); true }
                },
        )
        if (origin == null) return@Box
        Layout(
            content = {
                Box(
                    Modifier.graphicsLayer {
                        val p = progress.value
                        scaleX = lerp(0.4f, 1f, p)
                        scaleY = lerp(0.4f, 1f, p)
                        alpha = p.coerceIn(0f, 1f)
                        transformOrigin = TransformOrigin(corner, 1f)
                    },
                ) { accessory?.invoke() }
                Box { preview() }
                Column(
                    Modifier
                        .graphicsLayer {
                            val p = progress.value
                            scaleX = lerp(0.4f, 1f, p)
                            scaleY = lerp(0.4f, 1f, p)
                            alpha = p.coerceIn(0f, 1f)
                            transformOrigin = TransformOrigin(corner, 0f)
                        }
                        .then(
                            if (material) Modifier
                                .shadow(MenuDefaults.ShadowElevation, MenuDefaults.shape)
                                .background(MenuDefaults.containerColor, MenuDefaults.shape)
                            // The drop-down menu's own glass: blurred and tinted, so the page it
                            // refracts (unblurred, under the popup's scrim) cannot be read through it.
                            else Modifier.drawBackdrop(
                                backdrop = backdrop?.takeIf { isGlassEffectSupported } ?: emptyBackdrop(),
                                shape = { RoundedCornerShape(22.dp) },
                                effects = {
                                    vibrancy()
                                    blur(menuBlur(settings).toPx())
                                    if (liquid) lens(16.dp.toPx(), 24.dp.toPx())
                                },
                                // Frosted: the floating bars' own look, no rim and their soft shadow.
                                highlight = { if (liquid) Highlight.Default else null },
                                shadow = {
                                    if (liquid) Shadow(radius = 24.dp, color = Color.Black.copy(alpha = if (dark) 0.35f else 0.15f))
                                    else Shadow(radius = 12.dp, color = Color.Black.copy(alpha = if (dark) 0.25f else 0.08f))
                                },
                                onDrawSurface = {
                                    if (liquid || !isGlassEffectSupported) drawRect(glassSurfaceColor(dark))
                                    else drawSettingsFrost(settings, dark)
                                },
                            ),
                        )
                        // Taps between rows stay in the menu instead of closing it.
                        .pointerInput(Unit) { detectTapGestures { } }
                        .animateContentSize(spring(stiffness = Spring.StiffnessMediumLow))
                        .padding(vertical = 6.dp),
                    content = items,
                )
            },
        ) { measurables, constraints ->
            val spacing = CONTEXT_SPACING.dp.roundToPx()
            val margin = 8.dp.roundToPx()
            val menuWidth = CONTEXT_MENU_WIDTH.dp.roundToPx()
            val loose = constraints.copy(minWidth = 0, minHeight = 0)
            val bar = measurables[0].measure(loose.copy(maxWidth = (constraints.maxWidth - margin * 2).coerceAtLeast(0)))
            val bubble = measurables[1].measure(
                Constraints.fixed(local.width.roundToInt().coerceAtLeast(1), local.height.roundToInt().coerceAtLeast(1)),
            )
            val menu = measurables[2].measure(Constraints(menuWidth, menuWidth, 0, constraints.maxHeight))
            layout(constraints.maxWidth, constraints.maxHeight) {
                // Where the bubble moves to so the bar and the menu both fit on screen.
                val minY = topInset + (if (accessory != null) bar.height + spacing * 2 else spacing)
                val maxY = constraints.maxHeight - bottomInset - menu.height - spacing - bubble.height
                val presented = local.top.coerceAtLeast(minY.toFloat()).coerceAtMost(maxOf(minY, maxY).toFloat())
                val y = lerp(local.top, presented, progress.value).roundToInt()
                fun alignedX(w: Int): Int {
                    val x = if (alignEnd) local.right.roundToInt() - w else local.left.roundToInt()
                    return x.coerceIn(margin, (constraints.maxWidth - w - margin).coerceAtLeast(margin))
                }
                bar.place(alignedX(bar.width), y - spacing - bar.height)
                bubble.place(local.left.roundToInt(), y)
                menu.place(alignedX(menu.width), y + bubble.height + spacing)
            }
        }
    }
}

@Composable
fun GlassMenuItem(
    text: String,
    onClick: () -> Unit,
    icon: Painter? = null,
    destructive: Boolean = false,
    checked: Boolean = false,
) = if (isMaterial) MaterialMenuItem(text, onClick, icon, destructive, checked) else LiquidMenuRow(text, onClick, icon, destructive, checked)

@Composable
fun GlassMenuHeader(text: String) = if (isMaterial) MaterialMenuHeader(text) else LiquidMenuTitle(text)

@Composable
fun GlassMenuDivider() = if (isMaterial) MaterialMenuDivider() else LiquidMenuSeparator()

/**
 * Android 12's blur behind a window, for the popup [view] lives in: everything under the popup,
 * blurred by the compositor at a radius that can follow an animation. Null where the platform is
 * older, the view is not in a window of its own, or the device has cross-window blur turned off.
 */
/**
 * Returns once this window's next frame has gone to the display (API 29+), plus one frame for the
 * compositor to show it; older systems wait three frames. Capped, so a window that stops drawing
 * cannot hold a menu open.
 */
private suspend fun View.awaitFrameOnScreen() {
    withTimeoutOrNull(150) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && isAttachedToWindow) {
            suspendCancellableCoroutine { done ->
                viewTreeObserver.registerFrameCommitCallback { done.resume(Unit) }
                invalidate()
            }
            withFrameNanos { }
        } else {
            repeat(3) { withFrameNanos { } }
        }
    }
}

private class WindowBlurBehind private constructor(
    private val root: View,
    private val params: WindowManager.LayoutParams,
    private val windows: WindowManager,
) {
    fun set(radius: Float) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S || !root.isAttachedToWindow) return
        params.flags = params.flags or WindowManager.LayoutParams.FLAG_BLUR_BEHIND
        params.blurBehindRadius = radius.roundToInt()
        windows.updateViewLayout(root, params)
    }

    companion object {
        fun of(view: View): WindowBlurBehind? {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return null
            val windows = view.context.getSystemService(WindowManager::class.java) ?: return null
            if (!windows.isCrossWindowBlurEnabled) return null
            val root = view.rootView
            val params = root.layoutParams as? WindowManager.LayoutParams ?: return null
            return WindowBlurBehind(root, params, windows)
        }
    }
}
