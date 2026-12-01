package com.labayhhealthcare.nativechat

import com.facebook.react.module.annotations.ReactModule
import com.facebook.react.uimanager.SimpleViewManager
import com.facebook.react.uimanager.ThemedReactContext
import com.facebook.react.uimanager.ViewManagerDelegate
import com.facebook.react.viewmanagers.ChatScreenManagerDelegate
import com.facebook.react.viewmanagers.ChatScreenManagerInterface

@ReactModule(name = ChatScreenManager.NAME)
internal class ChatScreenManager :
  SimpleViewManager<ChatScreenView>(), ChatScreenManagerInterface<ChatScreenView> {

  private val delegate: ViewManagerDelegate<ChatScreenView> = ChatScreenManagerDelegate(this)

  override fun getDelegate(): ViewManagerDelegate<ChatScreenView> = delegate

  override fun getName(): String = NAME

  public override fun createViewInstance(context: ThemedReactContext) = ChatScreenView(context)

  override fun onDropViewInstance(view: ChatScreenView) {
    super.onDropViewInstance(view)
    view.dispose()
  }

  override fun setMessages(view: ChatScreenView?, value: String?) {
    view?.messagesJson = value.orEmpty()
  }

  override fun setTitle(view: ChatScreenView?, value: String?) {
    view?.title = value.orEmpty()
  }

  override fun setAppearance(view: ChatScreenView?, value: String?) {
    view?.appearance = value ?: "system"
  }

  override fun getExportedCustomDirectEventTypeConstants(): Map<String, Any> = mapOf(
    ChatScreenView.EVENT_BACK to mapOf("registrationName" to "onBack"),
  )

  companion object {
    const val NAME = "ChatScreen"
  }
}
