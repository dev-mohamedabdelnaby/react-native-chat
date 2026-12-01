package com.labayhhealthcare.nativechat.chat

import org.json.JSONArray
import org.json.JSONObject

/**
 * One row of the thread, as JS sends it in the `messages` prop.
 *
 * Parsing is lenient on purpose: a row with an unknown `kind`, or one missing a field its kind
 * needs, is dropped rather than failing the whole list. A chat that loses one bubble is far better
 * than a chat that renders nothing.
 */
internal data class ChatMessage(
  val id: String,
  /** Milliseconds since the epoch, as JS `Date.now()` gives it. */
  val at: Double,
  val kind: Kind,
  /** Sent by this user. False for the other party; meaningless for [Kind.DAY] and [Kind.SYSTEM]. */
  val mine: Boolean,
  /** `text` for a text bubble, the label for `day`, the sentence for `system` and `deleted`. */
  val text: String,
) {
  enum class Kind(val js: String) {
    TEXT("text"), IMAGE("image"), VIDEO("video"), ALBUM("album"), VOICE("voice"),
    FILE("file"), DELETED("deleted"), DAY("day"), SYSTEM("system");

    companion object {
      fun of(value: String?): Kind? = entries.firstOrNull { it.js == value }
    }
  }

  companion object {
    /**
     * The `messages` prop. An empty string and malformed JSON are an empty thread; a row that
     * fails to parse is dropped and the rest are kept.
     */
    fun parse(json: String): List<ChatMessage> {
      if (json.isEmpty()) return emptyList()
      val array = runCatching { JSONArray(json) }.getOrNull() ?: return emptyList()
      return (0 until array.length()).mapNotNull { row(array.optJSONObject(it)) }
    }

    private fun row(o: JSONObject?): ChatMessage? {
      if (o == null) return null
      val id = o.optString("id").takeIf { it.isNotEmpty() } ?: return null
      val kind = Kind.of(o.optString("kind")) ?: return null
      return ChatMessage(
        id = id,
        at = o.optDouble("at", 0.0),
        kind = kind,
        mine = o.optBoolean("mine", false),
        // A `day` row carries its text as `label`; every other kind uses `text`.
        text = o.optString(if (kind == Kind.DAY) "label" else "text"),
      )
    }
  }
}
