package app.mysalio.android

import app.mysalio.android.data.BudgetMapper
import app.mysalio.android.data.Col
import app.mysalio.android.data.Defaults
import app.mysalio.android.data.Planning
import app.mysalio.android.data.Store
import app.mysalio.core.GoalState
import app.mysalio.core.MySalioCore
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Batch 2: month setup, extra income, carry over and savings goals, with made-up numbers. */
class PlanningTest {
    private var now = 1_800_000_000_000
    private fun store() = Store(Defaults.seed(), persist = {}, clock = { now++ })
    private fun core(s: Store, today: String = "2026-12-16") = MySalioCore(BudgetMapper.toBudget(s.snap), today)

    @Test
    fun starterTemplateIsSizedToIncome() {
        val lines = Planning.template(80_000, Defaults.CATEGORIES.map { it.first.first }.toSet())
        assertEquals(7, lines.size)
        assertEquals(24_000L, lines[0]["amount"]) // rent 30%
        assertEquals(12_000L, lines.first { it["cat_id"] == "food" }["amount"]) // food 15%
        assertEquals(8_000L, lines.last()["amount"]) // savings 10%
        assertEquals(4, Planning.template(80_000, setOf("food")).size) // limits only for categories that exist
    }

    @Test
    fun copyingAMonthResetsBills() {
        val s = store()
        s.put(Col.MONTHS, "2026-11", mapOf("ym" to "2026-11", "income" to 30_000L))
        s.put(Col.LINES, "rent", mapOf("ym" to "2026-11", "type" to "fixed", "name" to "Rent", "amount" to 9_000L, "paid" to true, "paid_amt" to 9_500L, "position" to 0L))
        assertEquals("2026-11", Planning.prevPlan(s.snap, "2026-12"))
        assertNull(Planning.prevPlan(s.snap, "2026-11"))
        val copy = Planning.copyLines(BudgetMapper.linesOf(s.snap, "2026-11")).single()
        assertEquals(false, copy["paid"])
        assertNull(copy["paid_amt"])
        assertEquals("Rent", copy["name"])
        assertEquals(false, "ym" in copy)
    }

    @Test
    fun extraIncomeAndCarryOver() {
        val s = store()
        s.put(Col.MONTHS, "2026-11", mapOf("ym" to "2026-11", "income" to 20_000L))
        s.put(Col.LINES, "n-food", mapOf("ym" to "2026-11", "type" to "spend", "cat_id" to "food", "amount" to 5_000L))
        s.put(Col.TX, "t1", mapOf("date" to "2026-11-10", "amount" to 3_000L, "cat_id" to "food", "method" to "Cash"))
        s.put(Col.MONTHS, "2026-12", mapOf("ym" to "2026-12", "income" to 20_000L))
        s.put(Col.LINES, "d-food", mapOf("ym" to "2026-12", "type" to "spend", "cat_id" to "food", "amount" to 5_000L))
        s.put(Col.EXTRA, "x1", mapOf("ym" to "2026-12", "amount" to 2_500L, "note" to "Side gig", "date" to "2026-12-16"))
        assertEquals(22_500, core(s).month("2026-12").income)
        assertEquals(5_000, core(s).month("2026-12").cats.single().limit) // carry is off: no change

        s.patch(Col.CATEGORIES, "food", mapOf("carry" to true))
        val food = core(s).month("2026-12").cats.single()
        assertEquals(2_000, food.carried) // November's unspent 2,000 moves in
        assertEquals(7_000, food.limit)
        assertEquals(22_500, core(s).month("2026-12").income) // income doesn't change
    }

    @Test
    fun goalsSizeTheirMonthlyLine() {
        assertEquals(2_950, Planning.perMonth(50_000, 15_000, "2027-11", "2026-12")) // 35,000 over 12 months, up to KES 50
        assertEquals(0, Planning.perMonth(50_000, 15_000, null, "2026-12"))
        assertEquals(0, Planning.perMonth(10_000, 10_000, "2027-06", "2026-12"))
        assertEquals(1_200, Planning.lineAmount(2_950, 1_234)) // never more than the plan has free
        assertEquals(2_950, Planning.lineAmount(2_950, 10_000))

        val s = store()
        s.put(Col.MONTHS, "2026-12", mapOf("ym" to "2026-12", "income" to 30_000L))
        s.put(Col.GOALS, "g", mapOf("name" to "Emergency fund", "target" to 50_000L, "start" to 15_000L, "by_ym" to "2027-12"))
        s.put(Col.LINES, "save", mapOf("ym" to "2026-12", "type" to "save", "name" to "Emergency fund", "amount" to 3_000L, "goal_id" to "g"))
        s.put(Col.GOAL_MOVES, "m", mapOf("goal_id" to "g", "date" to "2026-12-16", "amount" to 2_000L))
        val c = core(s)
        val p = c.goalProgress(c.budget.goals.single())
        assertEquals(20_000, p.saved) // 15,000 start + 3,000 this month + 2,000 added
        assertEquals(3_000, p.monthly)
        assertEquals(GoalState.ON_TRACK, p.state)
    }
}
