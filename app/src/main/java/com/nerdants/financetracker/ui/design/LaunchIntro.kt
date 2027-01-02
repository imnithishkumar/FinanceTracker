// app/src/main/java/com/nerdants/financetracker/ui/design/LaunchIntro.kt
package com.nerdants.financetracker.ui.design

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.center
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.nerdants.financetracker.R
import androidx.compose.ui.res.colorResource
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.PI
import kotlin.math.hypot
import kotlin.math.sin

private const val LENGTH = 1100f          // ms
private val Open = CubicBezierEasing(0.5f, 0f, 0.35f, 1f)

/**
 * Once per start of the app: takes over from the splash screen with the same picture, lets the T hop, then opens the app
 * through a growing glass drop. With animations switched off in the phone's settings it is gone at once.
 * [splashGone] tells when the system's splash screen has left; waits for it only briefly.
 */
@Composable
fun LaunchIntro(splashGone: () -> Boolean = { true }, content: @Composable () -> Unit) {
    var played by rememberSaveable { mutableStateOf(false) }      // not again after rotating the phone
    val time = remember { Animatable(0f) }
    if (!played) LaunchedEffect(Unit) {
        withTimeoutOrNull(700) { snapshotFlow(splashGone).first { it } }
        repeat(2) { withFrameNanos { } }                          // the first frames are slow: do not lose the start to them
        time.animateTo(LENGTH, tween(LENGTH.toInt(), easing = LinearEasing))
        played = true
    }
    Box(Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxSize().graphicsLayer {
            val s = if (played) 1f else 0.94f + 0.06f * FastOutSlowInEasing.transform(part(time.value, 420f, LENGTH))
            scaleX = s; scaleY = s
        }) { content() }
        if (!played) {
            val blue = colorResource(R.color.launch_background)
            Canvas(Modifier.fillMaxSize().testTag("launch-intro").pointerInput(Unit) { detectTapGestures { } }) { intro(time.value, blue) }
        }
    }
}

private fun part(t: Float, from: Float, to: Float) = ((t - from) / (to - from)).coerceIn(0f, 1f)

private fun DrawScope.intro(t: Float, blue: Color) {
    val open = Open.transform(part(t, 420f, LENGTH))
    val radius = open * hypot(size.width, size.height) / 2 * 1.05f
    if (radius == 0f) drawRect(blue) else {
        drawPath(Path().apply {
            fillType = PathFillType.EvenOdd
            addRect(Rect(Offset.Zero, size)); addOval(Rect(size.center, radius))
        }, blue)
        // The rim of the drop: a soft band of glass with a bright edge.
        val fade = 1f - open * 0.6f
        val band = 22.dp.toPx()
        drawCircle(Color.White.copy(alpha = 0.18f * fade), radius + band / 2, style = Stroke(band))
        drawCircle(Color.White.copy(alpha = 0.75f * fade), radius, style = Stroke(2.dp.toPx()))
    }
    mark(
        hop = sin(part(t, 0f, 340f) * PI.toFloat()) * 9f,
        scale = (1f - 0.1f * FastOutSlowInEasing.transform(part(t, 240f, 420f))) * (1f + 0.7f * part(t, 420f, 620f)),
        alpha = 1f - part(t, 430f, 600f)
    )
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
