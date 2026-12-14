package com.labayhhealthcare.nativechat.ui.chat

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Reply
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ProcessLifecycleOwner
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.compose.ui.draw.clip
import coil3.compose.AsyncImage
import com.labayhhealthcare.nativechat.chat.ChatAction
import com.labayhhealthcare.nativechat.ui.appIsMaterial
import com.labayhhealthcare.nativechat.ui.AppBottomEdge
import com.labayhhealthcare.nativechat.ui.appStyle
import com.labayhhealthcare.nativechat.ui.AppStyled
import com.labayhhealthcare.nativechat.ui.AppMenuItem
import com.labayhhealthcare.nativechat.ui.AppContextMenu
import com.labayhhealthcare.nativechat.ui.AppDialogAction
import com.labayhhealthcare.nativechat.ui.AppDialog
import com.labayhhealthcare.nativechat.ui.appIcon
import com.labayhhealthcare.nativechat.ui.AppIconButton
import com.labayhhealthcare.nativechat.settings.GlassPart
import com.labayhhealthcare.nativechat.chat.HeaderMenuItem
import androidx.compose.material.icons.outlined.Circle
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.rounded.Call
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.EaseOut
import androidx.compose.animation.fadeOut
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.AnimatedVisibility
import com.labayhhealthcare.nativechat.ui.media.ChatImageViewer
import com.labayhhealthcare.nativechat.model.VideoAttachment
import androidx.compose.ui.geometry.Rect
import android.net.Uri
import com.labayhhealthcare.nativechat.chat.ChatCommand
import androidx.compose.ui.focus.FocusRequester
import kotlinx.coroutines.flow.Flow
import com.labayhhealthcare.nativechat.chat.ChatMessage
import com.labayhhealthcare.nativechat.model.ChatColors
import com.labayhhealthcare.nativechat.model.Contact
import com.labayhhealthcare.nativechat.model.Message
import com.labayhhealthcare.nativechat.model.PendingAttachment
import com.labayhhealthcare.nativechat.model.toMessage
import com.labayhhealthcare.nativechat.settings.LocalAppearance
import com.labayhhealthcare.nativechat.ui.AppScreen
import com.labayhhealthcare.nativechat.ui.attachments.AttachmentSheet
import com.labayhhealthcare.nativechat.voice.LocalVoicePlayer
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.abs

/**
 * The chat, drawn from the `messages` prop. Everything the user does that changes the app's data
 * goes out through [onAction]; the screen keeps only what is its own: the draft, the reply or edit
 * in progress, what is waiting to be sent, and which pin the bar shows.
 */
@Composable
internal fun ChatScreen(
    thread: List<ChatMessage>,
    title: String,
    subtitle: String,
    avatarUri: String,
    typing: Boolean,
    composer: Boolean,
    placeholder: String,
    slowMotion: Float,
    commands: Flow<ChatCommand>,
    onAction: (ChatAction) -> Unit,
    /** The app handles calls; otherwise the call button says they are not available yet. */
    callEnabled: Boolean = false,
    headerMenu: List<HeaderMenuItem> = emptyList(),
    /** The first page is not in yet: placeholder bubbles. */
    loading: Boolean = false,
    /** Older messages exist: placeholder bubbles above the oldest while they load. */
    hasMore: Boolean = false,
) {
    var callUnavailable by remember { mutableStateOf(false) }
    val emit by rememberUpdatedState(onAction)
    val appearance = LocalAppearance.current
    val dark = isSystemInDarkTheme()
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val focus = LocalFocusManager.current
    // The photo open full screen (message id and which of its photos), and where each photo sits
    // on screen for it to fly out of.
    var viewing by remember { mutableStateOf<Pair<String, Int>?>(null) }
    // The viewer's window has drawn the photo over its bubble, which can hide its own.
    var viewerCovers by remember { mutableStateOf(false) }
    val photoFrames = remember { mutableMapOf<String, Rect>() }
    val density = LocalDensity.current
    val dust = remember { DustState() }
    dust.slowMotion = slowMotion

    // Bubbles whose dust has played: hidden until the app drops their rows, as `onDelete` asks.
    val deleting = remember { mutableStateListOf<String>() }
    val rows = remember(thread, deleting.toList()) { chatRows(thread.filter { it.id !in deleting }) }
    val messages = remember(rows) { rows.filterIsInstance<ChatRow.Item>().map { it.message }.reversed() }
    val contact = remember(title, avatarUri, messages) {
        Contact(title, avatarUri, isGroup = messages.any { !it.isOutgoing && it.authorName != null })
    }

    var draft by remember { mutableStateOf("") }
    var replyingTo by remember { mutableStateOf<Message?>(null) }
    var editing by remember { mutableStateOf<Message?>(null) }
    val pending = remember { mutableStateListOf<PendingAttachment>() }
    var showAttachments by remember { mutableStateOf(false) }
    var pinnedIndex by remember { mutableIntStateOf(0) }
    var highlightedId by remember { mutableStateOf<String?>(null) }
    var composerHeight by remember { mutableIntStateOf(0) }
    var topBarInset by remember { mutableStateOf(0.dp) }
    var pinHeight by remember { mutableIntStateOf(0) }

    // Playback doesn't outlive the screen: leaving it, or the app going to the background, pauses
    // and keeps the place for the next play.
    val player = LocalVoicePlayer.current
    DisposableEffect(player) { onDispose { player.pause() } }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP, ProcessLifecycleOwner.get()) { player.pause() }

    // Presence for the app: the draft became non-empty, or emptied. Not on first show.
    val composing = draft.isNotBlank()
    val lastComposing = remember { booleanArrayOf(false) }
    LaunchedEffect(composing) {
        if (composing != lastComposing[0]) {
            lastComposing[0] = composing
            emit(ChatAction.Typing(composing))
        }
    }

    // Dragging the chat puts the keyboard away, as iOS's interactive dismissal does.
    val dragging by listState.interactionSource.collectIsDraggedAsState()
    LaunchedEffect(dragging) { if (dragging) focus.clearFocus() }

    // Older messages are asked for once each time the top of the loaded window comes into view.
    val atTop by remember {
        derivedStateOf {
            val info = listState.layoutInfo
            info.totalItemsCount > 0 && info.visibleItemsInfo.lastOrNull()?.index == info.totalItemsCount - 1
        }
    }
    LaunchedEffect(atTop, rows.size) { if (atTop && rows.isNotEmpty()) emit(ChatAction.LoadMore) }

    val pinned = messages.filter { it.pinned }
    LaunchedEffect(pinned.size) { pinnedIndex = (pinned.size - 1).coerceAtLeast(0) }

    // A new bubble at the bottom while the reader is there: the list stays pinned to the bottom
    // in the same frame, so the bubble appears in place and the rest glide up.
    val bottomKey = if (typing) "typing" else rows.firstOrNull()?.key
    val lastBottomKey = remember { arrayOfNulls<Any>(1) }
    SideEffect {
        if (bottomKey != lastBottomKey[0]) {
            if (listState.firstVisibleItemIndex == 0 && listState.firstVisibleItemScrollOffset == 0) {
                listState.requestScrollToItem(0)
            }
            lastBottomKey[0] = bottomKey
        }
    }
    // My own message always brings the thread down to it, wherever the reader was.
    val newestMine = messages.lastOrNull()?.takeIf { it.isOutgoing }?.id
    LaunchedEffect(newestMine) { if (newestMine != null) listState.animateScrollToItem(0) }
    // Focusing or typing in the field brings the thread to its end, as iOS does.
    val focusedOrTyping = composing
    LaunchedEffect(focusedOrTyping) { if (focusedOrTyping && listState.firstVisibleItemIndex > 0) listState.animateScrollToItem(0) }

    fun sendNow(text: String, attachments: List<PendingAttachment>, replyTo: String?) {
        emit(ChatAction.Send(outgoingJson(text, attachments, replyTo)))
    }

    val send: () -> Unit = {
        val text = draft.trim()
        val edited = editing
        if (edited != null) {
            if (text.isNotEmpty() && text != edited.text) emit(ChatAction.Edit(edited.id, text))
            editing = null
            draft = ""
        } else if (text.isNotEmpty() || pending.isNotEmpty()) {
            sendNow(text, pending.toList(), replyingTo?.id)
            draft = ""
            pending.clear()
            replyingTo = null
        }
    }

    // A loaded original scrolls into view and flashes; one outside the window is the app's to load.
    val jumpTo: (String) -> Unit = { id ->
        val index = rows.indexOfFirst { it is ChatRow.Item && it.message.id == id }
        if (index < 0) emit(ChatAction.JumpTo(id)) else scope.launch {
            listState.glideTo(index)
            highlightedId = id
            delay(1200)
            if (highlightedId == id) highlightedId = null
        }
    }

    val fieldFocus = remember { FocusRequester() }
    // The collector outlives recompositions: it reads the current rows, not the first ones.
    val currentRows by rememberUpdatedState(rows)
    val currentJump by rememberUpdatedState(jumpTo)
    val composerShown by rememberUpdatedState(composer)
    LaunchedEffect(commands) {
        commands.collect { command ->
            when (command) {
                is ChatCommand.ScrollToBottom ->
                    if (command.animated) listState.animateScrollToItem(0) else listState.scrollToItem(0)
                // A message outside the window has nothing to scroll to: no event, the app asked.
                is ChatCommand.ScrollToMessage ->
                    if (currentRows.any { it.key == command.messageId }) currentJump(command.messageId)
                ChatCommand.FocusComposer -> if (composerShown) runCatching { fieldFocus.requestFocus() }
                ChatCommand.DismissKeyboard -> focus.clearFocus()
                is ChatCommand.SetDraft -> draft = command.text
            }
        }
    }

    val menu: (Message, String) -> Unit = { message, action ->
        emit(ChatAction.Menu(message.id, action))
        if (composer) when (action) {
            "reply" -> { editing = null; replyingTo = message }
            "edit" -> { replyingTo = null; editing = message; draft = message.text }
        }
    }

    AppScreen(
        title = title,
        titleContent = { ChatTitle(title, subtitle, typing) },
        actions = {
            Frosted(GlassPart.TopBar) {
                AppIconButton(appIcon("phone.fill", Icons.Rounded.Call), "Call", {
                    if (callEnabled) emit(ChatAction.Call) else callUnavailable = true
                })
            }
            if (headerMenu.isNotEmpty()) HeaderMenu(headerMenu) { emit(ChatAction.HeaderAction(it.id)) }
            HeaderAvatar(contact) { emit(ChatAction.AvatarPress) }
        },
        backdrop = { modifier ->
            Box(modifier.fillMaxSize().background(Brush.verticalGradient(appearance.backgroundColors(dark))))
        },
        photo = false,
        // In the overlay, not the content: glass there frosts the chat scrolling under it.
        overlay = {
            Column(Modifier.align(Alignment.TopCenter).padding(top = topBarInset)) {
                if (pinned.isNotEmpty()) {
                    PinnedBanner(
                        messages = pinned,
                        index = pinnedIndex,
                        onTap = {
                            jumpTo(pinned[pinnedIndex.coerceIn(pinned.indices)].id)
                            pinnedIndex = if (pinnedIndex == 0) pinned.size - 1 else pinnedIndex - 1
                        },
                        onUnpin = { menu(pinned[pinnedIndex.coerceIn(pinned.indices)], "pin") },
                        modifier = Modifier.onSizeChanged { pinHeight = it.height },
                    )
                }
                if (!loading) StickyDay(listState, rows)
            }
            if (composer && appearance.composerBlur) {
                AppBottomEdge(
                    Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        // The composer with its insets, and a little above it to fade in.
                        .height(with(density) { composerHeight.toDp() } + 24.dp),
                )
            }
            if (composer) {
                Composer(
                    draft = draft,
                    onDraftChange = { draft = it },
                    replyingTo = editing ?: replyingTo,
                    editing = editing != null,
                    contactName = title,
                    onCancelReply = {
                        if (editing != null) draft = ""
                        editing = null
                        replyingTo = null
                    },
                    onAttach = {
                        focus.clearFocus()
                        showAttachments = true
                    },
                    onSend = send,
                    attachments = pending,
                    onRemoveAttachment = {
                        pending.remove(it)
                        if (it is PendingAttachment.Voice) {
                            if (player.currentId == it.note.id || player.preparingId == it.note.id) player.stop()
                            player.store.discard(it.note)
                        }
                    },
                    // A voice note takes no caption. With attachments waiting it joins them; on its
                    // own it goes the moment the finger lifts.
                    onVoiceRecorded = { recording ->
                        val note = player.store.importRecording(recording.file, recording.durationMs, recording.waveform)
                        if (pending.isNotEmpty()) {
                            pending += PendingAttachment.Voice(note)
                        } else {
                            sendNow("", listOf(PendingAttachment.Voice(note)), replyingTo?.id)
                            replyingTo = null
                        }
                    },
                    placeholder = placeholder,
                    focusRequester = fieldFocus,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .onSizeChanged { composerHeight = it.height }
                        .imePadding()
                        .navigationBarsPadding(),
                )
            }
        },
    ) { padding ->
        topBarInset = padding.calculateTopPadding()
        Box(Modifier.fillMaxSize()) {
            Box(
                Modifier
                    .fillMaxSize()
                    .padding(top = padding.calculateTopPadding())
                    // Any tap on the chat puts the keyboard away; it watches on the way down, so a
                    // bubble's own tap and long-press still get theirs.
                    .pointerInput(Unit) {
                        awaitEachGesture {
                            awaitFirstDown(pass = PointerEventPass.Initial)
                            if (waitForUpOrCancellation(PointerEventPass.Initial) != null) focus.clearFocus()
                        }
                    },
            ) {
                MessageList(
                    rows = rows,
                    messages = messages,
                    contact = contact,
                    typing = typing,
                    listState = listState,
                    highlightedId = highlightedId,
                    dust = dust,
                    loading = loading,
                    hasMore = hasMore,
                    viewing = viewing?.takeIf { viewerCovers },
                    onPhotoPlaced = { id, index, rect -> photoFrames["$id#$index"] = rect },
                    onOpenPhoto = { id, index ->
                        focus.clearFocus()
                        viewing = id to index
                        emit(ChatAction.OpenMedia(id))
                    },
                    onAction = emit,
                    onMenu = menu,
                    onJump = jumpTo,
                    onDeleted = { id, forEveryone ->
                        deleting += id
                        emit(ChatAction.Delete(listOf(id), forEveryone))
                    },
                    topInset = with(density) { (if (pinned.isEmpty()) 0 else pinHeight).toDp() },
                    bottomInset = with(density) { composerHeight.toDp() } + if (composer) 0.dp else 12.dp,
                    modifier = Modifier.fillMaxSize(),
                )
            }
            DustOverlay(dust)
        }
    }

    // Rows the app has dropped no longer need hiding.
    LaunchedEffect(thread) { deleting.retainAll(thread.map { it.id }.toSet()) }

    viewing?.let { (id, index) ->
        // The message may be gone by now (deleted elsewhere): then there is nothing to show.
        val message = messages.firstOrNull { it.id == id } ?: return@let
        // An album's video tile opens as a video, the way a lone one does.
        val item = message.album.getOrNull(index)
        val shown = if (item?.isVideo == true) {
            message.copy(video = VideoAttachment(Uri.parse(item.model.toString()), item.durationMs, item.aspect))
        } else {
            message
        }
        ChatImageViewer(
            message = shown,
            photo = message.photoModel(index),
            senderName = message.senderName(contact.name),
            source = photoFrames["$id#$index"],
            onCovered = { viewerCovers = it },
            onClosed = { viewing = null },
        )
    }

    if (callUnavailable) {
        AppDialog(
            title = "Calls Aren't Available Yet",
            message = "Calling ${contact.name} will be possible in a future version.",
            onDismissRequest = { callUnavailable = false },
        ) {
            AppDialogAction("OK", { callUnavailable = false }, prominent = true)
        }
    }

    if (showAttachments) {
        AttachmentSheet(
            filter = appearance.galleryFilter,
            selectionMode = appearance.gallerySelection,
            onDismiss = { showAttachments = false },
            onAttach = { pending += it },
        )
    }
}

/** The title with the presence line under it, as iOS chats place it, right after the back button. */
@Composable
private fun ChatTitle(title: String, subtitle: String, typing: Boolean) {
    val appearance = LocalAppearance.current
    // Material's bar is a solid surface with its own text colour; glass shows the wallpaper through.
    val ink = appearance.headerText
        ?: if (appIsMaterial) MaterialTheme.colorScheme.onSurface else appearance.headerInk(isSystemInDarkTheme())
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.Start) {
        Text(
            title,
            color = ink,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        val line = subtitle.ifEmpty { if (typing) "typing…" else "" }
        if (line.isNotEmpty()) {
            Text(
                line,
                style = MaterialTheme.typography.labelSmall,
                color = if (typing) ChatColors.Purple else ink.copy(alpha = 0.6f),
                maxLines = 1,
            )
        }
    }
}

/** The `avatar` prop's image, or the title's initials. */
@Composable
private fun HeaderAvatar(contact: Contact, onPress: () -> Unit) {
    Box(Modifier.size(44.dp).clip(CircleShape).clickable(onClickLabel = "Chat settings", onClick = onPress), Alignment.Center) {
        if (contact.avatarUri.isEmpty()) {
            Avatar(contact, 34.dp)
        } else {
            AsyncImage(
                model = contact.avatarUri,
                contentDescription = contact.name,
                modifier = Modifier.size(34.dp).clip(CircleShape),
                contentScale = ContentScale.Crop,
            )
        }
    }
}

/**
 * The conversation, newest at the bottom. The list is reversed so it opens at the newest message
 * and stays there as messages arrive, which is also what keeps the keyboard from moving it.
 */
@Composable
private fun MessageList(
    rows: List<ChatRow>,
    messages: List<Message>,
    contact: Contact,
    typing: Boolean,
    listState: LazyListState,
    highlightedId: String?,
    dust: DustState,
    loading: Boolean,
    hasMore: Boolean,
    viewing: Pair<String, Int>?,
    onPhotoPlaced: (String, Int, Rect) -> Unit,
    onOpenPhoto: (String, Int) -> Unit,
    onAction: (ChatAction) -> Unit,
    onMenu: (Message, String) -> Unit,
    onJump: (String) -> Unit,
    onDeleted: (String, Boolean) -> Unit,
    topInset: Dp,
    bottomInset: Dp,
    modifier: Modifier,
) {
    val runs = remember(messages) { senderRuns(messages) }
    val runOf = remember(messages, runs) { messages.indices.associate { messages[it].id to runs[it] } }
    // The first page rises into place as the placeholders fade, as iOS's does.
    val arrived by animateFloatAsState(if (loading) 0f else 1f, tween(360, easing = EaseOut), label = "messages arrive")
    val rise = with(LocalDensity.current) { 10.dp.toPx() }
    Box(modifier) {
    LazyColumn(
        Modifier.fillMaxSize().graphicsLayer { alpha = arrived; translationY = (1f - arrived) * rise },
        state = listState,
        reverseLayout = true,
        contentPadding = PaddingValues(start = 10.dp, end = 10.dp, top = 12.dp + topInset, bottom = 12.dp + bottomInset),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (typing) {
            item("typing") { Box(Modifier.fillMaxWidth()) { TypingBubble() } }
        }
        items(rows.size, key = { rows[it].key }) { index ->
            // The rest close the gap on iOS's delete spring; a deleted row goes at once, since its
            // dust is already drawn over it. My own bubble appears in place without a fade: the
            // server's id replaces the local one a moment later, and a second fade-in would flicker.
            val mine = (rows[index] as? ChatRow.Item)?.message?.isOutgoing == true
            Box(Modifier.animateItem(
                fadeInSpec = if (mine) null else spring(stiffness = Spring.StiffnessMediumLow),
                fadeOutSpec = null,
                placementSpec = spring(0.9f, 195f, IntOffset.VisibilityThreshold),
            )) {
                when (val row = rows[index]) {
                    is ChatRow.Day -> DateChip(row.label)
                    is ChatRow.System -> SystemNote(row.text)
                    is ChatRow.Item -> MessageRow(
                        message = row.message,
                        run = runOf[row.message.id] ?: RunPosition.Only,
                        contact = contact,
                        isHighlighted = row.message.id == highlightedId,
                        dust = dust,
                        hiddenPhoto = viewing?.takeIf { it.first == row.message.id }?.second,
                        onPhotoPlaced = { i, rect -> onPhotoPlaced(row.message.id, i, rect) },
                        onOpenPhoto = { onOpenPhoto(row.message.id, it) },
                        onAction = onAction,
                        onMenu = { onMenu(row.message, it) },
                        onJump = onJump,
                        onDeleted = { onDeleted(row.message.id, it) },
                    )
                }
            }
        }
        // Last in a reversed list, so it sits above the oldest message while older ones load.
        if (hasMore && !loading) {
            item("older-loader") {
                MessageSkeleton(rows = 3, showsAvatars = contact.isGroup, modifier = Modifier.padding(bottom = 6.dp))
            }
        }
    }
    // Placeholder bubbles until the first page is in, fading out as iOS's do.
    AnimatedVisibility(
        loading,
        Modifier.align(Alignment.BottomCenter),
        enter = EnterTransition.None,
        exit = fadeOut(tween(360, easing = EaseOut)),
    ) {
        MessageSkeleton(
            showsAvatars = contact.isGroup,
            modifier = Modifier.padding(start = 10.dp, end = 10.dp, top = 12.dp, bottom = 12.dp + bottomInset),
        )
    }
    }
}

/** The day pinned over the list: the label of the day row above the top visible message. */
@Composable
private fun StickyDay(listState: LazyListState, rows: List<ChatRow>) {
    // Each row's day: the nearest day row above it, which in a reversed list comes after it.
    val dayOf = remember(rows) {
        val days = arrayOfNulls<String>(rows.size)
        var current: String? = null
        for (i in rows.indices.reversed()) {
            (rows[i] as? ChatRow.Day)?.let { current = it.label }
            days[i] = current
        }
        rows.indices.associate { rows[it].key to days[it] }
    }
    val topDay by remember(listState, dayOf) {
        derivedStateOf {
            val top = listState.layoutInfo.visibleItemsInfo.maxByOrNull { it.index } ?: return@derivedStateOf null
            // Hidden while the day's own pill is the top row, so the two never show at once.
            if (rows.getOrNull(top.index) is ChatRow.Day) null else dayOf[top.key]
        }
    }
    topDay?.let { DateChip(it) }
}

/** A message, a day pill or a system note, newest first for the reversed list. */
internal sealed interface ChatRow {
    val key: String

    data class Item(val message: Message) : ChatRow {
        override val key get() = message.id
    }

    data class Day(override val key: String, val label: String) : ChatRow

    data class System(override val key: String, val text: String) : ChatRow
}

/** The prop's rows, oldest first as the app sends them, as the reversed list draws them. */
internal fun chatRows(thread: List<ChatMessage>): List<ChatRow> = thread.asReversed().mapNotNull { row ->
    when (val p = row.payload) {
        is ChatMessage.Payload.Day -> ChatRow.Day(row.id, p.label)
        is ChatMessage.Payload.System -> ChatRow.System(row.id, p.text)
        else -> row.toMessage()?.let(ChatRow::Item)
    }
}

@Composable
private fun MessageRow(
    message: Message,
    run: RunPosition,
    contact: Contact,
    isHighlighted: Boolean,
    dust: DustState,
    hiddenPhoto: Int?,
    onPhotoPlaced: (Int, Rect) -> Unit,
    onOpenPhoto: (Int) -> Unit,
    onAction: (ChatAction) -> Unit,
    onMenu: (String) -> Unit,
    onJump: (String) -> Unit,
    onDeleted: (Boolean) -> Unit,
) {
    val member = message.authorName?.let(contact::member)
    val senderColor = member?.color ?: MaterialTheme.colorScheme.onSurfaceVariant
    val showAvatar = contact.isGroup && !message.isOutgoing
    val dustSource = rememberDustSource()
    val scope = rememberCoroutineScope()
    val flash by animateColorAsState(
        if (isHighlighted) ChatColors.Purple.copy(alpha = 0.25f) else Color.Transparent,
        label = "jump flash",
    )
    val openMedia = { onAction(ChatAction.OpenMedia(message.id)) }

    SwipeToReply({ onMenu("reply") }) {
        Row(
            Modifier
                .fillMaxWidth()
                .background(flash)
                .padding(vertical = 3.dp),
            // The bubble keeps 60 dp clear on its far side, so a long one never spans the screen.
            horizontalArrangement = Arrangement.spacedBy(6.dp, if (message.isOutgoing) Alignment.End else Alignment.Start),
            verticalAlignment = Alignment.Bottom,
        ) {
            if (message.isOutgoing) Spacer(Modifier.width(60.dp))
            if (showAvatar) {
                // The avatar sits beside the last message of a run; the others keep its space.
                Box(Modifier.size(30.dp)) {
                    if (run == RunPosition.Last || run == RunPosition.Only) {
                        InitialsAvatar(member?.initials ?: message.senderName(contact.name).take(1), senderColor, 30.dp)
                    }
                }
            }
            Column(
                Modifier.weight(1f, fill = false),
                horizontalAlignment = Alignment.Start,
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                // The name sits above the first bubble of a run, outside it, so the bubble's bounds
                // stay the bubble's — which the context menu and the delete effect depend on.
                if (showAvatar && (run == RunPosition.First || run == RunPosition.Only)) {
                    Text(
                        message.senderName(contact.name),
                        Modifier.padding(horizontal = 12.dp),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = senderColor,
                    )
                }
                MessageContextMenu(
                    message = message,
                    isGroup = contact.isGroup,
                    contactName = contact.name,
                    onReact = { onAction(ChatAction.React(message.id, it)) },
                    onAction = onMenu,
                    onRetry = { onAction(ChatAction.Retry(message.id)) },
                    // The row goes once its dust covers it; a failed snapshot only loses the effect.
                    onDelete = { forEveryone ->
                        scope.launch {
                            runCatching { dust.start(dustSource) }
                            onDeleted(forEveryone)
                        }
                    },
                    modifier = Modifier.dustSource(dustSource),
                    // An album's photos take their own taps.
                    onTap = {
                        if (message.hasImage && message.album.isEmpty()) onOpenPhoto(0)
                        else if (message.file != null) openMedia()
                    },
                ) { isPreview ->
                    MessageBubble(
                        message = message,
                        contactName = contact.name,
                        onReplyTap = { message.replyTo?.id?.let(onJump) },
                        onPhotoPlaced = onPhotoPlaced,
                        hiddenPhoto = hiddenPhoto.takeIf { !isPreview },
                        onOpenPhoto = if (isPreview) ({}) else onOpenPhoto,
                        onCardAction = { onAction(ChatAction.Card(message.id, it)) },
                    )
                }
            }
            if (!message.isOutgoing) Spacer(Modifier.width(60.dp))
        }
    }
}

/**
 * Drag a row toward the reading direction — left in LTR, right in RTL — past 56 dp to reply,
 * with the glyph growing in behind it. The row always springs back, and vertical scrolling is
 * untouched because a horizontal drag only starts after Compose's own horizontal touch slop.
 */
@Composable
private fun SwipeToReply(onReply: () -> Unit, content: @Composable () -> Unit) {
    val density = LocalDensity.current
    val haptics = LocalHapticFeedback.current
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val toward = if (rtl) 1f else -1f
    val threshold = with(density) { SWIPE_THRESHOLD.dp.toPx() }
    val offset = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    var armed by remember { mutableStateOf(false) }
    val progress = (abs(offset.value) / threshold).coerceIn(0f, 1f)
    val reply by rememberUpdatedState(onReply)

    Box(
        Modifier.pointerInput(Unit) {
            detectHorizontalDragGestures(
                onDragEnd = {
                    if (abs(offset.value) >= threshold) reply()
                    armed = false
                    scope.launch { offset.animateTo(0f, spring(stiffness = Spring.StiffnessMediumLow)) }
                },
                onDragCancel = {
                    armed = false
                    scope.launch { offset.animateTo(0f, spring(stiffness = Spring.StiffnessMediumLow)) }
                },
            ) { change, delta ->
                // Only the reading direction moves, and it rubber-bands once past the threshold.
                val distance = ((offset.value + delta) * toward).coerceAtLeast(0f)
                val banded = if (distance < threshold) distance else threshold + (distance - threshold) * 0.3f
                val nowArmed = distance >= threshold
                if (nowArmed != armed) {
                    armed = nowArmed
                    if (nowArmed) haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                }
                scope.launch { offset.snapTo(banded * toward) }
                change.consume()
            }
        },
    ) {
        if (progress > 0f) {
            Box(
                Modifier
                    .align(Alignment.CenterEnd)
                    .padding(horizontal = 4.dp)
                    .graphicsLayer {
                        scaleX = 0.5f + progress * 0.5f
                        scaleY = 0.5f + progress * 0.5f
                        alpha = progress
                    }
                    .size(30.dp)
                    .background(if (armed) ChatColors.Purple else Color.White.copy(alpha = 0.2f), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.AutoMirrored.Rounded.Reply, null, Modifier.size(15.dp), tint = Color.White)
            }
        }
        Box(Modifier.graphicsLayer { translationX = offset.value }) { content() }
    }
}

private const val SWIPE_THRESHOLD = 56

/** What `onSend` carries: the `OutgoingMessage` shape in `src/messages.ts`. */
internal fun outgoingJson(text: String, attachments: List<PendingAttachment>, replyToId: String?): String {
    val items = JSONArray()
    attachments.forEach { item ->
        items.put(
            when (item) {
                is PendingAttachment.Photo -> JSONObject().put("kind", "image").put("uri", item.model.toString())
                is PendingAttachment.Video -> JSONObject().put("kind", "video").put("uri", item.video.uri.toString())
                    .put("duration", item.video.durationMs / 1000.0)
                is PendingAttachment.Document -> JSONObject().put("kind", "file").put("uri", item.file.uri.toString())
                    .put("name", item.file.name).put("size", item.file.size)
                is PendingAttachment.Voice -> JSONObject().put("kind", "voice").put("uri", item.note.uri)
                    .put("duration", item.note.durationMs / 1000.0)
                    .put("waveform", JSONArray(item.note.waveform.map { it.toDouble() }))
            },
        )
    }
    return JSONObject().put("text", text).put("attachments", items)
        .apply { if (replyToId != null) put("replyToId", replyToId) }
        .toString()
}

/** The header's ⋯: the app's own options. Glass or Material follows the screen, like the bar's buttons. */
@Composable
private fun HeaderMenu(items: List<HeaderMenuItem>, onPick: (HeaderMenuItem) -> Unit) {
    // The menu decides glass or Material for itself and its anchor together, so the ⋯ is put
    // back on the screen's own style inside: the panel turns to glass, the button stays flat.
    val style = appStyle
    val plain = appIsMaterial
    Frosted(GlassPart.DropMenu) {
        AppContextMenu(
            plainAnchor = plain,
            anchor = { open ->
                AppStyled(style) { AppIconButton(appIcon("ellipsis", Icons.Filled.MoreHoriz), "More", open) }
            },
        ) { dismiss ->
            items.forEach { item ->
                AppMenuItem(
                    item.title,
                    { dismiss(); onPick(item) },
                    item.icon?.let { appIcon(it, Icons.Outlined.Circle) },
                    destructive = item.destructive,
                )
            }
        }
    }
}

/** How long a jump to a message glides, and how: tune these two to change its speed and feel. */
private const val JUMP_MILLIS = 650
private val JumpEasing = FastOutSlowInEasing

/**
 * To a message as iOS's `scrollTo(anchor: .center)` looks: start about a screen away (so rows
 * pass by instead of a cut), then glide it to the middle of the screen in [JUMP_MILLIS]. Each
 * frame moves the share of the remaining distance the easing gives, measured from the rows on
 * screen, so it never guesses the height of rows it hasn't drawn.
 */
private suspend fun LazyListState.glideTo(index: Int) {
    if (layoutInfo.visibleItemsInfo.none { it.index == index }) {
        val screen = layoutInfo.visibleItemsInfo.size.coerceAtLeast(1)
        scrollToItem(if (index > firstVisibleItemIndex) (index - screen).coerceAtLeast(0) else index + screen)
    }
    val forward = index > firstVisibleItemIndex
    scroll {
        var done = 0f
        Animatable(0f).animateTo(1f, tween(JUMP_MILLIS, easing = JumpEasing)) {
            val info = layoutInfo
            val middle = (info.viewportEndOffset - info.afterContentPadding) / 2f
            val item = info.visibleItemsInfo.firstOrNull { it.index == index }
            // Off screen still: head its way a screen at a time.
            val left = item?.let { it.offset + it.size / 2f - middle }
                ?: (if (forward) 1f else -1f) * info.viewportSize.height
            val share = if (value >= 1f) 1f else (value - done) / (1f - done)
            done = value
            scrollBy(left * share)
        }
    }
}
