package com.labayhhealthcare.nativechat.chat

/** What the screen asks of the app. The view forwards each to its JS event; the library never acts on the app's data. */
internal sealed interface ChatAction {
  data object LoadMore : ChatAction
  data object Back : ChatAction
  /** The header's avatar: the native app opens the chat's settings from it. */
  data object AvatarPress : ChatAction
  data object Call : ChatAction
  data class HeaderAction(val id: String) : ChatAction
  data class OpenMedia(val messageId: String) : ChatAction
  data class Retry(val messageId: String) : ChatAction
  /** A quote whose original is not in the loaded window: the app loads around it. */
  data class JumpTo(val messageId: String) : ChatAction
  data class Card(val messageId: String, val actionId: String) : ChatAction
  data class React(val messageId: String, val emoji: String) : ChatAction
  /** `reply`, `copy`, `save`, `edit`, `pin` or `forward`. */
  data class Menu(val messageId: String, val action: String) : ChatAction
  data class Delete(val messageIds: List<String>, val forEveryone: Boolean) : ChatAction
  /** An `OutgoingMessage` as JSON. */
  data class Send(val message: String) : ChatAction
  data class Edit(val messageId: String, val text: String) : ChatAction
  data class Typing(val typing: Boolean) : ChatAction
}

/** What JS tells the mounted screen to do: the `ref` commands. */
internal sealed interface ChatCommand {
  data class ScrollToBottom(val animated: Boolean) : ChatCommand
  data class ScrollToMessage(val messageId: String) : ChatCommand
  data object FocusComposer : ChatCommand
  data object DismissKeyboard : ChatCommand
  data class SetDraft(val text: String) : ChatCommand
}

/** An option the app puts in the header's ⋯ menu. [icon] is an SF Symbol name, as on iOS. */
internal data class HeaderMenuItem(
  val id: String,
  val title: String,
  val icon: String? = null,
  val destructive: Boolean = false,
)
