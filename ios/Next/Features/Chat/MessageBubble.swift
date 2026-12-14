import SwiftUI

@available(iOS 18, *)
struct MessageBubble: View {
    let message: Message
    /// The message this one replies to; `nil` with a `replyToID` means it was deleted.
    var replyTo: Message? = nil
    var isPinned = false
    var onReplyTap: (() -> Void)? = nil
    var onOpenFile: ((URL) -> Void)? = nil
    /// Tapped photo, by index in `message.images`.
    var onOpenImage: ((Int) -> Void)? = nil
    /// Tapped video; plays full screen.
    var onOpenVideo: ((VideoAttachment) -> Void)? = nil
    /// When set, the photo is the source of the zoom transition into the image viewer.
    var imageTransition: Namespace.ID? = nil

    /// Optional so the bubble also renders in `ImageRenderer` snapshots.
    @Environment(VoicePlayer.self) private var player: VoicePlayer?
    /// Views the host app registered for custom message kinds.
    @Environment(\.messageComponents) private var components
    /// Optional for the same reason as `player`.
    @Environment(VoiceNoteStore.self) private var voiceNotes: VoiceNoteStore?
    /// Bubble colors from Chat Settings; defaults apply when it's not in the environment.
    @Environment(ChatAppearance.self) private var appearance: ChatAppearance?
    @Environment(\.colorScheme) private var colorScheme

    var body: some View {
        if let custom = message.custom {
            customBubble(custom)
        } else if !message.images.isEmpty || !message.videos.isEmpty {
            photoBubble
        } else if !message.voices.isEmpty {
            voiceBubble
        } else if !message.files.isEmpty {
            fileBubble
        } else {
            textBubble
        }
    }

    // MARK: - Shared pieces

    /// The color picked in Chat Settings, before adapting it to light or dark mode.
    private var baseColor: Color {
        message.isOutgoing
            ? appearance?.outgoingBubbleColor ?? ChatAppearance.outgoingBubbleColors[0]
            : appearance?.incomingBubbleColor ?? ChatAppearance.incomingBubbleColors[0]
    }

    private var isLight: Bool { colorScheme == .light }

    /// The app gave this colour: drawn as given, with text by its own lightness rather than the mode's.
    private var isGiven: Bool {
        message.isOutgoing ? appearance?.outgoingGiven ?? false : appearance?.incomingGiven ?? false
    }

    private var onLight: Bool { isGiven ? ChatAppearance.isLight(baseColor) : isLight }

    /// Dark mode: the picked color with white text. Light mode: a soft tint of it with
    /// dark text (yours a bit stronger than theirs), like Telegram's light theme.
    private var bubbleColor: Color {
        guard isLight, !isGiven else { return baseColor }
        return baseColor.mix(with: .white, by: message.isOutgoing ? 0.72 : 0.86)
    }

    private var bubbleFill: AnyGradient {
        bubbleColor.gradient
    }

    /// Text and icon color on top of the bubble.
    private var ink: Color {
        (message.isOutgoing ? appearance?.outgoingTextColor : appearance?.incomingTextColor)
            ?? (onLight ? Color(white: 0.1) : .white)
    }

    /// Reply quotes and the play button: a strong version of the bubble's color.
    private var accent: Color {
        if onLight { return baseColor.mix(with: .black, by: 0.25) }
        return message.isOutgoing ? .white : Color(red: 0.78, green: 0.65, blue: 1)
    }

    private var isSending: Bool { message.status == .sending }

    /// Pin, time and delivery status.
    private var metaLabel: some View {
        HStack(spacing: 3) {
            if isPinned {
                Image(systemName: "pin.fill")
                    .font(.system(size: 8, weight: .semibold))
                    .rotationEffect(.degrees(45))
            }
            Text(message.date, format: .dateTime.hour().minute())
            if message.isOutgoing {
                statusIcon
            }
        }
        .font(.caption2)
    }

    @ViewBuilder private var statusIcon: some View {
        switch message.status {
        case .sending:
            Image(systemName: "clock")
                .font(.system(size: 9, weight: .semibold))
        case .sent:
            Image(systemName: "checkmark")
                .font(.system(size: 9, weight: .bold))
        case .delivered, .read:
            HStack(spacing: -5) {
                Image(systemName: "checkmark")
                Image(systemName: "checkmark")
            }
            .font(.system(size: 9, weight: .bold))
        case .failed:
            Image(systemName: "exclamationmark.circle.fill")
                .font(.system(size: 11))
                .foregroundStyle(.red)
        }
    }

    private func quote(fillsWidth: Bool) -> some View {
        ReplyQuote(original: replyTo, accent: accent, fillsWidth: fillsWidth, textColor: ink)
            .onTapGesture { onReplyTap?() }
    }

    private var reactionChips: [ReactionChip] {
        switch (message.myReaction, message.theirReaction) {
        case let (mine?, theirs?) where mine == theirs:
            [ReactionChip(emoji: mine, count: 2, isMine: true)]
        case let (mine, theirs):
            [
                theirs.map { ReactionChip(emoji: $0, count: 1, isMine: false) },
                mine.map { ReactionChip(emoji: $0, count: 1, isMine: true) },
            ].compactMap { $0 }
        }
    }

    @ViewBuilder private var reactions: some View {
        let chips = reactionChips
        if !chips.isEmpty {
            HStack(spacing: 4) {
                ForEach(chips) { chip in
                    HStack(spacing: 3) {
                        Text(chip.emoji)
                        if chip.count > 1 {
                            Text("\(chip.count)")
                                .font(.caption.weight(.semibold))
                        }
                    }
                    .font(.callout)
                    .padding(.horizontal, 8)
                    .padding(.vertical, 2)
                    .background(ink.opacity(chip.isMine ? 0.25 : 0.12), in: .capsule)
                    .transition(.scale.combined(with: .opacity))
                }
            }
        }
    }

    private var uploadSpinner: some View {
        ProgressView()
            .tint(.white)
            .frame(width: 48, height: 48)
            .background(.black.opacity(0.45), in: .circle)
    }

    // MARK: - Text

    private var textBubble: some View {
        VStack(alignment: .leading, spacing: 6) {
            if message.replyToID != nil {
                quote(fillsWidth: false)
            }
            HStack(alignment: .lastTextBaseline, spacing: 6) {
                Text(message.text)
                metaLabel
                    .foregroundStyle(ink.opacity(0.65))
            }
            reactions
        }
        .foregroundStyle(ink)
        .padding(.horizontal, 12)
        .padding(.vertical, 8)
        .background(bubbleFill, in: .rect(cornerRadius: 18))
    }

    // MARK: - Custom (host-app components)

    @ViewBuilder private func customBubble(_ custom: CustomMessageContent) -> some View {
        if let component = components[custom.kind] {
            if component.usesBubble {
                VStack(alignment: .leading, spacing: 6) {
                    if message.replyToID != nil {
                        quote(fillsWidth: true)
                    }
                    component.makeView(message, custom)
                    HStack {
                        Spacer(minLength: 0)
                        metaLabel
                            .foregroundStyle(ink.opacity(0.65))
                    }
                    reactions
                }
                .foregroundStyle(ink)
                .padding(.horizontal, 10)
                .padding(.vertical, 8)
                .frame(maxWidth: 280, alignment: .leading)
                .background(bubbleFill, in: .rect(cornerRadius: 18))
            } else {
                component.makeView(message, custom)
                    .overlay(alignment: .bottomTrailing) {
                        metaLabel
                            .foregroundStyle(Color.white)
                            .padding(.horizontal, 6)
                            .padding(.vertical, 2)
                            .background(.black.opacity(0.45), in: .capsule)
                            .padding(8)
                    }
            }
        } else {
            // No component registered for this kind: show its summary as text.
            fallbackBubble(custom.summary)
        }
    }

    private func fallbackBubble(_ text: String) -> some View {
        HStack(alignment: .lastTextBaseline, spacing: 6) {
            Text(text)
            metaLabel
                .foregroundStyle(ink.opacity(0.65))
        }
        .foregroundStyle(ink)
        .padding(.horizontal, 12)
        .padding(.vertical, 8)
        .background(bubbleFill, in: .rect(cornerRadius: 18))
    }

    // MARK: - Photos (single photo or album)

    private static let mediaWidth: CGFloat = 250

    /// One photo, or an album of several, with the caption and any files below.
    private var photoBubble: some View {
        let hasFooter = !message.text.isEmpty || !reactionChips.isEmpty || !message.files.isEmpty

        return VStack(alignment: .leading, spacing: 6) {
            if message.replyToID != nil {
                quote(fillsWidth: true)
                    .padding(.horizontal, 6)
                    .padding(.top, 4)
            }

            if message.attachmentCount > 1 {
                attachmentCountLabel
                    .padding(.horizontal, 9)
                    .padding(.top, message.replyToID == nil ? 5 : 0)
            }

            albumGrid
                .clipShape(.rect(cornerRadius: 15))
                .overlay {
                    if isSending { uploadSpinner }
                }
                .overlay(alignment: .bottomTrailing) {
                    // Without a caption the meta info sits on top of the photos.
                    if message.text.isEmpty && message.files.isEmpty && message.voices.isEmpty {
                        metaLabel
                            .foregroundStyle(Color.white)
                            .padding(.horizontal, 6)
                            .padding(.vertical, 2)
                            .background(.black.opacity(0.45), in: .capsule)
                            .padding(8)
                    }
                }

            if !message.voices.isEmpty {
                voiceRows
                    .padding(.horizontal, 7)
            }

            if !message.files.isEmpty {
                fileRows
                    .padding(.horizontal, 7)
            }

            if !message.text.isEmpty || !message.files.isEmpty || !message.voices.isEmpty {
                HStack(alignment: .lastTextBaseline, spacing: 6) {
                    Text(message.text)
                    Spacer(minLength: 0)
                    metaLabel
                        .foregroundStyle(ink.opacity(0.65))
                }
                .padding(.horizontal, 9)
            }

            reactions
                .padding(.horizontal, 6)
        }
        .padding(.bottom, hasFooter ? 5 : 0)
        .frame(width: Self.mediaWidth)
        .foregroundStyle(ink)
        .padding(3)
        .background(bubbleFill, in: .rect(cornerRadius: 18))
    }

    /// A cell of the media grid: a photo or a video, by index in its array.
    private enum MediaTile {
        case photo(Int)
        case video(Int)
    }

    /// Photos first, then videos.
    private var mediaTiles: [MediaTile] {
        message.images.indices.map(MediaTile.photo) + message.videos.indices.map(MediaTile.video)
    }

    /// Telegram-style album layouts: 1 → natural aspect, 2 → side by side,
    /// 3 → one wide over two, 4+ → 2×2 with "+N" on the last tile.
    @ViewBuilder private var albumGrid: some View {
        let width = Self.mediaWidth
        let gap: CGFloat = 2
        let half = (width - gap) / 2
        let tiles = mediaTiles

        switch tiles.count {
        case 1:
            let size = tileSize(tiles[0]) ?? CGSize(width: 16, height: 9)
            let aspectRatio = size.height / max(size.width, 1)
            mediaTile(tiles[0], width: width, height: min(max(width * aspectRatio, 150), 330))
        case 2:
            HStack(spacing: gap) {
                mediaTile(tiles[0], width: half, height: 180)
                mediaTile(tiles[1], width: half, height: 180)
            }
        case 3:
            VStack(spacing: gap) {
                mediaTile(tiles[0], width: width, height: 170)
                HStack(spacing: gap) {
                    mediaTile(tiles[1], width: half, height: 124)
                    mediaTile(tiles[2], width: half, height: 124)
                }
            }
        default:
            VStack(spacing: gap) {
                HStack(spacing: gap) {
                    mediaTile(tiles[0], width: half, height: half)
                    mediaTile(tiles[1], width: half, height: half)
                }
                HStack(spacing: gap) {
                    mediaTile(tiles[2], width: half, height: half)
                    mediaTile(tiles[3], width: half, height: half)
                        .overlay {
                            if tiles.count > 4 {
                                Text("+\(tiles.count - 4)")
                                    .font(.title2.weight(.bold))
                                    .foregroundStyle(.white)
                                    .frame(maxWidth: .infinity, maxHeight: .infinity)
                                    .background(.black.opacity(0.45))
                                    .allowsHitTesting(false)
                            }
                        }
                }
            }
        }
    }

    private func tileSize(_ tile: MediaTile) -> CGSize? {
        switch tile {
        case .photo(let index):
            let image = message.images[index]
            return image.size ?? image.local?.size ?? image.url.flatMap { ImageLoader.shared.sizes[$0] }
        case .video(let index): return message.videos[index].thumbnail?.size
        }
    }

    @ViewBuilder private func mediaTile(_ tile: MediaTile, width: CGFloat, height: CGFloat) -> some View {
        switch tile {
        case .photo(let index):
            MessageImageView(image: message.images[index])
                .frame(width: width, height: height)
                .clipped()
                .modifier(ZoomSource(id: AlbumPhotoID(message: message.id, index: index), namespace: imageTransition))
                .contentShape(.rect)
                .onTapGesture { onOpenImage?(index) }
                .accessibilityLabel(message.images.count > 1 ? "Photo \(index + 1) of \(message.images.count)" : "Photo")
                .accessibilityAddTraits(onOpenImage == nil ? .isImage : [.isImage, .isButton])
        case .video(let index):
            let video = message.videos[index]
            VideoThumbnail(video: video)
                .frame(width: width, height: height)
                .clipped()
                .contentShape(.rect)
                .onTapGesture { onOpenVideo?(video) }
                .accessibilityElement(children: .ignore)
                .accessibilityLabel("Video, \(video.duration.voiceTimestamp)")
                .accessibilityAddTraits(.isButton)
        }
    }

    // MARK: - Voice

    /// One or more voice notes, with the caption above them.
    private var voiceBubble: some View {
        VStack(alignment: .leading, spacing: 8) {
            if message.replyToID != nil {
                quote(fillsWidth: true)
            }

            if message.attachmentCount > 1 {
                attachmentCountLabel
            }

            voiceRows

            if !message.files.isEmpty {
                fileRows
            }

            // Recordings don't take captions; text here belongs to the files above.
            if !message.text.isEmpty && !message.files.isEmpty {
                Text(message.text)
            }

            HStack {
                Spacer(minLength: 0)
                metaLabel
                    .font(.caption2)
                    .foregroundStyle(ink.opacity(0.7))
            }

            reactions
        }
        .frame(width: 214, alignment: .leading)
        .foregroundStyle(ink)
        .padding(.horizontal, 10)
        .padding(.vertical, 8)
        .background(bubbleFill, in: .rect(cornerRadius: 18))
    }

    private var attachmentCountLabel: some View {
        Text("\(message.attachmentCount) attachments")
            .font(.caption.weight(.medium))
            .foregroundStyle(ink.opacity(0.7))
    }

    /// A player row per voice note.
    private var voiceRows: some View {
        VStack(alignment: .leading, spacing: 8) {
            ForEach(message.voices) { note in
                voiceRow(note)
            }
        }
    }

    /// Play button, waveform (tap to seek), elapsed/total time and speed for one note.
    private func voiceRow(_ voice: VoiceNote) -> some View {
        let isCurrent = player?.currentID == voice.id
        let isPlaying = isCurrent && player?.isPlaying == true
        // Paused notes keep showing where they were left off.
        let progress = player?.progress(for: voice.id) ?? 0
        let waveformWidth: CGFloat = 150
        // Dark: white button with a colored icon. Light: colored button with a white icon.
        let iconColor = onLight ? Color.white : bubbleColor
        // Not on this device yet → download icon; fetching → spinner; failed → retry.
        let downloadState = voiceNotes?.state(for: voice.id) ?? .cached
        let isLoading = downloadState == .downloading || player?.preparingID == voice.id
        let playIcon = switch downloadState {
        case .remote: "arrow.down"
        case .failed: "arrow.clockwise"
        case .cached, .downloading: isPlaying ? "pause.fill" : "play.fill"
        }

        return HStack(spacing: 10) {
            Button {
                player?.toggle(voice)
            } label: {
                ZStack {
                    Circle().fill(onLight ? accent : Color.white)
                    if isSending || isLoading {
                        ProgressView().tint(iconColor)
                    } else {
                        Image(systemName: playIcon)
                            .font(.system(size: 17, weight: .bold))
                            .foregroundStyle(iconColor)
                            .contentTransition(.symbolEffect(.replace))
                    }
                }
                .frame(width: 42, height: 42)
            }
            .buttonStyle(.plain)
            .disabled(isSending)
            .accessibilityLabel(isPlaying ? "Pause" : "Play")
            .accessibilityHint(downloadState == .remote ? "Downloads the voice message" : "")

            VStack(alignment: .leading, spacing: 5) {
                WaveformView(samples: voice.waveform, progress: progress, color: ink)
                    .frame(width: waveformWidth, height: 22)
                    .contentShape(.rect)
                    // Tap anywhere on the waveform to jump there.
                    .onTapGesture { location in
                        player?.seek(voice, to: location.x / waveformWidth)
                    }

                HStack(spacing: 6) {
                    Text((isCurrent ? progress * voice.duration : voice.duration).voiceTimestamp)
                        .monospacedDigit()
                    if isCurrent, let player {
                        Button(action: player.cycleRate) {
                            Text(player.rateLabel)
                                .font(.caption2.weight(.bold))
                                .padding(.horizontal, 5)
                                .padding(.vertical, 1)
                                .background(ink.opacity(0.15), in: .capsule)
                        }
                        .buttonStyle(.plain)
                        .accessibilityLabel("Playback speed")
                    }
                }
                .font(.caption2)
                .foregroundStyle(ink.opacity(0.7))
            }
            .frame(width: waveformWidth, alignment: .leading)
        }
    }

    // MARK: - Files

    /// One or more files, with the caption below.
    private var fileBubble: some View {
        VStack(alignment: .leading, spacing: 8) {
            if message.replyToID != nil {
                quote(fillsWidth: true)
            }

            fileRows

            HStack(alignment: .lastTextBaseline, spacing: 6) {
                if !message.text.isEmpty {
                    Text(message.text)
                }
                Spacer(minLength: 0)
                metaLabel
                    .foregroundStyle(ink.opacity(0.65))
            }
            reactions
        }
        .frame(width: 230, alignment: .leading)
        .foregroundStyle(ink)
        .padding(.horizontal, 10)
        .padding(.vertical, 8)
        .background(bubbleFill, in: .rect(cornerRadius: 18))
    }

    /// A row per file: icon, name and size. Tapping opens it in Quick Look.
    private var fileRows: some View {
        VStack(alignment: .leading, spacing: 8) {
            ForEach(message.files, id: \.url) { file in
                HStack(spacing: 10) {
                    ZStack {
                        Circle().fill(ink.opacity(0.15))
                        if isSending {
                            ProgressView().tint(ink)
                        } else {
                            Image(systemName: "doc.fill")
                                .font(.system(size: 18))
                        }
                    }
                    .frame(width: 44, height: 44)

                    VStack(alignment: .leading, spacing: 3) {
                        Text(file.name)
                            .font(.subheadline.weight(.semibold))
                            .lineLimit(2)
                        Text(file.size, format: .byteCount(style: .file))
                            .font(.caption2)
                            .foregroundStyle(ink.opacity(0.7))
                    }
                    Spacer(minLength: 0)
                }
                .contentShape(.rect)
                .onTapGesture { onOpenFile?(file.url) }
                .accessibilityElement(children: .combine)
                .accessibilityAddTraits(.isButton)
            }
        }
    }
}

@available(iOS 18, *)
private struct ReactionChip: Identifiable {
    let emoji: String
    let count: Int
    let isMine: Bool
    var id: String { emoji }
}

/// Quoted message shown at the top of a reply bubble.
@available(iOS 18, *)
struct ReplyQuote: View {
    let original: Message?
    let accent: Color
    var fillsWidth = false
    /// Color of the quoted text; matches the bubble's text color.
    var textColor: Color = .white

    var body: some View {
        HStack(spacing: 6) {
            if let image = original?.image {
                Image(uiImage: image)
                    .resizable()
                    .scaledToFill()
                    .frame(width: 30, height: 30)
                    .clipShape(.rect(cornerRadius: 4))
            }
            VStack(alignment: .leading, spacing: 0) {
                Text(original?.senderName ?? "Deleted message")
                    .font(.caption.weight(.semibold))
                    .foregroundStyle(accent)
                if let original {
                    Text(original.previewText)
                        .font(.caption)
                        .foregroundStyle(textColor.opacity(0.85))
                        .lineLimit(1)
                }
            }
        }
        .padding(.vertical, 4)
        .padding(.leading, 9)
        .padding(.trailing, 8)
        .frame(maxWidth: fillsWidth ? .infinity : nil, alignment: .leading)
        .overlay(alignment: .leading) {
            Rectangle().fill(accent).frame(width: 3)
        }
        .background(accent.opacity(0.15))
        .clipShape(.rect(cornerRadius: 6))
        .contentShape(.rect)
    }
}

/// Marks a view as the source of a zoom transition, when a namespace is available.
@available(iOS 18, *)
private struct ZoomSource<ID: Hashable>: ViewModifier {
    let id: ID
    let namespace: Namespace.ID?

    func body(content: Content) -> some View {
        if let namespace {
            content.matchedTransitionSource(id: id, in: namespace) { source in
                source.clipShape(.rect(cornerRadius: 15))
            }
        } else {
            content
        }
    }
}

/// Identifies one photo of a message for the zoom transition into the viewer.
@available(iOS 18, *)
struct AlbumPhotoID: Hashable {
    let message: Message.ID
    let index: Int
}

/// A video's thumbnail with a "▶ 0:07" badge, used in message grids and the composer.
@available(iOS 18, *)
struct VideoThumbnail: View {
    let video: VideoAttachment
    var compact = false

    var body: some View {
        // The thumbnail fills (and is clipped to) the frame it's given, so the badge is
        // placed against the visible area rather than the overflowing image.
        Color.black.opacity(0.6)
            .overlay {
                if let thumbnail = video.thumbnail {
                    Image(uiImage: thumbnail)
                        .resizable()
                        .scaledToFill()
                } else if let poster = video.posterURL {
                    MessageImageView(image: MessageImage(url: poster))
                }
            }
            .clipped()
            .overlay(alignment: .bottomLeading) {
            HStack(spacing: 3) {
                Image(systemName: "play.fill")
                    .font(.system(size: compact ? 7 : 10, weight: .bold))
                Text(video.duration.voiceTimestamp)
                    .font(.system(size: compact ? 9 : 12, weight: .semibold).monospacedDigit())
            }
            .foregroundStyle(.white)
            .padding(.horizontal, compact ? 4 : 7)
            .padding(.vertical, compact ? 2 : 4)
            .background(.black.opacity(0.55), in: .capsule)
            .padding(compact ? 4 : 8)
        }
    }
}
