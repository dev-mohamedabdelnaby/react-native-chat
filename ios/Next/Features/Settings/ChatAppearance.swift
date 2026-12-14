import Observation
import SwiftUI
import UIKit

/// Built-in chat backgrounds.
@available(iOS 18, *)
enum ChatBackgroundPreset: String, CaseIterable, Identifiable {
    case midnight, ocean, sunset, forest, graphite, rose, custom

    var id: String { rawValue }

    var title: LocalizedStringKey {
        switch self {
        case .midnight: "Midnight"
        case .ocean: "Ocean"
        case .sunset: "Sunset"
        case .forest: "Forest"
        case .graphite: "Graphite"
        case .rose: "Rose"
        case .custom: "Custom"
        }
    }

    /// Top-to-bottom gradient colors. `custom` is derived from the picked color instead.
    var colors: [Color] {
        switch self {
        case .midnight: [Color(red: 0.12, green: 0.08, blue: 0.2), .black]
        case .ocean: [Color(red: 0.03, green: 0.18, blue: 0.3), Color(red: 0.01, green: 0.05, blue: 0.1)]
        case .sunset: [Color(red: 0.35, green: 0.12, blue: 0.15), Color(red: 0.1, green: 0.03, blue: 0.08)]
        case .forest: [Color(red: 0.05, green: 0.2, blue: 0.14), Color(red: 0.01, green: 0.06, blue: 0.04)]
        case .graphite: [Color(white: 0.18), Color(white: 0.04)]
        case .rose: [Color(red: 0.3, green: 0.08, blue: 0.22), Color(red: 0.08, green: 0.02, blue: 0.07)]
        case .custom: [.black]
        }
    }
}

/// Chat look & feel chosen in Chat Settings, persisted in `UserDefaults`.
@available(iOS 18, *)
@Observable
final class ChatAppearance {
    var backgroundPreset: ChatBackgroundPreset

    var customBackgroundColor: Color

    /// Fill of your own message bubbles.
    var outgoingBubbleColor: Color

    /// Fill of the other side's message bubbles.
    var incomingBubbleColor: Color

    /// The pinned bar's accent; nil keeps the built-in violet.
    var pinColor: Color?

    /// The header avatar's circle; nil keeps the contact's colour.
    var avatarColor: Color?

    /// Text colours from the app; nil follows what the text sits on.
    var outgoingTextColor: Color?
    var incomingTextColor: Color?
    var headerTextColor: Color?
    var pinTextColor: Color?

    /// A soft blur behind the composer, where the chat scrolls under it.
    var composerBlur = true

    /// The header's title: given, or white over a dark wallpaper and near-black over a light one.
    func headerInk(in scheme: ColorScheme) -> Color {
        if let headerTextColor { return headerTextColor }
        let light = colors(for: backgroundPreset, in: scheme).first.map(Self.isLight) ?? (scheme == .light)
        return light ? Color(white: 0.1) : .white
    }

    /// Which colours came from the app: those are drawn exactly as given, in light mode too,
    /// with text that reads on them. The built-in ones keep the native look.
    var outgoingGiven = false
    var incomingGiven = false
    var wallpaperGiven = false

    /// What the attachment gallery shows.
    var galleryFilter: GalleryMediaFilter

    /// Whether the attachment gallery picks one item or several.
    var gallerySelectionMode: GallerySelectionMode

    /// Bubble color choices shown in Chat Settings; the first of each is the default.
    static let outgoingBubbleColors: [Color] = [
        .purple, .blue, .teal, .green, .orange, .pink,
    ]
    static let incomingBubbleColors: [Color] = [
        Color(white: 0.22),
        Color(red: 0.2, green: 0.24, blue: 0.3),
        Color(red: 0.12, green: 0.18, blue: 0.36),
        Color(red: 0.28, green: 0.16, blue: 0.32),
        Color(red: 0.12, green: 0.26, blue: 0.2),
        Color(red: 0.3, green: 0.22, blue: 0.16),
    ]

    // Set by `ChatScreenHost` from the props.
    init() {
        backgroundPreset = .midnight
        galleryFilter = .photosAndVideos
        gallerySelectionMode = .multiple
        customBackgroundColor = Color(red: 0.2, green: 0.1, blue: 0.35)
        outgoingBubbleColor = Self.outgoingBubbleColors[0]
        incomingBubbleColor = Self.incomingBubbleColors[0]
    }

    /// Whether two colors are the same (used to mark the selected swatch).
    static func isSame(_ lhs: Color, _ rhs: Color) -> Bool {
        zip(components(of: lhs), components(of: rhs)).allSatisfy { abs($0 - $1) < 0.01 }
    }

    /// Gradient colors for the current background.
    func backgroundColors(in scheme: ColorScheme) -> [Color] {
        colors(for: backgroundPreset, in: scheme)
    }

    /// Presets are dark; in light mode they become soft tints of the same hue.
    func colors(for preset: ChatBackgroundPreset, in scheme: ColorScheme = .dark) -> [Color] {
        if preset == .custom, wallpaperGiven {
            // As given in either mode: a dark colour fades to black, a light one only deepens a little.
            let isLight = Self.isLight(customBackgroundColor)
            return [customBackgroundColor, customBackgroundColor.mix(with: .black, by: isLight ? 0.12 : 0.75)]
        }
        let colors = preset == .custom
            ? [customBackgroundColor, customBackgroundColor.mix(with: .black, by: 0.75)]
            : preset.colors
        guard scheme == .light else { return colors }
        return [colors[0].mix(with: .white, by: 0.8), colors[0].mix(with: .white, by: 0.93)]
    }

    /// Light enough to need dark text on it.
    static func isLight(_ color: Color) -> Bool {
        let c = components(of: color)
        func linear(_ v: Double) -> Double { v <= 0.03928 ? v / 12.92 : pow((v + 0.055) / 1.055, 2.4) }
        return 0.2126 * linear(c[0]) + 0.7152 * linear(c[1]) + 0.0722 * linear(c[2]) > 0.5
    }

    private static func components(of color: Color) -> [Double] {
        var red: CGFloat = 0, green: CGFloat = 0, blue: CGFloat = 0, alpha: CGFloat = 0
        UIColor(color).getRed(&red, green: &green, blue: &blue, alpha: &alpha)
        return [red, green, blue, alpha].map(Double.init)
    }
}

/// The chat wallpaper for the current appearance.
@available(iOS 18, *)
struct ChatBackgroundView: View {
    @Environment(ChatAppearance.self) private var appearance
    @Environment(\.colorScheme) private var colorScheme

    var body: some View {
        LinearGradient(colors: appearance.backgroundColors(in: colorScheme), startPoint: .top, endPoint: .bottom)
            .ignoresSafeArea()
            .animation(.smooth, value: appearance.backgroundPreset)
    }
}
