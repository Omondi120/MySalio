package app.mysalio.android.data

import app.mysalio.core.Dates
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min

/** Planning helpers: the quick setup's suggested plan, copying a month, and sizing a goal. Pure, so tested. */
object Planning {
    /** The most recent planned month before [ym], if any. */
    fun prevPlan(s: Snapshot, ym: String): String? =
        (s.live(Col.MONTHS).map { it.id } + s.live(Col.LINES).mapNotNull { it.str("ym") }).filter { it < ym }.maxOrNull()

    /* Quick setup: from payday, income and the big bills, a suggested plan (the web app's data/setup.ts, same rules
       and the same test numbers). Savings are a tenth of what's left after bills; four everyday limits share most of
       the rest, and the remainder stays free (it still counts towards Safe to spend). */
    /** [key] names the line's id: the common bill's place ("c0") or, when null, the typed name. */
    data class SetupBill(val name: String, val amount: Long, val loan: Boolean, val key: String? = null)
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

    /** A month's lines copied for a new month: bills start unpaid. Each is keyed by the line it came from ([copyKey]). */
    fun copyLines(lines: List<Rec>): List<Pair<String, Map<String, Any?>>> =
        lines.map { copyKey(it.id) to (it.fields - "ym" - "position" + mapOf("paid" to false, "paid_amt" to null)) }

    /**
     * The id of a plan line made by copying a month or by the quick setup: one per month and purpose. Doing it twice
     * (a double tap, or two devices planning the same month before they sync) updates the same lines instead of
     * adding copies. The web app's lineId (data/setup.ts) is the same rule, so the two apps agree.
     */
    fun lineId(ym: String, key: String): String {
        val slug = key.lowercase().replace(Regex("[^a-z0-9_.-]+"), "-").trim('-').ifEmpty { "x" }
        return "$ym:$slug".take(64)
    }

    /** A copied line keeps the key of the line it came from, without that month. */
    fun copyKey(id: String): String = id.replace(Regex("^\\d{4}-\\d{2}:"), "")

    /** Quick setup keys for [bills] named by [keys] ("c0" for a common bill, else its name); repeats get -2, -3. */
    fun setupKeys(keys: List<String>): List<String> {
        val used = mutableSetOf<String>()
        return keys.map { k ->
            val base = "bill-$k"
            var key = base
            var n = 2
            while (lineId("", key) in used) key = "$base-${n++}"
            used += lineId("", key)
            key
        }
    }

    /** About how much a month reaches [target] from [start] by [by] (this month included), rounded up to KES 50. */
    fun perMonth(target: Long, start: Long, by: String?, cur: String): Long {
        val left = max(0L, target - start)
        val n = if (by != null && by > cur) Dates.ymDiff(cur, by) + 1 else 0
        return if (left > 0 && n > 0) (ceil(left.toDouble() / n / 50) * 50).toLong() else 0
    }

    /** A new goal's savings line never pushes the plan over income: at most what's still free, in KES 50 steps. */
    fun lineAmount(per: Long, free: Long): Long = min(per, (floor(max(0L, free) / 50.0) * 50).toLong())
}
