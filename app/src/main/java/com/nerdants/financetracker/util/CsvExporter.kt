// app/src/main/java/com/example/financetracker/util/CsvExporter.kt
package com.nerdants.financetracker.util

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import com.nerdants.financetracker.data.model.Transaction
import java.io.File
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

object CsvExporter {
    fun build(list: List<Transaction>): String {
        val zone = ZoneId.systemDefault()
        val fmt = DateTimeFormatter.ISO_LOCAL_DATE
        val sb = StringBuilder("Date,Type,Category,Amount,Note\r\n")
        list.sortedBy { it.date.seconds }.forEach { t ->
            val row = listOf(
                t.date.toDate().toInstant().atZone(zone).toLocalDate().format(fmt),
                t.type, t.category, "%.2f".format(Locale.US, t.amount), t.note
            )
            sb.append(row.joinToString(",") { escape(it) }).append("\r\n")
        }
        return sb.toString()
    }

    /** Quotes fields and neutralises spreadsheet formula injection (=, +, -, @). */
    private fun escape(value: String): String {
        var s = value
        if (s.isNotEmpty() && s[0] in "=+-@\t\r") s = "'$s"
        return if (s.any { it == ',' || it == '"' || it == '\n' || it == '\r' })
            "\"" + s.replace("\"", "\"\"") + "\"" else s
    }

    fun fileName(): String =
        "transactions_${java.time.LocalDate.now().format(DateTimeFormatter.BASIC_ISO_DATE)}.csv"

    /** Opens the Android share sheet with the CSV attached. */
    fun share(ctx: Context, csv: String) {
        val dir = File(ctx.cacheDir, "exports").apply { mkdirs() }
        val file = File(dir, fileName()).apply { writeText(csv) }
        val uri = FileProvider.getUriForFile(ctx, "${ctx.packageName}.fileprovider", file)
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "text/csv"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        ctx.startActivity(Intent.createChooser(send, "Export transactions").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    /** Saves to Downloads/ (API 29+, no permission needed). Returns false on older devices. */
    fun saveToDownloads(ctx: Context, csv: String): Boolean {
        if (Build.VERSION.SDK_INT < 29) return false
        val values = ContentValues().apply {
            put(MediaStore.Downloads.DISPLAY_NAME, fileName())
            put(MediaStore.Downloads.MIME_TYPE, "text/csv")
            put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
        }
        val uri = ctx.contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values) ?: return false
        ctx.contentResolver.openOutputStream(uri)?.use { it.write(csv.toByteArray()) } ?: return false
        return true
    }
}
