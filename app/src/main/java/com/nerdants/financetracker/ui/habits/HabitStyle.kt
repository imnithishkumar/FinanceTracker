// app/src/main/java/com/nerdants/financetracker/ui/habits/HabitStyle.kt   (NEW)
package com.nerdants.financetracker.ui.habits

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.ui.graphics.vector.ImageVector

/** Icons come from material-icons-core, which the project already uses (no icon library added). */
object HabitStyle {
    /** Not a tick: a tick next to an unticked box reads as "done". Habits saved with the old "check" icon show this one. */
    const val DEFAULT_ICON = "calendar"

    val icons: Map<String, ImageVector> = linkedMapOf(
        DEFAULT_ICON to Icons.Default.DateRange, "star" to Icons.Default.Star, "heart" to Icons.Default.Favorite,
        "home" to Icons.Default.Home, "person" to Icons.Default.Person, "bell" to Icons.Default.Notifications,
        "build" to Icons.Default.Build, "cart" to Icons.Default.ShoppingCart, "thumb" to Icons.Default.ThumbUp,
        "place" to Icons.Default.Place
    )

    fun iconKey(stored: String?): String = stored?.takeIf { it in icons } ?: DEFAULT_ICON
    fun icon(key: String): ImageVector = icons.getValue(iconKey(key))

    /** Mid-dark tones so a white icon on them keeps at least 3:1 contrast. */
    val colors: List<Int> = listOf(
        0xFF00897B, 0xFF3949AB, 0xFF8E24AA, 0xFFD81B60, 0xFFE65100, 0xFF2E7D32, 0xFF1565C0, 0xFF6D4C41
    ).map { it.toInt() }
}
