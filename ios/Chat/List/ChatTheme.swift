import SwiftUI

/// Colours and metrics for the chat. Bubbles stay solid on both platforms -- Liquid Glass is for
/// the chrome (header, composer, sheets, menus), never for a message, which has to stay readable
/// over any wallpaper.
enum ChatTheme {
  static let bubbleRadius: CGFloat = 18
  static let bubbleMaxWidthFraction: CGFloat = 0.78
  /// Gap between two bubbles of the same group, and between groups.
  static let tightGap: CGFloat = 2
  static let looseGap: CGFloat = 8
  /// Consecutive messages from the same side inside this window are one group.
  static let groupWindow: TimeInterval = 5 * 60

  static func bubbleBackground(mine: Bool, scheme: ColorScheme) -> Color {
    if mine { return .accentColor }
    return scheme == .dark ? Color(white: 0.17) : Color(white: 0.92)
  }

  static func bubbleForeground(mine: Bool, scheme: ColorScheme) -> Color {
    mine ? .white : .primary
  }

  static func secondaryForeground(mine: Bool, scheme: ColorScheme) -> Color {
    mine ? Color.white.opacity(0.75) : .secondary
  }

  static func toneColor(_ tone: ChatMessage.Payload.Tone) -> Color {
    switch tone {
    case .neutral: .secondary
    case .info: .accentColor
    case .warning: .orange
    case .danger: .red
    }
  }
}

extension Double {
  /// `HH:mm` in the user's locale, from milliseconds since the epoch.
  var chatClock: String {
    let date = Date(timeIntervalSince1970: self / 1000)
    return date.formatted(date: .omitted, time: .shortened)
  }
}

extension ChatMessage {
  /// Whether this row continues `previous`: same side, same sender, inside the group window.
  func continues(_ previous: ChatMessage?) -> Bool {
    guard let previous, !previous.isSeparator, !isSeparator else { return false }
    guard previous.mine == mine, previous.senderLabel == senderLabel else { return false }
    return (at - previous.at) / 1000 <= ChatTheme.groupWindow
  }
}
