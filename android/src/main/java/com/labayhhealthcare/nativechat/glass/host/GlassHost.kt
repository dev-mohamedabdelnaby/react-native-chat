package com.labayhhealthcare.nativechat.glass.host

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import com.labayhhealthcare.nativechat.glass.catalog.glass.AndroidStyle
import com.labayhhealthcare.nativechat.glass.catalog.glass.GlassSettings
import com.labayhhealthcare.nativechat.glass.catalog.glass.GlassWindowBackdrop
import com.labayhhealthcare.nativechat.glass.catalog.glass.LocalAndroidStyle
import com.labayhhealthcare.nativechat.glass.catalog.glass.LocalGlassSettings
import com.labayhhealthcare.nativechat.glass.catalog.glass.LocalGlassWindowBackdrop
import com.labayhhealthcare.nativechat.glass.catalog.shapes.ControlShape
import com.labayhhealthcare.nativechat.glass.catalog.shapes.DEFAULT_GLOW_INTENSITY
import com.labayhhealthcare.nativechat.glass.catalog.shapes.LocalControlShape
import com.labayhhealthcare.nativechat.glass.catalog.shapes.LocalGlowIntensity
import com.labayhhealthcare.nativechat.glass.catalog.ui.theme.AppearanceMode
import com.labayhhealthcare.nativechat.glass.catalog.ui.theme.LiquidGlassTheme

/**
 * Everything the engine's building blocks read from their host, in one value.
 *
 * [androidStyle] defaults to [AndroidStyle.Material] on purpose: an app that drops this engine in
 * should look like an ordinary Material 3 app until it asks for glass.
 */
@Immutable
data class HostSettings(
    val androidStyle: AndroidStyle = AndroidStyle.Material,
    val controlShape: ControlShape = ControlShape.Pill,
    val glowIntensity: Float = DEFAULT_GLOW_INTENSITY,
    val glass: GlassSettings = GlassSettings(),
    val appearance: AppearanceMode = AppearanceMode.System,
    val layoutDirection: LayoutDirection = LayoutDirection.Ltr,
)

/**
 * Provides [settings] to every glass block below it, and applies the engine's theme.
 *
 * The React Native package did this from its Fabric view; outside React there was nothing, so
 * this is the engine's own host. Put it once, at the root of the app: changing [settings]
 * repaints every screen.
 */
@Composable
fun GlassHost(settings: HostSettings, content: @Composable () -> Unit) {
    CompositionLocalProvider(
        LocalAndroidStyle provides settings.androidStyle,
        LocalGlassSettings provides settings.glass,
        LocalControlShape provides settings.controlShape,
        LocalGlowIntensity provides settings.glowIntensity,
        LocalLayoutDirection provides settings.layoutDirection,
        // Menus, dialogs and sheets open in their own windows; this is how their glass finds the
        // screen behind them to refract.
        LocalGlassWindowBackdrop provides remember { GlassWindowBackdrop() },
    ) {
        LiquidGlassTheme(settings.appearance, content)
    }
}
