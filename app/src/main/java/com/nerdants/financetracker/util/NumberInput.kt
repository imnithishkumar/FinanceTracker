// app/src/main/java/com/nerdants/financetracker/util/NumberInput.kt   (NEW)
package com.nerdants.financetracker.util

import java.util.Locale

/** 1200.0 -> "1200", 12.5 -> "12.50". Used to pre-fill text fields when editing. */
fun Double.toInputString(): String =
    if (this % 1.0 == 0.0) toLong().toString() else "%.2f".format(Locale.US, this)
