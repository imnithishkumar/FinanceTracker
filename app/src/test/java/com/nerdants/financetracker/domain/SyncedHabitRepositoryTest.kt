// app/src/test/java/com/nerdants/financetracker/domain/SyncedHabitRepositoryTest.kt
package com.nerdants.financetracker.domain

import com.nerdants.financetracker.data.repository.SyncedHabitRepository
import com.nerdants.financetracker.testutil.FakeCloudHabits
import com.nerdants.financetracker.testutil.FakeHabitRepository
import com.nerdants.financetracker.testutil.TODAY
import com.nerdants.financetracker.testutil.testHabit
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SyncedHabitRepositoryTest {
    private val local = FakeHabitRepository()
    private val cloud = FakeCloudHabits()
    private var moved = false
    private val repo = SyncedHabitRepository(local, cloud, { moved }, { moved = true })

    @Test fun habitsAndTicksAreCopiedAndTheCloudIsUsedAfterwards() = runTest {
        repo.upsertHabit(testHabit("h1")); repo.setCompleted("h1", TODAY, true)
        assertEquals(false, repo.moveToCloud())
        assertEquals(setOf(TODAY), repo.observeCompletions().first()["h1"])
        repo.setCompleted("h1", TODAY.minusDays(1), true)
        assertEquals(2, cloud.completedDays("h1").size)
        assertEquals("the phone's copy stays as it was", 1, local.completedDays("h1").size)
    }

    @Test fun offlineEverythingStaysOnThePhone() = runTest {
        repo.upsertHabit(testHabit("h1")); cloud.offline = true
        assertTrue(runCatching { repo.moveToCloud() }.isFailure)
        assertFalse(moved)
        assertEquals(1, repo.allHabits().size)
    }

    @Test fun aNewPhoneGetsTheHabitsOfTheAccount() = runTest {
        cloud.upsertHabit(testHabit("old")); cloud.setCompleted("old", TODAY, true)
        assertEquals(true, repo.moveToCloud())
        assertEquals(listOf("old"), repo.observeHabits().first().map { it.id })
        assertEquals(setOf(TODAY), repo.completedDays("old"))
    }

    @Test fun changesMadeDuringTheCopyAreNotLost() = runTest {
        repo.upsertHabit(testHabit("h1")); repo.upsertHabit(testHabit("h2"))
        cloud.duringUpload = { repo.setCompleted("h1", TODAY, true); repo.deleteHabit("h2") }
        repo.moveToCloud()
        assertEquals(setOf(TODAY), cloud.completedDays("h1"))
        assertEquals(listOf("h1"), cloud.allHabits().map { it.id })
    }
}
