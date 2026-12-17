package app.mysalio.android.data

import app.mysalio.core.MySalioCore
import app.mysalio.core.Tx
import org.json.JSONArray
import org.json.JSONObject

/**
 * Backup, restore and CSV export. The backup file is the one-file app's own format (its `S` object), so a backup
 * from the web app restores on Android and the other way round.
 */
object Backup {
    private val ID = Regex("^[\\w-]{1,64}$")
    private val DATE = Regex("^\\d{4}-\\d{2}-\\d{2}$")
    private val YM = Regex("^\\d{4}-(0[1-9]|1[0-2])$")
    /** The largest amount the server accepts (backend Collections::MAX). */
    const val MAX_AMOUNT = 1_000_000_000_000L

    /* ---------- Backup: the phone's budget as the one-file app's backup ---------- */
    fun toJson(s: Snapshot): String {
        val o = JSONObject()
        o.put("v", 1)
        o.put("cats", JSONArray().apply {
            for (c in s.live(Col.CATEGORIES).sortedBy { it.long("position") ?: Long.MAX_VALUE }) put(JSONObject().apply {
                put("id", c.id); put("name", c.str("name") ?: c.id); put("icon", c.str("icon") ?: ""); put("color", c.str("color") ?: "#0b7a4b")
                if (c.bool("hidden")) put("hidden", true)
                if (c.bool("carry")) put("carry", true)
            })
        })
        val lines = s.live(Col.LINES)
        val yms = (s.live(Col.MONTHS).map { it.id } + lines.mapNotNull { it.str("ym") }).toSortedSet()
        o.put("months", JSONObject().apply {
            for (ym in yms) put(ym, JSONObject().apply {
                put("income", s.get(Col.MONTHS, ym)?.long("income") ?: 0)
                put("extra", JSONArray().apply {
                    for (x in s.live(Col.EXTRA).filter { it.str("ym") == ym }.sortedBy { it.str("date") }) put(JSONObject().apply {
                        put("id", x.id); put("amount", x.long("amount") ?: 0); put("date", x.str("date") ?: "$ym-01"); put("note", x.str("note") ?: "")
                    })
                })
                put("lines", JSONArray().apply {
                    for (l in BudgetMapper.linesOf(s, ym)) put(JSONObject().apply {
                        put("id", l.id); put("type", l.str("type")); put("name", l.str("name") ?: ""); put("amount", l.long("amount") ?: 0)
                        l.str("cat_id")?.let { put("catId", it) }
                        if (l.str("type") == "fixed") {
                            put("paid", l.bool("paid"))
                            l.long("paid_amt")?.let { put("paidAmt", it) }
                            if (l.str("kind") == "loan") put("kind", "loan")
                            l.long("due")?.let { put("due", it) }
                        }
                        l.str("goal_id")?.let { put("goalId", it) }
                    })
                })
            })
        })
        o.put("tx", JSONArray().apply {
            for (t in s.live(Col.TX).sortedWith(compareBy({ it.str("date") }, { it.updatedAt }))) put(JSONObject().apply {
                put("id", t.id); put("date", t.str("date")); put("amount", t.long("amount") ?: 0); put("catId", t.str("cat_id"))
                put("method", t.str("method") ?: "Cash"); put("note", t.str("note") ?: ""); put("created", t.updatedAt)
            })
        })
        val moves = s.live(Col.GOAL_MOVES)
        o.put("goals", JSONArray().apply {
            for (g in s.live(Col.GOALS).sortedBy { it.updatedAt }) put(JSONObject().apply {
                put("id", g.id); put("name", g.str("name") ?: ""); put("target", g.long("target") ?: 0); put("start", g.long("start") ?: 0)
                put("by", g.str("by_ym") ?: ""); put("created", g.updatedAt)
                put("moves", JSONArray().apply {
                    for (m in moves.filter { it.str("goal_id") == g.id }.sortedBy { it.str("date") }) put(JSONObject().apply {
                        put("id", m.id); put("date", m.str("date")); put("amount", m.long("amount") ?: 0); put("note", m.str("note") ?: "")
                    })
                })
            })
        })
        o.put("name", (s.setting("name") as? String) ?: "")
        o.put("startDay", (s.setting("start_day") as? Number)?.toInt() ?: 1)
        o.put("lang", if (s.setting("lang") == "sw") "sw" else "en")
        o.put("lastMethod", (s.setting("last_method") as? String)?.takeIf { it in Defaults.METHODS } ?: "M-Pesa")
        if (s.meta.sample) o.put("isSample", true)
        return o.toString(1)
    }

    /** A backup read from a file: the records it holds, whether it's test data, and how many purchases. */
    class Parsed(val data: Map<String, Map<String, Rec>>, val sample: Boolean, val purchases: Int)

    /** Reads a backup (the one-file app's or this app's), made safe the same way as the web app's clean(). Null if it isn't one. */
    fun parse(text: String, now: Long): Parsed? = try { read(JSONObject(text), now) } catch (e: Exception) { null }

    private fun read(d: JSONObject, now: Long): Parsed? {
        val cats = d.optJSONArray("cats") ?: return null
        val tx = d.optJSONArray("tx") ?: return null
        if (d.optJSONObject("months") == null && !d.has("months")) return null
        val out = Col.ALL.associateWith { LinkedHashMap<String, Rec>() }
        fun add(col: String, id: String, fields: Map<String, Any?>) { out.getValue(col)[id] = Rec(id, now, fields = fields) }
        fun str(o: JSONObject, k: String, max: Int): String? = o.optString(k, "").takeIf { !o.isNull(k) }?.trim()?.take(max)?.ifEmpty { null }
        // Amounts are kept within what the server accepts (KES 1,000,000,000,000), so a damaged file can't overflow the sums
        fun amt(o: JSONObject, k: String): Long = o.optDouble(k, 0.0).let { if (it.isNaN() || it.isInfinite()) 0L else Math.round(it).coerceIn(0L, MAX_AMOUNT) }
        fun objs(a: JSONArray?) = (0 until (a?.length() ?: 0)).mapNotNull { a!!.optJSONObject(it) }

        objs(cats).filter { ID.matches(it.optString("id")) }.forEachIndexed { i, c ->
            add(Col.CATEGORIES, c.getString("id"), mapOf(
                "name" to (str(c, "name", 60) ?: "Category"), "icon" to str(c, "icon", 16),
                "color" to (c.optString("color").takeIf { Regex("^#[0-9a-fA-F]{6}$").matches(it) } ?: "#0b7a4b"),
                "hidden" to c.optBoolean("hidden", false), "carry" to c.optBoolean("carry", false), "position" to i.toLong(),
            ))
        }
        val goals = objs(d.optJSONArray("goals")).filter { ID.matches(it.optString("id")) }
        val goalIds = goals.map { it.getString("id") }.toSet()
        val months = d.optJSONObject("months") ?: JSONObject()
        for (ym in months.keys()) {
            val m = months.optJSONObject(ym) ?: continue
            if (!YM.matches(ym)) continue
            add(Col.MONTHS, ym, mapOf("ym" to ym, "income" to amt(m, "income")))
            for (x in objs(m.optJSONArray("extra"))) {
                val id = x.optString("id"); val a = amt(x, "amount")
                if (!ID.matches(id) || a < 1) continue
                add(Col.EXTRA, id, mapOf("ym" to ym, "amount" to a, "note" to str(x, "note", 120),
                    "date" to (x.optString("date").takeIf { DATE.matches(it) } ?: "$ym-01")))
            }
            objs(m.optJSONArray("lines")).forEachIndexed { i, l ->
                val id = l.optString("id"); val type = l.optString("type"); val cat = l.optString("catId")
                if (!ID.matches(id) || type !in setOf("fixed", "spend", "save") || (type == "spend" && !ID.matches(cat))) return@forEachIndexed
                val fixed = type == "fixed"
                val due = l.optDouble("due", 0.0).let { if (it.isNaN()) 0 else Math.round(it).toInt() }
                add(Col.LINES, id, mapOf(
                    "ym" to ym, "type" to type, "name" to str(l, "name", 80), "amount" to amt(l, "amount"),
                    "cat_id" to if (type == "spend") cat else null,
                    "kind" to if (fixed && l.optString("kind") == "loan") "loan" else null,
                    "paid" to (fixed && l.optBoolean("paid", false)),
                    "paid_amt" to if (fixed && l.has("paidAmt") && !l.isNull("paidAmt")) amt(l, "paidAmt") else null,
                    "due" to if (fixed && due in 1..31) due.toLong() else null,
                    "goal_id" to l.optString("goalId").takeIf { type == "save" && it in goalIds },
                    "position" to i.toLong(),
                ))
            }
        }
        var purchases = 0
        for (t in objs(tx)) {
            val id = t.optString("id"); val date = t.optString("date"); val cat = t.optString("catId")
            val amount = amt(t, "amount")
            if (!ID.matches(id) || !ID.matches(cat) || !DATE.matches(date) || amount < 1) continue
            add(Col.TX, id, mapOf("date" to date, "amount" to amount, "cat_id" to cat,
                "method" to (t.optString("method").takeIf { it in Defaults.METHODS } ?: "Cash"), "note" to str(t, "note", 120)))
            purchases++
        }
        for (g in goals) {
            val gid = g.getString("id")
            add(Col.GOALS, gid, mapOf("name" to (str(g, "name", 60) ?: "Goal"), "target" to maxOf(1L, amt(g, "target")),
                "start" to amt(g, "start"), "by_ym" to g.optString("by").takeIf { YM.matches(it) }))
            for (x in objs(g.optJSONArray("moves"))) {
                val id = x.optString("id"); val date = x.optString("date")
                val a = x.optDouble("amount", 0.0).let { if (it.isNaN() || it.isInfinite()) 0L else Math.round(it).coerceIn(-MAX_AMOUNT, MAX_AMOUNT) }
                if (!ID.matches(id) || !DATE.matches(date) || a == 0L) continue
                add(Col.GOAL_MOVES, id, mapOf("goal_id" to gid, "date" to date, "amount" to a, "note" to str(x, "note", 120)))
            }
        }
        val sd = d.optDouble("startDay", 1.0).let { if (it.isNaN()) 1 else Math.round(it).toInt() }
        add(Col.SETTINGS, "name", mapOf("value" to str(d, "name", 30)))
        add(Col.SETTINGS, "start_day", mapOf("value" to (if (sd in 1..28) sd else 1).toLong()))
        add(Col.SETTINGS, "lang", mapOf("value" to if (d.optString("lang") == "sw") "sw" else "en"))
        add(Col.SETTINGS, "last_method", mapOf("value" to d.optString("lastMethod").takeIf { it in Defaults.METHODS }))
        return Parsed(out.filterValues { it.isNotEmpty() }, d.optBoolean("isSample", false), purchases)
    }

    /* ---------- CSV: every purchase and budget line, for Excel (the one-file app's columns) ---------- */
    fun csv(s: Snapshot, core: MySalioCore): String {
        val rows = mutableListOf(listOf("Record", "Month", "Date", "Type", "Category / name", "Amount (KES)", "Method", "Paid", "Planned", "Note"))
        fun catName(id: String?) = id?.let { s.get(Col.CATEGORIES, it)?.str("name") ?: it } ?: ""
        val txRecs = s.live(Col.TX)
        val yms = (s.live(Col.MONTHS).map { it.id } + txRecs.mapNotNull { it.str("date")?.let(core.calendar::ymOf) }).toSortedSet()
        for (ym in yms) {
            val m = s.get(Col.MONTHS, ym)
            val c = core.month(ym)
            if (m != null) {
                rows += listOf("Income", ym, "", "Expected income", "", "${m.long("income") ?: 0}", "", "", "", "")
                for (x in s.live(Col.EXTRA).filter { it.str("ym") == ym }.sortedBy { it.str("date") })
                    rows += listOf("Income", ym, x.str("date") ?: "", "Extra income", "", "${x.long("amount") ?: 0}", "", "", "", x.str("note") ?: "")
                for (l in BudgetMapper.linesOf(s, ym)) {
                    val type = l.str("type")
                    val paidAmt = l.long("paid_amt")
                    rows += listOf("Budget line", ym, "",
                        if (l.str("kind") == "loan") "Loan / contribution" else when (type) { "fixed" -> "Fixed bill"; "spend" -> "Spending limit"; else -> "Savings" },
                        if (type == "spend") catName(l.str("cat_id")) else l.str("name") ?: "", "${l.long("amount") ?: 0}", "",
                        if (type != "fixed") "" else when {
                            BillPay.isPart(l) -> "Part ($paidAmt)"
                            l.bool("paid") -> if (paidAmt != null) "Yes ($paidAmt)" else "Yes"
                            else -> "No"
                        }, "", "")
                }
            }
            val inMonth = txRecs.filter { it.str("date")?.let(core.calendar::ymOf) == ym }.sortedWith(compareBy({ it.str("date") }, { it.updatedAt }))
            for (t in inMonth) {
                val unplanned = c.hasPlan && c.isUnplanned(Tx(t.id, t.str("date") ?: "", t.long("amount") ?: 0, t.str("cat_id") ?: ""))
                rows += listOf("Purchase", ym, t.str("date") ?: "", "Spending", catName(t.str("cat_id")), "${t.long("amount") ?: 0}", t.str("method") ?: "",
                    "", if (!c.hasPlan) "" else if (unplanned) "Unplanned" else "Planned", t.str("note") ?: "")
            }
        }
        for (g in s.live(Col.GOALS)) {
            val name = g.str("name") ?: ""
            val p = core.budget.goals.firstOrNull { it.id == g.id }?.let(core::goalProgress)
            rows += listOf("Savings goal", g.str("by_ym") ?: "", "", "Goal target", name, "${g.long("target") ?: 0}", "", "", "", p?.let { "${it.saved} saved" } ?: "")
            if ((g.long("start") ?: 0) > 0) rows += listOf("Savings goal", "", "", "Already saved", name, "${g.long("start")}", "", "", "", "")
            for (x in s.live(Col.GOAL_MOVES).filter { it.str("goal_id") == g.id }.sortedBy { it.str("date") }) {
                val a = x.long("amount") ?: 0
                rows += listOf("Savings goal", x.str("date")?.take(7) ?: "", x.str("date") ?: "", if (a < 0) "Taken out" else "Added", name, "$a", "", "", "", x.str("note") ?: "")
            }
        }
        // A byte-order mark so Excel reads it as UTF-8 (names in Kiswahili, emoji)
        return "\uFEFF" + rows.joinToString("\r\n") { r -> r.joinToString(",") { cell(it) } }
    }

    /** One CSV cell: quoted when needed, and never read as a formula by a spreadsheet. */
    fun cell(v: String): String {
        var x = v
        if (x.isNotEmpty() && x[0] in "=+-@\t\r") x = "'$x"
        return if (x.any { it == '"' || it == ',' || it == '\n' }) "\"" + x.replace("\"", "\"\"") + "\"" else x
    }

    /** The newest change to the budget (ms), to tell whether the last backup still has everything. */
    fun lastChange(s: Snapshot): Long = s.data.filterKeys { it != Col.SETTINGS }.values.maxOfOrNull { m -> m.values.maxOfOrNull { it.updatedAt } ?: 0 } ?: 0

    /** Something worth backing up: a month planned or a purchase logged. */
    fun hasData(s: Snapshot): Boolean = s.live(Col.MONTHS).isNotEmpty() || s.live(Col.TX).isNotEmpty()
}
