package app.mysalio.android.data

/**
 * "Try it with test data": a made-up year for Isaya, January 2026 up to today, so a new phone can see MySalio working
 * (Records, Insights, the year in review, goals) before setting up a real budget. Spending only up to today, never
 * future-dated. December is the one-file web app's sample month, unchanged; the other months follow the same everyday
 * pattern with amounts that vary from month to month. The web app's data/sample.ts makes exactly the same records.
 *
 * The phone marks it as test data ([Meta.sample]) and sign-in is off until it's erased, so test data never reaches
 * anyone's account.
 */
object Sample {
    const val YEAR = "2026"
    const val YM = "2026-12"

    /** [day, category, amount, method, note]: December's rows, the same as index.html's fillSample(). */
    private val ROWS = listOf(
        Row(1, "transport", 500, "M-Pesa", "Matatu fare, week 1"), Row(1, "airtime", 500, "M-Pesa", "Monthly data bundle"),
        Row(2, "food", 1000, "Bank", "Supermarket"), Row(3, "household", 450, "M-Pesa", "Soap & tissue"),
        Row(4, "food", 150, "Cash", "Lunch"), Row(5, "food", 200, "Cash", "Mama mboga"), Row(5, "airtime", 300, "M-Pesa", "Data top-up"),
        Row(6, "transport", 100, "Cash", "Boda"),
        Row(6, "entertainment", 600, "M-Pesa", "Movie night"), Row(7, "health", 650, "M-Pesa", "Pharmacy"),
        Row(8, "transport", 500, "M-Pesa", "Matatu fare, week 2"), Row(9, "food", 900, "Bank", "Supermarket"),
        Row(10, "personal", 300, "Cash", "Haircut"), Row(10, "family", 1000, "M-Pesa", "Sent to mum"),
        Row(11, "food", 150, "Cash", "Lunch"), Row(11, "airtime", 350, "M-Pesa", "Data bundle"), Row(12, "food", 250, "Cash", "Mama mboga"),
        Row(13, "transport", 150, "Cash", "Boda"),
        Row(15, "transport", 500, "M-Pesa", "Matatu fare, week 3"), Row(15, "airtime", 300, "M-Pesa", "Data top-up"),
        Row(16, "food", 1100, "Bank", "Supermarket"), Row(17, "household", 450, "M-Pesa", "Cleaning supplies"),
        Row(18, "food", 200, "Cash", "Lunch"), Row(19, "food", 200, "Cash", "Mama mboga"), Row(20, "transport", 150, "Cash", "Boda"),
        Row(22, "transport", 500, "M-Pesa", "Matatu fare, week 4"),
        Row(22, "airtime", 200, "M-Pesa", "Airtime"), Row(23, "food", 1300, "Bank", "Christmas shopping"),
        Row(24, "transport", 900, "M-Pesa", "Fare upcountry"), Row(25, "entertainment", 1200, "Cash", "Christmas outing"),
        Row(26, "food", 250, "Cash", "Mama mboga"), Row(27, "personal", 200, "M-Pesa", "Toiletries"),
        Row(29, "transport", 500, "M-Pesa", "Matatu fare, week 5"), Row(30, "food", 600, "Bank", "Supermarket"),
    )

    private data class Row(val day: Int, val cat: String, val amount: Long, val method: String, val note: String)

    /** The same plan each month: [type, name, amount, category]. */
    private val LINES = listOf(
        listOf("fixed", "Rent", 9000L, null), listOf("fixed", "Electricity & water", 1500L, null),
        listOf("spend", null, 7000L, "food"), listOf("spend", null, 3500L, "transport"),
        listOf("spend", null, 1000L, "airtime"), listOf("spend", null, 1500L, "household"),
        listOf("spend", null, 800L, "personal"), listOf("save", "Emergency fund", 3000L, null),
    )

    private val DAYS = intArrayOf(31, 28, 31, 30, 31, 30, 31, 31, 30, 31, 30, 31) // 2026 is not a leap year

    /** Outside December, the Christmas rows are ordinary ones. */
    private fun noteFor(month: Int, note: String): String = if (month == 12) note else when (note) {
        "Christmas shopping" -> "Supermarket"
        "Christmas outing" -> "Outing with friends"
        else -> note
    }

    /** Month-to-month variety without randomness: 85–115% of December's amount, in KES 50 steps (at least 50). */
    fun vary(amount: Long, month: Int, row: Int): Long {
        if (month == 12) return amount
        val pct = 85 + (month * 7 + row * 13) % 31
        return maxOf(50L, (amount * pct + 2500) / 5000 * 50)
    }

    /** Nothing planned or spent on this phone yet: the only time test data is offered (besides reloading it). */
    fun isEmpty(s: Snapshot): Boolean = s.live(Col.MONTHS).isEmpty() && s.live(Col.TX).isEmpty() && s.live(Col.LINES).isEmpty()

    /**
     * A fresh phone holding the sample year up to [today]. [keep] is what's on the phone now: only its language choice
     * carries over. [now] stamps every record, so changes made while trying it out move forward from there.
     */
    fun snapshot(today: String, keep: Snapshot, now: Long): Snapshot {
        // Nothing in the sample is waiting to sync: it never goes to an account
        val data = Defaults.seed().data.mapValues { (_, m) -> m.mapValues { (_, r) -> r.copy(dirty = false) } }.toMutableMap()
        fun add(col: String, id: String, vararg fields: Pair<String, Any?>) {
            data[col] = (data[col] ?: emptyMap()) + (id to Rec(id, now, fields = mapOf(*fields)))
        }

        val curYm = today.take(7)
        for (month in 1..12) {
            val ym = "$YEAR-${month.toString().padStart(2, '0')}"
            if (ym > curYm) break
            val past = ym < curYm
            // A pay rise in July
            add(Col.MONTHS, ym, "ym" to ym, "income" to if (month >= 7) 30000L else 28000L)
            LINES.forEachIndexed { i, (type, name, amount, cat) ->
                // Bills of past months are paid; this month only the rent so far
                val paid = type == "fixed" && (past || i == 0)
                add(Col.LINES, "sample-$ym-l$i", "ym" to ym, "type" to type, "name" to name, "amount" to amount, "paid" to paid,
                    "cat_id" to cat, "goal_id" to (if (type == "save") "sample-g-emerg" else null), "position" to i.toLong())
            }
            ROWS.forEachIndexed { i, r ->
                if (r.day > DAYS[month - 1]) return@forEachIndexed
                val date = "$ym-${r.day.toString().padStart(2, '0')}"
                if (date <= today) add(Col.TX, "sample-$ym-t$i", "date" to date, "amount" to vary(r.amount, month, i),
                    "cat_id" to r.cat, "method" to r.method, "note" to noteFor(month, r.note))
            }
            // A side gig in March and August
            val gig = "$ym-10"
            if ((month == 3 || month == 8) && gig <= today) add(Col.EXTRA, "sample-$ym-x", "ym" to ym, "amount" to 2500L, "note" to "Side gig", "date" to gig)
        }
        add(Col.GOALS, "sample-g-emerg", "name" to "Emergency fund", "target" to 80000L, "start" to 15000L, "by_ym" to "2027-12")
        if ("2026-06-05" <= today) add(Col.GOAL_MOVES, "sample-gm0", "goal_id" to "sample-g-emerg", "date" to "2026-06-05", "amount" to 2000L, "note" to "Chama payout")
        if ("2026-12-05" <= today) add(Col.GOAL_MOVES, "sample-gm1", "goal_id" to "sample-g-emerg", "date" to "2026-12-05", "amount" to 2000L, "note" to "Chama payout")
        add(Col.SETTINGS, "name", "value" to "Isaya")
        add(Col.SETTINGS, "last_method", "value" to "M-Pesa")
        keep.get(Col.SETTINGS, "lang")?.let { data[Col.SETTINGS] = data[Col.SETTINGS]!! + ("lang" to it.copy(dirty = false)) }

        return Snapshot(data, Meta(sample = true))
    }
}
