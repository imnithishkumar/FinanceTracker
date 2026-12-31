// app/src/main/java/com/nerdants/financetracker/data/repository/FirestoreBridges.kt   (NEW)
package com.nerdants.financetracker.data.repository

import com.nerdants.financetracker.data.model.Habit as FirestoreHabit
import com.nerdants.financetracker.domain.model.Habit
import com.nerdants.financetracker.domain.model.Schedule
import com.nerdants.financetracker.domain.repository.DebtLinkRepository
import com.nerdants.financetracker.domain.repository.LegacyDebt
import com.nerdants.financetracker.domain.repository.LegacyHabitSource
import com.nerdants.financetracker.domain.repository.LegacyHabits
import kotlinx.coroutines.flow.first
import java.time.LocalDate
import java.time.ZoneId

/** Debts stay in Firestore. This class only reads and rewrites their contactId field. */
class FirestoreDebtLinkRepository(
    private val repo: FinanceRepository,
    private val uid: () -> String?,
    private val onError: (Throwable) -> Unit = {}
) : DebtLinkRepository {

    override suspend fun legacyDebts(): List<LegacyDebt> {
        val u = uid() ?: return emptyList()
        return repo.debts(u).first().filter { it.contactId.isBlank() }.map { LegacyDebt(it.id, it.counterparty) }
    }

    override suspend fun linkDebts(debtToContact: Map<String, String>) {
        val u = uid() ?: return
        repo.setDebtContacts(u, debtToContact, onError)
    }

    override suspend fun unlinkContact(contactId: String) {
        val u = uid() ?: return
        val ids = repo.debts(u).first().filter { it.contactId == contactId }.map { it.id }
        repo.setDebtContacts(u, ids.associateWith { "" }, onError)
    }
}

/** Reads the habits the old Firestore implementation stored, so they can be copied into Room once. */
class FirestoreLegacyHabitSource(
    private val repo: FinanceRepository,
    private val uid: () -> String?
) : LegacyHabitSource {

    override suspend fun load(): LegacyHabits {
        val u = uid() ?: return LegacyHabits(emptyList(), emptyMap())
        val old: List<FirestoreHabit> = repo.habits(u).first()
        val logs = repo.habitLogs(u, "1970-01-01").first()
        val byHabit = logs.groupBy { it.habitId }.mapValues { (_, l) ->
            l.mapNotNull { runCatching { LocalDate.parse(it.date) }.getOrNull() }.toSet()
        }
        val zone = ZoneId.systemDefault()
        val habits = old.mapIndexed { i, h ->
            Habit(
                id = h.id, name = h.name.ifBlank { "Habit" }.take(40), iconKey = "check", colorArgb = LEGACY_COLOR,
                schedule = Schedule.daily(), reminderMinuteOfDay = null,
                createdOn = h.createdAt.toDate().toInstant().atZone(zone).toLocalDate(), sortOrder = i
            )
        }
        return LegacyHabits(habits, byHabit)
    }

    private companion object { const val LEGACY_COLOR = 0xFF00897B.toInt() }
}
