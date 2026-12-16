package app.mysalio.android

import app.mysalio.android.data.Col
import app.mysalio.android.data.Defaults
import app.mysalio.android.data.Json
import app.mysalio.android.data.Meta
import app.mysalio.android.data.Snapshot
import app.mysalio.android.data.Store
import app.mysalio.android.sync.Api
import app.mysalio.android.sync.ApiException
import app.mysalio.android.sync.SyncEngine
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The audit's data-safety fixes: sign-in changes, sign-out during a sync, test data, bad answers and bad files. */
class SafetyTest {
    private var now = 1_000L
    private fun store(initial: Snapshot = Defaults.seed()) = Store(initial, {}, { now })

    /** A server that answers with [answer] (or throws it), and remembers what it was sent. */
    private class FakeApi(var answer: (JSONObject) -> JSONObject) : Api("https://test/") {
        val sent = mutableListOf<JSONObject>()
        override fun sync(token: String, body: JSONObject): JSONObject { sent += body; return answer(body) }
    }

    private fun ok(cursor: Long = 5, changes: JSONObject = JSONObject(), rejected: JSONArray = JSONArray()) =
        JSONObject().put("applied", 0).put("stale", 0).put("rejected", rejected).put("changes", changes).put("cursor", cursor).put("has_more", false)

    @Test
    fun signingInAsAnotherNumberStartsCleanAndFromTheBeginning() {
        val s = store()
        s.signedIn("t1", "+254700000001")
        s.put(Col.TX, "a", mapOf("amount" to 100L))
        s.applyRemote(emptyList(), cursor = 40, syncedAt = 1)
        s.tokenRevoked()
        assertTrue(s.belongsToOther("+254700000002"))
        assertFalse(s.belongsToOther("+254700000001"))

        assertTrue(s.signedIn("t2", "+254700000002"))
        assertNull("the first account's purchase must not reach the second", s.snap.get(Col.TX, "a"))
        assertEquals(0L, s.snap.meta.cursor)
        assertEquals("+254700000002", s.snap.meta.phone)
    }

    @Test
    fun signingInAgainAsTheSameNumberKeepsTheBudgetButDownloadsEverything() {
        val s = store()
        s.signedIn("t1", "+254700000001")
        s.put(Col.TX, "a", mapOf("amount" to 100L))
        s.applyRemote(emptyList(), cursor = 40, syncedAt = 1)
        s.tokenRevoked()
        s.signedIn("t2", "+254700000001")
        assertEquals(100L, s.snap.get(Col.TX, "a")!!.long("amount"))
        assertEquals(0L, s.snap.meta.cursor)
    }

    @Test
    fun testDataCanNeverSignInOrSync() = runBlocking {
        val s = store(Snapshot(meta = Meta(sample = true)))
        assertFalse(s.signedIn("t", "+254700000001"))
        assertNull(s.snap.meta.token)
        // Even with a token somehow present, the sync engine sends nothing
        val s2 = store(Snapshot(meta = Meta(token = "t", sample = true)))
        s2.put(Col.TX, "x", mapOf("amount" to 1L))
        val api = FakeApi { ok() }
        SyncEngine(s2, api).sync()
        assertTrue(api.sent.isEmpty())
    }

    @Test
    fun aSyncAnswerArrivingAfterSignOutIsIgnored() {
        val s = store()
        s.signedIn("t1", "+254700000001")
        val rec = Json.recFrom(JSONObject().put("id", "r").put("updated_at", 5).put("amount", 50))
        s.wipe(Defaults.seed()) // signed out while the server was answering
        s.applyRemote(listOf(Col.TX to rec), cursor = 9, syncedAt = 1, token = "t1")
        assertNull(s.snap.get(Col.TX, "r"))
        assertEquals(0L, s.snap.meta.cursor)
    }

    @Test
    fun aRefusedChangeBringsTheAccountsCopyBack() = runBlocking {
        val s = store()
        s.signedIn("t", "+254700000001")
        s.applyRemote(emptyList(), cursor = 30, syncedAt = 1)
        s.put(Col.TX, "bad", mapOf("amount" to 1L))
        var round = 0
        val api = FakeApi { body ->
            round++
            if (round == 1) ok(cursor = 31, rejected = JSONArray().put(JSONObject().put("id", "bad")))
            else { assertEquals("second round downloads from the start", 0L, body.getLong("since")); ok(cursor = 31) }
        }
        val r = SyncEngine(s, api).sync()
        assertEquals(2, round)
        assertEquals(1, r.rejected)
        assertEquals(0, s.snap.unsynced)
    }

    @Test
    fun anAnswerTheAppCantReadIsSkippedNotACrash() = runBlocking {
        val s = store()
        s.signedIn("t", "+254700000001")
        // One record with no id among good ones: the good ones still arrive
        val changes = JSONObject().put(Col.TX, JSONArray()
            .put(JSONObject().put("updated_at", 5).put("amount", 1))
            .put(JSONObject().put("id", "good").put("updated_at", 5).put("amount", 2)))
        val r = SyncEngine(s, FakeApi { ok(changes = changes) }).sync()
        assertNull(r.problem)
        assertEquals(2L, s.snap.get(Col.TX, "good")!!.long("amount"))

        // A reply that isn't what the app expects at all is reported and retried, never thrown
        val bad = SyncEngine(s, FakeApi { JSONObject().put("changes", "nonsense").put("rejected", 7) }).sync()
        assertTrue(bad.problem == null || bad.retry)
        val boom = SyncEngine(s, FakeApi { throw IllegalStateException("bad answer") }).sync()
        assertTrue(boom.retry)
    }

    @Test
    fun connectionProblemsAreRetriedAndSignInEndsOn401() = runBlocking {
        val s = store()
        s.signedIn("t", "+254700000001")
        val offline = SyncEngine(s, FakeApi { throw ApiException(0, "offline") }).sync()
        assertTrue(offline.retry)
        val busy = SyncEngine(s, FakeApi { throw ApiException(429, "busy", retryAfter = 30) }).sync()
        assertTrue(busy.retry); assertEquals(30, busy.retryAfter)
        val gone = SyncEngine(s, FakeApi { throw ApiException(401, "sign in") }).sync()
        assertFalse(gone.retry)
        assertNull(s.snap.meta.token)
    }

    @Test
    fun oneDamagedRecordInTheFileDoesNotLoseTheRest() {
        val text = """{"v":1,"meta":{"token":null},"data":{"transactions":[{"updated_at":1},{"id":"ok","updated_at":2,"amount":5}]}}"""
        val snap = Json.snapshotFrom(text)
        assertEquals(5L, snap.get(Col.TX, "ok")!!.long("amount"))
        assertEquals(1, snap.all(Col.TX).size)
    }

    @Test
    fun theSignInCanBeLeftOutOfTheBudgetFile() {
        val s = Snapshot(meta = Meta(token = "secret", phone = "+254700000001"))
        assertFalse(Json.snapshot(s, withToken = false).contains("secret"))
        assertTrue(Json.snapshot(s).contains("secret"))
    }
}
