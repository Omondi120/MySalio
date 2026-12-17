package app.mysalio.android.data

import app.mysalio.core.Dates
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min

/** Planning helpers from the one-file app: the starter template, copying a month, and sizing a goal. Pure, so tested. */
object Planning {
    /** The most recent planned month before [ym], if any. */
    fun prevPlan(s: Snapshot, ym: String): String? =
        (s.live(Col.MONTHS).map { it.id } + s.live(Col.LINES).mapNotNull { it.str("ym") }).filter { it < ym }.maxOrNull()

    /** Rent, utilities, four spending limits and savings, sized to [income] and rounded to KES 100. */
    fun template(income: Long, cats: Set<String>): List<Map<String, Any?>> {
        fun r(pct: Int) = Math.round(income * pct / 100.0 / 100.0) * 100
        fun line(type: String, name: String, amount: Long) = mapOf("type" to type, "name" to name, "amount" to amount, "paid" to false)
        fun limit(cat: String, amount: Long) = mapOf("type" to "spend", "cat_id" to cat, "amount" to amount)
        return listOf(
            line("fixed", L("Rent", "Kodi"), r(30)),
            line("fixed", L("Electricity & water", "Stima na maji"), r(5)),
            limit("food", r(15)), limit("transport", r(10)), limit("airtime", r(3)), limit("household", r(7)),
            line("save", L("Savings", "Akiba"), r(10)),
        ).filter { it["type"] != "spend" || it["cat_id"] in cats }
    }

    /* Quick setup: from payday, income and the big bills, a suggested plan (the web app's data/setup.ts, same rules
       and the same test numbers). Savings are a tenth of what's left after bills; four everyday limits share most of
       the rest, and the remainder stays free (it still counts towards Safe to spend). */
    data class SetupBill(val name: String, val amount: Long, val loan: Boolean)
    data class Suggested(val left: Long, val save: Long, val limits: List<Pair<String, Long>>, val free: Long)

    val LIMIT_SHARES = listOf("food" to 0.4, "transport" to 0.2, "household" to 0.12, "airtime" to 0.08)
    const val SAVE_SHARE = 0.1

    /** The bills offered with a box each: English, Kiswahili, and whether it's a loan or contribution. */
    val COMMON_BILLS = listOf(
        Triple("Rent", "Kodi", false), Triple("Electricity & water", "Stima na maji", false), Triple("School fees", "Karo", false),
        Triple("Fuliza / loan repayment", "Fuliza / kulipa mkopo", true), Triple("Chama / SACCO", "Chama / SACCO", true),
    )

    fun suggest(income: Long, bills: List<SetupBill>, cats: Set<String>): Suggested {
        val left = income - bills.sumOf { it.amount }
        if (left <= 0) return Suggested(left, 0, emptyList(), 0)
        val save = Math.round(left * SAVE_SHARE / 100.0) * 100
        val pool = left - save
        val limits = LIMIT_SHARES.filter { it.first in cats }
            .map { (id, share) -> id to (floor(pool * share / 100.0) * 100).toLong() }
            .filter { it.second > 0 }
        return Suggested(left, save, limits, pool - limits.sumOf { it.second })
    }

    /** A month's lines copied for a new month: bills start unpaid. */
    fun copyLines(lines: List<Rec>): List<Map<String, Any?>> =
        lines.map { it.fields - "ym" - "position" + mapOf("paid" to false, "paid_amt" to null) }

    /** About how much a month reaches [target] from [start] by [by] (this month included), rounded up to KES 50. */
    fun perMonth(target: Long, start: Long, by: String?, cur: String): Long {
        val left = max(0L, target - start)
        val n = if (by != null && by > cur) Dates.ymDiff(cur, by) + 1 else 0
        return if (left > 0 && n > 0) (ceil(left.toDouble() / n / 50) * 50).toLong() else 0
    }

    /** A new goal's savings line never pushes the plan over income: at most what's still free, in KES 50 steps. */
    fun lineAmount(per: Long, free: Long): Long = min(per, (floor(max(0L, free) / 50.0) * 50).toLong())
}
