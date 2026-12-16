package app.mysalio.android.data

import app.mysalio.core.Budget
import app.mysalio.core.Category
import app.mysalio.core.Extra
import app.mysalio.core.Goal
import app.mysalio.core.GoalMove
import app.mysalio.core.Line
import app.mysalio.core.LineType
import app.mysalio.core.Month
import app.mysalio.core.Tx

/** Turns the stored records into the shared core's Budget, which does all the maths. */
object BudgetMapper {
    fun lineType(s: String?): LineType? = when (s) {
        "fixed" -> LineType.FIXED
        "save" -> LineType.SAVE
        "spend" -> LineType.SPEND
        else -> null
    }

    /** A month's plan lines in the order they're shown. */
    fun linesOf(s: Snapshot, ym: String): List<Rec> =
        s.live(Col.LINES).filter { it.str("ym") == ym }
            .sortedWith(compareBy<Rec>({ it.long("position") ?: Long.MAX_VALUE }, { it.updatedAt }))

    fun toBudget(s: Snapshot): Budget {
        val cats = s.live(Col.CATEGORIES)
            .sortedBy { it.long("position") ?: Long.MAX_VALUE }
            .map { Category(it.id, carry = it.bool("carry")) }

        val yms = (s.live(Col.MONTHS).map { it.id } +
            s.live(Col.LINES).mapNotNull { it.str("ym") } +
            s.live(Col.EXTRA).mapNotNull { it.str("ym") }).toSortedSet()
        val months = yms.associateWith { ym ->
            Month(
                income = s.get(Col.MONTHS, ym)?.long("income") ?: 0,
                extra = s.live(Col.EXTRA).filter { it.str("ym") == ym }
                    .map { Extra(it.long("amount") ?: 0, it.str("date") ?: "$ym-01") },
                lines = linesOf(s, ym).mapNotNull { r ->
                    val type = lineType(r.str("type")) ?: return@mapNotNull null
                    Line(
                        id = r.id, type = type, amount = r.long("amount") ?: 0, catId = r.str("cat_id"),
                        isLoan = r.str("kind") == "loan", paid = r.bool("paid"), paidAmt = r.long("paid_amt"),
                        due = r.long("due")?.toInt(), goalId = r.str("goal_id"),
                    )
                },
            )
        }

        val tx = s.live(Col.TX).mapNotNull { r ->
            val date = r.str("date") ?: return@mapNotNull null
            Tx(r.id, date, r.long("amount") ?: 0, r.str("cat_id") ?: "other")
        }.sortedWith(compareBy({ it.date }, { it.id }))

        val moves = s.live(Col.GOAL_MOVES).groupBy { it.str("goal_id") }
        val goals = s.live(Col.GOALS).map { g ->
            Goal(g.id, g.long("target") ?: 0, g.long("start") ?: 0, g.str("by_ym"),
                moves[g.id].orEmpty().map { GoalMove(it.long("amount") ?: 0) })
        }

        val startDay = (s.setting("start_day") as? Number)?.toInt() ?: 1
        return Budget(cats, months, tx, goals, startDay)
    }
}
