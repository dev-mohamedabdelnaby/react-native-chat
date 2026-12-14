import SwiftUI
import UIKit

/// The message that was long-pressed, along with its frame in global coordinates.
@available(iOS 18, *)
struct FocusedMessage {
    let message: Message
    let frame: CGRect
    let replyTo: Message?
    let isPinned: Bool
}

/// Telegram-style context menu: blurred background, reaction bar above the bubble
/// and an action menu below it.
@available(iOS 18, *)
struct MessageContextMenu: View {
    let focused: FocusedMessage
    /// Global origin and size of the container the menu is laid out in.
    let containerOrigin: CGPoint
    let containerSize: CGSize
    /// The app's layout direction. The menu itself is positioned left-to-right (window
    /// coordinates), so this is re-applied to the text and rows inside it.
    var contentDirection: LayoutDirection = .leftToRight
    /// "Delete for me and <name>" in personal chats, "Delete for everyone" in groups.
    var deleteForEveryoneTitle: LocalizedStringKey = "Delete for everyone"
    var onReact: (String) -> Void
    var onReply: () -> Void
    var onTogglePin: () -> Void
    var onRetry: () -> Void
    /// Called once the menu has fully closed and the bubble is back in its original place.
    /// The flag is `true` for "delete for everyone".
    var onDelete: (Bool) -> Void
    var onDismiss: () -> Void

    @State private var isPresented = false
    @State private var isDismissing = false
    @State private var isConfirmingDelete = false

    private let reactions = ["❤️", "👍", "👎", "🔥", "🥰", "👏", "😁"]
    private let reactionBarSize = CGSize(width: 310, height: 50)
    private let menuWidth: CGFloat = 250
    private let estimatedMenuHeight: CGFloat = 330
    private let spacing: CGFloat = 10

    private var isOutgoing: Bool { focused.message.isOutgoing }

    /// Bubble frame in the container's local coordinates.
    private var bubbleFrame: CGRect {
        focused.frame.offsetBy(dx: -containerOrigin.x, dy: -containerOrigin.y)
    }

    /// Where the bubble moves to so the reaction bar and menu both fit on screen.
    private var presentedBubbleY: CGFloat {
        let bubble = bubbleFrame
        let minY = reactionBarSize.height + spacing * 2
        let maxY = containerSize.height - estimatedMenuHeight - spacing - bubble.height
        return min(max(bubble.minY, minY), max(minY, maxY))
    }

    var body: some View {
        let bubble = bubbleFrame
        let bubbleY = isPresented ? presentedBubbleY : bubble.minY

        ZStack(alignment: .topLeading) {
            Rectangle()
                .fill(.ultraThinMaterial)
                .overlay(Color.black.opacity(0.35))
                .ignoresSafeArea()
                .opacity(isPresented ? 1 : 0)
                .onTapGesture { dismiss() }

            reactionBar
                .environment(\.layoutDirection, contentDirection)
                .scaleEffect(isPresented ? 1 : 0.4, anchor: alignsRight ? .bottomTrailing : .bottomLeading)
                .opacity(isPresented ? 1 : 0)
                .offset(
                    x: alignedX(width: reactionBarSize.width),
                    y: bubbleY - spacing - reactionBarSize.height
                )

            MessageBubble(message: focused.message, replyTo: focused.replyTo, isPinned: focused.isPinned)
                .environment(\.layoutDirection, contentDirection)
                .frame(width: bubble.width, height: bubble.height)
                .offset(x: bubble.minX, y: bubbleY)

            menu
                .environment(\.layoutDirection, contentDirection)
                .frame(width: menuWidth)
                .scaleEffect(isPresented ? 1 : 0.4, anchor: alignsRight ? .topTrailing : .topLeading)
                .opacity(isPresented ? 1 : 0)
                .offset(x: alignedX(width: menuWidth), y: bubbleY + bubble.height + spacing)
        }
        .frame(width: containerSize.width, height: containerSize.height, alignment: .topLeading)
        .onAppear {
            withAnimation(.spring(duration: 0.4, bounce: 0.25)) {
                isPresented = true
            }
        }
    }

    // MARK: - Subviews

    private var reactionBar: some View {
        HStack(spacing: 4) {
            ForEach(reactions, id: \.self) { emoji in
                Button {
                    onReact(emoji)
                    dismiss()
                } label: {
                    Text(emoji)
                        .font(.system(size: 28))
                        .frame(width: 38, height: 40)
                        // Highlight the reaction I already picked; tapping it again removes it.
                        .background {
                            if focused.message.myReaction == emoji {
                                Circle().fill(.white.opacity(0.2))
                            }
                        }
                }
                .buttonStyle(.plain)
            }
        }
        .frame(width: reactionBarSize.width, height: reactionBarSize.height)
        .chatGlass(in: .capsule)
    }

    private var menu: some View {
        VStack(spacing: 0) {
            if isConfirmingDelete {
                MenuRow(title: deleteForEveryoneTitle, isDestructive: true) {
                    dismiss { onDelete(true) }
                }
                Divider()
                MenuRow(title: "Delete for me", isDestructive: true) {
                    dismiss { onDelete(false) }
                }
            } else {
                HStack(spacing: 6) {
                    Image(systemName: "checkmark")
                    Text("\(focused.message.date, format: .dateTime.day().month().hour().minute())")
                }
                .font(.footnote)
                .foregroundStyle(.secondary)
                .frame(maxWidth: .infinity, alignment: .leading)
                .padding(.horizontal, 16)
                .padding(.vertical, 10)

                Divider()
                if focused.message.status == .failed {
                    MenuRow(title: "Retry", systemImage: "arrow.clockwise") {
                        onRetry()
                        dismiss()
                    }
                }
                MenuRow(title: "Reply", systemImage: "arrowshape.turn.up.backward") {
                    onReply()
                    dismiss()
                }
                if focused.message.voice == nil && focused.message.file == nil {
                    MenuRow(title: "Copy", systemImage: "doc.on.doc") {
                        if let image = focused.message.image {
                            UIPasteboard.general.image = image
                        } else {
                            UIPasteboard.general.string = focused.message.text
                        }
                        dismiss()
                    }
                }
                MenuRow(
                    title: focused.isPinned ? "Unpin" : "Pin",
                    systemImage: focused.isPinned ? "pin.slash" : "pin"
                ) {
                    onTogglePin()
                    dismiss()
                }
                MenuRow(title: "Forward", systemImage: "arrowshape.turn.up.forward") { dismiss() }
                MenuRow(title: "Delete", systemImage: "trash", isDestructive: true) {
                    withAnimation(.snappy(duration: 0.25)) {
                        isConfirmingDelete = true
                    }
                }
                Divider()
                MenuRow(title: "Select", systemImage: "checkmark.circle") { dismiss() }
            }
        }
        .padding(.vertical, 6)
        .chatGlass(in: .rect(cornerRadius: 22))
    }

    // MARK: - Actions

    private func dismiss() {
        dismiss(then: onDismiss)
    }

    /// Fades out the blur, reactions and menu while the bubble returns to its place, then runs `completion`.
    private func dismiss(then completion: @escaping () -> Void) {
        guard !isDismissing else { return }
        isDismissing = true
        // A curve (not a spring) so the completion fires exactly when the menu is gone.
        withAnimation(.easeOut(duration: 0.2)) {
            isPresented = false
        } completion: {
            completion()
        }
    }

    /// Whether the bubble sits on the right of the screen: outgoing in LTR, incoming in RTL.
    private var alignsRight: Bool {
        isOutgoing != (contentDirection == .rightToLeft)
    }

    /// Aligns a view with the bubble's outer edge, clamped to the screen.
    private func alignedX(width: CGFloat) -> CGFloat {
        let bubble = bubbleFrame
        let x = alignsRight ? bubble.maxX - width : bubble.minX
        return min(max(x, 8), containerSize.width - width - 8)
    }
}

@available(iOS 18, *)
private struct MenuRow: View {
    let title: LocalizedStringKey
    var systemImage: String?
    var isDestructive = false
    let action: () -> Void

    var body: some View {
        Button(action: action) {
            HStack(spacing: 12) {
                if let systemImage {
                    Image(systemName: systemImage)
                        .frame(width: 22)
                }
                Text(title)
                    .multilineTextAlignment(.leading)
                Spacer(minLength: 0)
            }
            .padding(.horizontal, 16)
            .frame(minHeight: 44)
            .contentShape(.rect)
        }
        .buttonStyle(.plain)
        .foregroundStyle(isDestructive ? Color.red : Color.primary)
    }
}
