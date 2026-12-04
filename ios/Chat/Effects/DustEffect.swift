import SwiftUI

/// Telegram's delete animation: the bubble turns to dust that drifts up and fades.
///
/// How it works, and why not a shader. The bubble is snapshotted once, downsampled to a grid of
/// average colours, and each cell is drawn as one particle in a `Canvas`. A Metal `layerEffect`
/// would give per-pixel grain, but it needs iOS 17 and a `.metal` file shipped in the pod's
/// bundle; AGSL on Android needs API 33. The grid runs everywhere this library runs, with one
/// implementation and one set of numbers shared by both platforms.
///
/// shortcut: particles are a fixed grid, so a very large bubble makes a lot of them. CELL is sized
/// so a full-width photo bubble stays near 2k particles; raise it if a long thread ever drops
/// frames during a multi-delete.
enum Dust {
  // 1.1s: measured against the reference recording, where the grain stays visible for about a
  // second. At 0.85 ours was gone in 0.47s and read as a flicker rather than a dissolve.
  static let duration: TimeInterval = 1.1
  /// How much of the run one particle can be held back, so the cloud thins out instead of moving
  /// as a single sheet. Particle fallback only; the shader has its own delay term.
  static let maxDelay = 0.42

  /// The Metal dissolve, when this OS and this build have it.
  ///
  /// iOS 17+ only (`layerEffect`). If the library is linked statically, `Bundle(for:)` returns the
  /// app bundle rather than the one holding `default.metallib`, so the bundle is found by looking
  /// for the metallib itself. Getting this wrong is silent -- the particle fallback just runs
  /// instead -- so it is resolved once and asserted in tests.
  @available(iOS 17.0, *)
  static var shader: ShaderFunction? {
    shaderBundle.map { ShaderLibrary.bundle($0).dust }
  }

  /// The bundle that actually contains the compiled shader, or nil if it was not shipped.
  ///
  /// Statically linked, `Bundle(for:)` is the app bundle and the shader lives in the pod's
  /// resource bundle inside it; linked dynamically, it is the framework itself.
  static let shaderBundle: Bundle? = {
    let own = Bundle(for: ChatScreenHost.self)
    let nested = own.url(forResource: "ReactNativeChat", withExtension: "bundle")
      .flatMap(Bundle.init(url:))
    let found = [own, nested].compactMap { $0 }
      .first { $0.url(forResource: "default", withExtension: "metallib") != nil }
    #if DEBUG
    if found == nil {
      // Silent otherwise: the delete would just look coarser, with nothing to point at.
      print("[native-chat] dust shader not found; falling back to particles")
    }
    #endif
    return found
  }()

  /// The finest grain worth drawing, and the most particles one bubble may cost.
  private static let finest: CGFloat = 2.5
  private static let budget: CGFloat = 4600

  /// Particle size for a bubble: as fine as `finest`, coarsened only once a bubble is big enough
  /// that the budget would otherwise be blown. A short text bubble gets real grain; a full photo
  /// stays affordable.
  static func cell(for size: CGSize) -> CGFloat {
    max(finest, (size.width * size.height / budget).squareRoot())
  }
}

/// One particle: where it starts, what colour it is, and where it drifts.
struct DustParticle {
  let origin: CGPoint
  let color: Color
  let drift: CGVector
  let delay: Double
  /// A multiplier on the cell size, so the grain is not a regular lattice.
  let size: CGFloat
}

extension DustParticle {
  /// Builds the cloud from a snapshot. Fully transparent cells are skipped, so the particles take
  /// the bubble's shape rather than its bounding box.
  static func cloud(from image: CGImage, size: CGSize) -> [DustParticle] {
    let cell = Dust.cell(for: size)
    let columns = max(1, Int(size.width / cell))
    let rows = max(1, Int(size.height / cell))

    var pixels = [UInt8](repeating: 0, count: columns * rows * 4)
    guard let context = CGContext(
      data: &pixels,
      width: columns, height: rows,
      bitsPerComponent: 8, bytesPerRow: columns * 4,
      space: CGColorSpaceCreateDeviceRGB(),
      bitmapInfo: CGImageAlphaInfo.premultipliedLast.rawValue)
    else { return [] }

    // Downsampling with interpolation gives each cell the average colour under it.
    context.interpolationQuality = .medium
    context.draw(image, in: CGRect(x: 0, y: 0, width: columns, height: rows))

    var particles: [DustParticle] = []
    particles.reserveCapacity(columns * rows)
    var generator = SplitMix64(seed: 0x9E3779B97F4A7C15)

    for row in 0..<rows {
      for column in 0..<columns {
        let index = (row * columns + column) * 4
        let alpha = CGFloat(pixels[index + 3]) / 255
        guard alpha > 0.04 else { continue }

        // Premultiplied: undo it so a dark edge pixel is not drawn black.
        let red = CGFloat(pixels[index]) / 255 / alpha
        let green = CGFloat(pixels[index + 1]) / 255 / alpha
        let blue = CGFloat(pixels[index + 2]) / 255 / alpha

        let across = CGFloat(generator.next(in: -26...26))
        let up = CGFloat(generator.next(in: -74 ... -22))
        // Particles nearer the top leave first: the bubble thins from the top down, as Telegram's does.
        let delay = Dust.maxDelay * (Double(row) / Double(max(rows - 1, 1))) * generator.next(in: 0.55...1)

        particles.append(DustParticle(
          origin: CGPoint(x: (CGFloat(column) + 0.5) * cell, y: (CGFloat(row) + 0.5) * cell),
          color: Color(red: min(red, 1), green: min(green, 1), blue: min(blue, 1)).opacity(Double(alpha)),
          drift: CGVector(dx: across, dy: up),
          delay: delay,
          size: CGFloat(generator.next(in: 0.6...1.25))))
      }
    }
    return particles
  }
}

/// Draws the cloud, clocked by `TimelineView`.
///
/// Driven by a start date rather than an animated `Double`: `withAnimation` interpolates a view's
/// animatable attributes, and a `Canvas` whose closure reads a plain state value is not guaranteed
/// to be re-invoked every frame. A timeline makes the redraws explicit.
struct DustView: View {
  let particles: [DustParticle]
  let cell: CGFloat
  let start: Date

  var body: some View {
    TimelineView(.animation) { timeline in
      let elapsed = timeline.date.timeIntervalSince(start)
      let progress = min(max(elapsed / Dust.duration, 0), 1)
      Canvas(opaque: false, rendersAsynchronously: false) { context, _ in
        for particle in particles {
          let span = max(0.0001, 1 - particle.delay)
          let t = min(max((progress - particle.delay) / span, 0), 1)
          let eased = t * t
          let x = particle.origin.x + particle.drift.dx * eased
          // Up first, then a little gravity, so the cloud lifts and falls away rather than sliding.
          let y = particle.origin.y + particle.drift.dy * t + 42 * eased
          // Ellipses, not rectangles: square particles read as blocks rather than dust.
          context.fill(
            Path(ellipseIn: rect(at: CGPoint(x: x, y: y), scale: (1 - 0.35 * t) * particle.size)),
            with: .color(particle.color.opacity(1 - t)))
        }
      }
    }
    .allowsHitTesting(false)
  }

  private func rect(at point: CGPoint, scale: CGFloat) -> CGRect {
    let side = cell * scale
    return CGRect(x: point.x - side / 2, y: point.y - side / 2, width: side, height: side)
  }
}

/// A small deterministic generator: the same bubble dusts the same way every time, which makes
/// the animation reproducible when comparing against a reference recording.
struct SplitMix64 {
  private var state: UInt64

  init(seed: UInt64) { state = seed }

  mutating func next() -> UInt64 {
    state &+= 0x9E3779B97F4A7C15
    var z = state
    z = (z ^ (z >> 30)) &* 0xBF58476D1CE4E5B9
    z = (z ^ (z >> 27)) &* 0x94D049BB133111EB
    return z ^ (z >> 31)
  }

  mutating func next(in range: ClosedRange<Double>) -> Double {
    let unit = Double(next() >> 11) * (1.0 / 9007199254740992.0)
    return range.lowerBound + unit * (range.upperBound - range.lowerBound)
  }

}
