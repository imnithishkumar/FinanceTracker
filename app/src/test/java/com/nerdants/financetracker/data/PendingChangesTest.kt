package com.nerdants.financetracker.data

import com.nerdants.financetracker.data.sync.ChangeCount
import com.nerdants.financetracker.data.sync.ChangeCountStore
import com.nerdants.financetracker.data.sync.PendingChanges
import com.nerdants.financetracker.data.sync.SyncNote
import com.nerdants.financetracker.data.sync.syncNotes
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class PendingChangesTest {
    private class Store : ChangeCountStore {
        val counts = mutableMapOf<String, ChangeCount>()
        override fun load(uid: String) = counts[uid] ?: ChangeCount()
        override fun save(uid: String, count: ChangeCount) { counts[uid] = count }
    }
    private val store = Store()
    private var user: String? = "me"
    private var server = CompletableDeferred<Unit>()
    private fun TestScope.pending() = PendingChanges(store, backgroundScope, { user }) { server.await() }

    @Test fun offlineChangesAreCountedAndCleared() = runTest {
        val p = pending()
        p.changed(); p.changed(); p.changed(); runCurrent()
        assertEquals(3, p.waiting.value)
        server.complete(Unit); runCurrent()
        assertEquals(0, p.waiting.value)
    }

    @Test fun aChangeMadeDuringTheUploadStillCounts() = runTest {
        val p = pending()
        p.changed(); runCurrent()
        p.changed()                                   // after the first question to the server
        val first = server; server = CompletableDeferred()
        first.complete(Unit); runCurrent()
        assertEquals(1, p.waiting.value)
        server.complete(Unit); runCurrent()
        assertEquals(0, p.waiting.value)
    }

    @Test fun theCountSurvivesARestartAndBelongsToOneUser() = runTest {
        pending().changed()
        val restarted = pending(); restarted.resume(); runCurrent()
        assertEquals(1, restarted.waiting.value)
        user = "other"; restarted.resume()
        assertEquals(0, restarted.waiting.value)
        user = null; restarted.changed()
        assertEquals(0, restarted.waiting.value)
    }

    private fun notes(steps: suspend TestScope.(MutableStateFlow<Boolean>, MutableStateFlow<Int>) -> Unit): List<SyncNote> {
        val seen = mutableListOf<SyncNote>()
        runTest {
            val online = MutableStateFlow(true); val waiting = MutableStateFlow(0)
            backgroundScope.launch { syncNotes(online, waiting).toList(seen) }
            runCurrent(); steps(online, waiting); advanceTimeBy(10_000); runCurrent()
        }
        return seen
    }

    @Test fun anOfflineSpellIsToldFromStartToEnd() = assertEquals(
        listOf(SyncNote.None, SyncNote.Offline(0), SyncNote.Offline(1), SyncNote.Offline(2), SyncNote.Uploading(2), SyncNote.Saved, SyncNote.None),
        notes { online, waiting ->
            online.value = false; advanceTimeBy(2_000)
            waiting.value = 1; runCurrent(); waiting.value = 2; runCurrent()
            online.value = true; runCurrent(); waiting.value = 0
        }
    )

    @Test fun nothingIsSaidWhenAllIsWell() = assertEquals(
        listOf<SyncNote>(SyncNote.None),
        notes { online, waiting ->
            waiting.value = 1; advanceTimeBy(800); waiting.value = 0; runCurrent()          // an ordinary save
            online.value = false; advanceTimeBy(500); online.value = true; runCurrent()     // a short gap
        }
    )

    @Test fun offlineWithoutChangesEndsSilently() = assertEquals(
        listOf(SyncNote.None, SyncNote.Offline(0), SyncNote.None),
        notes { online, _ -> online.value = false; advanceTimeBy(2_000); online.value = true }
    )

    @Test fun wording() {
        assertEquals("Offline. 1 change saved on this phone.", SyncNote.Offline(1).text)
        assertEquals("Uploading 3 changes…", SyncNote.Uploading(3).text)
    }
}
