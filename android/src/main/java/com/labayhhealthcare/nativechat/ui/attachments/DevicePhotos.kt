package com.labayhhealthcare.nativechat.ui.attachments

import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.util.Size
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.DrawableRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import com.labayhhealthcare.nativechat.settings.GalleryFilter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** One photo or video in the device's library. [width] and [height] are 0 when unknown. */
internal data class DeviceMedia(
    val uri: String,
    val isVideo: Boolean = false,
    val durationMs: Long = 0,
    val width: Int = 0,
    val height: Int = 0,
)

/** Whether the app may read the device's media, and which items it can see. */
internal sealed interface DevicePhotosState {
    /**
     * [photos] are newest first. [partial] is Android 14's "selected photos only", where the
     * person can hand over more without changing the permission.
     */
    data class Granted(
        val photos: List<DeviceMedia>,
        val partial: Boolean,
        val requestMore: () -> Unit,
    ) : DevicePhotosState

    /** Access is off. The system dialog was offered as the sheet opened; [openSettings] is the way after. */
    data class Denied(val openSettings: () -> Unit) : DevicePhotosState
}

/** What the sheet's grid draws. */
internal sealed interface GridItem {
    data class Photo(val media: DeviceMedia) : GridItem
    data class Sample(@DrawableRes val res: Int) : GridItem
    data object GrantMore : GridItem
}


/**
 * The grid's contents. Access denied, or nothing to show, leaves it empty; a partial grant puts the row that asks for more at the front.
 */
internal fun attachmentGridItems(state: DevicePhotosState): List<GridItem> = when (state) {
    is DevicePhotosState.Denied -> emptyList()
    is DevicePhotosState.Granted -> when {
        state.photos.isEmpty() -> emptyList()
        state.partial -> listOf(GridItem.GrantMore) + state.photos.map(GridItem::Photo)
        else -> state.photos.map(GridItem::Photo)
    }
}

/** The permissions this device's Android version uses to read what [filter] lists. */
private fun mediaPermissions(filter: GalleryFilter): List<String> = when {
    Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU -> listOfNotNull(
        Manifest.permission.READ_MEDIA_IMAGES,
        Manifest.permission.READ_MEDIA_VIDEO.takeIf { filter == GalleryFilter.PhotosAndVideos },
    )
    else -> listOf(Manifest.permission.READ_EXTERNAL_STORAGE)
}

/** Android 14 and later: the person may hand over only the items they pick. */
private val partialPermission: String?
    get() = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
        Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED
    } else {
        null
    }

private fun Context.has(permission: String) =
    ContextCompat.checkSelfPermission(this, permission) == PackageManager.PERMISSION_GRANTED

@Composable
internal fun rememberDevicePhotos(filter: GalleryFilter = GalleryFilter.PhotosOnly): DevicePhotosState {
    val context = LocalContext.current
    val permissions = mediaPermissions(filter)
    // Photos are the floor: videos the person declined just stay out of the grid.
    val photoPermission = permissions.first()
    var granted by remember { mutableStateOf(context.has(photoPermission)) }
    var partial by remember { mutableStateOf(partialPermission?.let(context::has) == true) }
    var photos by remember { mutableStateOf(emptyList<DeviceMedia>()) }
    var reload by remember { mutableStateOf(0) }

    val request = rememberPermissionRequest(permissions + listOfNotNull(partialPermission)) {
        val nowGranted = context.has(photoPermission)
        val nowPartial = partialPermission?.let(context::has) == true
        if (nowGranted != granted || nowPartial != partial) reload++
        granted = nowGranted
        partial = nowPartial
    }
    val ask = request.ask
    // Opening the sheet is the moment to ask, as Telegram and WhatsApp do; once per sheet.
    LaunchedEffect(Unit) { if (!granted && !partial) ask() }

    LaunchedEffect(granted, partial, reload, filter) {
        photos = if (granted || partial) withContext(Dispatchers.IO) { context.queryMedia(filter) } else emptyList()
    }

    // A partial grant is still a grant: it just shows fewer items and a way to add more.
    return if (granted || partial) {
        DevicePhotosState.Granted(photos, partial = partial && !granted, requestMore = ask)
    } else {
        DevicePhotosState.Denied(openSettings = request.openSettings)
    }
}

/** The device's images, and videos when [filter] says so, newest first — up to 300, as iOS. */
private fun Context.queryMedia(filter: GalleryFilter, limit: Int = 300): List<DeviceMedia> {
    val files = MediaStore.Files.getContentUri("external")
    val types = buildList {
        add(MediaStore.Files.FileColumns.MEDIA_TYPE_IMAGE)
        if (filter == GalleryFilter.PhotosAndVideos) add(MediaStore.Files.FileColumns.MEDIA_TYPE_VIDEO)
    }
    val projection = arrayOf(
        MediaStore.Files.FileColumns._ID,
        MediaStore.Files.FileColumns.MEDIA_TYPE,
        MediaStore.Video.VideoColumns.DURATION,
        MediaStore.MediaColumns.WIDTH,
        MediaStore.MediaColumns.HEIGHT,
    )
    val selection = "${MediaStore.Files.FileColumns.MEDIA_TYPE} IN (${types.joinToString { "?" }})"
    val order = "${MediaStore.MediaColumns.DATE_ADDED} DESC"
    return runCatching {
        contentResolver.query(files, projection, selection, types.map(Int::toString).toTypedArray(), order)?.use { cursor ->
            val id = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns._ID)
            val type = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns.MEDIA_TYPE)
            val duration = cursor.getColumnIndexOrThrow(MediaStore.Video.VideoColumns.DURATION)
            val width = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.WIDTH)
            val height = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.HEIGHT)
            buildList {
                while (cursor.moveToNext() && size < limit) {
                    val video = cursor.getInt(type) == MediaStore.Files.FileColumns.MEDIA_TYPE_VIDEO
                    val base = if (video) MediaStore.Video.Media.EXTERNAL_CONTENT_URI else MediaStore.Images.Media.EXTERNAL_CONTENT_URI
                    add(
                        DeviceMedia(
                            uri = ContentUris.withAppendedId(base, cursor.getLong(id)).toString(),
                            isVideo = video,
                            durationMs = if (video) cursor.getLong(duration) else 0,
                            width = cursor.getInt(width),
                            height = cursor.getInt(height),
                        ),
                    )
                }
            }
        }.orEmpty()
    }.getOrDefault(emptyList())
}

/** A video's poster frame. Coil decodes images only, so videos get the platform's thumbnail. */
@Composable
internal fun rememberVideoThumbnail(uri: String): State<Bitmap?> {
    val context = LocalContext.current
    return produceState<Bitmap?>(null, uri) {
        value = withContext(Dispatchers.IO) {
            runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    context.contentResolver.loadThumbnail(Uri.parse(uri), Size(360, 360), null)
                } else {
                    @Suppress("DEPRECATION")
                    MediaStore.Video.Thumbnails.getThumbnail(
                        context.contentResolver,
                        ContentUris.parseId(Uri.parse(uri)),
                        MediaStore.Video.Thumbnails.MINI_KIND,
                        null,
                    )
                }
            }.getOrNull()
        }
    }
}
