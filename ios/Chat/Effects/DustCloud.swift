import SwiftUI

/// One deleted bubble's picture, dissolving above the thread.
///
/// It lives on the screen rather than in the list so the row can be removed immediately: the
/// thread closes the gap while the dust is still in the air, as the real one does.
struct DustCloud: Identifiable {
  let id: String
  let image: CGImage
  /// Where the bubble was, in the screen's coordinate space.
  let frame: CGRect
  let start: Date
  /// Built once for the pre-iOS-17 path; empty when the shader is doing the work.
  let particles: [DustParticle]
}

struct DustCloudsView: View {
  let clouds: [DustCloud]
  let duration: TimeInterval

  var body: some View {
    ZStack(alignment: .topLeading) {
      ForEach(clouds) { cloud in
        content(for: cloud)
          .frame(width: cloud.frame.width, height: cloud.frame.height)
          .position(x: cloud.frame.midX, y: cloud.frame.midY)
      }
    }
    .allowsHitTesting(false)
  }

  @ViewBuilder
  private func content(for cloud: DustCloud) -> some View {
    if #available(iOS 17.0, *), let shader = Dust.shader {
      TimelineView(.animation) { timeline in
        let progress = min(timeline.date.timeIntervalSince(cloud.start) / duration, 1)
        picture(cloud)
          .layerEffect(
            shader(.float(progress), .float2(cloud.frame.size), .float(UIScreen.main.scale)),
            // Room for the particles to rise out of the bubble's own box.
            maxSampleOffset: CGSize(width: 30, height: 90))
      }
    } else {
      DustView(
        particles: cloud.particles,
        cell: Dust.cell(for: cloud.frame.size),
        start: cloud.start,
        duration: duration)
    }
  }

  private func picture(_ cloud: DustCloud) -> some View {
    Image(decorative: cloud.image, scale: UIScreen.main.scale)
      .resizable()
      .frame(width: cloud.frame.width, height: cloud.frame.height)
  }
}
