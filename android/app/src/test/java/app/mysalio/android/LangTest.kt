package app.mysalio.android

import app.mysalio.android.data.BudgetMapper
import app.mysalio.android.data.Col
import app.mysalio.android.data.Insights
import app.mysalio.android.data.L
import app.mysalio.android.data.Lang
import app.mysalio.android.data.Period
import app.mysalio.android.data.Rec
import app.mysalio.android.data.Snapshot
import app.mysalio.android.data.catLabel
import app.mysalio.android.data.days
import app.mysalio.android.data.methodLabel
import app.mysalio.android.data.purchases
import app.mysalio.android.ui.dayLabel
import app.mysalio.android.ui.monthLabel
import app.mysalio.android.ui.monthName
import app.mysalio.android.ui.monthStarts
import app.mysalio.android.ui.shortDate
import app.mysalio.core.MySalioCore
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** English stays the default; Kiswahili changes words, word order, dates and built-in category names, never the figures. */
class LangTest {
    @After
    fun backToEnglish() = Lang.set(false)

    @Test
    fun greetingFollowsTheTimeOfDay() {
        // Same as the web app's home.test.ts
        assertEquals("Good morning, Isaya", app.mysalio.android.ui.greeting(5, "Isaya"))
        assertEquals("Good morning, Isaya", app.mysalio.android.ui.greeting(11, "Isaya"))
        assertEquals("Good afternoon, Isaya", app.mysalio.android.ui.greeting(12, "Isaya"))
        assertEquals("Good evening, Isaya", app.mysalio.android.ui.greeting(17, " Isaya "))
        assertEquals("Good evening", app.mysalio.android.ui.greeting(23, null))
        Lang.set(true)
        assertEquals("Habari za asubuhi, Isaya", app.mysalio.android.ui.greeting(8, "Isaya"))
        assertEquals("Habari za mchana", app.mysalio.android.ui.greeting(14, null))
        assertEquals("Habari za jioni, Isaya", app.mysalio.android.ui.greeting(19, "Isaya"))
        assertEquals("Habari za usiku, Isaya", app.mysalio.android.ui.greeting(2, "Isaya"))
    }

    @Test
    fun englishByDefault() {
        assertEquals("Today", L("Today", "Leo"))
        assertEquals("3 days", days(3))
        assertEquals("1 purchase", purchases(1))
        assertEquals("December 2026", monthLabel("2026-12"))
    }

    @Test
    fun kiswahiliPutsTheNounFirst() {
        Lang.set(true)
        assertEquals("siku 3", days(3))
        assertEquals("ununuzi 1", purchases(1))
        assertEquals("manunuzi 17", purchases(17))
    }

    @Test
    fun kiswahiliDates() {
        Lang.set(true)
        assertEquals("Desemba 2026", monthLabel("2026-12"))
        assertEquals("Desemba", monthName("2026-12"))
        assertEquals("16 Des", shortDate("2026-12-16"))
        assertEquals("Leo", dayLabel("2026-12-16", "2026-12-16"))
        assertEquals("Jana", dayLabel("2026-12-15", "2026-12-16"))
        assertEquals("Mwezi unaanza tarehe 25", monthStarts(25))
        Lang.set(false)
        assertEquals("Month starts on the 25th", monthStarts(25))
    }

    @Test
    fun builtInCategoriesAndMethodsAreTranslatedUnlessRenamed() {
        Lang.set(true)
        assertEquals("Chakula", catLabel("food", "Food"))
        assertEquals("Vocha na data", catLabel("airtime", "Airtime & data"))
        assertEquals("Groceries", catLabel("food", "Groceries")) // renamed by the person: theirs stays
        assertEquals("Shule", catLabel("c-123", "Shule"))
        assertEquals("Taslimu", methodLabel("Cash"))
        assertEquals("M-Pesa", methodLabel("M-Pesa"))
        assertEquals("Wiki", Period.WEEK.label)
        Lang.set(false)
        assertEquals("Food", catLabel("food", "Food"))
        assertEquals("Cash", methodLabel("Cash"))
    }

    @Test
    fun monthSummaryInKiswahiliHasTheSameFigures() {
        val data = HashMap<String, MutableMap<String, Rec>>()
        fun add(col: String, id: String, vararg f: Pair<String, Any?>) {
            data.getOrPut(col) { LinkedHashMap() }[id] = Rec(id, 1, fields = mapOf(*f))
        }
        add(Col.CATEGORIES, "food", "name" to "Food", "position" to 0L)
        add(Col.MONTHS, "2026-12", "ym" to "2026-12", "income" to 30000L)
        add(Col.LINES, "food", "ym" to "2026-12", "type" to "spend", "cat_id" to "food", "amount" to 1000L, "position" to 0L)
        add(Col.TX, "a", "date" to "2026-12-02", "amount" to 1200L, "cat_id" to "food", "method" to "M-Pesa")
        val snap = Snapshot(data)
        val core = MySalioCore(BudgetMapper.toBudget(snap), "2026-12-16")
        fun findings() = Insights.monthFindings(
            core, "2026-12", snap, Insights.txOf(snap), { catLabel(it, snap.get(Col.CATEGORIES, it)?.str("name")) }, ::monthName, ::shortDate,
            { "KES ${Insights.round(it)}" },
        )
        val en = findings()
        Lang.set(true)
        val sw = findings()
        assertEquals(en.size, sw.size)
        assertEquals(en.map { it.tone }, sw.map { it.tone })
        assertEquals("Food is KES 200 over its limit", en[0].title)
        assertEquals("Chakula imezidi kikomo kwa KES 200", sw[0].title)
        assertTrue(sw[0].detail, sw[0].detail.endsWith("subiri hadi Januari."))
    }
}
