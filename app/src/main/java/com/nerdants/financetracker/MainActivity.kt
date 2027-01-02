// app/src/main/java/com/nerdants/financetracker/MainActivity.kt   (REPLACE)
package com.nerdants.financetracker

import android.os.Build
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.fragment.app.FragmentActivity
import com.nerdants.financetracker.security.AppLockGate
import com.nerdants.financetracker.ui.AppNav
import com.nerdants.financetracker.ui.design.AppBackground
import com.nerdants.financetracker.ui.design.LaunchIntro
import com.nerdants.financetracker.ui.theme.FinanceTheme
import com.nerdants.financetracker.ui.theme.ThemeController

/** FragmentActivity (a subclass of ComponentActivity) because the system biometric prompt needs one. */
class MainActivity : FragmentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // LaunchIntro shows the same picture as the splash screen, so it can take over the moment this one leaves.
        var splashGone by mutableStateOf(Build.VERSION.SDK_INT < Build.VERSION_CODES.S)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) splashScreen.setOnExitAnimationListener { it.remove(); splashGone = true }
        setContent {
            val controller = remember { ThemeController(applicationContext) }
            FinanceTheme(controller) {
                AppBackground {
                    LaunchIntro({ splashGone }) { AppLockGate { AppNav() } }
                }
            }
        }
    }
}
