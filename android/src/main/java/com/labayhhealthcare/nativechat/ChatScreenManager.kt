package com.labayhhealthcare.nativechat

import com.facebook.react.module.annotations.ReactModule
import com.facebook.react.uimanager.SimpleViewManager
import com.facebook.react.uimanager.ThemedReactContext
import com.facebook.react.uimanager.ViewManagerDelegate
import com.facebook.react.viewmanagers.ChatScreenManagerDelegate
import com.facebook.react.viewmanagers.ChatScreenManagerInterface
import com.facebook.react.bridge.ReadableArray
import com.labayhhealthcare.nativechat.chat.ChatCommand
import com.labayhhealthcare.nativechat.chat.HeaderMenuItem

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

  override fun setCallEnabled(view: ChatScreenView?, value: Boolean) {
    view?.callEnabled = value
  }

  override fun setHeaderMenu(view: ChatScreenView?, value: ReadableArray?) {
    view?.headerMenu = (0 until (value?.size() ?: 0)).mapNotNull { i ->
      val item = value?.getMap(i) ?: return@mapNotNull null
      val id = item.getString("id") ?: return@mapNotNull null
      HeaderMenuItem(
        id = id,
        title = item.getString("title").orEmpty(),
        icon = if (item.hasKey("icon")) item.getString("icon") else null,
        destructive = item.hasKey("destructive") && item.getBoolean("destructive"),
      )
    }
  }

  override fun setLoading(view: ChatScreenView?, value: Boolean) {
    view?.loading = value
  }

  override fun setHasMore(view: ChatScreenView?, value: Boolean) {
    view?.hasMore = value
  }

  override fun setChatStyle(view: ChatScreenView?, value: String?) {
    view?.chatStyle = value ?: "glass"
  }

  override fun setControlShape(view: ChatScreenView?, value: String?) {
    view?.controlShape = value ?: "pill"
  }

  override fun setGlowIntensity(view: ChatScreenView?, value: Float) {
    view?.glowIntensity = value
  }

  override fun setGlassOpaque(view: ChatScreenView?, value: Boolean) {
    view?.glassOpaque = value
  }

  override fun setComposerBlur(view: ChatScreenView?, value: Boolean) {
    view?.composerBlur = value
  }

  override fun setGlassTint(view: ChatScreenView?, value: Int?) {
    view?.glassTint = value
  }

  override fun setWallpaper(view: ChatScreenView?, value: String?) {
    view?.wallpaper = value ?: "midnight"
  }

  override fun setWallpaperColor(view: ChatScreenView?, value: Int?) {
    view?.wallpaperColor = value
  }

  override fun setOutgoingBubbleColor(view: ChatScreenView?, value: Int?) {
    view?.outgoingBubbleColor = value
  }

  override fun setIncomingBubbleColor(view: ChatScreenView?, value: Int?) {
    view?.incomingBubbleColor = value
  }

  override fun setPinColor(view: ChatScreenView?, value: Int?) {
    view?.pinColor = value
  }

  override fun setAvatarColor(view: ChatScreenView?, value: Int?) {
    view?.avatarColor = value
  }

  override fun setOutgoingTextColor(view: ChatScreenView?, value: Int?) {
    view?.outgoingTextColor = value
  }

  override fun setIncomingTextColor(view: ChatScreenView?, value: Int?) {
    view?.incomingTextColor = value
  }

  override fun setHeaderTextColor(view: ChatScreenView?, value: Int?) {
    view?.headerTextColor = value
  }

  override fun setPinTextColor(view: ChatScreenView?, value: Int?) {
    view?.pinTextColor = value
  }

  override fun setFrostedParts(view: ChatScreenView?, value: ReadableArray?) {
    view?.frostedParts = (0 until (value?.size() ?: 0)).mapNotNull { value?.getString(it) }.toSet()
  }

  override fun setGalleryFilter(view: ChatScreenView?, value: String?) {
    view?.galleryFilter = value ?: "photosAndVideos"
  }

  override fun setGallerySelection(view: ChatScreenView?, value: String?) {
    view?.gallerySelection = value ?: "multiple"
  }

  override fun setComposer(view: ChatScreenView?, value: Boolean) {
    view?.composer = value
  }

  override fun setPlaceholder(view: ChatScreenView?, value: String?) {
    view?.placeholder = value ?: "Message"
  }

  override fun setTyping(view: ChatScreenView?, value: Boolean) {
    view?.typing = value
  }

  override fun scrollToBottom(view: ChatScreenView?, animated: Boolean) {
    view?.command(ChatCommand.ScrollToBottom(animated))
  }

  override fun scrollToMessage(view: ChatScreenView?, messageId: String?) {
    messageId?.let { view?.command(ChatCommand.ScrollToMessage(it)) }
  }

  override fun focusComposer(view: ChatScreenView?) {
    view?.command(ChatCommand.FocusComposer)
  }

  override fun dismissKeyboard(view: ChatScreenView?) {
    view?.command(ChatCommand.DismissKeyboard)
  }

  override fun setDraft(view: ChatScreenView?, text: String?) {
    view?.command(ChatCommand.SetDraft(text.orEmpty()))
  }

  override fun getExportedCustomDirectEventTypeConstants(): Map<String, Any> = mapOf(
    ChatScreenView.EVENT_BACK to mapOf("registrationName" to "onBack"),
    ChatScreenView.EVENT_AVATAR_PRESS to mapOf("registrationName" to "onAvatarPress"),
    ChatScreenView.EVENT_CALL to mapOf("registrationName" to "onCall"),
    ChatScreenView.EVENT_HEADER_ACTION to mapOf("registrationName" to "onHeaderAction"),
    ChatScreenView.EVENT_LOAD_MORE to mapOf("registrationName" to "onLoadMore"),
    ChatScreenView.EVENT_OPEN_MEDIA to mapOf("registrationName" to "onOpenMedia"),
    ChatScreenView.EVENT_RETRY to mapOf("registrationName" to "onRetry"),
    ChatScreenView.EVENT_JUMP_TO to mapOf("registrationName" to "onJumpTo"),
    ChatScreenView.EVENT_CARD_ACTION to mapOf("registrationName" to "onCardAction"),
    ChatScreenView.EVENT_REACT to mapOf("registrationName" to "onReact"),
    ChatScreenView.EVENT_MENU_ACTION to mapOf("registrationName" to "onMenuAction"),
    ChatScreenView.EVENT_DELETE to mapOf("registrationName" to "onDelete"),
    ChatScreenView.EVENT_SEND to mapOf("registrationName" to "onSend"),
    ChatScreenView.EVENT_EDIT to mapOf("registrationName" to "onEdit"),
    ChatScreenView.EVENT_TYPING to mapOf("registrationName" to "onTyping"),
  )

  companion object {
    const val NAME = "ChatScreen"
  }
}
