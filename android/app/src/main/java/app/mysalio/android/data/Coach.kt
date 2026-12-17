package app.mysalio.android.data

import app.mysalio.core.CategoryLimit
import app.mysalio.core.Dates
import app.mysalio.core.MySalioCore
import java.time.DayOfWeek
import java.time.LocalDate
import java.util.Locale
import kotlin.math.floor

/**
 * Money Coach (Premium): recommendations from how the person actually spends, said so they can act on them.
 * Each one says what was noticed (why), one thing to try, and, where it can be counted, what it frees up a month.
 * Things already going well are named too. Same rules and test numbers as the web app's data/coach.ts.
 */
object Coach {
    enum class Go { BUDGET, ADD, INSIGHTS }

    data class Tip(val id: String, val strength: Boolean, val title: String, val why: String, val action: String, val saving: Long?, val go: Go?)
    data class Result(val tips: List<Tip>, val dataDays: Int, val canFree: Long)
    class Names(val kes: (Double) -> String, val cat: (String) -> String, val date: (String) -> String)

    private const val MIN_DAYS = 14
    private fun r100(v: Double) = Insights.round(v / 100) * 100
    private fun f100(v: Double) = floor(v / 100).toLong() * 100
    private fun weekend(d: String) = LocalDate.parse(d).dayOfWeek.let { it == DayOfWeek.SATURDAY || it == DayOfWeek.SUNDAY }
    private fun add(d: String, n: Int) = Dates.addDays(d, n)
    private fun pct(v: Double) = Insights.round(v * 100)

    private class Done(val ym: String, val start: String, val end: String, val days: Int, val cats: List<CategoryLimit>)

    fun of(s: Snapshot, core: MySalioCore, today: String, n: Names): Result {
        val all = Insights.txOf(s).filter { it.date <= today }
        val cur = core.currentMonth
        val c = core.month(cur)
        val done = (1..3).map { Dates.ymAdd(cur, -it) }.map { ym ->
            Done(ym, core.calendar.ymStart(ym), core.calendar.ymEnd(ym), core.calendar.daysIn(ym), core.month(ym).cats)
        }
        val first = all.minOfOrNull { it.date }
        val from = if (first == null) today else maxOf(first, add(today, -55))
        val dataDays = if (first == null) 0 else Insights.daysBetween(from, today)
        val win = all.filter { it.date >= from }
        val tips = mutableListOf<Tip>()

        val last = all.maxOfOrNull { it.date }
        if (last != null && Insights.daysBetween(last, today) - 1 >= 3) tips += Tip("record", false,
            L("Record as you go", "Rekodi unapotumia"),
            L("Nothing recorded since ${n.date(last)}. Safe to spend is only as true as your records.",
                "Hakuna kilichorekodiwa tangu ${n.date(last)}. Salama kutumia ni sahihi kama rekodi zako tu."),
            L("Add each purchase when you pay: it takes a few seconds.", "Ongeza kila ununuzi unapolipa: inachukua sekunde chache."), null, Go.ADD)

        if (dataDays < MIN_DAYS) {
            tips += Tip("learning", false, L("Your coach is getting to know you", "Kocha wako anakufahamu"),
                L("Patterns show after two weeks of records. " + if (dataDays == 0) "Nothing is recorded yet." else "You have $dataDays ${if (dataDays == 1) "day" else "days"} so far.",
                    "Mienendo huonekana baada ya wiki mbili za rekodi. " + if (dataDays == 0) "Bado hakuna kilichorekodiwa." else "Una siku $dataDays hadi sasa."),
                L("Keep recording every purchase and your first recommendations appear here.", "Endelea kurekodi kila ununuzi na mapendekezo yako ya kwanza yataonekana hapa."), null, Go.ADD)
        } else {
            weekendTip(win, from, today, n)?.let { tips += it }
            smallBuys(win, dataDays, n)?.let { tips += it }
            paydayWeek(all, done)?.let { tips += it }
            tips += limits(done, n)
            noSpend(all, first!!, today)?.let { tips += it }
        }
        savings(c, n)?.let { tips += it }
        loans(s, cur, c.income + c.extra, n)?.let { tips += it }

        fun order(t: Tip) = when { t.id == "record" -> 0; t.id == "learning" -> 1; !t.strength -> 2; else -> 3 }
        val sorted = tips.sortedWith(compareBy<Tip> { order(it) }.thenByDescending { it.saving ?: 0L })
        return Result(sorted, dataDays, sorted.filter { !it.strength }.sumOf { it.saving ?: 0 })
    }

    private fun weekendTip(win: List<ITx>, from: String, today: String, n: Names): Tip? {
        var weDays = 0; var wdDays = 0
        var d = from
        while (d <= today) { if (weekend(d)) weDays++ else wdDays++; d = add(d, 1) }
        val we = win.filter { weekend(it.date) }.sumOf { it.amount }
        val wd = win.filter { !weekend(it.date) }.sumOf { it.amount }
        if (weDays < 2 || wdDays < 5) return null
        val weAvg = we.toDouble() / weDays; val wdAvg = wd.toDouble() / wdDays
        if (weAvg < 1.5 * wdAvg || weAvg - wdAvg < 100) return null
        val saving = r100((weAvg - wdAvg) / 2 * 8.67)
        return Tip("weekend", false, L("Weekends cost you more", "Wikendi zinakugharimu zaidi"),
            L("You spend about ${n.kes(weAvg)} a day on weekends, against ${n.kes(wdAvg)} on weekdays.",
                "Unatumia takriban ${n.kes(weAvg)} kwa siku wikendi, dhidi ya ${n.kes(wdAvg)} siku za kazi."),
            L("Decide on a weekend amount before Saturday. Meeting your weekdays halfway frees about ${n.kes(saving.toDouble())} a month.",
                "Amua kiasi cha wikendi kabla ya Jumamosi. Ukikaribia nusu ya siku za kazi, utaokoa takriban ${n.kes(saving.toDouble())} kwa mwezi."),
            saving, Go.INSIGHTS)
    }

    private fun smallBuys(win: List<ITx>, dataDays: Int, n: Names): Tip? {
        val small = win.filter { it.amount < 200 }
        val perMonth = small.sumOf { it.amount }.toDouble() / dataDays * 30.4
        if (small.size < 15 || perMonth < 1000) return null
        val top = small.groupBy { it.catId }.mapValues { (_, v) -> v.sumOf { it.amount } }.entries.sortedByDescending { it.value }.first().key
        val saving = r100(perMonth * 0.25)
        val weeks = Insights.round(dataDays / 7.0)
        val monthly = n.kes(r100(perMonth).toDouble())
        return Tip("small", false, L("Small buys add up", "Manunuzi madogo yanaongezeka"),
            L("${small.size} purchases under KES 200 in the last $weeks weeks: about $monthly a month, mostly ${n.cat(top)}.",
                "Manunuzi ${small.size} chini ya KES 200 katika wiki $weeks zilizopita: takriban $monthly kwa mwezi, mengi ni ${n.cat(top)}."),
            L("Skipping one in four frees about ${n.kes(saving.toDouble())} a month.", "Ukiacha moja kati ya manne, utaokoa takriban ${n.kes(saving.toDouble())} kwa mwezi."),
            saving, Go.INSIGHTS)
    }

    private fun paydayWeek(all: List<ITx>, done: List<Done>): Tip? {
        val ratios = mutableListOf<Double>()
        var months = 0
        for (m in done) {
            val tx = all.filter { it.date >= m.start && it.date <= m.end }
            if (tx.isEmpty() || m.days <= 7) continue
            months++
            val firstWeek = tx.filter { it.date <= add(m.start, 6) }.sumOf { it.amount }
            val rest = tx.sumOf { it.amount } - firstWeek
            val ratio = firstWeek / 7.0 / maxOf(1.0, rest.toDouble() / (m.days - 7))
            if (firstWeek >= 500 && ratio >= 1.6) ratios += ratio
        }
        if (ratios.size < 2) return null
        val x = String.format(Locale.US, "%.1f", ratios.average())
        return Tip("payday", false, L("Payday week runs hot", "Wiki ya mshahara inatumia sana"),
            L("In ${ratios.size} of your last $months months you spent $x× as much a day in the week after payday as in the rest of the month.",
                "Katika miezi ${ratios.size} kati ya $months iliyopita ulitumia mara $x zaidi kwa siku wiki baada ya mshahara kuliko mwezi uliobaki."),
            L("Give payday treats their own line in Budget, so the end of the month isn't short.", "Weka zawadi za mshahara kama mstari wake kwenye Bajeti, ili mwisho wa mwezi usipungukiwe."),
            null, Go.BUDGET)
    }

    private fun limits(done: List<Done>, n: Names): List<Tip> {
        val out = mutableListOf<Tip>()
        for (id in done.flatMap { m -> m.cats.map { it.catId } }.distinct()) {
            val rows = done.mapNotNull { m -> m.cats.firstOrNull { it.catId == id && it.limit > 0 } }
            if (rows.size < 2) continue
            val avgSpent = rows.sumOf { it.spent }.toDouble() / rows.size
            val avgLimit = rows.sumOf { it.limit }.toDouble() / rows.size
            val over = rows.filter { it.spent > it.limit }
            val name = n.cat(id)
            if (over.size >= 2) {
                val by = over.sumOf { it.spent - it.limit }.toDouble() / over.size
                out += Tip("over-$id", false, L("$name goes over most months", "$name inazidi karibu kila mwezi"),
                    L("Over its limit in ${over.size} of the last ${rows.size} months, by about ${n.kes(by)} each time.",
                        "Imezidi kikomo katika miezi ${over.size} kati ya ${rows.size} iliyopita, kwa takriban ${n.kes(by)} kila mara."),
                    L("A limit you can keep beats one you can't: set $name to ${n.kes(r100(avgSpent).toDouble())}, your usual, and trim a limit with room.",
                        "Kikomo unachoweza kufuata ni bora: weka $name kuwa ${n.kes(r100(avgSpent).toDouble())}, kiasi chako cha kawaida, na upunguze kikomo chenye nafasi."),
                    null, Go.BUDGET)
            } else if (rows.all { it.spent <= 0.7 * it.limit } && avgLimit - avgSpent >= 300) {
                val room = f100(avgLimit - avgSpent)
                val used = pct(avgSpent / avgLimit)
                out += Tip("room-$id", false, L("Room in $name", "Nafasi kwenye $name"),
                    L("You've used about $used% of its limit in each of the last ${rows.size} months.",
                        "Umetumia takriban $used% ya kikomo chake katika kila mwezi kati ya ${rows.size} iliyopita."),
                    L("Move ${n.kes(room.toDouble())} a month from it to savings.", "Hamisha ${n.kes(room.toDouble())} kwa mwezi kutoka humo kwenda akiba."),
                    room, Go.BUDGET)
            }
        }
        return out
    }

    private fun noSpend(all: List<ITx>, first: String, today: String): Tip? {
        val start = maxOf(first, add(today, -28))
        val end = add(today, -1)
        if (start > end) return null
        val total = Insights.daysBetween(start, end)
        if (total < 14) return null
        val spentOn = all.filter { it.date in start..end && it.amount > 0 }.map { it.date }.toSet().size
        val free = total - spentOn
        return if (free.toDouble() / total >= 0.25) Tip("nospend", true,
            L("$free no-spend days lately", "Siku $free bila matumizi hivi karibuni"),
            L("Out of the last $total days. Days with nothing spent are what give your budget room.",
                "Kati ya siku $total zilizopita. Siku bila matumizi ndizo zinazoipa bajeti yako nafasi."),
            L("Keep them coming.", "Endelea hivyo."), null, null)
        else Tip("nospend", false, L("Try a no-spend day each week", "Jaribu siku moja bila matumizi kila wiki"),
            L("You spent something on $spentOn of the last $total days.", "Ulitumia kitu katika siku $spentOn kati ya $total zilizopita."),
            L("Pick one day a week, plan around it, and see what it leaves you.", "Chagua siku moja kwa wiki, jipange, na uone inakuachia nini."), null, null)
    }

    private fun savings(c: app.mysalio.core.MonthSummary, n: Names): Tip? {
        val left = c.income + c.extra - c.fixedTotal
        if (!c.hasPlan || left <= 0) return null
        val tenth = r100(left * 0.1)
        val rate = c.saveTotal.toDouble() / left
        return if (rate >= 0.1) Tip("save", true, L("You pay yourself first", "Unajilipa kwanza"),
            L("${n.kes(c.saveTotal.toDouble())}, ${pct(rate)}% of what's left after bills, goes to savings before anything else.",
                "${n.kes(c.saveTotal.toDouble())}, ${pct(rate)}% ya kilichobaki baada ya bili, inaenda akiba kabla ya kitu kingine."),
            L("That habit is what builds a cushion. Keep it.", "Tabia hiyo ndiyo inayojenga akiba ya dharura. Iendeleze."), null, null)
        else Tip("save", false,
            if (c.saveTotal > 0) L("Nudge your savings up", "Ongeza akiba kidogo") else L("Pay yourself first", "Jilipe kwanza"),
            if (c.saveTotal > 0) L("${n.kes(c.saveTotal.toDouble())} goes to savings: ${pct(rate)}% of what's left after bills.", "${n.kes(c.saveTotal.toDouble())} inaenda akiba: ${pct(rate)}% ya kilichobaki baada ya bili.")
            else L("Nothing is set aside for savings this month.", "Hakuna kilichotengwa kwa akiba mwezi huu."),
            L("Set ${n.kes(tenth.toDouble())} aside first, a tenth of what's left after bills. It comes off before Safe to spend, so it's never spent by accident.",
                "Tenga ${n.kes(tenth.toDouble())} kwanza, sehemu ya kumi ya kilichobaki baada ya bili. Inatolewa kabla ya Salama kutumia, kwa hiyo haitumiki kwa bahati mbaya."),
            null, Go.BUDGET)
    }

    private fun loans(s: Snapshot, ym: String, income: Long, n: Names): Tip? {
        val total = BudgetMapper.linesOf(s, ym).filter { it.str("type") == "fixed" && it.str("kind") == "loan" }.sumOf { it.long("amount") ?: 0 }
        if (income <= 0 || total.toDouble() / income < 0.2) return null
        val share = pct(total.toDouble() / income)
        return Tip("loans", false, L("Loans take $share% of your income", "Mikopo inachukua $share% ya mapato yako"),
            L("${n.kes(total.toDouble())} this month goes to loans and contributions.", "${n.kes(total.toDouble())} mwezi huu inaenda kwa mikopo na michango."),
            L("Clear one before taking another, Fuliza included. Each one cleared is money back in your hands every month.",
                "Maliza mmoja kabla ya kuchukua mwingine, Fuliza pia. Kila mkopo unaomaliza ni pesa inayorudi mikononi mwako kila mwezi."),
            null, Go.BUDGET)
    }
}
