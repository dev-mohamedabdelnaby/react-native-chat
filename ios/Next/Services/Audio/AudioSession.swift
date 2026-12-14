import AVFoundation

/// Shared audio session setup for voice playback and recording.
@available(iOS 18, *)
enum AudioSession {
    /// Configures the session for play-and-record and activates it without blocking
    /// the main thread.
    static func activate() async throws {
        let session = AVAudioSession.sharedInstance()
        // Changing the category of an active session blocks the calling thread,
        // so only touch it when it actually needs to change.
        if session.category != .playAndRecord || !session.categoryOptions.contains(.defaultToSpeaker) {
            try session.setCategory(.playAndRecord, mode: .default, options: [.defaultToSpeaker])
        }
        if #available(iOS 27, *) {
            _ = try await session.activate(options: [])
        } else {
            // Activation blocks, so it runs off the main thread.
            try await Task.detached { try AVAudioSession.sharedInstance().setActive(true) }.value
        }
    }
}
