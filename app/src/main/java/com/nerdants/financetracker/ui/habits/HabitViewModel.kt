// app/src/main/java/com/nerdants/financetracker/ui/habits/HabitViewModel.kt   (NEW)
package com.nerdants.financetracker.ui.habits

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.auth.FirebaseAuth
import com.nerdants.financetracker.data.model.Habit
import com.nerdants.financetracker.data.repository.FinanceRepository
import com.nerdants.financetracker.util.toFriendlyMessage
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.time.LocalDate

data class HabitUi(
    val habit: Habit,
    val doneToday: Boolean,
    val streak: Int,              // consecutive days ending today (or yesterday if today isn't ticked yet)
    val totalDays: Int,           // completed days in the loaded window
    val last7: List<Boolean>      // oldest -> today
)

/** Streak survives until the day ends: if today isn't done yet, count back from yesterday. */
fun currentStreak(done: Set<LocalDate>, today: LocalDate): Int {
    var d = if (today in done) today else today.minusDays(1)
    var n = 0
    while (d in done) { n++; d = d.minusDays(1) }
    return n
}

class HabitViewModel : ViewModel() {
    private val repo = FinanceRepository()
    private val uid: String = requireNotNull(FirebaseAuth.getInstance().currentUser?.uid) { "Not signed in" }
    private val since = LocalDate.now().minusDays(400).toString()   // streaks are capped at ~400 days

    private val _today = MutableStateFlow(LocalDate.now())
    val today: StateFlow<LocalDate> = _today.asStateFlow()

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()
    fun clearMessage() { _message.value = null }
    private val onError: (Throwable) -> Unit = { _message.value = it.toFriendlyMessage() }

    private val habits = repo.habits(uid).catch { _message.value = it.toFriendlyMessage(); emit(emptyList()) }
    private val logs = repo.habitLogs(uid, since).catch { emit(emptyList()) }

    val items: StateFlow<List<HabitUi>> = combine(habits, logs, _today) { hs, ls, today ->
        val doneByHabit: Map<String, Set<LocalDate>> = ls.groupBy { it.habitId }.mapValues { (_, v) ->
            v.mapNotNull { runCatching { LocalDate.parse(it.date) }.getOrNull() }.toSet()
        }
        hs.map { h ->
            val done = doneByHabit[h.id].orEmpty()
            HabitUi(
                habit = h,
                doneToday = today in done,
                streak = currentStreak(done, today),
                totalDays = done.size,
                last7 = (6 downTo 0).map { today.minusDays(it.toLong()) in done }
            )
        }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    init {
        // Roll "today" over at midnight while the app stays open (also refreshed on resume by the screen).
        viewModelScope.launch { while (true) { delay(60_000); refreshToday() } }
    }

    fun refreshToday() {
        val t = LocalDate.now()
        if (t != _today.value) _today.value = t
    }

    fun addHabit(name: String) = repo.addHabit(uid, name, onError)
    fun deleteHabit(id: String) = repo.deleteHabit(uid, id, onError)
    fun setDone(habitId: String, done: Boolean) = repo.setHabitDone(uid, habitId, _today.value, done, onError)
}
