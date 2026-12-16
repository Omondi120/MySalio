package app.mysalio.core

import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min

/** One spending limit for a month, with its carry-over and how much is used. */
data class CategoryLimit(
    val lineId: String,
    val catId: String,
    val spent: Long,
    /** This month's limit including anything carried in. */
    val limit: Long,
    val planned: Long,
    val carried: Long,
    val left: Long,
    /** Share of the limit used, in percent. A category with no limit but some spending reads 101. */
    val pct: Double,
) {
    val tone: CategoryTone get() = CategoryTone.of(pct)
}

enum class CategoryTone {
    OK, AMBER, LIMIT_REACHED, OVER;

    companion object {
        fun of(pct: Double): CategoryTone = when {
            pct > 100 -> OVER
            pct >= 100 -> LIMIT_REACHED
            pct >= 80 -> AMBER
            else -> OK
        }
    }
}

/** Every number the app shows for one budget month. */
data class MonthSummary(
    val ym: String,
    val hasPlan: Boolean,
    val income: Long,
    val extra: Long,
    val fixedTotal: Long,
    val paidFixed: Long,
    val unpaidFixed: Long,
    val loanTotal: Long,
    val unpaidLoans: Long,
    val billsTotal: Long,
    val unpaidBills: Long,
    val unpaidCount: Int,
    val saveTotal: Long,
    val limitTotal: Long,
    val tx: List<Tx>,
    val spent: Long,
    val unplanned: Long,
    /** Income − bills (paid and unpaid) − savings − spending so far. */
    val spendable: Long,
    /** Income not yet given to a bill, a saving or a limit (negative when the plan is more than income). */
    val unallocated: Long,
    val daysLeft: Int,
    val spentToday: Long,
    /** Today's even share: max(0, spendable + spent today) ÷ days left including today. */
    val dailyGuide: Double,
    /** Safe to spend today: the daily guide minus what's already been spent today. */
    val safeToday: Double,
    val byCat: Map<String, Long>,
    val cats: List<CategoryLimit>,
    private val budgeted: Set<String>,
) {
    /** A month with no plan has nothing "unplanned". */
    fun isUnplanned(t: Tx): Boolean = hasPlan && t.catId !in budgeted
}

/** "Will I make it to payday?" */
sealed class Forecast {
    /** Fewer than 3 full days of the month so far: too early to say. [needDays] more days are needed. */
    data class TooEarly(val payday: String, val needDays: Int) : Forecast()

    data class Ready(
        /** Average spending a day on the days before today. */
        val pace: Double,
        val payday: String,
        /** The day before payday. */
        val lastDay: String,
        /** Spendable money expected to be left on [lastDay] at [pace] (negative = short). */
        val end: Double,
        /** The daily amount that does last until payday (the same as Safe to spend's daily guide). */
        val guide: Double,
        val ok: Boolean,
        /** Already over this month's money. */
        val over: Boolean,
        /** When the money runs out at this pace (only when not [ok]). */
        val runOut: String?,
        /** Days before payday that happens (only when not [ok]). */
        val daysShort: Int?,
    ) : Forecast()
}

enum class GoalState { REACHED, SHORT, ON_TRACK, BEHIND, ETA, NOTHING }

data class GoalProgress(
    val saved: Long,
    val left: Long,
    val pct: Double,
    /** Planned for the goal this month (from this month's linked savings lines). */
    val monthly: Long,
    /** Months after this one up to the goal's "by" month, if it has one. */
    val monthsLeft: Int?,
    /** A month needed to reach it by then, rounded up to the shilling. */
    val need: Long,
    /** Month it's reached at the current rate, when it has no deadline. */
    val eta: String?,
    val state: GoalState,
)

/**
 * The calculations every MySalio screen uses, for one budget as of [today] ("YYYY-MM-DD"). Pure: the same budget and
 * day always give the same answers, on every platform. Create a new instance after the budget changes.
 */
class MySalioCore(val budget: Budget, val today: String) {
    val calendar = BudgetCalendar(budget.startDay)
    val currentMonth: String = calendar.ymOf(today)

    private val monthCache = HashMap<String, MonthSummary>()
    private val carryMemo = HashMap<String, Long>()

    fun month(ym: String): MonthSummary = monthCache[ym] ?: compute(ym).also { monthCache[ym] = it }

    private fun compute(ym: String): MonthSummary {
        val m = budget.months[ym]
        val lines = m?.lines ?: emptyList()
        val fixed = lines.filter { it.type == LineType.FIXED }
        val saves = lines.filter { it.type == LineType.SAVE }
        val spends = lines.filter { it.type == LineType.SPEND }
        val extra = m?.extra?.sumOf { it.amount } ?: 0L
        val income = (m?.income ?: 0L) + extra
        // Bills count at what they actually cost: paid over plan takes the extra from spending money, settled for less gives it back
        val fixedTotal = fixed.sumOf { it.billCost() }
        val paidFixed = fixed.sumOf { it.billPaidSoFar() }
        val unpaidFixed = fixedTotal - paidFixed
        val loans = fixed.filter { it.isLoan }
        val loanTotal = loans.sumOf { it.billCost() }
        val unpaidLoans = loanTotal - loans.sumOf { it.billPaidSoFar() }
        val saveTotal = saves.sumOf { it.amount }
        val limitTotal = spends.sumOf { it.amount }
        val tx = budget.tx.filter { calendar.ymOf(it.date) == ym }
        val spent = tx.sumOf { it.amount }
        val budgeted = spends.mapNotNull { it.catId }.toSet()
        val unplanned = if (m == null) 0L else tx.filter { it.catId !in budgeted }.sumOf { it.amount }

        val spendable = income - paidFixed - unpaidFixed - saveTotal - spent
        val unallocated = income - fixedTotal - saveTotal - limitTotal

        val days = calendar.daysIn(ym)
        val daysLeft = when {
            ym == currentMonth -> days - calendar.dayNo(ym, today) + 1
            ym > currentMonth -> days
            else -> 0
        }
        val spentToday = if (ym == currentMonth) tx.filter { it.date == today }.sumOf { it.amount } else 0L
        val dailyGuide = if (daysLeft > 0) max(0L, spendable + spentToday).toDouble() / daysLeft else 0.0
        val safeToday = dailyGuide - spentToday

        val byCat = LinkedHashMap<String, Long>()
        tx.forEach { byCat[it.catId] = (byCat[it.catId] ?: 0L) + it.amount }
        // Carry over adds last month's unspent limit to this month's, in that category only (income and safe to spend don't change)
        val cats = spends.map { l ->
            val catId = l.catId ?: ""
            val s = byCat[catId] ?: 0L
            val carried = carryIn(ym, catId)
            val limit = l.amount + carried
            val pct = if (limit > 0) s.toDouble() / limit * 100 else if (s > 0) 101.0 else 0.0
            CategoryLimit(l.id, catId, s, limit, l.amount, carried, limit - s, pct)
        }
        return MonthSummary(
            ym = ym, hasPlan = m != null, income = income, extra = extra, fixedTotal = fixedTotal, paidFixed = paidFixed,
            unpaidFixed = unpaidFixed, loanTotal = loanTotal, unpaidLoans = unpaidLoans, billsTotal = fixedTotal - loanTotal,
            unpaidBills = unpaidFixed - unpaidLoans, unpaidCount = fixed.count { !it.paid }, saveTotal = saveTotal,
            limitTotal = limitTotal, tx = tx, spent = spent, unplanned = unplanned, spendable = spendable,
            unallocated = unallocated, daysLeft = daysLeft, spentToday = spentToday, dailyGuide = dailyGuide,
            safeToday = safeToday, byCat = byCat, cats = cats, budgeted = budgeted,
        )
    }

    /**
     * What a carry-over category brings in from the month before: that month's limit (its own carry included) minus
     * what was spent, never negative, if that month had a limit for this category.
     */
    fun carryIn(ym: String, catId: String): Long {
        val cat = budget.cats.firstOrNull { it.id == catId }
        if (cat == null || !cat.carry) return 0
        val prev = Dates.ymAdd(ym, -1)
        val pm = budget.months[prev] ?: return 0
        if (pm.lines.none { it.type == LineType.SPEND && it.catId == catId }) return 0
        val key = "$prev|$catId"
        carryMemo[key]?.let { return it }
        carryMemo[key] = 0 // guards against loops while it's worked out
        val x = month(prev).cats.firstOrNull { it.catId == catId }
        val v = if (x != null) max(0L, x.left) else 0L
        carryMemo[key] = v
        return v
    }

    /**
     * Each day's guide, the same number Home shows as "a day": what was left for spending that morning
     * (income − bills − savings − spent before that day) ÷ days left including that day. Empty for a month with no plan.
     */
    fun dailyGuides(ym: String): Map<String, Double> {
        val c = month(ym)
        val out = LinkedHashMap<String, Double>()
        if (!c.hasPlan) return out
        val days = calendar.daysIn(ym)
        val pool = c.income - c.fixedTotal - c.saveTotal
        val byDay = HashMap<String, Long>()
        c.tx.forEach { byDay[it.date] = (byDay[it.date] ?: 0L) + it.amount }
        var before = 0L
        for (d in 1..days) {
            val ds = calendar.cycleDate(ym, d)
            out[ds] = max(0L, pool - before).toDouble() / (days - d + 1)
            before += byDay[ds] ?: 0L
        }
        return out
    }

    /**
     * A bill's due day (1–31) as a real date inside the budget month, so with payday months "the 5th" is the 5th that
     * falls between payday and the day before the next one. Short months use their last day. Null when it has none.
     */
    fun dueDate(line: Line, ym: String): String? {
        val due = line.due ?: return null
        if (due == 0) return null
        val s = calendar.ymStart(ym)
        val e = calendar.ymEnd(ym)
        val b0 = s.substring(0, 7)
        for (b in listOf(b0, Dates.ymAdd(b0, 1))) {
            val y = b.substring(0, 4).toInt()
            val mo = b.substring(5, 7).toInt()
            val ds = "$b-${pad2(min(due, Dates.daysInCalendarMonth(y, mo)))}"
            if (ds >= s && ds <= e) return ds
        }
        return null
    }

    /**
     * "Will I make it to payday?" for the current month, from the person's own pace: average daily spending on the
     * days before today (today is still going), carried forward to the day before payday. Null without a plan or income.
     */
    fun forecast(): Forecast? {
        val ym = currentMonth
        val c = month(ym)
        if (!c.hasPlan || c.income <= 0) return null
        val past = calendar.dayNo(ym, today) - 1
        val payday = calendar.ymStart(Dates.ymAdd(ym, 1))
        val lastDay = Dates.addDays(payday, -1)
        if (past < 3) return Forecast.TooEarly(payday, 3 - past)
        val pace = max(0.0, (c.spent - c.spentToday).toDouble() / past)
        val todayRest = max(0.0, pace - c.spentToday) // what a usual day would still add today
        val afterToday = c.spendable - todayRest
        val rest = max(0, c.daysLeft - 1)
        val end = afterToday - pace * rest
        val ok = end >= 0
        var runOut: String? = null
        var short: Int? = null
        if (!ok) {
            val days = if (afterToday <= 0 || pace == 0.0) 0 else floor(afterToday / pace).toInt() // full days the money still covers
            runOut = Dates.addDays(today, if (afterToday <= 0) 0 else days + 1)
            short = max(1, Dates.between(runOut, payday).toInt())
        }
        return Forecast.Ready(pace, payday, lastDay, end, c.dailyGuide, ok, c.spendable < 0, runOut, short)
    }

    /** How a savings goal is doing: saved so far (start + linked savings lines in months that have started + moves). */
    fun goalProgress(g: Goal): GoalProgress {
        val cur = currentMonth
        val fromLines = budget.months.keys.sorted().filter { it <= cur }
            .flatMap { ym -> budget.months.getValue(ym).lines }
            .filter { it.type == LineType.SAVE && it.goalId == g.id && it.amount != 0L }
            .sumOf { it.amount }
        val fromMoves = g.moves.sumOf { it.amount }
        val saved = max(0L, g.start + fromLines + fromMoves)
        val left = max(0L, g.target - saved)
        val pct = if (g.target != 0L) min(100.0, saved.toDouble() / g.target * 100) else 0.0
        val monthly = (budget.months[cur]?.lines ?: emptyList())
            .filter { it.type == LineType.SAVE && it.goalId == g.id }.sumOf { it.amount }
        val monthsLeft = g.by?.let { max(0, Dates.ymDiff(cur, it)) }
        // Rounded up to the shilling: the figure shown everywhere is one that actually reaches the target
        val need = if (left != 0L && monthsLeft != null && monthsLeft != 0) ceil(left.toDouble() / monthsLeft).toLong() else 0L
        val eta = if (left != 0L && monthly != 0L) Dates.ymAdd(cur, ceil(left.toDouble() / monthly).toInt()) else null
        val state = when {
            g.target != 0L && left == 0L -> GoalState.REACHED
            g.by != null && monthsLeft == 0 -> GoalState.SHORT
            g.by != null && monthly >= need - 0.5 -> GoalState.ON_TRACK
            g.by != null -> GoalState.BEHIND
            eta != null -> GoalState.ETA
            else -> GoalState.NOTHING
        }
        return GoalProgress(saved, left, pct, monthly, monthsLeft, need, eta, state)
    }
}
