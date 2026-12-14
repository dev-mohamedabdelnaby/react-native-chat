import QuickLook
import SwiftUI

/// A request to scroll the list; the token makes repeated requests for the same row distinct.
@available(iOS 18, *)
private struct ListScrollRequest: Equatable {
    let id: Message.ID
    let anchor: UnitPoint
    let token = UUID()
}

@available(iOS 18, *)
struct ChatView: View {
    let model: ChatModel
    /// The props and `ref` commands from JS.
    @ObservedObject var host: ChatScreenModel
    private var contact: Contact { model.contact }
    @Environment(VoicePlayer.self) private var player
    @State private var draft = ""
    /// Photos and files waiting in the composer; sent with `draft` as their caption.
    @State private var pendingAttachments: [PendingAttachment] = []
    @FocusState private var isInputFocused: Bool

    @State private var focused: FocusedMessage?
    /// Messages whose bubble in the list is hidden because the context menu shows a copy of it.
    @State private var hiddenIDs: Set<Message.ID> = []
    @State private var dustItems: [DustItem] = []
    /// Locates bubbles on screen (window coordinates) for the context menu and dust.
    @State private var bubbleFrames = FrameRegistry<Message.ID>()

    @State private var scrollRequest: ListScrollRequest?
    /// Bumped to scroll to the newest message. A counter (rather than a position
    /// value) so asking twice in a row still scrolls the second time.
    @State private var scrollToBottomToken = 0
    /// `false` until the first load has been laid out and scrolled to the newest message.
    /// The list stays hidden behind the loading skeleton until then, so it never visibly
    /// jumps or scrolls while opening.
    @State private var isPositioned = false
    /// `false` for the first moment after the list is created, while it settles against
    /// the composer's final height; the skeleton stays on top until then.
    @State private var isRevealed = false
    /// Paging only starts once the user scrolls; layout passes while opening must not
    /// look like "reached the top".
    @State private var hasUserScrolled = false
    /// Whether the "older messages" shimmer row at the top is on screen.
    @State private var isTopLoaderVisible = false
    /// Whether the end of the chat is on screen (the bottom marker is visible).
    @State private var isAtBottom = true
    /// True while an older page is being inserted above, so the bottom stays anchored.
    @State private var isPrependingOlder = false
    /// Whether the list is still: older pages load only then, so a page never lands mid-fling.
    @State private var isScrollIdle = true
    /// Where each day's pill sits in the content, and the day floated over the list.
    @State private var dayTops: [Date: CGFloat] = [:]
    @State private var floatingDay: Date?
    /// Moved by hand when an older page lands, to keep what you are reading in place.
    @State private var position = ScrollPosition()
    /// Set when a page has loaded, cleared when the user scrolls again: one page per scroll.
    @State private var waitsForScroll = false
    @State private var highlightedID: Message.ID?
    /// Which pinned message the banner shows.
    @State private var pinnedIndex = 0
    @State private var isShowingAttachments = false
    @State private var previewURL: URL?
    /// Video playing full screen.
    @State private var playingVideo: VideoAttachment?
    /// Photo open in the full-screen viewer: the message and which of its photos.
    @State private var viewerItem: ViewerItem?

    private struct ViewerItem: Identifiable {
        let message: Message
        let index: Int
        var id: AlbumPhotoID { AlbumPhotoID(message: message.id, index: index) }
    }
    @Namespace private var imageZoom

    @Environment(\.displayScale) private var displayScale
    @Environment(\.layoutDirection) private var layoutDirection
    @Environment(\.colorScheme) private var colorScheme
    @Environment(ChatAppearance.self) private var appearance
    // Host-app extension points (see ChatExtensions.swift).
    @Environment(\.messageComponents) private var messageComponents
    @Environment(\.chatHeaderActions) private var headerActions
    @Environment(\.chatHeader) private var customHeader
    @Environment(\.chatCallAction) private var callAction
    @State private var isShowingCallUnavailable = false

    private static let typingRowID = UUID()
    /// Invisible marker after the last row, used as the scroll-to-bottom target.
    private static let bottomID = UUID()
    private static let contentSpace = "chatContent"

    var body: some View {
        messageList
            .overlay(alignment: .top) {
                Group {
                    if let floatingDay {
                        DateChip(date: floatingDay)
                            .allowsHitTesting(false)
                            .transition(.opacity)
                    }
                }
                .animation(.easeOut(duration: 0.2), value: floatingDay)
            }
            .safeAreaInset(edge: .top, spacing: 0) { pinnedBanner }
            .modifier(ComposerBar(blurred: appearance.composerBlur) { inputBar })
            .navigationBarTitleDisplayMode(.inline)
            // The context menu's blur can't cover the navigation bar, so hide its
            // contents while the menu is open (this doesn't change the layout).
            .navigationBarBackButtonHidden(focused != nil)
            .toolbar { header }
            .overlay { overlays }
        .overlay(alignment: .top) { errorToast }
        .animation(.snappy, value: model.errorText)
        .sheet(isPresented: $isShowingAttachments) {
            AttachmentSheet(
                mediaFilter: appearance.galleryFilter,
                selectionMode: appearance.gallerySelectionMode,
                onAdd: { attachments in
                    pendingAttachments.append(contentsOf: attachments)
                    isInputFocused = true
                }
            )
        }
        .quickLookPreview($previewURL)
        .alert("Calls Aren't Available Yet", isPresented: $isShowingCallUnavailable) {
            Button("OK", role: .cancel) {}
        } message: {
            Text("Calling \(contact.name) will be possible in a future version.")
        }
        .fullScreenCover(item: $playingVideo) { video in
            VideoViewer(video: video)
        }
        .fullScreenCover(item: $viewerItem) { item in
            ChatImageViewer(message: item.message, startIndex: item.index)
                .navigationTransition(.zoom(sourceID: item.id, in: imageZoom))
        }
        .onChange(of: host.focusRequest) { isInputFocused = true }
        .onChange(of: host.draft) { _, text in draft = text }
        .onChange(of: host.scrollRequest) { _, request in
            guard let request else { return }
            if let id = request.messageId { jump(to: id) } else { scrollToBottom() }
        }
        .onChange(of: draft.isEmpty) { _, isEmpty in model.emit(.typing(!isEmpty)) }
        .onChange(of: model.pinnedIDs) { _, ids in
            // Show the newest pin whenever pins change.
            pinnedIndex = max(0, ids.count - 1)
        }
        .onChange(of: lastMessageSignature) { old, new in
            guard isPositioned, let last = model.messages.last else { return }
            if old.id != new.id {
                // A new message: yours always brings you down to it; someone else's only
                // if you're already at the end. Reading older messages is never interrupted.
                if last.isOutgoing || isAtBottom { scrollToBottom() }
            } else if isAtBottom {
                // The newest message grew (a reaction or a status change): keep it in view.
                scrollToBottom()
            }
        }
        .sensoryFeedback(.impact(weight: .medium), trigger: focused?.message.id) { _, newValue in
            newValue != nil
        }
    }

    /// What can change about the newest message and affect how much room it takes.
    private struct LastMessageSignature: Equatable {
        var id: Message.ID?
        var myReaction: String?
        var theirReaction: String?
        var status: DeliveryStatus?
    }

    private var lastMessageSignature: LastMessageSignature {
        let last = model.messages.last
        return LastMessageSignature(
            id: last?.id,
            myReaction: last?.myReaction,
            theirReaction: last?.theirReaction,
            status: last?.status
        )
    }

    // MARK: - Header

    @ToolbarContentBuilder private var header: some ToolbarContent {
        ToolbarItem(placement: .topBarLeading) {
            Button("Back", systemImage: "chevron.backward") { model.emit(.back) }
                .opacity(focused == nil ? 1 : 0)
        }
        ToolbarItem(placement: .principal) {
            Group {
                if let customHeader {
                    customHeader.makeView(chatContext)
                } else {
                    VStack(spacing: 1) {
                        let ink = appearance.headerInk(in: colorScheme)
                        Text(contact.name)
                            .font(.headline)
                            .foregroundStyle(ink)
                        Text(model.isContactTyping ? localized("typing…") : host.subtitle)
                            .font(.caption)
                            .foregroundStyle(model.isContactTyping ? Color.purple : ink.opacity(0.6))
                            .contentTransition(.opacity)
                    }
                    .animation(.snappy, value: model.isContactTyping)
                }
            }
            .opacity(focused == nil ? 1 : 0)
        }
        ToolbarItem(placement: .topBarTrailing) {
            Button("Call", systemImage: "phone.fill") {
                if let callAction {
                    callAction.perform(chatContext)
                } else {
                    isShowingCallUnavailable = true
                }
            }
            .opacity(focused == nil ? 1 : 0)
        }
        if !headerActions.isEmpty {
            ToolbarItem(placement: .topBarTrailing) {
                Menu("More", systemImage: "ellipsis") {
                    ForEach(headerActions) { item in
                        Button(item.title, systemImage: item.systemImage, role: item.role) {
                            item.action(chatContext)
                        }
                    }
                }
                .opacity(focused == nil ? 1 : 0)
            }
        }
        ToolbarItem(placement: .topBarTrailing) {
            Button { model.emit(.avatarPress) } label: {
                AvatarView(contact: contact, url: URL(string: host.avatarUri))
            }
            .accessibilityLabel(contact.name)
            .opacity(focused == nil ? 1 : 0)
        }
    }

    /// What header customizations can read and do.
    private var chatContext: ChatContext {
        ChatContext(
            contact: contact,
            isContactTyping: model.isContactTyping,
            // Header options are the app's (the `headerMenu` prop) and go to JS as events.
            send: { _ in },
            sendText: { text in model.send(text: text) }
        )
    }

    // MARK: - Messages

    private var messageList: some View {
        // The list is the main view here; the wallpaper is a *background* and the loading
        // skeleton an *overlay*. Neither changes the list's frame, so the scroll view keeps
        // the composer's height as its bottom inset and the newest message stays above it.
        // (Putting the full-bleed wallpaper in a ZStack with the list made the stack
        // full-height and the newest messages slid behind the composer.)
        Group {
            if isPositioned {
                scrollingMessages
                    .opacity(isRevealed ? 1 : 0)
            } else {
                Color.clear
            }
        }
        .frame(maxWidth: .infinity, maxHeight: .infinity)
        .overlay(alignment: .bottom) {
            if !isRevealed {
                // Placeholder bubbles while the first page loads. The list isn't created
                // until then (see `openChat`).
                MessageSkeleton(showsAvatars: contact.isGroup)
                    .padding(.horizontal, 10)
                    .padding(.vertical, 12)
                    .transition(.opacity)
                    .allowsHitTesting(false)
            }
        }
        .background { ChatBackgroundView() }
        .task { await openChat() }
        // The voice player is shared by the whole session (so positions are remembered),
        // so it doesn't stop by itself: pause when leaving the chat. The position is kept,
        // so playing it again resumes where it stopped.
        .onDisappear { player.pause() }
    }

    /// The message list. It's a plain `VStack`, not a `LazyVStack`: a lazy stack only
    /// *estimates* the height of rows it hasn't shown, so with photos, albums and videos
    /// near the end, "scroll to the newest message" landed short (when opening, and after
    /// sending media). A `VStack` measures every row, so the end of the list is exact.
    /// Messages arrive in pages of 20, which keeps that cheap. (A lazy stack's pinned headers
    /// are out, so the day on top floats over the list instead: see `floatingDay`.)
    private var scrollingMessages: some View {
        ScrollViewReader { proxy in
            ScrollView {
                let runs = contact.isGroup ? Self.senderRuns(model.messages) : [:]
                VStack(spacing: 6) {
                    // While older messages exist, a shimmer row always sits at the top.
                    // Scrolling it into view loads the previous page. It stays in place
                    // (rather than appearing only while loading), so starting a load
                    // doesn't change the layout.
                    if model.hasMoreHistory {
                        MessageSkeleton(rows: 3, showsAvatars: contact.isGroup)
                            .padding(.bottom, 6)
                            .onScrollVisibilityChange(threshold: 0.1) { isVisible in
                                isTopLoaderVisible = isVisible
                                if isVisible { loadOlderIfNeeded() }
                            }
                    }

                    ForEach(MessageDay.group(model.messages)) { day in
                        DateChip(date: day.id)
                            // Content position only: it changes with the layout, not while scrolling.
                            .onGeometryChange(for: CGFloat.self) {
                                $0.frame(in: .named(Self.contentSpace)).minY
                            } action: { dayTops[day.id] = $0 }
                            .onDisappear { dayTops[day.id] = nil }
                        ForEach(day.messages) { message in
                            row(for: message, run: runs[message.id])
                        }
                    }

                    if model.isContactTyping {
                        TypingBubble()
                            .frame(maxWidth: .infinity, alignment: .leading)
                            .id(Self.typingRowID)
                            .transition(.scale(scale: 0.6, anchor: .bottomLeading).combined(with: .opacity))
                    }

                    Color.clear
                        .frame(height: 1)
                        .id(Self.bottomID)
                }
                .padding(.horizontal, 10)
                .padding(.vertical, 12)
                .coordinateSpace(.named(Self.contentSpace))
            }
            // Created with its content already loaded, so this opens on the newest message.
            .defaultScrollAnchor(.bottom)
            // When content changes size: at the bottom keep the bottom pinned; while reading
            // further up, keep the top pinned so new messages arriving below don't shift what
            // you're reading. (Older pages above are kept in place by hand, below.)
            .defaultScrollAnchor(isAtBottom ? .bottom : .top, for: .sizeChanges)
            .scrollPosition($position)
            // "At the end" = within 150 pt of the bottom, measured from the scroll geometry
            // and including the composer's inset. (A visibility check on the bottom marker
            // doesn't work: at the very end it sits behind the composer, so it never counts
            // as visible.) Only flips when crossing the threshold, so it stays stable.
            // `containerSize` is the area *between* the insets (header/pinned banner above,
            // composer below) and `contentOffset.y` starts at minus the top inset, so the
            // visible content ends at offset + top inset + container height.
            .onScrollGeometryChange(for: Bool.self) { geometry in
                let distanceToEnd = geometry.contentSize.height
                    - (geometry.contentOffset.y + geometry.contentInsets.top + geometry.containerSize.height)
                return distanceToEnd < 150
            } action: { _, isNearEnd in
                isAtBottom = isNearEnd
            }
            // Photos load after the list has opened at the end and grow taller above the newest
            // rows: until you first touch the list, stay at the end. Not after: the lazy stack
            // measures rows as you scroll, and that growth must not pull you back down.
            .onScrollGeometryChange(for: ContentGrowth.self) { geometry in
                ContentGrowth(
                    height: geometry.contentSize.height,
                    distanceToEnd: geometry.contentSize.height
                        - (geometry.contentOffset.y + geometry.contentInsets.top + geometry.containerSize.height),
                    bottomInset: geometry.contentInsets.bottom,
                    offset: geometry.contentOffset.y + geometry.contentInsets.top
                )
            } action: { old, new in
                // An older page went in above: SwiftUI keeps the distance from the top, which
                // pushed what you were reading down by the page's height. Undo it in the same
                // frame, so the new rows take the loader's place and nothing on screen moves.
                if isPrependingOlder, new.height > old.height, !isAtBottom {
                    position.scrollTo(y: new.offset + (new.height - old.height))
                    return
                }
                let grew = new.height > old.height || new.bottomInset > old.bottomInset
                guard !hasUserScrolled, grew, old.distanceToEnd < 150, !isPrependingOlder else { return }
                var instant = Transaction()
                instant.disablesAnimations = true
                withTransaction(instant) { proxy.scrollTo(Self.bottomID, anchor: .bottom) }
            }
            // The day of the first row on screen floats under the header, like Android's.
            .onScrollGeometryChange(for: Date?.self) { geometry in
                Self.floatingDay(dayTops, top: geometry.contentOffset.y + geometry.contentInsets.top)
            } action: { _, day in
                floatingDay = day
            }
            .onScrollPhaseChange { _, phase in
                isScrollIdle = phase == .idle
                if phase == .interacting { hasUserScrolled = true; waitsForScroll = false }
                // Come to rest with the loader on screen: load the page now, while nothing moves.
                if phase == .idle, isTopLoaderVisible { loadOlderIfNeeded() }
            }
            .scrollDismissesKeyboard(.interactively)
            // Tapping anywhere in the chat hides the keyboard. Simultaneous, so
            // buttons and taps inside bubbles keep working.
            .simultaneousGesture(
                TapGesture().onEnded { isInputFocused = false },
                isEnabled: isInputFocused
            )
            .task {
                // The composer's height can settle one layout pass after the list; snap
                // to the end once (no animation) while the list is still hidden, then
                // fade it in.
                var instant = Transaction()
                instant.disablesAnimations = true
                try? await Task.sleep(for: .milliseconds(40))
                withTransaction(instant) { proxy.scrollTo(Self.bottomID, anchor: .bottom) }
                try? await Task.sleep(for: .milliseconds(20))
                withAnimation(.easeOut(duration: 0.2)) { isRevealed = true }
            }
            .onChange(of: scrollRequest) { _, request in
                guard let request else { return }
                withAnimation(.smooth(duration: 0.35)) {
                    proxy.scrollTo(request.id, anchor: request.anchor)
                }
            }
            // "typing…" appearing at the end: bring it into view if you're at the end.
            .onChange(of: model.isContactTyping) { _, isTyping in
                if isTyping, isAtBottom { scrollToBottom() }
            }
            // You start typing: bring the newest messages back above the composer.
            .onChange(of: isInputFocused) { _, isFocused in
                if isFocused { scrollToBottom() }
            }
            .onChange(of: draft) {
                if !isAtBottom { scrollToBottom() }
            }
            .onChange(of: scrollToBottomToken) {
                // A light glide so the newest message settles just above the composer.
                withAnimation(.easeOut(duration: 0.3)) {
                    proxy.scrollTo(Self.bottomID, anchor: .bottom)
                }
            }
        }
        .transition(.opacity)
    }

    private struct ContentGrowth: Equatable {
        var height: CGFloat
        var distanceToEnd: CGFloat
        /// The composer's room under the list: on iOS 26 a bar, measured after the first layout.
        var bottomInset: CGFloat
        /// Where the content starts, below the header: `scrollTo(y:)` counts from here.
        var offset: CGFloat
    }

    /// Where a message sits in a run of consecutive messages from the same group member.
    private struct SenderRun {
        var isFirst: Bool
        var isLast: Bool
    }

    private static func senderRuns(_ messages: [Message]) -> [Message.ID: SenderRun] {
        var runs: [Message.ID: SenderRun] = [:]
        for (index, message) in messages.enumerated() where !message.isOutgoing {
            let previous = index > 0 ? messages[index - 1] : nil
            let next = index + 1 < messages.count ? messages[index + 1] : nil
            let sameAsPrevious = previous.map { !$0.isOutgoing && $0.authorName == message.authorName } ?? false
            let sameAsNext = next.map { !$0.isOutgoing && $0.authorName == message.authorName } ?? false
            runs[message.id] = SenderRun(isFirst: !sameAsPrevious, isLast: !sameAsNext)
        }
        return runs
    }

    @ViewBuilder private func row(for message: Message, run: SenderRun? = nil) -> some View {
        if message.custom?.kind == "system" {
            // A line from the app ("Ahmed joined"), centred like the date chips.
            Text(message.custom?.summary ?? "")
                .font(.caption.weight(.medium))
                .multilineTextAlignment(.center)
                .padding(.horizontal, 12)
                .padding(.vertical, 5)
                .chatGlass(in: .capsule)
                .frame(maxWidth: .infinity)
        } else {
            bubbleRow(for: message, run: run)
        }
    }

    private func bubbleRow(for message: Message, run: SenderRun?) -> some View {
        let author = message.authorName.flatMap(contact.member(named:))
        let senderColor = author?.color ?? .secondary

        return HStack(alignment: .bottom, spacing: 6) {
            if message.isOutgoing { Spacer(minLength: 60) }

            // Group chats: the sender's avatar beside the last message of their run.
            if let run {
                Group {
                    if run.isLast {
                        InitialsAvatar(
                            initials: author?.initials ?? String(message.senderName.prefix(1)),
                            color: senderColor,
                            size: 30
                        )
                    } else {
                        Color.clear
                    }
                }
                .frame(width: 30, height: 30)
            }

            // The sender's name sits above the first bubble of a run, outside the bubble,
            // so the bubble's frame (used by the context menu and dust) is just the bubble.
            VStack(alignment: .leading, spacing: 3) {
                if run?.isFirst == true {
                    Text(message.senderName)
                        .font(.caption.weight(.semibold))
                        .foregroundStyle(senderColor)
                        .padding(.horizontal, 12)
                }

                MessageBubble(
                    message: message,
                    replyTo: model.replyTarget(of: message),
                    isPinned: model.isPinned(message.id),
                    onReplyTap: {
                        if let id = message.replyToID { jump(to: id) }
                    },
                    onOpenFile: { url in
                        // QuickLook shows local files; a remote one is the app's to open.
                        if url.isFileURL { previewURL = url } else { model.emit(.openMedia(message.id)) }
                    },
                    onOpenImage: { index in
                        isInputFocused = false
                        viewerItem = ViewerItem(message: message, index: index)
                    },
                    onOpenVideo: { video in
                        isInputFocused = false
                        playingVideo = video
                    },
                    imageTransition: imageZoom
                )
                .background(FrameAnchor(id: message.id, registry: bubbleFrames))
                .opacity(hiddenIDs.contains(message.id) ? 0 : 1)
                .onLongPressGesture(minimumDuration: 0.3) {
                    showMenu(for: message)
                }
            }

            if !message.isOutgoing { Spacer(minLength: 60) }
        }
        .modifier(SwipeToReply(isEnabled: focused == nil) { startReply(to: message) })
        .background {
            // Flash when jumping here from a reply quote or the pinned banner.
            Rectangle()
                .fill(Color.purple.opacity(highlightedID == message.id ? 0.25 : 0))
                .padding(.horizontal, -10)
                .padding(.vertical, -3)
        }
    }

    // MARK: - Pinned banner

    @ViewBuilder private var pinnedBanner: some View {
        let pinned = model.pinnedMessages
        if !pinned.isEmpty {
            let index = min(pinnedIndex, pinned.count - 1)
            PinnedBanner(
                messages: pinned,
                index: index,
                onTap: {
                    jump(to: pinned[index].id)
                    // Step back to the previous pin, wrapping to the newest.
                    withAnimation(.snappy) {
                        pinnedIndex = index == 0 ? pinned.count - 1 : index - 1
                    }
                },
                onUnpin: {
                    withAnimation(.snappy) { model.togglePin(pinned[index].id) }
                }
            )
            .transition(.move(edge: .top).combined(with: .opacity))
        }
    }

    // MARK: - Composer

    private var inputBar: some View {
        InputBar(
            draft: $draft,
            isFocused: $isInputFocused,
            replyingTo: model.replyingTo,
            onCancelReply: {
                withAnimation(.snappy) { model.replyingTo = nil }
            },
            onAttach: {
                isInputFocused = false
                isShowingAttachments = true
            },
            attachments: pendingAttachments,
            onRemoveAttachment: { id in
                // A removed recording is deleted from the cache too.
                if case .voice(let note) = pendingAttachments.first(where: { $0.id == id })?.content {
                    if player.currentID == note.id { player.stop() }
                    model.discardVoice(note)
                }
                pendingAttachments.removeAll { $0.id == id }
            },
            onSendText: sendComposer,
            onSendVoice: { recording in
                // Recordings never carry a caption. With photos/files waiting in the
                // composer, the recording joins them (one message). Otherwise it's sent on
                // its own right away, and any typed text stays in the field.
                if !pendingAttachments.isEmpty {
                    if let note = model.prepareVoice(recording) {
                        withAnimation(.snappy) {
                            pendingAttachments.append(PendingAttachment(content: .voice(note)))
                        }
                    }
                } else {
                    withAnimation(.snappy) { model.send(recording: recording) }
                }
            }
        )
    }

    // MARK: - Overlays

    /// Context menu and dust effects, laid out in a container whose global origin is known.
    private var overlays: some View {
        GeometryReader { proxy in
            let origin = proxy.frame(in: .global).origin

            ZStack(alignment: .topLeading) {
                if let focused {
                    MessageContextMenu(
                        focused: focused,
                        containerOrigin: origin,
                        containerSize: proxy.size,
                        contentDirection: layoutDirection,
                        deleteForEveryoneTitle: contact.isGroup
                            ? "Delete for everyone"
                            : "Delete for me and \(contact.name)",
                        onReact: { emoji in
                            withAnimation(.snappy) { model.toggleReaction(emoji, on: focused.message.id) }
                        },
                        onReply: { startReply(to: focused.message) },
                        onTogglePin: {
                            withAnimation(.snappy) { model.togglePin(focused.message.id) }
                        },
                        onRetry: { model.retry(focused.message.id) },
                        onDelete: { forEveryone in delete(focused.message, forEveryone: forEveryone) },
                        onDismiss: { dismissMenu(for: focused.message) }
                    )
                }

                ForEach(dustItems) { item in
                    DustLayerView(item: item, containerOrigin: origin)
                }
            }
            .frame(width: proxy.size.width, height: proxy.size.height, alignment: .topLeading)
            // Overlays are placed with window (physical) coordinates; in RTL SwiftUI would
            // mirror those offsets, so lay them out left-to-right. The menu restores the
            // real direction for its content.
            .environment(\.layoutDirection, .leftToRight)
        }
    }

    @ViewBuilder private var errorToast: some View {
        if let error = model.errorText {
            Label(error, systemImage: "exclamationmark.triangle.fill")
                .font(.footnote.weight(.medium))
                .padding(.horizontal, 14)
                .padding(.vertical, 10)
                .chatGlass(in: .capsule)
                .padding(.top, 8)
                .transition(.move(edge: .top).combined(with: .opacity))
                .task(id: error) {
                    try? await Task.sleep(for: .seconds(2.5))
                    model.errorText = nil
                }
        }
    }

    // MARK: - Actions

    private func showMenu(for message: Message) {
        guard focused == nil, let frame = bubbleFrames.frame(for: message.id) else { return }
        hiddenIDs.insert(message.id)
        focused = FocusedMessage(
            message: message,
            frame: frame,
            replyTo: model.replyTarget(of: message),
            isPinned: model.isPinned(message.id)
        )
    }

    private func dismissMenu(for message: Message) {
        focused = nil
        hiddenIDs.remove(message.id)
    }

    /// The day of the first row on screen: the last pill above the top edge. None while the
    /// next day's own pill reaches the top, so the two never show at once.
    private static func floatingDay(_ tops: [Date: CGFloat], top: CGFloat) -> Date? {
        guard let current = tops.filter({ $0.value < top }).max(by: { $0.value < $1.value }) else { return nil }
        if let next = tops.values.filter({ $0 >= top }).min(), next - top < 44 { return nil }
        return current.key
    }

    private func startReply(to message: Message) {
        withAnimation(.snappy) { model.replyingTo = message }
        isInputFocused = true
    }

    /// First appearance: load (or reuse) the messages, then create the list. Creating it
    /// only once the content exists lets `defaultScrollAnchor(.bottom)` place it on the
    /// newest message from its first frame. Scrolling an already-visible lazy list to the
    /// end was unreliable: rows weren't measured yet, so it landed short.
    private func openChat() async {
        await model.load()
        // Created now, with its messages, the list opens on the newest one by itself.
        isAtBottom = true
        isPositioned = true
    }


    /// Loads the previous page once the list is still with the loader on screen, so the rows
    /// take the loader's place without moving what you are reading. One page per scroll: the
    /// next waits until you scroll up to the loader again. Never before the user has scrolled.
    private func loadOlderIfNeeded() {
        guard isPositioned, hasUserScrolled, isScrollIdle, !waitsForScroll,
              !model.isLoadingOlder, !isPrependingOlder else { return }
        Task {
            isPrependingOlder = true
            await model.loadOlder()
            // Keep the bottom anchor until the inserted rows have laid out.
            try? await Task.sleep(for: .milliseconds(150))
            isPrependingOlder = false
            waitsForScroll = true
        }
    }

    /// Scrolls to the end of the chat so a newly sent or received message is visible.
    /// Waits a moment first: scrolling in the same update that inserts the row stops
    /// short, because the lazy list hasn't measured the new (possibly tall) bubble yet.
    private func scrollToBottom() {
        Task {
            try? await Task.sleep(for: .milliseconds(60))
            scrollToBottomToken += 1
        }
    }

    /// Scrolls to a message and briefly highlights it.
    private func jump(to id: Message.ID) {
        guard model.message(with: id) != nil else {
            // Not in the loaded window: the app loads around it.
            model.emit(.jumpTo(id))
            return
        }
        scrollRequest = ListScrollRequest(id: id, anchor: .center)
        Task {
            try? await Task.sleep(for: .milliseconds(300))
            withAnimation(.easeIn(duration: 0.2)) { highlightedID = id }
            try? await Task.sleep(for: .seconds(1))
            withAnimation(.easeOut(duration: 0.5)) {
                if highlightedID == id { highlightedID = nil }
            }
        }
    }

    /// Called after the menu has closed, so the bubble is back at its place in the list.
    private func delete(_ message: Message, forEveryone: Bool) {
        guard let frame = bubbleFrames.frame(for: message.id) ?? focused?.frame else { return }
        startDust(for: message, at: frame)
        if let current = player.currentID, message.voices.contains(where: { $0.id == current }) {
            player.stop()
        }

        Task {
            // Let the Metal view draw its first (still intact) frame on top of the
            // bubble before the bubble goes away, so there's no blank flash.
            try? await Task.sleep(for: .milliseconds(30))
            focused = nil
            // The remaining messages slide into the gap while the dust plays on top.
            withAnimation(.spring(duration: 0.45, bounce: 0.1)) {
                model.delete(message.id, forEveryone: forEveryone)
            }
            hiddenIDs.remove(message.id)
        }
    }

    /// Snapshots the bubble and starts the GPU dust effect at its frame.
    private func startDust(for message: Message, at frame: CGRect) {
        let snapshot = ImageRenderer(
            content: MessageBubble(
                message: message,
                replyTo: model.replyTarget(of: message),
                isPinned: model.isPinned(message.id)
            )
            .frame(width: frame.width, height: frame.height)
            // ImageRenderer doesn't inherit the environment, so pass the host's
            // components along; custom messages then turn to dust like any other.
            .environment(\.messageComponents, messageComponents)
            .environment(appearance)
            // ImageRenderer defaults to light mode; match the screen so the dust
            // starts from the same colors as the bubble.
            .environment(\.colorScheme, colorScheme)
        )
        snapshot.scale = displayScale
        guard let cgImage = snapshot.cgImage,
              let renderer = DustRenderer(snapshot: cgImage, size: frame.size, scale: displayScale)
        else { return }

        let id = UUID()
        renderer.onFinish = {
            dustItems.removeAll { $0.id == id }
        }
        dustItems.append(DustItem(id: id, frame: frame, renderer: renderer))
    }

    /// Sends what's in the composer as **one** message: the photos (as an album), the
    /// files, and the typed text, which becomes their caption.
    private func sendComposer() {
        let text = draft.trimmingCharacters(in: .whitespacesAndNewlines)
        var images: [UIImage] = []
        var videos: [VideoAttachment] = []
        var voices: [VoiceNote] = []
        var files: [FileAttachment] = []
        for attachment in pendingAttachments {
            switch attachment.content {
            case .photo(let image): images.append(image)
            case .video(let video): videos.append(video)
            case .voice(let note): voices.append(note)
            case .file(let file): files.append(file)
            }
        }
        guard !text.isEmpty || !images.isEmpty || !videos.isEmpty || !voices.isEmpty || !files.isEmpty else { return }
        withAnimation(.snappy) {
            if images.isEmpty && videos.isEmpty && files.isEmpty && !voices.isEmpty && !text.isEmpty {
                // Only recordings are left with the text: recordings don't take captions,
                // so the text goes as its own message first.
                model.send(text: text)
                model.send(voices: voices)
            } else {
                model.send(text: text, images: images, videos: videos, voices: voices, files: files)
            }
        }
        draft = ""
        pendingAttachments = []
    }
}


/// The composer at the bottom, with a soft blur behind it down through the bottom inset when
/// [blurred]: iOS 26's own bottom scroll edge, a fading material before it.
private struct ComposerBar<Bar: View>: ViewModifier {
    let blurred: Bool
    @ViewBuilder let bar: () -> Bar

    func body(content: Content) -> some View {
        if #available(iOS 26, *) {
            content
                .safeAreaBar(edge: .bottom, spacing: 0, content: bar)
                .scrollEdgeEffectStyle(.soft, for: .bottom)
                .scrollEdgeEffectHidden(!blurred, for: .bottom)
        } else {
            content.safeAreaInset(edge: .bottom, spacing: 0) {
                bar().background {
                    if blurred {
                        Rectangle()
                            .fill(.ultraThinMaterial)
                            .mask(LinearGradient(colors: [.clear, .black, .black], startPoint: .top, endPoint: .bottom))
                            .padding(.top, -16)
                            .ignoresSafeArea()
                    }
                }
            }
        }
    }
}
