package com.labayhhealthcare.nativechat.chat

/** What a bubble asks the screen to do. The screen forwards it to JS; the library never acts. */
internal sealed interface ChatAction {
  data object LoadMore : ChatAction
  data object Back : ChatAction
  data class OpenMedia(val messageId: String) : ChatAction
  data class Retry(val messageId: String) : ChatAction
  data class JumpTo(val messageId: String) : ChatAction
  data class Card(val messageId: String, val actionId: String) : ChatAction
  data class React(val messageId: String, val emoji: String) : ChatAction
}
