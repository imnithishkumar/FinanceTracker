package com.nerdants.financetracker.data

import android.content.Context
import android.os.ParcelFileDescriptor
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.work.WorkInfo
import androidx.work.WorkManager
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Source
import com.nerdants.financetracker.data.model.TxType
import com.nerdants.financetracker.data.repository.FinanceRepository
import com.nerdants.financetracker.data.repository.FirestoreContactRepository
import com.nerdants.financetracker.data.repository.onChangeQueued
import com.nerdants.financetracker.data.sync.NetworkStatus
import com.nerdants.financetracker.data.sync.PendingChanges
import com.nerdants.financetracker.data.sync.PrefsChangeCountStore
import com.nerdants.financetracker.data.sync.UploadWorker
import com.nerdants.financetracker.domain.model.Contact
import com.nerdants.financetracker.domain.model.ContactSource
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.net.InetSocketAddress
import java.net.Socket
import java.time.LocalDate
import java.util.UUID

/** The real Firestore library against Firebase's local test servers (see tests.yml). Skipped where they are not running. */
@RunWith(AndroidJUnit4::class)
class OfflineSyncTest {
    private val ctx: Context = ApplicationProvider.getApplicationContext()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val before = onChangeQueued

    @After fun tidy() { scope.cancel(); onChangeQueued = before; shell("svc wifi enable"); shell("svc data enable") }

    private fun shell(cmd: String) {
        ParcelFileDescriptor.AutoCloseInputStream(InstrumentationRegistry.getInstrumentation().uiAutomation.executeShellCommand(cmd)).use { it.readBytes() }
    }

    private fun serversRun() = listOf(8080, 9099).all { port ->
        runCatching { Socket().use { it.connect(InetSocketAddress("10.0.2.2", port), 2_000) } }.isSuccess
    }

    private suspend fun signedInApp(): Pair<FirebaseApp, String> {
        val app = FirebaseApp.initializeApp(
            ctx, FirebaseOptions.Builder().setProjectId("tests-only").setApiKey("tests").setApplicationId("1:1:android:1").build(), "t" + UUID.randomUUID()
        )
        val auth = FirebaseAuth.getInstance(app).apply { useEmulator("10.0.2.2", 9099) }
        return app to auth.signInAnonymously().await().user!!.uid
    }

    private fun store(app: FirebaseApp) = FirebaseFirestore.getInstance(app).apply { useEmulator("10.0.2.2", 8080) }

    private fun pending(uid: String, db: FirebaseFirestore) = PendingChanges(
        PrefsChangeCountStore(ctx.getSharedPreferences("offline_test", Context.MODE_PRIVATE)), scope, { uid }, { db.waitForPendingWrites().await() }
    )

    @Test fun anEntryMadeOfflineSurvivesClosingTheAppAndIsUploaded() = runBlocking {
        assumeTrue(serversRun())
        val (app, uid) = signedInApp()
        val first = store(app)
        first.disableNetwork().await()
        val p1 = pending(uid, first)
        onChangeQueued = { p1.changed() }
        val errors = mutableListOf<Throwable>()
        FinanceRepository(first).addTransaction(uid, 250.0, TxType.EXPENSE, "Food", LocalDate.of(2027, 1, 2), "offline lunch", "default", { errors += it })

        assertEquals(1, p1.waiting.value)
        val shown = withTimeout(15_000) { FinanceRepository(first).transactions(uid).first { it.isNotEmpty() } }
        assertEquals("the entry is on screen although nothing was sent", "offline lunch", shown.single().note)
        delay(1_000)
        assertEquals(1, p1.waiting.value)

        first.terminate().await()                                   // the app is closed
        val second = store(app)                                     // and opened again, with a connection
        val p2 = pending(uid, second)
        onChangeQueued = { p2.changed() }
        p2.resume()
        withTimeout(60_000) { p2.waiting.first { it == 0 } }
        val onServer = second.collection("users").document(uid).collection("transactions").get(Source.SERVER).await()
        assertEquals(listOf("offline lunch"), onServer.documents.map { it.getString("note") })
        assertEquals(emptyList<Throwable>(), errors)
    }

    @Test fun peopleReachTheAccountThroughTheRealRules() = runBlocking {
        assumeTrue(serversRun())
        val (app, uid) = signedInApp()
        val people = FirestoreContactRepository({ uid }, store(app))
        people.upload(emptyList())
        val c = Contact("p1", "Sabari", "+919876543210", null, 5, "key", ContactSource.DEVICE, false, 1, 2)
        people.upload(listOf(c))
        people.save(c.copy(name = "Sabari B"))
        val got = withTimeout(15_000) { people.observeContacts().first { l -> l.any { it.name == "Sabari B" } } }.single()
        assertEquals("+919876543210", got.phone)
        assertEquals(null, got.deviceLookupKey)
    }

    @Test fun androidStartsTheUploadWhenTheInternetIsBack() = runBlocking {
        val network = NetworkStatus(ctx)
        assumeTrue(network.isOnline())
        val work = WorkManager.getInstance(ctx)
        shell("svc wifi disable"); shell("svc data disable")
        withTimeout(30_000) { network.online.first { !it } }
        UploadWorker.schedule(ctx)
        delay(3_000)
        assertEquals(WorkInfo.State.ENQUEUED, work.getWorkInfosForUniqueWorkFlow(UploadWorker.NAME).first().last().state)
        shell("svc wifi enable"); shell("svc data enable")
        withTimeout(90_000) { network.online.first { it } }
        withTimeout(90_000) { work.getWorkInfosForUniqueWorkFlow(UploadWorker.NAME).first { l -> l.last().state == WorkInfo.State.SUCCEEDED } }
        assertTrue(network.isOnline())
    }
}
