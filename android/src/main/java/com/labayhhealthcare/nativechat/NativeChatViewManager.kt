package com.labayhhealthcare.nativechat

import android.graphics.Color
import com.facebook.react.module.annotations.ReactModule
import com.facebook.react.uimanager.SimpleViewManager
import com.facebook.react.uimanager.ThemedReactContext
import com.facebook.react.uimanager.ViewManagerDelegate
import com.facebook.react.uimanager.annotations.ReactProp
import com.facebook.react.viewmanagers.NativeChatViewManagerInterface
import com.facebook.react.viewmanagers.NativeChatViewManagerDelegate

@ReactModule(name = NativeChatViewManager.NAME)
class NativeChatViewManager : SimpleViewManager<NativeChatView>(),
  NativeChatViewManagerInterface<NativeChatView> {
  private val mDelegate: ViewManagerDelegate<NativeChatView>

  init {
    mDelegate = NativeChatViewManagerDelegate(this)
  }

  override fun getDelegate(): ViewManagerDelegate<NativeChatView>? {
    return mDelegate
  }

  override fun getName(): String {
    return NAME
  }

  public override fun createViewInstance(context: ThemedReactContext): NativeChatView {
    return NativeChatView(context)
  }

  @ReactProp(name = "color")
  override fun setColor(view: NativeChatView?, color: Int?) {
    view?.setBackgroundColor(color ?: Color.TRANSPARENT)
  }

  companion object {
    const val NAME = "NativeChatView"
  }
}
