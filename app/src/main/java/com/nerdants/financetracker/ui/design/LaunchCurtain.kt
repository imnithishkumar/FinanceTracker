// app/src/main/java/com/nerdants/financetracker/ui/design/LaunchCurtain.kt
package com.nerdants.financetracker.ui.design

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.PixelFormat
import android.os.Build
import android.os.SystemClock
import android.view.Gravity
import android.view.SurfaceHolder
import android.view.SurfaceView
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageView
import com.nerdants.financetracker.R
import kotlin.concurrent.thread

private const val FRAME = 33L            // ms: 30 pictures a second are plenty for slow colours and leave time for loading
private const val SHARE = 3              // drawn at a third of the resolution: colours are soft and the logo is grainy anyway

/**
 * The first thing on screen: flowing colour that keeps moving while the app is still loading. Building the screens keeps the
 * main thread busy, and everything drawn there stands still meanwhile, so this draws on a surface from a thread of its own.
 * Knows nothing of Compose, which is the slowest part to load. LaunchIntro takes over and calls [leave].
 */
@SuppressLint("ViewConstructor")
internal class LaunchCurtain(context: Context, base: Int, val accent: Int) : FrameLayout(context), SurfaceHolder.Callback {
    private val painter = LiquidPainter(base, accent)
    private val density = resources.displayMetrics.density
    private val surface = SurfaceView(context)
    private var began = 0L
    @Volatile private var drawing: Thread? = null

    /** Seconds since the colours began. */
    val time: Float get() = if (began == 0L) 0f else (SystemClock.uptimeMillis() - began) / 1000f

    init {
        isClickable = true                                          // nothing behind it can be touched yet
        importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
        addView(surface, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
        if (!painter.drawsLogo) {
            val side = (288 * density).toInt()                      // as on the splash screen
            addView(ImageView(context).apply { setImageResource(R.drawable.ic_launcher_foreground) }, LayoutParams(side, side, Gravity.CENTER))
        }
        surface.holder.setFormat(PixelFormat.RGBX_8888)
        surface.holder.addCallback(this)
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        if (w > SHARE && h > SHARE) surface.holder.setFixedSize(w / SHARE, h / SHARE)
    }

    override fun surfaceCreated(holder: SurfaceHolder) {}

    override fun surfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {
        stop()
        if (began == 0L) began = SystemClock.uptimeMillis()
        paint(holder)                                               // before the window is shown, so there is never a black frame
        drawing = thread(name = "launch-colours") {
            val me = Thread.currentThread()
            while (drawing === me) {
                val from = SystemClock.uptimeMillis()
                if (!paint(holder)) break
                val spent = SystemClock.uptimeMillis() - from       // a slow phone rests twice as long as it draws: loading comes first
                try { Thread.sleep(maxOf(FRAME - spent, spent * 2, 4)) } catch (_: InterruptedException) { break }
            }
        }
    }

    override fun surfaceDestroyed(holder: SurfaceHolder) = stop()

    /** Hands the screen over to what lies below. */
    fun leave() { stop(); (parent as? ViewGroup)?.removeView(this) }

    private fun stop() { val t = drawing; drawing = null; t?.join(1_000) }

    private fun paint(holder: SurfaceHolder): Boolean = runCatching {
        val canvas = (if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) holder.lockHardwareCanvas() else holder.lockCanvas()) ?: return false
        try { painter.draw(canvas, canvas.width.toFloat(), canvas.height.toFloat(), time, 0f, density / SHARE) }
        finally { holder.unlockCanvasAndPost(canvas) }
        true
    }.getOrDefault(false)
}
