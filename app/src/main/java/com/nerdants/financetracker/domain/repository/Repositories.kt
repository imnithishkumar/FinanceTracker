// app/src/main/java/com/nerdants/financetracker/domain/repository/Repositories.kt   (NEW)
package com.nerdants.financetracker.domain.repository

import com.nerdants.financetracker.domain.model.Contact
import com.nerdants.financetracker.domain.model.DeviceContact
import com.nerdants.financetracker.domain.model.Habit
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate

interface HabitRepository {
    fun observeHabits(): Flow<List<Habit>>
    /** habitId to the set of days it was completed. */
    fun observeCompletions(): Flow<Map<String, Set<LocalDate>>>
    suspend fun allHabits(): List<Habit>
    suspend fun getHabit(id: String): Habit?
    suspend fun completedDays(habitId: String): Set<LocalDate>
    suspend fun upsertHabit(habit: Habit)
    suspend fun deleteHabit(id: String)
    suspend fun setCompleted(habitId: String, date: LocalDate, completed: Boolean)
    /** Inserts habits and completions that do not exist yet. Returns how many habits were added. */
    suspend fun importIfAbsent(habits: List<Habit>, completions: Map<String, Set<LocalDate>>): Int
}

/** Habits stored in the user's account, so they survive a new phone or a reinstall. */
interface CloudHabitRepository : HabitRepository {
    /** Asks the server, never the cache. Fails when offline. */
    suspend fun isEmptyOnServer(): Boolean
    /** Adds or updates habits and their days and returns once the server has confirmed it. */
    suspend fun upload(habits: List<Habit>, completions: Map<String, Set<LocalDate>>)
}

interface ContactRepository {
    fun observeContacts(): Flow<List<Contact>>
    fun observeContact(id: String): Flow<Contact?>
    suspend fun getContact(id: String): Contact?
    suspend fun findByPhoneKey(phoneKey: String, excludeId: String): Contact?
    suspend fun findByName(name: String): Contact?
    suspend fun upsert(contact: Contact)
    suspend fun delete(id: String)
    suspend fun deviceLinked(): List<Contact>
    suspend fun setDeviceMissing(id: String, missing: Boolean, now: Long)
}

/** People stored in the user's account. Knows nothing of the phone's own contact list. */
interface CloudContactRepository {
    fun observeContacts(): Flow<List<Contact>>
    /** Not waited for: offline the change is kept on the phone and sent later. */
    fun save(contact: Contact)
    fun delete(id: String)
    /** Adds or updates people and returns once the server has confirmed it. Fails or waits when offline. */
    suspend fun upload(contacts: List<Contact>)
}

data class LegacyDebt(val debtId: String, val counterparty: String)

/** The debts live in Firestore. This is the only thing the contact use cases need from there. */
interface DebtLinkRepository {
    suspend fun legacyDebts(): List<LegacyDebt>             // debts that have no contactId yet
    suspend fun linkDebts(debtToContact: Map<String, String>)
    suspend fun unlinkContact(contactId: String)           // clears contactId, keeps the name snapshot
}

interface DeviceContactsSource {
    fun hasPermission(): Boolean
    suspend fun search(query: String, limit: Int = 60): List<DeviceContact>
    suspend fun load(contactId: Long): DeviceContact?
    /** null means the contact no longer exists on the device. */
    suspend fun lookup(lookupKey: String, lastKnownId: Long?): DeviceContact?
}

interface ReminderScheduler {
    fun schedule(habit: Habit)
    fun cancel(habitId: String)
    fun rescheduleAll(habits: List<Habit>)
}

data class LegacyHabits(val habits: List<Habit>, val completions: Map<String, Set<LocalDate>>)

/** Habits stored by the old Firestore-based implementation. */
interface LegacyHabitSource {
    suspend fun load(): LegacyHabits
}
