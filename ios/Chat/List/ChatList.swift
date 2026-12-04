import SwiftUI

/// The name of the coordinate space the context menu positions itself in.
let chatSpace = "chatScreen"

/// The thread: separators, grouped bubbles, the dust animation and the jump-to-latest behaviour.
///
/// Not inverted. An inverted list is the usual trick for chat, but it flips every row's transform,
/// which fights RTL and makes the delete animation harder to reason about. Instead the list starts
/// pinned to the newest row and stays there while new rows arrive.
struct ChatList: View {
  let messages: [ChatMessage]
  /// Messages whose dust animation is running. They still occupy their row until JS drops them.
  let dusting: Set<String>
  let selected: Set<String>
  let selecting: Bool
  /// Multiplies the dissolve's duration, for watching it frame by frame.
  let slowMotion: Double
  let onAction: (ChatAction) -> Void

  private let bottomAnchor = "chat.bottom"

  private var newestId: String? { messages.last?.id }

  var body: some View {
    GeometryReader { geometry in
      ScrollViewReader { proxy in
        ScrollView {
          LazyVStack(spacing: 0) {
            ForEach(Array(messages.enumerated()), id: \.element.id) { index, message in
              row(message, previous: index > 0 ? messages[index - 1] : nil,
                  next: index + 1 < messages.count ? messages[index + 1] : nil,
                  width: geometry.size.width)
                .id(message.id)
                .onAppear { if index == 0 { onAction(.loadMore) } }
            }
            // The anchor the list scrolls to; scrolling to the last row alone leaves its
            // reactions and footer under the composer.
            Color.clear.frame(height: 1).id(bottomAnchor)
          }
          .padding(.horizontal, 10)
          .padding(.vertical, 8)
        }
        .onAppear { proxy.scrollTo(bottomAnchor, anchor: .bottom) }
        // The one-parameter onChange: the two-parameter form is iOS 17+ and the floor here is 16.
        .onChange(of: newestId) { _ in
          withAnimation(.easeOut(duration: 0.22)) { proxy.scrollTo(bottomAnchor, anchor: .bottom) }
        }
      }
    }
  }

  @ViewBuilder
  private func row(_ message: ChatMessage, previous: ChatMessage?, next: ChatMessage?, width: CGFloat) -> some View {
    switch message.payload {
    case let .day(label):
      SeparatorPill(text: label, strong: true).padding(.vertical, 8)
    case let .system(text):
      SeparatorPill(text: text, strong: false).padding(.vertical, 6)
    default:
      // A spacer with a minLength, not `.frame(maxWidth:)`: that one *expands* flexible content
      // such as Text to the cap, so every bubble came out full width. A spacer leaves the bubble
      // hugging its content and still stops it crossing the cap.
      HStack(spacing: 8) {
        if selecting {
          Image(systemName: selected.contains(message.id) ? "checkmark.circle.fill" : "circle")
            .font(.title3)
            .foregroundStyle(selected.contains(message.id) ? Color.accentColor : Color.secondary)
        }
        if message.mine { Spacer(minLength: width * (1 - ChatTheme.bubbleMaxWidthFraction)) }
        DustableBubble(
          message: message,
          endsGroup: !(next?.continues(message) ?? false),
          dusting: dusting.contains(message.id),
          slowMotion: slowMotion,
          onAction: onAction)
        if !message.mine { Spacer(minLength: width * (1 - ChatTheme.bubbleMaxWidthFraction)) }
      }
      .padding(.top, message.continues(previous) ? ChatTheme.tightGap : ChatTheme.looseGap)
      .contentShape(Rectangle())
      .onTapGesture { if selecting { onAction(.toggleSelected(message.id)) } }
    }
  }
}

/// A bubble that can turn to dust in place.
///
/// The row keeps its height while the dust runs: JS still has the message, and collapsing the row
/// first would yank the rest of the thread up before the particles have left.
struct DustableBubble: View {
  let message: ChatMessage
  let endsGroup: Bool
  let dusting: Bool
  let slowMotion: Double
  let onAction: (ChatAction) -> Void

  @State private var particles: [DustParticle] = []
  @State private var dustStart: Date?
  @State private var fading = false
  @State private var size: CGSize = .zero
  @State private var frame: CGRect = .zero

  private var bubble: some View {
    ChatBubble(message: message, endsGroup: endsGroup, onAction: onAction)
  }

  var body: some View {
    content
      .background(
        GeometryReader { geometry in
          Color.clear
            .onAppear {
              size = geometry.size
              frame = geometry.frame(in: .named(chatSpace))
            }
            .onChange(of: geometry.frame(in: .named(chatSpace))) { frame = $0 }
        }
      )
      .onLongPressGesture(minimumDuration: 0.35) {
        onAction(.longPress(id: message.id, frame: frame))
      }
      .onChange(of: dusting) { started in
        guard started else { return }
        burst()
      }
  }

  /// The shader dissolve where it exists, the particle cloud where it does not.
  @ViewBuilder
  private var content: some View {
    if #available(iOS 17.0, *), let shader = Dust.shader, let dustStart {
      TimelineView(.animation) { timeline in
        let progress = min(timeline.date.timeIntervalSince(dustStart) / (Dust.duration * slowMotion), 1)
        bubble.layerEffect(
          shader(.float(progress), .float2(size), .float(UIScreen.main.scale)),
          // The shader reads neighbouring pixels as it drifts them; without room the dust is
          // clipped to the bubble and cannot spread past it.
          maxSampleOffset: CGSize(width: 70, height: 90))
      }
    } else {
      particleContent
    }
  }

  private var particleContent: some View {
    bubble
      .opacity(particles.isEmpty ? (fading ? 0 : 1) : 0)
      .scaleEffect(fading ? 0.9 : 1)
      .overlay(alignment: .topLeading) {
        if let dustStart, !particles.isEmpty {
          DustView(particles: particles, cell: Dust.cell(for: size), start: dustStart,
                   duration: Dust.duration * slowMotion)
            .frame(width: size.width, height: size.height)
        }
      }
  }

  @MainActor
  private func burst() {
    guard size.width > 1, size.height > 1 else { return fade() }
    // The shader needs no snapshot: it dissolves the live layer.
    if #available(iOS 17.0, *), Dust.shader != nil {
      dustStart = Date()
      return
    }
    // Pinned to the size the list gave it: rendered unconstrained, a bubble's spacers expand and
    // the snapshot does not match what is on screen.
    let renderer = ImageRenderer(content: bubble.frame(width: size.width, height: size.height))
    renderer.scale = UIScreen.main.scale
    guard let image = renderer.cgImage else { return fade() }
    particles = DustParticle.cloud(from: image, size: size)
    guard !particles.isEmpty else { return fade() }
    dustStart = Date()
  }

  /// If the snapshot fails there is still a message to remove, and it must not just blink out.
  private func fade() {
    withAnimation(.easeOut(duration: Dust.duration * slowMotion * 0.6)) { fading = true }
  }
}

/// A day marker or a system line: a centred capsule, never a bubble.
struct SeparatorPill: View {
  let text: String
  let strong: Bool

  var body: some View {
    Text(text)
      .font(strong ? .caption.weight(.semibold) : .caption)
      .foregroundStyle(.secondary)
      .padding(.horizontal, 10)
      .padding(.vertical, 4)
      .background(.ultraThinMaterial, in: Capsule())
      .frame(maxWidth: .infinity)
  }
}
