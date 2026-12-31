// app/src/main/java/com/nerdants/financetracker/ui/planner/ImportViewModel.kt   (NEW)
package com.nerdants.financetracker.ui.planner

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.auth.FirebaseAuth
import com.nerdants.financetracker.data.model.DEFAULT_ACCOUNT_ID
import com.nerdants.financetracker.data.model.TxType
import com.nerdants.financetracker.data.repository.FinanceRepository
import com.nerdants.financetracker.domain.finance.ColumnMap
import com.nerdants.financetracker.domain.finance.CsvParser
import com.nerdants.financetracker.domain.finance.DateOrder
import com.nerdants.financetracker.domain.finance.ImportCandidate
import com.nerdants.financetracker.domain.finance.Layout
import com.nerdants.financetracker.domain.finance.RowError
import com.nerdants.financetracker.domain.finance.StatementImport
import com.nerdants.financetracker.domain.finance.TxRow
import com.nerdants.financetracker.util.toFriendlyMessage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.tasks.await
import com.google.android.gms.tasks.Tasks
import java.nio.ByteBuffer
import java.nio.charset.CharacterCodingException
import java.nio.charset.CodingErrorAction

data class ImportUiState(
    val fileName: String = "",
    val busy: Boolean = false,
    val error: String? = null,
    val headers: List<String> = emptyList(),
    val map: ColumnMap = ColumnMap(),
    val dateOrder: DateOrder = DateOrder.DAY_FIRST,
    val ambiguousDates: Boolean = false,
    val invertSign: Boolean = false,
    val candidates: List<ImportCandidate> = emptyList(),
    val rowErrors: List<RowError> = emptyList(),
    val selected: Set<String> = emptySet(),          // candidate ids that will be written
    val categoryOverrides: Map<String, String> = emptyMap(),
    val accountId: String = DEFAULT_ACCOUNT_ID,
    val done: Int? = null,                            // number of entries imported, once finished
    val queuedOffline: Boolean = false                // true when the server did not answer yet (they sync later)
) {
    val loaded: Boolean get() = headers.isNotEmpty()
}

/**
 * Parses a bank statement CSV chosen with the system file picker (no storage permission needed) and shows a
 * preview before anything is written. The raw rows are kept so the user can fix the column mapping and re-parse.
 */
class ImportViewModel(
    app: Application,
    private val existing: StateFlow<List<TxRow>>
) : AndroidViewModel(app) {

    private val repo = FinanceRepository()
    private val uid: String = requireNotNull(FirebaseAuth.getInstance().currentUser?.uid) { "Not signed in" }

    private val _state = MutableStateFlow(ImportUiState())
    val state: StateFlow<ImportUiState> = _state.asStateFlow()

    private var rawRows: List<List<String>> = emptyList()
    private var headerRow = 0

    fun reset() { rawRows = emptyList(); _state.value = ImportUiState() }
    fun setAccount(id: String) { _state.update { it.copy(accountId = id) }; reparse(keepSelection = false) }

    fun load(uri: Uri, displayName: String) {
        _state.value = ImportUiState(fileName = displayName, busy = true, accountId = _state.value.accountId)
        viewModelScope.launch {
            try {
                val text = withContext(Dispatchers.IO) { readText(uri) }
                val rows = withContext(Dispatchers.Default) { CsvParser.parse(text) }
                if (rows.size < 2) { fail("The file is empty or has no data rows"); return@launch }
                rawRows = rows
                val layout: Layout? = StatementImport.detectLayout(rows)
                if (layout == null) {
                    // No recognisable header: let the user pick columns from the first row, which is imported as data too.
                    headerRow = StatementImport.NO_HEADER
                    _state.update { it.copy(busy = false, headers = rows[0], map = ColumnMap(),
                        error = "Couldn't recognise the columns automatically. Choose them below.") }
                } else {
                    headerRow = layout.headerRow
                    _state.update { it.copy(headers = layout.headers, map = layout.map, dateOrder = layout.dateOrder,
                        ambiguousDates = layout.ambiguousDates, busy = false) }
                    reparse(keepSelection = false)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                fail(e.message?.takeIf { it.isNotBlank() } ?: "Couldn't read that file")
            }
        }
    }

    private fun fail(msg: String) { _state.update { it.copy(busy = false, error = msg) } }

    /** Files are small (a few thousand rows). Refuse anything over 5 MB instead of risking an out-of-memory crash. */
    private fun readText(uri: Uri): String {
        val bytes = getApplication<Application>().contentResolver.openInputStream(uri)?.use { input ->
            val buf = java.io.ByteArrayOutputStream()
            val chunk = ByteArray(16 * 1024)
            while (true) {
                val n = input.read(chunk); if (n < 0) break
                buf.write(chunk, 0, n)
                if (buf.size() > MAX_BYTES) throw IllegalArgumentException("That file is larger than 5 MB. Export a shorter date range.")
            }
            buf.toByteArray()
        } ?: throw IllegalArgumentException("Couldn't open that file")
        // Banks use UTF-8 or Windows-1252. Try strict UTF-8 first, then fall back.
        return try {
            Charsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT).onUnmappableCharacter(CodingErrorAction.REPORT)
                .decode(ByteBuffer.wrap(bytes)).toString()
        } catch (e: CharacterCodingException) {
            String(bytes, charset("windows-1252"))
        }
    }

    fun setColumn(field: String, index: Int?) {
        _state.update {
            val m = it.map
            it.copy(map = when (field) {
                "date" -> m.copy(date = index)
                "description" -> m.copy(description = index)
                "debit" -> m.copy(debit = index)
                "credit" -> m.copy(credit = index)
                "amount" -> m.copy(amount = index)
                "type" -> m.copy(type = index)
                else -> m
            })
        }
        reparse(keepSelection = false)
    }

    fun setDateOrder(o: DateOrder) { _state.update { it.copy(dateOrder = o, ambiguousDates = false) }; reparse(keepSelection = false) }
    fun setInvert(v: Boolean) { _state.update { it.copy(invertSign = v) }; reparse(keepSelection = false) }

    private fun reparse(keepSelection: Boolean) {
        val s = _state.value
        if (rawRows.isEmpty() || !s.map.isUsable) {
            _state.update { it.copy(candidates = emptyList(), rowErrors = emptyList(), selected = emptySet()) }
            return
        }
        val layout = Layout(headerRow, s.headers, s.map, s.dateOrder, s.ambiguousDates)
        val res = StatementImport.parseRows(rawRows, layout, s.invertSign)
        val cands = StatementImport.candidates(res.rows, s.accountId, existing.value)
        // New rows are ticked; rows already imported or matching a hand-typed entry are NOT, but can be ticked by the user.
        val auto = cands.filter { !it.alreadyImported && !it.possibleDuplicate }.map { it.id }.toSet()
        _state.update {
            it.copy(candidates = cands, rowErrors = res.errors, error = null,
                selected = if (keepSelection) it.selected.intersect(cands.map { c -> c.id }.toSet()) else auto)
        }
    }

    fun toggle(id: String) { _state.update { it.copy(selected = if (id in it.selected) it.selected - id else it.selected + id) } }
    fun selectAllNew(on: Boolean) {
        _state.update { st ->
            st.copy(selected = if (on) st.candidates.filter { !it.alreadyImported }.map { it.id }.toSet() else emptySet())
        }
    }
    fun setCategory(id: String, category: String) { _state.update { it.copy(categoryOverrides = it.categoryOverrides + (id to category)) } }

    fun commit() {
        val s = _state.value
        val chosen = s.candidates.filter { it.id in s.selected }
        if (chosen.isEmpty()) { _state.update { it.copy(error = "Nothing selected") }; return }
        _state.update { it.copy(busy = true, error = null) }
        viewModelScope.launch {
            try {
                val entries = chosen.map { c ->
                    FinanceRepository.ImportEntry(
                        id = c.id, amount = c.row.amount, type = if (c.row.isExpense) TxType.EXPENSE else TxType.INCOME,
                        category = (s.categoryOverrides[c.id] ?: c.category).take(30),
                        date = c.row.date, note = c.row.description.ifBlank { "Imported" }
                    )
                }
                val tasks = repo.importTransactions(uid, s.accountId, entries)
                // Offline, the server never answers. The entries are already queued on the device, so stop waiting after 15 s.
                val acknowledged = withTimeoutOrNull(15_000) { Tasks.whenAll(tasks).await(); true } ?: false
                _state.update { it.copy(busy = false, done = entries.size, queuedOffline = !acknowledged) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.update { it.copy(busy = false, error = e.toFriendlyMessage()) }
            }
        }
    }

    private companion object { const val MAX_BYTES = 5 * 1024 * 1024 }
}
