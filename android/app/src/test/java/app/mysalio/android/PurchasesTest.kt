package app.mysalio.android

import app.mysalio.android.data.BillPay
import app.mysalio.android.data.BudgetMapper
import app.mysalio.android.data.Col
import app.mysalio.android.data.Defaults
import app.mysalio.android.data.Period
import app.mysalio.android.data.Purchases
import app.mysalio.android.data.Store
import app.mysalio.core.MySalioCore
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Batch 1: repeat recent, Records periods and search, and bills paid at a different amount. Made-up data only. */
class PurchasesTest {
    private var now = 1_800_000_000_000
    private fun store() = Store(Defaults.seed(), persist = {}, clock = { now++ })

    private fun Store.buy(id: String, date: String, amount: Long, cat: String, note: String? = null) =
        put(Col.TX, id, mapOf("date" to date, "amount" to amount, "cat_id" to cat, "method" to "M-Pesa", "note" to note))

    @Test
    fun recentsAreNewestFirstWithoutRepeats() {
        val s = store()
        s.buy("a", "2026-12-10", 100, "transport", "Matatu")
        s.buy("b", "2026-12-11", 450, "food")
        s.buy("c", "2026-12-12", 100, "transport", "Matatu") // the same purchase again: shown once
        s.buy("d", "2026-12-13", 100, "transport", "Boda")
        assertEquals(listOf("d", "c", "b"), Purchases.recents(s.snap).map { it.id })
        assertEquals(2, Purchases.recents(s.snap, max = 2).size)
    }

    @Test
    fun mostUsedCategoriesComeFirst() {
        val s = store()
        s.buy("a", "2026-12-10", 100, "transport")
        s.buy("b", "2026-12-11", 100, "transport")
        s.buy("c", "2026-12-12", 100, "airtime")
        s.buy("old", "2026-09-01", 100, "health") // over 60 days ago: doesn't count
        val cats = s.snap.live(Col.CATEGORIES).sortedBy { it.long("position") }
        val ordered = Purchases.byUse(cats, s.snap, "2026-12-16").map { it.id }
        assertEquals(listOf("transport", "airtime"), ordered.take(2))
        assertEquals(cats.map { it.id }.filter { it != "transport" && it != "airtime" }, ordered.drop(2)) // the rest keep their order
    }

    @Test
    fun periodsCoverTheRightDays() {
        val t = "2026-12-16" // a Wednesday
        assertEquals(t to t, Purchases.range(Period.TODAY, t, null, true))
        assertEquals("2026-12-15" to "2026-12-15", Purchases.range(Period.YESTERDAY, t, null, true))
        assertEquals("2026-12-14" to t, Purchases.range(Period.WEEK, t, null, true)) // weeks start on Monday
        assertNull(Purchases.range(Period.MONTH, t, null, true))
        assertNull(Purchases.range(Period.TODAY, t, null, false)) // another month: the whole month
        assertEquals("2026-11-01" to "2026-11-30", Purchases.range(Period.CUSTOM, t, "2026-11-01" to "2026-11-30", false))
        assertEquals("2026-12-14", Purchases.weekStart("2026-12-20")) // Sunday belongs to the week before
        assertEquals(16, Purchases.daysBetween("2026-12-01", t))
    }

    @Test
    fun searchMatchesWordsOrAmount() {
        val hay = "Mama mboga Food M-Pesa Tue 15 Dec"
        assertTrue(Purchases.matches(hay, 450, "mboga food"))
        assertFalse(Purchases.matches(hay, 450, "mboga transport"))
        assertTrue(Purchases.matches(hay, 450, "45"))
        assertTrue(Purchases.matches(hay, 1450, "1,450"))
        assertFalse(Purchases.matches(hay, 450, "99"))
    }

    @Test
    fun billsPaidAtADifferentAmount() {
        assertEquals(mapOf("paid" to false, "paid_amt" to null), BillPay.fields(1500, 0, settled = false))
        assertEquals(mapOf("paid" to true, "paid_amt" to null), BillPay.fields(1500, 1500, settled = false))
        assertEquals(mapOf("paid" to true, "paid_amt" to 1800L), BillPay.fields(1500, 1800, settled = false)) // over plan
        assertEquals(mapOf("paid" to false, "paid_amt" to 500L), BillPay.fields(1500, 500, settled = false)) // part payment
        assertEquals(mapOf("paid" to true, "paid_amt" to 1200L), BillPay.fields(1500, 1200, settled = true)) // settled for less
    }

    @Test
    fun partPaymentsMoveSafeToSpendLikeTheWebApp() {
        val s = store()
        s.put(Col.MONTHS, "2026-12", mapOf("ym" to "2026-12", "income" to 30000L))
        s.put(Col.LINES, "power", mapOf("ym" to "2026-12", "type" to "fixed", "name" to "Electricity", "amount" to 1500L, "paid" to false))
        fun spendable() = MySalioCore(BudgetMapper.toBudget(s.snap), "2026-12-16").month("2026-12").spendable
        val bill = { s.snap.get(Col.LINES, "power")!! }
        assertEquals(28500, spendable())

        s.patch(Col.LINES, "power", BillPay.fields(1500, 500, settled = false)) // part paid: the full 1,500 stays set aside
        assertTrue(BillPay.isPart(bill()))
        assertEquals(500, BillPay.paidSoFar(bill()))
        assertEquals(28500, spendable())

        s.patch(Col.LINES, "power", BillPay.fields(1500, 1800, settled = false)) // 300 over: Safe to spend goes down
        assertEquals(300, BillPay.diff(bill()))
        assertEquals(28200, spendable())

        s.patch(Col.LINES, "power", BillPay.fields(1500, 1200, settled = true)) // settled for less: 300 back
        assertEquals(-300, BillPay.diff(bill()))
        assertEquals(28800, spendable())
        assertTrue(bill().dirty) // and it's waiting to sync like any change
    }
}
