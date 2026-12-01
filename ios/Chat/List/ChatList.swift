import SwiftUI

/// The thread: separators, grouped bubbles, and the jump-to-latest button.
///
/// Not inverted. An inverted list is the usual trick for chat, but it flips every row's transform,
/// which fights RTL and makes the delete animation harder to reason about. Instead the list starts
/// pinned to the newest row and stays there while new rows arrive.
struct ChatList: View {
  let messages: [ChatMessage]
  let onAction: (ChatAction) -> Void

  @State private var atBottom = true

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

  private let bottomAnchor = "chat.bottom"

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
      HStack(spacing: 0) {
        if message.mine { Spacer(minLength: width * (1 - ChatTheme.bubbleMaxWidthFraction)) }
        ChatBubble(message: message, endsGroup: !(next?.continues(message) ?? false), onAction: onAction)
        if !message.mine { Spacer(minLength: width * (1 - ChatTheme.bubbleMaxWidthFraction)) }
      }
      .padding(.top, message.continues(previous) ? ChatTheme.tightGap : ChatTheme.looseGap)
    }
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
