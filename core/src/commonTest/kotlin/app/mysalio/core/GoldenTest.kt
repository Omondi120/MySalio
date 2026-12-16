package app.mysalio.core

import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.test.fail

/*
 * Parity tests: the Kotlin core must give exactly the answers the web app gives today. The expected values were
 * recorded from the web app (tools/export_golden.js) and turned into GoldenData.kt (tools/gen_golden.py).
 */

internal class ExpCat(val lineId: String, val catId: String, val spent: Double, val limit: Double, val planned: Double,
                      val carried: Double, val left: Double, val pct: Double, val tone: String)

internal class ExpMonth(val ym: String, val start: String, val end: String, val days: Int, val hasPlan: Boolean,
                        val nums: Map<String, Double>, val byCat: Map<String, Long>, val cats: List<ExpCat>,
                        val guides: Map<String, Double>, val due: Map<String, String?>)

internal class ExpForecast(val early: Boolean, val payday: String, val need: Int = 0, val pace: Double = 0.0,
                           val lastDay: String = "", val end: Double = 0.0, val guide: Double = 0.0, val ok: Boolean = false,
                           val over: Boolean = false, val runOut: String? = null, val short: Int? = null)

internal class ExpGoal(val id: String, val saved: Double, val left: Double, val pct: Double, val monthly: Double,
                       val monthsLeft: Int?, val need: Double, val eta: String?, val state: String)

internal class Scenario(val name: String, val today: String, val cur: String, val budget: Budget, val months: List<ExpMonth>,
                        val forecast: ExpForecast?, val goals: List<ExpGoal>)

internal class CalMonth(val ym: String, val start: String, val end: String, val days: Int, val next: String, val prev: String,
                        val plus13: String, val minus25: String)

internal class CalDate(val date: String, val ym: String, val dayNo: Int)

internal class CalCase(val startDay: Int, val months: List<CalMonth>, val dates: List<CalDate>)

private fun near(what: String, expected: Double, actual: Double) {
    if (abs(expected - actual) > 1e-9 * maxOf(1.0, abs(expected))) fail("$what: expected $expected but was $actual")
}

class GoldenTest {
    private val tones = mapOf("ok" to CategoryTone.OK, "amber" to CategoryTone.AMBER, "red" to CategoryTone.LIMIT_REACHED, "over" to CategoryTone.OVER)

    private fun numbers(c: MonthSummary): Map<String, Double> = mapOf(
        "income" to c.income.toDouble(), "extra" to c.extra.toDouble(), "fixedTotal" to c.fixedTotal.toDouble(),
        "paidFixed" to c.paidFixed.toDouble(), "unpaidFixed" to c.unpaidFixed.toDouble(), "loanTotal" to c.loanTotal.toDouble(),
        "unpaidLoans" to c.unpaidLoans.toDouble(), "billsTotal" to c.billsTotal.toDouble(), "unpaidBills" to c.unpaidBills.toDouble(),
        "unpaidCount" to c.unpaidCount.toDouble(), "saveTotal" to c.saveTotal.toDouble(), "limitTotal" to c.limitTotal.toDouble(),
        "spent" to c.spent.toDouble(), "unplanned" to c.unplanned.toDouble(), "spendable" to c.spendable.toDouble(),
        "unallocated" to c.unallocated.toDouble(), "daysLeft" to c.daysLeft.toDouble(), "spentToday" to c.spentToday.toDouble(),
        "dailyGuide" to c.dailyGuide, "safeToday" to c.safeToday)

    @Test
    fun everyScenarioMatchesTheWebApp() {
        val scenarios = goldenScenarios()
        assertTrue(scenarios.size >= 10, "golden data missing")
        for (sc in scenarios) {
            val core = MySalioCore(sc.budget, sc.today)
            val p = sc.name
            assertEquals(sc.cur, core.currentMonth, "$p current month")
            for (m in sc.months) {
                val q = "$p ${m.ym}"
                assertEquals(m.start, core.calendar.ymStart(m.ym), "$q start")
                assertEquals(m.end, core.calendar.ymEnd(m.ym), "$q end")
                assertEquals(m.days, core.calendar.daysIn(m.ym), "$q days")
                val c = core.month(m.ym)
                assertEquals(m.hasPlan, c.hasPlan, "$q hasPlan")
                val got = numbers(c)
                m.nums.forEach { (k, v) -> near("$q $k", v, got.getValue(k)) }
                assertEquals(m.byCat, c.byCat, "$q byCat")
                assertEquals(m.cats.size, c.cats.size, "$q cats")
                m.cats.zip(c.cats).forEach { (e, a) ->
                    val r = "$q cat ${e.catId}"
                    assertEquals(e.lineId, a.lineId, "$r line")
                    assertEquals(e.catId, a.catId, r)
                    near("$r spent", e.spent, a.spent.toDouble()); near("$r limit", e.limit, a.limit.toDouble())
                    near("$r planned", e.planned, a.planned.toDouble()); near("$r carried", e.carried, a.carried.toDouble())
                    near("$r left", e.left, a.left.toDouble()); near("$r pct", e.pct, a.pct)
                    assertEquals(tones.getValue(e.tone), a.tone, "$r tone")
                }
                val guides = core.dailyGuides(m.ym)
                assertEquals(m.guides.keys.toList(), guides.keys.toList(), "$q guide days")
                m.guides.forEach { (d, v) -> near("$q guide $d", v, guides.getValue(d)) }
                val lines = sc.budget.months[m.ym]?.lines ?: emptyList()
                m.due.forEach { (id, ds) -> assertEquals(ds, core.dueDate(lines.first { it.id == id }, m.ym), "$q due $id") }
            }
            checkForecast(p, sc.forecast, core.forecast())
            assertEquals(sc.goals.size, sc.budget.goals.size, "$p goals")
            sc.goals.zip(sc.budget.goals).forEach { (e, goal) ->
                val a = core.goalProgress(goal)
                val r = "$p goal ${e.id}"
                near("$r saved", e.saved, a.saved.toDouble()); near("$r left", e.left, a.left.toDouble())
                near("$r pct", e.pct, a.pct); near("$r monthly", e.monthly, a.monthly.toDouble())
                assertEquals(e.monthsLeft, a.monthsLeft, "$r monthsLeft"); near("$r need", e.need, a.need.toDouble())
                assertEquals(e.eta, a.eta, "$r eta"); assertEquals(GoalState.valueOf(e.state), a.state, "$r state")
            }
        }
    }

    private fun checkForecast(p: String, e: ExpForecast?, a: Forecast?) {
        if (e == null) { assertNull(a, "$p forecast"); return }
        assertNotNull(a, "$p forecast")
        if (e.early) {
            val x = a as? Forecast.TooEarly ?: fail("$p forecast should be too early, was $a")
            assertEquals(e.payday, x.payday, "$p payday"); assertEquals(e.need, x.needDays, "$p need")
            return
        }
        val x = a as? Forecast.Ready ?: fail("$p forecast should be ready, was $a")
        near("$p pace", e.pace, x.pace); near("$p end", e.end, x.end); near("$p guide", e.guide, x.guide)
        assertEquals(e.payday, x.payday, "$p payday"); assertEquals(e.lastDay, x.lastDay, "$p lastDay")
        assertEquals(e.ok, x.ok, "$p ok"); assertEquals(e.over, x.over, "$p over")
        assertEquals(e.runOut, x.runOut, "$p runOut"); assertEquals(e.short, x.daysShort, "$p short")
    }

    @Test
    fun calendarMathsMatchesTheWebApp() {
        for (c in goldenCalendar()) {
            val cal = BudgetCalendar(c.startDay)
            for (m in c.months) {
                val q = "start ${c.startDay} ${m.ym}"
                assertEquals(m.start, cal.ymStart(m.ym), "$q start"); assertEquals(m.end, cal.ymEnd(m.ym), "$q end")
                assertEquals(m.days, cal.daysIn(m.ym), "$q days")
                assertEquals(m.next, Dates.ymAdd(m.ym, 1), "$q next"); assertEquals(m.prev, Dates.ymAdd(m.ym, -1), "$q prev")
                assertEquals(m.plus13, Dates.ymAdd(m.ym, 13), "$q +13"); assertEquals(m.minus25, Dates.ymAdd(m.ym, -25), "$q -25")
            }
            for (d in c.dates) {
                assertEquals(d.ym, cal.ymOf(d.date), "start ${c.startDay} ${d.date} month")
                assertEquals(d.dayNo, cal.dayNo(d.ym, d.date), "start ${c.startDay} ${d.date} day")
            }
        }
    }

    @Test
    fun safeToSpendFormulaStaysTheSame() {
        // The one rule that must never change: guide = max(0, spendable + spent today) ÷ days left; safe = guide − spent today
        val b = Budget(cats = listOf(Category("food")), startDay = 1,
            months = mapOf("2026-12" to Month(income = 30000, lines = listOf(
                Line("rent", LineType.FIXED, 9000, paid = true), Line("power", LineType.FIXED, 1500),
                Line("sav", LineType.SAVE, 3000), Line("food", LineType.SPEND, 7000, catId = "food")))),
            tx = listOf(Tx("a", "2026-12-02", 1000, "food"), Tx("b", "2026-12-13", 300, "food")))
        val c = MySalioCore(b, "2026-12-13").month("2026-12")
        assertEquals(30000L - 9000 - 1500 - 3000 - 1300, c.spendable)
        assertEquals(19, c.daysLeft)
        near("guide", (c.spendable + 300).toDouble() / 19, c.dailyGuide)
        near("safe", c.dailyGuide - 300, c.safeToday)
    }

    @Test
    fun datesRoundTrip() {
        for (ds in listOf("1970-01-01", "2000-02-29", "2026-12-31", "2028-02-29", "2100-03-01")) {
            assertEquals(ds, Dates.fromEpochDay(Dates.parse(ds)))
        }
        assertEquals("2027-03-01", Dates.addDays("2027-02-28", 1))
        assertEquals("2028-02-29", Dates.addDays("2028-02-28", 1))
    }
}
