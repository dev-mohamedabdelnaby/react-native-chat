import SwiftUI

// Extension points that let the host app plug its own UI into the chat without
// changing the chat's code. Apply the modifiers anywhere above `ChatView` (for example
// on the `NavigationStack` in `ContentView`); they flow down through the environment.
//
//     NavigationStack { ChatsListView() }
//         .messageComponent("event") { message, content in
//             EventCard(title: content.payload["title"] ?? "")
//         }
//         .chatHeaderActions([
//             ChatHeaderAction("Send Event", systemImage: "calendar") { chat in
//                 chat.send(CustomMessageContent(kind: "event", summary: "📅 Event"))
//             }
//         ])

// MARK: - Message components

/// A view the host app supplies for one kind of `CustomMessageContent`.
@available(iOS 18, *)
struct MessageComponent {
    /// When `true` the view sits inside a regular chat bubble with the time and status;
    /// when `false` it's drawn as is, with the time overlaid in its corner.
    var usesBubble: Bool
    var makeView: (Message, CustomMessageContent) -> AnyView
}

// MARK: - Header

/// What header customizations get to work with: the open chat, and a way to send.
@available(iOS 18, *)
struct ChatContext {
    let contact: Contact
    let isContactTyping: Bool
    /// Sends a custom message (shown with the matching `messageComponent`).
    let send: (CustomMessageContent) -> Void
    /// Sends a plain text message.
    let sendText: (String) -> Void
}

/// An extra option in the chat header's "⋯" menu.
@available(iOS 18, *)
struct ChatHeaderAction: Identifiable {
    let id = UUID()
    let title: LocalizedStringKey
    let systemImage: String
    var role: ButtonRole? = nil
    let action: (ChatContext) -> Void

    init(
        _ title: LocalizedStringKey,
        systemImage: String,
        role: ButtonRole? = nil,
        action: @escaping (ChatContext) -> Void
    ) {
        self.title = title
        self.systemImage = systemImage
        self.role = role
        self.action = action
    }
}

/// What the header's call button does.
@available(iOS 18, *)
struct ChatCallAction {
    var perform: (ChatContext) -> Void
}

/// Builds a replacement for the chat's title area (name + "online").
@available(iOS 18, *)
struct ChatHeaderBuilder {
    var makeView: (ChatContext) -> AnyView
}

// MARK: - Environment

@available(iOS 18, *)
extension EnvironmentValues {
    /// Registered message components, keyed by `CustomMessageContent.kind`.
    @Entry var messageComponents: [String: MessageComponent] = [:]
    /// Extra options shown in the chat header's menu.
    @Entry var chatHeaderActions: [ChatHeaderAction] = []
    /// A custom title view for the chat header; `nil` keeps the default.
    @Entry var chatHeader: ChatHeaderBuilder? = nil
    /// Handles the header's call button; `nil` shows "calls aren't available yet".
    @Entry var chatCallAction: ChatCallAction? = nil
}

@available(iOS 18, *)
extension View {
    /// Registers the view used to draw custom messages of `kind`.
    func messageComponent<Content: View>(
        _ kind: String,
        usesBubble: Bool = true,
        @ViewBuilder content: @escaping (Message, CustomMessageContent) -> Content
    ) -> some View {
        transformEnvironment(\.messageComponents) { components in
            components[kind] = MessageComponent(usesBubble: usesBubble) { message, custom in
                AnyView(content(message, custom))
            }
        }
    }

    /// Adds options to the chat header's "⋯" menu.
    func chatHeaderActions(_ actions: [ChatHeaderAction]) -> some View {
        transformEnvironment(\.chatHeaderActions) { $0.append(contentsOf: actions) }
    }

    /// Handles taps on the call button in the chat header.
    func chatCallAction(_ perform: @escaping (ChatContext) -> Void) -> some View {
        environment(\.chatCallAction, ChatCallAction(perform: perform))
    }

    /// Replaces the chat header's title area with a custom view.
    func chatHeader<Content: View>(@ViewBuilder _ content: @escaping (ChatContext) -> Content) -> some View {
        environment(\.chatHeader, ChatHeaderBuilder { AnyView(content($0)) })
    }
}
