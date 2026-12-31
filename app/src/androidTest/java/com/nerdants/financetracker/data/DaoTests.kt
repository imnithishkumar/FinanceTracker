// app/src/androidTest/java/com/nerdants/financetracker/data/DaoTests.kt   (NEW)
package com.nerdants.financetracker.data

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.nerdants.financetracker.data.local.AppDatabase
import com.nerdants.financetracker.data.local.entity.ContactEntity
import com.nerdants.financetracker.data.local.entity.HabitCompletionEntity
import com.nerdants.financetracker.data.local.entity.HabitEntity
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

private fun contact(id: String, uid: String = "u1", name: String = "Asha", phoneKey: String = "9876543210", lookup: String? = null) =
    ContactEntity(id, uid, name, phoneKey, phoneKey, null, null, lookup, "MANUAL", false, 1L, 1L)

private fun habit(id: String, uid: String = "u1", name: String = "Read") =
    HabitEntity(id, uid, name, "star", 0, "DAILY", 0, 1, null, 20_000L, 0)

@RunWith(AndroidJUnit4::class)
class ContactDaoTest {
    private lateinit var db: AppDatabase
    private val dao get() = db.contactDao()

    @Before fun setUp() { db = AppDatabase.inMemory(ApplicationProvider.getApplicationContext()) }
    @After fun tearDown() = db.close()

    @Test fun upsertThenObserveReturnsTheRowSortedByNameIgnoringCase() = runTest {
        dao.upsert(contact("2", name = "ben")); dao.upsert(contact("1", name = "Asha", phoneKey = "1111111111"))
        assertEquals(listOf("Asha", "ben"), dao.observeAll("u1").first().map { it.name })
    }

    @Test fun upsertTwiceUpdatesInsteadOfDuplicating() = runTest {
        dao.upsert(contact("1")); dao.upsert(contact("1", name = "Asha K"))
        val all = dao.observeAll("u1").first()
        assertEquals(1, all.size); assertEquals("Asha K", all.single().name)
    }

    @Test fun rowsAreIsolatedPerSignedInUser() = runTest {
        dao.upsert(contact("1", uid = "u1")); dao.upsert(contact("2", uid = "u2", phoneKey = "2222222222"))
        assertEquals(listOf("1"), dao.observeAll("u1").first().map { it.id })
        assertNull(dao.get("u1", "2")); assertEquals(0, dao.delete("u1", "2"))        // cannot delete another user's row
        assertNotNull(dao.get("u2", "2"))
    }

    @Test fun findByPhoneKeyExcludesTheContactBeingEdited() = runTest {
        dao.upsert(contact("1"))
        assertEquals("1", dao.findByPhoneKey("u1", "9876543210", excludeId = "other")?.id)
        assertNull(dao.findByPhoneKey("u1", "9876543210", excludeId = "1"))
        assertNull(dao.findByPhoneKey("u2", "9876543210", excludeId = ""))
    }

    @Test fun findByNameIgnoresCase() = runTest {
        dao.upsert(contact("1", name = "Ravi"))
        assertEquals("1", dao.findByName("u1", "RAVI")?.id)
    }

    @Test fun deviceLinkedAndMissingFlag() = runTest {
        dao.upsert(contact("1", lookup = "k1")); dao.upsert(contact("2", phoneKey = "2222222222"))
        assertEquals(listOf("1"), dao.deviceLinked("u1").map { it.id })
        assertEquals(1, dao.setDeviceMissing("u1", "1", true, now = 9L))
        assertTrue(dao.get("u1", "1")!!.deviceMissing); assertEquals(9L, dao.get("u1", "1")!!.updatedAt)
    }

    @Test fun deleteRemovesTheRow() = runTest {
        dao.upsert(contact("1"))
        assertEquals(1, dao.delete("u1", "1")); assertTrue(dao.observeAll("u1").first().isEmpty())
    }
}

@RunWith(AndroidJUnit4::class)
class HabitDaoTest {
    private lateinit var db: AppDatabase
    private val dao get() = db.habitDao()

    @Before fun setUp() { db = AppDatabase.inMemory(ApplicationProvider.getApplicationContext()) }
    @After fun tearDown() = db.close()

    @Test fun upsertAndObserveHabits() = runTest {
        dao.upsert(habit("1")); dao.upsert(habit("1", name = "Read more"))
        val all = dao.observeHabits("u1").first()
        assertEquals(1, all.size); assertEquals("Read more", all.single().name)
    }

    @Test fun tickingTheSameDayTwiceKeepsOneRow() = runTest {
        dao.upsert(habit("1"))
        assertTrue(dao.insertCompletion(HabitCompletionEntity("1", 20_000L)) != -1L)
        assertEquals(-1L, dao.insertCompletion(HabitCompletionEntity("1", 20_000L)))      // IGNORE on conflict
        assertEquals(listOf(20_000L), dao.completedDays("1"))
    }

    @Test fun unticking() = runTest {
        dao.upsert(habit("1")); dao.insertCompletion(HabitCompletionEntity("1", 20_000L))
        assertEquals(1, dao.deleteCompletion("1", 20_000L)); assertEquals(0, dao.deleteCompletion("1", 20_000L))
        assertTrue(dao.completedDays("1").isEmpty())
    }

    @Test fun deletingAHabitCascadesToItsCompletions() = runTest {
        dao.upsert(habit("1")); dao.insertCompletion(HabitCompletionEntity("1", 20_000L))
        dao.delete("u1", "1")
        assertTrue(dao.observeCompletions("u1").first().isEmpty())
    }

    @Test fun completionsOfOtherUsersAreNotVisible() = runTest {
        dao.upsert(habit("1", uid = "u1")); dao.upsert(habit("2", uid = "u2"))
        dao.insertCompletion(HabitCompletionEntity("1", 20_000L)); dao.insertCompletion(HabitCompletionEntity("2", 20_001L))
        assertEquals(listOf("1"), dao.observeCompletions("u1").first().map { it.habitId })
        assertEquals(listOf("2"), dao.getAll("u2").map { it.id })
    }

    @Test fun cannotDeleteAnotherUsersHabit() = runTest {
        dao.upsert(habit("1", uid = "u1"))
        assertEquals(0, dao.delete("u2", "1")); assertNotNull(dao.get("u1", "1"))
    }

    @Test fun importInsertsOnlyMissingRowsAndNeverOverwrites() = runTest {
        dao.upsert(habit("1", name = "Edited by user"))
        val ids = dao.insertHabitsIfAbsent(listOf(habit("1", name = "Old name"), habit("2")))
        assertEquals(listOf(-1L), ids.filter { it == -1L })                                // the existing one was skipped
        assertEquals("Edited by user", dao.get("u1", "1")!!.name)
        val c = dao.insertCompletionsIfAbsent(listOf(HabitCompletionEntity("2", 1L), HabitCompletionEntity("2", 1L)))
        assertEquals(1, c.count { it != -1L })
        assertFalse(dao.completedDays("2").isEmpty())
    }

    @Test fun habitsKeepTheirSortOrder() = runTest {
        dao.upsert(habit("a").copy(sortOrder = 2)); dao.upsert(habit("b").copy(sortOrder = 1))
        assertEquals(listOf("b", "a"), dao.observeHabits("u1").first().map { it.id })
    }
}
