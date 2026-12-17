package app.mysalio.android

import app.mysalio.android.data.BudgetMapper
import app.mysalio.android.data.Col
import app.mysalio.android.data.Defaults
import app.mysalio.android.data.ReminderRules
import app.mysalio.android.data.Store
import app.mysalio.core.MySalioCore
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** The morning reminders' wording and rules, with made-up numbers (sample month, payday on the 1st). */
class RemindersTest {
    private var now = 1_800_000_000_000
    private fun store() = Store(Defaults.seed(), persist = {}, clock = { now++ })
    private fun core(s: Store, today: String) = MySalioCore(BudgetMapper.toBudget(s.snap), today)

    private fun planned(): Store = store().apply {
        put(Col.MONTHS, "2026-12", mapOf("ym" to "2026-12", "income" to 30_000L))
        put(Col.LINES, "rent", mapOf("ym" to "2026-12", "type" to "fixed", "name" to "Rent", "amount" to 9_000L, "due" to 5L, "paid" to false, "position" to 0L))
        put(Col.LINES, "water", mapOf("ym" to "2026-12", "type" to "fixed", "name" to "Water", "amount" to 1_500L, "due" to 6L, "paid" to false, "position" to 1L))
        put(Col.LINES, "save", mapOf("ym" to "2026-12", "type" to "save", "name" to "Savings", "amount" to 2_000L, "position" to 2L))
    }

    @Test
    fun dailyGivesTodaysSafeToSpend() {
        val s = planned()
        // 30,000 − 10,500 bills − 2,000 savings = 17,500 over 15 days (17–31 Dec)
        val n = ReminderRules.daily(s.snap, core(s, "2026-12-17"), "2026-12-17")!!
        assertEquals("Safe to spend today: KES 1,167", n.title)
        assertEquals("Left for 15 days: KES 17,500.", n.body)
        // Over the month: says by how much, not a daily number
        s.put(Col.LINES, "rent", mapOf("ym" to "2026-12", "type" to "fixed", "name" to "Rent", "amount" to 30_000L, "due" to 5L, "paid" to false, "position" to 0L))
        assertEquals("Over this month by KES 3,500", ReminderRules.daily(s.snap, core(s, "2026-12-17"), "2026-12-17")!!.title)
    }

    @Test
    fun unplannedMonthIsNudgedOnPaydayOnly() {
        val s = store()
        assertEquals("Payday: plan January", ReminderRules.daily(s.snap, core(s, "2027-01-01"), "2027-01-01")!!.title)
        assertNull(ReminderRules.daily(s.snap, core(s, "2027-01-02"), "2027-01-02"))
    }

    @Test
    fun billsDueTodayOrTomorrowOnly() {
        val s = planned()
        assertNull(ReminderRules.bills(s.snap, core(s, "2026-12-03"), "2026-12-03"))
        val one = ReminderRules.bills(s.snap, core(s, "2026-12-04"), "2026-12-04")!!
        assertEquals("Rent is due tomorrow", one.title)
        assertEquals("KES 9,000. Open MySalio to mark it paid.", one.body)
        val two = ReminderRules.bills(s.snap, core(s, "2026-12-05"), "2026-12-05")!!
        assertEquals("2 bills due soon: KES 10,500", two.title)
        assertEquals("Rent · KES 9,000 · today\nWater · KES 1,500 · tomorrow", two.body)
        // Paid bills stay quiet
        s.patch(Col.LINES, "rent", mapOf("paid" to true))
        assertEquals("Water is due tomorrow", ReminderRules.bills(s.snap, core(s, "2026-12-05"), "2026-12-05")!!.title)
    }
}