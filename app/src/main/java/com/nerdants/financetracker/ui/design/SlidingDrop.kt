// app/src/main/java/com/nerdants/financetracker/ui/design/SlidingDrop.kt
package com.nerdants.financetracker.ui.design

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

/**
 * A row in which a glass drop marks the selected item and flows to the next one. The edge in front moves faster than the
 * edge behind, so the drop stretches on the way, like a liquid. [item] must use the modifier it is given.
 */
@Composable
internal fun SlidingDropRow(
    count: Int, selected: Int, modifier: Modifier = Modifier, arrangement: Arrangement.Horizontal = Arrangement.Start,
    item: @Composable RowScope.(Int, Modifier) -> Unit
) {
    val c = AppDesign.colors
    val edges = remember { mutableStateMapOf<Int, Pair<Float, Float>>() }
    val previous = remember { intArrayOf(selected, selected) }            // [0] where the drop came from, [1] where it is
    if (previous[1] != selected) { previous[0] = previous[1]; previous[1] = selected }
    val forward = previous[1] >= previous[0]
    val at = edges[selected]
    val drop = if (at == null) null else {
        val left by animateFloatAsState(at.first, spring(dampingRatio = 0.78f, stiffness = if (forward) 260f else 700f), label = "left")
        val right by animateFloatAsState(at.second, spring(dampingRatio = 0.78f, stiffness = if (forward) 700f else 260f), label = "right")
        left to right
    }
    Row(
        modifier.selectableGroup().drawBehind {
            drop?.let { (left, right) ->
                val box = Size((right - left).coerceAtLeast(0f), size.height)
                val round = CornerRadius(size.height / 2)
                drawRoundRect(c.drop, Offset(left, 0f), box, round)
                drawRoundRect(Brush.linearGradient(listOf(c.rimBright, c.rimDim, c.rimLow), Offset(left, 0f), Offset(right, size.height)),
                    Offset(left, 0f), box, round, style = Stroke(1.dp.toPx()))
            }
        },
        horizontalArrangement = arrangement, verticalAlignment = Alignment.CenterVertically
    ) {
        repeat(count) { i ->
            item(i, Modifier.onGloballyPositioned { val x = it.positionInParent().x; edges[i] = x to x + it.size.width })
        }
    }
}

/** Sections inside a tab (Overview, Search, Trends): one strip of glass with a sliding drop. The selected one is always in view. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun GlassSections(labels: List<String>, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    val cs = MaterialTheme.colorScheme
    Box(modifier.glass(CircleShape).horizontalScroll(rememberScrollState()).padding(4.dp)) {
        SlidingDropRow(labels.size, selected) { i, m ->
            val on = i == selected
            val view = remember { BringIntoViewRequester() }
            LaunchedEffect(on) { if (on) { withFrameNanos { }; view.bringIntoView() } }
            Box(
                m.bringIntoViewRequester(view).heightIn(min = 40.dp).selectable(
                    selected = on, role = Role.Tab, interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = { onSelect(i) }
                ).padding(horizontal = 18.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(labels[i], style = MaterialTheme.typography.labelLarge, maxLines = 1,
                    fontWeight = if (on) FontWeight.Bold else FontWeight.Medium, color = if (on) cs.primary else cs.onSurface)
            }
        }
    }
}
