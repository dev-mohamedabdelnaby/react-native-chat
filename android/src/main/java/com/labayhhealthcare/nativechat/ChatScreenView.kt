package com.labayhhealthcare.nativechat

import android.content.Context
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.facebook.react.bridge.Arguments
import com.facebook.react.bridge.ReactContext
import com.facebook.react.bridge.WritableMap
import com.facebook.react.uimanager.UIManagerHelper
import com.facebook.react.uimanager.events.Event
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

  /** The title shown in the chat header. */
  var title by mutableStateOf("")

  /** `'system' | 'light' | 'dark'`. */
  var appearance by mutableStateOf("system")

  init {
    setContent {
      val dark = when (appearance) {
        "light" -> false
        "dark" -> true
        else -> isSystemInDarkTheme()
      }
      MaterialTheme(colorScheme = if (dark) darkColorScheme() else lightColorScheme()) {
        Surface(modifier = Modifier.fillMaxSize()) {
          ChatList(messages = messages, modifier = Modifier.fillMaxSize())
        }
      }
    }
  }

  fun emitBack() {
    val reactContext = context as? ReactContext ?: return
    // getEventDispatcher(context, uiManagerType) takes a UIManagerType, not a surface id, and is
    // deprecated; this overload resolves the dispatcher from the view's own tag.
    UIManagerHelper.getEventDispatcherForReactTag(reactContext, id)
      ?.dispatchEvent(
        ChatEvent(UIManagerHelper.getSurfaceId(reactContext), id, EVENT_BACK, Arguments.createMap())
      )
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
  }
}
