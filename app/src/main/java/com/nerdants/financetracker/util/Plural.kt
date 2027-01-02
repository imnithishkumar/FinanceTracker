// app/src/main/java/com/nerdants/financetracker/util/Plural.kt
package com.nerdants.financetracker.util

/** "1 day", "5 days". [many] for words that don't just take an s. */
fun plural(n: Number, one: String, many: String = one + "s"): String = "$n " + if (n.toLong() == 1L) one else many
