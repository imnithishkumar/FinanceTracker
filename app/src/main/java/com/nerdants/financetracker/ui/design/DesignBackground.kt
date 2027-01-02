// app/src/main/java/com/nerdants/financetracker/ui/design/DesignBackground.kt
package com.nerdants.financetracker.ui.design

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize

/** Size of the whole window, so every piece of glass agrees on where the lights are. */
internal val LocalWindowSize = compositionLocalOf { Size.Zero }

/** Height taken by the floating tab bar. Lists scroll behind it and end above it. */
val LocalBarSpace = compositionLocalOf { 0.dp }

/** Padding of a scrolling screen: content passes under the tab bar, but its last item can be scrolled clear of it. */
@Composable
fun screenPadding(): PaddingValues = PaddingValues(start = 16.dp, top = 8.dp, end = 16.dp, bottom = LocalBarSpace.current + 16.dp)

/** Three soft lights. Drawn as plain gradients: no blur, so it costs nothing on old phones. */
internal fun DrawScope.drawLights(c: AppColors, window: Size) {
    val s = if (window == Size.Zero) size else window
    drawRect(c.background, size = s)
    val places = listOf(Offset(s.width * 0.05f, s.height * 0.06f), Offset(s.width * 1.02f, s.height * 0.42f), Offset(s.width * 0.12f, s.height * 0.92f))
    places.forEachIndexed { i, at ->
        val light = c.lights[i]
        drawRect(Brush.radialGradient(0f to light, 0.35f to light.copy(alpha = 0.75f), 1f to light.copy(alpha = 0f), center = at, radius = s.maxDimension * 0.48f), size = s)
    }
}

@Composable
fun Modifier.appLights(): Modifier {
    val c = AppDesign.colors
    return drawBehind { drawLights(c, size) }
}

/** Window background. Wrap the whole UI once (MainActivity). */
@Composable
fun AppBackground(modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) {
    var window by remember { mutableStateOf(Size.Zero) }
    CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onBackground, LocalWindowSize provides window) {
        Box(modifier.fillMaxSize().onSizeChanged { window = it.toSize() }.appLights(), content = content)
    }
}
