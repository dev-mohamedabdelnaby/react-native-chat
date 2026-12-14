package com.labayhhealthcare.nativechat

import coil3.SingletonImageLoader
import com.facebook.react.bridge.Promise
import com.facebook.react.bridge.ReactApplicationContext
import com.facebook.react.module.annotations.ReactModule
import java.io.File
import kotlin.concurrent.thread

/** `clearChatCache()`: everything the library wrote lives under `cacheDir/nativechat`. */
@ReactModule(name = ChatCacheModule.NAME)
internal class ChatCacheModule(context: ReactApplicationContext) : NativeChatCacheSpec(context) {

  override fun getName() = NAME

  override fun clear(promise: Promise) {
    val context = reactApplicationContext
    // File deletion off the JS thread; a big voice-note cache takes a moment.
    thread(name = "nativechat-clear") {
      try {
        File(context.cacheDir, "nativechat").deleteRecursively()
        // Coil keeps the bubbles' images in its own caches: the library is their only user
        // unless the app uses Coil's singleton too, in which case its images go as well.
        SingletonImageLoader.get(context).apply {
          memoryCache?.clear()
          diskCache?.clear()
        }
        promise.resolve(null)
      } catch (e: Exception) {
        promise.reject("E_CLEAR_CACHE", e.message, e)
      }
    }
  }

  companion object {
    const val NAME = "ChatCache"
  }
}
