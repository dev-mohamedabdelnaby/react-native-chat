package com.labayhhealthcare.nativechat

import android.content.Context
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import com.facebook.react.bridge.Arguments
import com.facebook.react.bridge.ReactContext
import com.facebook.react.bridge.WritableMap
import com.facebook.react.modules.i18nmanager.I18nUtil
import com.facebook.react.uimanager.UIManagerHelper
import com.facebook.react.uimanager.events.Event
import com.labayhhealthcare.nativechat.chat.ChatAction
import com.labayhhealthcare.nativechat.chat.ChatHeader
import com.labayhhealthcare.nativechat.chat.ChatList
import com.labayhhealthcare.nativechat.chat.ChatMessage
import com.labayhhealthcare.nativechat.host.ComposeHost

/**
 * The chat screen. Props are Compose state, so a prop change recomposes the mounted screen.
 *
 * The props are properties, not `setX()` functions: a Compose-state property already compiles to
 * a `setX` on the JVM, and an explicit setter of the same name is a platform declaration clash.
 */
internal class ChatScreenView(context: Context) : ComposeHost(context) {

  private var messages by mutableStateOf(emptyList<ChatMessage>())

  /** The `messages` prop: a JSON array of rows (codegen carries only flat scalars). */
  var messagesJson: String = ""
    set(value) {
      if (value == field) return
      field = value
      messages = ChatMessage.parse(value)
    }

  var title by mutableStateOf("")
  var subtitle by mutableStateOf("")
  var avatarUri by mutableStateOf("")

  /** `'system' | 'light' | 'dark'`. */
  var appearance by mutableStateOf("system")

  /** `'system' | 'ltr' | 'rtl'`. */
  var jsLayoutDirection by mutableStateOf("system")

  /** Multiplies the delete animation's duration, for watching it frame by frame. */
  var slowMotion by mutableStateOf(1f)

  init {
    setContent {
      val dark = when (appearance) {
        "light" -> false
        "dark" -> true
        else -> isSystemInDarkTheme()
      }
      // `system` follows React Native's own direction, so glass screens and RN screens agree.
      val direction = when (jsLayoutDirection) {
        "ltr" -> LayoutDirection.Ltr
        "rtl" -> LayoutDirection.Rtl
        else -> if (I18nUtil.instance.isRTL(context)) LayoutDirection.Rtl else LayoutDirection.Ltr
      }
      MaterialTheme(colorScheme = if (dark) darkColorScheme() else lightColorScheme()) {
        CompositionLocalProvider(LocalLayoutDirection provides direction) {
          Surface(modifier = Modifier.fillMaxSize()) {
            Column(Modifier.fillMaxSize().statusBarsPadding()) {
              ChatHeader(
                title = title,
                subtitle = subtitle,
                avatarUri = avatarUri,
                onBack = { emit(ChatAction.Back) },
              )
              ChatList(messages, Modifier.weight(1f), onAction = ::emit)
            }
          }
        }
      }
    }
  }

  /** Routes what a bubble asks for to the JS event for it. */
  private fun emit(action: ChatAction) {
    val (name, data) = when (action) {
      ChatAction.LoadMore -> EVENT_LOAD_MORE to null
      ChatAction.Back -> EVENT_BACK to null
      is ChatAction.OpenMedia -> EVENT_OPEN_MEDIA to messageId(action.messageId)
      is ChatAction.Retry -> EVENT_RETRY to messageId(action.messageId)
      is ChatAction.JumpTo -> EVENT_JUMP_TO to messageId(action.messageId)
      is ChatAction.Card -> EVENT_CARD_ACTION to messageId(action.messageId).apply {
        putString("actionId", action.actionId)
      }
      is ChatAction.React -> EVENT_REACT to messageId(action.messageId).apply {
        putString("emoji", action.emoji)
      }
    }
    dispatch(name, data ?: Arguments.createMap())
  }

  private fun messageId(id: String): WritableMap =
    Arguments.createMap().apply { putString("messageId", id) }

  private fun dispatch(name: String, data: WritableMap) {
    val reactContext = context as? ReactContext ?: return
    // getEventDispatcher(context, uiManagerType) takes a UIManagerType, not a surface id, and is
    // deprecated; this overload resolves the dispatcher from the view's own tag.
    UIManagerHelper.getEventDispatcherForReactTag(reactContext, id)
      ?.dispatchEvent(ChatEvent(UIManagerHelper.getSurfaceId(reactContext), id, name, data))
  }

  private class ChatEvent(
    surfaceId: Int,
    viewId: Int,
    private val name: String,
    private val data: WritableMap?,
  ) : Event<ChatEvent>(surfaceId, viewId) {
    override fun getEventName() = name
    override fun getEventData() = data
  }

  companion object {
    const val EVENT_BACK = "topBack"
    const val EVENT_LOAD_MORE = "topLoadMore"
    const val EVENT_OPEN_MEDIA = "topOpenMedia"
    const val EVENT_RETRY = "topRetry"
    const val EVENT_JUMP_TO = "topJumpTo"
    const val EVENT_CARD_ACTION = "topCardAction"
    const val EVENT_REACT = "topReact"
  }
}
