import UIKit

@available(iOS 18, *)
enum DeliveryStatus: Equatable {
    case sending, sent, delivered, read, failed
}

/// A voice message. It's identified by `id` (shared with the server); the audio file
/// itself lives in `VoiceNoteCache` and is resolved through `VoiceNoteStore`, so a note
/// is only ever downloaded once.
@available(iOS 18, *)
struct VoiceNote: Equatable, Sendable, Identifiable {
    let id: String
    let duration: TimeInterval
    /// Normalized bar heights in 0...1.
    let waveform: [Float]
    /// The audio: a local file, or a remote one `VoiceNoteStore` downloads once.
    var url: URL? = nil
}

/// A video in a message: shown as its thumbnail with a ▶ duration badge, played full screen.
@available(iOS 18, *)
struct VideoAttachment: Equatable {
    let url: URL
    let thumbnail: UIImage?
    let duration: TimeInterval
    /// A poster frame from JS, used when there is no `thumbnail`.
    var posterURL: URL? = nil
}

@available(iOS 18, *)
struct FileAttachment: Equatable {
    let url: URL
    let name: String
    let size: Int64
}

/// Content for a message type the chat doesn't know about, drawn by a view the host
/// app registers with `.messageComponent(_:)`. `kind` picks the component; `payload`
/// carries its data; `summary` is used in reply quotes, the pinned banner and as a
/// fallback when no component is registered for `kind`.
@available(iOS 18, *)
struct CustomMessageContent: Equatable, Sendable {
    let kind: String
    var payload: [String: String] = [:]
    var summary: String
}

@available(iOS 18, *)
struct Message: Identifiable, Equatable {
    var id = UUID().uuidString
    var text: String
    var isOutgoing: Bool
    /// Photos in the message: one is a single photo, more is an album. `text` is the caption.
    var images: [MessageImage] = []
    /// Videos, shown in the same grid as the photos. `text` is the caption.
    var videos: [VideoAttachment] = []
    /// Voice notes. A message can carry several (recorded into the composer one by one).
    var voices: [VoiceNote] = []
    /// Files (including videos, which are sent as files). `text` is the caption.
    var files: [FileAttachment] = []
    var custom: CustomMessageContent? = nil
    /// Who sent an incoming message (a group member, or the contact in a personal chat).
    var authorName: String? = nil
    var replyToID: Message.ID? = nil
    var date: Date = .now
    var status: DeliveryStatus = .read
    /// Reaction I put on the message.
    var myReaction: String? = nil
    /// Reaction the other person put on the message.
    var theirReaction: String? = nil
    var isEdited = false
    /// Shown above a reply: the app supplies it, so a quote of a message outside the loaded
    /// window still renders.
    var replyPreview: ReplyRef? = nil
    /// Upload or download progress, 0...1; nil when settled.
    var progress: Double? = nil
}

@available(iOS 18, *)
extension Message {
    /// The first photo, for one-photo previews (reply quotes, the pinned banner, copy).
    var image: UIImage? { images.first?.uiImage }
    /// The first voice note, for one-line previews.
    var voice: VoiceNote? { voices.first }
    /// The first file, for one-line previews.
    var file: FileAttachment? { files.first }
    var hasMedia: Bool { !images.isEmpty || !videos.isEmpty || !voices.isEmpty || !files.isEmpty }
    /// Photos, videos, voice notes and files together.
    var attachmentCount: Int { images.count + videos.count + voices.count + files.count }

    var senderName: String { isOutgoing ? localized("You") : (authorName ?? "") }

    /// One-line summary used in reply quotes and the pinned banner.
    var previewText: String {
        if let custom { return custom.summary }
        if !text.isEmpty, hasMedia {
            return (!images.isEmpty ? "📷 " : !videos.isEmpty ? "🎬 " : !voices.isEmpty ? "🎤 " : "📄 ") + text
        }
        if attachmentCount > 1, [images.count, videos.count, voices.count, files.count].filter({ $0 > 0 }).count > 1 {
            return localized("📎 \(attachmentCount) attachments")
        }
        if voices.count > 1 { return localized("🎤 \(voices.count) voice messages") }
        if let voice { return localized("🎤 Voice message (\(voice.duration.voiceTimestamp))") }
        if images.count > 1 { return localized("📷 \(images.count) photos") }
        if videos.count > 1 { return localized("🎬 \(videos.count) videos") }
        if !videos.isEmpty { return localized("🎬 Video") }
        if image != nil { return localized("📷 Photo") }
        if files.count > 1 { return localized("📄 \(files.count) files") }
        if let file { return "📄 \(file.name)" }
        return text
    }
}

@available(iOS 18, *)
extension TimeInterval {
    /// "0:07" style timestamp.
    var voiceTimestamp: String {
        let seconds = max(0, Int(rounded()))
        return String(format: "%d:%02d", seconds / 60, seconds % 60)
    }
}
