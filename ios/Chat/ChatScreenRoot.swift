import SwiftUI

/// The hosted chat: header, thread, and the overlays that sit above both.
///
/// The menu, the delete confirmation and the selection bar live here rather than in the list,
/// because they have to cover the header too.
struct ChatScreenRoot: View {
  @ObservedObject var model: ChatScreenModel
  weak var host: ChatScreenHost?
  /// The direction above this view, used when the prop is `'system'`.
  @Environment(\.layoutDirection) private var systemDirection

  @State private var menu: MenuTarget?
  @State private var confirmingDelete: [String]?
  /// Where the menu was, so the confirmation takes its place.
  @State private var confirmAnchor: CGRect?
  /// The delete waiting on its bubbles to hand over their pictures.
  @State private var pendingDelete: (ids: [String], forEveryone: Bool)?
  @State private var dusting: Set<String> = []
  @State private var clouds: [DustCloud] = []
  /// Where the thread sits, so the dust cannot drift up over the header.
  @State private var listFrame: CGRect = .zero
  @State private var selected: Set<String> = []
  @State private var selecting = false

  /// Telegram's default reaction row.
  private let quickReactions = ["❤️", "👍", "👎", "🔥", "🥰", "👏", "😁"]

  private struct MenuTarget: Identifiable {
    let message: ChatMessage
    let frame: CGRect
    var id: String { message.id }
  }

  var body: some View {
    ZStack {
      VStack(spacing: 0) {
        if selecting {
          SelectionBar(
            count: selected.count,
            onCancel: endSelection,
            onDelete: {
          confirmAnchor = nil
          confirmingDelete = Array(selected)
        })
        } else {
          ChatHeader(
            title: model.title,
            subtitle: model.subtitle,
            avatarUri: model.avatarUri,
            onBack: host.map { host in { host.handle(.back) } })
        }
        ChatList(
          messages: model.messages,
          dusting: dusting,
          selected: selected,
          selecting: selecting,
          onAction: handle,
          onSnapshot: collect,
          scrollRequest: model.scrollRequest)
        .background(
          GeometryReader { geometry in
            Color.clear
              .onAppear { listFrame = geometry.frame(in: .named(chatSpace)) }
              .onChange(of: geometry.frame(in: .named(chatSpace))) { listFrame = $0 }
          }
        )
      }

      // Above the thread, so the rows can go and the gap can close while the dust is still up,
      // but masked to the thread: particles rising off the top message must not cross the header.
      if !clouds.isEmpty {
        DustCloudsView(clouds: clouds, duration: Dust.duration * model.slowMotion)
          .mask {
            Rectangle()
              .frame(width: listFrame.width, height: listFrame.height)
              .position(x: listFrame.midX, y: listFrame.midY)
          }
      }

      if let menu {
        ChatContextMenu(
          message: menu.message,
          frame: menu.frame,
          reactions: quickReactions,
          onPick: { pick($0, on: menu.message) },
          onReact: { host?.handle(.react(messageId: menu.message.id, emoji: $0)) },
          onDismiss: { self.menu = nil })
      }

      if let ids = confirmingDelete {
        deleteSheet(ids, at: confirmAnchor)
      }
    }
    .coordinateSpace(name: chatSpace)
    .preferredColorScheme(model.colorScheme)
    .environment(\.layoutDirection, model.direction ?? systemDirection)
  }

  // MARK: actions

  private func handle(_ action: ChatAction) {
    switch action {
    case let .longPress(id, frame):
      guard !selecting, let message = model.messages.first(where: { $0.id == id }) else { return }
      menu = MenuTarget(message: message, frame: frame)
    case let .toggleSelected(id):
      if selected.contains(id) { selected.remove(id) } else { selected.insert(id) }
      if selected.isEmpty { selecting = false }
    default:
      host?.handle(action)
    }
  }

  private func pick(_ item: MenuItem, on message: ChatMessage) {
    switch item {
    case .delete:
      confirmAnchor = menu?.frame
      confirmingDelete = [message.id]
    case .select:
      selecting = true
      selected = [message.id]
    default:
      host?.menuAction(message.id, item.rawValue)
    }
  }

  private func deleteSheet(_ ids: [String], at anchor: CGRect?) -> some View {
    GeometryReader { geometry in
      ZStack(alignment: .topLeading) {
        Color.black.opacity(0.62)
          .ignoresSafeArea()
          .onTapGesture { confirmingDelete = nil }
        DeleteConfirm(
          otherPartyLabel: model.title.isEmpty ? "everyone" : model.title,
          canDeleteForEveryone: ids.allSatisfy { id in
            model.messages.first(where: { $0.id == id })?.mine ?? false
          },
          onDelete: { forEveryone in
            confirmingDelete = nil
            runDust(ids, forEveryone: forEveryone)
          },
          onCancel: { confirmingDelete = nil })
        // Replaces the menu under the message rather than sliding up from the bottom, which is
        // where the real one appears.
        .frame(width: 240)
        .position(
          x: min(max(anchor.map { $0.midX } ?? geometry.size.width / 2, 128), geometry.size.width - 128),
          y: min((anchor?.maxY ?? geometry.size.height / 2) + 70, geometry.size.height - 90))
      }
    }
  }

  /// Marks the bubbles for dusting. Each one hands its picture to `collect`, which takes over;
  /// the rows themselves go as soon as their picture is safe.
  private func runDust(_ ids: [String], forEveryone: Bool) {
    endSelection()
    pendingDelete = (ids, forEveryone)
    dusting.formUnion(ids)
  }

  /// A bubble has handed over its picture. Once every one has, the rows are dropped -- the thread
  /// closes the gap straight away and the clouds keep burning above it.
  private func collect(_ id: String, _ image: CGImage, _ frame: CGRect) {
    let particles: [DustParticle]
    if #available(iOS 17.0, *), Dust.shader != nil {
      particles = []
    } else {
      particles = DustParticle.cloud(from: image, size: frame.size)
    }
    clouds.append(DustCloud(id: id, image: image, frame: frame, start: Date(), particles: particles))

    guard let (ids, forEveryone) = pendingDelete,
          ids.allSatisfy({ pending in clouds.contains { $0.id == pending } })
    else { return }
    pendingDelete = nil
    dusting.subtract(ids)
    withAnimation(.easeOut(duration: 0.28)) { host?.delete(ids, forEveryone: forEveryone) }

    let life = Dust.duration * model.slowMotion
    DispatchQueue.main.asyncAfter(deadline: .now() + life) {
      clouds.removeAll { ids.contains($0.id) }
    }
  }

  private func endSelection() {
    selecting = false
    selected = []
  }
}

/// Replaces the header while messages are selected.
struct SelectionBar: View {
  let count: Int
  let onCancel: () -> Void
  let onDelete: () -> Void

  var body: some View {
    HStack(spacing: 14) {
      Button("Cancel", action: onCancel)
      Spacer()
      Text(count == 1 ? "1 selected" : "\(count) selected").font(.headline)
      Spacer()
      Button(action: onDelete) { Image(systemName: "trash") }
        .foregroundStyle(.red)
        .disabled(count == 0)
    }
    .padding(.horizontal, 16)
    .padding(.vertical, 10)
    .frame(maxWidth: .infinity)
    .chatGlassBar()
  }
}
