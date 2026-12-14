import AVFoundation
import Observation

/// A just-finished recording in a temporary file. `VoiceNoteStore.importRecording(_:)`
/// moves it into the cache and turns it into a `VoiceNote` with an ID.
@available(iOS 18, *)
struct RecordedVoice {
    let fileURL: URL
    let duration: TimeInterval
    let waveform: [Float]
}

/// Records a voice note to an m4a file while sampling the input level for a live waveform.
@available(iOS 18, *)
@Observable
final class VoiceRecorder {
    enum StartResult {
        case started
        /// Permission prompt was just shown; the user has to press again.
        case needsPermission
        case denied
        case failed
    }

    private(set) var isRecording = false
    private(set) var elapsed: TimeInterval = 0
    /// Input levels in 0...1, sampled every 50ms.
    private(set) var levels: [Float] = []

    @ObservationIgnored private var recorder: AVAudioRecorder?
    @ObservationIgnored private var meterTask: Task<Void, Never>?

    func start() async -> StartResult {
        switch AVAudioApplication.shared.recordPermission {
        case .granted:
            break
        case .undetermined:
            Task { _ = await AVAudioApplication.requestRecordPermission() }
            return .needsPermission
        default:
            return .denied
        }

        do {
            // Async activation keeps the main thread responsive.
            try await AudioSession.activate()

            let url = FileManager.default.temporaryDirectory
                .appendingPathComponent("voice-\(UUID().uuidString).m4a")
            let settings: [String: Any] = [
                AVFormatIDKey: Int(kAudioFormatMPEG4AAC),
                AVSampleRateKey: 44_100,
                AVNumberOfChannelsKey: 1,
                AVEncoderAudioQualityKey: AVAudioQuality.high.rawValue,
            ]
            guard let recorder = try await Self.startRecorder(url: url, settings: settings) else {
                return .failed
            }

            self.recorder = recorder
            levels = []
            elapsed = 0
            isRecording = true
            startMetering()
            return .started
        } catch {
            return .failed
        }
    }

    /// Creates and starts the recorder off the main thread: `record()` touches the
    /// audio session, which can stall the UI. Returns `nil` if recording didn't start.
    nonisolated private static func startRecorder(url: URL, settings: [String: Any]) async throws -> AVAudioRecorder? {
        try await Task.detached(priority: .userInitiated) {
            let recorder = try AVAudioRecorder(url: url, settings: settings)
            recorder.isMeteringEnabled = true
            return recorder.record() ? recorder : nil
        }.value
    }

    /// Stops and returns the recording, or `nil` if it was too short to keep.
    func stop() -> RecordedVoice? {
        guard let recorder else { return nil }
        let duration = recorder.currentTime
        let url = recorder.url
        let samples = levels
        recorder.stop()
        reset()

        guard duration >= 0.5 else {
            try? FileManager.default.removeItem(at: url)
            return nil
        }
        return RecordedVoice(fileURL: url, duration: duration, waveform: Self.waveform(from: samples))
    }

    func cancel() {
        recorder?.stop()
        recorder?.deleteRecording()
        reset()
    }

    private func reset() {
        meterTask?.cancel()
        meterTask = nil
        recorder = nil
        isRecording = false
        elapsed = 0
        levels = []
    }

    private func startMetering() {
        meterTask = Task { [weak self] in
            while !Task.isCancelled {
                guard let self, let recorder = self.recorder, recorder.isRecording else { return }
                recorder.updateMeters()
                // Map roughly -50dB...0dB to 0...1.
                let decibels = recorder.averagePower(forChannel: 0)
                self.levels.append(max(0, min(1, (decibels + 50) / 50)))
                self.elapsed = recorder.currentTime
                try? await Task.sleep(for: .milliseconds(50))
            }
        }
    }

    /// Downsamples raw levels into a fixed number of bars, normalized to the loudest one.
    static func waveform(from levels: [Float], bars: Int = 40) -> [Float] {
        guard !levels.isEmpty else { return Array(repeating: 0.1, count: bars) }
        var result: [Float] = []
        for bar in 0..<bars {
            let start = bar * levels.count / bars
            let end = min(levels.count, max(start + 1, (bar + 1) * levels.count / bars))
            result.append(levels[start..<end].max() ?? 0)
        }
        let peak = max(result.max() ?? 1, 0.05)
        return result.map { max(0.08, $0 / peak) }
    }
}
