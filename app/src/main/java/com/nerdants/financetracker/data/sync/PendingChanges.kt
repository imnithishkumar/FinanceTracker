// app/src/main/java/com/nerdants/financetracker/data/sync/PendingChanges.kt
package com.nerdants.financetracker.data.sync

import android.content.SharedPreferences
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** How many changes a user has made on this phone, and how many of them the server has answered. */
data class ChangeCount(val made: Long = 0, val sent: Long = 0) {
    val waiting: Int get() = (made - sent).coerceIn(0, Int.MAX_VALUE.toLong()).toInt()
}

interface ChangeCountStore {
    fun load(uid: String): ChangeCount
    fun save(uid: String, count: ChangeCount)
}

class PrefsChangeCountStore(private val prefs: SharedPreferences) : ChangeCountStore {
    override fun load(uid: String) = ChangeCount(prefs.getLong("made_$uid", 0), prefs.getLong("sent_$uid", 0))
    override fun save(uid: String, count: ChangeCount) =
        prefs.edit().putLong("made_$uid", count.made).putLong("sent_$uid", count.sent).apply()
}

/**
 * Counts the changes that are only on this phone so far. Firestore keeps the changes themselves, also when the app is
 * closed, but does not tell how many there are. The count is stored too, so it is right after a restart.
 *
 * [awaitServer] returns when the server has answered every change queued before the call, including those of an earlier
 * run of the app (Firestore's waitForPendingWrites). Offline it simply takes until there is a connection.
 */
class PendingChanges(
    private val store: ChangeCountStore,
    private val scope: CoroutineScope,
    private val uid: () -> String?,
    private val awaitServer: suspend () -> Unit
) {
    private val _waiting = MutableStateFlow(0)
    val waiting: StateFlow<Int> = _waiting.asStateFlow()
    private var watching: Job? = null

    /** A change was queued just now. */
    @Synchronized fun changed() {
        val user = uid() ?: return
        val c = store.load(user)
        store.save(user, c.copy(made = c.made + 1))
        resume()
    }

    /** Shows the signed-in user's count and watches it go down. Call at the start and after signing in. */
    @Synchronized fun resume() {
        _waiting.value = uid()?.let { store.load(it).waiting } ?: 0
        if (_waiting.value > 0 && watching?.isActive != true) watching = scope.launch {
            try { upload() }
            catch (e: CancellationException) { throw e }
            catch (e: Exception) { /* the user changed: resume() is called again after signing in */ }
        }
    }

    /** Returns when nothing is waiting any more. */
    suspend fun upload() {
        while (true) {
            val user = uid() ?: return
            val before = store.load(user)
            if (before.waiting == 0) break
            awaitServer()
            sent(user, before.made)
        }
        resume()
    }

    @Synchronized private fun sent(user: String, upTo: Long) {
        val now = store.load(user)
        store.save(user, now.copy(sent = maxOf(now.sent, upTo)))
        if (uid() == user) _waiting.value = store.load(user).waiting
    }
}
