package app.mysalio.android.data

import app.mysalio.core.Dates
import app.mysalio.core.MySalioCore
import app.mysalio.core.Tx
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.max

/*
 * The figures behind Insights: which purchases a period covers, the spending trend, the headline and the month
 * summary. The same rules as the web app's insights.ts (and the old one-file app), checked by the same test cases.
 */

enum class Period(val label: String, val full: String) {
    TODAY("Today", "Today"), YESTERDAY("Yesterday", "Yesterday"), WEEK("Week", "This week"),
    MONTH("Month", "This month"), CUSTOM("Custom", "Custom range"),
}

data class DateRange(val from: String, val to: String)

/** A purchase with what Insights shows about it. */
data class ITx(val id: String, val date: String, val amount: Long, val catId: String, val method: String?, val note: String?) {
    val core: Tx get() = Tx(id, date, amount, catId)
}

/** The spending a period covers. Unplanned is judged by each purchase's own month plan. */
class Scope(
    val monthly: Boolean,
    val range: DateRange?,
    val tx: List<ITx>,
    val spent: Long,
    val unplanned: Long,
    val byCat: Map<String, Long>,
    val isUnplanned: (ITx) -> Boolean,
    /** Days counted for per-day figures (only up to today). */
    val days: Int,
)

/** A month's spending day by day against its plan. Index 1 = the month's first day. */
class Trend(
    val ym: String,
    val days: Int,
    val dayN: Int,
    /** Money for day-to-day spending: income − bills − savings. */
    val pot: Long,
    val hasPlan: Boolean,
    val dates: List<String>,
    val byDay: LongArray,
    val cum: LongArray,
    val guide: DoubleArray,
) {
    /** Where the plan says spending should be by day d. */
    fun paceBy(d: Int): Double = pot.toDouble() * d / days
}

data class GuideDays(val within: Int, val over: Int, val spentDays: Int)

enum class Tone { RED, AMBER, GREEN, INFO }

sealed class Go {
    data class Cat(val catId: String) : Go()
    data object Unplanned : Go()
    data object Trend : Go()
    data object Budget : Go()
    data class Day(val date: String) : Go()
}

data class Finding(val tone: Tone, val title: String, val detail: String, val go: Go? = null)

object Insights {
    /** Rounds half up, like the web app's Math.round. */
    fun round(v: Double): Long = floor(v + 0.5).toLong()

    fun txOf(s: Snapshot): List<ITx> = s.live(Col.TX).mapNotNull { r ->
        val date = r.str("date") ?: return@mapNotNull null
        ITx(r.id, date, r.long("amount") ?: 0, r.str("cat_id") ?: "other", r.str("method"), r.str("note"))
    }.sortedWith(compareBy({ it.date }, { it.id }))

    /** Days from a to b, both included ("2026-12-01".."2026-12-03" = 3). */
    fun daysBetween(a: String, b: String): Int = Dates.between(a, b).toInt() + 1

    /** Weeks run Monday to Sunday. Epoch day 0 (1 Jan 1970) was a Thursday. */
    fun weekStart(d: String): String = Dates.addDays(d, -Math.floorMod(Dates.parse(d) + 3, 7L).toInt())

    /**
     * The dates a period covers, or null when it's the whole viewed month. Today, Yesterday and This week only apply
     * to the current month; a custom range applies from any month.
     */
    fun periodRange(period: Period, custom: DateRange?, ym: String, cur: String, today: String): DateRange? {
        if (period == Period.CUSTOM && custom != null) return custom
        if (period == Period.MONTH || period == Period.CUSTOM || ym != cur) return null
        return when (period) {
            Period.TODAY -> DateRange(today, today)
            Period.YESTERDAY -> Dates.addDays(today, -1).let { DateRange(it, it) }
            else -> DateRange(weekStart(today), today)
        }
    }

    /** How far into a month we are: today's day number in the current month, all of a past month, none of a future one. */
    fun daysGone(core: MySalioCore, ym: String): Int = when {
        ym == core.currentMonth -> core.calendar.dayNo(ym, core.today)
        ym < core.currentMonth -> core.calendar.daysIn(ym)
        else -> 0
    }

    fun scopeOf(core: MySalioCore, all: List<ITx>, ym: String, range: DateRange?): Scope {
        val isUnplanned = { t: ITx -> core.month(core.calendar.ymOf(t.date)).isUnplanned(t.core) }
        val tx = if (range != null) all.filter { it.date >= range.from && it.date <= range.to }
        else all.filter { core.calendar.ymOf(it.date) == ym }
        val byCat = LinkedHashMap<String, Long>()
        tx.forEach { byCat[it.catId] = (byCat[it.catId] ?: 0L) + it.amount }
        val days = if (range != null) max(1, daysBetween(range.from, minOf(range.to, core.today))) else daysGone(core, ym)
        return Scope(range == null, range, tx, tx.sumOf { it.amount }, tx.filter(isUnplanned).sumOf { it.amount }, byCat, isUnplanned, days)
    }

    fun trendOf(core: MySalioCore, ym: String, all: List<ITx>): Trend {
        val cal = core.calendar
        val c = core.month(ym)
        val n = cal.daysIn(ym)
        val start = cal.ymStart(ym)
        val end = cal.ymEnd(ym)
        val guides = core.dailyGuides(ym)
        val dates = listOf("") + (1..n).map { cal.cycleDate(ym, it) }
        val byDay = LongArray(n + 1)
        val cum = LongArray(n + 1)
        val guide = DoubleArray(n + 1) { if (it == 0) 0.0 else guides[dates[it]] ?: 0.0 }
        for (t in all) if (t.date in start..end) byDay[daysBetween(start, t.date)] += t.amount
        for (d in 1..n) cum[d] = cum[d - 1] + byDay[d]
        val pot = max(0L, c.income - c.fixedTotal - c.saveTotal)
        return Trend(ym, n, daysGone(core, ym), pot, c.hasPlan && pot > 0, dates, byDay, cum, guide)
    }

    /** Days within that day's guide, and days over it, up to today. */
    fun guideDays(t: Trend): GuideDays {
        var over = 0
        var spentDays = 0
        for (d in 1..t.dayN) {
            if (t.byDay[d] > 0) spentDays++
            if (t.byDay[d] > t.guide[d]) over++
        }
        return GuideDays(t.dayN - over, over, spentDays)
    }

    /** The average daily guide over a period's days up to today (what Home showed each of those days). */
    fun averageGuide(core: MySalioCore, range: DateRange): Double {
        val byMonth = HashMap<String, Map<String, Double>>()
        var total = 0.0
        var n = 0
        var d = range.from
        while (d <= range.to && d <= core.today) {
            val ym = core.calendar.ymOf(d)
            total += byMonth.getOrPut(ym) { core.dailyGuides(ym) }[d] ?: 0.0
            n++
            d = Dates.addDays(d, 1)
        }
        return if (n > 0) total / n else 0.0
    }

    /** Everything that stands out in a month, worst first: limits gone over, unplanned spending, pace, bills, highlights. */
    fun monthFindings(
        core: MySalioCore,
        ym: String,
        snap: Snapshot,
        all: List<ITx>,
        catName: (String) -> String,
        monthName: (String) -> String,
        dayName: (String) -> String,
        kes: (Double) -> String,
    ): List<Finding> {
        val k = { v: Long -> kes(v.toDouble()) }
        val c = core.month(ym)
        val isCur = ym == core.currentMonth
        val t = trendOf(core, ym, all)
        val dayN = t.dayN
        val f = ArrayList<Finding>()

        for (x in c.cats.filter { it.pct > 100 }) {
            f += Finding(
                Tone.RED, "${catName(x.catId)} is ${k(x.spent - x.limit)} over its limit",
                "${k(x.spent)} spent against ${k(x.limit)}. Two ways forward: raise the limit, or hold off " +
                    (if (isCur) "until ${monthName(Dates.ymAdd(ym, 1))}" else "next month") + ".",
                Go.Cat(x.catId),
            )
        }
        val share = if (c.spent > 0) round(c.unplanned.toDouble() / c.spent * 100) else 0L
        if (c.unplanned > 0) {
            f += Finding(
                if (share >= 25) Tone.AMBER else Tone.GREEN, "$share% of spending was unplanned",
                "${k(c.unplanned)} went to categories with no limit. Setting a limit for the regular ones makes your plan more accurate.",
                Go.Unplanned,
            )
        }
        if (c.hasPlan && t.pot > 0 && isCur && dayN > 0) {
            val pace = t.paceBy(dayN)
            val gap = c.spent - pace
            f += Finding(
                if (gap > 0) Tone.AMBER else Tone.GREEN,
                if (gap > 0) "${kes(gap)} over plan pace" else "${kes(-gap)} under plan pace",
                "${k(c.spent)} spent by ${dayName(t.dates[dayN])}; plan pace by now is ${kes(pace)}. " +
                    if (gap > 0) "Ease off a little and you’re back on pace." else "Nicely paced so far.",
                Go.Trend,
            )
        }
        val bills = snap.live(Col.LINES).filter { it.str("ym") == ym && it.str("type") == "fixed" }
        for (b in bills) {
            val amount = b.long("amount") ?: 0
            val paidAmt = b.long("paid_amt")
            val name = b.str("name") ?: "A bill"
            // This month's unpaid bills are already reserved and shown on Budget, so only past months list them
            if (!isCur && !b.bool("paid")) {
                f += Finding(
                    Tone.AMBER,
                    if (paidAmt != null && paidAmt > 0) "$name has ${k(amount - paidAmt)} left to pay" else "$name (${k(amount)}) isn’t marked paid",
                    "It was reserved, so your spendable figure already accounted for it.",
                    Go.Budget,
                )
            }
            if (b.bool("paid") && paidAmt != null && paidAmt > amount) {
                f += Finding(
                    Tone.AMBER, "$name came in ${k(paidAmt - amount)} over plan",
                    "Paid ${k(paidAmt)} against ${k(amount)} planned. If it’ll stay at this level, raise it in next month’s plan.",
                    Go.Budget,
                )
            }
        }
        val top = c.byCat.entries.maxByOrNull { it.value }
        if (top != null && c.spent > 0) {
            f += Finding(
                Tone.INFO, "${catName(top.key)} is your biggest category",
                "${k(top.value)}, ${round(top.value.toDouble() / c.spent * 100)}% of everything you spent.",
                Go.Cat(top.key),
            )
        }
        var bigDay = 0
        for (d in 1..t.days) if (t.byDay[d] > (if (bigDay > 0) t.byDay[bigDay] else 0L)) bigDay = d
        if (bigDay > 0) f += Finding(Tone.INFO, "Biggest day: ${dayName(t.dates[bigDay])}", "${k(t.byDay[bigDay])} spent that day.", Go.Day(t.dates[bigDay]))

        // Compared with last month at the same point
        val prevYm = Dates.ymAdd(ym, -1)
        if (dayN > 0) {
            val ps = core.calendar.ymStart(prevYm)
            val pe = core.calendar.ymEnd(prevYm)
            val pTx = all.filter { it.date in ps..pe && daysBetween(ps, it.date) <= dayN }
            if (pTx.isNotEmpty()) {
                val p = pTx.sumOf { it.amount }
                val diff = c.spent - p
                f += Finding(
                    if (diff > 0) Tone.AMBER else Tone.GREEN,
                    "${k(abs(diff))} ${if (diff > 0) "more" else "less"} than ${monthName(prevYm)} by day $dayN",
                    "${monthName(prevYm)} had ${k(p)} spent by the same point.",
                )
            }
        }
        if (c.saveTotal > 0) f += Finding(Tone.GREEN, "${k(c.saveTotal)} set aside for savings", "Reserved first, before any spending.", Go.Budget)
        if (c.unallocated < 0) {
            f += Finding(Tone.RED, "Your plan is ${k(-c.unallocated)} more than your income", "Lower a limit or add income on the Budget screen.", Go.Budget)
        }
        return f.sortedBy { it.tone.ordinal }
    }
}
