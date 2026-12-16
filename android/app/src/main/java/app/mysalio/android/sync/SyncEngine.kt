package app.mysalio.android.sync

import app.mysalio.android.data.Col
import app.mysalio.android.data.Json
import app.mysalio.android.data.L
import app.mysalio.android.data.Rec
import app.mysalio.android.data.Store
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

/**
 * What one sync did. [problem] is a message to show, or null when all went well. [retry] says whether trying again
 * later could help (no connection, server busy or down); [retryAfter] is the server's own wait, in seconds.
 */
data class SyncResult(
    val sent: Int,
    val received: Int,
    val rejected: Int,
    val problem: String? = null,
    val retry: Boolean = false,
    val retryAfter: Int? = null,
)

/**
 * Sends this phone's unsynced changes and takes everyone else's, in rounds of at most [BATCH] records,
 * until nothing is left either way. One sync runs at a time.
 */
class SyncEngine(private val store: Store, private val api: Api, private val clock: () -> Long = System::currentTimeMillis) {
    private val mutex = Mutex()

    suspend fun sync(): SyncResult = withContext(Dispatchers.IO) {
        mutex.withLock {
            try {
                runRounds()
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                // An answer the app doesn't understand must never crash it: report it and try again later
                SyncResult(0, 0, 0, L("Sync problem. MySalio will try again.", "Tatizo la kusawazisha. MySalio itajaribu tena."), retry = true)
            }
        }
    }

    /** Runs [block] (signing out, deleting the account) while no sync is running, so a sync can't undo it. */
    suspend fun <T> exclusive(block: suspend () -> T): T = mutex.withLock { block() }

    private fun runRounds(): SyncResult {
        var sent = 0
        var received = 0
        var rejected = 0
        repeat(MAX_ROUNDS) {
            val meta = store.snap.meta
            // Test data never reaches an account, whatever the screens allow
            if (meta.sample) return SyncResult(sent, received, rejected, null)
            val token = meta.token ?: return SyncResult(sent, received, rejected, L("Not signed in.", "Hujaingia."))
            val batch = store.dirtyBatch(BATCH)
            val body = JSONObject().put("since", meta.cursor).put("changes", changesJson(batch))
            val res = try {
                api.sync(token, body)
            } catch (e: ApiException) {
                if (e.status == 401) store.tokenRevoked()
                val retry = e.status == 0 || e.status == 429 || e.status >= 500
                return SyncResult(sent, received, rejected, e.message, retry = retry, retryAfter = e.retryAfter)
            }
            store.markSent(batch, token) // rejected records are dropped from the queue too, so they can't block every sync
            sent += res.optInt("applied") + res.optInt("stale")
            val rejectedNow = res.optJSONArray("rejected")?.length() ?: 0
            rejected += rejectedNow

            val incoming = ArrayList<Pair<String, Rec>>()
            val changes = res.optJSONObject("changes") ?: JSONObject()
            for (col in Col.ALL) {
                val arr = changes.optJSONArray(col) ?: continue
                for (i in 0 until arr.length()) {
                    // One record the app can't read is skipped, not the whole sync
                    val o = arr.optJSONObject(i) ?: continue
                    runCatching { Json.recFrom(o) }.getOrNull()?.let { incoming += col to it }
                }
            }
            store.applyRemote(incoming, res.optLong("cursor", meta.cursor), clock(), token)
            received += incoming.size
            // A change the account refused leaves the phone different from it: download the account's copy of
            // everything next round, so what's shown matches what's saved
            if (rejectedNow > 0) store.resetCursor()

            if (!res.optBoolean("has_more") && store.dirtyBatch(1).isEmpty() && rejectedNow == 0) {
                val problem = if (rejected > 0) L(
                    "$rejected change${if (rejected == 1) "" else "s"} couldn't be saved to your account, so the account's copy was kept.",
                    "Mabadiliko $rejected hayakuweza kuhifadhiwa kwenye akaunti yako, kwa hivyo nakala ya akaunti imebaki.",
                ) else null
                return SyncResult(sent, received, rejected, problem)
            }
        }
        return SyncResult(sent, received, rejected, L("Still syncing: there's more to send.", "Bado inasawazisha: kuna zaidi ya kutuma."), retry = true)
    }

    private fun changesJson(batch: List<Pair<String, Rec>>): JSONObject {
        val out = JSONObject()
        for ((col, rec) in batch) {
            val arr = out.optJSONArray(col) ?: JSONArray().also { out.put(col, it) }
            arr.put(Json.rec(rec))
        }
        return out
    }

    companion object {
        const val BATCH = 500
        const val MAX_ROUNDS = 20
    }
}
