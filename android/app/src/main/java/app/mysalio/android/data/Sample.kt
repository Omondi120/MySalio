package app.mysalio.android.data

/**
 * "Try it with test data": the one-file web app's sample December 2026 (KES 30,000 income), so a new phone can see
 * MySalio working before setting up a real budget. Spending only up to today, never future-dated.
 *
 * The phone marks it as test data ([Meta.sample]) and sign-in is off until it's erased, so test data never reaches
 * anyone's account.
 */
object Sample {
    const val YM = "2026-12"

    /** [day, category, amount, method, note]: the same rows as index.html's fillSample(). */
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

    /** Nothing planned or spent on this phone yet: the only time test data is offered (besides reloading it). */
    fun isEmpty(s: Snapshot): Boolean = s.live(Col.MONTHS).isEmpty() && s.live(Col.TX).isEmpty() && s.live(Col.LINES).isEmpty()

    /**
     * A fresh phone holding the sample month. [keep] is what's on the phone now: only its language choice carries over.
     * [now] stamps every record, so changes made while trying it out move forward from there.
     */
    fun snapshot(today: String, keep: Snapshot, now: Long): Snapshot {
        // Nothing in the sample is waiting to sync: it never goes to an account
        val data = Defaults.seed().data.mapValues { (_, m) -> m.mapValues { (_, r) -> r.copy(dirty = false) } }.toMutableMap()
        fun add(col: String, id: String, vararg fields: Pair<String, Any?>) {
            data[col] = (data[col] ?: emptyMap()) + (id to Rec(id, now, fields = mapOf(*fields)))
        }

        add(Col.MONTHS, YM, "ym" to YM, "income" to 30000L)
        val lines = listOf(
            listOf("fixed", "Rent", 9000L, true, null), listOf("fixed", "Electricity & water", 1500L, false, null),
            listOf("spend", null, 7000L, false, "food"), listOf("spend", null, 3500L, false, "transport"),
            listOf("spend", null, 1000L, false, "airtime"), listOf("spend", null, 1500L, false, "household"),
            listOf("spend", null, 800L, false, "personal"), listOf("save", "Emergency fund", 3000L, false, null),
        )
        lines.forEachIndexed { i, (type, name, amount, paid, cat) ->
            add(Col.LINES, "sample-l$i", "ym" to YM, "type" to type, "name" to name, "amount" to amount, "paid" to paid,
                "cat_id" to cat, "goal_id" to (if (type == "save") "sample-g-emerg" else null), "position" to i.toLong())
        }
        add(Col.GOALS, "sample-g-emerg", "name" to "Emergency fund", "target" to 50000L, "start" to 15000L, "by_ym" to "2027-12")
        add(Col.GOAL_MOVES, "sample-gm1", "goal_id" to "sample-g-emerg", "date" to "2026-12-05", "amount" to 2000L, "note" to "Chama payout")
        ROWS.forEachIndexed { i, r ->
            val date = "$YM-${r.day.toString().padStart(2, '0')}"
            if (date <= today) {
                add(Col.TX, "sample-t$i", "date" to date, "amount" to r.amount, "cat_id" to r.cat, "method" to r.method, "note" to r.note)
            }
        }
        add(Col.SETTINGS, "name", "value" to "Isaya")
        add(Col.SETTINGS, "last_method", "value" to "M-Pesa")
        keep.get(Col.SETTINGS, "lang")?.let { data[Col.SETTINGS] = data[Col.SETTINGS]!! + ("lang" to it.copy(dirty = false)) }

        return Snapshot(data, Meta(sample = true))
    }
}
