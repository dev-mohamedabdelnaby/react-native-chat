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
  let onAction: (ChatAction) -> Void
  /// Hands a deleted bubble's picture to the screen, which dissolves it above the list.
  let onSnapshot: (String, CGImage, CGRect) -> Void
  /// A scroll asked for from JS.
  var scrollRequest: ScrollRequest? = nil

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
        .onChange(of: scrollRequest) { request in
          guard let request else { return }
          let scroll = {
            if let id = request.messageId {
              proxy.scrollTo(id, anchor: .center)
            } else {
              proxy.scrollTo(bottomAnchor, anchor: .bottom)
            }
          }
          if request.animated { withAnimation(.easeOut(duration: 0.3), scroll) } else { scroll() }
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
          onAction: onAction,
          onSnapshot: onSnapshot)
        if !message.mine { Spacer(minLength: width * (1 - ChatTheme.bubbleMaxWidthFraction)) }
      }
      .padding(.top, message.continues(previous) ? ChatTheme.tightGap : ChatTheme.looseGap)
      .contentShape(Rectangle())
      .onTapGesture { if selecting { onAction(.toggleSelected(message.id)) } }
    }
  }
}

/// A bubble that hands its own picture over when it is deleted.
///
/// It does not animate the dissolve itself. The cloud is drawn by the screen, above the list, so
/// the row can be removed and the thread can close the gap while the dust is still in the air --
/// which is what the real one does. A bubble that kept the row alive until the particles were
/// gone made the thread sit still and then jump.
struct DustableBubble: View {
  let message: ChatMessage
  let endsGroup: Bool
  let dusting: Bool
  let onAction: (ChatAction) -> Void
  /// Hands the screen this bubble's picture and where it was, to dissolve on its behalf.
  let onSnapshot: (String, CGImage, CGRect) -> Void

  @State private var handedOver = false
  @State private var size: CGSize = .zero
  @State private var frame: CGRect = .zero

  private var bubble: some View {
    ChatBubble(message: message, endsGroup: endsGroup, onAction: onAction)
  }

  var body: some View {
    bubble
      .opacity(handedOver ? 0 : 1)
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
        guard started, !handedOver else { return }
        handOver()
      }
  }

  @MainActor
  private func handOver() {
    handedOver = true
    guard size.width > 1, size.height > 1 else { return }
    // Pinned to the size the list measured: rendered unconstrained, a bubble's spacers expand
    // and the picture does not match what was on screen.
    let renderer = ImageRenderer(content: bubble.frame(width: size.width, height: size.height))
    renderer.scale = UIScreen.main.scale
    guard let image = renderer.cgImage else { return }
    onSnapshot(message.id, image, frame)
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
