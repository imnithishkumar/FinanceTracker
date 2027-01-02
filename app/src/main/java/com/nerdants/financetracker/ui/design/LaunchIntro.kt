// app/src/main/java/com/nerdants/financetracker/ui/design/LaunchIntro.kt
package com.nerdants.financetracker.ui.design

import android.os.Build
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Modifier
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.center
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.unit.dp
import com.nerdants.financetracker.R
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private const val SHORTEST = 700f        // ms of colour before the app may appear
private const val LONGEST = 3_500L       // ms after which it appears, whatever is still loading
private const val REVEAL = 1_500f        // ms
private val Settle = CubicBezierEasing(0.35f, 0f, 0.4f, 1f)

/** Screens that load something call this when they have something to show. Ends the colours of [LaunchIntro]. */
internal val LocalLaunchReady = staticCompositionLocalOf<() -> Unit> { {} }

/**
 * Once per start of the app: takes over from the splash screen with the same picture and lets liquid colour flow while the
 * app loads. Then the app forms out of the colour: bent and grainy at first, sharp in the end.
 *
 * With animations switched off in the phone's settings it is gone at once. [splashGone] tells when the system's splash
 * screen has left; waits for it only briefly. Android 13+ gets the shaders, older phones soft lights and a fade.
 */
@Composable
fun LaunchIntro(splashGone: () -> Boolean = { true }, content: @Composable () -> Unit) {
    var played by rememberSaveable { mutableStateOf(false) }      // not again after rotating the phone
    var showContent by remember { mutableStateOf(played) }        // after the first colours, which are then on screen sooner
    var ready by remember { mutableStateOf(false) }
    var clock by remember { mutableFloatStateOf(0f) }             // ms, without the pauses in which the phone was too busy to draw
    var reveal by remember { mutableFloatStateOf(0f) }
    val shaders = remember { if (!played && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) DreamShaders() else null }

    if (!played) LaunchedEffect(Unit) {
        if (currentCoroutineContext()[MotionDurationScale]?.scaleFactor != 0f) {
            withTimeoutOrNull(700) { snapshotFlow(splashGone).first { it } }
            repeat(2) { withFrameMillis { } }
            showContent = true
            val start = withFrameMillis { it }
            var last = start
            while (reveal < 1f) {
                val now = withFrameMillis { it }
                val step = (now - last).coerceIn(0, 40).toFloat()
                last = now
                clock += step
                if (reveal > 0f || clock > SHORTEST && ready || now - start > LONGEST) reveal = (reveal + step / REVEAL).coerceAtMost(1f)
            }
        }
        showContent = true
        played = true
    }

    Box(Modifier.fillMaxSize()) {
        if (showContent) CompositionLocalProvider(LocalLaunchReady provides { ready = true }) {
            Box(Modifier.fillMaxSize().graphicsLayer {
                renderEffect = when {
                    played || size.minDimension < 1f -> null
                    Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU -> shaders?.distort(size, clock / 1000, Settle.transform(reveal))
                    Build.VERSION.SDK_INT >= Build.VERSION_CODES.S ->
                        ((1f - reveal) * 28.dp.toPx()).let { if (it > 0.5f) BlurEffect(it, it) else null }
                    else -> null
                }
            }) { content() }
        }
        if (!played) {
            val blue = colorResource(R.color.launch_background)
            val accent = AppDesign.colors.accent
            Canvas(Modifier.fillMaxSize().testTag("launch-intro").pointerInput(Unit) { detectTapGestures { } }) {
                val bloom = FastOutSlowInEasing.transform(part(clock, 0f, 600f))
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && shaders != null && size.minDimension >= 1f)
                    drawRect(shaders.colours(size, clock / 1000, Settle.transform(reveal), bloom, 5.dp.toPx(), blue, accent))
                else softLights(clock / 1000, 1f - Settle.transform(reveal), bloom, blue, accent)
                mark(
                    hop = sin(part(clock, 0f, 340f) * PI.toFloat()) * 9f,
                    scale = 1f + 0.35f * FastOutSlowInEasing.transform(part(reveal, 0f, 0.35f)),
                    alpha = 1f - part(reveal, 0f, 0.3f)
                )
            }
        }
    }
}

private fun part(t: Float, from: Float, to: Float) = ((t - from) / (to - from)).coerceIn(0f, 1f)

/** Before Android 13: three lights drifting over the blue. */
private fun DrawScope.softLights(time: Float, alpha: Float, bloom: Float, blue: Color, accent: Color) {
    drawRect(blue.copy(alpha = alpha))
    listOf(Color(0xFF2CC4DC), accent, Color(0xFF063F7C)).forEachIndexed { i, color ->
        val turn = time * (0.9f + i * 0.25f) + i * 2.1f
        val at = Offset(size.width * (0.5f + 0.45f * cos(turn)), size.height * (0.5f + 0.38f * sin(turn * 0.8f + i)))
        drawRect(Brush.radialGradient(listOf(color.copy(alpha = 0.75f * alpha * bloom), color.copy(alpha = 0f)), at, size.maxDimension * 0.45f))
    }
}

/** The FT monogram of ic_launcher_foreground, drawn part by part so that the T can move. Same size as on the splash screen. */
private fun DrawScope.mark(hop: Float, scale: Float, alpha: Float) {
    if (alpha <= 0f) return
    val unit = 288.dp.toPx() / 108f * 0.84f * scale
    val pen = Stroke(9.5f, cap = StrokeCap.Round, join = StrokeJoin.Round)
    withTransform({ translate(size.center.x, size.center.y); scale(unit, unit, Offset.Zero); translate(-54f, -54f) }) {
        drawPath(Path().apply { moveTo(35f, 76f); lineTo(35f, 44f); lineTo(50f, 44f); moveTo(35f, 59f); lineTo(46f, 59f) },
            Color.White.copy(alpha = 0.6f * alpha), style = pen)
        drawPath(Path().apply { moveTo(50f, 33f - hop); lineTo(76f, 33f - hop); moveTo(63f, 33f - hop); lineTo(63f, 76f - hop) },
            Color.White.copy(alpha = alpha), style = pen)
    }
}
