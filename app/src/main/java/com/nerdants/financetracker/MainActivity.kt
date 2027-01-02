// app/src/main/java/com/nerdants/financetracker/MainActivity.kt   (REPLACE)
package com.nerdants.financetracker

import android.animation.ValueAnimator
import android.os.Build
import android.os.Bundle
import android.widget.FrameLayout
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.ComposeView
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import com.nerdants.financetracker.security.AppLockGate
import com.nerdants.financetracker.ui.AppNav
import com.nerdants.financetracker.ui.design.AppBackground
import com.nerdants.financetracker.ui.design.LaunchCurtain
import com.nerdants.financetracker.ui.design.LaunchIntro
import com.nerdants.financetracker.ui.theme.FinanceTheme
import com.nerdants.financetracker.ui.theme.ThemeController

/** FragmentActivity (a subclass of ComponentActivity) because the system biometric prompt needs one. */
class MainActivity : FragmentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val root = FrameLayout(this)
        val animate = Build.VERSION.SDK_INT < Build.VERSION_CODES.O || ValueAnimator.areAnimatorsEnabled()
        // First the colours alone, which takes no time. The app is built behind them as soon as they are on screen.
        val curtain = if (savedInstanceState == null && animate)
            LaunchCurtain(this, ContextCompat.getColor(this, R.color.launch_background), ThemeController(applicationContext).palette.dark.accent.toArgb()) else null
        curtain?.let { root.addView(it) }
        setContentView(root)
        if (curtain == null) showApp(root, null) else root.post { showApp(root, curtain) }
    }

    /** Leaving the app may be followed by closing it, so what still waits is handed to Android. */
    override fun onStop() {
        super.onStop()
        (application as FinanceApp).uploadLater()
    }

    private fun showApp(root: FrameLayout, curtain: LaunchCurtain?) {
        if (isDestroyed) return
        val app = ComposeView(this)
        app.setContent {
            val controller = remember { ThemeController(applicationContext) }
            FinanceTheme(controller) {
                AppBackground {
                    LaunchIntro(curtain, onOpen = ::reportFullyDrawn) { AppLockGate { AppNav() } }
                }
            }
        }
        root.addView(app, 0)
    }
}
