// app/src/main/java/com/nerdants/financetracker/MainActivity.kt
package com.nerdants.financetracker

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.nerdants.financetracker.ui.AppNav
import com.nerdants.financetracker.ui.theme.FinanceTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { FinanceTheme { AppNav() } }
    }
}
