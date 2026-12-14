import SwiftUI
import UIKit

/// Telegram-style pinned message bar. Tapping it jumps to the shown message and
/// steps to the previous pin; the segments on the left show which pin is shown.
@available(iOS 18, *)
struct PinnedBanner: View {
    /// Pinned messages, oldest first.
    let messages: [Message]
    let index: Int
    var onTap: () -> Void
    var onUnpin: () -> Void
    @Environment(ChatAppearance.self) private var appearance

    var body: some View {
        let message = messages[index]

        HStack(spacing: 10) {
            indicator

            if let image = message.image {
                Image(uiImage: image)
                    .resizable()
                    .scaledToFill()
                    .frame(width: 34, height: 34)
                    .clipShape(.rect(cornerRadius: 6))
            }

            VStack(alignment: .leading, spacing: 1) {
                Text(messages.count > 1 ? "Pinned Message #\(index + 1)" : "Pinned Message")
                    .font(.caption.weight(.semibold))
                    .foregroundStyle(appearance.pinColor ?? Color(red: 0.78, green: 0.65, blue: 1))
                    .contentTransition(.numericText())
                Text(message.previewText)
                    .font(.footnote)
                    .foregroundStyle(appearance.pinTextColor ?? .primary)
                    .lineLimit(1)
                    .id(message.id)
                    .transition(.push(from: .bottom))
            }

            Spacer(minLength: 0)

            Button(action: onUnpin) {
                Image(systemName: "pin.slash")
                    .font(.callout)
                    .foregroundStyle(.secondary)
                    .frame(width: 34, height: 34)
                    .contentShape(.rect)
            }
            .buttonStyle(.plain)
            .accessibilityLabel("Unpin")
        }
        .padding(.leading, 12)
        .padding(.trailing, 6)
        .padding(.vertical, 6)
        .contentShape(.rect)
        .onTapGesture(perform: onTap)
        .chatGlass(interactive: true, in: .rect(cornerRadius: 18))
        .padding(.horizontal, 10)
        .padding(.top, 4)
    }

    private var indicator: some View {
        let count = messages.count
        let segments = min(count, 4)
        let highlighted = count <= 4 ? index : index * 4 / count
        return VStack(spacing: 2) {
            ForEach(0..<segments, id: \.self) { segment in
                Capsule()
                    .fill((appearance.pinColor ?? .purple).opacity(segment == highlighted ? 1 : 0.35))
            }
        }
        .frame(width: 3, height: 34)
    }
}

/// Swipe a row toward the leading edge to reply, like Telegram (left in LTR, right in RTL:
/// the local drag and the offset are both mirrored by SwiftUI). Uses `@GestureState` so
/// the row always springs back, even if the scroll view takes over the touch.
@available(iOS 18, *)
struct SwipeToReply: ViewModifier {
    var isEnabled: Bool
    var onReply: () -> Void

    @GestureState(resetTransaction: Transaction(animation: .spring(duration: 0.35, bounce: 0.3)))
    private var offset: CGFloat = 0

    private static let threshold: CGFloat = 60

    func body(content: Content) -> some View {
        let progress = min(1, -offset / Self.threshold)
        let isArmed = -offset >= Self.threshold

        content
            .offset(x: offset)
            .background(alignment: .trailing) {
                Image(systemName: "arrowshape.turn.up.backward.fill")
                    .font(.system(size: 13, weight: .bold))
                    .foregroundStyle(.white)
                    .frame(width: 30, height: 30)
                    .background(isArmed ? Color.purple : Color.white.opacity(0.2), in: .circle)
                    .scaleEffect(0.5 + progress * 0.5)
                    .opacity(progress)
                    .padding(.trailing, 4)
                    .animation(.snappy(duration: 0.15), value: isArmed)
            }
            .simultaneousGesture(
                DragGesture(minimumDistance: 20)
                    .updating($offset) { value, state, _ in
                        guard isEnabled else { return }
                        state = Self.offset(for: value.translation)
                    }
                    .onEnded { value in
                        if isEnabled, -Self.offset(for: value.translation) >= Self.threshold {
                            onReply()
                        }
                    }
            )
            .sensoryFeedback(.impact(weight: .medium), trigger: isArmed) { _, armed in armed }
    }

    /// Only mostly-horizontal swipes to the left count, so vertical scrolling keeps working.
    private static func offset(for translation: CGSize) -> CGFloat {
        guard translation.width < 0, abs(translation.width) > abs(translation.height) * 1.2 else { return 0 }
        let distance = -translation.width
        // Rubber-band past the threshold.
        return -(distance < threshold ? distance : threshold + (distance - threshold) * 0.3)
    }
}

/// Three bouncing dots shown while the other person is typing.
@available(iOS 18, *)
struct TypingBubble: View {
    var body: some View {
        HStack(spacing: 4) {
            ForEach(0..<3, id: \.self) { index in
                Circle()
                    .fill(.white.opacity(0.85))
                    .frame(width: 7, height: 7)
                    .phaseAnimator([0.0, 1.0]) { content, phase in
                        content
                            .offset(y: -3 * phase)
                            .opacity(0.4 + 0.6 * phase)
                    } animation: { _ in
                        .easeInOut(duration: 0.45).delay(Double(index) * 0.15)
                    }
            }
        }
        .padding(.horizontal, 14)
        .padding(.vertical, 12)
        .background(Color(white: 0.22).gradient, in: .rect(cornerRadius: 18))
        .accessibilityLabel("Typing")
    }
}

/// Messages that were sent on the same calendar day.
@available(iOS 18, *)
struct MessageDay: Identifiable {
    /// Start of the day.
    let id: Date
    var messages: [Message]

    /// Groups messages (already in chronological order) by calendar day.
    static func group(_ messages: [Message], calendar: Calendar = .current) -> [MessageDay] {
        var days: [MessageDay] = []
        for message in messages {
            let day = calendar.startOfDay(for: message.date)
            if days.last?.id == day {
                days[days.count - 1].messages.append(message)
            } else {
                days.append(MessageDay(id: day, messages: [message]))
            }
        }
        return days
    }
}

/// Telegram-style floating date pill: "Today", "Yesterday", weekday, or full date.
@available(iOS 18, *)
struct DateChip: View {
    let date: Date

    var body: some View {
        Text(title)
            .font(.footnote.weight(.semibold))
            .foregroundStyle(.primary)
            .padding(.horizontal, 12)
            .padding(.vertical, 5)
            .chatGlass(in: .capsule)
            .padding(.vertical, 6)
            .frame(maxWidth: .infinity)
            .accessibilityAddTraits(.isHeader)
    }

    private var title: String {
        let calendar = Calendar.current
        // The language chosen in Settings, so weekday and month names match the UI.
        let locale = Locale.autoupdatingCurrent
        if calendar.isDateInToday(date) { return localized("Today") }
        if calendar.isDateInYesterday(date) { return localized("Yesterday") }
        if let days = calendar.dateComponents([.day], from: date, to: .now).day, days < 7 {
            return date.formatted(.dateTime.weekday(.wide).locale(locale))
        }
        if calendar.isDate(date, equalTo: .now, toGranularity: .year) {
            return date.formatted(.dateTime.day().month(.wide).locale(locale))
        }
        return date.formatted(.dateTime.day().month(.wide).year().locale(locale))
    }
}

/// Finds where views are on screen, in window coordinates, at the moment it's asked.
///
/// Each tracked view gets a tiny UIKit view behind it (`FrameAnchor`), and its frame is
/// read from UIKit on demand. Unlike `onGeometryChange`, nothing runs while scrolling,
/// and it works across presentations (a sheet and a full-screen cover share the window).
@available(iOS 18, *)
final class FrameRegistry<ID: Hashable> {
    private var views: [ID: WeakView] = [:]

    private struct WeakView {
        weak var view: UIView?
    }

    func register(_ view: UIView, for id: ID) {
        views[id] = WeakView(view: view)
    }

    /// The view's frame in window coordinates, or `nil` if it isn't on screen.
    func frame(for id: ID) -> CGRect? {
        guard let view = views[id]?.view, let window = view.window else { return nil }
        let frame = view.convert(view.bounds, to: nil)
        return frame.intersects(window.bounds) ? frame : nil
    }
}

/// Invisible UIKit view placed behind a view so a `FrameRegistry` can locate it.
@available(iOS 18, *)
struct FrameAnchor<ID: Hashable>: UIViewRepresentable {
    let id: ID
    let registry: FrameRegistry<ID>

    func makeUIView(context: Context) -> UIView {
        let view = UIView()
        view.isUserInteractionEnabled = false
        registry.register(view, for: id)
        return view
    }

    func updateUIView(_ view: UIView, context: Context) {
        registry.register(view, for: id)
    }
}

// MARK: - Loading placeholders

@available(iOS 18, *)
extension View {
    /// A soft highlight sweeping across the view, for loading placeholders.
    func shimmering(isActive: Bool = true) -> some View {
        modifier(Shimmer(isActive: isActive))
    }
}

@available(iOS 18, *)
private struct Shimmer: ViewModifier {
    var isActive: Bool
    @Environment(\.accessibilityReduceMotion) private var reduceMotion

    func body(content: Content) -> some View {
        if isActive && !reduceMotion {
            content
                .overlay {
                    // -1 … 1 across the view; a fresh cycle every 1.3 s.
                    TimelineView(.animation) { context in
                        let cycle = context.date.timeIntervalSinceReferenceDate.truncatingRemainder(dividingBy: 1.3) / 1.3
                        GeometryReader { proxy in
                            LinearGradient(
                                colors: [.clear, .white.opacity(0.28), .clear],
                                startPoint: .leading,
                                endPoint: .trailing
                            )
                            .frame(width: proxy.size.width * 0.6)
                            // Offsets are mirrored in RTL, so the sweep follows reading direction.
                            .offset(x: (cycle * 1.6 - 0.6) * proxy.size.width)
                        }
                    }
                    .mask(content)
                    .allowsHitTesting(false)
                }
        } else {
            content
        }
    }
}

/// Grey bubble shapes standing in for messages while a chat loads.
@available(iOS 18, *)
struct MessageSkeleton: View {
    /// How many placeholder rows to show.
    var rows = 8
    var showsAvatars = false

    // Width, height and side of each placeholder, repeating.
    private static let shapes: [(width: CGFloat, height: CGFloat, isOutgoing: Bool)] = [
        (190, 38, false), (140, 38, false), (230, 58, true), (120, 38, true),
        (250, 160, false), (170, 38, true), (210, 58, false), (100, 38, true),
    ]

    var body: some View {
        VStack(spacing: 8) {
            ForEach(0..<rows, id: \.self) { index in
                let shape = Self.shapes[index % Self.shapes.count]
                HStack(alignment: .bottom, spacing: 6) {
                    if shape.isOutgoing { Spacer(minLength: 60) }
                    if showsAvatars && !shape.isOutgoing {
                        Circle()
                            .fill(.primary.opacity(0.12))
                            .frame(width: 30, height: 30)
                    }
                    RoundedRectangle(cornerRadius: 18)
                        .fill(.primary.opacity(shape.isOutgoing ? 0.16 : 0.12))
                        .frame(width: shape.width, height: shape.height)
                    if !shape.isOutgoing { Spacer(minLength: 60) }
                }
            }
        }
        .shimmering()
        .accessibilityElement(children: .ignore)
        .accessibilityLabel("Loading messages")
    }
}
