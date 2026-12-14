import UIKit

/// Something picked to send that's waiting in the composer, shown as a thumbnail with a
/// remove button. Everything waiting is sent together, with the typed text as caption,
/// as a single message.
@available(iOS 18, *)
struct PendingAttachment: Identifiable {
    enum Content {
        case photo(UIImage)
        case video(VideoAttachment)
        /// A recording made while composing; already in the voice cache.
        case voice(VoiceNote)
        case file(FileAttachment)
    }

    let id = UUID()
    let content: Content
}
