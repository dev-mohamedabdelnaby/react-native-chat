package com.labayhhealthcare.nativechat

import androidx.core.content.FileProvider

/** Shares the camera's photos and the viewer's files; see the manifest for why it is a subclass. */
internal class ChatFileProvider : FileProvider()

internal val android.content.Context.chatFilesAuthority get() = "$packageName.nativechat.files"
