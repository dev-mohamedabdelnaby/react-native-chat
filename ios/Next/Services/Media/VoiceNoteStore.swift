import Foundation
import Observation

/// Where a voice note's audio is. A local `file://` note plays as it is; a remote one is downloaded
/// once into `Caches/nativechat/voice`, which `clearChatCache()` empties. Concurrent requests for
/// the same note share one download, and the state is observable so bubbles show loading / retry.
@available(iOS 18, *)
@Observable
final class VoiceNoteStore {
    enum State: Equatable {
        /// On the server only; playing it will download it.
        case remote
        case downloading
        case cached
        case failed
    }

    private(set) var downloading: Set<String> = []
    private(set) var failed: Set<String> = []
    /// Bumped whenever cache contents change, so `state(for:)` is re-read.
    private(set) var revision = 0

    @ObservationIgnored private var inFlight: [String: Task<URL, Error>] = [:]
    @ObservationIgnored private var urls: [String: URL] = [:]

    static let directory = FileManager.default.urls(for: .cachesDirectory, in: .userDomainMask)[0]
        .appending(path: "nativechat/voice", directoryHint: .isDirectory)

    /// Where each note's audio comes from, from the thread's `voice` rows.
    func register(_ notes: [VoiceNote]) {
        for note in notes { if let url = note.url { urls[note.id] = url } }
    }

    func state(for id: String) -> State {
        _ = revision
        if downloading.contains(id) { return .downloading }
        if local(id) != nil { return .cached }
        if failed.contains(id) { return .failed }
        return .remote
    }

    private func local(_ id: String) -> URL? {
        guard let url = urls[id] else { return nil }
        if url.isFileURL { return FileManager.default.fileExists(atPath: url.path) ? url : nil }
        let cached = Self.cachedFile(for: url)
        return FileManager.default.fileExists(atPath: cached.path) ? cached : nil
    }

    private static func cachedFile(for remote: URL) -> URL {
        let name = remote.absoluteString.unicodeScalars
            .map { CharacterSet.alphanumerics.contains($0) ? String($0) : "_" }.joined().suffix(120)
        return directory.appending(path: name + ".m4a")
    }

    /// Moves a fresh recording into the cache folder and returns the note to send.
    func importRecording(_ recording: RecordedVoice) throws -> VoiceNote {
        try FileManager.default.createDirectory(at: Self.directory, withIntermediateDirectories: true)
        let id = UUID().uuidString
        let destination = Self.directory.appending(path: "\(id).m4a")
        try FileManager.default.moveItem(at: recording.fileURL, to: destination)
        let note = VoiceNote(id: id, duration: recording.duration, waveform: recording.waveform, url: destination)
        register([note])
        revision += 1
        return note
    }

    /// The local file for `note`, downloading it the first time.
    func localURL(for note: VoiceNote) async throws -> URL {
        if let url = note.url { urls[note.id] = url }
        if let local = local(note.id) { return local }
        guard let remote = urls[note.id] else { throw CocoaError(.fileNoSuchFile) }
        if let task = inFlight[note.id] { return try await task.value }

        let id = note.id
        let task = Task<URL, Error> {
            let (temporary, _) = try await URLSession.shared.download(from: remote)
            try FileManager.default.createDirectory(at: Self.directory, withIntermediateDirectories: true)
            let destination = Self.cachedFile(for: remote)
            try? FileManager.default.removeItem(at: destination)
            try FileManager.default.moveItem(at: temporary, to: destination)
            return destination
        }
        inFlight[id] = task
        downloading.insert(id)
        failed.remove(id)
        defer {
            inFlight[id] = nil
            downloading.remove(id)
            revision += 1
        }
        do {
            return try await task.value
        } catch {
            if !(error is CancellationError) { failed.insert(id) }
            throw error
        }
    }

    /// Deletes a recording removed from the composer before sending.
    func remove(_ id: String) {
        inFlight[id]?.cancel()
        if let url = urls[id], url.isFileURL, url.path.hasPrefix(Self.directory.path) {
            try? FileManager.default.removeItem(at: url)
        }
        failed.remove(id)
        revision += 1
    }

    func cancelDownloads() {
        inFlight.values.forEach { $0.cancel() }
        inFlight.removeAll()
        downloading.removeAll()
    }
}
