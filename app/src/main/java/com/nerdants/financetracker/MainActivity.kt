// app/src/main/java/com/nerdants/financetracker/MainActivity.kt   (REPLACE)
package com.nerdants.financetracker

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.remember
import androidx.fragment.app.FragmentActivity
import com.nerdants.financetracker.security.AppLockGate
import com.nerdants.financetracker.ui.AppNav
import com.nerdants.financetracker.ui.design.AppBackground
import com.nerdants.financetracker.ui.theme.FinanceTheme
import com.nerdants.financetracker.ui.theme.ThemeController

/** FragmentActivity (a subclass of ComponentActivity) because the system biometric prompt needs one. */
class MainActivity : FragmentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val controller = remember { ThemeController(applicationContext) }
            FinanceTheme(controller) {
                AppBackground {
                    AppLockGate { AppNav() }
                }
            }
        }
    }
}
