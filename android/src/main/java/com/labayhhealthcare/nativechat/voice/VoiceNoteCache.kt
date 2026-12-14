package com.labayhhealthcare.nativechat.voice

import java.io.File
import java.security.MessageDigest

/**
 * Voice-note audio on disk, under the app's cache dir (the system may purge it; a missing file is
 * downloaded again): remote audio keyed by its URI, and the user's own recordings.
 */
internal class VoiceNoteCache(root: File) {
    val folder = File(root, "nativechat/voice_notes")
    val recordings = File(root, "nativechat/recordings")

    fun cachedFile(uri: String): File? = fileFor(uri).takeIf { it.isFile && it.length() > 0 }

    /** Moves [source] in as the audio of [uri]; a rename fails across file systems, so copy then. */
    fun store(source: File, uri: String): File {
        folder.mkdirs()
        val target = fileFor(uri)
        if (!source.renameTo(target)) {
            source.copyTo(target, overwrite = true)
            source.delete()
        }
        return target
    }

    fun remove(uri: String) {
        fileFor(uri).delete()
    }

    private fun fileFor(uri: String) = File(folder, "${key(uri)}.audio")

    private companion object {
        fun key(uri: String): String =
            MessageDigest.getInstance("SHA-1").digest(uri.toByteArray()).joinToString("") { "%02x".format(it) }
    }
}
