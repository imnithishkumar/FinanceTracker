// app/src/main/java/com/nerdants/financetracker/ui/design/LiquidLens.kt
package com.nerdants.financetracker.ui.design

import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import android.graphics.Shader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.unit.Dp

/** Blur needs Android 12, bending light at the edge needs Android 13. Older phones get plain frosted glass. */
private val CAN_BLUR = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
private val CAN_BEND = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU

/** What scrolls behind a piece of floating glass, recorded so the glass can show it bent and blurred. */
@Stable
class GlassBackdrop internal constructor(internal val layer: GraphicsLayer) {
    internal var origin by mutableStateOf(Offset.Zero)
    /** Changes whenever the recorded content moved, so the glass redraws exactly then. */
    internal var version by mutableIntStateOf(0)
}

val LocalGlassBackdrop = staticCompositionLocalOf<GlassBackdrop?> { null }

@Composable
fun rememberGlassBackdrop(): GlassBackdrop {
    val layer = rememberGraphicsLayer()
    return remember(layer) { GlassBackdrop(layer) }
}

/** Marks the content that floating glass shows. The glass itself must be outside of it. */
@Composable
fun Modifier.glassSource(backdrop: GlassBackdrop): Modifier {
    if (!CAN_BLUR) return this
    val colors = AppDesign.colors
    val window = LocalWindowSize.current
    val scrolled = remember(backdrop) {
        object : NestedScrollConnection {
            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                if (consumed != Offset.Zero) backdrop.version++
                return Offset.Zero
            }
        }
    }
    return this.nestedScroll(scrolled)
        .onGloballyPositioned { backdrop.origin = it.positionInRoot() }
        .drawWithContent {
            val content = this
            backdrop.layer.record {
                // The lights are drawn by the window, behind this content: repeat them, or the glass would show black.
                translate(-backdrop.origin.x, -backdrop.origin.y) { drawLights(colors, window) }
                content.drawContent()
            }
            drawLayer(backdrop.layer)
        }
}

/** Shows [LocalGlassBackdrop] through a lens with round edges: blurred in the middle, bent near the rim. */
@Composable
internal fun Modifier.refract(corner: Dp, blur: Dp, rim: Dp): Modifier {
    val backdrop = LocalGlassBackdrop.current
    if (!CAN_BLUR || backdrop == null) return this
    val lens = rememberGraphicsLayer()
    var position by remember { mutableStateOf(Offset.Zero) }
    return this.onGloballyPositioned { position = it.positionInRoot() }
        .drawWithCache {
            val radius = minOf(corner.toPx(), size.minDimension / 2)
            lens.renderEffect = lensEffect(size.width, size.height, radius, blur.toPx(), rim.toPx())
            lens.clip = true
            onDrawBehind {
                backdrop.version                                    // read: redraw when the content has scrolled
                lens.record { translate(backdrop.origin.x - position.x, backdrop.origin.y - position.y) { drawLayer(backdrop.layer) } }
                drawLayer(lens)
            }
        }
}

private fun lensEffect(w: Float, h: Float, radius: Float, blur: Float, rim: Float): androidx.compose.ui.graphics.RenderEffect? = when {
    w < 1f || h < 1f -> null
    CAN_BEND -> Lens.effect(w, h, radius, blur, rim).asComposeRenderEffect()
    CAN_BLUR -> RenderEffect.createBlurEffect(blur, blur, Shader.TileMode.CLAMP).asComposeRenderEffect()
    else -> null
}

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private object Lens {
    /**
     * Distance to the rounded edge decides how far a point looks inwards: nothing in the middle, more and more towards
     * the rim, like the curved edge of a drop. Red and blue bend slightly differently, which gives the thin colour fringe.
     */
    private const val CODE = """
        uniform shader content;
        uniform float2 size;
        uniform float radius;
        uniform float rim;

        half4 main(float2 p) {
            float2 c = p - size * 0.5;
            float2 q = abs(c) - (size * 0.5 - radius);
            float d = length(max(q, 0.0)) + min(max(q.x, q.y), 0.0) - radius;
            float t = clamp(1.0 + d / rim, 0.0, 1.0);
            if (t <= 0.0) return content.eval(p);
            float2 n = (q.x > 0.0 && q.y > 0.0) ? normalize(q) : (q.x > q.y ? float2(1.0, 0.0) : float2(0.0, 1.0));
            n *= float2(c.x < 0.0 ? -1.0 : 1.0, c.y < 0.0 ? -1.0 : 1.0);
            float2 bend = n * (1.0 - sqrt(1.0 - t * t)) * rim * 1.6;
            half4 mid = content.eval(p - bend);
            return half4(content.eval(p - bend * 1.08).r, mid.g, content.eval(p - bend * 0.92).b, mid.a);
        }
    """

    fun effect(w: Float, h: Float, radius: Float, blur: Float, rim: Float): RenderEffect {
        val shader = RuntimeShader(CODE).apply {
            setFloatUniform("size", w, h); setFloatUniform("radius", radius); setFloatUniform("rim", rim)
        }
        return RenderEffect.createChainEffect(
            RenderEffect.createRuntimeShaderEffect(shader, "content"),
            RenderEffect.createBlurEffect(blur, blur, Shader.TileMode.CLAMP)
        )
    }
}
