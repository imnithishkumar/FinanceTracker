// app/src/main/java/com/nerdants/financetracker/FinanceApp.kt
package com.nerdants.financetracker

import android.app.Application
import com.nerdants.financetracker.util.NotificationHelper
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreSettings
import com.google.firebase.firestore.PersistentCacheSettings

class FinanceApp : Application() {
    override fun onCreate() {
        super.onCreate()
        // Offline support: persistent local cache (reads/writes work offline, sync when back online).
        // Must run before any other Firestore call.
        val settings = FirebaseFirestoreSettings.Builder()
            .setLocalCacheSettings(PersistentCacheSettings.newBuilder().build())
            .build()
        FirebaseFirestore.getInstance().firestoreSettings = settings
        NotificationHelper.createChannel(this)
    }
}
