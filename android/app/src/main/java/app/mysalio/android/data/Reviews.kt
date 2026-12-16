package app.mysalio.android.data

import app.mysalio.core.Dates
import app.mysalio.core.MonthSummary
import app.mysalio.core.MySalioCore
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/** The week in review and the year in review, worked out as in the one-file app (weekData / yearData). */
object Reviews {
    class Day(val date: String, val spent: Long, val plan: Double, val guide: Double) {
        val over: Boolean get() = plan > 0 && spent > guide
    }

    class Week(
        val mon: String, val end: String, val days: List<Day>, val plan: Double, val spent: Long, val byCat: Map<String, Long>,
        val unplanned: Long, val within: Int, val planned: Int, val prev: Long, val hasPrev: Boolean,
    ) {
        val over: Boolean get() = plan > 0 && spent > plan
    }

    class MonthRow(val ym: String, val c: MonthSummary, val spent: Long, val plan: Long)

    class Year(
        val y: String, val rows: List<MonthRow>, val spent: Long, val income: Long, val saved: Long, val bills: Long, val unplanned: Long,
        val leftOver: Long, val byCat: Map<String, Long>, val planned: List<MonthRow>, val running: Boolean, val within: Int, val txCount: Int, val partial: Boolean,
    )

    private fun days(core: MySalioCore, ym: String): List<String> {
        val start = LocalDate.parse(core.calendar.ymStart(ym))
        val n = ChronoUnit.DAYS.between(start, LocalDate.parse(core.calendar.ymEnd(ym))).toInt() + 1
        return (0 until n).map { start.plusDays(it.toLong()).toString() }
    }

    private fun pool(c: MonthSummary) = maxOf(0L, c.income - c.fixedTotal - c.saveTotal)

    /** That month's money for spending shared evenly over its days (0 without a budget). */
    fun planOn(core: MySalioCore, date: String): Double {
        val ym = core.calendar.ymOf(date)
        val c = core.month(ym)
        return if (c.hasPlan) pool(c).toDouble() / days(core, ym).size else 0.0
    }

    /**
     * Each day's guide, the same number Home shows as "a day": what was left for spending that morning, shared over
     * the days remaining including that one. Day 1's guide is the even split.
     */
    fun guides(core: MySalioCore, ym: String): Map<String, Double> {
        val c = core.month(ym)
        if (!c.hasPlan) return emptyMap()
        val ds = days(core, ym)
        val byDay = c.tx.groupBy { it.date }.mapValues { (_, v) -> v.sumOf { it.amount } }
        var before = 0L
        return ds.mapIndexed { i, d ->
            val g = maxOf(0L, pool(c) - before).toDouble() / (ds.size - i)
            before += byDay[d] ?: 0
            d to g
        }.toMap()
    }

    fun weekStart(date: String): String = Purchases.weekStart(date)

    fun week(core: MySalioCore, mon: String): Week {
        val dates = (0..6).map { Dates.addDays(mon, it) }
        val end = dates.last()
        val tx = core.budget.tx.filter { it.date in mon..end }
        val guideCache = HashMap<String, Map<String, Double>>()
        val rows = dates.map { d ->
            val g = guideCache.getOrPut(core.calendar.ymOf(d)) { guides(core, core.calendar.ymOf(d)) }
            Day(d, tx.filter { it.date == d }.sumOf { it.amount }, planOn(core, d), g[d] ?: 0.0)
        }
        val unplanned = tx.filter { core.month(core.calendar.ymOf(it.date)).isUnplanned(it) }.sumOf { it.amount }
        val prevTx = core.budget.tx.filter { it.date >= Dates.addDays(mon, -7) && it.date < mon }
        return Week(
            mon, end, rows, rows.sumOf { it.plan }, tx.sumOf { it.amount },
            tx.groupBy { it.catId }.mapValues { (_, v) -> v.sumOf { it.amount } }, unplanned,
            within = rows.count { it.plan > 0 && it.spent <= it.guide }, planned = rows.count { it.plan > 0 },
            prev = prevTx.sumOf { it.amount }, hasPrev = prevTx.isNotEmpty(),
        )
    }

    /** Monday to Wednesday, last week's review (Mon–Sun) if it had spending and hasn't been seen on this phone. */
    fun weekToShow(core: MySalioCore, today: String, seen: String?): String? {
        val mon = weekStart(today)
        if (ChronoUnit.DAYS.between(LocalDate.parse(mon), LocalDate.parse(today)) > 2) return null
        val last = Dates.addDays(mon, -7)
        if (seen == last) return null
        return last.takeIf { core.budget.tx.any { t -> t.date >= last && t.date < mon } }
    }

    fun year(core: MySalioCore, y: String): Year {
        val cur = core.currentMonth
        val rows = (1..12).map { "$y-${it.toString().padStart(2, '0')}" }.filter { it <= cur }.mapNotNull { ym ->
            val c = core.month(ym)
            if (!c.hasPlan && c.tx.isEmpty()) null else MonthRow(ym, c, c.spent, if (c.hasPlan) pool(c) else 0)
        }
        // Only finished months get a verdict: the running month's unspent money isn't "left over" yet
        val planned = rows.filter { it.c.hasPlan && it.ym < cur }
        val byCat = HashMap<String, Long>()
        rows.forEach { r -> r.c.byCat.forEach { (k, v) -> byCat[k] = (byCat[k] ?: 0) + v } }
        return Year(
            y, rows, rows.sumOf { it.spent }, rows.sumOf { if (it.c.hasPlan) it.c.income else 0 }, rows.sumOf { if (it.c.hasPlan) it.c.saveTotal else 0 },
            rows.sumOf { if (it.c.hasPlan) it.c.fixedTotal else 0 }, rows.sumOf { it.c.unplanned }, planned.sumOf { it.c.spendable },
            byCat, planned, rows.any { it.ym == cur && it.c.hasPlan }, planned.count { it.c.spendable >= 0 },
            rows.sumOf { it.c.tx.size }, partial = y == cur.take(4),
        )
    }

    /** Through January, last year's review if there's anything in it and it hasn't been seen on this phone. */
    fun yearToShow(core: MySalioCore, today: String, seen: String?): String? {
        if (today.substring(5, 7) != "01") return null
        val y = (today.take(4).toInt() - 1).toString()
        if (seen == y) return null
        val has = core.budget.months.keys.any { it.startsWith("$y-") } || core.budget.tx.any { it.date.startsWith("$y-") }
        return y.takeIf { has }
    }
}
