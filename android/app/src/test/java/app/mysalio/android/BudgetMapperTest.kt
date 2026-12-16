package app.mysalio.android

import app.mysalio.android.data.BudgetMapper
import app.mysalio.android.data.Col
import app.mysalio.android.data.Rec
import app.mysalio.android.data.Snapshot
import app.mysalio.core.Forecast
import app.mysalio.core.MySalioCore
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import kotlin.math.abs

/**
 * The app stores records in the backend's format; BudgetMapper turns them into the core's Budget. These tests feed
 * the web app's recorded scenarios (core/testdata/golden.json) through records → mapper → core and check that the
 * app shows the same numbers as the web app.
 */
class BudgetMapperTest {
    private val golden = JSONObject(File("../../core/testdata/golden.json").readText())

    /** A golden scenario's budget (web app format) as the records this app would store. */
    private fun recordsOf(st: JSONObject): Snapshot {
        val data = HashMap<String, MutableMap<String, Rec>>()
        fun add(col: String, id: String, fields: Map<String, Any?>) {
            data.getOrPut(col) { LinkedHashMap() }[id] = Rec(id, 1, fields = fields)
        }
        val cats = st.getJSONArray("cats")
        for (i in 0 until cats.length()) cats.getJSONObject(i).let { add(Col.CATEGORIES, it.getString("id"), mapOf("carry" to it.getBoolean("carry"), "position" to i.toLong())) }
        val months = st.getJSONObject("months")
        for (ym in months.keys()) {
            val m = months.getJSONObject(ym)
            add(Col.MONTHS, ym, mapOf("ym" to ym, "income" to m.getLong("income")))
            val extra = m.getJSONArray("extra")
            for (i in 0 until extra.length()) extra.getJSONObject(i).let { add(Col.EXTRA, "$ym-x$i", mapOf("ym" to ym, "amount" to it.getLong("amount"), "date" to it.getString("date"))) }
            val lines = m.getJSONArray("lines")
            for (i in 0 until lines.length()) {
                val l = lines.getJSONObject(i)
                add(Col.LINES, "$ym-${l.getString("id")}", mapOf(
                    "ym" to ym, "type" to l.getString("type"), "amount" to l.getLong("amount"),
                    "cat_id" to l.optString("catId").takeIf { !l.isNull("catId") },
                    "kind" to if (l.getBoolean("loan")) "loan" else null,
                    "paid" to l.getBoolean("paid"),
                    "paid_amt" to if (l.isNull("paidAmt")) null else l.getLong("paidAmt"),
                    "due" to if (l.isNull("due")) null else l.getLong("due"),
                    "goal_id" to l.optString("goalId").takeIf { !l.isNull("goalId") },
                    "position" to i.toLong(),
                ))
            }
        }
        val tx = st.getJSONArray("tx")
        for (i in 0 until tx.length()) tx.getJSONObject(i).let {
            add(Col.TX, it.getString("id"), mapOf("date" to it.getString("date"), "amount" to it.getLong("amount"), "cat_id" to it.getString("catId")))
        }
        val goals = st.getJSONArray("goals")
        for (i in 0 until goals.length()) {
            val g = goals.getJSONObject(i)
            add(Col.GOALS, g.getString("id"), mapOf("target" to g.getLong("target"), "start" to g.getLong("start"), "by_ym" to g.optString("by").takeIf { !g.isNull("by") }))
            val moves = g.getJSONArray("moves")
            for (j in 0 until moves.length()) add(Col.GOAL_MOVES, "${g.getString("id")}-m$j", mapOf("goal_id" to g.getString("id"), "amount" to moves.getJSONObject(j).getLong("amount")))
        }
        add(Col.SETTINGS, "start_day", mapOf("value" to st.getLong("startDay")))
        return Snapshot(data)
    }

    private fun near(what: String, expected: Double, actual: Double) =
        assertTrue("$what: expected $expected but was $actual", abs(expected - actual) <= 1e-6 * maxOf(1.0, abs(expected)))

    @Test
    fun everyWebAppScenarioGivesTheSameNumbersThroughTheApp() {
        val scenarios = golden.getJSONArray("scenarios")
        assertTrue(scenarios.length() >= 10)
        for (i in 0 until scenarios.length()) {
            val sc = scenarios.getJSONObject(i)
            val name = sc.getString("name")
            val core = MySalioCore(BudgetMapper.toBudget(recordsOf(sc.getJSONObject("state"))), sc.getString("today"))
            assertEquals(name, sc.getString("cur"), core.currentMonth)

            val months = sc.getJSONArray("months")
            for (j in 0 until months.length()) {
                val m = months.getJSONObject(j)
                val ym = m.getString("ym")
                val c = core.month(ym)
                val p = "$name $ym"
                assertEquals("$p hasPlan", m.getBoolean("hasPlan"), c.hasPlan)
                near("$p spendable", m.getDouble("spendable"), c.spendable.toDouble())
                near("$p dailyGuide", m.getDouble("dailyGuide"), c.dailyGuide)
                near("$p safeToday", m.getDouble("safeToday"), c.safeToday)
                near("$p unpaidFixed", m.getDouble("unpaidFixed"), c.unpaidFixed.toDouble())
                near("$p unallocated", m.getDouble("unallocated"), c.unallocated.toDouble())
                val cats = m.getJSONArray("cats")
                assertEquals("$p cats", cats.length(), c.cats.size)
                for (k in 0 until cats.length()) {
                    near("$p cat $k left", cats.getJSONObject(k).getDouble("left"), c.cats[k].left.toDouble())
                    near("$p cat $k carried", cats.getJSONObject(k).getDouble("carried"), c.cats[k].carried.toDouble())
                }
            }

            val f = sc.optJSONObject("forecast")
            val got = core.forecast()
            if (f == null) assertEquals("$name forecast", null, got)
            else if (f.getBoolean("early")) assertTrue("$name early", got is Forecast.TooEarly)
            else {
                val r = got as Forecast.Ready
                near("$name forecast end", f.getDouble("end"), r.end)
                assertEquals("$name forecast ok", f.getBoolean("ok"), r.ok)
            }

            val goals = sc.getJSONArray("goals")
            val budgetGoals = BudgetMapper.toBudget(recordsOf(sc.getJSONObject("state"))).goals.associateBy { it.id }
            for (k in 0 until goals.length()) {
                val g = goals.getJSONObject(k)
                val p = core.goalProgress(budgetGoals.getValue(g.getString("id")))
                near("$name goal ${g.getString("id")} saved", g.getDouble("saved"), p.saved.toDouble())
                assertEquals("$name goal ${g.getString("id")} state", g.getString("kind"), p.state.name)
            }
        }
    }

    @Test
    fun theDecemberTestDataShowsTheWebAppsHeadlineNumbers() {
        val sc = golden.getJSONArray("scenarios").getJSONObject(0)
        assertEquals("sample", sc.getString("name"))
        val core = MySalioCore(BudgetMapper.toBudget(recordsOf(sc.getJSONObject("state"))), "2026-12-13")
        val f = core.forecast() as Forecast.Ready
        assertEquals(-3908L, Math.round(f.end))
        assertTrue(!f.ok)
    }

    @Test
    fun deletedRecordsAndUnknownTypesAreLeftOut() {
        val s = Snapshot(mapOf(
            Col.MONTHS to mapOf("2026-12" to Rec("2026-12", 1, fields = mapOf("ym" to "2026-12", "income" to 1000L))),
            Col.TX to mapOf(
                "a" to Rec("a", 1, fields = mapOf("date" to "2026-12-02", "amount" to 100L, "cat_id" to "food")),
                "b" to Rec("b", 2, deleted = true),
            ),
            Col.LINES to mapOf("x" to Rec("x", 1, fields = mapOf("ym" to "2026-12", "type" to "mystery", "amount" to 5L))),
        ))
        val b = BudgetMapper.toBudget(s)
        assertEquals(listOf("a"), b.tx.map { it.id })
        assertTrue(b.months.getValue("2026-12").lines.isEmpty())
        assertEquals(1, b.startDay)
    }
}
