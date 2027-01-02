// app/src/main/java/com/nerdants/financetracker/ui/design/Glass.kt
package com.nerdants.financetracker.ui.design

import android.os.Build
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Bright where light enters (top left), quiet along the sides, bright again where it leaves (bottom right). */
private fun rim(c: AppColors) = Brush.linearGradient(listOf(c.rimBright, c.rimDim, c.rimDim, c.rimLow))

/**
 * A sheet of glass lying on the lights: cards, chips, round buttons. The lights are already soft, so this glass needs no
 * blur of its own, and a long list stays smooth on slow phones. [tint] colours it (income, expense, warning).
 */
@Composable
fun Modifier.glass(shape: Shape, tint: Color? = null): Modifier {
    val c = AppDesign.colors
    fun tinted(base: Color) = tint?.copy(alpha = c.tintShare)?.compositeOver(base) ?: base
    return this.clip(shape)
        .background(Brush.verticalGradient(listOf(tinted(c.glassTop), tinted(c.glassBottom))))
        .background(Brush.verticalGradient(0f to c.sheen, 0.45f to Color.Transparent))
        .border(1.dp, if (tint != null) Brush.verticalGradient(listOf(tint.copy(alpha = 0.55f), tint.copy(alpha = 0.25f))) else rim(c), shape)
}

/** Glass coloured through with the accent: the main action and the selected choice. The highlight ends above the text. */
@Composable
fun Modifier.tintedGlass(shape: Shape, alpha: Float = 1f): Modifier {
    val c = AppDesign.colors
    fun white(a: Float) = Color.White.copy(alpha = a * alpha)
    return this.clip(shape)
        .background(c.accent.copy(alpha = alpha))
        .background(Brush.verticalGradient(0f to white(0.34f), 0.30f to Color.Transparent))
        .border(1.dp, Brush.linearGradient(listOf(white(0.75f), white(0.12f), white(0.12f), white(0.45f))), shape)
}

/** Floating glass over scrolling content: what is behind shows through, blurred and bent at the rim. */
@Composable
fun Modifier.floatingGlass(shape: Shape, corner: Dp): Modifier {
    val c = AppDesign.colors
    return this.softShadow(shape).clip(shape).refract(corner, blur = 14.dp, rim = 18.dp)
        .background(c.bar)
        .background(Brush.verticalGradient(0f to c.sheen, 0.5f to Color.Transparent))
        .border(1.dp, rim(c), shape)
}

/** Thick glass for dialogs and messages. */
@Composable
fun Modifier.panelGlass(shape: Shape): Modifier {
    val c = AppDesign.colors
    return this.clip(shape).background(c.panel)
        .background(Brush.verticalGradient(0f to c.sheen, 0.3f to Color.Transparent))
        .border(1.dp, rim(c), shape)
}

/** A shadow only around the shape. An ordinary one would show through the glass as a dark patch. */
@Composable
private fun Modifier.softShadow(shape: Shape, blur: Dp = 18.dp): Modifier {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return this          // older canvases cannot blur a shadow
    val color = Color.Black.copy(alpha = if (AppDesign.colors.isDark) 0.55f else 0.20f).toArgb()
    return drawBehind {
        val path = Path().apply { addOutline(shape.createOutline(size, layoutDirection, this@drawBehind)) }
        clipPath(path, ClipOp.Difference) {
            val paint = android.graphics.Paint().apply {
                isAntiAlias = true; this.color = android.graphics.Color.TRANSPARENT
                setShadowLayer(blur.toPx(), 0f, 6.dp.toPx(), color)
            }
            drawContext.canvas.nativeCanvas.drawPath(path.asAndroidPath(), paint)
        }
    }
}

/** Gives a little under the finger and springs back. Follows the phone's "remove animations" setting. */
@Composable
fun Modifier.liquidPress(source: InteractionSource): Modifier {
    val pressed by source.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.95f else 1f, spring(dampingRatio = 0.45f, stiffness = Spring.StiffnessMedium), label = "press")
    return graphicsLayer { scaleX = scale; scaleY = scale }
}

/** Used by previews of a palette: its lights in a small glass ball. */
internal fun ballBrush(c: AppColors) = Brush.linearGradient(listOf(c.lights[2], c.accent, c.lights[0]), start = Offset.Zero, end = Offset.Infinite)
