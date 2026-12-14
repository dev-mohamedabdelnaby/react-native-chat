package com.labayhhealthcare.nativechat.voice

import android.content.Context
import android.media.MediaRecorder
import android.os.Build
import android.os.SystemClock
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.io.File
import java.util.UUID
import kotlin.math.log10

/**
 * Records a voice message to an m4a file in the cache, sampling the input level for a live
 * waveform, as iOS's `VoiceRecorder`. The caller samples it every 50 ms while recording.
 */
internal class VoiceRecorder(private val context: Context) {
    var isRecording by mutableStateOf(false)
        private set
    var elapsedMs by mutableLongStateOf(0L)
        private set
    /** Input levels in 0..1, one per [sample]. */
    val levels = mutableStateListOf<Float>()

    private var recorder: MediaRecorder? = null
    private var file: File? = null
    private var startedAt = 0L

    /** False when the microphone could not be opened (busy, or no permission). */
    fun start(): Boolean {
        if (isRecording) return true
        val out = File(context.cacheDir, "nativechat/voice").apply { mkdirs() }.resolve("voice-${UUID.randomUUID()}.m4a")
        val next = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) MediaRecorder(context) else @Suppress("DEPRECATION") MediaRecorder()
        return runCatching {
            next.setAudioSource(MediaRecorder.AudioSource.MIC)
            next.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            next.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            next.setAudioChannels(1)
            next.setAudioSamplingRate(44_100)
            next.setAudioEncodingBitRate(96_000)
            next.setOutputFile(out.path)
            next.prepare()
            next.start()
            recorder = next
            file = out
            levels.clear()
            elapsedMs = 0
            startedAt = SystemClock.elapsedRealtime()
            isRecording = true
        }.onFailure {
            next.release()
            out.delete()
        }.isSuccess
    }

    fun sample() {
        val current = recorder ?: return
        val amplitude = runCatching { current.maxAmplitude }.getOrDefault(0)
        // Roughly -50 dB..0 dB to 0..1, as iOS maps its meter.
        val decibels = if (amplitude > 0) 20f * log10(amplitude / 32767f) else -60f
        levels += ((decibels + 50f) / 50f).coerceIn(0f, 1f)
        elapsedMs = SystemClock.elapsedRealtime() - startedAt
    }

    /** A finished recording, not yet a note: `VoiceNoteStore.importRecording` gives it its id. */
    data class Recording(val file: File, val durationMs: Long, val waveform: List<Float>)

    /** The recording, or null when it was too short to keep (under half a second). */
    fun stop(): Recording? {
        val current = recorder ?: return null
        val out = file
        val duration = SystemClock.elapsedRealtime() - startedAt
        val waveform = waveform(levels)
        // stop() throws when nothing was recorded yet: a tap rather than a hold.
        val saved = runCatching { current.stop() }.isSuccess
        reset(current)
        if (!saved || duration < 500 || out == null) {
            out?.delete()
            return null
        }
        return Recording(out, duration, waveform)
    }

    fun cancel() {
        val current = recorder ?: return
        runCatching { current.stop() }
        reset(current)
        file?.delete()
    }

    private fun reset(current: MediaRecorder) {
        current.release()
        recorder = null
        isRecording = false
        elapsedMs = 0
        levels.clear()
    }

    companion object {
        /** Raw levels into [bars] bars, each the loudest of its stretch, scaled to the loudest bar. */
        fun waveform(levels: List<Float>, bars: Int = 40): List<Float> {
            if (levels.isEmpty()) return List(bars) { 0.1f }
            val result = List(bars) { bar ->
                val start = bar * levels.size / bars
                val end = minOf(levels.size, maxOf(start + 1, (bar + 1) * levels.size / bars))
                levels.subList(start, end).max()
            }
            val peak = maxOf(result.max(), 0.05f)
            return result.map { maxOf(0.08f, it / peak) }
        }
    }
}
