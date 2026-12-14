import Foundation

enum Receipt: String, Decodable {
  case sending, sent, delivered, read, failed
}

struct ReplyRef: Equatable, Decodable {
  let id: String
  let senderLabel: String?
  let preview: String
}

struct Reaction: Equatable, Decodable {
  let emoji: String
  let count: Int
  let mine: Bool

  private enum Key: String, CodingKey { case emoji, count, mine }

  init(from decoder: Decoder) throws {
    let c = try decoder.container(keyedBy: Key.self)
    emoji = try c.decode(String.self, forKey: .emoji)
    count = try c.decodeIfPresent(Int.self, forKey: .count) ?? 1
    mine = try c.decodeIfPresent(Bool.self, forKey: .mine) ?? false
  }
}

struct AlbumItem: Equatable, Decodable {
  enum Kind: String, Decodable { case image, video }
  let uri: String
  let kind: Kind
  let width: Double?
  let height: Double?
  let duration: Double?
}

struct CardAction: Equatable, Decodable {
  enum Style: String, Decodable { case `default`, primary, danger }
  let id: String
  let label: String
  let style: Style?
}

/// One row of the thread, as JS sends it in the `messages` prop.
///
/// Decoding is lenient on purpose: a row with an unknown `kind`, or one missing a field its kind
/// needs, is dropped rather than failing the whole list. A chat that loses one bubble is far
/// better than a chat that renders nothing.
struct ChatMessage: Identifiable, Equatable {
  let id: String
  /// Milliseconds since the epoch, as JS `Date.now()` gives it.
  let at: Double
  /// Sent by this user. Meaningless for `.day` and `.system`.
  let mine: Bool
  let senderLabel: String?
  let receipt: Receipt?
  let edited: Bool
  /// Shown in the pinned banner. Read by the iOS 18 screen.
  let pinned: Bool
  /// Upload or download progress, 0...1; nil when the message is settled.
  let progress: Double?
  let replyTo: ReplyRef?
  let reactions: [Reaction]
  let payload: Payload

  enum Payload: Equatable {
    case text(String)
    case image(uri: String, width: Double?, height: Double?, caption: String?)
    case video(uri: String, poster: String?, duration: Double, caption: String?)
    case album(items: [AlbumItem], caption: String?)
    case voice(uri: String, duration: Double, waveform: [Double], played: Bool)
    case file(uri: String, name: String, size: Double, mime: String?)
    case card(title: String, icon: String?, lines: [String], actions: [CardAction], tone: Tone)
    case deleted(String)
    case day(String)
    case system(String)

    enum Tone: String, Decodable { case neutral, info, warning, danger }
  }

  /// A row that is its own separator rather than a bubble.
  var isSeparator: Bool {
    switch payload {
    case .day, .system: true
    default: false
    }
  }
}

extension ChatMessage: Decodable {
  private enum Key: String, CodingKey {
    case id, at, kind, mine, senderLabel, receipt, edited, pinned, progress, replyTo, reactions
    case text, label, uri, width, height, caption, poster, duration, items
    case waveform, played, name, size, mime, title, icon, lines, actions, tone
  }

  init(from decoder: Decoder) throws {
    let c = try decoder.container(keyedBy: Key.self)
    id = try c.decode(String.self, forKey: .id)
    at = try c.decodeIfPresent(Double.self, forKey: .at) ?? 0
    mine = try c.decodeIfPresent(Bool.self, forKey: .mine) ?? false
    senderLabel = try c.decodeIfPresent(String.self, forKey: .senderLabel)
    receipt = try? c.decodeIfPresent(Receipt.self, forKey: .receipt)
    edited = try c.decodeIfPresent(Bool.self, forKey: .edited) ?? false
    pinned = try c.decodeIfPresent(Bool.self, forKey: .pinned) ?? false
    progress = try c.decodeIfPresent(Double.self, forKey: .progress)
    replyTo = try? c.decodeIfPresent(ReplyRef.self, forKey: .replyTo)
    reactions = (try? c.decodeIfPresent([Reaction].self, forKey: .reactions)) as? [Reaction] ?? []

    switch try c.decode(String.self, forKey: .kind) {
    case "text":
      payload = .text(try c.decodeIfPresent(String.self, forKey: .text) ?? "")
    case "image":
      payload = .image(
        uri: try c.decode(String.self, forKey: .uri),
        width: try c.decodeIfPresent(Double.self, forKey: .width),
        height: try c.decodeIfPresent(Double.self, forKey: .height),
        caption: try c.decodeIfPresent(String.self, forKey: .caption))
    case "video":
      payload = .video(
        uri: try c.decode(String.self, forKey: .uri),
        poster: try c.decodeIfPresent(String.self, forKey: .poster),
        duration: try c.decodeIfPresent(Double.self, forKey: .duration) ?? 0,
        caption: try c.decodeIfPresent(String.self, forKey: .caption))
    case "album":
      let items = try c.decode([AlbumItem].self, forKey: .items)
      guard !items.isEmpty else {
        throw DecodingError.dataCorruptedError(forKey: .items, in: c, debugDescription: "empty album")
      }
      payload = .album(items: items, caption: try c.decodeIfPresent(String.self, forKey: .caption))
    case "voice":
      payload = .voice(
        uri: try c.decode(String.self, forKey: .uri),
        duration: try c.decodeIfPresent(Double.self, forKey: .duration) ?? 0,
        waveform: (try? c.decodeIfPresent([Double].self, forKey: .waveform)) as? [Double] ?? [],
        played: try c.decodeIfPresent(Bool.self, forKey: .played) ?? false)
    case "file":
      payload = .file(
        uri: try c.decode(String.self, forKey: .uri),
        name: try c.decode(String.self, forKey: .name),
        size: try c.decodeIfPresent(Double.self, forKey: .size) ?? 0,
        mime: try c.decodeIfPresent(String.self, forKey: .mime))
    case "card":
      payload = .card(
        title: try c.decode(String.self, forKey: .title),
        icon: try c.decodeIfPresent(String.self, forKey: .icon),
        lines: (try? c.decodeIfPresent([String].self, forKey: .lines)) as? [String] ?? [],
        actions: (try? c.decodeIfPresent([CardAction].self, forKey: .actions)) as? [CardAction] ?? [],
        tone: (try? c.decodeIfPresent(Payload.Tone.self, forKey: .tone)) as? Payload.Tone ?? .neutral)
    case "deleted":
      payload = .deleted(try c.decodeIfPresent(String.self, forKey: .text) ?? "")
    case "day":
      payload = .day(try c.decodeIfPresent(String.self, forKey: .label) ?? "")
    case "system":
      payload = .system(try c.decodeIfPresent(String.self, forKey: .text) ?? "")
    default:
      throw DecodingError.dataCorruptedError(forKey: .kind, in: c, debugDescription: "unknown kind")
    }
  }

  /// The `messages` prop. `''` and malformed JSON are an empty thread; a row that fails to decode
  /// is dropped and the rest are kept.
  static func parse(_ json: String) -> [ChatMessage] {
    guard !json.isEmpty, let data = json.data(using: .utf8) else { return [] }
    guard let rows = try? JSONDecoder().decode([Lenient].self, from: data) else { return [] }
    return rows.compactMap(\.value)
  }

  /// Decodes each element on its own so one bad row cannot empty the thread.
  private struct Lenient: Decodable {
    let value: ChatMessage?
    init(from decoder: Decoder) throws { value = try? ChatMessage(from: decoder) }
  }
}
