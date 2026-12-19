package app.mysalio.android

import app.mysalio.android.data.Col
import app.mysalio.android.data.Defaults
import app.mysalio.android.data.Snapshot
import app.mysalio.android.data.Store
import app.mysalio.android.sync.Api
import app.mysalio.android.sync.ApiException
import app.mysalio.android.sync.SyncEngine
import app.mysalio.android.ui.TERMS_VERSION
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import kotlin.random.Random

/**
 * End-to-end: the app's own Store, Api and SyncEngine against a real backend, as two phones on one account.
 * Runs only with -Pe2e=http://127.0.0.1:8000/api/ and the backend running. Uses a made-up test account and deletes it at
 * the end.
 */
class SyncE2ETest {
    private val base = System.getProperty("mysalio.e2e").orEmpty()

    private class Phone(val name: String, api: Api) {
        val store = Store(Defaults.seed(), persist = {})
        val sync = SyncEngine(store, api)
        fun run() = runBlocking { sync.sync() }
    }

    /** Takes the server's answer to a sign-up or sign-in, and does the first sync. */
    private fun signIn(p: Phone, res: JSONObject) {
        p.store.signedIn(res.getString("token"), res.getJSONObject("user").getString("username"))
        val r = p.run()
        assertNull("${p.name} first sync: ${r.problem}", r.problem)
        assertEquals(0, r.rejected)
    }

    /** What a person sees: live records with their fields (nulls dropped, numbers as Long). */
    private fun view(s: Snapshot): Map<String, Map<String, Map<String, Any?>>> =
        Col.ALL.associateWith { col ->
            s.live(col).associate { r -> r.id to r.fields.filterValues { it != null }.mapValues { (_, v) -> if (v is Number) v.toLong() else v } }
        }

    @Test
    fun twoPhonesStayInStepThroughOneAccount() {
        assumeTrue("set -Pe2e to run", base.isNotBlank())
        val api = Api(base)
        val username = "e2e.test." + Random.nextInt(100_000, 999_999)   // made-up test account
        val password = "e2e-" + Random.nextLong(1_000_000_000, 9_999_999_999)
        val a = Phone("Test phone A", api)
        val b = Phone("Test phone B", api)

        // Phone A plans a month and records some spending, offline, then signs in: everything uploads
        a.store.setSetting("name", "Isaya")
        a.store.put(Col.MONTHS, "2026-12", mapOf("ym" to "2026-12", "income" to 30_000L))
        a.store.put(Col.LINES, "rent", mapOf("ym" to "2026-12", "type" to "fixed", "name" to "Rent", "amount" to 9_000L, "paid" to true, "position" to 0L))
        a.store.put(Col.LINES, "food", mapOf("ym" to "2026-12", "type" to "spend", "cat_id" to "food", "amount" to 7_000L, "position" to 1L))
        a.store.put(Col.TX, "t1", mapOf("date" to "2026-12-01", "amount" to 500L, "cat_id" to "transport", "method" to "M-Pesa", "note" to "Matatu"))
        a.store.put(Col.TX, "t2", mapOf("date" to "2026-12-02", "amount" to 1_000L, "cat_id" to "food", "method" to "Bank", "note" to "Supermarket"))
        a.store.put(Col.TX, "t3", mapOf("date" to "2026-12-03", "amount" to 150L, "cat_id" to "food", "method" to "Cash", "note" to "Lunch"))
        signIn(a, api.register(username, password, a.name, TERMS_VERSION))
        assertEquals("all of A's changes are sent", 0, a.store.snap.unsynced)

        // Phone B (a new phone) signs in to the same account and gets the same budget.
        signIn(b, api.login(username, password, b.name))
        assertEquals("B has exactly what A has", view(a.store.snap), view(b.store.snap))

        // B changes one purchase, deletes one and adds one; A picks all three up
        b.store.patch(Col.TX, "t1", mapOf("amount" to 600L))
        b.store.delete(Col.TX, "t2")
        b.store.put(Col.TX, "t4", mapOf("date" to "2026-12-04", "amount" to 250L, "cat_id" to "food", "method" to "Cash", "note" to "Mama mboga"))
        assertNull(b.run().problem)
        assertNull(a.run().problem)
        assertEquals(600L, a.store.snap.get(Col.TX, "t1")!!.long("amount"))
        assertNull("deleted on B, so gone on A", a.store.snap.get(Col.TX, "t2"))
        assertEquals("Mama mboga", a.store.snap.get(Col.TX, "t4")!!.str("note"))

        // Both phones edit the same purchase before syncing: the later edit wins on both
        a.store.patch(Col.TX, "t3", mapOf("note" to "Lunch (A)"))
        Thread.sleep(20)
        b.store.patch(Col.TX, "t3", mapOf("note" to "Lunch (B, later)"))
        assertNull(a.run().problem)
        assertNull(b.run().problem)
        assertNull(a.run().problem)
        assertEquals("Lunch (B, later)", a.store.snap.get(Col.TX, "t3")!!.str("note"))
        assertEquals("Lunch (B, later)", b.store.snap.get(Col.TX, "t3")!!.str("note"))
        assertEquals("after all that, both phones agree", view(a.store.snap), view(b.store.snap))

        // B signs out: its sign-in stops working, and it no longer syncs
        val bToken = b.store.snap.meta.token!!
        api.logout(bToken)
        val after = b.run()
        assertTrue("a signed-out phone is told to sign in again", after.problem != null)
        assertFalse(b.store.snap.signedIn)

        // Clean up: delete the test account; A's sign-in stops working too
        api.deleteAccount(a.store.snap.meta.token!!, username)
        try {
            api.sync(a.store.snap.meta.token!!, JSONObject().put("since", 0).put("changes", JSONObject()))
            throw AssertionError("the deleted account still syncs")
        } catch (e: ApiException) {
            assertEquals(401, e.status)
        }
    }
}
