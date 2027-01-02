// app/src/main/java/com/nerdants/financetracker/data/sync/SyncNote.kt
package com.nerdants.financetracker.data.sync

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.transformLatest

/** What the line under the balance says. Nothing at all as long as everything works. */
sealed interface SyncNote {
    data object None : SyncNote
    data class Offline(val waiting: Int) : SyncNote
    data class Uploading(val waiting: Int) : SyncNote
    data object Saved : SyncNote

    val text: String get() = when (this) {
        None -> ""
        is Offline -> if (waiting == 0) "Offline. You can keep adding entries." else "Offline. ${changes(waiting)} saved on this phone."
        is Uploading -> "Uploading ${changes(waiting)}…"
        Saved -> "All changes saved to your account"
    }

    companion object {
        fun changes(n: Int) = if (n == 1) "1 change" else "$n changes"
    }
}

/**
 * Turns connection and [waiting] changes into a note. Short gaps in the connection and uploads that take a moment, which is
 * nearly all of them, show nothing. "All changes saved" appears only after a note about waiting changes, and then leaves.
 */
@OptIn(ExperimentalCoroutinesApi::class)
fun syncNotes(online: Flow<Boolean>, waiting: Flow<Int>): Flow<SyncNote> = flow {
    var shown: SyncNote = SyncNote.None
    var owed = false                                 // a note said that changes are waiting
    combine(online, waiting) { o, w -> o to w }.distinctUntilChanged().transformLatest { (isOnline, n) ->
        when {
            !isOnline -> { if (shown == SyncNote.None) delay(1_500); emit(SyncNote.Offline(n)) }
            n > 0 -> { if (shown == SyncNote.None) delay(4_000); emit(SyncNote.Uploading(n)) }
            owed -> { emit(SyncNote.Saved); delay(3_500); emit(SyncNote.None) }
            else -> emit(SyncNote.None)
        }
    }.collect {
        shown = it
        owed = when (it) { is SyncNote.Offline -> it.waiting > 0 || owed; is SyncNote.Uploading -> true; else -> false }
        emit(it)
    }
}.distinctUntilChanged()
