import SwiftUI

/// What the long-press menu offers for one message. The screen decides which apply; the library
/// never acts on any of them beyond asking JS.
enum MenuItem: String, CaseIterable, Identifiable {
  case reply, copy, save, edit, pin, forward, delete, select

  var id: String { rawValue }

  var title: String {
    switch self {
    case .reply: "Reply"
    case .copy: "Copy"
    case .save: "Save"
    case .edit: "Edit"
    case .pin: "Pin"
    case .forward: "Forward"
    case .delete: "Delete"
    case .select: "Select"
    }
  }

  var symbol: String {
    switch self {
    case .reply: "arrowshape.turn.up.left"
    case .copy: "doc.on.doc"
    case .save: "square.and.arrow.down"
    case .edit: "pencil"
    case .pin: "pin"
    case .forward: "arrowshape.turn.up.right"
    case .delete: "trash"
    case .select: "checkmark.circle"
    }
  }

  var destructive: Bool { self == .delete }

  /// Which items make sense for this message. Copy is for text; Save is for media; Edit is for
  /// your own text and only before it is deleted.
  static func items(for message: ChatMessage) -> [MenuItem] {
    var items: [MenuItem] = [.reply]
    switch message.payload {
    case .text:
      items.append(.copy)
      if message.mine { items.append(.edit) }
    case .image, .video, .album:
      items.append(.save)
    case .deleted:
      return [.delete, .select]
    default:
      break
    }
    items.append(contentsOf: [.pin, .forward, .delete, .select])
    return items
  }
}

/// The long-press overlay: the page dims and blurs, the message lifts out of the list, a reaction
/// pill sits above it and the menu below.
///
/// Built by hand rather than with `.contextMenu`: the system menu cannot carry Telegram's reaction
/// pill, and it owns its own preview, so the bubble could not stay the one the list drew.
struct ChatContextMenu: View {
  let message: ChatMessage
  /// The bubble's frame in the screen's coordinate space.
  let frame: CGRect
  let reactions: [String]
  let onPick: (MenuItem) -> Void
  let onReact: (String) -> Void
  let onDismiss: () -> Void

  @State private var shown = false
  @Environment(\.colorScheme) private var scheme

  private var items: [MenuItem] { MenuItem.items(for: message) }

  private var menuHeight: CGFloat { CGFloat(items.count) * 44 + 8 }
  private let pillHeight: CGFloat = 46
  private let gap: CGFloat = 10

  var body: some View {
    GeometryReader { geometry in
      let safeTop = geometry.safeAreaInsets.top + 8
      let safeBottom = geometry.size.height - geometry.safeAreaInsets.bottom - 8
      // Keep the bubble where the list drew it, and push it only as far as it takes to fit the
      // pill above and the menu below. Telegram does the same: the message does not jump.
      let wantedTop = frame.minY - pillHeight - gap
      let wantedBottom = frame.maxY + gap + menuHeight
      let shift = wantedTop < safeTop ? safeTop - wantedTop
        : (wantedBottom > safeBottom ? max(safeBottom - wantedBottom, safeTop - wantedTop) : 0)
      let bubbleY = frame.midY + shift

      ZStack(alignment: .topLeading) {
        // Telegram dims to near-black and leaves the pressed bubble lit; a material blur goes
        // light and washes the page out instead.
        Color.black
          .opacity(shown ? 0.62 : 0)
          .ignoresSafeArea()
          .onTapGesture(perform: dismiss)

        reactionPill
          .position(x: pillX(in: geometry.size.width), y: bubbleY - frame.height / 2 - gap - pillHeight / 2)

        lifted
          .position(x: frame.midX, y: bubbleY)

        menu
          .position(x: menuX(in: geometry.size.width), y: bubbleY + frame.height / 2 + gap + menuHeight / 2)
      }
      .opacity(shown ? 1 : 0)
    }
    .onAppear { withAnimation(.spring(response: 0.32, dampingFraction: 0.82)) { shown = true } }
  }

  /// Hugs the message's own side, clamped so neither overlay leaves the screen.
  private func pillX(in width: CGFloat) -> CGFloat {
    let half = CGFloat(reactions.count) * 34 / 2 + 14
    return min(max(message.mine ? frame.maxX - half : frame.minX + half, half + 8), width - half - 8)
  }

  private func menuX(in width: CGFloat) -> CGFloat {
    let half: CGFloat = 115
    return min(max(message.mine ? frame.maxX - half : frame.minX + half, half + 8), width - half - 8)
  }

  private var lifted: some View {
    ChatBubble(message: message, endsGroup: true, onAction: { _ in })
      // Outside the list there is no spacer capping the width, so the copy would grow past the
      // frame the list gave it. Pin it to exactly that frame.
      .frame(width: frame.width, alignment: message.mine ? .trailing : .leading)
      .allowsHitTesting(false)
      .shadow(color: .black.opacity(0.3), radius: 20, y: 10)
  }

  private var reactionPill: some View {
    HStack(spacing: 10) {
      ForEach(Array(reactions.enumerated()), id: \.element) { index, emoji in
        Text(emoji)
          .font(.title2)
          // Staggered: the reactions cascade in rather than appearing as one block.
          .scaleEffect(shown ? 1 : 0.1)
          .opacity(shown ? 1 : 0)
          .animation(
            .spring(response: 0.34, dampingFraction: 0.62).delay(Double(index) * 0.035),
            value: shown)
          .onTapGesture {
            onReact(emoji)
            dismiss()
          }
      }
    }
    .padding(.horizontal, 12)
    .padding(.vertical, 8)
    .background(.regularMaterial, in: Capsule())
    .shadow(color: .black.opacity(0.14), radius: 10, y: 4)
  }

  private var menu: some View {
    VStack(spacing: 0) {
      ForEach(Array(items.enumerated()), id: \.element.id) { index, item in
        Button {
          onPick(item)
          dismiss()
        } label: {
          HStack(spacing: 12) {
            Image(systemName: item.symbol).frame(width: 22)
            Text(item.title)
            Spacer(minLength: 0)
          }
          .font(.callout)
          .foregroundStyle(item.destructive ? Color.red : Color.primary)
          .padding(.horizontal, 14)
          .padding(.vertical, 11)
          .contentShape(Rectangle())
        }
        .buttonStyle(.plain)
        // The real menu separates only the last item, not every row.
        if items[safe: index + 1] == .select {
          Divider().padding(.leading, 14)
        }
      }
    }
    .frame(width: 218)
    .background(.regularMaterial, in: RoundedRectangle(cornerRadius: 14, style: .continuous))
    .shadow(color: .black.opacity(0.3), radius: 16, y: 8)
    // Scales open from the edge nearest the bubble, as the real menu does.
    .scaleEffect(shown ? 1 : 0.4, anchor: message.mine ? .topTrailing : .topLeading)
  }

  private func dismiss() {
    withAnimation(.easeOut(duration: 0.16)) { shown = false }
    DispatchQueue.main.asyncAfter(deadline: .now() + 0.16, execute: onDismiss)
  }
}

/// The two-choice sheet Telegram shows for a delete.
struct DeleteConfirm: View {
  let otherPartyLabel: String
  let canDeleteForEveryone: Bool
  let onDelete: (Bool) -> Void
  let onCancel: () -> Void

  var body: some View {
    VStack(spacing: 0) {
      if canDeleteForEveryone {
        button("Delete for me and \(otherPartyLabel)") { onDelete(true) }
        Divider()
      }
      button("Delete for me") { onDelete(false) }
    }
    .background(.regularMaterial, in: RoundedRectangle(cornerRadius: 14, style: .continuous))
    .shadow(color: .black.opacity(0.3), radius: 16, y: 8)
  }

  private func button(_ title: String, action: @escaping () -> Void) -> some View {
    Button(action: action) {
      Text(title)
        .font(.callout)
        .foregroundStyle(.red)
        .frame(maxWidth: .infinity, alignment: .leading)
        .padding(.horizontal, 16)
        .padding(.vertical, 13)
        .contentShape(Rectangle())
    }
    .buttonStyle(.plain)
  }
}


extension Array where Element == MenuItem {
  /// Nil past the end, so a "what comes next" check does not need an index guard at the call site.
  subscript(safe index: Int) -> MenuItem? {
    indices.contains(index) ? self[index] : nil
  }
}
