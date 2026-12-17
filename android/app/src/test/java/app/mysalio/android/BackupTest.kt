package app.mysalio.android

import app.mysalio.android.data.Backup
import app.mysalio.android.data.BudgetMapper
import app.mysalio.android.data.Col
import app.mysalio.android.data.Defaults
import app.mysalio.android.data.PlanRules
import app.mysalio.android.data.Reviews
import app.mysalio.android.data.Store
import app.mysalio.android.data.Tier
import app.mysalio.core.MySalioCore
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Batch 4: backup in the one-file app's format, restore, CSV, the week and year reviews, and the trial. Made-up data only. */
class BackupTest {
    private var now = 1_800_000_000_000
    private fun store() = Store(Defaults.seed(), persist = {}, clock = { now++ })
    private fun core(s: Store, today: String = "2026-12-16") = MySalioCore(BudgetMapper.toBudget(s.snap), today)

    /** A backup as the one-file web app writes it (its S object). */
    private val webBackup = """
        {"v":1,"cats":[{"id":"food","name":"Food","icon":"🍲","color":"#c2410c","carry":true},{"id":"transport","name":"Transport","icon":"🚌","color":"#1f5fa8"}],
         "months":{"2026-12":{"income":30000,"extra":[{"id":"x1","amount":2500,"date":"2026-12-10","note":"Side gig"}],
           "lines":[{"id":"l1","type":"fixed","name":"Rent","amount":9000,"paid":true},
                    {"id":"l2","type":"fixed","name":"SACCO","amount":2000,"paid":false,"paidAmt":500,"kind":"loan","due":20},
                    {"id":"l3","type":"spend","catId":"food","amount":7000},
                    {"id":"l4","type":"save","name":"Emergency fund","amount":3000,"goalId":"g1"}]}},
         "tx":[{"id":"t1","date":"2026-12-02","amount":1000,"catId":"food","method":"Bank","note":"Supermarket"},
               {"id":"t2","date":"2026-12-03","amount":"450","catId":"transport","method":"Teleport","note":"=SUM(A1)"},
               {"id":"bad id!","date":"2026-12-03","amount":5,"catId":"food"}],
         "goals":[{"id":"g1","name":"Emergency fund","target":50000,"by":"2027-12","start":15000,"moves":[{"id":"m1","date":"2026-12-05","amount":2000,"note":"Chama"}]}],
         "name":"Isaya","startDay":1,"lang":"sw","lastMethod":"M-Pesa"}
    """.trimIndent()

    @Test
    fun hugeAndEmptyAmountsInABackupCannotBreakTheBudget() {
        // A tampered or damaged file: an absurd income, a zero purchase, and an amount too big for a number
        val bad = webBackup
            .replace("\"income\":30000", "\"income\":1e300")
            .replace("\"amount\":1000,\"catId\":\"food\"", "\"amount\":0,\"catId\":\"food\"")
        val p = Backup.parse(bad, now)!!
        assertEquals(1, p.purchases) // the KES 0 purchase is dropped
        val s = store()
        assertTrue(s.restore(p))
        assertEquals(Backup.MAX_AMOUNT, s.snap.get(Col.MONTHS, "2026-12")?.long("income")) // capped, not infinity
        core(s).month("2026-12") // and the budget still works it out
        assertEquals(1500L, app.mysalio.android.ui.parseKes("1500.50"))
    }

    @Test
    fun restoresTheWebAppsBackup() {
        val p = Backup.parse(webBackup, now)!!
        assertEquals(2, p.purchases) // the record with a bad id is dropped, as the web app's clean() does
        assertFalse(p.sample)
        val s = store()
        assertTrue(s.restore(p))
        val c = core(s).month("2026-12")
        assertEquals(32_500, c.income)
        assertEquals(1_450, c.spent)
        assertEquals("Cash", s.snap.get(Col.TX, "t2")?.str("method")) // an unknown method becomes Cash
        assertEquals("loan", s.snap.get(Col.LINES, "l2")?.str("kind"))
        assertEquals(500L, s.snap.get(Col.LINES, "l2")?.long("paid_amt"))
        assertEquals("g1", s.snap.get(Col.LINES, "l4")?.str("goal_id"))
        assertTrue(s.snap.get(Col.CATEGORIES, "food")!!.bool("carry"))
        assertEquals("sw", s.snap.setting("lang"))
        assertEquals(20_000, core(s).goalProgress(core(s).budget.goals.single()).saved)
        // Restored records sync, and what was on the phone but not in the backup is deleted (so the account matches too)
        assertTrue(s.snap.data[Col.TX]!!.values.all { it.dirty })
        assertNull(s.snap.get(Col.CATEGORIES, "health"))
        assertTrue(s.snap.data[Col.CATEGORIES]!!.getValue("health").deleted)
    }

    @Test
    fun androidBackupRoundTrips() {
        val a = store()
        assertTrue(a.restore(Backup.parse(webBackup, now)!!))
        val json = Backup.toJson(a.snap)
        // It's the web app's shape: catId/paidAmt/goalId, months keyed by month
        val o = JSONObject(json)
        assertEquals("food", o.getJSONArray("tx").getJSONObject(0).getString("catId"))
        assertEquals(500, o.getJSONObject("months").getJSONObject("2026-12").getJSONArray("lines").getJSONObject(1).getInt("paidAmt"))
        val b = store()
        assertTrue(b.restore(Backup.parse(json, now)!!))
        val ca = core(a).month("2026-12"); val cb = core(b).month("2026-12")
        assertEquals(ca.income, cb.income)
        assertEquals(ca.spendable, cb.spendable)
        assertEquals(ca.safeToday, cb.safeToday, 0.001)
        assertEquals(ca.cats.map { it.limit }, cb.cats.map { it.limit })
    }

    @Test
    fun refusesOtherFilesAndTestDataWhileSignedIn() {
        assertNull(Backup.parse("not json", now))
        assertNull(Backup.parse("""{"hello":"world"}""", now))
        val sample = Backup.parse(webBackup.replace("\"v\":1,", "\"v\":1,\"isSample\":true,"), now)!!
        assertTrue(sample.sample)
        val s = store()
        s.signedIn("test-token", "+254700000000")
        assertFalse(s.restore(sample)) // test data never goes into an account
        val out = store()
        assertTrue(out.restore(sample))
        assertTrue(out.snap.meta.sample)
        assertEquals(0, out.snap.unsynced)
    }

    @Test
    fun csvIsSafeForSpreadsheets() {
        assertEquals("'=SUM(A1)", Backup.cell("=SUM(A1)"))
        assertEquals("\"a, \"\"b\"\"\"", Backup.cell("a, \"b\""))
        val s = store()
        s.restore(Backup.parse(webBackup, now)!!)
        val csv = Backup.csv(s.snap, core(s))
        assertTrue(csv.startsWith("﻿Record,Month,Date"))
        assertTrue(csv.contains("Budget line,2026-12,,Loan / contribution,SACCO,2000,,Part (500),,"))
        assertTrue(csv.contains("Purchase,2026-12,2026-12-03,Spending,Transport,450,Cash,,Unplanned,'=SUM(A1)"))
    }

    @Test
    fun weekInReview() {
        val s = store()
        s.restore(Backup.parse(webBackup, now)!!)
        val c = core(s, "2026-12-08")
        // Mon 30 Nov – Sun 6 Dec: November has no budget, December's days do
        val w = Reviews.week(c, "2026-11-30")
        assertEquals("2026-12-06", w.end)
        assertEquals(1_450, w.spent)
        assertEquals(6, w.planned) // 1–6 Dec
        // Day 1's guide is the even split: (32,500 − 11,000 bills − 3,000 savings) ÷ 31; nothing spent on day 1, so day 2 shares it over 30
        assertEquals(18_500.0 / 31, w.days[1].guide, 0.01)
        assertEquals(18_500.0 / 30, w.days[2].guide, 0.01)
        assertEquals((18_500.0 - 1_000) / 29, w.days[3].guide, 0.01)
        assertEquals(450, w.unplanned) // transport has no limit
        assertEquals("2026-11-30", Reviews.weekToShow(c, "2026-12-08", null))
        assertNull(Reviews.weekToShow(c, "2026-12-08", "2026-11-30")) // already seen
        assertNull(Reviews.weekToShow(c, "2026-12-11", null)) // only Monday to Wednesday
    }

    @Test
    fun calendarGuidesAndShortAmounts() {
        val s = store()
        s.restore(Backup.parse(webBackup, now)!!)
        val c = core(s, "2026-12-16")
        val g = Reviews.guides(c, "2026-12")
        assertEquals(31, g.size)
        // The guide on 16 Dec is what was left that morning shared over 16 days; it matches Home's "a day"
        assertEquals(c.month("2026-12").dailyGuide, g.getValue("2026-12-16"), 0.01)
        assertEquals("950", app.mysalio.android.ui.shortAmt(950))
        assertEquals("1.3k", app.mysalio.android.ui.shortAmt(1_250))
        assertEquals("45k", app.mysalio.android.ui.shortAmt(45_000))
        assertEquals("1.2M", app.mysalio.android.ui.shortAmt(1_200_000))
        assertEquals("2k", app.mysalio.android.ui.shortAmt(2_000))
    }

    @Test
    fun yearInReviewAndTrial() {
        val s = store()
        s.restore(Backup.parse(webBackup, now)!!)
        val c = core(s, "2027-01-05")
        val y = Reviews.year(c, "2026")
        assertEquals(1, y.rows.size)
        assertEquals(1_450, y.spent)
        assertEquals(3_000, y.saved)
        assertEquals("2026", Reviews.yearToShow(c, "2027-01-05", null))
        assertNull(Reviews.yearToShow(c, "2027-02-01", null)) // January only

        val day = 86_400_000L
        assertEquals(Tier.TRIAL, PlanRules.tier(0, null, 29 * day))
        assertEquals(Tier.FREE, PlanRules.tier(0, null, 30 * day))
        assertEquals(Tier.PAID, PlanRules.tier(0, 40 * day, 31 * day))
        assertEquals(30, PlanRules.daysLeft(0, 0))
        assertEquals(1, PlanRules.daysLeft(0, 29 * day + 1))
        assertEquals(17, PlanRules.yearlySaving)
    }
}
