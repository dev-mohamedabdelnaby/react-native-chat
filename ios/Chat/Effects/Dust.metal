#include <metal_stdlib>
#include <SwiftUI/SwiftUI_Metal.h>

using namespace metal;

// A cheap per-pixel hash. The dissolve order has to be stable for a given pixel, or the grain
// crawls between frames instead of sitting still and leaving.
static float dustHash(float2 p) {
  p = fract(p * float2(127.37, 311.7));
  p += dot(p, p + 41.53);
  return fract(p.x * p.y);
}

/// Telegram's delete dissolve, per pixel.
///
/// `progress` runs 0 to 1. Each pixel gets its own threshold and its own small drift, so the
/// bubble turns to bright static roughly in place rather than sliding away as a sheet. Measured
/// against the real thing: the particles are one to two pixels, they brighten almost to white as
/// they go, and they barely travel.
[[stitchable]] half4 dust(float2 position, SwiftUI::Layer layer, float progress, float2 size, float density) {
  // No floor(): quantising to cells gave a regular lattice of identical dots, where the real
  // effect is irregular specks. `density` puts the hash in device pixels, so neighbouring pixels
  // get unrelated values; a pixel's own value is stable across frames because the row does not
  // move while it dissolves.
  float2 cell = position * density;
  float order = dustHash(cell);

  // The dissolve starts at the top edge and sweeps down, which is the direction the real one
  // runs: the top of the bubble is already grain while the bottom is still intact.
  float height = max(size.y, 1.0);
  // 0.70, not 0.38: with a weak gradient every pixel leaves at roughly the same time and the
  // bubble keeps its rectangular silhouette while fizzing inside it. A strong sweep makes the
  // shape erode, which is what the real one does.
  float delay = clamp(position.y / height, 0.0, 1.0) * 0.70 * (0.45 + 0.55 * dustHash(cell + 19.0));
  float t = clamp((progress - delay) / max(1.0 - delay, 1e-4), 0.0, 1.0);

  // Past its own threshold the pixel is gone. Randomising per pixel is what makes it grain
  // rather than a wipe.
  if (t >= order) {
    return half4(0.0);
  }

  // Barely any travel. Pushing the particles further made the bubble smear into a vertical
  // gradient instead of breaking into specks: in the reference the dust comes apart roughly
  // where the message was, it does not fly away.
  float2 drift = float2((dustHash(cell + 7.0) - 0.5) * 9.0, -11.0 * t - 5.0 * t * t);
  float2 source = position - drift;
  // maxSampleOffset widens the area the shader is asked to fill, and sampling outside the layer
  // returns edge-clamped colour rather than nothing -- which smeared the bubble downwards past
  // its own bounds. Outside the layer there is simply no particle.
  if (source.x < 0.0 || source.y < 0.0 || source.x > size.x || source.y > size.y) {
    return half4(0.0);
  }
  half4 colour = layer.sample(source);

  // A little brighter as it leaves, not white. Telegram's dust reads as sparkle because it sits
  // on a dark wallpaper; taken to white it disappears against a light page and the bubble just
  // looks like it is fading. Keeping most of the pixel's own colour works on either background.
  half lift = half(min(t * 2.2, 1.0)) * 0.35h;
  colour.rgb = mix(colour.rgb, half3(colour.a), lift);
  return colour;
}
