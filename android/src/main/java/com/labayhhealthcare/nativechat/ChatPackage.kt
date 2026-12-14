package com.labayhhealthcare.nativechat

import com.facebook.react.BaseReactPackage
import com.facebook.react.bridge.NativeModule
import com.facebook.react.bridge.ReactApplicationContext
import com.facebook.react.module.model.ReactModuleInfo
import com.facebook.react.module.model.ReactModuleInfoProvider
import com.facebook.react.uimanager.ViewManager

class ChatPackage : BaseReactPackage() {
  override fun createViewManagers(reactContext: ReactApplicationContext): List<ViewManager<*, *>> =
    listOf(ChatScreenManager())

  override fun getModule(name: String, reactContext: ReactApplicationContext): NativeModule? =
    when (name) {
      ChatCacheModule.NAME -> ChatCacheModule(reactContext)
      ChatColorPickerModule.NAME -> ChatColorPickerModule(reactContext)
      else -> null
    }

  override fun getReactModuleInfoProvider() = ReactModuleInfoProvider {
    listOf(ChatCacheModule.NAME to ChatCacheModule::class, ChatColorPickerModule.NAME to ChatColorPickerModule::class)
      .associate { (name, type) ->
        name to ReactModuleInfo(
          name,
          type.java.name,
          false, // canOverrideExistingModule
          false, // needsEagerInit
          false, // isCxxModule
          true, // isTurboModule
        )
      }
  }
}
