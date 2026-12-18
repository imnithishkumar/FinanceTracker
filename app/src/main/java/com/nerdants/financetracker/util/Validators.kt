// app/src/main/java/com/example/financetracker/util/Validators.kt
package com.nerdants.financetracker.util

import android.util.Patterns

object Validators {
    fun emailError(email: String): String? = when {
        email.isBlank() -> "Email is required"
        !Patterns.EMAIL_ADDRESS.matcher(email.trim()).matches() -> "Enter a valid email address"
        else -> null
    }

    fun passwordError(pw: String): String? = when {
        pw.isEmpty() -> "Password is required"
        pw.length < 6 -> "Password must be at least 6 characters"
        else -> null
    }

    fun confirmError(pw: String, confirm: String): String? =
        if (pw != confirm) "Passwords do not match" else null

    fun otpError(otp: String): String? =
        if (otp.length != 6 || !otp.all { it.isDigit() }) "Enter the 6-digit code" else null

    /** Returns a positive amount rounded to 2 decimals, or null if invalid. */
    fun amountOrNull(text: String): Double? {
        val v = text.trim().toDoubleOrNull() ?: return null
        if (!v.isFinite() || v >= 1e12) return null
        val rounded = Math.round(v * 100) / 100.0
        return if (rounded > 0) rounded else null
    }

    private val CATEGORY_REGEX = Regex("^[\\p{L}\\p{N} &'\\-]{1,30}$")

    fun categoryError(name: String, existing: List<String> = emptyList()): String? {
        val n = name.trim()
        return when {
            n.isEmpty() -> "Name is required"
            !CATEGORY_REGEX.matches(n) -> "Use 1-30 letters, numbers, spaces, & ' or -"
            existing.any { it.equals(n, ignoreCase = true) } -> "Category already exists"
            else -> null
        }
    }
}
