#include <metal_stdlib>
using namespace metal;

// Must match `DustUniforms` in DustEffect.swift.
struct DustUniforms {
    float2 viewSize;      // Size of the Metal view, in points.
    float2 contentOrigin; // Top-left of the bubble inside the view, in points.
    float2 contentSize;   // Size of the bubble, in points.
    float cellSize;       // Side of one particle, in points.
    uint columns;         // Number of particle columns.
    float time;           // Seconds since the effect started.
    float pixelScale;     // Pixels per point.
    float sweepDuration;  // Time for the dissolve front to travel from bottom to top.
};

struct DustVertexOut {
    float4 position [[position]];
    float pointSize [[point_size]];
    float2 uvOrigin;
    float2 uvSize;
    float alpha;
};

// Cheap integer hash -> [0, 1].
static float dustHash(uint n) {
    n = (n << 13U) ^ n;
    n = n * (n * n * 15731U + 789221U) + 1376312589U;
    return float(n & 0x7fffffffU) / float(0x7fffffff);
}

// One vertex per particle; each particle is a point sprite that carries
// its own small piece of the bubble's snapshot texture.
vertex DustVertexOut dustVertex(uint vid [[vertex_id]],
                                constant DustUniforms &u [[buffer(0)]]) {
    DustVertexOut out;

    uint column = vid % u.columns;
    uint row = vid / u.columns;
    float2 cellOrigin = float2(column, row) * u.cellSize;
    float2 center = cellOrigin + u.cellSize * 0.5;
    float2 normalized = center / u.contentSize;

    float r1 = dustHash(vid * 4u + 1u);
    float r2 = dustHash(vid * 4u + 2u);
    float r3 = dustHash(vid * 4u + 3u);
    float r4 = dustHash(vid * 4u + 4u);

    // The dissolve front sweeps from the bottom of the bubble to the top,
    // with a little jitter so the edge looks grainy instead of a hard line.
    float delay = (1.0 - normalized.y) * u.sweepDuration + r1 * 0.08;
    float lifetime = 0.75 + r2 * 0.85;
    float t = max(u.time - delay, 0.0);

    // Each grain flies off in its own random direction (no shared wind), so the
    // image breaks into speckles in place instead of blowing away as a cloud.
    float angle = r3 * 6.2831853;
    float speed = 20.0 + r4 * 45.0;
    float2 velocity = float2(cos(angle), sin(angle)) * speed + float2(0.0, -8.0);

    // Velocity ramps up linearly over the first `ramp` seconds; this is the
    // integral of that ramp, so neighbours separate gradually.
    const float ramp = 0.12;
    float travel = t < ramp ? t * t / (2.0 * ramp) : t - ramp * 0.5;
    float2 position = center + velocity * travel;

    float2 p = u.contentOrigin + position;
    float2 ndc = float2(p.x / u.viewSize.x * 2.0 - 1.0, 1.0 - p.y / u.viewSize.y * 2.0);

    // Grains stay fully opaque and only fade during the last moments of their
    // own lifetime. Since lifetimes differ, neighbours vanish at different times,
    // which gives the sparkly look.
    float remaining = lifetime - t;
    float alpha = clamp(remaining / 0.4, 0.0, 1.0);

    bool started = t > 0.0;
    // Intact particles are slightly oversized so no seams show between them.
    float extra = started ? 0.0 : 0.5;

    out.position = remaining <= 0.0 ? float4(2.0, 2.0, 0.0, 1.0) : float4(ndc, 0.0, 1.0);
    out.pointSize = max(1.0, u.cellSize * u.pixelScale * mix(0.6, 1.0, alpha) + extra);
    out.uvOrigin = cellOrigin / u.contentSize;
    out.uvSize = float2(u.cellSize) / u.contentSize;
    out.alpha = alpha;
    return out;
}

fragment float4 dustFragment(DustVertexOut in [[stage_in]],
                             float2 pointCoord [[point_coord]],
                             texture2d<float> snapshot [[texture(0)]]) {
    constexpr sampler s(address::clamp_to_zero, filter::linear);
    // Texture is premultiplied, so scaling by alpha fades the whole color.
    float4 color = snapshot.sample(s, in.uvOrigin + pointCoord * in.uvSize);
    return color * in.alpha;
}
