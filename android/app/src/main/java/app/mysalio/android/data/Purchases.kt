package app.mysalio.android.data

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/** Purchase helpers shared by Add spending and Records. Pure, so they're unit-tested. */
object Purchases {
    /** Up to [max] recent purchases worth repeating: newest first, one per category + amount + note, visible categories only. */
    fun recents(snap: Snapshot, max: Int = 6): List<Rec> {
        val visible = snap.live(Col.CATEGORIES).filter { !it.bool("hidden") }.map { it.id }.toSet()
        val seen = HashSet<String>()
        return snap.live(Col.TX)
            .sortedWith(compareByDescending<Rec> { it.updatedAt }.thenByDescending { it.str("date") })
            .filter { t ->
                val cat = t.str("cat_id")
                cat != null && cat in visible && seen.add("$cat|${t.long("amount")}|${t.str("note") ?: ""}")
            }
            .take(max)
    }

    /** Categories ordered by how often they were used in the last 60 days; ties keep their usual order. */
    fun byUse(cats: List<Rec>, snap: Snapshot, today: String): List<Rec> {
        val since = LocalDate.parse(today).minusDays(60).toString()
        val uses = snap.live(Col.TX).filter { (it.str("date") ?: "") >= since }.groupingBy { it.str("cat_id") }.eachCount()
        return cats.sortedByDescending { uses[it.id] ?: 0 } // a stable sort, so ties keep their order
    }

    /** Weeks run Monday to Sunday. */
    fun weekStart(ds: String): String = LocalDate.parse(ds).with(DayOfWeek.MONDAY).toString()

    fun daysBetween(a: String, b: String): Int = ChronoUnit.DAYS.between(LocalDate.parse(a), LocalDate.parse(b)).toInt() + 1

    /** The dates a period covers, or null when it's the whole viewed month. */
    fun range(period: Period, today: String, custom: Pair<String, String>?, viewingCurrentMonth: Boolean): Pair<String, String>? {
        if (period == Period.CUSTOM) return custom
        if (period == Period.MONTH || !viewingCurrentMonth) return null
        val y = LocalDate.parse(today).minusDays(1).toString()
        return when (period) {
            Period.TODAY -> today to today
            Period.YESTERDAY -> y to y
            else -> weekStart(today) to today
        }
    }

    /** Search: every word appears in [haystack] (note, category, method, date), or the digits typed are part of the amount. */
    fun matches(haystack: String, amount: Long, query: String): Boolean {
        val q = query.trim().lowercase()
        if (q.isEmpty()) return true
        val hay = haystack.lowercase()
        if (q.split(Regex("\\s+")).all { hay.contains(it) }) return true
        val digits = q.filter(Char::isDigit)
        return digits.isNotEmpty() && digits == q.filter { !it.isWhitespace() && it != ',' } && amount.toString().contains(digits)
    }
}

/**
 * "Paid a different amount" for a bill planned at [planned], with [total] paid so far.
 * paid_amt is only kept when it differs from the plan: paid → settled at that figure; not paid → a part payment,
 * with the full planned amount still set aside. [settled] is "That settles it" for a total below the plan.
 */
object BillPay {
    fun fields(planned: Long, total: Long, settled: Boolean): Map<String, Any?> = when {
        total <= 0 -> mapOf("paid" to false, "paid_amt" to null)
        total == planned -> mapOf("paid" to true, "paid_amt" to null)
        else -> mapOf("paid" to (total > planned || settled), "paid_amt" to total)
    }

    fun paidSoFar(rec: Rec): Long {
        val amt = rec.long("amount") ?: 0
        val p = rec.long("paid_amt")
        return if (rec.bool("paid")) p ?: amt else p ?: 0
    }

    fun isPart(rec: Rec): Boolean = !rec.bool("paid") && (rec.long("paid_amt") ?: 0) > 0

    /** + paid over the plan, − under it (settled for less); 0 otherwise. */
    fun diff(rec: Rec): Long = if (rec.bool("paid") && rec.long("paid_amt") != null) rec.long("paid_amt")!! - (rec.long("amount") ?: 0) else 0
}
