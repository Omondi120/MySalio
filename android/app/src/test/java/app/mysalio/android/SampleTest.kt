package app.mysalio.android

import app.mysalio.android.data.BudgetMapper
import app.mysalio.android.data.Col
import app.mysalio.android.data.Defaults
import app.mysalio.android.data.Json
import app.mysalio.android.data.Sample
import app.mysalio.android.data.Snapshot
import app.mysalio.android.data.Store
import app.mysalio.core.MySalioCore
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** "Try it with test data": the one-file app's sample December, kept away from anyone's account. */
class SampleTest {
    private fun store(initial: Snapshot = Defaults.seed()) = Store(initial, persist = {}, clock = { 1_800_000_000_000 })

    @Test
    fun loadsTheSampleYearUpToToday() {
        val s = store()
        assertTrue(Sample.isEmpty(s.snap))
        s.loadSample("2026-12-16")
        val snap = s.snap
        assertTrue(snap.meta.sample)
        val dec = snap.live(Col.TX).filter { it.str("date")!!.startsWith("2026-12") }
        assertEquals(21, dec.size) // December: spending on or before the 16th only, never future-dated
        assertTrue(snap.live(Col.TX).all { it.str("date")!! <= "2026-12-16" })
        // Every month from January has a plan and spending
        assertEquals((1..12).map { "2026-${it.toString().padStart(2, '0')}" }, snap.live(Col.MONTHS).map { it.id }.sorted())
        assertEquals(12 * 8, snap.live(Col.LINES).size)
        assertEquals(393, snap.live(Col.TX).size)
        assertTrue(snap.live(Col.TX).none { it.str("note")!!.contains("Christmas") && !it.str("date")!!.startsWith("2026-12") })
        assertEquals("Isaya", snap.setting("name"))

        // The same figures as the emulator tour and the web app: 9,950 spent, 6,550 left to spend
        val c = MySalioCore(BudgetMapper.toBudget(snap), "2026-12-16").month("2026-12")
        assertEquals(9950L, Math.round(c.spent.toDouble()))
        assertEquals(6550L, Math.round(c.spendable.toDouble()))
    }

    @Test
    fun testDataIsNeverWaitingToSyncAndSurvivesARestart() {
        val s = store()
        s.loadSample("2026-12-31")
        assertEquals(0, s.snap.unsynced)
        assertEquals(34, s.snap.live(Col.TX).count { it.str("date")!!.startsWith("2026-12") })
        assertTrue(Json.snapshotFrom(Json.snapshot(s.snap)).meta.sample)
    }

    @Test
    fun midYearItStopsAtTodayAndTheSameRecordsAsTheWebApp() {
        val s = store()
        s.loadSample("2026-03-09") // before March's side gig on the 10th
        val snap = s.snap
        assertEquals(listOf("2026-01", "2026-02", "2026-03"), snap.live(Col.MONTHS).map { it.id }.sorted())
        assertTrue(snap.live(Col.TX).all { it.str("date")!! <= "2026-03-09" })
        assertEquals(0, snap.live(Col.EXTRA).size)
        assertTrue(snap.live(Col.TX).none { it.str("date") == "2026-02-29" || it.str("date") == "2026-02-30" })
        // This month only the rent is paid; past months' bills are all paid
        assertEquals(listOf(true, false), BudgetMapper.linesOf(snap, "2026-03").filter { it.str("type") == "fixed" }.map { it.bool("paid") })
        assertTrue(BudgetMapper.linesOf(snap, "2026-02").filter { it.str("type") == "fixed" }.all { it.bool("paid") })
        // Same numbers as the web app's sample.test.ts
        assertEquals(1000L, Sample.vary(1000, 12, 2))
        assertEquals(850L, Sample.vary(1000, 1, 2))
        assertEquals(50L, Sample.vary(50, 4, 0))
        val janTotal = snap.live(Col.TX).filter { it.str("date")!!.startsWith("2026-01") }.sumOf { it.long("amount")!! }
        assertEquals(SAMPLE_JAN_TOTAL, janTotal)
    }

    private companion object {
        /** January's spending in the sample, also checked by the web app's sample.test.ts. */
        const val SAMPLE_JAN_TOTAL = 16_750L
    }

    @Test
    fun eraseKeepsOnlyTheLanguage() {
        val s = store()
        s.setSetting("lang", "sw")
        s.loadSample("2026-12-16")
        assertEquals("sw", s.snap.setting("lang"))
        s.eraseSample()
        assertFalse(s.snap.meta.sample)
        assertTrue(Sample.isEmpty(s.snap))
        assertEquals(null, s.snap.setting("name"))
        assertEquals("sw", s.snap.setting("lang"))
        assertEquals(Defaults.CATEGORIES.size, s.snap.live(Col.CATEGORIES).size)
    }

    @Test
    fun startAgainEmptiesARealBudgetButNeverASignedInOne() {
        val s = store()
        s.setSetting("lang", "sw")
        s.setSetting("name", "Isaya")
        s.put(Col.TX, "t1", mapOf("date" to "2026-12-16", "amount" to 100L))
        assertFalse(Sample.isEmpty(s.snap))
        assertTrue(s.startAgain())
        assertTrue(Sample.isEmpty(s.snap))
        assertEquals(null, s.snap.setting("name"))
        assertEquals("sw", s.snap.setting("lang"))

        s.put(Col.TX, "t2", mapOf("date" to "2026-12-16", "amount" to 100L))
        assertTrue(s.signedIn("token", "isaya"))
        assertFalse(s.startAgain())
        assertFalse(Sample.isEmpty(s.snap))
    }

    @Test
    fun notOfferedOnceSignedIn() {
        val s = store()
        s.signedIn("token", "+254700000000")
        s.loadSample("2026-12-16")
        assertFalse(s.snap.meta.sample)
        assertEquals(0, s.snap.live(Col.TX).size)
    }
}
