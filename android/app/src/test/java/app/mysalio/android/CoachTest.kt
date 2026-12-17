package app.mysalio.android

import app.mysalio.android.data.BudgetMapper
import app.mysalio.android.data.Coach
import app.mysalio.android.data.Col
import app.mysalio.android.data.Defaults
import app.mysalio.android.data.Store
import app.mysalio.android.ui.kes
import app.mysalio.core.Dates
import app.mysalio.core.MySalioCore
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate

/** Money Coach, with the same made-up records as the web app's coach.test.ts. Today: Thursday 17 Dec 2026, payday on the 1st. */
class CoachTest {
    private val today = "2026-12-17"
    private var now = 1_800_000_000_000
    private var n = 0
    private val names = Coach.Names(kes = { kes(it) }, cat = { it }, date = { it })
    private fun store() = Store(Defaults.seed(), persist = {}, clock = { now++ })
    private fun Store.tx(date: String, amount: Long, cat: String) = put(Col.TX, "t${n++}", mapOf("date" to date, "amount" to amount, "cat_id" to cat))
    private fun run(s: Store) = Coach.of(s.snap, MySalioCore(BudgetMapper.toBudget(s.snap), today), today, names)
    private fun days(from: String, f: (String) -> Unit) { var d = from; while (d <= today) { f(d); d = Dates.addDays(d, 1) } }

    @Test
    fun waitsForTwoWeeksOfRecords() {
        val s = store().apply { tx("2026-12-10", 500, "food") }
        val r = run(s)
        assertEquals(8, r.dataDays)
        assertEquals(listOf("record", "learning"), r.tips.map { it.id }) // last purchase a week ago
    }

    @Test
    fun noticesWeekendsThatCostMore() {
        val s = store().apply {
            days("2026-11-20") { d -> tx(d, if (LocalDate.parse(d).dayOfWeek in setOf(DayOfWeek.SATURDAY, DayOfWeek.SUNDAY)) 600 else 200, "food") }
        }
        val r = run(s)
        val w = r.tips.first { it.id == "weekend" }
        assertEquals("You spend about KES 600 a day on weekends, against KES 200 on weekdays.", w.why)
        assertEquals(1700L, w.saving)
        assertEquals(false, r.tips.first { it.id == "nospend" }.strength)
        assertEquals(1700L, r.canFree)
    }

    @Test
    fun addsUpSmallBuys() {
        val s = store().apply { days("2026-11-20") { d -> tx(d, 150, "airtime") } }
        val t = run(s).tips.first { it.id == "small" }
        assertEquals("28 purchases under KES 200 in the last 4 weeks: about KES 4,600 a month, mostly airtime.", t.why)
        assertEquals(1100L, t.saving)
    }

    @Test
    fun readsLimitsPaydayWeekSavingsAndLoansFromThePlan() {
        val s = store().apply {
            for ((ym, food) in listOf("2026-09" to 6000L, "2026-10" to 8000L, "2026-11" to 8000L)) {
                put(Col.MONTHS, ym, mapOf("ym" to ym, "income" to 30_000L))
                put(Col.LINES, "f$ym", mapOf("ym" to ym, "type" to "spend", "cat_id" to "food", "amount" to 7000L, "position" to 0L))
                put(Col.LINES, "t$ym", mapOf("ym" to ym, "type" to "spend", "cat_id" to "transport", "amount" to 3500L, "position" to 1L))
                tx("$ym-02", food, "food")
                tx("$ym-20", 2000, "transport")
            }
            put(Col.MONTHS, "2026-12", mapOf("ym" to "2026-12", "income" to 30_000L))
            put(Col.LINES, "rent", mapOf("ym" to "2026-12", "type" to "fixed", "name" to "Rent", "amount" to 9000L, "paid" to false, "position" to 0L))
            put(Col.LINES, "fuliza", mapOf("ym" to "2026-12", "type" to "fixed", "name" to "Fuliza", "kind" to "loan", "amount" to 7000L, "paid" to false, "position" to 1L))
        }
        val r = run(s)
        assertEquals(listOf("record", "room-transport", "payday", "over-food", "save", "loans", "nospend"), r.tips.map { it.id })
        fun by(id: String) = r.tips.first { it.id == id }
        assertEquals("Over its limit in 2 of the last 3 months, by about KES 1,000 each time.", by("over-food").why)
        assertTrue(by("over-food").action.contains("set food to KES 7,300"))
        assertEquals(1500L, by("room-transport").saving)
        assertEquals("You've used about 57% of its limit in each of the last 3 months.", by("room-transport").why)
        assertTrue(by("payday").why.contains("In 3 of your last 3 months"))
        assertTrue(by("save").action.contains("Set KES 1,400 aside first"))
        assertEquals("Loans take 23% of your income", by("loans").title)
        assertEquals(true, by("nospend").strength)
        assertEquals(1500L, r.canFree)
    }
}
