@file:OptIn(ExperimentalJsExport::class)

package app.mysalio.core

/*
 * The web app's way in to the core. It passes its records exactly as the backend stores them
 * ({ categories: [{id, name, ...}], months: [...], ... }, live records only) and gets plain JavaScript objects back,
 * with every amount as an ordinary number. The record → Budget mapping is the same as Android's BudgetMapper.
 */

private fun list(d: dynamic): List<dynamic> =
    if (d == null || d == undefined) emptyList() else d.unsafeCast<Array<dynamic>>().toList()

private fun str(r: dynamic, k: String): String? = r[k] as? String
private fun lng(r: dynamic, k: String): Long? = (r[k] as? Number)?.toDouble()?.let { kotlin.math.round(it).toLong() }
private fun bool(r: dynamic, k: String): Boolean = r[k] == true
private fun obj(): dynamic = js("({})")

private fun lineType(s: String?): LineType? = when (s) {
    "fixed" -> LineType.FIXED
    "save" -> LineType.SAVE
    "spend" -> LineType.SPEND
    else -> null
}

/** The records as the core's Budget. */
private fun budgetOf(records: dynamic): Budget {
    val position = { r: dynamic -> lng(r, "position") ?: Long.MAX_VALUE }
    val cats = list(records.categories).sortedBy(position).map { Category(it.id as String, carry = bool(it, "carry")) }

    val monthRecs = list(records.months)
    val lineRecs = list(records.budget_lines)
    val extraRecs = list(records.extra_incomes)
    val yms: List<String> = (monthRecs.map { it.id as String } + lineRecs.mapNotNull { str(it, "ym") } + extraRecs.mapNotNull { str(it, "ym") }).distinct().sorted()
    val months = yms.associateWith { ym: String ->
        val monthRec: dynamic = monthRecs.firstOrNull { it.id == ym }
        Month(
            income = (if (monthRec == null) null else lng(monthRec, "income")) ?: 0,
            extra = extraRecs.filter { str(it, "ym") == ym }.map { Extra(lng(it, "amount") ?: 0, str(it, "date") ?: "$ym-01") },
            lines = lineRecs.filter { str(it, "ym") == ym }
                .sortedWith(compareBy<dynamic>({ position(it) }, { lng(it, "updated_at") ?: 0L }))
                .mapNotNull { r ->
                    val type = lineType(str(r, "type")) ?: return@mapNotNull null
                    Line(
                        id = r.id as String, type = type, amount = lng(r, "amount") ?: 0, catId = str(r, "cat_id"),
                        isLoan = str(r, "kind") == "loan", paid = bool(r, "paid"), paidAmt = lng(r, "paid_amt"),
                        due = lng(r, "due")?.toInt(), goalId = str(r, "goal_id"),
                    )
                },
        )
    }

    val tx = list(records.transactions).mapNotNull { r ->
        val date = str(r, "date") ?: return@mapNotNull null
        Tx(r.id as String, date, lng(r, "amount") ?: 0, str(r, "cat_id") ?: "other")
    }.sortedWith(compareBy({ it.date }, { it.id }))

    val moves = list(records.goal_moves).groupBy { str(it, "goal_id") }
    val goals = list(records.goals).map { g ->
        Goal(g.id as String, lng(g, "target") ?: 0, lng(g, "start") ?: 0, str(g, "by_ym"),
            moves[g.id as String].orEmpty().map { GoalMove(lng(it, "amount") ?: 0) })
    }

    val startRec: dynamic = list(records.settings).firstOrNull { it.id == "start_day" }
    val startDay = (if (startRec == null) null else lng(startRec, "value"))?.toInt() ?: 1
    return Budget(cats, months, tx, goals, startDay.coerceIn(1, 28))
}

private fun monthJs(core: MySalioCore, ym: String): dynamic {
    val c = core.month(ym)
    val cal = core.calendar
    val o = obj()
    o.ym = ym
    o.start = cal.ymStart(ym)
    o.end = cal.ymEnd(ym)
    o.days = cal.daysIn(ym)
    o.hasPlan = c.hasPlan
    o.income = c.income.toDouble()
    o.extra = c.extra.toDouble()
    o.fixedTotal = c.fixedTotal.toDouble()
    o.paidFixed = c.paidFixed.toDouble()
    o.unpaidFixed = c.unpaidFixed.toDouble()
    o.loanTotal = c.loanTotal.toDouble()
    o.unpaidLoans = c.unpaidLoans.toDouble()
    o.billsTotal = c.billsTotal.toDouble()
    o.unpaidBills = c.unpaidBills.toDouble()
    o.unpaidCount = c.unpaidCount
    o.saveTotal = c.saveTotal.toDouble()
    o.limitTotal = c.limitTotal.toDouble()
    o.spent = c.spent.toDouble()
    o.unplanned = c.unplanned.toDouble()
    o.spendable = c.spendable.toDouble()
    o.unallocated = c.unallocated.toDouble()
    o.daysLeft = c.daysLeft
    o.spentToday = c.spentToday.toDouble()
    o.dailyGuide = c.dailyGuide
    o.safeToday = c.safeToday
    val byCat = obj()
    for ((k, v) in c.byCat) byCat[k] = v.toDouble()
    o.byCat = byCat
    o.cats = c.cats.map { l ->
        val x = obj()
        x.lineId = l.lineId
        x.catId = l.catId
        x.spent = l.spent.toDouble()
        x.limit = l.limit.toDouble()
        x.planned = l.planned.toDouble()
        x.carried = l.carried.toDouble()
        x.left = l.left.toDouble()
        x.pct = l.pct
        x.tone = l.tone.name
        x
    }.toTypedArray()
    o.unplannedTx = c.tx.filter { c.isUnplanned(it) }.map { it.id }.toTypedArray()
    val due = obj()
    for (line in core.budget.months[ym]?.lines.orEmpty()) core.dueDate(line, ym)?.let { due[line.id] = it }
    o.dueDates = due
    // Each day's guide (date → KES), the same number Home shows as "a day"; empty without a plan
    val guides = obj()
    for ((d, g) in core.dailyGuides(ym)) guides[d] = g
    o.guides = guides
    return o
}

private fun forecastJs(f: Forecast?): dynamic {
    val o = obj()
    when (f) {
        null -> return null
        is Forecast.TooEarly -> {
            o.kind = "too_early"
            o.payday = f.payday
            o.needDays = f.needDays
        }
        is Forecast.Ready -> {
            o.kind = "ready"
            o.pace = f.pace
            o.payday = f.payday
            o.lastDay = f.lastDay
            o.end = f.end
            o.guide = f.guide
            o.ok = f.ok
            o.over = f.over
            o.runOut = f.runOut
            o.daysShort = f.daysShort
        }
    }
    return o
}

/**
 * Everything the web app shows, for [records] as of [today] ("YYYY-MM-DD"): the current budget month, every month in
 * [months], the payday forecast and each goal's progress.
 */
@JsExport
fun mysalio(records: dynamic, today: String, months: Array<String>): dynamic {
    val budget = budgetOf(records)
    val core = MySalioCore(budget, today)
    val o = obj()
    o.today = today
    o.startDay = budget.startDay
    o.currentMonth = core.currentMonth
    val ms = obj()
    for (ym in (months.toList() + core.currentMonth).distinct()) ms[ym] = monthJs(core, ym)
    o.months = ms
    o.forecast = forecastJs(core.forecast())
    val goals = obj()
    for (g in budget.goals) {
        val p = core.goalProgress(g)
        val x = obj()
        x.saved = p.saved.toDouble()
        x.left = p.left.toDouble()
        x.pct = p.pct
        x.monthly = p.monthly.toDouble()
        x.monthsLeft = p.monthsLeft
        x.need = p.need.toDouble()
        x.eta = p.eta
        x.state = p.state.name
        goals[g.id] = x
    }
    o.goals = goals
    return o
}

/** The budget month ("YYYY-MM") that [date] falls in, for a month that starts on [startDay]. */
@JsExport
fun monthOf(date: String, startDay: Int): String = BudgetCalendar(startDay.coerceIn(1, 28)).ymOf(date)

/** [ym] moved by [n] months. */
@JsExport
fun addMonths(ym: String, n: Int): String = Dates.ymAdd(ym, n)

/** [date] moved by [n] days. */
@JsExport
fun addDays(date: String, n: Int): String = Dates.addDays(date, n)

/**
 * A spoken purchase read into { amount, catId, method, date, note }, each null when it wasn't heard (see [Spoken]).
 * [categories] are the ones on offer, as { id, name }; [today] is "YYYY-MM-DD".
 */
@JsExport
fun spoken(said: String, categories: Array<dynamic>, today: String): dynamic {
    val s = Spoken.parse(said, categories.map { (it.id as String) to (it.name as String) }, today)
    val o = obj()
    o.amount = s.amount?.toDouble()
    o.catId = s.catId
    o.method = s.method
    o.date = s.date
    o.note = s.note
    return o
}
