package com.nerdants.financetracker.util

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.launch
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test

class LiveLoadsTest {
    private val scope = CoroutineScope(Dispatchers.Unconfined + Job())
    private val errors = mutableListOf<Throwable>()
    private val seen = mutableListOf<LoadState>()
    private val loads = LiveLoads(setOf("tx", "acc")) { errors += it }

    @After fun tearDown() = scope.cancel()

    private fun <T> collect(key: String, into: MutableList<T>, source: () -> Flow<T>) { scope.launch { loads.watch(key, source).collect { into += it } } }
    private fun observe() { scope.launch { loads.state.collect { seen += it } } }

    @Test fun readyOnlyWhenEverySourceHasArrived() {
        val tx = MutableSharedFlow<Int>(); val acc = MutableSharedFlow<Int>()
        observe(); collect("tx", mutableListOf()) { tx }; collect("acc", mutableListOf()) { acc }
        assertEquals(LoadState.LOADING, seen.last())
        scope.launch { tx.emit(1) }
        assertEquals(LoadState.LOADING, seen.last())
        scope.launch { acc.emit(1) }
        assertEquals(LoadState.READY, seen.last())
    }

    @Test fun aFailureIsReportedAndEmitsNoFakeEmptyValue() {
        val values = mutableListOf<Int>()
        observe(); collect("tx", values) { flow { throw IllegalStateException("offline") } }
        assertEquals(LoadState.ERROR, seen.last())
        assertEquals(1, errors.size)
        assertEquals(emptyList<Int>(), values)
    }

    @Test fun retryStartsTheSourcesAgain() {
        var broken = true
        val live = MutableSharedFlow<Int>(replay = 1).also { it.tryEmit(7) }
        val values = mutableListOf<Int>()
        observe()
        collect("tx", values) { flow { if (broken) throw IllegalStateException("offline"); emitAll(live) } }
        collect("acc", mutableListOf()) { live }
        assertEquals(LoadState.ERROR, seen.last())
        broken = false
        loads.retry()
        assertEquals(LoadState.READY, seen.last())
        assertEquals(listOf(7), values)
    }
}
