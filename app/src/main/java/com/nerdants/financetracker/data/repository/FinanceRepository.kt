// app/src/main/java/com/example/financetracker/data/repository/FinanceRepository.kt
package com.nerdants.financetracker.data.repository

import com.nerdants.financetracker.data.model.Budget
import com.nerdants.financetracker.data.model.Transaction
import com.nerdants.financetracker.data.model.TxType
import com.google.firebase.Timestamp
import com.google.firebase.firestore.CollectionReference
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.QuerySnapshot
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import java.time.LocalDate
import java.time.ZoneId
import java.util.Date

class FinanceRepository(private val db: FirebaseFirestore = FirebaseFirestore.getInstance()) {

    private fun user(uid: String) = db.collection("users").document(uid)
    private fun col(uid: String, name: String): CollectionReference = user(uid).collection(name)

    private fun <T> Query.asFlow(map: (QuerySnapshot) -> T): Flow<T> = callbackFlow {
        val reg = addSnapshotListener { snap, err ->
            if (err != null) { close(err); return@addSnapshotListener }
            if (snap != null) trySend(map(snap))
        }
        awaitClose { reg.remove() }
    }

    // ---------- Streams (real-time + offline cache) ----------
    fun transactions(uid: String): Flow<List<Transaction>> =
        col(uid, "transactions").orderBy("date", Query.Direction.DESCENDING)
            .asFlow { it.toObjects(Transaction::class.java) }

    fun categories(uid: String): Flow<List<String>> =
        col(uid, "categories").asFlow { s -> s.documents.mapNotNull { it.getString("name") } }

    fun budgets(uid: String): Flow<List<Budget>> =
        col(uid, "budgets").asFlow { it.toObjects(Budget::class.java) }

    // ---------- Writes ----------
    // Writes are NOT awaited: with offline persistence the Task only completes once the
    // server acknowledges, which would block the UI while offline. The local cache updates
    // immediately and the snapshot listeners above fire right away.
    fun addTransaction(
        uid: String, amount: Double, type: TxType, category: String,
        date: LocalDate, note: String, onError: (Throwable) -> Unit
    ) {
        val ts = Timestamp(Date.from(date.atStartOfDay(ZoneId.systemDefault()).toInstant()))
        val data = mapOf(
            "amount" to amount, "type" to type.name, "category" to category,
            "date" to ts, "note" to note
        )
        col(uid, "transactions").document().set(data).addOnFailureListener(onError)
    }

    fun deleteTransaction(uid: String, id: String, onError: (Throwable) -> Unit) {
        col(uid, "transactions").document(id).delete().addOnFailureListener(onError)
    }

    fun addCategory(uid: String, name: String, onError: (Throwable) -> Unit) {
        col(uid, "categories").document(name.trim().lowercase())
            .set(mapOf("name" to name.trim())).addOnFailureListener(onError)
    }

    /** category == null -> overall budget. */
    fun setBudget(uid: String, category: String?, limit: Double, onError: (Throwable) -> Unit) {
        val id = category?.trim()?.lowercase() ?: OVERALL_ID
        col(uid, "budgets").document(id)
            .set(mapOf("category" to (category?.trim() ?: ""), "limit" to limit))
            .addOnFailureListener(onError)
    }

    fun deleteBudget(uid: String, id: String, onError: (Throwable) -> Unit) {
        col(uid, "budgets").document(id).delete().addOnFailureListener(onError)
    }

    companion object {
        // Category names cannot contain "_" (see Validators), so this id can never collide.
        const val OVERALL_ID = "_overall"
    }
}
