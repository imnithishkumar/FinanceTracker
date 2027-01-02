// app/src/main/java/com/nerdants/financetracker/ui/main/PalettePicker.kt
package com.nerdants.financetracker.ui.main

import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.nerdants.financetracker.ui.design.AppDesign
import com.nerdants.financetracker.ui.design.AppPalette
import com.nerdants.financetracker.ui.design.ballBrush

private const val PER_ROW = 4

/** Colour swatches in rows of [PER_ROW]. A tap changes the whole app at once, so the result is visible straight away. */
@Composable
internal fun PalettePicker(selected: AppPalette, onSelect: (AppPalette) -> Unit) {
    val dark = AppDesign.colors.isDark
    val perRow = if (LocalDensity.current.fontScale > 1.15f) 2 else PER_ROW        // the names stay whole words
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text("Colour", style = MaterialTheme.typography.labelLarge)
        AppPalette.entries.chunked(perRow).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                row.forEach { p -> Swatch(p, p == selected, dark, Modifier.weight(1f)) { onSelect(p) } }
                repeat(perRow - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
        Text(selected.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun Swatch(p: AppPalette, selected: Boolean, dark: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val tone = p.colors(dark)
    val c = AppDesign.colors
    Column(
        modifier.clip(RoundedCornerShape(16.dp))
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick).padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Box(
            Modifier.size(48.dp).then(if (selected) Modifier.border(2.dp, c.accentText, CircleShape) else Modifier)
                .padding(4.dp).fillMaxSize().clip(CircleShape).background(ballBrush(tone)).border(1.dp, Color.White.copy(alpha = 0.6f), CircleShape),
            contentAlignment = Alignment.Center
        ) { if (selected) Icon(Icons.Default.Check, null, tint = tone.onAccent) }
        Text(
            p.label, style = MaterialTheme.typography.labelMedium, textAlign = TextAlign.Center,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
        )
    }
}
