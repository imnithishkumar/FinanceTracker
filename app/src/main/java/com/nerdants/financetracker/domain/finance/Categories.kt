// app/src/main/java/com/nerdants/financetracker/domain/finance/Categories.kt   (pure Kotlin)
package com.nerdants.financetracker.domain.finance

/** A stored category. [hidden] marks a built-in one the user renamed or deleted. */
data class CategoryEntry(val name: String, val hidden: Boolean = false)

/** "Savings" is used by goals and "Other" is where entries can always go, so these two stay. */
val FIXED_CATEGORIES = setOf("savings", "other")

fun isFixedCategory(name: String): Boolean = name.trim().lowercase() in FIXED_CATEGORIES

/** Built-in categories (unless hidden; a stored one with the same name wins) followed by the user's own. */
fun visibleCategories(builtIn: List<String>, stored: List<CategoryEntry>): List<String> {
    val byKey = stored.associateBy { it.name.lowercase() }
    val kept = builtIn.mapNotNull { b ->
        val s = byKey[b.lowercase()]
        when { s == null || isFixedCategory(b) -> b; s.hidden -> null; else -> s.name }
    }
    return (kept + stored.filter { !it.hidden }.map { it.name }).distinctBy { it.lowercase() }
}
