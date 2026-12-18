// app/src/main/java/com/example/financetracker/util/ErrorMapper.kt
package com.nerdants.financetracker.util

import com.google.firebase.FirebaseNetworkException
import com.google.firebase.FirebaseTooManyRequestsException
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.FirebaseAuthWeakPasswordException
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.functions.FirebaseFunctionsException

fun Throwable.toFriendlyMessage(): String = when (this) {
    is FirebaseAuthWeakPasswordException -> "Password is too weak. Use at least 6 characters."
    is FirebaseAuthInvalidCredentialsException -> "Incorrect email or password."
    is FirebaseAuthInvalidUserException -> "This account does not exist or has been disabled."
    is FirebaseAuthUserCollisionException -> "An account with this email already exists."
    is FirebaseNetworkException -> "No internet connection. Please try again."
    is FirebaseTooManyRequestsException -> "Too many attempts. Please wait a moment and retry."
    is FirebaseFunctionsException -> when (code) {
        FirebaseFunctionsException.Code.UNAVAILABLE -> "Server unreachable. Check your connection."
        FirebaseFunctionsException.Code.NOT_FOUND -> "Cloud Function not deployed yet (needs Blaze plan)."
        FirebaseFunctionsException.Code.INTERNAL -> "Server error. Please try again later."
        else -> message ?: "Request failed."
    }
    is FirebaseFirestoreException -> when (code) {
        FirebaseFirestoreException.Code.PERMISSION_DENIED -> "Permission denied. Check Firestore rules and sign-in."
        FirebaseFirestoreException.Code.UNAVAILABLE -> "Offline. Changes will sync when you reconnect."
        else -> message ?: "Database error."
    }
    else -> message ?: "Something went wrong."
}
