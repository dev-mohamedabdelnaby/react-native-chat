package com.labayhhealthcare.nativechat.model

import android.net.Uri
import com.labayhhealthcare.nativechat.chat.ChatMessage
import com.labayhhealthcare.nativechat.chat.Reaction
import com.labayhhealthcare.nativechat.chat.ReplyRef
import java.time.Instant

enum class DeliveryStatus { Sending, Sent, Delivered, Read, Failed }

data class FileAttachment(val uri: Uri, val name: String, val size: Long)

/** A video: its poster (the app's, or a frame of a local file), its length, and width over height when known. */
data class VideoAttachment(val uri: Uri, val durationMs: Long = 0, val aspect: Float? = null, val poster: String? = null)

/**
 * A voice message: its [id] (the message's), where its audio is ([uri], as the app passed it),
 * its length, and its loudness as bars in 0..1 for the waveform. `VoiceNoteStore` resolves [uri]
 * to a file, downloading a remote one once.
 */
data class VoiceNote(val id: String, val uri: String, val durationMs: Long, val waveform: List<Float>)

/** A voice message's length as Slack and iOS show it: 0:02, 1:15. */
fun voiceTime(ms: Long): String = (ms / 1000).let { "${it / 60}:${(it % 60).toString().padStart(2, '0')}" }

/** One tile of an album: a URI or a picked image's Uri, its width over height when known, and for a video its length. */
data class AlbumPhoto(val model: Any, val aspect: Float? = null, val isVideo: Boolean = false, val durationMs: Long = 0)

/**
 * One bubble, as the showcase screens draw it, made from a row of the `messages` prop by
 * [toMessage]. Day and system rows are not messages: they become rows of their own.
 */
internal data class Message(
    val id: String,
    val text: String = "",
    val isOutgoing: Boolean,
    val imageUri: Uri? = null,
    /** Width over height, known before it draws so its bubble never resizes. */
    val imageAspect: Float? = null,
    val file: FileAttachment? = null,
    val video: VideoAttachment? = null,
    val voices: List<VoiceNote> = emptyList(),
    val album: List<AlbumPhoto> = emptyList(),
    val card: ChatMessage.Payload.Card? = null,
    val deleted: Boolean = false,
    /** Who sent an incoming message in a group: the row's `senderLabel`. */
    val authorName: String? = null,
    val replyTo: ReplyRef? = null,
    val date: Instant = Instant.now(),
    /** Null on incoming messages, and on mine when the app gave no receipt. */
    val status: DeliveryStatus? = null,
    val edited: Boolean = false,
    /** Upload or download progress, 0..1; null when settled. */
    val progress: Float? = null,
    val reactions: List<Reaction> = emptyList(),
    val pinned: Boolean = false,
) {
    val hasImage: Boolean get() = imageUri != null || album.isNotEmpty() || video != null

    /** What the photo at [index] is drawn from: the album's, or the one photo's. */
    fun photoModel(index: Int = 0): Any? = album.getOrNull(index)?.model ?: video?.poster ?: imageUri

    /** One line, for the pinned banner and the composer's reply bar. */
    val previewText: String
        get() = when {
            deleted -> text.ifEmpty { "Deleted message" }
            card != null -> card.title
            file != null -> "📄 ${file.name}"
            video != null -> if (text.isEmpty()) "🎬 Video" else "🎬 $text"
            voices.isNotEmpty() && !hasImage ->
                if (text.isEmpty()) "🎤 Voice message (${voiceTime(voices.first().durationMs)})" else "🎤 $text"
            album.isNotEmpty() -> if (text.isEmpty()) "🖼 ${album.size} Photos" else "🖼 $text"
            hasImage -> if (text.isEmpty()) "📷 Photo" else "📷 $text"
            else -> text
        }

    fun senderName(contactName: String): String =
        if (isOutgoing) "You" else (authorName ?: contactName)

    /** The emoji this user reacted with, ringed in the menu's reaction bar. */
    val myReaction: String? get() = reactions.firstOrNull { it.mine }?.emoji
}

/** A row of the prop as a bubble; null for the day and system rows, which are not bubbles. */
internal fun ChatMessage.toMessage(): Message? {
    val base = Message(
        id = id,
        isOutgoing = mine,
        authorName = senderLabel,
        replyTo = replyTo,
        date = Instant.ofEpochMilli(at.toLong()),
        status = receipt?.let { DeliveryStatus.valueOf(it.name.lowercase().replaceFirstChar(Char::uppercase)) },
        edited = edited,
        progress = progress?.toFloat(),
        reactions = reactions,
        pinned = pinned,
    )
    return when (val p = payload) {
        is ChatMessage.Payload.Text -> base.copy(text = p.text)
        is ChatMessage.Payload.Image -> base.copy(text = p.caption.orEmpty(), imageUri = Uri.parse(p.uri), imageAspect = p.aspect)
        is ChatMessage.Payload.Video -> base.copy(
            text = p.caption.orEmpty(),
            video = VideoAttachment(Uri.parse(p.uri), (p.duration * 1000).toLong(), poster = p.poster),
        )
        is ChatMessage.Payload.Album -> base.copy(
            text = p.caption.orEmpty(),
            album = p.items.map { AlbumPhoto(it.uri, it.aspect, it.isVideo, ((it.duration ?: 0.0) * 1000).toLong()) },
        )
        is ChatMessage.Payload.Voice -> base.copy(
            voices = listOf(VoiceNote(id, p.uri, (p.duration * 1000).toLong(), p.waveform.map { it.toFloat() })),
        )
        is ChatMessage.Payload.File -> base.copy(file = FileAttachment(Uri.parse(p.uri), p.name, p.size.toLong()))
        is ChatMessage.Payload.Card -> base.copy(card = p)
        is ChatMessage.Payload.Deleted -> base.copy(text = p.text, deleted = true)
        is ChatMessage.Payload.Day, is ChatMessage.Payload.System -> null
    }
}

/** Something picked in the attachment sheet, waiting in the composer to go out with what is typed there. */
sealed interface PendingAttachment {
    /** A picked image's Uri. */
    data class Photo(val model: Any) : PendingAttachment
    data class Video(val video: VideoAttachment) : PendingAttachment
    data class Document(val file: FileAttachment) : PendingAttachment
    /** A recording made while something else was waiting here: it goes out with it. */
    data class Voice(val note: VoiceNote) : PendingAttachment
}
