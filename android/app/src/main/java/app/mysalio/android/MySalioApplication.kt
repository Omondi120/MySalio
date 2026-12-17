package app.mysalio.android

import android.app.Application
import android.net.ConnectivityManager
import android.net.Network
import android.os.Build
import android.util.AtomicFile
import android.util.Log
import app.mysalio.android.data.Defaults
import app.mysalio.android.data.Json
import app.mysalio.android.data.Snapshot
import app.mysalio.android.data.Store
import app.mysalio.android.sync.Api
import app.mysalio.android.sync.LogoutQueue
import app.mysalio.android.sync.SyncEngine
import app.mysalio.android.sync.SyncResult
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.io.File
import java.time.LocalDate
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicReference

/** Holds the one store, server client and sync engine for the whole app. */
class MySalioApplication : Application() {
    lateinit var store: Store
        private set
    lateinit var api: Api
        private set
    lateinit var sync: SyncEngine
        private set

    /** Work that must outlive a screen (signing in, syncing): it keeps going when the person switches tabs. */
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    /** Today's date, refreshed when the app comes back to the front and at midnight. */
    private val _today = MutableStateFlow(LocalDate.now().toString())
    val today: StateFlow<String> = _today

    /** The last sync's result, for the Account screen; null before the first. */
    private val _lastSync = MutableStateFlow<SyncResult?>(null)
    val lastSync: StateFlow<SyncResult?> = _lastSync

    /** The saved budget couldn't be read at start-up: a copy was kept and the app started fresh. Shown once. */
    val loadProblem = MutableStateFlow(false)

    val deviceName: String get() = "${Build.MANUFACTURER} ${Build.MODEL}".trim().take(60)

    private lateinit var budgetFile: AtomicFile
    private lateinit var authFile: AtomicFile
    private val writer = Executors.newSingleThreadExecutor { r -> Thread(r, "mysalio-save") }
    private val pending = AtomicReference<Snapshot?>(null)

    override fun onCreate() {
        super.onCreate()
        budgetFile = AtomicFile(File(filesDir, "mysalio.json"))
        // The sign-in lives in its own small file, left out of phone-to-phone transfers (data_extraction_rules.xml)
        authFile = AtomicFile(File(filesDir, "mysalio.auth.json"))
        logoutFile = AtomicFile(File(filesDir, "mysalio.logout.json"))
        store = Store(load(), persist = ::saveLater)
        api = Api(BuildConfig.API_BASE)
        sync = SyncEngine(store, api)
        watchConnection()
        retryLogouts()
        // Reset codes as notifications; a phone already signed in makes sure the server knows where to send them
        app.mysalio.android.sync.Push.init(this)
        if (store.snap.signedIn) app.mysalio.android.sync.Push.register(this)
        // Morning reminders (Safe to spend, bills due): worked out on the phone, alarm set for the next morning
        app.mysalio.android.notify.Reminders.init(this)
    }

    private fun load(): Snapshot {
        if (!budgetFile.baseFile.exists() && !File(filesDir, "mysalio.json.bak").exists()) return Defaults.seed()
        val token = runCatching { JSONObject(String(authFile.readFully(), Charsets.UTF_8)).optString("token") }
            .getOrNull()?.takeIf { it.isNotEmpty() }
        val s = try {
            Json.snapshotFrom(String(budgetFile.readFully(), Charsets.UTF_8))
        } catch (e: Exception) {
            // Keep the unreadable file (one copy per failure, never overwritten), start fresh and tell the person.
            // Only the error's type is logged: its message can hold the file's text, sign-in included.
            Log.e("MySalio", "Could not read saved budget: ${e.javaClass.simpleName}")
            runCatching { budgetFile.baseFile.copyTo(File(filesDir, "mysalio.unreadable-${System.currentTimeMillis()}.json")) }
            loadProblem.value = true
            // The sign-in survives: syncing brings the account's copy of the budget straight back
            val fresh = Defaults.seed()
            return if (token != null) fresh.copy(meta = fresh.meta.copy(token = token)) else fresh
        }
        // Older versions kept the token in the budget file: it's used once and moved out on the next save
        return if (token != null) s.copy(meta = s.meta.copy(token = token)) else s
    }

    /** The last save to the phone's storage failed (storage full, say): shown until a save works again. */
    val saveProblem = MutableStateFlow(false)

    /** Saves in the background, off the screen's thread; quick changes in a row are written once, newest last. */
    private fun saveLater(s: Snapshot) {
        if (pending.getAndSet(s) == null) writer.execute {
            val next = pending.getAndSet(null) ?: return@execute
            runCatching { write(next) }
                .onSuccess { if (saveProblem.value) saveProblem.value = false }
                .onFailure {
                    Log.e("MySalio", "Could not save budget: ${it.javaClass.simpleName}")
                    saveProblem.value = true
                    // Try again shortly with the newest budget, unless a newer change has already queued a save
                    scope.launch { delay(5_000); if (pending.get() == null) saveLater(store.snap) }
                }
        }
    }

    /** AtomicFile writes a new copy, flushes it to the disk and only then swaps it in, so a power cut can't leave half a file. */
    private fun write(s: Snapshot) {
        writeAtomic(authFile, JSONObject().put("token", s.meta.token ?: JSONObject.NULL).toString())
        writeAtomic(budgetFile, Json.snapshot(s, withToken = false))
    }

    private fun writeAtomic(f: AtomicFile, text: String) {
        val out = f.startWrite()
        try {
            out.write(text.toByteArray(Charsets.UTF_8))
            f.finishWrite(out)
        } catch (e: Exception) {
            f.failWrite(out)
            throw e
        }
    }

    // ---- Coming back to the front, midnight, and syncing ----

    /** The app is in front again: today may have changed, and there may be something to sync. */
    fun onForeground() {
        refreshToday()
        requestSync()
        retryLogouts()
    }

    fun refreshToday() {
        val now = LocalDate.now().toString()
        if (_today.value != now) _today.value = now
    }

    private var timer: Job? = null
    private var failures = 0

    /**
     * Syncs after [delayMs] (a new request replaces a waiting one, so a burst of changes syncs once). A sync that
     * failed for a reason that can pass (no connection, server busy) is retried, waiting longer each time.
     */
    fun requestSync(delayMs: Long = 0) {
        val s = store.snap
        if (!s.signedIn || s.meta.sample || !api.configured) return
        timer?.cancel()
        timer = scope.launch {
            delay(delayMs)
            val r = sync.sync()
            _lastSync.value = r
            if (r.retry) {
                failures++
                val backoff = minOf(15 * 60_000L, 15_000L shl minOf(failures - 1, 6))
                requestSync(maxOf(backoff, (r.retryAfter ?: 0) * 1000L))
            } else failures = 0
        }
    }

    /** When the phone gets a connection back, unsynced changes go straight away. */
    private fun watchConnection() {
        val cm = getSystemService(ConnectivityManager::class.java) ?: return
        runCatching {
            cm.registerDefaultNetworkCallback(object : ConnectivityManager.NetworkCallback() {
                override fun onAvailable(network: Network) {
                    scope.launch {
                        if (store.snap.unsynced > 0 || failures > 0) requestSync(1_000)
                        retryLogouts()
                    }
                }
            })
        }
    }

    // ---- Signing out while offline ----

    /**
     * The budget leaves the phone straight away, but the server still accepts the old sign-in (and sends that
     * account's reset codes here) until it hears about it. So the sign-out waits in a small file, left out of
     * phone-to-phone transfers, and is sent again when the phone is back online or the app opens. The web app does
     * the same (sync/logouts.ts).
     */
    private lateinit var logoutFile: AtomicFile
    private val logoutLock = Any()
    private val retryingLogouts = java.util.concurrent.atomic.AtomicBoolean(false)

    private fun queuedLogouts(): List<LogoutQueue.Item> = synchronized(logoutLock) {
        runCatching { LogoutQueue.read(String(logoutFile.readFully(), Charsets.UTF_8)) }.getOrDefault(emptyList())
    }

    private fun saveLogouts(items: List<LogoutQueue.Item>) = synchronized(logoutLock) {
        runCatching {
            if (items.isEmpty()) logoutFile.delete() else writeAtomic(logoutFile, LogoutQueue.write(items))
        }
    }

    /** Ends [token]'s sign-in on the server (and unlinks [push] from it); queues it when that can't be done now. */
    suspend fun logout(token: String, push: String?): Boolean {
        val result = runCatching { kotlinx.coroutines.withContext(Dispatchers.IO) { api.logout(token, push) } }
        if (result.isSuccess || !LogoutQueue.worthRetrying(result.exceptionOrNull())) return true
        saveLogouts(LogoutQueue.add(queuedLogouts(), LogoutQueue.Item(token, push)))
        return false
    }

    /** Sends the sign-outs that couldn't be sent before. */
    fun retryLogouts() {
        if (!api.configured || !retryingLogouts.compareAndSet(false, true)) return
        scope.launch {
            try {
                for (item in queuedLogouts()) {
                    saveLogouts(queuedLogouts().filterNot { it.token == item.token })
                    logout(item.token, item.push) // queued again if it still can't be sent
                }
            } finally {
                retryingLogouts.set(false)
            }
        }
    }
}
