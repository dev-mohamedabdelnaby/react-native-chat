package com.labayhhealthcare.nativechat.ui.attachments

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.labayhhealthcare.nativechat.chatFilesAuthority
import androidx.lifecycle.compose.LocalLifecycleOwner
import java.io.File

/**
 * The gallery's first tile, as iOS's `CameraTile`: the back camera live, with a camera glyph over
 * it. Tapping takes a photo with the system camera and hands it to [onPhoto].
 *
 * The app declares CAMERA for the live tile, and a declared but ungranted CAMERA makes the system
 * camera intent fail — so a tap without the permission asks for it first.
 */
@Composable
internal fun CameraTile(onPhoto: (Uri) -> Unit) {
    val context = LocalContext.current
    var granted by remember { mutableStateOf(context.hasCamera()) }
    var pending by remember { mutableStateOf<Uri?>(null) }
    val capture = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { saved ->
        pending?.takeIf { saved }?.let(onPhoto)
        pending = null
    }
    val takePhoto = {
        val uri = context.newCameraUri()
        pending = uri
        capture.launch(uri)
    }
    var wantsPhoto by remember { mutableStateOf(false) }
    val permission = rememberPermissionRequest(listOf(Manifest.permission.CAMERA)) {
        granted = context.hasCamera()
        // The tap that asked takes the photo once access comes.
        if (granted && wantsPhoto) takePhoto()
        wantsPhoto = false
    }

    Tile(onClick = { if (granted) takePhoto() else { wantsPhoto = true; permission.ask() } }) {
        Box(
            Modifier
                .fillMaxSize()
                .background(Color.Black)
                .semantics { contentDescription = "Open camera" },
            contentAlignment = Alignment.Center,
        ) {
            if (granted) CameraPreview()
            Icon(
                Icons.Rounded.PhotoCamera,
                null,
                Modifier.size(26.dp),
                tint = Color.White,
            )
        }
    }
}

/** The back camera, bound to the tile's lifecycle and released when it leaves the screen. */
@Composable
private fun CameraPreview() {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current
    val view = remember {
        PreviewView(context).apply {
            scaleType = PreviewView.ScaleType.FILL_CENTER
            // A TextureView, which the grid clips; the default SurfaceView drew over the sheet's
            // edge as the tile scrolled out.
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
        }
    }
    DisposableEffect(lifecycle) {
        val future = ProcessCameraProvider.getInstance(context)
        var provider: ProcessCameraProvider? = null
        val preview = Preview.Builder().build().also { it.surfaceProvider = view.surfaceProvider }
        future.addListener({
            provider = runCatching { future.get() }.getOrNull()
            // A device with no back camera, or one already in use, just shows the black tile.
            runCatching { provider?.bindToLifecycle(lifecycle, CameraSelector.DEFAULT_BACK_CAMERA, preview) }
        }, ContextCompat.getMainExecutor(context))
        onDispose { provider?.unbind(preview) }
    }
    AndroidView({ view }, Modifier.fillMaxSize())
}

private fun Context.hasCamera() =
    ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED

/** Where the system camera writes the photo: the app's cache, shared through its file provider. */
private fun Context.newCameraUri(): Uri {
    val file = File(cacheDir, "nativechat/camera").apply { mkdirs() }.resolve("photo-${System.currentTimeMillis()}.jpg")
    return FileProvider.getUriForFile(this, chatFilesAuthority, file)
}
