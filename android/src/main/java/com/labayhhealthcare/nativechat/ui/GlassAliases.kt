package com.labayhhealthcare.nativechat.ui

import androidx.compose.material3.SheetState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.labayhhealthcare.nativechat.glass.catalog.glass.AndroidStyle
import com.labayhhealthcare.nativechat.glass.catalog.glass.EdgeEffect
import com.labayhhealthcare.nativechat.glass.catalog.glass.ScrollEdge
import com.labayhhealthcare.nativechat.glass.catalog.glass.BarTitle
import com.labayhhealthcare.nativechat.glass.catalog.glass.CapsuleShape
import com.labayhhealthcare.nativechat.glass.catalog.glass.Footnote
import com.labayhhealthcare.nativechat.glass.catalog.glass.Glass
import com.labayhhealthcare.nativechat.glass.catalog.glass.GlassAlertDialog
import com.labayhhealthcare.nativechat.glass.catalog.glass.GlassBackdrop
import com.labayhhealthcare.nativechat.glass.catalog.glass.DialogAction
import com.labayhhealthcare.nativechat.glass.catalog.glass.GlassBottomSheet
import com.labayhhealthcare.nativechat.glass.catalog.glass.GlassButton
import com.labayhhealthcare.nativechat.glass.catalog.glass.GlassIconButton
import com.labayhhealthcare.nativechat.glass.catalog.glass.GlassListSection
import com.labayhhealthcare.nativechat.glass.catalog.glass.GlassMenu
import com.labayhhealthcare.nativechat.glass.catalog.glass.GlassMenuDivider
import com.labayhhealthcare.nativechat.glass.catalog.glass.GlassMenuHeader
import com.labayhhealthcare.nativechat.glass.catalog.glass.GlassMenuItem
import com.labayhhealthcare.nativechat.glass.catalog.glass.GlassProminentButton
import com.labayhhealthcare.nativechat.glass.catalog.glass.GlassScreen
import com.labayhhealthcare.nativechat.glass.catalog.glass.GlassSegmented
import com.labayhhealthcare.nativechat.glass.catalog.glass.GlassSlider
import com.labayhhealthcare.nativechat.glass.catalog.glass.GlassSwitch
import com.labayhhealthcare.nativechat.glass.catalog.glass.LargeTitle
import com.labayhhealthcare.nativechat.glass.catalog.glass.PlainBackdrop
import com.labayhhealthcare.nativechat.glass.catalog.glass.ListRow
import com.labayhhealthcare.nativechat.glass.catalog.glass.LocalAndroidStyle
import com.labayhhealthcare.nativechat.glass.catalog.glass.LocalGlassSettings
import com.labayhhealthcare.nativechat.glass.catalog.glass.glassEffect
import com.labayhhealthcare.nativechat.glass.glassIcon

/**
 * The only file in `:app` that imports the glass engine.
 *
 * Nothing here has logic: each alias is one call into `:glass`. The point is the inventory —
 * every line is something the chat needs from the library, so this file is a compiler-checked
 * statement of the library's required surface area, and the starting point for part 2.
 */

@Composable
internal fun AppScreen(
    title: String,
    modifier: Modifier = Modifier,
    actions: @Composable RowScope.() -> Unit = {},
    titleContent: @Composable () -> Unit = { BarTitle(title) },
    showBack: Boolean = true,
    // false hides the top bar: a screen that is not part of the navigation stack.
    showTopBar: Boolean = true,
    // false for the engine's plain colour backdrop, where content must stay readable over it.
    photo: Boolean = true,
    backdrop: @Composable (Modifier) -> Unit = { GlassBackdrop(it) },
    overlay: @Composable BoxScope.() -> Unit = {},
    content: @Composable (PaddingValues) -> Unit,
) = GlassScreen(
    title = title,
    modifier = modifier,
    actions = actions,
    titleContent = titleContent,
    showBack = showBack,
    showTopBar = showTopBar,
    photo = photo,
    backdrop = backdrop,
    overlay = overlay,
    content = content,
)

/** A screen backdrop of flat colour, for a page whose own content must stay readable over it. */
@Composable
internal fun AppPlainBackdrop(modifier: Modifier) = PlainBackdrop(modifier)

/** A page's large title, and the secondary line under it — plated when it sits over a photo. */
@Composable
internal fun AppLargeTitle(text: String, modifier: Modifier = Modifier) = LargeTitle(text, modifier)

@Composable
internal fun AppFootnote(text: String, modifier: Modifier = Modifier) = Footnote(text, modifier)

/** The icon the iOS app names [sfName] in the same place, as Android's nearest equivalent. */
@Composable
internal fun appIcon(sfName: String, fallback: ImageVector): Painter = glassIcon(sfName, fallback)

@Composable
internal fun AppIconButton(
    icon: Painter,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 44.dp,
    tint: Color? = null,
) = GlassIconButton(icon, contentDescription, onClick, modifier, size = size, tint = tint)

@Composable
internal fun AppButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable RowScope.() -> Unit,
) = GlassButton(onClick, modifier, content = content)

@Composable
internal fun AppProminentButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color? = null,
    enabled: Boolean = true,
    content: @Composable RowScope.() -> Unit,
) = GlassProminentButton(onClick, modifier, tint = tint, enabled = enabled, content = content)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AppSheet(
    onDismissRequest: () -> Unit,
    sheetState: SheetState = rememberModalBottomSheetState(),
    content: @Composable ColumnScope.() -> Unit,
) = GlassBottomSheet(onDismissRequest, sheetState, content)

@Composable
internal fun AppDialog(
    title: String,
    message: String,
    onDismissRequest: () -> Unit,
    actions: @Composable ColumnScope.() -> Unit,
) = GlassAlertDialog(title, message, onDismissRequest, actions)

/** One full-width action inside an [AppDialog]. */
@Composable
internal fun AppDialogAction(
    text: String,
    onClick: () -> Unit,
    prominent: Boolean = false,
    destructive: Boolean = false,
) = DialogAction(text, onClick, prominent, destructive)

/**
 * A menu on its anchor. With a [preview] it is the chat's long-press menu in both styles: the
 * preview rises over a blurred backdrop, [accessory] grows above it and the panel below it. The backdrop is the
 * one thing the chat cannot draw for itself, and the engine already draws it per style.
 */
@Composable
internal fun AppContextMenu(
    modifier: Modifier = Modifier,
    preview: (@Composable () -> Unit)? = null,
    // Once the menu has flowed back and the anchor is in its place again.
    onClosed: () -> Unit = {},
    // Floats above the lifted preview: the chat's reaction bar.
    accessory: (@Composable (dismiss: () -> Unit) -> Unit)? = null,
    // The anchor is drawn by the caller, not as a glass button: see HeaderMenu.
    plainAnchor: Boolean = false,
    anchor: @Composable (open: () -> Unit) -> Unit,
    items: @Composable ColumnScope.(dismiss: () -> Unit) -> Unit,
) = GlassMenu(modifier, preview, onClosed, accessory, plainAnchor, anchor, items)

@Composable
internal fun AppMenuHeader(text: String) = GlassMenuHeader(text)

@Composable
internal fun AppMenuDivider() = GlassMenuDivider()

@Composable
internal fun AppMenuItem(
    text: String,
    onClick: () -> Unit,
    icon: Painter? = null,
    destructive: Boolean = false,
) = GlassMenuItem(text, onClick, icon, destructive)

@Composable
internal fun AppSegmented(
    options: List<String>,
    selected: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) = GlassSegmented(options, selected, onSelect, modifier)

@Composable
internal fun AppSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) = GlassSwitch(checked, onCheckedChange, modifier)

@Composable
internal fun AppSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
    tint: Color = Color.Unspecified,
) = GlassSlider(value, onValueChange, modifier, valueRange, tint)

@Composable
internal fun AppListSection(
    modifier: Modifier = Modifier,
    header: String? = null,
    footer: String? = null,
    content: @Composable ColumnScope.() -> Unit,
) = GlassListSection(modifier, header, footer, content = content)

@Composable
internal fun AppListRow(
    modifier: Modifier = Modifier,
    divider: Boolean = true,
    content: @Composable RowScope.() -> Unit,
) = ListRow(modifier, divider, content)

/**
 * Draws everything inside as frosted glass — a blurred pane, no liquid lens — while the rest of
 * the app stays as it is, Material included. One call covers a whole component: the engine reads
 * both the style and the glass settings from these locals wherever it draws, inside popups and
 * dialogs too.
 */
@Composable
internal fun AppFrosted(on: Boolean, content: @Composable () -> Unit) {
    val settings = LocalGlassSettings.current
    if (!on) return content()
    CompositionLocalProvider(
        // Glass, whatever the app's style is: that is what makes a frosted part possible in a
        // Material app. Where the app is already Glass this changes nothing.
        LocalAndroidStyle provides AndroidStyle.Glass,
        // The same glass the Glass style gives the whole app: a blurred pane, no lens.
        LocalGlassSettings provides remember(settings) {
            settings.copy(liquid = false, clear = false, blur = 24.dp)
        },
        content = content,
    )
}

/**
 * The soft blur at the bottom of a screen, iOS 26's bottom scroll edge: frosted in either style,
 * since Material has no blur of its own.
 */
@Composable
internal fun AppBottomEdge(modifier: Modifier) = AppFrosted(true) { ScrollEdge(EdgeEffect.Soft, top = false, modifier) }

/** The style in force here: the app's own, unless an [AppFrosted] is above this call. */
internal val appStyle: AndroidStyle
    @Composable get() = LocalAndroidStyle.current

/** True where [appStyle] is Material. Saves the caller naming the engine's own type. */
internal val appIsMaterial: Boolean
    @Composable get() = LocalAndroidStyle.current == AndroidStyle.Material

/**
 * Puts one child of an [AppFrosted] back on the app's own style — read [appStyle] *outside* the
 * frost and pass it in. For a part whose panel is glass but whose button is not.
 */
@Composable
internal fun AppStyled(style: AndroidStyle, content: @Composable () -> Unit) =
    CompositionLocalProvider(LocalAndroidStyle provides style, content = content)

/** Glass on any surface the chat draws itself: the composer, its buttons, the hint capsule. */
@Composable
internal fun Modifier.appGlass(
    glass: Glass = Glass.Regular,
    shape: RoundedCornerShape = CapsuleShape,
): Modifier = glassEffect(glass, shape)

/**
 * The one thing the engine cannot switch for us: a backdrop the chat draws itself. In Material
 * the context menu needs a scrim, because Material 3 does not blur behind a menu.
 */
internal val isMaterialStyle: Boolean
    @Composable get() = LocalAndroidStyle.current == AndroidStyle.Material
