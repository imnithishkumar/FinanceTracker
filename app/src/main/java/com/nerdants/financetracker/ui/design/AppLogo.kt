// app/src/main/java/com/nerdants/financetracker/ui/design/AppLogo.kt
package com.nerdants.financetracker.ui.design

import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.nerdants.financetracker.R

/** The app icon inside the app. Decorative: the app's name or a title always stands next to it. */
@Composable
fun AppLogo(modifier: Modifier = Modifier, size: Dp = 72.dp) {
    val shape = RoundedCornerShape(size * 0.28f)
    Box(modifier.size(size).clip(shape).border(1.dp, AppDesign.colors.rimLow, shape), contentAlignment = Alignment.Center) {
        // Launcher layers are 108 units wide, of which the middle 72 are shown.
        Image(painterResource(R.drawable.ic_launcher_background), null, Modifier.requiredSize(size * 1.5f))
        Image(painterResource(R.drawable.ic_launcher_foreground), null, Modifier.requiredSize(size * 1.5f))
    }
}
