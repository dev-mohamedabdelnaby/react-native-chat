package com.labayhhealthcare.nativechat.voice

import androidx.compose.runtime.getValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.labayhhealthcare.nativechat.model.VoiceNote
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * The signed-in user's voice-note player, shared by every chat, as iOS's `VoicePlayer`. One note
 * plays at a time, keyed by the note's id (a message can carry several). Starting another note
 * pauses this one and keeps its place, so coming back carries on from there. Speed is shared,
 * as in Slack: set once, every note plays at it. Main thread only.
 */
internal class VoicePlayer(
    val store: VoiceNoteStore,
    private val engine: AudioEngine,
    private val scope: CoroutineScope,
) {
    /** The note loaded in the player, playing or paused. */
    var currentId by mutableStateOf<String?>(null)
        private set
    var isPlaying by mutableStateOf(false)
        private set
    /** The note being downloaded or opened: its button spins. */
    var preparingId by mutableStateOf<String?>(null)
        private set
    var rate by mutableFloatStateOf(1f)
        private set

    /**
     * Where each note was left, in ms: memory only, the [MAX_SAVED] most recently left. Insertion
     * order with a re-insert on every save, so a bubble reading its place doesn't count as use.
     */
    private val saved = object : LinkedHashMap<String, Long>() {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Long>?) = size > MAX_SAVED
    }

    /** Bumped on every change to [saved], so the bubbles that read it redraw. */
    private var savedVersion by mutableIntStateOf(0)

    private var starting: Job? = null

    init {
        engine.onEnded = ::ended
        engine.onInterrupted = ::pause
    }

    /** Where [note] is: live for the loaded one (its bubble polls this while it plays), else where it was left. */
    fun positionMs(note: VoiceNote): Long =
        if (note.id == currentId) engine.positionMs
        else {
            savedVersion
            saved[note.id] ?: 0L
        }

    fun progress(note: VoiceNote): Float =
        if (note.durationMs > 0) (positionMs(note).toFloat() / note.durationMs).coerceIn(0f, 1f) else 0f

    /** The same note pauses or carries on; another one starts, from where it was left. */
    fun toggle(note: VoiceNote) = when (note.id) {
        preparingId -> pause()
        currentId -> if (isPlaying) pause() else resume()
        else -> start(note, saved[note.id] ?: 0L)
    }

    /** Plays [note] from [fraction] of the way in. */
    fun seek(note: VoiceNote, fraction: Float) {
        val at = (note.durationMs * fraction.coerceIn(0f, 1f)).toLong()
        if (note.id == currentId && preparingId == null) {
            engine.seekTo(at)
            if (!isPlaying) resume()
        } else {
            start(note, at)
        }
    }

    /** Pauses, keeping the place. A note still downloading or opening is given up instead, so it can't start later. */
    fun pause() {
        if (preparingId != null) {
            starting?.cancel()
            starting = null
            preparingId = null
            engine.stop()
            return
        }
        keepPlace()
        engine.pause()
        isPlaying = false
    }

    fun cycleRate() {
        rate = when (rate) {
            1f -> 1.5f
            1.5f -> 2f
            else -> 1f
        }
        engine.setSpeed(rate)
    }

    /** Nothing loaded; the places are kept. */
    fun stop() {
        starting?.cancel()
        starting = null
        keepPlace()
        engine.stop()
        currentId = null
        preparingId = null
        isPlaying = false
    }

    fun clearPositions() {
        saved.clear()
        savedVersion++
    }

    fun release() {
        stop()
        engine.release()
    }

    private fun start(note: VoiceNote, from: Long) {
        keepPlace()
        starting?.cancel()
        engine.stop()
        currentId = null
        isPlaying = false
        preparingId = note.id
        starting = scope.launch {
            try {
                val file = store.localFile(note)
                engine.load(file)
                currentId = note.id
                engine.seekTo(from)
                engine.setSpeed(rate)
                engine.play()
                isPlaying = true
                preparingId = null
                if (from > 0) {
                    // Some files only take a seek once playing: put it back if it did not stick.
                    delay(SEEK_CHECK_MS)
                    if (currentId == note.id && engine.positionMs + SEEK_CHECK_MS < from) engine.seekTo(from)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // A failed download shows on the button (the store's Failed); a bad file just doesn't play.
                engine.stop()
                currentId = null
                isPlaying = false
            } finally {
                if (preparingId == note.id) preparingId = null
            }
        }
    }

    private fun resume() {
        engine.setSpeed(rate)
        engine.play()
        isPlaying = true
    }

    private fun keepPlace() {
        val id = currentId ?: return
        val at = engine.positionMs
        if (at <= 0) return
        saved.remove(id)
        saved[id] = at
        savedVersion++
    }

    private fun ended() {
        currentId?.let { saved.remove(it) }
        savedVersion++
        currentId = null
        isPlaying = false
        engine.stop()
    }

    companion object {
        const val MAX_SAVED = 50
        private const val SEEK_CHECK_MS = 250L
    }
}

/** The signed-in user's player, provided around the chat screens. */
internal val LocalVoicePlayer = staticCompositionLocalOf<VoicePlayer> { error("No VoicePlayer provided: wrap the chat in the user's session.") }
