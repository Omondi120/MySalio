package app.mysalio.android.data

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** Names of the record collections, the same as the backend's. */
object Col {
    const val CATEGORIES = "categories"
    const val MONTHS = "months"
    const val EXTRA = "extra_incomes"
    const val LINES = "budget_lines"
    const val TX = "transactions"
    const val GOALS = "goals"
    const val GOAL_MOVES = "goal_moves"
    const val SETTINGS = "settings"
    val ALL = listOf(CATEGORIES, MONTHS, EXTRA, LINES, TX, GOALS, GOAL_MOVES, SETTINGS)
}

/**
 * One record as it's stored and synced. [fields] uses the backend's field names (snake_case); values are
 * String, Long, Boolean or null. [updatedAt] is when it last changed (ms); [dirty] = changed here, not yet synced.
 */
data class Rec(
    val id: String,
    val updatedAt: Long,
    val deleted: Boolean = false,
    val fields: Map<String, Any?> = emptyMap(),
    val dirty: Boolean = false,
) {
    fun str(k: String): String? = fields[k] as? String
    fun long(k: String): Long? = (fields[k] as? Number)?.toLong()
    fun bool(k: String): Boolean = fields[k] == true
}

/** Sign-in and sync position. */
data class Meta(
    val token: String? = null,
    val phone: String? = null,
    val cursor: Long = 0,
    val lastSyncAt: Long? = null,
    /** The phone holds "Try it with test data" (Sample), not a real budget. Never synced; sign-in waits until it's erased. */
    val sample: Boolean = false,
)

data class Snapshot(
    val data: Map<String, Map<String, Rec>> = emptyMap(),
    val meta: Meta = Meta(),
) {
    fun all(col: String): Collection<Rec> = data[col]?.values ?: emptyList()
    fun live(col: String): List<Rec> = all(col).filter { !it.deleted }
    fun get(col: String, id: String): Rec? = data[col]?.get(id)?.takeIf { !it.deleted }
    fun setting(key: String): Any? = get(Col.SETTINGS, key)?.fields?.get("value")
    val signedIn: Boolean get() = meta.token != null
    val unsynced: Int get() = data.values.sumOf { m -> m.values.count { it.dirty } }
}

/**
 * The phone's copy of the budget. Every change is saved straight away through [persist], marked unsynced, and
 * timestamped so the latest change wins when phones sync. Thread-safe; [state] updates after every change.
 */
class Store(
    initial: Snapshot,
    private val persist: (Snapshot) -> Unit,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    private val _state = MutableStateFlow(initial)
    val state: StateFlow<Snapshot> = _state
    val snap: Snapshot get() = _state.value

    @Synchronized
    private fun update(f: (Snapshot) -> Snapshot) {
        val next = f(_state.value)
        if (next != _state.value) {
            persist(next)
            _state.value = next
        }
    }

    private fun Snapshot.with(col: String, rec: Rec): Snapshot =
        copy(data = data + (col to ((data[col] ?: emptyMap()) + (rec.id to rec))))

    /** A change time later than both the clock and the record's last change, so edits always move forward. */
    private fun stamp(s: Snapshot, col: String, id: String): Long =
        maxOf(clock(), (s.data[col]?.get(id)?.updatedAt ?: 0) + 1)

    /** Creates or replaces a record. */
    fun put(col: String, id: String, fields: Map<String, Any?>) = update { s ->
        s.with(col, Rec(id, stamp(s, col, id), false, fields, dirty = true))
    }

    /** Changes some fields of an existing record (or creates it with just those). */
    fun patch(col: String, id: String, changes: Map<String, Any?>) = update { s ->
        val old = s.get(col, id)?.fields ?: emptyMap()
        s.with(col, Rec(id, stamp(s, col, id), false, old + changes, dirty = true))
    }

    fun delete(col: String, id: String) = update { s ->
        if (s.data[col]?.get(id) == null) s else s.with(col, Rec(id, stamp(s, col, id), deleted = true, dirty = true))
    }

    fun setSetting(key: String, value: Any?) = put(Col.SETTINGS, key, mapOf("value" to value))

    /** Records to send, oldest change first. */
    fun dirtyBatch(max: Int): List<Pair<String, Rec>> =
        snap.data.flatMap { (col, m) -> m.values.filter { it.dirty }.map { col to it } }
            .sortedBy { it.second.updatedAt }.take(max)

    /**
     * After a push: records unchanged since they were sent are now in sync. [token] is the sign-in the push used: if
     * the phone signed out (or into another account) meanwhile, the answer belongs to an account no longer here.
     */
    fun markSent(sent: List<Pair<String, Rec>>, token: String? = snap.meta.token) = update { s ->
        if (s.meta.token != token) return@update s
        var out = s
        for ((col, rec) in sent) {
            val now = out.data[col]?.get(rec.id) ?: continue
            if (now.updatedAt == rec.updatedAt && now.dirty) out = out.with(col, now.copy(dirty = false))
        }
        out
    }

    /**
     * Takes a record from the server unless this phone has a newer unsynced change to it. Ignored when the sign-in
     * changed while the server was answering ([token]), so signing out mid-sync never brings the account's data back.
     */
    fun applyRemote(changes: List<Pair<String, Rec>>, cursor: Long, syncedAt: Long, token: String? = snap.meta.token) = update { s ->
        if (s.meta.token != token) return@update s
        var out = s
        for ((col, rec) in changes) {
            val local = out.data[col]?.get(rec.id)
            if (local != null && local.dirty && local.updatedAt > rec.updatedAt) continue
            out = out.with(col, rec.copy(dirty = false))
        }
        out.copy(meta = out.meta.copy(cursor = cursor, lastSyncAt = syncedAt))
    }

    /** Starts the next sync from the beginning, so the account's copy of everything comes back down. */
    fun resetCursor() = update { it.copy(meta = it.meta.copy(cursor = 0)) }

    /**
     * Saves a new sign-in. Refused while the phone holds test data, which must never reach an account. Signing in to a
     * different number than the one this budget came from starts from a clean budget: the old account's records must
     * not show up in, or be sent to, the new one. Every sign-in downloads the account from the start.
     */
    fun signedIn(token: String, phone: String): Boolean {
        var ok = false
        update { s ->
            if (s.meta.sample) return@update s
            ok = true
            val base = if (s.meta.phone != null && s.meta.phone != phone) keepLanguage(s, Defaults.seed()) else s
            base.copy(meta = base.meta.copy(token = token, phone = phone, cursor = 0, lastSyncAt = null, sample = false))
        }
        return ok
    }

    /** Whether signing in as [phone] would replace the budget on the phone (it belongs to another number). */
    fun belongsToOther(phone: String): Boolean = snap.meta.phone.let { it != null && it != phone }

    private fun keepLanguage(from: Snapshot, fresh: Snapshot): Snapshot {
        val lang = from.get(Col.SETTINGS, "lang") ?: return fresh
        return fresh.copy(data = fresh.data + (Col.SETTINGS to mapOf("lang" to lang.copy(dirty = true))))
    }

    /** The server no longer accepts this sign-in: keep the data, drop the token. */
    fun tokenRevoked() = update { it.copy(meta = it.meta.copy(token = null)) }

    /** Signs out and removes this person's budget from the phone (it stays in their account). */
    fun wipe(seed: Snapshot) = update { seed }

    /** Replaces what's on the phone with the sample month (Sample). Only offered while signed out. */
    fun loadSample(today: String) = update { s -> if (s.signedIn) s else Sample.snapshot(today, s, clock()) }

    /**
     * Replaces the budget on the phone with a backup. Everything in it is a new change (so it syncs), and anything on the
     * phone that isn't in it is deleted, so the account ends up matching the backup too. Settings are overwritten, never
     * deleted. A backup of test data comes back as test data: never synced, and refused while signed in.
     */
    fun restore(p: Backup.Parsed): Boolean {
        if (p.sample && snap.signedIn) return false
        update { s ->
            val now = clock()
            val data = LinkedHashMap<String, Map<String, Rec>>()
            for (col in (Col.ALL + s.data.keys).distinct()) {
                val incoming = p.data[col] ?: emptyMap()
                val m = LinkedHashMap<String, Rec>()
                for (r in s.data[col]?.values ?: emptyList()) {
                    if (r.id in incoming) continue
                    // Coming from or going to test data there's no account to tell: just drop what was here
                    if (p.sample || s.meta.sample) continue
                    m[r.id] = if (r.deleted || col == Col.SETTINGS) r else Rec(r.id, maxOf(now, r.updatedAt + 1), deleted = true, dirty = true)
                }
                for (r in incoming.values) {
                    val old = s.data[col]?.get(r.id)?.updatedAt ?: 0
                    m[r.id] = r.copy(updatedAt = maxOf(now, old + 1), dirty = !p.sample)
                }
                if (m.isNotEmpty()) data[col] = m
            }
            s.copy(data = data, meta = s.meta.copy(sample = p.sample))
        }
        return true
    }

    /** Erases the test data for a fresh, empty budget, keeping the language choice. */
    fun eraseSample() = update { s -> keepLanguage(s, Defaults.seed()) }

    /**
     * "Start again": erases this phone's own budget for an empty one, keeping the language choice. Only while signed
     * out: a signed-in budget also lives in the account, so signing out or deleting the account clears it instead.
     */
    fun startAgain(): Boolean {
        var ok = false
        update { s -> if (s.signedIn) s else { ok = true; keepLanguage(s, Defaults.seed()) } }
        return ok
    }
}
