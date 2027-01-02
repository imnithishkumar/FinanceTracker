// app/src/main/java/com/nerdants/financetracker/data/sync/UploadWorker.kt
package com.nerdants.financetracker.data.sync

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.nerdants.financetracker.FinanceApp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.TimeUnit

/**
 * Sends waiting changes when the internet is back, also when the app is closed. Firestore sends them by itself as soon as
 * it runs, so this only starts it and keeps Android from stopping the app before the server has answered.
 */
class UploadWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {
    override suspend fun doWork(): Result = try {
        val done = withTimeoutOrNull(8 * 60_000L) { (applicationContext as FinanceApp).pendingChanges.upload(); true }
        if (done == true) Result.success() else Result.retry()
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.retry()
    }

    companion object {
        const val NAME = "upload_changes"

        /** Android runs it once there is a connection, after a restart of the phone too. Asking twice is harmless. */
        fun schedule(ctx: Context) {
            val request = OneTimeWorkRequestBuilder<UploadWorker>()
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 1, TimeUnit.MINUTES)
                .build()
            WorkManager.getInstance(ctx).enqueueUniqueWork(NAME, ExistingWorkPolicy.KEEP, request)
        }
    }
}
