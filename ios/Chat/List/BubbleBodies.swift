import SwiftUI

/// A photo or a video poster inside a bubble.
///
/// shortcut: AsyncImage has no disk cache, so a thumbnail is fetched again after a scroll out and
/// back. Swap in a caching loader when scrolling a long media thread shows it.
struct MediaThumb: View {
  let uri: String
  /// Width over height.
  let aspect: CGFloat
  let overlay: AnyView?
  /// Upload or download progress, 0...1; nil when settled.
  let progress: Double?
  let onTap: () -> Void
  let onRetry: () -> Void

  private let width: CGFloat = 216
  private var height: CGFloat { (width / aspect).rounded() }

  var body: some View {
    ZStack {
      AsyncImage(url: URL(string: uri)) { phase in
        switch phase {
        case let .success(image):
          image.resizable().scaledToFill()
        case .failure:
          // A URL that never loads must offer a way out. A bare spinner here reads as a hang.
          retry
        default:
          Color.secondary.opacity(0.25).overlay(ProgressView())
        }
      }
      .frame(width: width, height: height)
      .clipped()

      if let progress { UploadRing(progress: progress) }
    }
    .frame(width: width, height: height)
    .clipShape(RoundedRectangle(cornerRadius: 12, style: .continuous))
    .overlay(alignment: .bottomLeading) {
      if let overlay { overlay.padding(6) }
    }
    .contentShape(Rectangle())
    .onTapGesture(perform: onTap)
  }

  private var retry: some View {
    Color.secondary.opacity(0.25).overlay {
      Button(action: onRetry) {
        VStack(spacing: 6) {
          Image(systemName: "arrow.clockwise")
          Text("Retry").font(.caption)
        }
      }
      .buttonStyle(.plain)
      .foregroundStyle(.primary)
    }
    .accessibilityLabel("Media failed to load. Retry.")
  }
}

/// The cancellable progress ring Telegram draws over a sending photo.
struct UploadRing: View {
  let progress: Double

  var body: some View {
    ZStack {
      Circle().fill(.black.opacity(0.45)).frame(width: 46, height: 46)
      Circle()
        .trim(from: 0, to: max(0.02, min(progress, 1)))
        .stroke(.white, style: StrokeStyle(lineWidth: 2.5, lineCap: .round))
        .rotationEffect(.degrees(-90))
        .frame(width: 38, height: 38)
      Image(systemName: "xmark").font(.system(size: 14, weight: .semibold)).foregroundStyle(.white)
    }
    .animation(.linear(duration: 0.2), value: progress)
    .accessibilityLabel("Sending, \(Int(progress * 100)) percent. Tap to cancel.")
  }
}

/// A voice note. Phase 1 draws it; playback and seeking land in Phase 2.
struct VoiceBubbleBody: View {
  let duration: Double
  let waveform: [Double]
  let played: Bool
  let mine: Bool

  @Environment(\.colorScheme) private var scheme

  var body: some View {
    HStack(spacing: 10) {
      Image(systemName: "play.fill")
        .font(.system(size: 15))
        .frame(width: 34, height: 34)
        .background(mine ? Color.white.opacity(0.22) : Color.accentColor, in: Circle())
        .foregroundStyle(mine ? Color.white : Color.white)

      VStack(alignment: .leading, spacing: 5) {
        Waveform(bars: waveform, mine: mine)
        HStack(spacing: 5) {
          Text(duration.asDurationLabel).font(.caption2.monospacedDigit())
          if !played {
            Circle().frame(width: 5, height: 5)
          }
        }
        .foregroundStyle(ChatTheme.secondaryForeground(mine: mine, scheme: scheme))
      }
    }
    .frame(minWidth: 160)
  }
}

/// The amplitude bars. Empty input draws a flat line rather than nothing, so a voice note whose
/// waveform the app could not compute still looks like a voice note.
struct Waveform: View {
  let bars: [Double]
  let mine: Bool

  private var values: [Double] { bars.isEmpty ? Array(repeating: 0.15, count: 28) : bars }

  var body: some View {
    HStack(alignment: .center, spacing: 2) {
      ForEach(Array(values.prefix(48).enumerated()), id: \.offset) { _, value in
        Capsule()
          .frame(width: 2.5, height: max(3, min(max(value, 0), 1) * 22))
      }
    }
    .foregroundStyle(mine ? Color.white.opacity(0.85) : Color.accentColor)
    .frame(height: 22)
  }
}

struct FileBubbleBody: View {
  let name: String
  let size: Double
  let mine: Bool

  @Environment(\.colorScheme) private var scheme

  var body: some View {
    HStack(spacing: 10) {
      Image(systemName: "doc.fill")
        .font(.system(size: 16))
        .frame(width: 36, height: 36)
        .background(mine ? Color.white.opacity(0.22) : Color.accentColor, in: Circle())
        .foregroundStyle(.white)
      VStack(alignment: .leading, spacing: 2) {
        Text(name).lineLimit(1).font(.callout)
        Text(size.asByteLabel)
          .font(.caption2)
          .foregroundStyle(ChatTheme.secondaryForeground(mine: mine, scheme: scheme))
      }
    }
    .frame(minWidth: 150)
  }
}

/// An app-specific message drawn from data. Keeps the library free of any one app's domain.
struct CardBubbleBody: View {
  let title: String
  let icon: String?
  let lines: [String]
  let actions: [CardAction]
  let tone: ChatMessage.Payload.Tone
  let mine: Bool
  let onAction: (String) -> Void

  @Environment(\.colorScheme) private var scheme

  var body: some View {
    VStack(alignment: .leading, spacing: 8) {
      HStack(spacing: 8) {
        if let icon {
          Image(systemName: icon)
            .font(.system(size: 15))
            .foregroundStyle(mine ? Color.white : ChatTheme.toneColor(tone))
        }
        Text(title).font(.callout.weight(.semibold))
      }
      ForEach(Array(lines.enumerated()), id: \.offset) { _, line in
        Text(line)
          .font(.footnote)
          .foregroundStyle(ChatTheme.secondaryForeground(mine: mine, scheme: scheme))
      }
      if !actions.isEmpty {
        Divider().overlay(separatorColor)
        ForEach(actions, id: \.id) { action in
          Button(action.label) { onAction(action.id) }
            .font(.callout.weight(action.style == .primary ? .semibold : .regular))
            .foregroundStyle(color(for: action.style))
            .frame(maxWidth: .infinity, alignment: .center)
            .padding(.vertical, 2)
        }
      }
    }
    .frame(minWidth: 190, alignment: .leading)
  }

  /// On the sender's own bubble the accent colour is the background, so an accent-coloured button
  /// is invisible. Actions there are white, with a tinted red that still reads as destructive.
  private func color(for style: CardAction.Style?) -> Color {
    guard mine else { return style == .danger ? .red : .accentColor }
    return style == .danger ? Color(red: 1, green: 0.76, blue: 0.72) : .white
  }

  private var separatorColor: Color {
    mine ? Color.white.opacity(0.35) : Color.secondary.opacity(0.35)
  }
}

extension Double {
  /// A short byte size: `820 KB`, `4.2 MB`.
  var asByteLabel: String {
    let formatter = ByteCountFormatter()
    formatter.countStyle = .file
    formatter.allowedUnits = [.useKB, .useMB, .useGB]
    return formatter.string(fromByteCount: Int64(max(self, 0)))
  }
}
