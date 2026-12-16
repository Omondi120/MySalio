package app.mysalio.core

/*
 * The budget as the core sees it: only what the calculations need. Names, notes, icons and colours live in the apps.
 * Amounts are whole shillings. Dates are ISO strings ("2026-12-13"); months are "YYYY-MM" keys (see BudgetCalendar).
 */

data class Category(val id: String, val carry: Boolean = false)

enum class LineType { FIXED, SAVE, SPEND }

/**
 * One line of a month's plan.
 * - FIXED: a bill, or with [isLoan] a loan repayment or contribution (Fuliza, SACCO, chama). [paid]/[paidAmt]/[due] apply.
 *   [paidAmt] is only set when a bill wasn't paid at exactly its planned amount: paid → settled at that figure;
 *   not paid → a part payment, and the full planned amount stays set aside until it's settled.
 * - SAVE: money set aside first, optionally feeding goal [goalId].
 * - SPEND: a spending limit for category [catId].
 */
data class Line(
    val id: String,
    val type: LineType,
    val amount: Long = 0,
    val catId: String? = null,
    val isLoan: Boolean = false,
    val paid: Boolean = false,
    val paidAmt: Long? = null,
    val due: Int? = null,
    val goalId: String? = null,
)

data class Extra(val amount: Long, val date: String)

data class Month(val income: Long = 0, val extra: List<Extra> = emptyList(), val lines: List<Line> = emptyList())

data class Tx(val id: String, val date: String, val amount: Long, val catId: String)

data class GoalMove(val amount: Long)

data class Goal(val id: String, val target: Long, val start: Long = 0, val by: String? = null, val moves: List<GoalMove> = emptyList())

data class Budget(
    val cats: List<Category> = emptyList(),
    val months: Map<String, Month> = emptyMap(),
    val tx: List<Tx> = emptyList(),
    val goals: List<Goal> = emptyList(),
    val startDay: Int = 1,
)

/* ---------- Bills paid at a different amount ---------- */

/** What a bill costs this month: what it was settled at, or the larger of plan and part payment while unpaid. */
fun Line.billCost(): Long = if (paid) (paidAmt ?: amount) else maxOf(amount, paidAmt ?: 0)

fun Line.billPaidSoFar(): Long = if (paid) billCost() else (paidAmt ?: 0)

/** Unpaid, with a part payment made. */
fun Line.isPartPaid(): Boolean = !paid && (paidAmt ?: 0) > 0

/** Paid over (+) or under (−) plan. */
fun Line.billDiff(): Long = if (paid && paidAmt != null) paidAmt - amount else 0
