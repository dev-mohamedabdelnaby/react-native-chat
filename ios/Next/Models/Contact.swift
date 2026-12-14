import SwiftUI

/// Someone in a group chat.
@available(iOS 18, *)
struct ChatMember: Identifiable, Hashable {
    let name: String
    let color: Color

    var id: String { name }

    /// Up to two initials, e.g. "Omar Adel" → "OA".
    var initials: String {
        name.split(separator: " ").prefix(2).compactMap(\.first).map(String.init).joined().uppercased()
    }
}

@available(iOS 18, *)
enum ChatKind: Hashable {
    case personal
    case group(members: [ChatMember])
}

/// A conversation in the chats list: a person or a group.
@available(iOS 18, *)
struct Contact: Identifiable, Hashable {
    let name: String
    let initials: String
    let color: Color
    var kind: ChatKind = .personal
    let lastMessage: String
    let time: String
    let unreadCount: Int

    var id: String { name }

    var isGroup: Bool {
        if case .group = kind { true } else { false }
    }

    var members: [ChatMember] {
        if case .group(let members) = kind { members } else { [] }
    }

    /// The member with `name`, for their color and initials in a group chat.
    func member(named name: String) -> ChatMember? {
        members.first { $0.name == name }
    }

    static let samples: [Contact] = [
        Contact(
            name: "Second Number", initials: "SN", color: .purple,
            lastMessage: "Long-press a message for reactions, reply, pin and delete ✨",
            time: "2:25 AM", unreadCount: 2
        ),
        Contact(
            name: "Design Team", initials: "DT", color: .blue,
            kind: .group(members: [
                ChatMember(name: "Sara", color: .pink),
                ChatMember(name: "Omar", color: .orange),
                ChatMember(name: "Lina", color: .mint),
            ]),
            lastMessage: "Omar: New mockups are up 🎨", time: "Yesterday", unreadCount: 0
        ),
        Contact(name: "Sara", initials: "S", color: .pink, lastMessage: "See you tomorrow!", time: "Mon", unreadCount: 0),
        Contact(
            name: "iOS Devs", initials: "iD", color: .orange,
            kind: .group(members: [
                ChatMember(name: "Youssef", color: .cyan),
                ChatMember(name: "Mariam", color: .yellow),
                ChatMember(name: "Karim", color: .green),
                ChatMember(name: "Nour", color: .pink),
            ]),
            lastMessage: "Mariam: Liquid Glass looks amazing", time: "Sun", unreadCount: 5
        ),
    ]
}
