package com.labayhhealthcare.nativechat.chat.effects

import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.graphicsLayer

/**
 * Telegram's delete dissolve, per pixel. The same algorithm and the same numbers as the Metal
 * shader on iOS, so the two platforms dissolve alike.
 *
 * AGSL needs API 33. Below that the caller falls back to the particle cloud, which looks coarser
 * but runs everywhere.
 */
internal object Dust {
  const val DURATION_MS = 600L

  val isSupported: Boolean get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU

  private val source = """
    uniform shader content;
    uniform float progress;
    uniform float2 size;
    // Compose hands this shader device pixels already, so density is 1 here; the uniform exists
    // so the two platforms run the same shader text.
    uniform float density;

    // A cheap per-pixel hash. The dissolve order has to be stable for a given pixel, or the grain
    // crawls between frames instead of sitting still and leaving.
    float dustHash(float2 p) {
      p = fract(p * float2(127.37, 311.7));
      p += dot(p, p + 41.53);
      return fract(p.x * p.y);
    }

    half4 main(float2 position) {
      // No floor(): quantising to cells gave a regular lattice of identical dots, where the real
      // effect is irregular specks.
      float2 cell = position * density;
      float order = dustHash(cell);

      // The dissolve starts at the top edge and sweeps down, which is the direction the real one
      // runs: the top of the bubble is already grain while the bottom is still intact.
      float height = max(size.y, 1.0);
      // 0.70, not 0.38: a weak gradient leaves the bubble's silhouette intact while it fizzes
      // inside. A strong sweep erodes the shape, which is what the real one does.
      float delay = clamp(position.y / height, 0.0, 1.0) * 0.70 *
                    (0.45 + 0.55 * dustHash(cell + 19.0));
      float t = clamp((progress - delay) / max(1.0 - delay, 1e-4), 0.0, 1.0);

      // Past its own threshold the pixel is gone. Randomising per pixel is what makes it grain
      // rather than a wipe.
      if (t >= order) { return half4(0.0); }

      // Each particle gets its own direction and speed, biased upward, so the cloud fans out
      // instead of sliding as a block.
      float angle = dustHash(cell + 3.0) * 6.28318;
      float speed = 12.0 + 54.0 * dustHash(cell + 11.0);
      float2 direction = float2(cos(angle), sin(angle) * 0.55 - 0.85);
      float2 drift = direction * speed * t;
      float2 source = position - drift;
      // Sampling outside the content returns edge-clamped colour rather than nothing, which
      // smears the bubble past its own bounds. Outside it there is simply no particle.
      if (source.x < 0.0 || source.y < 0.0 || source.x > size.x || source.y > size.y) {
        return half4(0.0);
      }
      half4 colour = content.eval(source);

      // A little brighter as it leaves, not white. Telegram's dust reads as sparkle because it
      // sits on a dark wallpaper; taken to white it disappears against a light page.
      half lift = half(min(t * 2.2, 1.0)) * 0.35;
      colour.rgb = mix(colour.rgb, half3(colour.a), lift);
      // Thin the cloud as it spreads, so it reads as dust dispersing not a block vanishing.
      colour *= half(1.0 - t * 0.75);
      return colour;
    }
  """.trimIndent()

  // Only built from `effect`, which is API-guarded; RuntimeShader itself is API 33.
  private val shader by lazy { RuntimeShader(source) }

  @RequiresApi(Build.VERSION_CODES.TIRAMISU)
  internal fun effect(progress: Float, width: Float, height: Float): androidx.compose.ui.graphics.RenderEffect {
    shader.setFloatUniform("progress", progress)
    shader.setFloatUniform("size", width, height)
    shader.setFloatUniform("density", 1f)
    return RenderEffect.createRuntimeShaderEffect(shader, "content").asComposeRenderEffect()
  }
}

/**
 * Dissolves whatever this modifier wraps. [progress] runs 0 to 1; below API 33 it is a no-op and
 * the caller is expected to have taken the particle path.
 */
internal fun Modifier.dust(progress: Float, width: Float, height: Float): Modifier =
  if (!Dust.isSupported) this
  else graphicsLayer { renderEffect = Dust.effect(progress, width, height) }
