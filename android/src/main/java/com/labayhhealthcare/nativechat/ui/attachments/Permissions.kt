package com.labayhhealthcare.nativechat.ui.attachments

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.app.ActivityCompat
import androidx.lifecycle.compose.LifecycleResumeEffect

/** A runtime permission ask. [blocked]: Android will not show its dialog again, so [ask] opens Settings. */
internal class PermissionRequest(val blocked: Boolean, val ask: () -> Unit, val openSettings: () -> Unit)

/**
 * Asks for [permissions], the first of which decides. [onChange] runs after each answer and each
 * time the screen resumes, so access turned on in Settings shows up on the way back.
 */
@Composable
internal fun rememberPermissionRequest(permissions: List<String>, onChange: () -> Unit): PermissionRequest {
    val context = LocalContext.current
    // The host provides the React activity as the registry owner; the context is React's, not it.
    val activity = LocalActivityResultRegistryOwner.current as? Activity
    val changed by rememberUpdatedState(onChange)
    var blocked by remember { mutableStateOf(false) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { results ->
        val first = permissions.first()
        // Denied with no rationale to show means "don't ask again": only Settings can grant it now.
        blocked = results[first] != true && activity != null &&
            !ActivityCompat.shouldShowRequestPermissionRationale(activity, first)
        changed()
    }
    LifecycleResumeEffect(Unit) {
        changed()
        onPauseOrDispose {}
    }
    return PermissionRequest(
        blocked = blocked,
        ask = { if (blocked) context.openAppSettings() else launcher.launch(permissions.toTypedArray()) },
        openSettings = context::openAppSettings,
    )
}

private fun Context.openAppSettings() = startActivity(
    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", packageName, null))
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
)
