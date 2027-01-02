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
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Modifier
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.center
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.unit.dp
import com.nerdants.financetracker.R
import kotlinx.coroutines.currentCoroutineContext
import kotlin.math.PI
import kotlin.math.sin

private const val SHORTEST = 700f        // ms of colour before the app may appear
private const val LONGEST = 3_500L       // ms after the app is built; then it appears, whatever is still loading
private const val HOP = 340f             // ms
private const val REVEAL = 1_900f        // ms
private val Settle = CubicBezierEasing(0.35f, 0f, 0.4f, 1f)

/** Screens that load something call this when they have something to show. Ends the colours of [LaunchIntro]. */
internal val LocalLaunchReady = staticCompositionLocalOf<() -> Unit> { {} }

/**
 * Once per start of the app: liquid colour flows and the logo melts in it while the app loads, then the app forms out of the
 * colour: bent and grainy at first, sharp in the end. With animations switched off in the phone's settings it is gone at once.
 *
 * [curtain] shows the same colours until the app below is built; this takes over from it without a seam. Without one the
 * colours start here. [onOpen] is called when the app begins to appear.
 */
@Composable
internal fun LaunchIntro(curtain: LaunchCurtain? = null, onOpen: () -> Unit = {}, content: @Composable () -> Unit) {
    var played by rememberSaveable { mutableStateOf(false) }      // not again after rotating the phone
    var showContent by remember { mutableStateOf(played) }
    var ready by remember { mutableStateOf(false) }
    var clock by remember { mutableFloatStateOf(0f) }             // ms of colour
    var hop by remember { mutableFloatStateOf(0f) }               // each 0..1
    var reveal by remember { mutableFloatStateOf(0f) }

    val blue = colorResource(R.color.launch_background).toArgb()
    val accent = curtain?.accent ?: AppDesign.colors.accent.toArgb()
    val painter = remember(blue, accent) { LiquidPainter(blue, accent) }

    LaunchedEffect(Unit) {
        if (!played && currentCoroutineContext()[MotionDurationScale]?.scaleFactor != 0f) {
            if (curtain == null) repeat(2) { withFrameMillis { } }
            showContent = true
            val start = withFrameMillis { it }
            var last = start
            var covered = curtain != null
            while (reveal < 1f) {
                val now = withFrameMillis { it }
                // Real time, so the ending is not stretched on a slow phone. Only a very slow one gets a longer step cut, to show at least a dozen pictures.
                val step = (now - last).coerceIn(0, if (reveal == 0f) 40 else 160).toFloat()
                last = now
                if (hop == 0f) {
                    val shown = if (covered) curtain!!.time * 1000 else clock + step
                    val go = shown > SHORTEST && ready || now - start > LONGEST
                    if (!covered) clock = shown
                    if (go && covered) {
                        clock = shown
                        repeat(2) { withFrameMillis { } }             // the same picture is now drawn underneath
                        curtain!!.leave(); covered = false
                        last = withFrameMillis { it }
                    }
                    if (go) { hop = if (painter.drawsLogo) 1f else 0.001f; onOpen() }
                } else {
                    clock += step
                    if (hop < 1f) hop = (hop + step / HOP).coerceAtMost(1f) else reveal = (reveal + step / REVEAL).coerceAtMost(1f)
                }
            }
        }
        curtain?.leave()
        showContent = true
        played = true
    }

    val shaders = remember { if (!played && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) DreamShaders() else null }
    Box(Modifier.fillMaxSize()) {
        if (showContent) CompositionLocalProvider(LocalLaunchReady provides { ready = true }) {
            Box(Modifier.fillMaxSize().graphicsLayer {
                renderEffect = when {
                    played || reveal == 0f || size.minDimension < 1f -> null
                    Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU -> shaders?.distort(size, clock / 1000, Settle.transform(reveal))
                    Build.VERSION.SDK_INT >= Build.VERSION_CODES.S ->
                        ((1f - reveal) * 28.dp.toPx()).let { if (it > 0.5f) BlurEffect(it, it) else null }
                    else -> null
                }
            }) { content() }
        }
        if (!played) {
            Canvas(Modifier.fillMaxSize().testTag("launch-intro").pointerInput(Unit) { detectTapGestures { } }) {
                drawIntoCanvas { painter.draw(it.nativeCanvas, size.width, size.height, clock / 1000, Settle.transform(reveal), 1.dp.toPx()) }
                if (!painter.drawsLogo) mark(
                    hop = sin(hop * PI.toFloat()) * 9f,
                    scale = 1f + 0.35f * FastOutSlowInEasing.transform(part(reveal, 0f, 0.35f)),
                    alpha = 1f - part(reveal, 0f, 0.3f)
                )
            }
        }
    }
}

private fun part(t: Float, from: Float, to: Float) = ((t - from) / (to - from)).coerceIn(0f, 1f)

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
