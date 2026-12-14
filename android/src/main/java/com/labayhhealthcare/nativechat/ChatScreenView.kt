package com.labayhhealthcare.nativechat

import android.content.Context
import androidx.activity.ComponentActivity
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.facebook.react.bridge.Arguments
import com.facebook.react.bridge.ReactContext
import com.facebook.react.bridge.WritableMap
import com.facebook.react.modules.i18nmanager.I18nUtil
import com.facebook.react.uimanager.UIManagerHelper
import com.facebook.react.uimanager.events.Event
import com.labayhhealthcare.nativechat.chat.ChatAction
import com.labayhhealthcare.nativechat.chat.HeaderMenuItem
import com.labayhhealthcare.nativechat.settings.GlassPart
import com.labayhhealthcare.nativechat.settings.GallerySelection
import com.labayhhealthcare.nativechat.settings.GalleryFilter
import com.labayhhealthcare.nativechat.settings.ChatBackgroundPreset
import androidx.compose.ui.graphics.Color
import com.labayhhealthcare.nativechat.glass.catalog.shapes.controlShapeOf
import com.labayhhealthcare.nativechat.glass.catalog.shapes.glowIntensityOf
import com.labayhhealthcare.nativechat.chat.ChatCommand
import kotlinx.coroutines.flow.MutableSharedFlow
import com.labayhhealthcare.nativechat.chat.ChatMessage
import com.labayhhealthcare.nativechat.glass.catalog.glass.AndroidStyle
import com.labayhhealthcare.nativechat.glass.catalog.glass.LocalOnBack
import com.labayhhealthcare.nativechat.glass.catalog.ui.theme.AppearanceMode
import com.labayhhealthcare.nativechat.glass.host.GlassHost
import com.labayhhealthcare.nativechat.glass.host.HostSettings
import com.labayhhealthcare.nativechat.host.ComposeHost
import com.labayhhealthcare.nativechat.settings.ChatAppearance
import com.labayhhealthcare.nativechat.settings.LocalAppearance
import com.labayhhealthcare.nativechat.ui.chat.ChatScreen
import com.labayhhealthcare.nativechat.voice.AudioSource
import com.labayhhealthcare.nativechat.voice.ExoAudioEngine
import com.labayhhealthcare.nativechat.voice.LocalVoicePlayer
import com.labayhhealthcare.nativechat.voice.VoiceNoteCache
import com.labayhhealthcare.nativechat.voice.VoiceNoteStore
import com.labayhhealthcare.nativechat.voice.VoicePlayer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import org.json.JSONArray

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

  /** `'glass' | 'material'`. */
  var chatStyle by mutableStateOf("glass")
  var controlShape by mutableStateOf("pill")
  var glowIntensity by mutableStateOf(-1f)
  var glassOpaque by mutableStateOf(false)
  var composerBlur by mutableStateOf(true)
  var glassTint by mutableStateOf<Int?>(null)
  var wallpaper by mutableStateOf("midnight")
  /** ARGB from React's processColor; null keeps the built-in colour. */
  var wallpaperColor by mutableStateOf<Int?>(null)
  var outgoingBubbleColor by mutableStateOf<Int?>(null)
  var incomingBubbleColor by mutableStateOf<Int?>(null)
  var pinColor by mutableStateOf<Int?>(null)
  var avatarColor by mutableStateOf<Int?>(null)
  var outgoingTextColor by mutableStateOf<Int?>(null)
  var incomingTextColor by mutableStateOf<Int?>(null)
  var headerTextColor by mutableStateOf<Int?>(null)
  var pinTextColor by mutableStateOf<Int?>(null)
  var frostedParts by mutableStateOf(emptySet<String>())
  var galleryFilter by mutableStateOf("photosAndVideos")
  var gallerySelection by mutableStateOf("multiple")

  var callEnabled by mutableStateOf(false)
  var headerMenu by mutableStateOf(emptyList<HeaderMenuItem>())
  var loading by mutableStateOf(false)
  var hasMore by mutableStateOf(false)

  var composer by mutableStateOf(false)
  var placeholder by mutableStateOf("Message")
  var typing by mutableStateOf(false)

  // The `ref` commands, from the manager to the composed screen. Buffered: one sent in the same
  // frame as a mount waits for the screen to start collecting rather than being dropped.
  private val commands = MutableSharedFlow<ChatCommand>(extraBufferCapacity = 16)

  /** The props' look, as the native app's settings hold it. Unknown values keep the defaults. */
  private fun chatAppearance(): ChatAppearance {
    val defaults = ChatAppearance()
    return defaults.copy(
      backgroundPreset = ChatBackgroundPreset.entries.firstOrNull { it.name.equals(wallpaper, ignoreCase = true) }
        ?: defaults.backgroundPreset,
      customBackground = wallpaperColor?.let(::Color) ?: defaults.customBackground,
      outgoingBubble = outgoingBubbleColor?.let(::Color) ?: defaults.outgoingBubble,
      incomingBubble = incomingBubbleColor?.let(::Color) ?: defaults.incomingBubble,
      pinColor = pinColor?.let(::Color),
      avatarColor = avatarColor?.let(::Color),
      outgoingText = outgoingTextColor?.let(::Color),
      incomingText = incomingTextColor?.let(::Color),
      headerText = headerTextColor?.let(::Color),
      pinText = pinTextColor?.let(::Color),
      outgoingGiven = outgoingBubbleColor != null,
      incomingGiven = incomingBubbleColor != null,
      wallpaperGiven = wallpaperColor != null,
      composerBlur = composerBlur,
      galleryFilter = if (galleryFilter == "photos") GalleryFilter.PhotosOnly else GalleryFilter.PhotosAndVideos,
      gallerySelection = if (gallerySelection == "single") GallerySelection.Single else GallerySelection.Multiple,
      frosted = GlassPart.entries.filter { part ->
        frostedParts.any { it.equals(part.name, ignoreCase = true) }
      }.toSet(),
    )
  }

  fun command(command: ChatCommand) {
    commands.tryEmit(command)
  }

  // This screen's voice notes: one plays at a time, and leaving the screen releases the player.
  private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
  private val player = VoicePlayer(
    VoiceNoteStore(VoiceNoteCache(context.cacheDir), AudioSource(context.applicationContext), scope),
    ExoAudioEngine(context.applicationContext),
    scope,
  )

  init {
    setContent {
      val mode = when (appearance) {
        "light" -> AppearanceMode.Light
        "dark" -> AppearanceMode.Dark
        else -> AppearanceMode.System
      }
      val dark = when (mode) {
        AppearanceMode.Light -> false
        AppearanceMode.Dark -> true
        else -> isSystemInDarkTheme()
      }
      // `system` follows React Native's own direction, so native and RN screens agree.
      val direction = when (jsLayoutDirection) {
        "ltr" -> LayoutDirection.Ltr
        "rtl" -> LayoutDirection.Rtl
        else -> if (I18nUtil.instance.isRTL(context)) LayoutDirection.Rtl else LayoutDirection.Ltr
      }
      val activity = (context as? ReactContext)?.currentActivity as? ComponentActivity
      val style = if (chatStyle == "material") AndroidStyle.Material else AndroidStyle.Glass
      val host = frosted(style, dark, mode, direction).let {
        it.copy(
          controlShape = controlShapeOf(controlShape),
          glowIntensity = glowIntensityOf(if (glowIntensity < 0f) Float.NaN else glowIntensity),
          glass = it.glass.copy(opaque = glassOpaque, tint = glassTint?.let(::Color)),
        )
      }
      GlassHost(host) {
        CompositionLocalProvider(
          LocalAppearance provides chatAppearance(),
          LocalVoicePlayer provides player,
          LocalOnBack provides { emit(ChatAction.Back) },
          // The sheet's permission and camera launchers: React's context is not the activity.
          *listOfNotNull(activity?.let { LocalActivityResultRegistryOwner provides it }).toTypedArray(),
        ) {
          ChatScreen(
            thread = messages,
            title = title,
            subtitle = subtitle,
            avatarUri = avatarUri,
            typing = typing,
            composer = composer,
            placeholder = placeholder,
            slowMotion = slowMotion,
            commands = commands,
            callEnabled = callEnabled,
            headerMenu = headerMenu,
            loading = loading,
            hasMore = hasMore,
            onAction = ::emit,
          )
        }
      }
    }
  }

  override fun dispose() {
    super.dispose()
    player.release()
    scope.cancel()
  }

  /** Routes what the screen asks for to the JS event for it. */
  private fun emit(action: ChatAction) {
    val (name, data) = when (action) {
      ChatAction.LoadMore -> EVENT_LOAD_MORE to null
      ChatAction.Back -> EVENT_BACK to null
      ChatAction.AvatarPress -> EVENT_AVATAR_PRESS to null
      ChatAction.Call -> EVENT_CALL to null
      is ChatAction.HeaderAction -> EVENT_HEADER_ACTION to Arguments.createMap().apply { putString("actionId", action.id) }
      is ChatAction.OpenMedia -> EVENT_OPEN_MEDIA to messageId(action.messageId)
      is ChatAction.Retry -> EVENT_RETRY to messageId(action.messageId)
      is ChatAction.JumpTo -> EVENT_JUMP_TO to messageId(action.messageId)
      is ChatAction.Card -> EVENT_CARD_ACTION to messageId(action.messageId).apply {
        putString("actionId", action.actionId)
      }
      is ChatAction.React -> EVENT_REACT to messageId(action.messageId).apply {
        putString("emoji", action.emoji)
      }
      is ChatAction.Menu -> EVENT_MENU_ACTION to messageId(action.messageId).apply {
        putString("action", action.action)
      }
      is ChatAction.Delete -> EVENT_DELETE to Arguments.createMap().apply {
        putString("messageIds", JSONArray(action.messageIds).toString())
        putBoolean("forEveryone", action.forEveryone)
      }
      is ChatAction.Send -> EVENT_SEND to Arguments.createMap().apply { putString("message", action.message) }
      is ChatAction.Edit -> EVENT_EDIT to messageId(action.messageId).apply { putString("text", action.text) }
      is ChatAction.Typing -> EVENT_TYPING to Arguments.createMap().apply { putBoolean("typing", action.typing) }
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
    const val EVENT_AVATAR_PRESS = "topAvatarPress"
    const val EVENT_CALL = "topCall"
    const val EVENT_HEADER_ACTION = "topHeaderAction"
    const val EVENT_LOAD_MORE = "topLoadMore"
    const val EVENT_OPEN_MEDIA = "topOpenMedia"
    const val EVENT_RETRY = "topRetry"
    const val EVENT_JUMP_TO = "topJumpTo"
    const val EVENT_CARD_ACTION = "topCardAction"
    const val EVENT_REACT = "topReact"
    const val EVENT_MENU_ACTION = "topMenuAction"
    const val EVENT_DELETE = "topDelete"
    const val EVENT_SEND = "topSend"
    const val EVENT_EDIT = "topEdit"
    const val EVENT_TYPING = "topTyping"
  }
}

/**
 * The showcase's look: frost, not the liquid lens. The wash follows the theme, so the frosted
 * bars stay the screen's dark rather than turning milky, and white in light mode.
 */
private fun frosted(style: AndroidStyle, dark: Boolean, mode: AppearanceMode, direction: LayoutDirection): HostSettings {
  val base = HostSettings(androidStyle = style, appearance = mode, layoutDirection = direction)
  val washed = base.glass.copy(white = if (dark) 0f else 0.5f, black = if (dark) 0.6f else 0.05f)
  // Material keeps the wash for the parts frosted on their own; Glass is frost everywhere.
  if (style != AndroidStyle.Glass) return base.copy(glass = washed)
  return base.copy(glass = washed.copy(liquid = false, clear = false, blur = 24.dp))
}
