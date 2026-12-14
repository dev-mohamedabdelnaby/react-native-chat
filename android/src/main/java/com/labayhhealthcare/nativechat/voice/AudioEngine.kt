package com.labayhhealthcare.nativechat.voice

import android.content.Context
import android.net.Uri
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import kotlinx.coroutines.suspendCancellableCoroutine
import java.io.File
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/** What [VoicePlayer] needs from an audio player; tests swap in a fake. Main thread only. */
internal interface AudioEngine {
    /** Opens [file], returning once it is ready to play. */
    suspend fun load(file: File)
    fun play()
    fun pause()
    fun seekTo(ms: Long)
    val positionMs: Long
    fun setSpeed(rate: Float)
    /** Unloads whatever is open. */
    fun stop()
    fun release()

    /** The note reached its end. */
    var onEnded: () -> Unit

    /** Something else took the audio (a call, another app) or the headphones came out. */
    var onInterrupted: () -> Unit
}

/**
 * Media3's ExoPlayer: it reads and decodes on its own playback thread, so loading never holds up
 * the main one. Audio focus (as speech) and "becoming noisy" are ExoPlayer's own handling; both
 * pause it, which is reported through [onInterrupted] so the player keeps the place.
 */
internal class ExoAudioEngine(context: Context) : AudioEngine {
    private val player = ExoPlayer.Builder(context.applicationContext)
        .setAudioAttributes(
            AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_SPEECH).build(),
            /* handleAudioFocus = */ true,
        )
        .setHandleAudioBecomingNoisy(true)
        .build()

    override var onEnded: () -> Unit = {}
    override var onInterrupted: () -> Unit = {}

    init {
        player.addListener(object : Player.Listener {
            override fun onPlaybackStateChanged(state: Int) {
                if (state == Player.STATE_ENDED) onEnded()
            }

            override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
                if (!playWhenReady && (
                        reason == Player.PLAY_WHEN_READY_CHANGE_REASON_AUDIO_FOCUS_LOSS ||
                            reason == Player.PLAY_WHEN_READY_CHANGE_REASON_AUDIO_BECOMING_NOISY
                        )
                ) onInterrupted()
            }
        })
    }

    override suspend fun load(file: File) = suspendCancellableCoroutine { done ->
        val listener = object : Player.Listener {
            override fun onPlaybackStateChanged(state: Int) {
                if (state == Player.STATE_READY) {
                    player.removeListener(this)
                    if (done.isActive) done.resume(Unit)
                }
            }

            override fun onPlayerError(error: PlaybackException) {
                player.removeListener(this)
                if (done.isActive) done.resumeWithException(error)
            }
        }
        player.addListener(listener)
        player.playWhenReady = false
        player.setMediaItem(MediaItem.fromUri(Uri.fromFile(file)))
        player.prepare()
        // Cancelled from the main thread (a pause, a sign-out); VoicePlayer unloads the player then.
        done.invokeOnCancellation { player.removeListener(listener) }
    }

    override fun play() { player.play() }
    override fun pause() { player.pause() }
    override fun seekTo(ms: Long) = player.seekTo(ms)
    override val positionMs: Long get() = player.currentPosition
    override fun setSpeed(rate: Float) = player.setPlaybackSpeed(rate)
    override fun stop() {
        player.stop()
        player.clearMediaItems()
    }
    override fun release() = player.release()
}
