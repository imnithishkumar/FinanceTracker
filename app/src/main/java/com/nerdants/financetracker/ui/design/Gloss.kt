// app/src/main/java/com/nerdants/financetracker/ui/design/Gloss.kt
package com.nerdants.financetracker.ui.design

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Solid accent fill for primary buttons, selected chips and the balance card. */
@Composable
fun Modifier.solidAccent(shape: Shape, alpha: Float = 1f, accent: Color = AppDesign.colors.accent): Modifier =
    clip(shape).background(accent.copy(alpha = alpha))

/** Raised solid surface for cards, bars and dialogs: one colour, a thin edge and a soft shadow. */
@Composable
fun Modifier.solidSurface(shape: Shape, elevation: Dp = 0.dp, tint: Color? = null): Modifier {
    val c = AppDesign.colors
    return this
        .then(if (elevation > 0.dp) Modifier.shadow(elevation, shape) else Modifier)
        .clip(shape)
        .background(tint?.copy(alpha = TINT)?.compositeOver(c.card) ?: c.card)
        .border(1.dp, tint?.copy(alpha = 0.5f) ?: c.border, shape)
}
