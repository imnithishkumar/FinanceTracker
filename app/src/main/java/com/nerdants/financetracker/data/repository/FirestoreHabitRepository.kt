// app/src/main/java/com/nerdants/financetracker/data/repository/FirestoreHabitRepository.kt
package com.nerdants.financetracker.data.repository

import android.util.Log
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.Source
import com.nerdants.financetracker.domain.model.FrequencyType
import com.nerdants.financetracker.domain.model.Habit
import com.nerdants.financetracker.domain.model.Schedule
import com.nerdants.financetracker.domain.repository.CloudHabitRepository
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.time.LocalDate

/**
 * users/{uid}/habitList/{id}: one document per habit, ticked days included ("days" = epoch days). One document keeps
 * the number of reads small (free plan) and deletes a habit together with its ticks. Firestore's own cache makes it
 * work offline, so ordinary writes are not awaited.
 */
class FirestoreHabitRepository(
    private val uid: () -> String,
    private val db: FirebaseFirestore = FirebaseFirestore.getInstance()
) : CloudHabitRepository {

    private fun col() = db.collection("users").document(uid()).collection("habitList")

    private fun docs(): Flow<List<DocumentSnapshot>> = callbackFlow {
        val reg = col().addSnapshotListener { snap, err ->
            if (err != null) close(err) else if (snap != null) trySend(snap.documents)
        }
        awaitClose { reg.remove() }
    }

    override fun observeHabits(): Flow<List<Habit>> = docs().map { l -> l.map { it.toHabit() }.sortedWith(ORDER) }
    override fun observeCompletions(): Flow<Map<String, Set<LocalDate>>> = docs().map { l -> l.associate { it.id to it.days() } }

    override suspend fun allHabits(): List<Habit> = col().get().await().documents.map { it.toHabit() }.sortedWith(ORDER)
    override suspend fun getHabit(id: String): Habit? = read(id)?.toHabit()
    override suspend fun completedDays(habitId: String): Set<LocalDate> = read(habitId)?.days().orEmpty()

    /** Merge keeps the ticked days when a habit is edited. */
    override suspend fun upsertHabit(habit: Habit) = col().document(habit.id).set(habit.toMap(), SetOptions.merge()).logged()
    override suspend fun deleteHabit(id: String) = col().document(id).delete().logged()

    override suspend fun setCompleted(habitId: String, date: LocalDate, completed: Boolean) {
        val day = date.toEpochDay()
        col().document(habitId)
            .update("days", if (completed) FieldValue.arrayUnion(day) else FieldValue.arrayRemove(day)).logged()
    }

    override suspend fun importIfAbsent(habits: List<Habit>, completions: Map<String, Set<LocalDate>>): Int {
        val existing = col().get().await().documents.map { it.id }.toSet()
        val fresh = habits.filter { it.id !in existing }
        upload(fresh, completions)
        return fresh.size
    }

    override suspend fun isEmptyOnServer(): Boolean = col().get(Source.SERVER).await().isEmpty

    override suspend fun upload(habits: List<Habit>, completions: Map<String, Set<LocalDate>>) {
        habits.chunked(200).forEach { chunk ->
            val b = db.batch()
            chunk.forEach { h ->
                val days = completions[h.id].orEmpty().map { it.toEpochDay() }
                val data = h.toMap() + if (days.isEmpty()) emptyMap() else mapOf("days" to FieldValue.arrayUnion(*days.toTypedArray()))
                b.set(col().document(h.id), data, SetOptions.merge())
            }
            b.commit().await()
        }
    }

    /** The cache is up to date while the screen is open, and it answers at once when offline. */
    private suspend fun read(id: String): DocumentSnapshot? {
        val ref: DocumentReference = col().document(id)
        val cached = try { ref.get(Source.CACHE).await() } catch (e: FirebaseFirestoreException) { null }
        return (if (cached?.exists() == true) cached else ref.get().await()).takeIf { it.exists() }
    }

    private fun com.google.android.gms.tasks.Task<Void>.logged() { addOnFailureListener { Log.w("Habits", "Write failed", it) } }

    private fun Habit.toMap(): Map<String, Any> = mapOf(
        "name" to name, "icon" to iconKey, "color" to colorArgb.toLong(), "frequency" to schedule.type.name,
        "daysMask" to schedule.daysMask, "timesPerWeek" to schedule.timesPerWeek,
        "reminder" to (reminderMinuteOfDay ?: NO_REMINDER), "createdOn" to createdOn.toString(), "sortOrder" to sortOrder
    )

    private fun DocumentSnapshot.int(field: String, default: Int) = getLong(field)?.toInt() ?: default

    private fun DocumentSnapshot.toHabit() = Habit(
        id = id, name = getString("name").orEmpty(), iconKey = getString("icon") ?: "check", colorArgb = int("color", DEFAULT_COLOR),
        schedule = Schedule(
            FrequencyType.entries.firstOrNull { it.name == getString("frequency") } ?: FrequencyType.DAILY,
            daysMask = int("daysMask", 0), timesPerWeek = int("timesPerWeek", 1)
        ),
        reminderMinuteOfDay = int("reminder", NO_REMINDER).takeIf { it in 0..1439 },
        createdOn = runCatching { LocalDate.parse(getString("createdOn")) }.getOrDefault(LocalDate.now()),
        sortOrder = int("sortOrder", 0)
    )

    private fun DocumentSnapshot.days(): Set<LocalDate> =
        (get("days") as? List<*>).orEmpty().mapNotNull { (it as? Number)?.toLong()?.let(LocalDate::ofEpochDay) }.toSet()

    private companion object {
        const val NO_REMINDER = -1
        const val DEFAULT_COLOR = 0xFF00897B.toInt()
        val ORDER = compareBy<Habit>({ it.sortOrder }, { it.createdOn }, { it.name.lowercase() })
    }
}
