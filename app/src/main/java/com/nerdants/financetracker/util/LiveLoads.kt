// app/src/main/java/com/nerdants/financetracker/util/LiveLoads.kt
package com.nerdants.financetracker.util

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.transform
import kotlinx.coroutines.flow.update

enum class LoadState { LOADING, READY, ERROR }

/**
 * Tracks whether the live data behind a screen has arrived, so "still loading" and "failed" are never shown as an
 * amount of zero. A failed stream keeps its last values and is started again by [retry].
 */
class LiveLoads(keys: Set<String>, private val onError: (Throwable) -> Unit) {
    private sealed interface Item<out T> {
        class Value<T>(val value: T) : Item<T>
        class Failed(val cause: Throwable) : Item<Nothing>
    }

    private val attempt = MutableStateFlow(0)
    private val states = MutableStateFlow(keys.associateWith { LoadState.LOADING })

    val state: Flow<LoadState> = states.map { all ->
        when {
            LoadState.ERROR in all.values -> LoadState.ERROR
            LoadState.LOADING in all.values -> LoadState.LOADING
            else -> LoadState.READY
        }
    }.distinctUntilChanged()

    @OptIn(ExperimentalCoroutinesApi::class)
    fun <T> watch(key: String, source: () -> Flow<T>): Flow<T> = attempt
        .flatMapLatest { source().map<T, Item<T>> { Item.Value(it) }.catch { emit(Item.Failed(it)) } }
        .transform { item ->
            when (item) {
                is Item.Value -> { emit(item.value); mark(key, LoadState.READY) }     // READY only after the value is delivered
                is Item.Failed -> { mark(key, LoadState.ERROR); onError(item.cause) }
            }
        }

    fun retry() {
        states.update { all -> all.mapValues { LoadState.LOADING } }
        attempt.update { it + 1 }
    }

    private fun mark(key: String, s: LoadState) = states.update { it + (key to s) }
}
