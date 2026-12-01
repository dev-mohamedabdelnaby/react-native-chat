import SwiftUI

/// The chat bar: back, avatar, title and presence line.
///
/// This is chrome, so it is where Liquid Glass belongs. The API is iOS 26+, and this library's
/// floor is 16, so it is applied behind an availability check with a material fallback. The
/// fallback is not a downgrade of the layout -- only of the background treatment.
struct ChatHeader: View {
  let title: String
  let subtitle: String
  let avatarUri: String
  let onBack: (() -> Void)?

  var body: some View {
    HStack(spacing: 10) {
      if let onBack {
        Button(action: onBack) {
          Image(systemName: "chevron.backward").font(.body.weight(.semibold))
        }
        .accessibilityLabel("Back")
      }

      Avatar(uri: avatarUri, title: title)

      VStack(alignment: .leading, spacing: 1) {
        Text(title).font(.headline).lineLimit(1)
        if !subtitle.isEmpty {
          Text(subtitle).font(.caption).foregroundStyle(.secondary).lineLimit(1)
        }
      }
      Spacer(minLength: 0)
    }
    .padding(.horizontal, 14)
    .padding(.vertical, 8)
    .frame(maxWidth: .infinity)
    .chatGlassBar()
  }
}

struct Avatar: View {
  let uri: String
  let title: String

  /// The first letter of each of the first two words, as every chat app falls back to.
  private var initials: String {
    title.split(separator: " ").prefix(2).compactMap { $0.first.map(String.init) }.joined().uppercased()
  }

  var body: some View {
    Group {
      if let url = URL(string: uri), !uri.isEmpty {
        AsyncImage(url: url) { image in
          image.resizable().scaledToFill()
        } placeholder: {
          placeholder
        }
      } else {
        placeholder
      }
    }
    .frame(width: 34, height: 34)
    .clipShape(Circle())
  }

  private var placeholder: some View {
    Circle().fill(Color.accentColor.opacity(0.25)).overlay(
      Text(initials).font(.caption.weight(.semibold)).foregroundStyle(Color.accentColor)
    )
  }
}

extension View {
  /// Liquid Glass on iOS 26+, a material below it.
  @ViewBuilder
  func chatGlassBar() -> some View {
    if #available(iOS 26.0, *) {
      self.glassEffect(.regular, in: Rectangle())
    } else {
      self.background(.ultraThinMaterial)
    }
  }
}
