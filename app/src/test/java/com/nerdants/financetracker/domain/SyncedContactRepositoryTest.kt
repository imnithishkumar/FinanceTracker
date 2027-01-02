package com.nerdants.financetracker.domain

import com.nerdants.financetracker.data.repository.SyncedContactRepository
import com.nerdants.financetracker.domain.model.ContactSource
import com.nerdants.financetracker.testutil.FakeCloudContacts
import com.nerdants.financetracker.testutil.FakeContactRepository
import com.nerdants.financetracker.testutil.testContact
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SyncedContactRepositoryTest {
    private val local = FakeContactRepository()
    private val cloud = FakeCloudContacts()
    private var moved = false
    private val repo = SyncedContactRepository(local, cloud, { moved }, { moved = true })
    private val linked = testContact("a", "Asha", "9876543210").copy(deviceContactId = 7, deviceLookupKey = "key", source = ContactSource.DEVICE)

    @Test fun peopleAreCopiedWithoutThePhoneLinkButThisPhoneKeepsIt() = runTest {
        repo.upsert(linked); repo.moveToCloud()
        assertTrue(moved)
        assertNull(cloud.people.value.single().deviceLookupKey)
        assertEquals("key", repo.getContact("a")?.deviceLookupKey)
        assertEquals(listOf("a"), repo.deviceLinked().map { it.id })
    }

    @Test fun offlineEverythingStaysOnThePhone() = runTest {
        repo.upsert(linked); cloud.offline = true
        assertTrue(runCatching { repo.moveToCloud() }.isFailure)
        assertFalse(moved)
        assertEquals("Asha", repo.observeContacts().first().single().name)
    }

    @Test fun aNewPhoneShowsThePeopleOfTheAccount() = runTest {
        cloud.save(linked); repo.moveToCloud()
        assertEquals("Asha", repo.getContact("a")?.name)
        assertEquals("a", repo.findByPhoneKey("9876543210", excludeId = "")?.id)
        assertEquals(emptyList<String>(), repo.deviceLinked().map { it.id })
    }

    @Test fun laterChangesReachTheAccount() = runTest {
        repo.moveToCloud()
        repo.upsert(testContact("b", "Bala")); repo.upsert(testContact("c", "Chitra")); repo.delete("b")
        assertEquals(listOf("Chitra"), cloud.people.value.map { it.name })
    }

    @Test fun changesMadeDuringTheCopyAreNotLost() = runTest {
        repo.upsert(linked); repo.upsert(testContact("b", "Bala"))
        cloud.duringUpload = { repo.delete("b"); repo.upsert(linked.copy(name = "Asha R")) }
        repo.moveToCloud()
        assertEquals(listOf("Asha R"), cloud.people.value.map { it.name })
    }
}
