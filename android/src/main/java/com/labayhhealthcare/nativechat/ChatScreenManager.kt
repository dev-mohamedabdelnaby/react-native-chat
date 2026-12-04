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

  override fun setSubtitle(view: ChatScreenView?, value: String?) {
    view?.subtitle = value.orEmpty()
  }

  override fun setAvatar(view: ChatScreenView?, value: String?) {
    view?.avatarUri = value.orEmpty()
  }

  override fun setAppearance(view: ChatScreenView?, value: String?) {
    view?.appearance = value ?: "system"
  }

  override fun setLayoutDirection(view: ChatScreenView?, value: String?) {
    view?.jsLayoutDirection = value ?: "system"
  }

  override fun setSlowMotion(view: ChatScreenView?, value: Float) {
    view?.slowMotion = value.coerceIn(1f, 20f)
  }

  override fun getExportedCustomDirectEventTypeConstants(): Map<String, Any> = mapOf(
    ChatScreenView.EVENT_BACK to mapOf("registrationName" to "onBack"),
    ChatScreenView.EVENT_LOAD_MORE to mapOf("registrationName" to "onLoadMore"),
    ChatScreenView.EVENT_OPEN_MEDIA to mapOf("registrationName" to "onOpenMedia"),
    ChatScreenView.EVENT_RETRY to mapOf("registrationName" to "onRetry"),
    ChatScreenView.EVENT_JUMP_TO to mapOf("registrationName" to "onJumpTo"),
    ChatScreenView.EVENT_CARD_ACTION to mapOf("registrationName" to "onCardAction"),
    ChatScreenView.EVENT_REACT to mapOf("registrationName" to "onReact"),
  )

  companion object {
    const val NAME = "ChatScreen"
  }
}
