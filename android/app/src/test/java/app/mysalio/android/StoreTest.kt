package app.mysalio.android

import app.mysalio.android.data.Col
import app.mysalio.android.data.Defaults
import app.mysalio.android.data.Json
import app.mysalio.android.data.Rec
import app.mysalio.android.data.Snapshot
import app.mysalio.android.data.Store
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StoreTest {
    private var now = 1_000L
    private val saved = mutableListOf<Snapshot>()
    private fun store(initial: Snapshot = Snapshot()) = Store(initial, { saved += it }, { now })

    @Test
    fun changesAreSavedMarkedUnsyncedAndAlwaysMoveForward() {
        val s = store()
        s.put(Col.TX, "t1", mapOf("amount" to 100L))
        s.put(Col.TX, "t1", mapOf("amount" to 200L)) // same millisecond: still a newer change
        val r = s.snap.data[Col.TX]!!["t1"]!!
        assertEquals(1_001L, r.updatedAt)
        assertTrue(r.dirty)
        assertEquals(200L, r.long("amount"))
        assertEquals(2, saved.size)
    }

    @Test
    fun patchKeepsOtherFieldsAndDeleteLeavesAMarker() {
        val s = store()
        s.put(Col.LINES, "b", mapOf("name" to "Rent", "amount" to 9000L, "paid" to false))
        now = 2_000
        s.patch(Col.LINES, "b", mapOf("paid" to true))
        assertEquals("Rent", s.snap.get(Col.LINES, "b")!!.str("name"))
        assertTrue(s.snap.get(Col.LINES, "b")!!.bool("paid"))
        now = 3_000
        s.delete(Col.LINES, "b")
        assertNull(s.snap.get(Col.LINES, "b"))
        val marker = s.snap.data[Col.LINES]!!["b"]!!
        assertTrue(marker.deleted && marker.dirty && marker.fields.isEmpty())
    }

    @Test
    fun aSentRecordIsCleanUnlessItChangedWhileSending() {
        val s = store()
        s.put(Col.TX, "a", mapOf("amount" to 1L))
        s.put(Col.TX, "b", mapOf("amount" to 2L))
        val batch = s.dirtyBatch(10)
        now = 5_000
        s.put(Col.TX, "b", mapOf("amount" to 3L)) // edited during the sync
        s.markSent(batch)
        assertFalse(s.snap.data[Col.TX]!!["a"]!!.dirty)
        assertTrue(s.snap.data[Col.TX]!!["b"]!!.dirty)
        assertEquals(listOf("b"), s.dirtyBatch(10).map { it.second.id })
    }

    @Test
    fun theServerWinsUnlessThisPhoneHasANewerUnsyncedChange() {
        val s = store()
        now = 10_000
        s.put(Col.TX, "mine", mapOf("amount" to 1L))
        s.applyRemote(listOf(
            Col.TX to Rec("mine", 9_000, fields = mapOf("amount" to 99L)), // older than the local edit: ignored
            Col.TX to Rec("theirs", 9_500, fields = mapOf("amount" to 5L)),
        ), cursor = 7, syncedAt = 11_000)
        assertEquals(1L, s.snap.get(Col.TX, "mine")!!.long("amount"))
        assertEquals(5L, s.snap.get(Col.TX, "theirs")!!.long("amount"))
        assertFalse(s.snap.data[Col.TX]!!["theirs"]!!.dirty)
        assertEquals(7L, s.snap.meta.cursor)

        s.applyRemote(listOf(Col.TX to Rec("mine", 12_000, fields = mapOf("amount" to 42L))), cursor = 8, syncedAt = 12_500)
        assertEquals(42L, s.snap.get(Col.TX, "mine")!!.long("amount"))
        assertFalse(s.snap.data[Col.TX]!!["mine"]!!.dirty)
    }

    @Test
    fun aFreshPhoneHasTheDefaultCategoriesDatedSoTheAccountsCopyWins() {
        val seed = Defaults.seed()
        assertEquals(9, seed.live(Col.CATEGORIES).size)
        assertTrue(seed.live(Col.CATEGORIES).all { it.updatedAt == 1L && it.dirty })
        val s = store(seed)
        s.applyRemote(listOf(Col.CATEGORIES to Rec("food", 500, fields = mapOf("name" to "Chakula"))), 1, 600)
        assertEquals("Chakula", s.snap.get(Col.CATEGORIES, "food")!!.str("name"))
    }

    @Test
    fun theSavedFileReadsBackTheSame() {
        val s = store(Defaults.seed())
        s.put(Col.TX, "t1", mapOf("date" to "2026-12-13", "amount" to 150L, "cat_id" to "food", "note" to null))
        s.setSetting("start_day", 25L)
        s.delete(Col.CATEGORIES, "other")
        s.signedIn("1|token", "+254712345678")
        s.applyRemote(emptyList(), cursor = 12, syncedAt = 99)
        val back = Json.snapshotFrom(Json.snapshot(s.snap))
        assertEquals(s.snap, back)
    }

    @Test
    fun wipingReturnsToAFreshPhone() {
        val s = store(Defaults.seed())
        s.signedIn("t", "+254712345678")
        s.put(Col.TX, "t1", mapOf("amount" to 1L))
        s.wipe(Defaults.seed())
        assertFalse(s.snap.signedIn)
        assertTrue(s.snap.live(Col.TX).isEmpty())
    }

    @Test
    fun anEmptySavedSignInMeansSignedOut() {
        assertEquals(null, app.mysalio.android.data.Json.tokenFrom("""{"token":null}"""))
        assertEquals(null, app.mysalio.android.data.Json.tokenFrom("""{"token":"null"}""")) // saved by versions with the bug
        assertEquals(null, app.mysalio.android.data.Json.tokenFrom("{}"))
        assertEquals("7|abc", app.mysalio.android.data.Json.tokenFrom("""{"token":"7|abc"}"""))
    }
}
