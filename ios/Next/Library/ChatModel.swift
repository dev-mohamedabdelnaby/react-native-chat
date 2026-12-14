import Observation
import SwiftUI
import UIKit

/// What the iOS 18 screen asks of the app. `ChatScreenHost` forwards each to its JS event; the
/// library never acts on the app's data.
@available(iOS 18, *)
enum NextChatEvent {
    case send(json: String)
    case retry(String)
    case delete([String], forEveryone: Bool)
    case react(String, emoji: String)
    case menu(String, action: String)
    case openMedia(String)
    case jumpTo(String)
    case card(String, actionId: String)
    case loadMore
    case typing(Bool)
    case back
    case avatarPress
    case call
    case headerAction(String)
}

/// The thread the screen shows. The rows come from the `messages` prop; every change the user makes
/// goes to JS as an event, and comes back as new rows. The only state kept here is the screen's
/// own: the reply bar, and rows deleted while JS has not answered yet.
@available(iOS 18, *)
@Observable
final class ChatModel {
    private(set) var messages: [Message] = []
    /// Pinned message IDs, oldest first.
    private(set) var pinnedIDs: [Message.ID] = []
    var replyingTo: Message?
    /// The first page is not in yet (the `loading` prop).
    var isLoading = true
    var hasMoreHistory = false
    private(set) var isLoadingOlder = false
    /// Name of whoever is typing, or `nil`.
    private(set) var typingName: String?
    var isContactTyping: Bool { typingName != nil }
    var contact = Contact(name: "", initials: "", color: .purple, lastMessage: "", time: "", unreadCount: 0)
    /// Last error, shown as a toast.
    var errorText: String?

    @ObservationIgnored var emit: (NextChatEvent) -> Void = { _ in }
    @ObservationIgnored let voiceNotes = VoiceNoteStore()
    /// Deleted here, still in the `messages` prop until JS takes them out.
    @ObservationIgnored private var deleting: Set<String> = []
    @ObservationIgnored private var rows: [ChatMessage] = []

    // MARK: - Props

    func setRows(_ rows: [ChatMessage]) {
        self.rows = rows
        let ids = Set(rows.map(\.id))
        deleting.formIntersection(ids)
        let converted = rows.compactMap { Self.message(from: $0) }.filter { !deleting.contains($0.id) }
        voiceNotes.register(converted.flatMap(\.voices))
        messages = converted
        pinnedIDs = rows.filter { $0.pinned && !deleting.contains($0.id) }.map(\.id)
        if let reply = replyingTo, !ids.contains(reply.id) { replyingTo = nil }
        isLoadingOlder = false
    }

    func setTyping(_ typing: Bool) {
        typingName = typing ? contact.name : nil
    }

    func setContact(title: String) {
        let initials = title.split(separator: " ").prefix(2).compactMap(\.first).map(String.init).joined().uppercased()
        contact = Contact(name: title, initials: initials, color: .purple, lastMessage: "", time: "", unreadCount: 0)
    }

    // MARK: - Reading

    /// What a reply quotes: the loaded original, or the preview JS sent with the reply.
    func replyTarget(of reply: Message) -> Message? {
        if let original = message(with: reply.replyToID) { return original }
        guard let preview = reply.replyPreview else { return nil }
        var quoted = Message(text: preview.preview, isOutgoing: false, authorName: preview.senderLabel)
        quoted.id = preview.id
        return quoted
    }

    /// The prop row a message came from.
    func row(_ id: Message.ID) -> ChatMessage? { rows.first { $0.id == id } }

    var pinnedMessages: [Message] {
        pinnedIDs.compactMap { message(with: $0) }
    }

    func message(with id: Message.ID?) -> Message? {
        guard let id else { return nil }
        return messages.first { $0.id == id }
    }

    func isPinned(_ id: Message.ID) -> Bool {
        pinnedIDs.contains(id)
    }

    /// Waits for the first page (the `loading` prop going false).
    func load() async {
        while isLoading, !Task.isCancelled {
            try? await Task.sleep(for: .milliseconds(50))
        }
    }

    /// Asks JS for the page before the oldest row and waits for it, or for 8 seconds.
    func loadOlder() async {
        guard hasMoreHistory, !isLoadingOlder else { return }
        isLoadingOlder = true
        emit(.loadMore)
        // shortcut: JS has no "page failed" signal for the screen; give up waiting after 8 s.
        for _ in 0..<160 where isLoadingOlder && !Task.isCancelled {
            try? await Task.sleep(for: .milliseconds(50))
        }
        isLoadingOlder = false
    }

    // MARK: - Sending

    /// Sends what the composer holds as one `OutgoingMessage`. Pictures are written to
    /// `Caches/nativechat/outgoing` first, so the URI stays valid and `clearChatCache()` takes them.
    func send(
        text: String = "",
        images: [UIImage] = [],
        videos: [VideoAttachment] = [],
        voices: [VoiceNote] = [],
        files: [FileAttachment] = []
    ) {
        var attachments: [[String: Any]] = []
        for image in images {
            guard let url = Self.store(image) else { continue }
            attachments.append([
                "kind": "image", "uri": url.absoluteString,
                "width": Double(image.size.width * image.scale), "height": Double(image.size.height * image.scale),
            ])
        }
        for video in videos {
            let url = Self.keep(video.url)
            attachments.append(["kind": "video", "uri": url.absoluteString, "duration": video.duration])
        }
        for file in files {
            let url = Self.keep(file.url)
            attachments.append(["kind": "file", "uri": url.absoluteString, "name": file.name, "size": Double(file.size)])
        }
        for voice in voices {
            guard let url = voice.url else { continue }
            attachments.append([
                "kind": "voice", "uri": url.absoluteString, "duration": voice.duration,
                "waveform": voice.waveform.map(Double.init),
            ])
        }
        guard !text.isEmpty || !attachments.isEmpty else { return }
        var message: [String: Any] = ["text": text, "attachments": attachments]
        if let reply = replyingTo?.id { message["replyToId"] = reply }
        replyingTo = nil
        guard let data = try? JSONSerialization.data(withJSONObject: message),
              let json = String(data: data, encoding: .utf8)
        else { return }
        emit(.send(json: json))
    }

    /// Sends a fresh recording on its own.
    func send(recording: RecordedVoice) {
        guard let note = prepareVoice(recording) else { return }
        send(voices: [note])
    }

    /// Moves a fresh recording into the cache without sending it, so it can wait in the
    /// composer next to photos and text. `nil` if it couldn't be saved.
    func prepareVoice(_ recording: RecordedVoice) -> VoiceNote? {
        do {
            return try voiceNotes.importRecording(recording)
        } catch {
            errorText = String(localized: "Couldn't save the voice message.")
            return nil
        }
    }

    /// Deletes a recording that was removed from the composer before sending.
    func discardVoice(_ note: VoiceNote) {
        voiceNotes.remove(note.id)
    }

    func retry(_ id: Message.ID) { emit(.retry(id)) }

    /// The row goes now, under the dust; JS removes it from the thread (or sends it back if the
    /// backend refuses).
    func delete(_ id: Message.ID, forEveryone: Bool) {
        deleting.insert(id)
        messages.removeAll { $0.id == id }
        pinnedIDs.removeAll { $0 == id }
        if replyingTo?.id == id { replyingTo = nil }
        emit(.delete([id], forEveryone: forEveryone))
    }

    func togglePin(_ id: Message.ID) { emit(.menu(id, action: "pin")) }

    func toggleReaction(_ emoji: String, on id: Message.ID) { emit(.react(id, emoji: emoji)) }

    // MARK: - Files

    static let outgoingDirectory = FileManager.default.urls(for: .cachesDirectory, in: .userDomainMask)[0]
        .appending(path: "nativechat/outgoing", directoryHint: .isDirectory)

    private static func store(_ image: UIImage) -> URL? {
        guard let data = image.jpegData(compressionQuality: 0.9) else { return nil }
        try? FileManager.default.createDirectory(at: outgoingDirectory, withIntermediateDirectories: true)
        let url = outgoingDirectory.appending(path: "\(UUID().uuidString).jpg")
        guard (try? data.write(to: url)) != nil else { return nil }
        ImageLoader.shared.remember(image, for: url)
        return url
    }

    /// A picked file moved out of the temporary folder, where the system may delete it.
    private static func keep(_ url: URL) -> URL {
        guard url.isFileURL, !url.path.hasPrefix(outgoingDirectory.path) else { return url }
        try? FileManager.default.createDirectory(at: outgoingDirectory, withIntermediateDirectories: true)
        let destination = outgoingDirectory.appending(path: "\(UUID().uuidString)-\(url.lastPathComponent)")
        do {
            try FileManager.default.moveItem(at: url, to: destination)
            return destination
        } catch {
            return url
        }
    }

    // MARK: - Rows

    private static func size(_ width: Double?, _ height: Double?) -> CGSize? {
        guard let width, let height, width > 0, height > 0 else { return nil }
        return CGSize(width: width, height: height)
    }

    /// A row of the `messages` prop as the screen draws it. Day rows are dropped: the screen
    /// groups by date itself.
    static func message(from row: ChatMessage) -> Message? {
        var message = Message(text: "", isOutgoing: row.mine)
        message.id = row.id
        message.date = Date(timeIntervalSince1970: row.at / 1000)
        message.authorName = row.senderLabel
        message.isEdited = row.edited
        message.progress = row.progress
        message.replyToID = row.replyTo?.id
        message.replyPreview = row.replyTo
        message.myReaction = row.reactions.first(where: \.mine)?.emoji
        // shortcut: the bubble shows one reaction per side; extra emoji from a group are not drawn.
        message.theirReaction = row.reactions.first(where: { !$0.mine || $0.count > 1 })?.emoji
        message.status = switch row.receipt {
        case .sending: .sending
        case .sent: .sent
        case .delivered: .delivered
        case .failed: .failed
        case .read, nil: .read
        }

        switch row.payload {
        case let .text(text):
            message.text = text
        case let .image(uri, width, height, caption):
            message.images = [MessageImage(url: URL(string: uri), size: size(width, height))]
            message.text = caption ?? ""
        case let .video(uri, poster, duration, caption):
            guard let url = URL(string: uri) else { return nil }
            message.videos = [VideoAttachment(url: url, thumbnail: nil, duration: duration, posterURL: poster.flatMap(URL.init(string:)))]
            message.text = caption ?? ""
        case let .album(items, caption):
            for item in items {
                guard let url = URL(string: item.uri) else { continue }
                switch item.kind {
                case .image: message.images.append(MessageImage(url: url, size: size(item.width, item.height)))
                case .video: message.videos.append(VideoAttachment(url: url, thumbnail: nil, duration: item.duration ?? 0))
                }
            }
            message.text = caption ?? ""
        case let .voice(uri, duration, waveform, _):
            message.voices = [VoiceNote(id: row.id, duration: duration, waveform: waveform.map(Float.init), url: URL(string: uri))]
        case let .file(uri, name, size, _):
            guard let url = URL(string: uri) else { return nil }
            message.files = [FileAttachment(url: url, name: name, size: Int64(size))]
        case let .card(title, _, _, _, _):
            // Drawn from the row itself (`row(_:)`), with the original screen's card view.
            message.custom = CustomMessageContent(kind: "card", summary: title)
        case let .deleted(text):
            message.custom = CustomMessageContent(kind: "deleted", summary: text)
        case let .system(text):
            message.custom = CustomMessageContent(kind: "system", summary: text)
        case .day:
            return nil
        }
        return message
    }
}
