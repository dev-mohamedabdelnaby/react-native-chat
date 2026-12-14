package com.labayhhealthcare.nativechat.voice

import com.labayhhealthcare.nativechat.model.VoiceNote
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.job
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.File
import android.net.Uri
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import kotlin.coroutines.coroutineContext

/**
 * The one place voice-note audio comes from, as iOS's `VoiceNoteStore`: a local file plays where
 * it is, anything else is downloaded once, on first play, and kept. Downloads run in [scope], so
 * a play that is given up on (the reader left) does not waste one already under way: the next
 * play finds it done. States are keyed by note id, downloads by URI.
 */
internal class VoiceNoteStore(
    private val cache: VoiceNoteCache,
    private val source: AudioSource,
    private val scope: CoroutineScope,
) {
    enum class State { Remote, Downloading, Cached, Failed }

    private val _states = MutableStateFlow<Map<String, State>>(emptyMap())

    /** What has happened to each note this session; [state] fills in the ones not asked about yet. */
    val states: StateFlow<Map<String, State>> = _states.asStateFlow()

    private val mutex = Mutex()
    private val inFlight = ConcurrentHashMap<String, Deferred<File>>()

    fun state(note: VoiceNote): State =
        _states.value[note.id]
            ?: if (localFileOf(note.uri) != null || cache.cachedFile(note.uri) != null) State.Cached else State.Remote

    /** Your recording, under a new id: [recording] moves to the recordings folder, where the app
     *  reads it (its `file://` URI goes out in `onSend`) and it plays without a download. */
    fun importRecording(recording: File, durationMs: Long, waveform: List<Float>): VoiceNote {
        val id = UUID.randomUUID().toString()
        val target = File(cache.recordings.apply { mkdirs() }, "$id.m4a")
        if (!recording.renameTo(target)) {
            recording.copyTo(target, overwrite = true)
            recording.delete()
        }
        set(id, State.Cached)
        return VoiceNote(id, Uri.fromFile(target).toString(), durationMs, waveform)
    }

    /** The note's audio on disk: where it is, the cached copy, or one download shared by all asking. */
    suspend fun localFile(note: VoiceNote): File {
        (localFileOf(note.uri) ?: cache.cachedFile(note.uri))?.let {
            set(note.id, State.Cached)
            return it
        }
        val download = mutex.withLock {
            inFlight.getOrPut(note.uri) { scope.async { fetch(note) } }
        }
        return download.await()
    }

    /** A recording thrown away before it was sent: nothing else will clean it up. */
    fun discard(note: VoiceNote) {
        localFileOf(note.uri)?.takeIf { it.parentFile == cache.recordings }?.delete()
        _states.update { it - note.id }
    }

    fun cancelDownloads() {
        inFlight.values.forEach { it.cancel() }
        inFlight.clear()
    }

    private suspend fun fetch(note: VoiceNote): File {
        val id = note.id
        set(id, State.Downloading)
        val partial = File(cache.folder.apply { mkdirs() }, "${UUID.randomUUID()}.part")
        try {
            source.download(note.uri, partial)
            return cache.store(partial, note.uri).also { set(id, State.Cached) }
        } catch (e: CancellationException) {
            set(id, State.Remote)
            throw e
        } catch (e: Exception) {
            set(id, State.Failed)
            throw e
        } finally {
            partial.delete()
            // Only this download's entry: a cancelled one must not drop the one that replaced it.
            inFlight.remove(note.uri, coroutineContext.job)
        }
    }

    private fun set(id: String, state: State) = _states.update { it + (id to state) }
}
