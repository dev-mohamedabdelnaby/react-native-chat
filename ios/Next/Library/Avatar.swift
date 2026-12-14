import SwiftUI

/// The header avatar: the `avatarUri` prop, or the title's initials.
@available(iOS 18, *)
struct AvatarView: View {
    let contact: Contact
    var url: URL? = nil
    var size: CGFloat = 34
    @Environment(ChatAppearance.self) private var appearance

    var body: some View {
        if let url {
            MessageImageView(image: MessageImage(url: url))
                .frame(width: size, height: size)
                .clipShape(.circle)
                .accessibilityHidden(true)
        } else {
            InitialsAvatar(initials: contact.initials, color: appearance.avatarColor ?? contact.color, size: size)
        }
    }
}

/// A colored circle with initials.
@available(iOS 18, *)
struct InitialsAvatar: View {
    let initials: String
    let color: Color
    var size: CGFloat = 34

    var body: some View {
        Text(initials)
            .font(.system(size: size * 0.38, weight: .bold))
            .foregroundStyle(.white)
            .frame(width: size, height: size)
            .background(color.gradient, in: .circle)
            .accessibilityHidden(true)
    }
}
