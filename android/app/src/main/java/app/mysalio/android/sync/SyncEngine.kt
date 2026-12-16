package app.mysalio.android.sync

import app.mysalio.android.data.Col
import app.mysalio.android.data.Json
import app.mysalio.android.data.Rec
import app.mysalio.android.data.Store
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

/** What one sync did. [problem] is a message to show, or null when all went well. */
data class SyncResult(val sent: Int, val received: Int, val rejected: Int, val problem: String? = null)

/**
 * Sends this phone's unsynced changes and takes everyone else's, in rounds of at most [BATCH] records,
 * until nothing is left either way. One sync runs at a time.
 */
class SyncEngine(private val store: Store, private val api: Api, private val clock: () -> Long = System::currentTimeMillis) {
    private val mutex = Mutex()

    suspend fun sync(): SyncResult = withContext(Dispatchers.IO) {
        mutex.withLock { runRounds() }
    }

    private fun runRounds(): SyncResult {
        var sent = 0
        var received = 0
        var rejected = 0
        repeat(MAX_ROUNDS) {
            val token = store.snap.meta.token ?: return SyncResult(sent, received, rejected, "Not signed in.")
            val batch = store.dirtyBatch(BATCH)
            val body = JSONObject().put("since", store.snap.meta.cursor).put("changes", changesJson(batch))
            val res = try {
                api.sync(token, body)
            } catch (e: ApiException) {
                if (e.status == 401) store.tokenRevoked()
                return SyncResult(sent, received, rejected, e.message)
            }
            store.markSent(batch) // rejected records are dropped from the queue too, so they can't block every sync
            sent += res.optInt("applied") + res.optInt("stale")
            rejected += res.optJSONArray("rejected")?.length() ?: 0

            val incoming = ArrayList<Pair<String, Rec>>()
            val changes = res.optJSONObject("changes") ?: JSONObject()
            for (col in Col.ALL) {
                val arr = changes.optJSONArray(col) ?: continue
                for (i in 0 until arr.length()) incoming += col to Json.recFrom(arr.getJSONObject(i))
            }
            store.applyRemote(incoming, res.optLong("cursor", store.snap.meta.cursor), clock())
            received += incoming.size

            if (!res.optBoolean("has_more") && store.dirtyBatch(1).isEmpty()) {
                val problem = if (rejected > 0) "$rejected change${if (rejected == 1) "" else "s"} couldn't be saved to your account." else null
                return SyncResult(sent, received, rejected, problem)
            }
        }
        return SyncResult(sent, received, rejected, "Still syncing: there's more to send. Try again.")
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
