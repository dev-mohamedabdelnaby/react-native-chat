import SwiftUI

/// The iOS 18+ screen: the showcase's chat in its own navigation bar, fed by the props.
@available(iOS 18, *)
struct NextChatRoot: View {
    @ObservedObject var host: ChatScreenModel
    let model: ChatModel
    let appearance: ChatAppearance
    let player: VoicePlayer

    var body: some View {
        NavigationStack {
            ChatView(model: model, host: host)
        }
        .environment(appearance)
        .environment(player)
        .environment(model.voiceNotes)
        .environment(\.chatHeaderActions, host.headerMenu.map { item in
            ChatHeaderAction(
                LocalizedStringKey(item.title),
                systemImage: item.symbol ?? "circle",
                role: item.isDestructive ? .destructive : nil
            ) { _ in model.emit(.headerAction(item.id)) }
        })
        .environment(\.chatUsesGlass, host.chatStyle != "material")
        .environment(\.messageComponents, components)
        .environment(\.chatCallAction, host.callEnabled ? ChatCallAction { _ in model.emit(.call) } : nil)
        .transformEnvironment(\.layoutDirection) { if let forced = host.direction { $0 = forced } }
        .preferredColorScheme(host.colorScheme)
        .onAppear(perform: sync)
        .onChange(of: host.messages) { sync() }
        .onChange(of: host.loading) { model.isLoading = host.loading }
        .onChange(of: host.hasMore) { model.hasMoreHistory = host.hasMore }
        .onChange(of: host.typing) { model.setTyping(host.typing) }
        .onChange(of: host.title) { model.setContact(title: host.title) }
    }

    /// The library's own row kinds that the showcase has no bubble for.
    private var components: [String: MessageComponent] {
        [
            "card": MessageComponent(usesBubble: true) { message, _ in
                guard case let .card(title, icon, lines, actions, tone) = model.row(message.id)?.payload else {
                    return AnyView(EmptyView())
                }
                return AnyView(CardBubbleBody(
                    title: title, icon: icon, lines: lines, actions: actions, tone: tone, mine: message.isOutgoing,
                    onAction: { model.emit(.card(message.id, actionId: $0)) }))
            },
            "deleted": MessageComponent(usesBubble: true) { _, content in
                AnyView(Text(content.summary.isEmpty ? "This message was deleted" : content.summary)
                    .italic()
                    .foregroundStyle(.secondary))
            },
        ]
    }

    private func sync() {
        model.setContact(title: host.title)
        model.isLoading = host.loading
        model.hasMoreHistory = host.hasMore
        model.setTyping(host.typing)
        // The first page goes in without animation: the list is created around it, and rows
        // animating in while the scroll view first measures them left its content too short.
        // Older messages go in without animation too: an animated insert slides the list, so
        // what you were reading moved and the loader stayed on screen to load the next page.
        let olderPage = host.messages.first?.id != model.messages.first?.id
            && host.messages.contains { $0.id == model.messages.first?.id }
        if model.messages.isEmpty || olderPage {
            model.setRows(host.messages)
        } else {
            withAnimation(.snappy) { model.setRows(host.messages) }
        }
    }
}

/// What the host keeps for the iOS 18 screen while it is mounted.
@available(iOS 18, *)
final class NextScreen {
    let model = ChatModel()
    let appearance = ChatAppearance()
    let player: VoicePlayer

    init() {
        player = VoicePlayer(voiceNotes: model.voiceNotes)
    }
}
