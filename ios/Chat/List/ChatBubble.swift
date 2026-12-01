import SwiftUI

/// One message. Draws its own background, reply quote, body, footer and reactions; the list only
/// places it and decides the gap above it.
struct ChatBubble: View {
  let message: ChatMessage
  /// The last of its group: the only one that shows the time and the tail.
  let endsGroup: Bool
  let onAction: (ChatAction) -> Void

  @Environment(\.colorScheme) private var scheme

  private var mine: Bool { message.mine }

  var body: some View {
    VStack(alignment: mine ? .trailing : .leading, spacing: 4) {
      bubble
      if !message.reactions.isEmpty { reactions }
    }
  }

  private var bubble: some View {
    // Aligned to the owner's side so the footer sits under the body's trailing edge without a
    // `maxWidth: .infinity`, which would stretch every bubble to the width cap.
    VStack(alignment: mine ? .trailing : .leading, spacing: 6) {
      if let reply = message.replyTo { quote(reply) }
      body(for: message.payload)
      if endsGroup { footer }
    }
    .padding(.horizontal, 12)
    .padding(.vertical, 8)
    .background(ChatTheme.bubbleBackground(mine: mine, scheme: scheme))
    .foregroundStyle(ChatTheme.bubbleForeground(mine: mine, scheme: scheme))
    .clipShape(RoundedRectangle(cornerRadius: ChatTheme.bubbleRadius, style: .continuous))
  }

  // MARK: bodies

  @ViewBuilder
  private func body(for payload: ChatMessage.Payload) -> some View {
    switch payload {
    case let .text(text):
      Text(text).multilineTextAlignment(.leading)

    case let .image(uri, width, height, caption):
      media(uri: uri, aspect: aspect(width, height), overlay: nil, caption: caption)

    case let .video(uri, poster, duration, caption):
      media(uri: poster ?? uri, aspect: 1, overlay: playBadge(duration), caption: caption)

    case let .album(items, caption):
      // Phase 1 draws the first item with a count; the mosaic comes with albums in Phase 4.
      media(uri: items[0].uri, aspect: aspect(items[0].width, items[0].height),
            overlay: albumBadge(items.count), caption: caption)

    case let .voice(_, duration, waveform, played):
      VoiceBubbleBody(duration: duration, waveform: waveform, played: played, mine: mine)

    case let .file(_, name, size, _):
      FileBubbleBody(name: name, size: size, mine: mine)

    case let .card(title, icon, lines, actions, tone):
      CardBubbleBody(
        title: title, icon: icon, lines: lines, actions: actions, tone: tone, mine: mine,
        onAction: { onAction(.card(messageId: message.id, actionId: $0)) })

    case let .deleted(text):
      Text(text.isEmpty ? "This message was deleted" : text)
        .italic()
        .foregroundStyle(ChatTheme.secondaryForeground(mine: mine, scheme: scheme))

    case .day, .system:
      // Separators never reach a bubble; the list draws them itself.
      EmptyView()
    }
  }

  // MARK: pieces

  private func quote(_ reply: ReplyRef) -> some View {
    HStack(spacing: 8) {
      Rectangle()
        .frame(width: 3)
        .clipShape(Capsule())
      VStack(alignment: .leading, spacing: 1) {
        if let label = reply.senderLabel {
          Text(label).font(.caption).bold()
        }
        Text(reply.preview).font(.caption).lineLimit(1)
      }
      Spacer(minLength: 0)
    }
    .fixedSize(horizontal: false, vertical: true)
    .opacity(0.85)
    .contentShape(Rectangle())
    .onTapGesture { onAction(.jumpTo(reply.id)) }
  }

  private var footer: some View {
    HStack(spacing: 3) {
      if message.edited {
        Text("edited").font(.caption2)
      }
      Text(message.at.chatClock).font(.caption2)
      if mine, let receipt = message.receipt { ReceiptTicks(receipt: receipt) }
    }
    .foregroundStyle(ChatTheme.secondaryForeground(mine: mine, scheme: scheme))
  }

  private var reactions: some View {
    HStack(spacing: 4) {
      ForEach(message.reactions, id: \.emoji) { reaction in
        HStack(spacing: 2) {
          Text(reaction.emoji).font(.caption)
          if reaction.count > 1 { Text("\(reaction.count)").font(.caption2) }
        }
        .padding(.horizontal, 7)
        .padding(.vertical, 3)
        .background(reaction.mine ? Color.accentColor.opacity(0.25) : Color.secondary.opacity(0.15))
        .clipShape(Capsule())
        .onTapGesture { onAction(.react(messageId: message.id, emoji: reaction.emoji)) }
      }
    }
  }

  /// Width over height, clamped so a very tall or very wide photo still fits a bubble.
  private func aspect(_ width: Double?, _ height: Double?) -> CGFloat {
    guard let width, let height, width > 0, height > 0 else { return 1 }
    return min(max(CGFloat(width / height), 0.6), 1.9)
  }

  private func media(uri: String, aspect: CGFloat, overlay: AnyView?, caption: String?) -> some View {
    VStack(alignment: .leading, spacing: 6) {
      MediaThumb(uri: uri, aspect: aspect, overlay: overlay, progress: message.progress) {
        onAction(.openMedia(message.id))
      } onRetry: {
        onAction(.retry(message.id))
      }
      if let caption, !caption.isEmpty { Text(caption).multilineTextAlignment(.leading) }
    }
  }

  private func playBadge(_ duration: Double) -> AnyView {
    AnyView(
      HStack(spacing: 4) {
        Image(systemName: "play.fill").font(.caption2)
        Text(duration.asDurationLabel).font(.caption2.monospacedDigit())
      }
      .padding(.horizontal, 7)
      .padding(.vertical, 3)
      .background(.black.opacity(0.55), in: Capsule())
      .foregroundStyle(.white)
    )
  }

  private func albumBadge(_ count: Int) -> AnyView {
    AnyView(
      Text("\(count)")
        .font(.caption2.bold())
        .padding(.horizontal, 7)
        .padding(.vertical, 3)
        .background(.black.opacity(0.55), in: Capsule())
        .foregroundStyle(.white)
    )
  }
}

/// What a bubble asks the screen to do. The screen forwards it to JS; the library never acts.
enum ChatAction: Equatable {
  case loadMore
  case back
  /// A bubble was long-pressed, with its frame in the screen's coordinate space.
  case longPress(id: String, frame: CGRect)
  case toggleSelected(String)
  case openMedia(String)
  case retry(String)
  case jumpTo(String)
  case card(messageId: String, actionId: String)
  case react(messageId: String, emoji: String)
}

struct ReceiptTicks: View {
  let receipt: Receipt

  var body: some View {
    switch receipt {
    case .sending: Image(systemName: "clock").font(.caption2)
    case .sent: Image(systemName: "checkmark").font(.caption2)
    case .delivered, .read: doubleTick
    case .failed: Image(systemName: "exclamationmark.circle").font(.caption2).foregroundStyle(.red)
    }
  }

  private var doubleTick: some View {
    Image(systemName: "checkmark")
      .font(.caption2)
      .overlay(alignment: .leading) {
        Image(systemName: "checkmark").font(.caption2).offset(x: 4)
      }
      .opacity(receipt == .read ? 1 : 0.6)
  }
}

extension Double {
  /// `m:ss`, as a media duration in seconds.
  var asDurationLabel: String {
    let total = Int(rounded())
    return String(format: "%d:%02d", total / 60, total % 60)
  }
}
