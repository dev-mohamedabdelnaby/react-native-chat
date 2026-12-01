package com.labayhhealthcare.nativechat

import android.graphics.Color
import com.facebook.react.module.annotations.ReactModule
import com.facebook.react.uimanager.SimpleViewManager
import com.facebook.react.uimanager.ThemedReactContext
import com.facebook.react.uimanager.ViewManagerDelegate
import com.facebook.react.uimanager.annotations.ReactProp
import com.facebook.react.viewmanagers.ChatScreenManagerInterface
import com.facebook.react.viewmanagers.ChatScreenManagerDelegate

@ReactModule(name = ChatScreenManager.NAME)
class ChatScreenManager : SimpleViewManager<ChatScreenView>(),
  ChatScreenManagerInterface<ChatScreenView> {
  private val mDelegate: ViewManagerDelegate<ChatScreenView>

  init {
    mDelegate = ChatScreenManagerDelegate(this)
  }

  override fun getDelegate(): ViewManagerDelegate<ChatScreenView>? {
    return mDelegate
  }

  override fun getName(): String {
    return NAME
  }

  public override fun createViewInstance(context: ThemedReactContext): ChatScreenView {
    return ChatScreenView(context)
  }

  @ReactProp(name = "color")
  override fun setColor(view: ChatScreenView?, color: Int?) {
    view?.setBackgroundColor(color ?: Color.TRANSPARENT)
  }

  companion object {
    const val NAME = "ChatScreen"
  }
}
