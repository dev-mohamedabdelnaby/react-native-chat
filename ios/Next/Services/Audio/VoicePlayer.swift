import AVFoundation
import Observation
import SwiftUI

/// Plays one voice note at a time and publishes its progress.
///
/// Tracked per **voice note** (`VoiceNote.id`), not per message, because one message can
/// carry several recordings.
///
/// Starting a note pauses the current one and remembers its position, so each note
/// resumes where it was left. Audio files come from `VoiceNoteStore` (cache first,
/// downloaded once otherwise). One player per signed-in user, shared by all chats.
@available(iOS 18, *)
@Observable
final class VoicePlayer {
    /// The voice note that's playing or paused.
    private(set) var currentID: VoiceNote.ID?
    private(set) var isPlaying = false
    /// The note whose audio is being fetched or prepared (shows a spinner).
    private(set) var preparingID: VoiceNote.ID?
    /// Playback progress of the current note in 0...1.
    private(set) var progress: Double = 0
    private(set) var rate: Float = 1
    /// Where paused notes were left off (0...1), so they resume from there.
    private(set) var pausedProgress: [VoiceNote.ID: Double] = [:]

    /// Exact paused positions in seconds, used to resume playback.
    @ObservationIgnored private var pausedTimes: [VoiceNote.ID: TimeInterval] = [:]
    /// Notes with a saved position, oldest first. Positions are remembered for the most
    /// recent `maxSavedPositions` notes only (LRU), so they can't pile up over a long session.
    @ObservationIgnored private var savedOrder: [VoiceNote.ID] = []
    private static let maxSavedPositions = 50
    @ObservationIgnored private var player: AVAudioPlayer?
    @ObservationIgnored private var progressTask: Task<Void, Never>?
    /// The in-flight start, so a newer tap replaces an older one.
    @ObservationIgnored private var startTask: Task<Void, Never>?
    @ObservationIgnored private let voiceNotes: VoiceNoteStore

    init(voiceNotes: VoiceNoteStore) {
        self.voiceNotes = voiceNotes
    }

    var rateLabel: String {
        switch rate {
        case 1.5: "1.5×"
        case 2: "2×"
        default: "1×"
        }
    }

    /// Progress to show for a note: live for the current one, saved for paused ones.
    func progress(for id: VoiceNote.ID) -> Double {
        id == currentID ? progress : (pausedProgress[id] ?? 0)
    }

    func toggle(_ note: VoiceNote) {
        if note.id == currentID, let player {
            if isPlaying {
                pause()
            } else {
                player.play()
                isPlaying = true
                trackProgress()
            }
        } else {
            start(note)
        }
    }

    /// Jumps to `fraction` of the note, starting it if it isn't the current one.
    func seek(_ note: VoiceNote, to fraction: Double) {
        let fraction = min(max(fraction, 0), 1)
        guard note.id == currentID, let player else {
            start(note, at: fraction)
            return
        }
        player.currentTime = fraction * player.duration
        progress = fraction
    }

    func cycleRate() {
        rate = switch rate {
        case 1: 1.5
        case 1.5: 2
        default: 1
        }
        player?.rate = rate
    }

    /// Pauses the current note, keeping its position. A note that is still downloading
    /// or getting ready is cancelled instead, so it can't start playing afterwards.
    func pause() {
        if player == nil, startTask != nil {
            startTask?.cancel()
            startTask = nil
            preparingID = nil
            currentID = nil
            return
        }
        guard isPlaying, let player else { return }
        player.pause()
        isPlaying = false
        progressTask?.cancel()
    }

    func stop() {
        startTask?.cancel()
        startTask = nil
        progressTask?.cancel()
        player?.stop()
        player = nil
        currentID = nil
        preparingID = nil
        isPlaying = false
        progress = 0
    }

    /// Stops playback and forgets every saved position (log out).
    func reset() {
        stop()
        pausedTimes.removeAll()
        pausedProgress.removeAll()
        savedOrder.removeAll()
    }

    /// Starts `note`, from `fraction` if given, otherwise from where it was paused.
    private func start(_ note: VoiceNote, at fraction: Double? = nil) {
        // Pause whatever was playing and remember where it was, so it resumes later.
        if let currentID, let player {
            savePosition(of: currentID, time: player.currentTime, duration: player.duration)
        }
        stop()

        // Show the new note as current right away; audio starts once the file is
        // local (cached, or downloaded once) and the session is active.
        currentID = note.id
        preparingID = note.id
        startTask = Task { [weak self, voiceNotes] in
            do {
                let url = try await voiceNotes.localURL(for: note)
                try await AudioSession.activate()
                guard let self, !Task.isCancelled else { return }

                // An explicit seek wins; otherwise continue from where it was paused.
                let player = try await Self.startPlayer(
                    url: url,
                    rate: self.rate,
                    fraction: fraction,
                    time: self.pausedTimes[note.id]
                )
                guard !Task.isCancelled else {
                    player.stop()
                    return
                }
                self.forgetPosition(of: note.id)
                self.progress = player.currentTime / max(player.duration, 0.01)
                self.preparingID = nil
                self.player = player
                self.isPlaying = true
                self.trackProgress()
            } catch {
                guard let self, !Task.isCancelled else { return }
                self.stop()
            }
        }
    }

    /// Remembers where `id` was left, evicting the least recently saved note beyond the cap.
    private func savePosition(of id: VoiceNote.ID, time: TimeInterval, duration: TimeInterval) {
        pausedTimes[id] = time
        pausedProgress[id] = time / max(duration, 0.01)
        savedOrder.removeAll { $0 == id }
        savedOrder.append(id)
        while savedOrder.count > Self.maxSavedPositions {
            let oldest = savedOrder.removeFirst()
            pausedTimes[oldest] = nil
            pausedProgress[oldest] = nil
        }
    }

    private func forgetPosition(of id: VoiceNote.ID) {
        pausedTimes[id] = nil
        pausedProgress[id] = nil
        savedOrder.removeAll { $0 == id }
    }

    /// Creates, prepares and starts a player off the main thread: `prepareToPlay()`
    /// and `play()` touch the audio session, which can stall the UI.
    nonisolated private static func startPlayer(
        url: URL,
        rate: Float,
        fraction: Double?,
        time: TimeInterval?
    ) async throws -> AVAudioPlayer {
        try await Task.detached(priority: .userInitiated) {
            let player = try AVAudioPlayer(contentsOf: url)
            player.enableRate = true
            player.rate = rate
            player.prepareToPlay()
            let resumeTime = fraction.map { $0 * player.duration } ?? time ?? 0
            player.currentTime = resumeTime
            player.play()
            // Some compressed files ignore a seek made before playback starts,
            // so apply it again if it didn't stick.
            if abs(player.currentTime - resumeTime) > 0.25 {
                player.currentTime = resumeTime
            }
            return player
        }.value
    }

    private func trackProgress() {
        progressTask?.cancel()
        progressTask = Task { [weak self] in
            while !Task.isCancelled {
                guard let self, let player = self.player else { return }
                if player.isPlaying {
                    self.progress = player.currentTime / max(player.duration, 0.01)
                } else if self.isPlaying {
                    // Reached the end on its own.
                    self.stop()
                    return
                }
                try? await Task.sleep(for: .milliseconds(30))
            }
        }
    }
}

/// Bar waveform; bars before `progress` are drawn fully opaque.
@available(iOS 18, *)
struct WaveformView: View {
    let samples: [Float]
    var progress: Double = 0
    var color: Color = .white

    var body: some View {
        Canvas { context, size in
            guard !samples.isEmpty else { return }
            let barWidth: CGFloat = 2.5
            let count = CGFloat(samples.count)
            let gap = max(0, (size.width - barWidth * count) / max(count - 1, 1))

            for (index, sample) in samples.enumerated() {
                let height = max(3, CGFloat(sample) * size.height)
                // Bars grow symmetrically up and down from the vertical center.
                let rect = CGRect(
                    x: CGFloat(index) * (barWidth + gap),
                    y: (size.height - height) / 2,
                    width: barWidth,
                    height: height
                )
                let isPlayed = Double(index) / Double(samples.count) < progress
                context.fill(
                    Path(roundedRect: rect, cornerRadius: barWidth / 2),
                    with: .color(color.opacity(isPlayed ? 1 : 0.45))
                )
            }
        }
        // Canvas drawing isn't mirrored in RTL; flip it so playback fills from the
        // leading edge (tap-to-seek locations are already in mirrored local space).
        .flipsForRightToLeftLayoutDirection(true)
    }
}
