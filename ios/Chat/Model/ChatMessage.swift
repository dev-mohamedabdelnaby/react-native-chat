import Foundation

/// One row of the thread, as JS sends it in the `messages` prop.
///
/// Decoding is lenient on purpose: a row with an unknown `kind`, or one missing a field its kind
/// needs, is dropped rather than failing the whole list. A chat that loses one bubble is far
/// better than a chat that renders nothing.
struct ChatMessage: Identifiable, Equatable {
  enum Kind: String {
    case text, image, video, album, voice, file, deleted, day, system
  }

  let id: String
  /// Milliseconds since the epoch, as JS `Date.now()` gives it.
  let at: Double
  let kind: Kind
  /// Sent by this user. False for the other party; meaningless for `day` and `system`.
  let mine: Bool
  /// `text` for a text bubble, the label for `day`, the sentence for `system` and `deleted`.
  let text: String
}

extension ChatMessage: Decodable {
  private enum Key: String, CodingKey { case id, at, kind, mine, text, label }

  init(from decoder: Decoder) throws {
    let c = try decoder.container(keyedBy: Key.self)
    id = try c.decode(String.self, forKey: .id)
    at = try c.decodeIfPresent(Double.self, forKey: .at) ?? 0
    guard let kind = Kind(rawValue: try c.decode(String.self, forKey: .kind)) else {
      throw DecodingError.dataCorruptedError(forKey: .kind, in: c, debugDescription: "unknown kind")
    }
    self.kind = kind
    mine = try c.decodeIfPresent(Bool.self, forKey: .mine) ?? false
    // A `day` row carries its text as `label`; every other kind uses `text`.
    text = try c.decodeIfPresent(String.self, forKey: kind == .day ? .label : .text) ?? ""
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
