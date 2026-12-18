// app/src/main/java/com/example/financetracker/data/repository/AuthRepository.kt
package com.nerdants.financetracker.data.repository

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.functions.FirebaseFunctions
import kotlinx.coroutines.tasks.await

class AuthRepository(
    private val auth: FirebaseAuth = FirebaseAuth.getInstance(),
    // Default region us-central1. If you deploy functions elsewhere use getInstance("your-region").
    private val functions: FirebaseFunctions = FirebaseFunctions.getInstance()
) {
    suspend fun signIn(email: String, password: String) {
        auth.signInWithEmailAndPassword(email.trim(), password).await()
    }

    suspend fun signUp(email: String, password: String) {
        auth.createUserWithEmailAndPassword(email.trim(), password).await()
    }

    /** Fallback (free Spark plan): Firebase emails a reset LINK. */
    suspend fun sendResetLink(email: String) {
        auth.sendPasswordResetEmail(email.trim()).await()
    }

    /** Needs Blaze plan: Cloud Function generates + emails a 6-digit OTP. */
    suspend fun requestOtp(email: String) {
        functions.getHttpsCallable("requestPasswordOtp")
            .call(mapOf("email" to email.trim())).await()
    }

    /** Needs Blaze plan: Cloud Function verifies OTP and sets the new password (Admin SDK). */
    suspend fun resetWithOtp(email: String, otp: String, newPassword: String) {
        functions.getHttpsCallable("resetPasswordWithOtp")
            .call(mapOf("email" to email.trim(), "otp" to otp, "newPassword" to newPassword)).await()
    }

    fun signOut() = auth.signOut()
}
