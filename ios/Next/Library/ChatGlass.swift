import SwiftUI

@available(iOS 18, *)
extension EnvironmentValues {
    /// The `chatStyle` prop: glass (system Liquid Glass on iOS 26+) or Material.
    @Entry var chatUsesGlass = true
}

@available(iOS 18, *)
extension View {
    /// Liquid Glass on iOS 26+ with the glass style; a blurred material on iOS 18–25 and with
    /// the Material style.
    func chatGlass<S: Shape>(interactive: Bool = false, in shape: S) -> some View {
        modifier(ChatGlass(shape: shape, interactive: interactive))
    }
}

@available(iOS 18, *)
private struct ChatGlass<S: Shape>: ViewModifier {
    let shape: S
    let interactive: Bool
    @Environment(\.chatUsesGlass) private var usesGlass

    func body(content: Content) -> some View {
        if #available(iOS 26, *), usesGlass {
            content.glassEffect(interactive ? .regular.interactive() : .regular, in: shape)
        } else {
            content.background(.regularMaterial, in: shape)
        }
    }
}
