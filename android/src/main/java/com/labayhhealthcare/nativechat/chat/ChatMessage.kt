package com.labayhhealthcare.nativechat.chat

import org.json.JSONArray
import org.json.JSONObject

internal enum class Receipt { SENDING, SENT, DELIVERED, READ, FAILED;

  companion object {
    fun of(value: String?): Receipt? =
      entries.firstOrNull { it.name.equals(value, ignoreCase = true) }
  }
}

internal enum class Tone { NEUTRAL, INFO, WARNING, DANGER;

  companion object {
    fun of(value: String?): Tone =
      entries.firstOrNull { it.name.equals(value, ignoreCase = true) } ?: NEUTRAL
  }
}

internal enum class ActionStyle { DEFAULT, PRIMARY, DANGER;

  companion object {
    fun of(value: String?): ActionStyle =
      entries.firstOrNull { it.name.equals(value, ignoreCase = true) } ?: DEFAULT
  }
}

internal data class ReplyRef(val id: String, val senderLabel: String?, val preview: String)

internal data class Reaction(val emoji: String, val count: Int, val mine: Boolean)

internal data class AlbumItem(
  val uri: String,
  val isVideo: Boolean,
  val duration: Double?,
  /** Width over height, from the item's `width` and `height` when both are given. */
  val aspect: Float? = null,
)

internal data class CardAction(val id: String, val label: String, val style: ActionStyle)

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
  /** Sent by this user. Meaningless for [Payload.Day] and [Payload.System]. */
  val mine: Boolean,
  val senderLabel: String?,
  val receipt: Receipt?,
  val edited: Boolean,
  /** Upload or download progress, 0..1; null when the message is settled. */
  val progress: Double?,
  val replyTo: ReplyRef?,
  val reactions: List<Reaction>,
  val payload: Payload,
  /** Shown in the floating pin bar. */
  val pinned: Boolean = false,
) {
  /** A row that is its own separator rather than a bubble. */
  val isSeparator: Boolean get() = payload is Payload.Day || payload is Payload.System

  sealed interface Payload {
    data class Text(val text: String) : Payload
    data class Image(val uri: String, val caption: String?, val aspect: Float? = null) : Payload
    data class Video(val uri: String, val poster: String?, val duration: Double, val caption: String?) : Payload
    data class Album(val items: List<AlbumItem>, val caption: String?) : Payload
    data class Voice(val uri: String, val duration: Double, val waveform: List<Double>, val played: Boolean) : Payload
    data class File(val uri: String, val name: String, val size: Double, val mime: String?) : Payload
    data class Card(
      val title: String,
      val icon: String?,
      val lines: List<String>,
      val actions: List<CardAction>,
      val tone: Tone,
    ) : Payload
    data class Deleted(val text: String) : Payload
    data class Day(val label: String) : Payload
    data class System(val text: String) : Payload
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
      val payload = payload(o) ?: return null
      return ChatMessage(
        id = id,
        at = o.optDouble("at", 0.0),
        mine = o.optBoolean("mine", false),
        senderLabel = o.optString("senderLabel").takeIf { it.isNotEmpty() },
        receipt = Receipt.of(o.optString("receipt")),
        edited = o.optBoolean("edited", false),
        progress = if (o.has("progress") && !o.isNull("progress")) o.optDouble("progress") else null,
        replyTo = o.optJSONObject("replyTo")?.let {
          val replyId = it.optString("id").takeIf { v -> v.isNotEmpty() } ?: return@let null
          ReplyRef(replyId, it.optString("senderLabel").takeIf { v -> v.isNotEmpty() }, it.optString("preview"))
        },
        reactions = o.optJSONArray("reactions").objects().mapNotNull {
          val emoji = it.optString("emoji").takeIf { v -> v.isNotEmpty() } ?: return@mapNotNull null
          Reaction(emoji, it.optInt("count", 1), it.optBoolean("mine", false))
        },
        payload = payload,
        pinned = o.optBoolean("pinned", false),
      )
    }

    private fun payload(o: JSONObject): Payload? = when (o.optString("kind")) {
      "text" -> Payload.Text(o.optString("text"))
      "image" -> o.uri()?.let { Payload.Image(it, o.caption(), o.aspect()) }
      "video" -> o.uri()?.let {
        Payload.Video(it, o.optString("poster").takeIf { v -> v.isNotEmpty() }, o.optDouble("duration", 0.0), o.caption())
      }
      "album" -> o.optJSONArray("items").objects().mapNotNull { item ->
        item.optString("uri").takeIf { it.isNotEmpty() }?.let {
          AlbumItem(it, item.optString("kind") == "video", item.optDouble("duration").takeIf { d -> !d.isNaN() }, item.aspect())
        }
      }.takeIf { it.isNotEmpty() }?.let { Payload.Album(it, o.caption()) }
      "voice" -> o.uri()?.let {
        Payload.Voice(
          it,
          o.optDouble("duration", 0.0),
          o.optJSONArray("waveform").let { a ->
            if (a == null) emptyList() else (0 until a.length()).map { i -> a.optDouble(i, 0.0) }
          },
          o.optBoolean("played", false),
        )
      }
      "file" -> {
        val uri = o.uri()
        val name = o.optString("name").takeIf { it.isNotEmpty() }
        if (uri == null || name == null) null
        else Payload.File(uri, name, o.optDouble("size", 0.0), o.optString("mime").takeIf { it.isNotEmpty() })
      }
      "card" -> o.optString("title").takeIf { it.isNotEmpty() }?.let { title ->
        Payload.Card(
          title = title,
          icon = o.optString("icon").takeIf { it.isNotEmpty() },
          lines = o.optJSONArray("lines").let { a ->
            if (a == null) emptyList() else (0 until a.length()).map { i -> a.optString(i) }
          },
          actions = o.optJSONArray("actions").objects().mapNotNull { a ->
            val actionId = a.optString("id").takeIf { it.isNotEmpty() } ?: return@mapNotNull null
            CardAction(actionId, a.optString("label"), ActionStyle.of(a.optString("style")))
          },
          tone = Tone.of(o.optString("tone")),
        )
      }
      "deleted" -> Payload.Deleted(o.optString("text"))
      "day" -> Payload.Day(o.optString("label"))
      "system" -> Payload.System(o.optString("text"))
      else -> null
    }

    private fun JSONObject.uri(): String? = optString("uri").takeIf { it.isNotEmpty() }
    private fun JSONObject.aspect(): Float? {
      val w = optDouble("width")
      val h = optDouble("height")
      return if (w > 0 && h > 0) (w / h).toFloat() else null
    }
    private fun JSONObject.caption(): String? = optString("caption").takeIf { it.isNotEmpty() }
    private fun JSONArray?.objects(): List<JSONObject> =
      if (this == null) emptyList() else (0 until length()).mapNotNull { optJSONObject(it) }
  }
}
