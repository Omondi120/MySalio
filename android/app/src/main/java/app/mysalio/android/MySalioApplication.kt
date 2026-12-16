package app.mysalio.android

import android.app.Application
import android.os.Build
import android.util.Log
import app.mysalio.android.data.Defaults
import app.mysalio.android.data.Json
import app.mysalio.android.data.Snapshot
import app.mysalio.android.data.Store
import app.mysalio.android.sync.Api
import app.mysalio.android.sync.SyncEngine
import java.io.File

/** Holds the one store, server client and sync engine for the whole app. */
class MySalioApplication : Application() {
    lateinit var store: Store
        private set
    lateinit var api: Api
        private set
    lateinit var sync: SyncEngine
        private set

    val deviceName: String get() = "${Build.MANUFACTURER} ${Build.MODEL}".trim().take(60)

    override fun onCreate() {
        super.onCreate()
        val file = File(filesDir, "mysalio.json")
        store = Store(load(file), persist = { save(file, it) })
        api = Api(BuildConfig.API_BASE)
        sync = SyncEngine(store, api)
    }

    private fun load(file: File): Snapshot =
        if (!file.exists()) Defaults.seed()
        else runCatching { Json.snapshotFrom(file.readText()) }.getOrElse {
            // Keep the unreadable file for inspection rather than losing it, and start fresh
            Log.e("MySalio", "Could not read saved budget", it)
            file.copyTo(File(filesDir, "mysalio.unreadable.json"), overwrite = true)
            Defaults.seed()
        }

    /** Writes to a temporary file first, so a crash mid-write never leaves a half-written budget. */
    private fun save(file: File, s: Snapshot) {
        val tmp = File(file.parentFile, file.name + ".tmp")
        tmp.writeText(Json.snapshot(s))
        if (!tmp.renameTo(file)) {
            file.delete()
            tmp.renameTo(file)
        }
    }
}
