package com.aura.liquidglass

import android.graphics.RuntimeShader
import android.os.Build
import androidx.annotation.RequiresApi

/**
 * AGSL RuntimeShader definitions for iOS 27 Liquid Glass rendering:
 * 1) SDF rounded-box & smooth-min (smin) liquid merging
 * 2) Edge-normal UV refraction & RGB chromatic dispersion
 * 3) Tilt + scroll-driven specular rim highlights & adaptive luminance tinting
 */
object LiquidGlassShader {

  /**
   * AGSL shader applied via RenderEffect.createRuntimeShaderEffect(shader, "content")
   * on Android 13+ (API 33+).
   *
   * Samples the underlying captured content (`shader content`) with optical edge
   * refraction, R/G/B dispersion, SDF smooth-minimum merging between a primary
   * capsule and an optional secondary capsule (e.g., MiniPlayer + NavBar),
   * and dynamic specular rim reflections.
   */
  const val LIQUID_GLASS_AGSL: String = """
    uniform shader content;
    uniform float2 uResolution;
    uniform float4 uCapsuleA;      // center.xy, halfSize.xy (px)
    uniform float uRadiusA;        // corner radius A (px)
    uniform float4 uCapsuleB;      // center.xy, halfSize.xy (px)
    uniform float uRadiusB;        // corner radius B (px)
    uniform float uMergeSmoothK;   // smin smoothness factor (px)
    uniform float uRefraction;     // optical edge refraction strength
    uniform float uDispersion;     // chromatic dispersion delta
    uniform float2 uTilt;          // accelerometer/gyro tilt (-1..1)
    uniform float uScrollOffset;   // scroll phase for moving highlights
    uniform float4 uTintColor;     // rgba glass tint
    uniform float uIsDarkBehind;   // 1.0 if dark behind, 0.0 if bright behind

    float sdRoundedBox(float2 p, float2 b, float r) {
        float2 q = abs(p) - b + float2(r);
        return length(max(q, 0.0)) + min(max(q.x, q.y), 0.0) - r;
    }

    // Polynomial smooth minimum for authentic viscous liquid merging
    float smin(float a, float b, float k) {
        if (k <= 0.001) return min(a, b);
        float h = clamp(0.5 + 0.5 * (b - a) / k, 0.0, 1.0);
        return mix(b, a, h) - k * h * (1.0 - h);
    }

    float evalField(float2 fragCoord) {
        float dA = sdRoundedBox(fragCoord - uCapsuleA.xy, uCapsuleA.zw, uRadiusA);
        if (uCapsuleB.z <= 0.5 || uCapsuleB.w <= 0.5) {
            return dA;
        }
        float dB = sdRoundedBox(fragCoord - uCapsuleB.xy, uCapsuleB.zw, uRadiusB);
        return smin(dA, dB, uMergeSmoothK);
    }

    float2 evalNormal(float2 p) {
        const float eps = 1.5;
        float dx = evalField(p + float2(eps, 0.0)) - evalField(p - float2(eps, 0.0));
        float dy = evalField(p + float2(0.0, eps)) - evalField(p - float2(0.0, eps));
        float2 n = float2(dx, dy);
        float len = length(n);
        return len > 0.0001 ? n / len : float2(0.0, -1.0);
    }

    half4 main(float2 fragCoord) {
        float dist = evalField(fragCoord);
        if (dist > 2.0) {
            return content.eval(fragCoord);
        }

        float2 normal = evalNormal(fragCoord);
        // Stronger optical bending near the beveled rim (-28px..0px)
        float edgeZone = smoothstep(-32.0, 0.0, dist);
        float bevel = edgeZone * (1.0 - smoothstep(0.0, 2.0, dist));

        float2 refractOffset = -normal * (uRefraction * bevel);
        float2 dispOffset = normal * (uDispersion * bevel);

        float2 uvR = clamp(fragCoord + refractOffset - dispOffset, float2(0.0), uResolution);
        float2 uvG = clamp(fragCoord + refractOffset, float2(0.0), uResolution);
        float2 uvB = clamp(fragCoord + refractOffset + dispOffset, float2(0.0), uResolution);

        half4 colR = content.eval(uvR);
        half4 colG = content.eval(uvG);
        half4 colB = content.eval(uvB);
        half3 refracted = half3(colR.r, colG.g, colB.b);

        // Adaptive glass tint & contrast preservation
        half3 tint = mix(half3(0.96, 0.97, 1.0), uTintColor.rgb, half(0.65));
        float tintStrength = mix(0.28, 0.42, 1.0 - uIsDarkBehind);
        half3 glassBody = mix(refracted, tint, half(tintStrength * uTintColor.a));

        // Specular rim driven by tilt & scroll offset
        float2 lightDir = normalize(float2(
            uTilt.x * 0.85 + sin(uScrollOffset * 0.008) * 0.35,
            -0.75 + uTilt.y * 0.6
        ));
        float specFactor = pow(max(dot(normal, lightDir), 0.0), 3.0);
        float rimBand = smoothstep(-3.2, -0.4, dist) * (1.0 - smoothstep(-0.4, 1.4, dist));
        float secondaryRim = smoothstep(-2.0, -0.2, dist) * 0.32;

        half3 specColor = mix(half3(1.0, 1.0, 1.0), half3(0.82, 0.90, 1.0), half(0.25));
        glassBody += specColor * half(rimBand * (0.36 + specFactor * 0.64) + secondaryRim * specFactor);

        // Subtle inner caustic sheen
        float caustic = smoothstep(-18.0, -2.0, dist) * max(dot(normal, -lightDir), 0.0);
        glassBody += half3(0.08, 0.09, 0.12) * half(caustic * 0.45);

        float alphaMask = 1.0 - smoothstep(-0.5, 1.5, dist);
        half4 baseSample = content.eval(fragCoord);
        return half4(mix(baseSample.rgb, glassBody, half(alphaMask)), 1.0);
    }
  """

  /**
   * Standalone Liquid Glass overlay shader (draws refractive rim + caustic sheen
   * over an already-blurred Compose layer when backdrop capture is scoped to the container).
   */
  const val LIQUID_GLASS_OVERLAY_AGSL: String = """
    uniform float2 uResolution;
    uniform float4 uCapsuleA;
    uniform float uRadiusA;
    uniform float4 uCapsuleB;
    uniform float uRadiusB;
    uniform float uMergeSmoothK;
    uniform float2 uTilt;
    uniform float uScrollOffset;
    uniform float4 uTintColor;
    uniform float uIsDarkBehind;

    float sdRoundedBox(float2 p, float2 b, float r) {
        float2 q = abs(p) - b + float2(r);
        return length(max(q, 0.0)) + min(max(q.x, q.y), 0.0) - r;
    }

    float smin(float a, float b, float k) {
        if (k <= 0.001) return min(a, b);
        float h = clamp(0.5 + 0.5 * (b - a) / k, 0.0, 1.0);
        return mix(b, a, h) - k * h * (1.0 - h);
    }

    float evalField(float2 fragCoord) {
        float dA = sdRoundedBox(fragCoord - uCapsuleA.xy, uCapsuleA.zw, uRadiusA);
        if (uCapsuleB.z <= 0.5 || uCapsuleB.w <= 0.5) {
            return dA;
        }
        float dB = sdRoundedBox(fragCoord - uCapsuleB.xy, uCapsuleB.zw, uRadiusB);
        return smin(dA, dB, uMergeSmoothK);
    }

    float2 evalNormal(float2 p) {
        const float eps = 1.5;
        float dx = evalField(p + float2(eps, 0.0)) - evalField(p - float2(eps, 0.0));
        float dy = evalField(p + float2(0.0, eps)) - evalField(p - float2(0.0, eps));
        float2 n = float2(dx, dy);
        float len = length(n);
        return len > 0.0001 ? n / len : float2(0.0, -1.0);
    }

    half4 main(float2 fragCoord) {
        float2 uvNorm = fragCoord / max(uResolution, float2(1.0));
        float dist = evalField(fragCoord);
        float alphaMask = 1.0 - smoothstep(-1.0, 1.2, dist);
        if (alphaMask <= 0.001) {
            return half4(0.0);
        }

        float2 normal = evalNormal(fragCoord);
        float2 lightDir = normalize(float2(
            uTilt.x * 0.92 + sin(uScrollOffset * 0.008 + uvNorm.x * 0.18) * 0.32,
            -0.78 + uTilt.y * 0.62
        ));
        float spec = pow(max(dot(normal, lightDir), 0.0), 3.2);
        float rim = smoothstep(-2.4, -0.25, dist) * (1.0 - smoothstep(-0.25, 1.0, dist));
        float fresnel = pow(smoothstep(-16.0, 0.0, dist), 1.85);

        // Crisp chromatic edge refraction tint along bevel rim
        half3 dispTint = half3(
            0.99 + 0.07 * normal.x,
            0.97,
            0.99 - 0.07 * normal.x
        );

        half3 baseTint = uTintColor.rgb;
        float bodyAlpha = mix(0.16, 0.38, 1.0 - uIsDarkBehind) * uTintColor.a;
        float rimAlpha = rim * (0.34 + 0.56 * spec);
        float topSheen = max(0.0, -normal.y) * fresnel * 0.16;

        half3 outRgb = mix(baseTint, dispTint, half(clamp(rim + topSheen * 1.4, 0.0, 1.0)));
        float outAlpha = clamp(bodyAlpha + rimAlpha + topSheen, 0.0, 0.94) * alphaMask;
        return half4(outRgb * outAlpha, outAlpha);
    }
  """

  /**
   * Album-reactive animated Liquid Aurora Mesh AGSL shader:
   * - 4-node Gaussian field + IGN (Interleaved Gradient Noise) dithering to eliminate 8-bit banding
   * - Smoothstep edge vignette + gentle audio RMS breathing without strobing
   */
  const val MESH_GRADIENT_AGSL: String = """
    uniform float2 uResolution;
    uniform float uTime;
    uniform float uEnergy;
    uniform float4 uColor0;
    uniform float4 uColor1;
    uniform float4 uColor2;
    uniform float4 uColor3;
    uniform float uIsDark;

    half4 main(float2 fragCoord) {
        float2 safeRes = max(uResolution, float2(1.0));
        float2 uv = fragCoord / safeRes;
        float t = uTime * 0.22;
        float gentleBreath = 1.0 + clamp(uEnergy, 0.0, 1.0) * 0.085;

        float2 p0 = float2(0.24 + 0.14 * sin(t * 0.90), 0.22 + 0.12 * cos(t * 0.72));
        float2 p1 = float2(0.78 + 0.13 * cos(t * 0.68), 0.28 + 0.14 * sin(t * 0.96));
        float2 p2 = float2(0.26 + 0.15 * cos(t * 0.84), 0.76 + 0.12 * sin(t * 0.64));
        float2 p3 = float2(0.74 + 0.14 * sin(t * 0.78), 0.74 + 0.13 * cos(t * 0.88));

        float w0 = exp(-dot(uv - p0, uv - p0) * (2.1 / gentleBreath));
        float w1 = exp(-dot(uv - p1, uv - p1) * (1.95 / gentleBreath));
        float w2 = exp(-dot(uv - p2, uv - p2) * (2.05 / gentleBreath));
        float w3 = exp(-dot(uv - p3, uv - p3) * (1.90 / gentleBreath));
        float wSum = max(w0 + w1 + w2 + w3, 0.001);

        half3 blended = (
            uColor0.rgb * half(w0) +
            uColor1.rgb * half(w1) +
            uColor2.rgb * half(w2) +
            uColor3.rgb * half(w3)
        ) / half(wSum);

        half3 anchor = uIsDark > 0.5 ? half3(0.030, 0.034, 0.052) : half3(0.95, 0.96, 0.985);
        float mixAmt = uIsDark > 0.5 ? (0.76 + 0.04 * clamp(uEnergy, 0.0, 1.0)) : 0.44;
        half3 col = mix(anchor, blended, half(mixAmt));

        // Smoothstep edge vignette
        float edgeDist = distance(uv, float2(0.5, 0.48));
        float vignette = smoothstep(0.32, 0.94, edgeDist);
        col = uIsDark > 0.5
            ? col * half(1.0 - vignette * 0.34)
            : mix(col, half3(0.98, 0.985, 1.0), half(vignette * 0.18));

        // Interleaved Gradient Noise (IGN) dithering removes 8-bit color banding
        float ign = fract(52.9829189 * fract(0.06711056 * fragCoord.x + 0.00583715 * fragCoord.y));
        col += half3((ign - 0.5) / 255.0 * 1.35);

        return half4(clamp(col, half3(0.0), half3(1.0)), 1.0);
    }
  """

  @RequiresApi(Build.VERSION_CODES.TIRAMISU)
  fun createLiquidGlassOverlayShader(): RuntimeShader? =
    runCatching { RuntimeShader(LIQUID_GLASS_OVERLAY_AGSL) }.getOrNull()

  @RequiresApi(Build.VERSION_CODES.TIRAMISU)
  fun createLiquidGlassContentShader(): RuntimeShader? =
    runCatching { RuntimeShader(LIQUID_GLASS_AGSL) }.getOrNull()

  @RequiresApi(Build.VERSION_CODES.TIRAMISU)
  fun createMeshGradientShader(): RuntimeShader? =
    runCatching { RuntimeShader(MESH_GRADIENT_AGSL) }.getOrNull()
}
