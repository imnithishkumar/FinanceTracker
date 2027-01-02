// app/src/main/java/com/nerdants/financetracker/ui/design/DreamShaders.kt
package com.nerdants.financetracker.ui.design

import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import android.graphics.Shader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.asComposeRenderEffect

/**
 * The two halves of the launch effect, for Android 13+. Both share [COMMON], so the colours clear exactly where the app
 * comes into focus: from the middle outwards, with an uneven, liquid edge.
 */
private const val COMMON = """
uniform float2 size;
uniform float time;      // seconds
uniform float reveal;    // 0 = only colours, 1 = only the app

float hash(float2 p) {
    float3 q = fract(float3(p.x, p.y, p.x) * 0.1031);
    q += dot(q, q.yzx + 33.33);
    return fract((q.x + q.y) * q.z);
}
float noise(float2 p) {
    float2 i = floor(p); float2 f = fract(p); f = f * f * (3.0 - 2.0 * f);
    return mix(mix(hash(i), hash(i + float2(1, 0)), f.x), mix(hash(i + float2(0, 1)), hash(i + float2(1, 1)), f.x), f.y);
}
float clearness(float2 xy, float reveal) {
    float m = max(size.x, size.y);
    float late = noise(xy / m * 7.0 + time * 0.4) * 0.35 + length((xy - size * 0.5) / m) * 0.55;
    return smoothstep(0.0, 1.0, (reveal * 1.4 - late) / 0.6);
}
"""

private const val COLOURS = COMMON + """
uniform float grid;      // px
uniform float bloom;     // 0 = the plain colour of the splash screen
uniform float unit;      // px per unit of the logo drawing, which is 108 wide
layout(color) uniform half4 base;
layout(color) uniform half4 deep;
layout(color) uniform half4 bright;
layout(color) uniform half4 accent;
layout(color) uniform half4 violet;

float line(float2 p, float2 a, float2 b) {
    float2 d = b - a;
    return length(p - a - d * clamp(dot(p - a, d) / dot(d, d), 0.0, 1.0));
}
// The FT monogram of ic_launcher_foreground: x = the glass F, y = the T.
float2 logo(float2 p) {
    float f = min(line(p, float2(35, 76), float2(35, 44)), min(line(p, float2(35, 44), float2(50, 44)), line(p, float2(35, 59), float2(46, 59))));
    float t = min(line(p, float2(50, 33), float2(76, 33)), line(p, float2(63, 33), float2(63, 76)));
    return 1.0 - smoothstep(float2(4.35), float2(5.15), float2(f, t));
}

half4 main(float2 xy) {
    float left = 1.0 - clearness(xy, min(1.0, reveal * 1.45));     // gone first, so the bent app can be seen
    if (left <= 0.001) return half4(0.0);
    float m = max(size.x, size.y);
    float2 grain = float2(hash(xy), hash(xy + 71.7)) - 0.5;
    // Everything is seen through moving, grainy glass.
    float2 bend = float2(noise(xy / m * 9.0 + time * 0.8), noise(xy / m * 9.0 + 31.0 - time * 0.7)) - 0.5;
    float rough = smoothstep(0.35, 0.75, noise(xy / m * 4.0 - time * 0.5));
    float2 p = (xy / m + bloom * (bend * 0.16 + grain * 0.07 * rough)) * 3.3;
    float2 q = float2(noise(p * 1.2 + time * 0.55), noise(p * 1.2 + 5.2 - time * 0.45));
    float a = noise(p * 1.1 + q * 2.6 + time * 0.30);
    float b = noise(p * 0.9 - q * 2.2 + 9.1 - time * 0.25);
    float3 c = mix(float3(deep.rgb), float3(base.rgb), smoothstep(0.15, 0.55, a));
    c = mix(c, float3(bright.rgb), smoothstep(0.45, 0.85, b));
    c = mix(c, float3(accent.rgb), 0.8 * smoothstep(0.50, 0.80, q.x));
    c = mix(c, float3(violet.rgb), 0.7 * smoothstep(0.48, 0.80, q.y));
    c += 0.16 * smoothstep(0.55, 0.95, a * b * 2.0);

    // Grain: a fine grid of points that light up in drifting waves.
    float2 cell = floor(xy / grid);
    float point = 1.0 - smoothstep(0.16, 0.34, length(fract(xy / grid) - 0.5));
    float twinkle = 0.5 + 0.5 * sin(time * 5.0 + hash(cell) * 6.283);
    c += 0.5 * point * twinkle * twinkle * smoothstep(0.45, 0.75, noise(p * 2.2 - q + time * 0.9));

    c = clamp(mix(float3(base.rgb), c, bloom), 0.0, 1.0);

    // The logo melts and forms again, each part in its own time, until it dissolves into the app.
    float2 at = (xy - size * 0.5) / unit + 54.0;
    float seen = 1.0 - smoothstep(0.0, 0.45, reveal);
    if (seen > 0.0 && max(abs(at.x - 54.0), abs(at.y - 54.0)) < 44.0) {
        float2 w = float2(noise(at * 0.075 + time * 1.1), noise(at * 0.075 + 40.0 - time * 1.0)) - 0.5;
        float melt = smoothstep(0.0, 0.5, time) * (0.25 + 0.75 * smoothstep(0.30, 0.75, noise(at * 0.03 + time * 0.9))) + reveal * 2.5;
        float2 o = w * 18.0 * melt + grain * 5.0 * melt * melt;
        float2 lr = logo(at + o * 0.88); float2 lg = logo(at + o); float2 lb = logo(at + o * 1.12);
        c = mix(c, float3(1.0), float3(lr.x, lg.x, lb.x) * 0.6 * seen);
        c = mix(c, float3(1.0), float3(lr.y, lg.y, lb.y) * seen);
    }
    return half4(half3(c * left), half(left));
}
"""

private const val DISTORT = COMMON + """
uniform shader content;

half4 main(float2 xy) {
    float k = 1.0 - clearness(xy, reveal);
    if (k <= 0.001) return content.eval(xy);
    float m = max(size.x, size.y);
    float2 p = xy / m * 6.0;
    float2 wave = float2(noise(p + time * 0.9), noise(p + 17.0 - time * 0.8)) - 0.5;
    float2 grain = float2(hash(xy), hash(xy + 71.7)) - 0.5;
    float2 o = wave * k * k * 0.26 * m + grain * k * 0.05 * m;
    // Red, green and blue bend by slightly different amounts, like light in thick glass.
    half4 r = content.eval(clamp(xy + o * 0.90, float2(0), size - 1.0));
    half4 g = content.eval(clamp(xy + o, float2(0), size - 1.0));
    half4 b = content.eval(clamp(xy + o * 1.10, float2(0), size - 1.0));
    return half4(r.r, g.g, b.b, max(r.a, max(g.a, b.a)));
}
"""

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
internal class DreamShaders {
    private val colours = RuntimeShader(COLOURS)
    private val distort = RuntimeShader(DISTORT)

    private fun RuntimeShader.common(size: Size, time: Float, reveal: Float) = apply {
        setFloatUniform("size", size.width, size.height)
        setFloatUniform("time", time)
        setFloatUniform("reveal", reveal)
    }

    fun colours(size: Size, time: Float, reveal: Float, bloom: Float, dp: Float, base: Int, accent: Int): Shader {
        colours.common(size, time, reveal)
        colours.setFloatUniform("grid", 5 * dp)
        colours.setFloatUniform("unit", 288 * dp / 108 * 0.84f)     // as large as on the splash screen
        colours.setFloatUniform("bloom", bloom)
        colours.setColorUniform("base", base)
        colours.setColorUniform("deep", 0xFF063F7C.toInt())
        colours.setColorUniform("bright", 0xFF2CC4DC.toInt())
        colours.setColorUniform("violet", 0xFF8B7CF8.toInt())
        colours.setColorUniform("accent", accent)
        return colours
    }

    fun distort(size: Size, time: Float, reveal: Float) =
        RenderEffect.createRuntimeShaderEffect(distort.common(size, time, reveal), "content").asComposeRenderEffect()
}
