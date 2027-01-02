// app/src/test/java/com/nerdants/financetracker/testutil/Fakes.kt   (NEW)
package com.nerdants.financetracker.testutil

import com.nerdants.financetracker.domain.contacts.phoneKey
import com.nerdants.financetracker.domain.model.Contact
import com.nerdants.financetracker.domain.model.ContactSource
import com.nerdants.financetracker.domain.model.DeviceContact
import com.nerdants.financetracker.domain.model.Habit
import com.nerdants.financetracker.domain.model.Schedule
import com.nerdants.financetracker.domain.repository.CloudContactRepository
import com.nerdants.financetracker.domain.repository.CloudHabitRepository
import com.nerdants.financetracker.domain.repository.ContactRepository
import com.nerdants.financetracker.domain.repository.DebtLinkRepository
import com.nerdants.financetracker.domain.repository.DeviceContactsSource
import com.nerdants.financetracker.domain.repository.HabitRepository
import com.nerdants.financetracker.domain.repository.LegacyDebt
import com.nerdants.financetracker.domain.repository.LegacyHabitSource
import com.nerdants.financetracker.domain.repository.LegacyHabits
import com.nerdants.financetracker.domain.repository.ReminderScheduler
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import java.time.LocalDate

val TODAY: LocalDate = LocalDate.of(2026, 12, 28)      // a Monday

fun testHabit(id: String = "h1", schedule: Schedule = Schedule.daily(), created: LocalDate = TODAY.minusDays(60), reminder: Int? = null) =
    Habit(id, "Read", "star", 0xFF00897B.toInt(), schedule, reminder, created)

fun testContact(id: String, name: String, phone: String = "") =
    Contact(id, name, phone, null, null, null, ContactSource.MANUAL, false, 1L, 1L)

class FakeHabitRepository : HabitRepository {
    val habits = MutableStateFlow<List<Habit>>(emptyList())
    val completions = MutableStateFlow<Map<String, Set<LocalDate>>>(emptyMap())
    var failObserving = false

    override fun observeHabits(): Flow<List<Habit>> = flow {
        if (failObserving) error("database is unavailable")
        habits.collect { emit(it) }
    }
    override fun observeCompletions() = completions
    override suspend fun allHabits() = habits.value
    override suspend fun getHabit(id: String) = habits.value.firstOrNull { it.id == id }
    override suspend fun completedDays(habitId: String) = completions.value[habitId].orEmpty()
    override suspend fun upsertHabit(habit: Habit) { habits.value = habits.value.filter { it.id != habit.id } + habit }
    override suspend fun deleteHabit(id: String) {
        habits.value = habits.value.filter { it.id != id }
        completions.value = completions.value - id               // mirrors ON DELETE CASCADE
    }
    override suspend fun setCompleted(habitId: String, date: LocalDate, completed: Boolean) {
        val current = completions.value[habitId].orEmpty()
        completions.value = completions.value + (habitId to if (completed) current + date else current - date)
    }
    override suspend fun importIfAbsent(habits: List<Habit>, completions: Map<String, Set<LocalDate>>): Int {
        val existing = this.habits.value.map { it.id }.toSet()
        val fresh = habits.filter { it.id !in existing }
        this.habits.value = this.habits.value + fresh
        this.completions.value = this.completions.value + completions.mapValues { (k, v) -> this.completions.value[k].orEmpty() + v }
        return fresh.size
    }
}

class FakeCloudHabits(private val store: FakeHabitRepository = FakeHabitRepository()) : CloudHabitRepository, HabitRepository by store {
    val habits get() = store.habits
    val completions get() = store.completions
    var offline = false
    var duringUpload: suspend () -> Unit = {}
    override suspend fun isEmptyOnServer(): Boolean { if (offline) error("offline"); return store.habits.value.isEmpty() }
    override suspend fun upload(habits: List<Habit>, completions: Map<String, Set<LocalDate>>) {
        if (offline) error("offline")
        habits.forEach { h -> store.upsertHabit(h); completions[h.id].orEmpty().forEach { store.setCompleted(h.id, it, true) } }
        duringUpload().also { duringUpload = {} }
    }
}

class FakeContactRepository : ContactRepository {
    val store = MutableStateFlow<List<Contact>>(emptyList())
    override fun observeContacts() = store
    override fun observeContact(id: String) = store.map { l -> l.firstOrNull { it.id == id } }
    override suspend fun getContact(id: String) = store.value.firstOrNull { it.id == id }
    override suspend fun findByPhoneKey(phoneKey: String, excludeId: String) =
        store.value.firstOrNull { phoneKey(it.phone) == phoneKey && it.id != excludeId }
    override suspend fun findByName(name: String) = store.value.firstOrNull { it.name.equals(name, ignoreCase = true) }
    override suspend fun upsert(contact: Contact) { store.value = store.value.filter { it.id != contact.id } + contact }
    override suspend fun delete(id: String) { store.value = store.value.filter { it.id != id } }
    override suspend fun deviceLinked() = store.value.filter { it.deviceLookupKey != null }
    override suspend fun setDeviceMissing(id: String, missing: Boolean, now: Long) {
        store.value = store.value.map { if (it.id == id) it.copy(deviceMissing = missing, updatedAt = now) else it }
    }
}

/** Like the real one it drops what only a phone knows. */
class FakeCloudContacts(private val store: FakeContactRepository = FakeContactRepository()) : CloudContactRepository {
    val people get() = store.store
    var offline = false
    var duringUpload: suspend () -> Unit = {}
    private fun Contact.stripped() = copy(deviceContactId = null, deviceLookupKey = null, source = ContactSource.MANUAL, deviceMissing = false)
    override fun observeContacts() = store.observeContacts()
    override fun save(contact: Contact) { people.value = people.value.filter { it.id != contact.id } + contact.stripped() }
    override fun delete(id: String) { people.value = people.value.filter { it.id != id } }
    override suspend fun upload(contacts: List<Contact>) {
        if (offline) error("offline")
        contacts.forEach(::save)
        duringUpload().also { duringUpload = {} }
    }
}

class FakeDebtLinks(var legacy: List<LegacyDebt> = emptyList()) : DebtLinkRepository {
    var linked: Map<String, String> = emptyMap()
    val unlinked = mutableListOf<String>()
    override suspend fun legacyDebts() = legacy
    override suspend fun linkDebts(debtToContact: Map<String, String>) { linked = debtToContact }
    override suspend fun unlinkContact(contactId: String) { unlinked += contactId }
}

class FakeDeviceContacts(var granted: Boolean = true, val present: MutableMap<String, DeviceContact> = mutableMapOf()) : DeviceContactsSource {
    override fun hasPermission() = granted
    override suspend fun search(query: String, limit: Int) = present.values.filter { it.name.contains(query, true) }
    override suspend fun load(contactId: Long) = present.values.firstOrNull { it.contactId == contactId }
    override suspend fun lookup(lookupKey: String, lastKnownId: Long?) = present[lookupKey]
}

class FakeReminderScheduler : ReminderScheduler {
    val scheduled = mutableListOf<String>()
    val cancelled = mutableListOf<String>()
    override fun schedule(habit: Habit) { scheduled += habit.id }
    override fun cancel(habitId: String) { cancelled += habitId }
    override fun rescheduleAll(habits: List<Habit>) { habits.forEach { if (it.reminderMinuteOfDay != null) schedule(it) } }
}

class FakeLegacyHabits(var data: LegacyHabits = LegacyHabits(emptyList(), emptyMap())) : LegacyHabitSource {
    var loads = 0
    override suspend fun load(): LegacyHabits { loads++; return data }
}

