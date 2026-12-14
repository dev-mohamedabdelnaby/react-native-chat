import SwiftUI

/// Telegram-style "listening" animation: soft organic blobs that keep wobbling while
/// you're silent and swell and ripple with your voice, around a solid core circle.
@available(iOS 18, *)
struct VoiceBlobView: View {
    /// Current input level in 0...1.
    var level: CGFloat
    var color: Color = Color(red: 0.58, green: 0.3, blue: 0.98)
    var showsCore = true

    @State private var smoother = LevelSmoother()

    var body: some View {
        TimelineView(.animation) { timeline in
            let time = timeline.date.timeIntervalSinceReferenceDate
            Canvas { context, size in
                let level = smoother.next(towards: level)
                let center = CGPoint(x: size.width / 2, y: size.height / 2)
                let unit = min(size.width, size.height) / 150

                // Big soft blob: reacts the most.
                context.fill(
                    Self.blob(
                        center: center,
                        radius: 46 * unit * (1 + level * 0.55),
                        wobble: 0.06 + level * 0.12,
                        time: time,
                        seed: 0
                    ),
                    with: .color(color.opacity(0.22))
                )
                // Middle blob: calmer and turning the other way.
                context.fill(
                    Self.blob(
                        center: center,
                        radius: 40 * unit * (1 + level * 0.32),
                        wobble: 0.045 + level * 0.08,
                        time: -time * 1.2,
                        seed: 2.4
                    ),
                    with: .color(color.opacity(0.35))
                )

                if showsCore {
                    let radius = 33 * unit * (1 + level * 0.08)
                    context.fill(
                        Path(ellipseIn: CGRect(
                            x: center.x - radius,
                            y: center.y - radius,
                            width: radius * 2,
                            height: radius * 2
                        )),
                        with: .linearGradient(
                            Gradient(colors: [color.mix(with: .white, by: 0.2), color]),
                            startPoint: CGPoint(x: center.x - radius, y: center.y - radius),
                            endPoint: CGPoint(x: center.x + radius, y: center.y + radius)
                        )
                    )
                }
            }
        }
    }

    /// A closed wobbly circle made of a few sine waves travelling around it.
    private static func blob(center: CGPoint, radius: CGFloat, wobble: CGFloat, time: Double, seed: Double) -> Path {
        var path = Path()
        let steps = 96
        for step in 0...steps {
            let angle = Double(step) / Double(steps) * 2 * .pi
            let wave = sin(3 * angle + time * 1.7 + seed) * 0.5
                + sin(5 * angle - time * 2.3 + seed * 1.3) * 0.3
                + sin(2 * angle + time * 1.1 + seed * 0.7) * 0.2
            let distance = radius * (1 + wobble * CGFloat(wave))
            let point = CGPoint(
                x: center.x + distance * CGFloat(cos(angle)),
                y: center.y + distance * CGFloat(sin(angle))
            )
            if step == 0 {
                path.move(to: point)
            } else {
                path.addLine(to: point)
            }
        }
        path.closeSubpath()
        return path
    }
}

/// Smooths the raw level per frame: rises quickly when you speak and falls slowly,
/// which is what makes the blob feel like it's listening.
@available(iOS 18, *)
private final class LevelSmoother {
    private var value: CGFloat = 0

    func next(towards target: CGFloat) -> CGFloat {
        let factor: CGFloat = target > value ? 0.3 : 0.06
        value += (target - value) * factor
        return value
    }
}

