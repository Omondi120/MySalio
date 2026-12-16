package app.mysalio.android.data

/** The starting categories, the same ids, names and colours as the web app. */
object Defaults {
    val CATEGORIES = listOf(
        Triple("food", "Food", "🍲") to "#c2410c",
        Triple("transport", "Transport", "🚌") to "#1f5fa8",
        Triple("airtime", "Airtime & data", "📱") to "#6d3fc0",
        Triple("household", "Household", "🧺") to "#0e7468",
        Triple("personal", "Personal", "🧴") to "#a8285f",
        Triple("entertainment", "Entertainment", "🎬") to "#a16207",
        Triple("family", "Family support", "👪") to "#3f7a1e",
        Triple("health", "Health", "💊") to "#b42318",
        Triple("other", "Other", "📦") to "#56655d",
    )

    val METHODS = listOf("M-Pesa", "Cash", "Bank")

    /**
     * A fresh phone: the default categories, dated at the very start of time so any copy already in the person's
     * account wins when they sign in.
     */
    fun seed(): Snapshot {
        val cats = CATEGORIES.mapIndexed { i, (t, color) ->
            t.first to Rec(t.first, updatedAt = 1, fields = mapOf(
                "name" to t.second, "icon" to t.third, "color" to color, "position" to i.toLong(),
            ), dirty = true)
        }.toMap()
        return Snapshot(data = mapOf(Col.CATEGORIES to cats))
    }
}
