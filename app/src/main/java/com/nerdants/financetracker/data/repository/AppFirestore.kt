// app/src/main/java/com/nerdants/financetracker/data/repository/AppFirestore.kt
package com.nerdants.financetracker.data.repository

import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreSettings
import com.google.firebase.firestore.PersistentCacheSettings

/**
 * The app's only way to Firestore. Offline support has to be set before the first call, and whoever comes first (the
 * warm-up in FinanceApp, a screen or a background worker) does that here. The others wait for it.
 */
val appFirestore: FirebaseFirestore by lazy {
    FirebaseFirestore.getInstance().apply {
        firestoreSettings = FirebaseFirestoreSettings.Builder()
            .setLocalCacheSettings(PersistentCacheSettings.newBuilder().build())
            .build()
    }
}
