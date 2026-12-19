package app.mysalio.android.data

import org.json.JSONArray
import org.json.JSONObject

/** Converts records and snapshots to and from JSON (the backend's record format, and the file on the phone). */
object Json {
    /** A record as the backend expects it: {id, updated_at, deleted, ...fields}. */
    fun rec(r: Rec): JSONObject = JSONObject().apply {
        put("id", r.id)
        put("updated_at", r.updatedAt)
        if (r.deleted) put("deleted", true)
        else for ((k, v) in r.fields) put(k, v ?: JSONObject.NULL)
    }

    fun recFrom(o: JSONObject, dirty: Boolean = false): Rec {
        val fields = LinkedHashMap<String, Any?>()
        for (k in o.keys()) {
            if (k in RESERVED) continue
            fields[k] = plain(o.get(k))
        }
        return Rec(o.getString("id"), o.getLong("updated_at"), o.optBoolean("deleted", false), fields, dirty)
    }

    private val RESERVED = setOf("id", "updated_at", "deleted", "version", "dirty")

    private fun plain(v: Any?): Any? = when (v) {
        null, JSONObject.NULL -> null
        is Int -> v.toLong()
        is Long, is Boolean, is String -> v
        is Number -> v.toLong()
        else -> v.toString()
    }

    /** The phone's file. [withToken] = false leaves the sign-in out (the app keeps it in its own file). */
    fun snapshot(s: Snapshot, withToken: Boolean = true): String = JSONObject().apply {
        put("v", 1)
        put("meta", JSONObject().apply {
            put("token", s.meta.token.takeIf { withToken } ?: JSONObject.NULL)
            put("phone", s.meta.phone ?: JSONObject.NULL)
            put("cursor", s.meta.cursor)
            put("last_sync_at", s.meta.lastSyncAt ?: JSONObject.NULL)
            if (s.meta.sample) put("sample", true)
        })
        put("data", JSONObject().apply {
            for ((col, m) in s.data) put(col, JSONArray().apply {
                for (r in m.values) put(rec(r).apply { if (r.dirty) put("dirty", true) })
            })
        })
    }.toString()

    fun snapshotFrom(text: String): Snapshot {
        val o = JSONObject(text)
        val m = o.optJSONObject("meta") ?: JSONObject()
        val data = LinkedHashMap<String, Map<String, Rec>>()
        val d = o.optJSONObject("data") ?: JSONObject()
        for (col in d.keys()) {
            val arr = d.optJSONArray(col) ?: continue
            val recs = LinkedHashMap<String, Rec>()
            for (i in 0 until arr.length()) {
                // A single damaged record is skipped rather than losing the whole budget
                val ro = arr.optJSONObject(i) ?: continue
                val r = runCatching { recFrom(ro, dirty = ro.optBoolean("dirty", false)) }.getOrNull() ?: continue
                recs[r.id] = r
            }
            data[col] = recs
        }
        return Snapshot(data, Meta(
            token = m.optString("token").takeIf { !m.isNull("token") && it.isNotEmpty() },
            phone = m.optString("phone").takeIf { !m.isNull("phone") && it.isNotEmpty() },
            cursor = m.optLong("cursor", 0),
            lastSyncAt = if (m.isNull("last_sync_at") || !m.has("last_sync_at")) null else m.getLong("last_sync_at"),
            sample = m.optBoolean("sample", false),
        ))
    }

    /**
     * The sign-in in the saved auth file, or null when signed out. Android's optString turns a JSON null into the word
     * "null", which once counted as a sign-in (and could be saved as one), so that word means signed out too.
     */
    fun tokenFrom(text: String): String? {
        val o = JSONObject(text)
        return if (o.isNull("token")) null else o.optString("token").takeIf { it.isNotEmpty() && it != "null" }
    }
}
