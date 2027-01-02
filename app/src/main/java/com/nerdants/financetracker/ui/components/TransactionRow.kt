// app/src/main/java/com/nerdants/financetracker/ui/components/TransactionRow.kt
package com.nerdants.financetracker.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.nerdants.financetracker.ui.design.AppCard
import com.nerdants.financetracker.ui.design.AppDesign
import com.nerdants.financetracker.util.Money

/** From this text size on, things that normally sit side by side are stacked. */
const val LARGE_TEXT = 1.5f

/** Says where the money went, because a goal entry has no plus or minus. */
fun goalNote(isGoalMove: Boolean, putIn: Boolean): String? = if (!isGoalMove) null else if (putIn) "Put into a savings goal" else "Taken back from a savings goal"

/** [inflow] null = money moved between own accounts or into a goal, neither income nor spending. The amount is the biggest text; a tap opens the entry, where it can be changed or deleted. */
@Composable
fun TransactionRow(category: String, details: String, amount: Double, inflow: Boolean?, onClick: (() -> Unit)?) {
    val c = AppDesign.colors
    val texts: @Composable () -> Unit = {
        Text(category, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
        Text(details, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
    val value: @Composable () -> Unit = {
        Text(
            (when (inflow) { true -> "+"; false -> "−"; null -> "" }) + Money.format(amount), style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold, color = when (inflow) { true -> c.income; false -> c.expense; null -> c.text }, maxLines = 1
        )
    }
    AppCard(Modifier.fillMaxWidth()) {
        val m = Modifier.fillMaxWidth().then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 16.dp, vertical = 12.dp)
        if (LocalDensity.current.fontScale >= LARGE_TEXT) Column(m) { texts(); value() }
        else Row(m, horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) { texts() }
            value()
        }
    }
}
