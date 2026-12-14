package com.labayhhealthcare.nativechat.voice

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/** Copies a voice note's audio from the URI the app gave it: http(s), content or file. */
internal class AudioSource(private val context: Context) {
    suspend fun download(uri: String, to: File) = withContext(Dispatchers.IO) {
        val parsed = Uri.parse(uri)
        val input = when (parsed.scheme) {
            "http", "https" -> (URL(uri).openConnection() as HttpURLConnection).run {
                connectTimeout = 15_000
                readTimeout = 30_000
                if (responseCode !in 200..299) throw IOException("HTTP $responseCode for $uri")
                inputStream
            }
            else -> context.contentResolver.openInputStream(parsed) ?: throw IOException("Can't open $uri")
        }
        input.use { from -> to.outputStream().use { from.copyTo(it) } }
    }
}

/** A `file://` URI or a bare path, as the composer's own recordings are: playable where it is. */
internal fun localFileOf(uri: String): File? {
    val parsed = Uri.parse(uri)
    val path = when (parsed.scheme) {
        null -> uri
        "file" -> parsed.path
        else -> null
    } ?: return null
    return File(path).takeIf { it.isFile }
}
