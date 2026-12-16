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
    fun loadsTheSampleDecemberUpToToday() {
        val s = store()
        assertTrue(Sample.isEmpty(s.snap))
        s.loadSample("2026-12-16")
        val snap = s.snap
        assertTrue(snap.meta.sample)
        assertEquals(21, snap.live(Col.TX).size) // spending on or before the 16th only, never future-dated
        assertTrue(snap.live(Col.TX).all { it.str("date")!! <= "2026-12-16" })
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
        assertEquals(34, s.snap.live(Col.TX).size)
        assertTrue(Json.snapshotFrom(Json.snapshot(s.snap)).meta.sample)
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
    fun notOfferedOnceSignedIn() {
        val s = store()
        s.signedIn("token", "+254700000000")
        s.loadSample("2026-12-16")
        assertFalse(s.snap.meta.sample)
        assertEquals(0, s.snap.live(Col.TX).size)
    }
}
