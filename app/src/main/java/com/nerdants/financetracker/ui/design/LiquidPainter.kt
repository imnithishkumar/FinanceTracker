// app/src/main/java/com/nerdants/financetracker/ui/design/LiquidPainter.kt
package com.nerdants.financetracker.ui.design

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import android.os.Build
import androidx.compose.ui.geometry.Size
import kotlin.math.cos
import kotlin.math.sin

/**
 * The flowing colour of the start. Draws on a plain Android canvas, because LaunchCurtain needs it on its own thread before
 * Compose is up, and LaunchIntro goes on with the same picture. Android 13+ gets the shader, older phones drifting lights.
 * An instance belongs to one thread.
 */
internal class LiquidPainter(private val base: Int, private val accent: Int) {
    private val shaders = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) DreamShaders() else null
    private val paint = Paint()

    /** The shader draws the logo too. Otherwise whoever uses this puts it on top. */
    val drawsLogo: Boolean get() = shaders != null

    /** [time] in seconds since the colours began. [reveal] 0..1 clears them away. [dp] is the size of one dp on this canvas. */
    fun draw(canvas: Canvas, width: Float, height: Float, time: Float, reveal: Float, dp: Float) {
        if (width < 1f || height < 1f) return
        val bloom = (time / 0.6f).coerceIn(0f, 1f).let { it * it * (3 - 2 * it) }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && shaders != null) {
            paint.shader = shaders.colours(Size(width, height), time, reveal, bloom, dp, base, accent)
            canvas.drawRect(0f, 0f, width, height, paint)
            return
        }
        val left = 1f - reveal
        paint.shader = null
        paint.color = fade(base, left)
        canvas.drawRect(0f, 0f, width, height, paint)
        paint.color = Color.BLACK
        intArrayOf(0xFF2CC4DC.toInt(), accent, 0xFF8B7CF8.toInt(), 0xFF063F7C.toInt()).forEachIndexed { i, color ->
            val turn = time * (0.9f + i * 0.2f) + i * 1.7f
            val x = width * (0.5f + 0.45f * cos(turn)); val y = height * (0.5f + 0.40f * sin(turn * 0.8f + i))
            paint.shader = RadialGradient(x, y, maxOf(width, height) * 0.42f, fade(color, 0.75f * left * bloom), fade(color, 0f), Shader.TileMode.CLAMP)
            canvas.drawRect(0f, 0f, width, height, paint)
        }
    }

    private fun fade(color: Int, alpha: Float) = (color and 0xFFFFFF) or ((alpha * 255).toInt().coerceIn(0, 255) shl 24)
}
