package app.mysalio.android

import app.mysalio.android.data.BudgetMapper
import app.mysalio.android.data.Col
import app.mysalio.android.data.DateRange
import app.mysalio.android.data.Insights
import app.mysalio.android.data.Period
import app.mysalio.android.data.Rec
import app.mysalio.android.data.Snapshot
import app.mysalio.android.data.Tone
import app.mysalio.core.MySalioCore
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The same cases as the web app's insights.test.ts, so both apps show the same Insights. */
class InsightsTest {
    private val today = "2026-12-16"

    /** A made-up December: income 30,000, rent 9,000 (paid 9,500), a food limit of 6,000; food and transport spending. */
    private fun sample(extra: Map<String, Map<String, Rec>> = emptyMap()): Snapshot {
        val data = HashMap<String, MutableMap<String, Rec>>()
        fun add(col: String, id: String, vararg f: Pair<String, Any?>) {
            data.getOrPut(col) { LinkedHashMap() }[id] = Rec(id, 1, fields = mapOf(*f))
        }
        add(Col.CATEGORIES, "food", "name" to "Food", "position" to 0L)
        add(Col.CATEGORIES, "transport", "name" to "Transport", "position" to 1L)
        add(Col.MONTHS, "2026-12", "ym" to "2026-12", "income" to 30000L)
        add(Col.LINES, "rent", "ym" to "2026-12", "type" to "fixed", "name" to "Rent", "amount" to 9000L, "paid" to true, "paid_amt" to 9500L, "position" to 0L)
        add(Col.LINES, "food", "ym" to "2026-12", "type" to "spend", "cat_id" to "food", "amount" to 6000L, "position" to 1L)
        add(Col.TX, "a", "date" to "2026-12-02", "amount" to 1200L, "cat_id" to "food", "method" to "M-Pesa")
        add(Col.TX, "b", "date" to "2026-12-10", "amount" to 500L, "cat_id" to "transport", "method" to "Cash")
        add(Col.TX, "c", "date" to "2026-11-28", "amount" to 300L, "cat_id" to "food", "method" to "M-Pesa")
        for ((col, recs) in extra) data.getOrPut(col) { LinkedHashMap() }.putAll(recs)
        return Snapshot(data)
    }

    private fun core(s: Snapshot) = MySalioCore(BudgetMapper.toBudget(s), today)
    private val kes = { v: Double -> "KES ${Insights.round(v)}" }

    @Test
    fun countsDaysAndStartsWeeksOnMonday() {
        assertEquals(3, Insights.daysBetween("2026-12-01", "2026-12-03"))
        assertEquals(2, Insights.daysBetween("2026-11-30", "2026-12-01"))
        assertEquals("2026-12-14", Insights.weekStart("2026-12-16")) // a Wednesday
        assertEquals("2026-12-14", Insights.weekStart("2026-12-14"))
        assertEquals("2026-12-14", Insights.weekStart("2026-12-20")) // Sunday ends the week
    }

    @Test
    fun turnsAPeriodIntoDatesOnlyInTheCurrentMonth() {
        assertEquals(DateRange(today, today), Insights.periodRange(Period.TODAY, null, "2026-12", "2026-12", today))
        assertEquals(DateRange("2026-12-15", "2026-12-15"), Insights.periodRange(Period.YESTERDAY, null, "2026-12", "2026-12", today))
        assertEquals(DateRange("2026-12-14", today), Insights.periodRange(Period.WEEK, null, "2026-12", "2026-12", today))
        assertNull(Insights.periodRange(Period.MONTH, null, "2026-12", "2026-12", today))
        assertNull(Insights.periodRange(Period.WEEK, null, "2026-11", "2026-12", today))
        val r = DateRange("2026-11-20", "2026-12-05")
        assertEquals(r, Insights.periodRange(Period.CUSTOM, r, "2026-11", "2026-12", today))
    }

    @Test
    fun buildsTheTrendAgainstPlanPaceAndEachDaysGuide() {
        val s = sample()
        val t = Insights.trendOf(core(s), "2026-12", Insights.txOf(s))
        assertEquals(31, t.days)
        assertEquals(16, t.dayN)
        assertEquals(20500L, t.pot) // rent counts at what was paid: 9,500
        assertEquals(1200L, t.byDay[2])
        assertEquals(1700L, t.cum[16])
        assertEquals(20500.0, t.paceBy(31), 1e-9)
        assertEquals(20500.0 / 31, t.guide[1], 1e-6)
        assertEquals((20500.0 - 1200) / 29, t.guide[3], 1e-6)
    }

    @Test
    fun judgesUnplannedByEachPurchasesOwnMonthAcrossACustomRange() {
        val s = sample(mapOf(Col.MONTHS to mapOf("2026-11" to Rec("2026-11", 1, fields = mapOf("ym" to "2026-11", "income" to 1000L)))))
        val c = core(s)
        val p = Insights.scopeOf(c, Insights.txOf(s), "2026-12", DateRange("2026-11-20", "2026-12-05"))
        assertEquals(listOf("a", "c"), p.tx.map { it.id }.sorted())
        assertEquals(1500L, p.spent)
        assertEquals(300L, p.unplanned) // November's plan had no food limit, so its food purchase was unplanned
        assertEquals(16, p.days)
        assertEquals(20500.0 / 31, Insights.averageGuide(c, DateRange("2026-12-01", "2026-12-01")), 1e-6)
    }

    @Test
    fun coversTheWholeMonthWhenNoPeriodIsPicked() {
        val s = sample()
        val p = Insights.scopeOf(core(s), Insights.txOf(s), "2026-12", null)
        assertTrue(p.monthly)
        assertEquals(1700L, p.spent)
        assertEquals(500L, p.unplanned)
        assertEquals(mapOf("food" to 1200L, "transport" to 500L), p.byCat)
        assertEquals(16, p.days)
    }

    @Test
    fun listsWhatStandsOutWorstFirst() {
        // By day 16 of November only this one counts (the 28 November purchase is later in the month)
        val s = sample(mapOf(Col.TX to mapOf("d" to Rec("d", 1, fields = mapOf("date" to "2026-11-08", "amount" to 300L, "cat_id" to "food")))))
        val f = Insights.monthFindings(
            core(s), "2026-12", s, Insights.txOf(s),
            catName = { if (it == "food") "Food" else "Transport" }, monthName = { it }, dayName = { it }, kes = kes,
        )
        val titles = f.map { it.title }
        for (want in listOf(
            "29% of spending was unplanned",
            "Rent came in KES 500 over plan",
            "KES 8881 under plan pace", // 20,500 × 16/31 = 10,581 by now; 1,700 spent
            "Food is your biggest category",
            "Biggest day: 2026-12-02",
            "KES 1400 more than 2026-11 by day 16",
        )) assertTrue("missing: $want in $titles", want in titles)
        assertEquals(Tone.AMBER, f.first().tone)
        assertEquals(Tone.INFO, f.last().tone)
    }
}
