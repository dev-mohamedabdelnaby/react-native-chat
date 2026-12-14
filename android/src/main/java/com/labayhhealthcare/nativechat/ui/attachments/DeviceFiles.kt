package com.labayhhealthcare.nativechat.ui.attachments

import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.Manifest
import android.content.pm.PackageManager
import android.os.Environment
import android.provider.MediaStore
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.labayhhealthcare.nativechat.model.FileAttachment
import com.labayhhealthcare.nativechat.ui.AppListRow
import com.labayhhealthcare.nativechat.ui.AppListSection
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** A document on the device, newest first in the Files tab. */
internal data class DeviceFile(val uri: Uri, val name: String, val size: Long, val modified: Instant)

/**
 * The Files tab, as Telegram's file picker: the system file browser, then every document on the
 * device, newest first. Android shows an app other
 * apps' documents only with "All files access"; until it is granted, a row asks for it and the
 * browser still reaches everything.
 */
@Composable
internal fun FilesTab(modifier: Modifier, bottomPadding: Dp, onPickFiles: (List<FileAttachment>) -> Unit) {
    val context = LocalContext.current
    val resolver = context.contentResolver
    val browse = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        if (uris.isNotEmpty()) onPickFiles(uris.map { fileAttachment(resolver, it) })
    }
    // Checked again on every return, so coming back from Settings fills the list.
    var allFiles by remember { mutableStateOf(context.hasAllFilesAccess()) }
    // Settings can only grant "All files access" to an app that declares it.
    val canAskAllFiles = remember { context.declares(Manifest.permission.MANAGE_EXTERNAL_STORAGE) }
    LifecycleResumeEffect(Unit) {
        allFiles = context.hasAllFilesAccess()
        onPauseOrDispose { }
    }
    val files by produceState<List<DeviceFile>?>(null, allFiles) {
        value = withContext(Dispatchers.IO) { runCatching { context.queryDocuments() }.getOrDefault(emptyList()) }
    }

    LazyColumn(modifier.fillMaxWidth(), contentPadding = PaddingValues(bottom = 16.dp + bottomPadding)) {
        item {
            AppListSection {
                SourceRow(
                    Icons.Rounded.FolderOpen,
                    Color(0.3f, 0.73f, 0.4f),
                    "Browse Files",
                    "Any file on this device or in the cloud",
                    divider = !allFiles && canAskAllFiles,
                ) { browse.launch(arrayOf("*/*")) }
                if (!allFiles && canAskAllFiles) {
                    SourceRow(
                        Icons.Rounded.Lock,
                        Color(0.33f, 0.6f, 0.95f),
                        "Show All Documents",
                        "Allow access to all files to list every PDF, document and archive here",
                        divider = false,
                    ) { context.openAllFilesSettings() }
                }
            }
        }
        val list = files
        if (list != null && list.isNotEmpty()) {
            item {
                Text(
                    "Recent files",
                    Modifier.padding(start = 20.dp, end = 20.dp, top = 18.dp, bottom = 4.dp),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            items(list, key = { it.uri.toString() }) { file ->
                FileRow(file) { onPickFiles(listOf(FileAttachment(file.uri, file.name, file.size))) }
            }
        } else if (list != null && allFiles) {
            item {
                Text(
                    "No documents on this device yet.",
                    Modifier.fillMaxWidth().padding(24.dp),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun SourceRow(
    icon: ImageVector,
    color: Color,
    title: String,
    subtitle: String,
    divider: Boolean = true,
    onClick: () -> Unit,
) {
    AppListRow(Modifier.clickable(onClick = onClick), divider = divider) {
        Box(Modifier.size(40.dp).background(color, CircleShape), contentAlignment = Alignment.Center) {
            Icon(icon, null, Modifier.size(22.dp), tint = Color.White)
        }
        Column(Modifier.weight(1f).padding(start = 14.dp)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

private val FileDate = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.getDefault())

@Composable
private fun FileRow(file: DeviceFile, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        FileTypeIcon(file.name)
        Column(Modifier.weight(1f)) {
            Text(
                file.name,
                style = MaterialTheme.typography.bodyLarge,
                maxLines = 1,
                overflow = TextOverflow.MiddleEllipsis,
            )
            Text(
                "${fileSizeLabel(file.size)} · ${FileDate.format(file.modified.atZone(ZoneId.systemDefault()))}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** Telegram's document glyph: a tile in the type's colour carrying its extension. */
@Composable
internal fun FileTypeIcon(name: String) {
    val extension = name.substringAfterLast('.', "").lowercase()
    Box(
        Modifier.size(44.dp).background(fileColor(extension), RoundedCornerShape(8.dp)),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            extension.take(4).ifEmpty { "?" },
            color = Color.White,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
        )
    }
}

internal fun fileColor(extension: String): Color = when (extension) {
    "pdf" -> Color(0.9f, 0.33f, 0.33f)
    "xls", "xlsx", "csv", "ods", "numbers", "apk" -> Color(0.3f, 0.7f, 0.4f)
    "ppt", "pptx", "odp", "key" -> Color(0.95f, 0.55f, 0.25f)
    "zip", "rar", "7z", "tar", "gz" -> Color(0.6f, 0.45f, 0.85f)
    else -> Color(0.33f, 0.6f, 0.95f)
}

private fun fileSizeLabel(bytes: Long): String = when {
    bytes >= 1L shl 20 -> String.format(Locale.getDefault(), "%.1f MB", bytes / 1048576.0)
    bytes >= 1L shl 10 -> String.format(Locale.getDefault(), "%.1f KB", bytes / 1024.0)
    else -> "$bytes B"
}

// shortcut: below Android 11 the storage permission the gallery asks for already lists documents.
private fun Context.hasAllFilesAccess() =
    Build.VERSION.SDK_INT < Build.VERSION_CODES.R || Environment.isExternalStorageManager()

private fun Context.declares(permission: String) = runCatching {
    packageManager.getPackageInfo(packageName, PackageManager.GET_PERMISSIONS).requestedPermissions.orEmpty().contains(permission)
}.getOrDefault(false)

private fun Context.openAllFilesSettings() {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return
    val forApp = Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, Uri.parse("package:$packageName"))
    runCatching { startActivity(forApp) }
        .recoverCatching { startActivity(Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION)) }
}

private val DocumentTypes = listOf(
    "application/pdf", "application/msword", "application/rtf", "application/epub+zip",
    "application/zip", "application/x-zip-compressed", "application/vnd.rar", "application/x-rar-compressed",
    "application/x-7z-compressed", "application/vnd.android.package-archive",
)
private val DocumentFamilies = listOf(
    "application/vnd.openxmlformats-officedocument.%", "application/vnd.ms-%",
    "application/vnd.oasis.opendocument.%", "text/%",
)

/** Documents, archives and text files the device lists, newest first; at most 300. */
private fun Context.queryDocuments(): List<DeviceFile> {
    val collection = MediaStore.Files.getContentUri("external")
    val selection = (DocumentTypes.map { "${MediaStore.Files.FileColumns.MIME_TYPE} = ?" } +
        DocumentFamilies.map { "${MediaStore.Files.FileColumns.MIME_TYPE} LIKE ?" }).joinToString(" OR ")
    val projection = arrayOf(
        MediaStore.Files.FileColumns._ID,
        MediaStore.Files.FileColumns.DISPLAY_NAME,
        MediaStore.Files.FileColumns.SIZE,
        MediaStore.Files.FileColumns.DATE_MODIFIED,
    )
    val files = mutableListOf<DeviceFile>()
    contentResolver.query(
        collection, projection, selection, (DocumentTypes + DocumentFamilies).toTypedArray(),
        "${MediaStore.Files.FileColumns.DATE_MODIFIED} DESC",
    )?.use { cursor ->
        while (cursor.moveToNext() && files.size < 300) {
            val name = cursor.getString(1) ?: continue
            files += DeviceFile(
                uri = ContentUris.withAppendedId(collection, cursor.getLong(0)),
                name = name,
                size = cursor.getLong(2),
                modified = Instant.ofEpochSecond(cursor.getLong(3)),
            )
        }
    }
    return files
}
