// app/src/main/java/com/nerdants/financetracker/ui/design/Gloss.kt
package com.nerdants.financetracker.ui.design

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Light reflected on a curved surface: bright rim, soft upper half, then a clean cut in the middle. */
internal val GlossBrush = Brush.verticalGradient(
    0f to Color.White.copy(alpha = 0.34f),
    0.14f to Color.White.copy(alpha = GLOSS_AT_TEXT),
    0.5f to Color.White.copy(alpha = 0.07f),
    0.501f to Color.Transparent,
    1f to Color.Transparent
)

/** Glossy accent fill for primary buttons, selected chips and the balance card. */
@Composable
fun Modifier.glossyAccent(shape: Shape, alpha: Float = 1f, accent: List<Color> = AppDesign.colors.accent): Modifier = this
    .clip(shape)
    .background(Brush.linearGradient(accent), alpha = alpha)
    .background(GlossBrush, alpha = alpha)
    .border(1.dp, Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.55f * alpha), Color.White.copy(alpha = 0.08f * alpha))), shape)

/** Raised glossy surface for cards, bars and dialogs. */
@Composable
fun Modifier.glossySurface(shape: Shape, top: Color, bottom: Color, elevation: Dp = 0.dp, tint: Color? = null): Modifier {
    val c = AppDesign.colors
    fun tinted(base: Color) = tint?.copy(alpha = TINT)?.compositeOver(base) ?: base
    val glow = c.glowA
    return this
        .then(if (elevation > 0.dp) Modifier.shadow(elevation, shape, ambientColor = glow, spotColor = glow) else Modifier)
        .clip(shape)
        .background(Brush.verticalGradient(listOf(tinted(top), tinted(bottom))))
        .background(Brush.verticalGradient(0f to Color.White.copy(alpha = c.sheen), 0.5f to Color.Transparent))
        .border(1.dp, Brush.verticalGradient(listOf(tint?.copy(alpha = 0.5f) ?: c.edge, c.border)), shape)
}

/** Opaque window backdrop: a gradient with two soft coloured lights. No blur, so it is cheap on old phones. */
@Composable
fun Modifier.appBackdrop(): Modifier {
    val c = AppDesign.colors
    return drawWithCache {
        val base = Brush.verticalGradient(listOf(c.background, c.backgroundEnd))
        val r = size.maxDimension * 0.55f
        val a = Brush.radialGradient(listOf(c.glowA.copy(alpha = 0.38f), Color.Transparent), Offset(size.width * 0.05f, 0f), r)
        val b = Brush.radialGradient(listOf(c.glowB.copy(alpha = 0.24f), Color.Transparent), Offset(size.width, size.height * 0.55f), r)
        onDrawBehind { drawRect(base); drawRect(a); drawRect(b) }
    }
}
