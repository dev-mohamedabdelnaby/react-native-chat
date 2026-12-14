import SwiftUI
import UIKit

/// Telegram-style composer: attach button, growing text field with an inline send
/// button, and a hold-to-record mic (slide left to cancel, slide up to lock).
@available(iOS 18, *)
struct InputBar: View {
    @Binding var draft: String
    var isFocused: FocusState<Bool>.Binding
    let replyingTo: Message?
    var onCancelReply: () -> Void
    var onAttach: () -> Void
    /// Photos and files waiting to be sent, shown as thumbnails inside the field.
    var attachments: [PendingAttachment] = []
    var onRemoveAttachment: (PendingAttachment.ID) -> Void = { _ in }
    /// Sends the typed text and any attachments, as one message.
    var onSendText: () -> Void
    var onSendVoice: (RecordedVoice) -> Void

    @State private var recorder = VoiceRecorder()
    @Environment(VoicePlayer.self) private var player: VoicePlayer?
    /// Finger translation while recording (global coordinates).
    @State private var drag: CGSize = .zero
    @State private var isLocked = false
    @State private var pressStart = Date.distantPast
    @State private var hint: String?
    @GestureState private var isMicPressed = false
    @Environment(\.layoutDirection) private var layoutDirection
    @Environment(\.scenePhase) private var scenePhase

    private static let fieldHeight: CGFloat = 44
    private let cancelDistance: CGFloat = 110
    private let lockDistance: CGFloat = 80

    /// Text or attachments to send: shows the send button instead of the mic.
    private var hasContent: Bool {
        !attachments.isEmpty || !draft.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty
    }

    var body: some View {
        VStack(spacing: 6) {
            if let hint {
                Text(hint)
                    .font(.footnote)
                    .padding(.horizontal, 14)
                    .padding(.vertical, 8)
                    .chatGlass(in: .capsule)
                    .transition(.move(edge: .bottom).combined(with: .opacity))
            }

            if let replyingTo {
                ReplyPreviewBar(message: replyingTo, onCancel: onCancelReply)
                    .transition(.move(edge: .bottom).combined(with: .opacity))
            }

            HStack(alignment: .bottom, spacing: 8) {
                if recorder.isRecording {
                    Group {
                        if isLocked { lockedRecordingBar } else { recordingBar }
                    }
                    .transition(.move(edge: .trailing).combined(with: .opacity))
                } else {
                    attachButton
                        .transition(.move(edge: .leading).combined(with: .opacity))
                    textField
                }

                if isLocked && recorder.isRecording {
                    // Keep "listening" around the send button while locked.
                    SendButton(size: 44, action: finishRecording)
                        .background {
                            VoiceBlobView(level: CGFloat(recorder.levels.last ?? 0), showsCore: false)
                                .frame(width: 120, height: 120)
                                .allowsHitTesting(false)
                        }
                        .transition(.scale(scale: 0.3).combined(with: .opacity))
                } else if !hasContent || recorder.isRecording {
                    micButton
                        .transition(.scale(scale: 0.3).combined(with: .opacity))
                }
            }
        }
        .padding(.horizontal, 10)
        .padding(.vertical, 6)
        .overlay(alignment: .bottomTrailing) {
            if recorder.isRecording && !isLocked {
                lockIndicator
                    .padding(.trailing, 10)
                    .offset(y: -110)
                    .transition(.move(edge: .bottom).combined(with: .opacity))
            }
        }
        .animation(.snappy(duration: 0.25), value: recorder.isRecording)
        .animation(.snappy(duration: 0.25), value: isLocked)
        .animation(.snappy(duration: 0.25), value: replyingTo?.id)
        .animation(.spring(duration: 0.35, bounce: 0.35), value: hasContent)
        .animation(.snappy, value: hint)
        .onChange(of: isMicPressed) { _, isPressed in
            if isPressed { beginPress() } else { endPress() }
        }
        // Leaving the chat (or the app) mid-recording discards it rather than recording on.
        .onDisappear {
            if recorder.isRecording {
                recorder.cancel()
                isLocked = false
                drag = .zero
            }
        }
        .onChange(of: scenePhase) { _, phase in
            if phase != .active, recorder.isRecording {
                recorder.cancel()
                isLocked = false
                drag = .zero
            }
        }
    }

    // MARK: - Composer

    private var attachButton: some View {
        Button(action: onAttach) {
            Image(systemName: "paperclip")
                .font(.system(size: 18, weight: .medium))
                .foregroundStyle(.primary)
                .frame(width: 44, height: 44)
                .chatGlass(interactive: true, in: .circle)
        }
        .buttonStyle(.plain)
        .accessibilityLabel("Attach")
    }

    private var textField: some View {
        let isActive = isFocused.wrappedValue
        return VStack(alignment: .leading, spacing: 0) {
            if !attachments.isEmpty {
                attachmentStrip
                    .padding(.top, 10)
                    .padding(.trailing, 10)
                    .transition(.move(edge: .bottom).combined(with: .opacity))
            }

            HStack(alignment: .bottom, spacing: 6) {
                // With attachments, whatever is typed becomes their caption.
                TextField(attachments.isEmpty ? "Message" : "Add a caption…", text: $draft, axis: .vertical)
                    .lineLimit(1...5)
                    .focused(isFocused)
                    .padding(.vertical, 11)

                if hasContent {
                    // (fieldHeight - buttonSize) / 2 keeps it centered on a single line,
                    // and pinned to the bottom line when the text grows.
                    SendButton(size: 32, action: onSendText)
                        .padding(.bottom, (Self.fieldHeight - 32) / 2)
                        .transition(.scale(scale: 0.2).combined(with: .opacity))
                }
            }
        }
        .animation(.snappy(duration: 0.25), value: attachments.map(\.id))
        .frame(minHeight: Self.fieldHeight)
        .padding(.leading, 14)
        .padding(.trailing, hasContent ? (Self.fieldHeight - 32) / 2 : 14)
        .chatGlass(in: .rect(cornerRadius: 20))
        .scaleEffect(isActive ? 1 : 0.985)
        .animation(.spring(duration: 0.3, bounce: 0.3), value: isActive)
    }

    /// Thumbnails of what's about to be sent, each with a remove button.
    private var attachmentStrip: some View {
        ScrollView(.horizontal) {
            HStack(spacing: 8) {
                ForEach(attachments) { attachment in
                    attachmentThumbnail(attachment)
                        .overlay(alignment: .topTrailing) {
                            Button {
                                onRemoveAttachment(attachment.id)
                            } label: {
                                Image(systemName: "xmark")
                                    .font(.system(size: 9, weight: .bold))
                                    .foregroundStyle(.white)
                                    .frame(width: 20, height: 20)
                                    .background(.black.opacity(0.7), in: .circle)
                                    .overlay { Circle().strokeBorder(.white.opacity(0.8), lineWidth: 1) }
                            }
                            .buttonStyle(.plain)
                            .offset(x: 5, y: -5)
                            .accessibilityLabel("Remove attachment")
                        }
                        .transition(.scale.combined(with: .opacity))
                }
            }
            .padding(.top, 6)
            .padding(.trailing, 6)
        }
        .scrollIndicators(.hidden)
    }

    @ViewBuilder private func attachmentThumbnail(_ attachment: PendingAttachment) -> some View {
        switch attachment.content {
        case .photo(let image):
            Image(uiImage: image)
                .resizable()
                .scaledToFill()
                .frame(width: 60, height: 60)
                .clipShape(.rect(cornerRadius: 12))
                .accessibilityLabel("Photo")
        case .video(let video):
            VideoThumbnail(video: video, compact: true)
                .frame(width: 60, height: 60)
                .clipShape(.rect(cornerRadius: 12))
                .accessibilityElement(children: .ignore)
                .accessibilityLabel("Video, \(video.duration.voiceTimestamp)")
        case .voice(let note):
            // A small player, so the recording can be checked before sending.
            let isPlaying = player?.currentID == note.id && player?.isPlaying == true
            HStack(spacing: 8) {
                Button {
                    player?.toggle(note)
                } label: {
                    Image(systemName: isPlaying ? "pause.fill" : "play.fill")
                        .font(.system(size: 13, weight: .bold))
                        .foregroundStyle(.white)
                        .frame(width: 32, height: 32)
                        .background(Color.accentColor, in: .circle)
                        .contentTransition(.symbolEffect(.replace))
                }
                .buttonStyle(.plain)
                .accessibilityLabel(isPlaying ? "Pause" : "Play")

                WaveformView(
                    samples: note.waveform,
                    progress: player?.progress(for: note.id) ?? 0,
                    color: .primary
                )
                .frame(width: 60, height: 18)

                Text(note.duration.voiceTimestamp)
                    .font(.caption2.monospacedDigit())
                    .foregroundStyle(.secondary)
            }
            .padding(.horizontal, 10)
            .frame(height: 60)
            .background(.primary.opacity(0.1), in: .rect(cornerRadius: 12))
            .accessibilityElement(children: .contain)
            .accessibilityLabel("Voice message, \(note.duration.voiceTimestamp)")
        case .file(let file):
            VStack(spacing: 4) {
                Image(systemName: "doc.fill")
                    .font(.title3)
                Text(file.name)
                    .font(.system(size: 9, weight: .medium))
                    .lineLimit(2)
                    .multilineTextAlignment(.center)
            }
            .padding(4)
            .frame(width: 60, height: 60)
            .background(.primary.opacity(0.1), in: .rect(cornerRadius: 12))
            .accessibilityElement(children: .combine)
        }
    }

    // MARK: - Recording

    private var micButton: some View {
        let isRecording = recorder.isRecording
        let level = CGFloat(recorder.levels.last ?? 0)

        return Image(systemName: "mic.fill")
            .font(.system(size: isRecording ? 24 : 18, weight: .semibold))
            .foregroundStyle(isRecording ? Color.white : Color.primary)
            .frame(width: 44, height: 44)
            .background {
                // Only the background changes when recording starts, so the mic view
                // keeps its identity (and the gesture keeps tracking the finger).
                ZStack {
                    Circle()
                        .fill(.clear)
                        .frame(width: 44, height: 44)
                        .chatGlass(in: .circle)
                        .opacity(isRecording ? 0 : 1)
                    if isRecording {
                        VoiceBlobView(level: level)
                            .frame(width: 150, height: 150)
                            .allowsHitTesting(false)
                            .transition(.scale(scale: 0.3).combined(with: .opacity))
                    }
                }
            }
            .offset(
                x: isRecording ? min(0, drag.width) : 0,
                y: isRecording ? min(0, drag.height) : 0
            )
            .animation(.spring(duration: 0.35, bounce: 0.4), value: isRecording)
            .contentShape(.circle)
            .gesture(
                DragGesture(minimumDistance: 0, coordinateSpace: .global)
                    .updating($isMicPressed) { _, state, _ in state = true }
                    .onChanged { value in handleMicDrag(layoutTranslation(value.translation)) }
            )
            .accessibilityLabel("Hold to record a voice message")
    }

    private var recordingBar: some View {
        let cancelProgress = min(1, max(0, -drag.width / cancelDistance))
        return HStack(spacing: 10) {
            recordingTimer
            // Live waveform in the middle of the bar, bars growing from the center.
            WaveformView(samples: liveSamples(count: 18), progress: 1, color: Color(red: 0.78, green: 0.65, blue: 1))
                .frame(height: 26)
                .frame(minWidth: 60)
                .opacity(1 - cancelProgress)
            HStack(spacing: 4) {
                Image(systemName: "chevron.backward")
                Text("Slide to cancel")
            }
            .font(.footnote)
            .lineLimit(1)
            .fixedSize()
            .foregroundStyle(.secondary)
            .offset(x: min(0, drag.width) * 0.5)
            .opacity(1 - cancelProgress)
            Spacer(minLength: 24)
        }
        .padding(.horizontal, 14)
        .frame(height: Self.fieldHeight)
        .chatGlass(in: .capsule)
    }

    private var lockedRecordingBar: some View {
        HStack(spacing: 10) {
            Button(action: cancelRecording) {
                Image(systemName: "trash")
                    .font(.system(size: 17, weight: .medium))
                    .foregroundStyle(.red)
                    .frame(width: 30, height: 30)
            }
            .buttonStyle(.plain)
            .accessibilityLabel("Discard recording")

            recordingTimer
            WaveformView(samples: liveSamples(count: 32), progress: 1, color: Color(red: 0.78, green: 0.65, blue: 1))
                .frame(height: 26)
        }
        .padding(.horizontal, 12)
        .frame(height: Self.fieldHeight)
        .chatGlass(in: .capsule)
    }

    private var recordingTimer: some View {
        let elapsed = recorder.elapsed
        let seconds = Int(elapsed)
        let tenths = Int(elapsed * 10) % 10

        return HStack(spacing: 8) {
            // Red dot with a soft pulsing halo.
            Circle()
                .fill(.red)
                .frame(width: 8, height: 8)
                .background {
                    Circle()
                        .fill(.red.opacity(0.35))
                        .phaseAnimator([0.8, 2.2]) { content, scale in
                            content
                                .scaleEffect(scale)
                                .opacity(scale > 1.5 ? 0 : 1)
                        } animation: { _ in
                            .easeOut(duration: 0.9)
                        }
                }

            // "0:07" in large digits with the tenths small and dimmed, so the
            // value reads at a glance without the fast-changing digit flickering.
            HStack(alignment: .firstTextBaseline, spacing: 0) {
                Text(String(format: "%d:%02d", seconds / 60, seconds % 60))
                    .font(.system(.body, design: .rounded, weight: .semibold).monospacedDigit())
                    .contentTransition(.numericText(value: Double(seconds)))
                    .animation(.snappy(duration: 0.25), value: seconds)
                Text(",\(tenths)")
                    .font(.system(.footnote, design: .rounded, weight: .medium).monospacedDigit())
                    .foregroundStyle(.secondary)
            }
            .fixedSize()
            .accessibilityElement(children: .ignore)
            .accessibilityLabel(Duration.seconds(seconds).formatted(.units(allowed: [.minutes, .seconds], width: .wide)))
        }
    }

    private var lockIndicator: some View {
        let progress = min(1, max(0, -drag.height / lockDistance))
        return VStack(spacing: 4) {
            Image(systemName: progress > 0.95 ? "lock.fill" : "lock.open.fill")
            Image(systemName: "chevron.up")
                .font(.caption2.bold())
                .opacity(1 - progress)
        }
        .font(.callout)
        .foregroundStyle(.secondary)
        .frame(width: 40, height: 64)
        .chatGlass(in: .capsule)
        .offset(y: -progress * 16)
    }

    /// The most recent levels, left-padded so bars scroll in from the right.
    /// Levels are stretched so normal speech fills the height instead of hovering at the bottom.
    private func liveSamples(count: Int) -> [Float] {
        let tail = recorder.levels.suffix(count).map { level in
            max(0.12, min(1, (level - 0.2) / 0.55))
        }
        return Array(repeating: 0.12, count: count - tail.count) + tail
    }

    // MARK: - Recording actions

    private func beginPress() {
        guard !recorder.isRecording else { return }
        drag = .zero
        isLocked = false
        pressStart = .now
        // Pause any voice message first so it isn't picked up by the microphone.
        player?.pause()
        Task { await startRecording() }
    }

    /// Starting is async (the audio session activates off the main thread), so the
    /// finger may already be up by the time the recorder is running.
    private func startRecording() async {
        let result = await recorder.start()
        if result == .started && !isMicPressed && !isLocked {
            recorder.cancel()
            showHint(localized("Hold to record, release to send"))
            return
        }
        switch result {
        case .started:
            UIImpactFeedbackGenerator(style: .medium).impactOccurred()
        case .needsPermission:
            showHint(localized("Allow microphone access, then hold to record"))
        case .denied:
            showHint(localized("Microphone access is off. Turn it on in Settings."))
        case .failed:
            showHint(localized("Couldn't start recording"))
        }
    }

    private func endPress() {
        // Locked recordings continue hands-free.
        guard recorder.isRecording, !isLocked else {
            drag = .zero
            return
        }
        drag = .zero
        if Date.now.timeIntervalSince(pressStart) < 0.35 {
            recorder.cancel()
            showHint(localized("Hold to record, release to send"))
        } else {
            finishRecording()
        }
    }

    /// The drag is tracked in global (physical) coordinates so it survives the mic
    /// moving under the finger. Flip it in RTL so negative x always means "toward the
    /// leading edge", which is the slide-to-cancel direction and matches mirrored offsets.
    private func layoutTranslation(_ translation: CGSize) -> CGSize {
        layoutDirection == .rightToLeft
            ? CGSize(width: -translation.width, height: translation.height)
            : translation
    }

    private func handleMicDrag(_ translation: CGSize) {
        guard recorder.isRecording, !isLocked else { return }
        drag = translation
        if translation.width < -cancelDistance {
            cancelRecording()
        } else if translation.height < -lockDistance {
            isLocked = true
            drag = .zero
            UIImpactFeedbackGenerator(style: .rigid).impactOccurred()
        }
    }

    private func cancelRecording() {
        recorder.cancel()
        isLocked = false
        drag = .zero
        UINotificationFeedbackGenerator().notificationOccurred(.warning)
    }

    private func finishRecording() {
        let note = recorder.stop()
        isLocked = false
        drag = .zero
        if let note {
            UIImpactFeedbackGenerator(style: .light).impactOccurred()
            onSendVoice(note)
        } else {
            showHint(localized("Hold to record, release to send"))
        }
    }

    private func showHint(_ text: String) {
        hint = text
        Task {
            try? await Task.sleep(for: .seconds(2))
            if hint == text { hint = nil }
        }
    }
}

/// Round gradient send button.
@available(iOS 18, *)
struct SendButton: View {
    var size: CGFloat = 40
    var action: () -> Void

    var body: some View {
        Button(action: action) {
            Image(systemName: "arrow.up")
                .font(.system(size: size * 0.45, weight: .bold))
                .foregroundStyle(.white)
                .frame(width: size, height: size)
                .background {
                    Circle().fill(
                        LinearGradient(
                            colors: [Color(red: 0.68, green: 0.45, blue: 1), Color(red: 0.47, green: 0.22, blue: 0.96)],
                            startPoint: .topLeading,
                            endPoint: .bottomTrailing
                        )
                    )
                }
                .overlay { Circle().strokeBorder(.white.opacity(0.25), lineWidth: 0.5) }
        }
        .buttonStyle(PressableButtonStyle())
        .accessibilityLabel("Send")
    }
}

/// Springy press-down scale.
@available(iOS 18, *)
struct PressableButtonStyle: ButtonStyle {
    func makeBody(configuration: Configuration) -> some View {
        configuration.label
            .scaleEffect(configuration.isPressed ? 0.86 : 1)
            .animation(.spring(duration: 0.25, bounce: 0.5), value: configuration.isPressed)
    }
}

/// "Reply to …" strip shown above the composer.
@available(iOS 18, *)
struct ReplyPreviewBar: View {
    let message: Message
    var onCancel: () -> Void

    var body: some View {
        HStack(spacing: 10) {
            // Neutral colors, like the rest of the composer (no accent color).
            Image(systemName: "arrowshape.turn.up.backward.fill")
                .foregroundStyle(.secondary)

            if let image = message.image {
                Image(uiImage: image)
                    .resizable()
                    .scaledToFill()
                    .frame(width: 34, height: 34)
                    .clipShape(.rect(cornerRadius: 6))
            }

            VStack(alignment: .leading, spacing: 1) {
                Text("Reply to \(message.senderName)")
                    .font(.caption.weight(.semibold))
                    .foregroundStyle(.primary)
                Text(message.previewText)
                    .font(.footnote)
                    .foregroundStyle(.secondary)
                    .lineLimit(1)
            }
            .padding(.leading, 9)
            .overlay(alignment: .leading) {
                Capsule().fill(.secondary).frame(width: 3)
            }

            Spacer(minLength: 0)

            Button(action: onCancel) {
                Image(systemName: "xmark")
                    .font(.footnote.bold())
                    .foregroundStyle(.secondary)
                    .frame(width: 30, height: 30)
                    .contentShape(.rect)
            }
            .buttonStyle(.plain)
            .accessibilityLabel("Cancel reply")
        }
        .padding(.horizontal, 12)
        .padding(.vertical, 8)
        .chatGlass(in: .rect(cornerRadius: 18))
    }
}

