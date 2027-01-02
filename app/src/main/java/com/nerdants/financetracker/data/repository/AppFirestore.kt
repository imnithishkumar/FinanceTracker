// app/src/main/java/com/nerdants/financetracker/data/repository/AppFirestore.kt
package com.nerdants.financetracker.data.repository

import com.google.android.gms.tasks.Task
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

/** Told about every change right after it was queued on this phone (see PendingChanges). Set once in FinanceApp. */
@Volatile var onChangeQueued: () -> Unit = {}

/** For writes nobody waits for: they are safe on this phone at once and reach the server when there is a connection. */
internal fun Task<Void>.queued(onError: (Throwable) -> Unit) {
    addOnFailureListener(onError)
    onChangeQueued()
}
