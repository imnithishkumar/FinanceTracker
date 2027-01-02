// app/src/main/java/com/nerdants/financetracker/ui/habits/HabitsViewModel.kt   (REPLACE the old Firestore HabitViewModel.kt; delete that file)
package com.nerdants.financetracker.ui.habits

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nerdants.financetracker.domain.habits.DashboardData
import com.nerdants.financetracker.domain.usecase.DeleteHabitUseCase
import com.nerdants.financetracker.domain.usecase.HabitDraft
import com.nerdants.financetracker.domain.usecase.ImportLegacyHabitsUseCase
import com.nerdants.financetracker.domain.usecase.ObserveDashboardUseCase
import com.nerdants.financetracker.domain.usecase.SaveHabitUseCase
import com.nerdants.financetracker.domain.usecase.ToggleCompletionUseCase
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.time.LocalDate
import java.time.YearMonth

sealed interface HabitsUiState {
    data object Loading : HabitsUiState
    data class Content(val data: DashboardData) : HabitsUiState
    data class Error(val message: String) : HabitsUiState
}

private const val CLOUD_TIMEOUT_MS = 20_000L

class HabitsViewModel(
    observeDashboard: ObserveDashboardUseCase,
    private val saveHabit: SaveHabitUseCase,
    private val deleteHabit: DeleteHabitUseCase,
    private val toggleCompletion: ToggleCompletionUseCase,
    private val importLegacy: ImportLegacyHabitsUseCase,
    private val legacyImported: () -> Boolean,
    private val markLegacyImported: () -> Unit,
    private val moveToCloud: suspend () -> Unit = {},
    private val clock: () -> LocalDate = { LocalDate.now() }
) : ViewModel() {

    private val today = MutableStateFlow(clock())
    private val monthAnchor = MutableStateFlow(clock())
    private val focusDate = MutableStateFlow(clock())
    private val retryTick = MutableStateFlow(0)

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    /** The day being ticked: today by default, or an earlier day picked by the user. */
    val selectedDate: StateFlow<LocalDate> = focusDate.asStateFlow()

    @OptIn(ExperimentalCoroutinesApi::class)
    val uiState: StateFlow<HabitsUiState> = retryTick
        .flatMapLatest {
            observeDashboard(today, monthAnchor, focusDate)
                .map<DashboardData, HabitsUiState> { HabitsUiState.Content(it) }
                .onStart { emit(HabitsUiState.Loading) }
                .catch { emit(HabitsUiState.Error(it.message ?: "Could not load your habits")) }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HabitsUiState.Loading)

    init {
        // One-time copy of habits stored by the previous (Firestore) version. Nothing is deleted there.
        viewModelScope.launch {
            // Habits used to be stored on this phone only. Offline this gives up after a while and runs at the next start.
            try { withTimeoutOrNull(CLOUD_TIMEOUT_MS) { moveToCloud() } }
            catch (e: CancellationException) { throw e }
            catch (e: Exception) { /* not copied yet: everything keeps working from this phone */ }
            if (!legacyImported()) {
                runCatching { importLegacy() }
                    .onSuccess { if (it.found > 0) markLegacyImported() }     // retry next launch if nothing was readable yet
            }
        }
    }

    /** Call when the screen resumes: the app may have been open across midnight. */
    fun refreshToday() {
        val now = clock()
        if (now == today.value) return
        val followedToday = focusDate.value == today.value
        today.value = now
        if (followedToday) focusDate.value = now
        monthAnchor.value = now
    }

    fun selectDate(date: LocalDate) {
        if (date.isAfter(today.value)) _messages.tryEmit("You can't complete a habit for a future day") else focusDate.value = date
    }

    fun shiftMonth(delta: Int) {
        val next = YearMonth.from(monthAnchor.value).plusMonths(delta.toLong())
        if (next.isAfter(YearMonth.from(today.value))) return
        monthAnchor.value = next.atDay(1)
    }

    fun toggle(habitId: String, completed: Boolean) = launchSafely {
        if (!toggleCompletion(habitId, focusDate.value, completed)) {
            _messages.tryEmit("You can't complete a habit for a future day")
        }
    }

    fun save(draft: HabitDraft, onResult: (SaveHabitUseCase.Result) -> Unit) = launchSafely {
        val result = saveHabit(draft)
        if (result is SaveHabitUseCase.Result.Saved) _messages.tryEmit("Habit saved")
        onResult(result)
    }

    fun delete(id: String) = launchSafely {
        deleteHabit(id)
        _messages.tryEmit("Habit deleted")
    }

    fun retry() { retryTick.value += 1 }

    private fun launchSafely(block: suspend () -> Unit) = viewModelScope.launch {
        try {
            block()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            _messages.tryEmit(e.message ?: "Something went wrong")
        }
    }
}
