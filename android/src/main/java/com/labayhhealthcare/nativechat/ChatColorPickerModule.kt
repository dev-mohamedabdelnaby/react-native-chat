package com.labayhhealthcare.nativechat

import android.view.ViewGroup
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.ComposeView
import com.facebook.react.bridge.Promise
import com.facebook.react.bridge.ReactApplicationContext
import com.facebook.react.bridge.UiThreadUtil
import com.facebook.react.module.annotations.ReactModule
import com.labayhhealthcare.nativechat.glass.catalog.glass.AndroidStyle
import com.labayhhealthcare.nativechat.glass.catalog.ui.theme.AppearanceMode
import com.labayhhealthcare.nativechat.glass.host.GlassHost
import com.labayhhealthcare.nativechat.glass.host.HostSettings
import com.labayhhealthcare.nativechat.settings.ColorPickerSheet

/**
 * `pickColor()`: Android has no system colour picker, so a Material sheet in its own window,
 * above whatever React Native shows (a settings modal included).
 */
@ReactModule(name = ChatColorPickerModule.NAME)
internal class ChatColorPickerModule(context: ReactApplicationContext) : NativeChatColorPickerSpec(context) {

  override fun getName() = NAME

  override fun pick(initial: String, title: String, dark: Boolean, promise: Promise) {
    UiThreadUtil.runOnUiThread {
      val root = reactApplicationContext.currentActivity?.findViewById<ViewGroup>(android.R.id.content)
        ?: return@runOnUiThread promise.resolve(initial)
      val start = runCatching { Color(android.graphics.Color.parseColor(initial)) }.getOrDefault(Color.Gray)
      val host = ComposeView(root.context)
      var done = false
      host.setContent {
        // Material: there is no Compose screen behind this sheet for glass to refract.
        GlassHost(HostSettings(androidStyle = AndroidStyle.Material, appearance = if (dark) AppearanceMode.Dark else AppearanceMode.Light)) {
          ColorPickerSheet(title, start) { picked ->
            if (done) return@ColorPickerSheet
            done = true
            promise.resolve(String.format("#%06X", picked.toArgb() and 0xFFFFFF))
            root.post { root.removeView(host) }
          }
        }
      }
      root.addView(host, ViewGroup.LayoutParams(0, 0))
    }
  }

  companion object {
    const val NAME = "ChatColorPicker"
  }
}
