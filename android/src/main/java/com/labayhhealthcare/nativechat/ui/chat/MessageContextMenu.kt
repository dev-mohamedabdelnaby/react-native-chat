package com.labayhhealthcare.nativechat.ui.chat

import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Forward
import androidx.compose.material.icons.automirrored.rounded.Reply
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.labayhhealthcare.nativechat.model.DeliveryStatus
import com.labayhhealthcare.nativechat.model.Message
import com.labayhhealthcare.nativechat.settings.GlassPart
import com.labayhhealthcare.nativechat.ui.AppContextMenu
import com.labayhhealthcare.nativechat.ui.AppMenuDivider
import com.labayhhealthcare.nativechat.ui.AppMenuHeader
import com.labayhhealthcare.nativechat.ui.AppMenuItem
import com.labayhhealthcare.nativechat.ui.appIcon
import com.labayhhealthcare.nativechat.ui.appGlass
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** The reactions the chat offers, in the iOS app's order. */
private val Reactions = listOf("❤️", "👍", "👎", "🔥", "🥰", "👏", "😁")

private val MenuDateFormat = DateTimeFormatter.ofPattern("d MMM, h:mm a", Locale.getDefault())

/** Long-press a bubble: it rises out of the conversation, reactions above it and actions below. */
@Composable
internal fun MessageContextMenu(
    message: Message,
    isGroup: Boolean,
    contactName: String,
    onReact: (String) -> Unit,
    /** `reply`, `copy`, `save`, `edit`, `pin` or `forward`: reported, never performed here. */
    onAction: (String) -> Unit,
    onRetry: () -> Unit,
    onDelete: (forEveryone: Boolean) -> Unit,
    modifier: Modifier = Modifier,
    // A tap on the bubble: a photo opens full screen.
    onTap: () -> Unit = {},
    // Drawn twice: in the list, and lifted over it while the menu is open (isPreview).
    bubble: @Composable (isPreview: Boolean) -> Unit,
) {
    val focus = LocalFocusManager.current
    val tap by rememberUpdatedState(onTap)
    val haptics = LocalHapticFeedback.current
    var confirmingDelete by remember { mutableStateOf(false) }
    // Delete waits for the menu to close, as on iOS: the dust starts from the bubble in its place.
    var pendingDelete by remember { mutableStateOf<Boolean?>(null) }

    Frosted(GlassPart.ContextMenu) {
    AppContextMenu(
        modifier = modifier,
        onClosed = {
            // Closed from the delete choices (a tap outside, back): the next long-press opens
            // the menu itself again. Reset once it has gone, so it doesn't switch while closing.
            confirmingDelete = false
            pendingDelete?.let { pendingDelete = null; onDelete(it) }
        },
        preview = { bubble(true) },
        accessory = { dismiss ->
            // The app takes the reaction off again when it is the one already marked mine.
            ReactionBar(message.myReaction) { emoji -> confirmingDelete = false; dismiss(); onReact(emoji) }
        },
        anchor = { open ->
            Box(
                Modifier.pointerInput(open) {
                    detectTapGestures(onTap = { tap() }, onLongPress = {
                        // The keyboard goes as the bubble lifts, as on iOS.
                        focus.clearFocus()
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        open()
                    })
                },
            ) { bubble(false) }
        },
    ) { dismiss ->
        val close = { confirmingDelete = false; dismiss() }
        if (confirmingDelete) {
            AppMenuItem(
                if (isGroup) "Delete for everyone" else "Delete for me and $contactName",
                { pendingDelete = true; close() },
                destructive = true,
            )
            AppMenuDivider()
            AppMenuItem("Delete for me", { pendingDelete = false; close() }, destructive = true)
        } else {
            AppMenuHeader(MenuDateFormat.format(message.date.atZone(ZoneId.systemDefault())))
            if (message.status == DeliveryStatus.Failed) {
                AppMenuItem("Retry", { close(); onRetry() }, appIcon("arrow.clockwise", Icons.Rounded.Refresh))
            }
            if (!message.deleted) {
                AppMenuItem("Reply", { close(); onAction("reply") }, appIcon("arrowshape.turn.up.backward", Icons.AutoMirrored.Rounded.Reply))
                if (message.text.isNotEmpty()) {
                    AppMenuItem("Copy", { close(); onAction("copy") }, appIcon("doc.on.doc", Icons.Rounded.ContentCopy))
                }
                if (message.isOutgoing && message.text.isNotEmpty() && message.card == null) {
                    AppMenuItem("Edit", { close(); onAction("edit") }, appIcon("pencil", Icons.Rounded.Edit))
                }
                if (message.hasImage || message.file != null) {
                    AppMenuItem("Save", { close(); onAction("save") }, appIcon("square.and.arrow.down", Icons.Rounded.Download))
                }
                AppMenuItem(
                    if (message.pinned) "Unpin" else "Pin",
                    { close(); onAction("pin") },
                    appIcon(if (message.pinned) "pin.slash" else "pin", Icons.Rounded.PushPin),
                )
                AppMenuItem("Forward", { close(); onAction("forward") }, appIcon("arrowshape.turn.up.forward", Icons.AutoMirrored.Rounded.Forward))
            }
            AppMenuItem("Delete", { confirmingDelete = true }, appIcon("trash", Icons.Rounded.Delete), destructive = true)
        }
    }
    }
}

/** iOS's reaction capsule: 310 × 50, the one I already picked ringed. */
@Composable
private fun ReactionBar(mine: String?, onPick: (String) -> Unit) {
    Row(
        Modifier.size(310.dp, 50.dp).appGlass(),
        horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Reactions.forEach { emoji ->
            Box(
                Modifier
                    .size(38.dp, 40.dp)
                    .background(
                        if (emoji == mine) Color.White.copy(alpha = 0.2f) else Color.Transparent,
                        CircleShape,
                    )
                    .clickable { onPick(emoji) },
                contentAlignment = Alignment.Center,
            ) {
                Text(emoji, fontSize = 28.sp)
            }
        }
    }
}
