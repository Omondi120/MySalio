package app.mysalio.android.sync

import org.json.JSONArray
import org.json.JSONObject

/**
 * The rules for sign-outs that couldn't reach the server (MySalioApplication keeps the file and sends them). Pure, so
 * tested: what's worth trying again, and the queue's file format.
 */
object LogoutQueue {
    /** A sign-in to end, and the phone's push token so it stops getting that account's reset codes. */
    data class Item(val token: String, val push: String?)

    /** At most this many wait; older ones expire on the server anyway. */
    const val MAX = 5

    /** No connection (0) or a server problem (5xx): try again. Anything else (401: it had already ended) is final. */
    fun worthRetrying(e: Throwable?): Boolean = e is ApiException && (e.status == 0 || e.status >= 500)

    fun add(items: List<Item>, item: Item): List<Item> = (items.filterNot { it.token == item.token } + item).takeLast(MAX)

    fun write(items: List<Item>): String = JSONArray(items.map { JSONObject().put("token", it.token).put("push", it.push ?: JSONObject.NULL) }).toString()

    fun read(text: String): List<Item> {
        val a = JSONArray(text)
        return (0 until a.length()).mapNotNull { i ->
            val o = a.optJSONObject(i) ?: return@mapNotNull null
            val token = o.optString("token").takeIf { it.isNotEmpty() } ?: return@mapNotNull null
            Item(token, if (o.isNull("push")) null else o.optString("push").takeIf { it.isNotEmpty() })
        }
    }
}
