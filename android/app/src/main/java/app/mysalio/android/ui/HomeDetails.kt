package app.mysalio.android.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.mysalio.android.data.BudgetMapper
import app.mysalio.android.data.Col
import app.mysalio.android.data.L
import app.mysalio.android.data.Rec
import app.mysalio.android.data.Snapshot
import app.mysalio.android.data.Store
import app.mysalio.android.data.catLabel
import app.mysalio.android.data.days
import app.mysalio.android.data.methodLabel
import app.mysalio.android.data.purchases
import app.mysalio.core.Dates
import app.mysalio.core.MonthSummary
import app.mysalio.core.MySalioCore
import app.mysalio.core.Tx

/**
 * The views that open from Home, as in the one-file app: how Safe to spend is worked out, Spendable left,
 * Reserved, every spending limit, unplanned spending, one category, and a bill.
 */
@Composable
fun HomeDetail(
    sheet: HomeSheet?, snap: Snapshot, store: Store, core: MySalioCore, today: String, notify: Notify,
    open: (HomeSheet?) -> Unit, onAdd: (String?) -> Unit, onEditTx: (Rec) -> Unit, onBudget: () -> Unit,
) {
    if (sheet == null) return
    val ym = core.currentMonth
    val c = core.month(ym)
    val close = { open(null) }
    val ctx = Ctx(snap, c, today, onEditTx, core)
    when (sheet) {
        HomeSheet.Safe -> SafeSheet(ctx, close) { onAdd(null) }
        HomeSheet.Month -> MonthSheet(ctx, close)
        HomeSheet.Spendable -> SpendableSheet(ctx, close) { open(HomeSheet.Cat(it)) }
        HomeSheet.Reserved -> ReservedSheet(ctx, close, onBill = { open(HomeSheet.Bill(it)) }, onBudget = onBudget)
        HomeSheet.Limits -> Sheet(L("Spending limits", "Vikomo vya matumizi"), close) {
            Muted(L("${kes(c.spent - c.unplanned)} spent of ${kes(c.limitTotal)} across ${c.cats.size} limits.", "${kes(c.spent - c.unplanned)} kati ya ${kes(c.limitTotal)} kwa vikomo ${c.cats.size}."))
            SectionCard(pad = false) {
                c.cats.sortedByDescending { it.pct }.forEachIndexed { i, x ->
                    if (i > 0) HorizontalDivider(color = P.line)
                    LimitRow(snap, x, Dates.ymAdd(ym, -1)) { open(HomeSheet.Cat(x.catId)) }
                }
            }
            OutlinedButton(onClick = onBudget, Modifier.fillMaxWidth()) { Text(L("Change limits in Budget", "Badilisha vikomo kwenye Bajeti")) }
        }
        HomeSheet.Unplanned -> UnplannedSheet(ctx, close, onCat = { open(HomeSheet.Cat(it)) }, onBudget = onBudget)
        is HomeSheet.Cat -> CatSheet(ctx, sheet.id, close) { onAdd(sheet.id) }
        is HomeSheet.Bill -> {
            val b = snap.get(Col.LINES, sheet.id)
            if (b == null) close()
            else BillSheet(store, b, ym, bills = BudgetMapper.linesOf(snap, ym).filter { it.str("type") == "fixed" }, notify,
                onOpen = { open(HomeSheet.Bill(it)) }, onEdit = onBudget, onDismiss = close)
        }
    }
}

private class Ctx(val snap: Snapshot, val c: MonthSummary, val today: String, val onEditTx: (Rec) -> Unit, val core: MySalioCore) {
    fun catName(id: String) = catLabel(id, snap.get(Col.CATEGORIES, id)?.str("name"))
    fun catIcon(id: String) = snap.get(Col.CATEGORIES, id)?.str("icon") ?: "•"
    fun cat(id: String) = snap.get(Col.CATEGORIES, id)
}

@Composable
private fun Big(text: String, neg: Boolean = false) =
    Text(text, style = BigMoney, color = if (neg) P.redInk else MaterialTheme.colorScheme.onSurface)

@Composable
private fun Calc(rows: List<Triple<String, String, Boolean>>) {
    SectionCard {
        for ((k, v, total) in rows) {
            if (total) HorizontalDivider(color = P.line)
            Row(Modifier.fillMaxWidth()) {
                Text(k, Modifier.weight(1f), color = if (total) MaterialTheme.colorScheme.onSurface else P.muted, fontWeight = if (total) FontWeight.Bold else FontWeight.Normal)
                Text(v, fontWeight = if (total) FontWeight.Bold else FontWeight.Medium)
            }
        }
    }
}

private fun row(k: String, v: String, total: Boolean = false) = Triple(k, v, total)
private fun minus(v: Long) = "− " + kes(v)
private fun signed(v: Long) = if (v < 0) "− " + kes(-v) else kes(v)

/** A purchase: category icon, what it was, when and how; tap to edit. */
@Composable
private fun TxLine(ctx: Ctx, t: Tx, showCat: Boolean = true) {
    val rec = ctx.snap.get(Col.TX, t.id)
    Row(
        Modifier.fillMaxWidth().clickable(enabled = rec != null) { rec?.let(ctx.onEditTx) }.padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CatBadge(ctx.cat(t.catId))
        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
            Text(rec?.str("note") ?: ctx.catName(t.catId), fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(listOfNotNull(if (showCat && rec?.str("note") != null) ctx.catName(t.catId) else null, dayLabel(t.date, ctx.today), methodLabel(rec?.str("method"))).joinToString(" · "),
                color = P.muted, style = MaterialTheme.typography.bodySmall)
        }
        Text(kes(t.amount), fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun TxList(ctx: Ctx, list: List<Tx>, empty: String, showCat: Boolean = true) {
    if (list.isEmpty()) { Muted(empty); return }
    SectionCard(pad = false) {
        list.forEachIndexed { i, t ->
            if (i > 0) HorizontalDivider(color = P.line)
            TxLine(ctx, t, showCat)
        }
    }
}

private fun newest(list: List<Tx>) = list.sortedWith(compareByDescending<Tx> { it.date }.thenByDescending { it.id })

/* ---------- Safe to spend today ---------- */
@Composable
private fun SafeSheet(ctx: Ctx, close: () -> Unit, onAdd: () -> Unit) {
    val c = ctx.c
    val monthOver = c.spendable < 0
    val safe = roundKes(c.safeToday)
    val neg = monthOver || safe < 0
    Sheet(L("Safe to spend today", "Salama kutumia leo"), close) {
        SectionCard {
            Big(when {
                monthOver -> L("${kes(-c.spendable)} over this month", "${kes(-c.spendable)} zaidi mwezi huu")
                safe < 0 -> L("${kes(-safe)} over", "${kes(-safe)} zaidi")
                else -> kes(safe)
            }, neg)
            Muted(when {
                monthOver -> L("You've spent more than your income allows after bills and savings, so there's nothing safe to spend for the rest of ${monthName(c.ym)}. Pause spending, or lower a savings line or bill in Budget.",
                    "Umetumia zaidi ya mapato yanavyoruhusu baada ya bili na akiba, kwa hiyo hakuna salama kutumia hadi mwisho wa ${monthName(c.ym)}. Simamisha matumizi, au punguza akiba au bili kwenye Bajeti.")
                neg -> L("You've spent more today than your daily guide of ${kes(c.dailyGuide)}. Tomorrow's guide will be a little lower to make up for it.",
                    "Umetumia leo zaidi ya mwongozo wako wa ${kes(c.dailyGuide)}. Mwongozo wa kesho utakuwa chini kidogo kufidia.")
                else -> L("You can spend this today and still stay on track for the rest of ${monthLabel(c.ym)}.", "Unaweza kutumia hiki leo na bado ukabaki kwenye mpango hadi mwisho wa ${monthLabel(c.ym)}.")
            })
        }
        SecHead(L("How it's worked out", "Jinsi inavyohesabiwa"))
        Calc(listOfNotNull(
            row(L("Income", "Mapato"), kes(c.income)),
            // Lines that are zero are left out so the sum is quicker to follow
            if (c.paidFixed > 0) row(L("Bills paid", "Bili zilizolipwa"), minus(c.paidFixed)) else null,
            if (c.unpaidFixed > 0) row(L("Bills not paid yet", "Bili ambazo hazijalipwa"), minus(c.unpaidFixed)) else null,
            if (c.saveTotal > 0) row(L("Savings", "Akiba"), minus(c.saveTotal)) else null,
            if (c.spent - c.spentToday > 0) row(L("Spent before today", "Ulichotumia kabla ya leo"), minus(c.spent - c.spentToday)) else null,
            row(L("Spendable at start of today", "Cha kutumia leo asubuhi"), signed(c.spendable + c.spentToday), true),
            row(L("÷ ${days(c.daysLeft)} left, including today", "÷ ${days(c.daysLeft)} zilizobaki, pamoja na leo"), L("${kes(c.dailyGuide)} a day", "${kes(c.dailyGuide)} kwa siku")),
            if (c.spentToday > 0) row(L("Spent today", "Umetumia leo"), minus(c.spentToday)) else null,
            // Same wording as the headline: once over, a positive amount "over", never a minus sign
            if (safe < 0) row(L("Over today's guide by", "Umezidi mwongozo wa leo kwa"), kes(-safe), true)
            else row(L("Safe to spend today", "Salama kutumia leo"), kes(safe), true),
        ))
        WeekChart(ctx)
        val todays = newest(c.tx.filter { it.date == ctx.today })
        SecHead(L("Today", "Leo"), "${todays.size} · ${kes(c.spentToday)}")
        TxList(ctx, todays, L("Nothing spent yet today.", "Bado hujatumia chochote leo."))
        Button(onClick = onAdd, Modifier.fillMaxWidth().height(52.dp)) { Text(L("Add spending", "Ongeza matumizi")) }
    }
}

/* ---------- Spendable left ---------- */
@Composable
private fun SpendableSheet(ctx: Ctx, close: () -> Unit, onCat: (String) -> Unit) {
    val c = ctx.c
    val neg = c.spendable < 0
    val inLimits = c.cats.sumOf { maxOf(0L, it.left) }
    val free = c.spendable - inLimits
    Sheet(L("Spendable left", "Kilichobaki kutumia"), close) {
        SectionCard {
            Big(signed(c.spendable), neg)
            Muted(if (neg) L("You've spent more than your income allows after bills and savings. Cut back or move money from savings.", "Umetumia zaidi ya mapato yanavyoruhusu baada ya bili na akiba. Punguza matumizi au tumia akiba.")
            else L("Money you can still spend in ${monthLabel(c.ym)} after bills and savings. Today started with ${kes(c.spendable + c.spentToday)}; shared over the ${days(c.daysLeft)} left, that's ${kes(c.dailyGuide)} a day.",
                "Pesa unayoweza bado kutumia ${monthLabel(c.ym)} baada ya bili na akiba. Leo ilianza na ${kes(c.spendable + c.spentToday)}; ukigawa kwa siku ${c.daysLeft} zilizobaki, ni ${kes(c.dailyGuide)} kwa siku."))
        }
        SecHead(L("How it's worked out", "Jinsi inavyohesabiwa"))
        Calc(listOfNotNull(
            row(L("Income", "Mapato"), kes(c.income)),
            row(L("Bills (paid and unpaid)", "Bili (zilizolipwa na zisizolipwa)"), minus(c.billsTotal)),
            if (c.loanTotal > 0) row(L("Loans & contributions", "Mikopo na michango"), minus(c.loanTotal)) else null,
            row(L("Savings", "Akiba"), minus(c.saveTotal)),
            row(L("Spent so far", "Umetumia hadi sasa"), minus(c.spent)),
            row(L("Spendable left", "Kilichobaki kutumia"), signed(c.spendable), true),
        ))
        if (!neg) {
            SecHead(L("What's left is for", "Kilichobaki ni cha"))
            SectionCard {
                val pLim = if (c.spendable > 0) (inLimits.toFloat() / c.spendable).coerceIn(0f, 1f) else 0f
                Bar(pLim, P.ok, P.muted.copy(alpha = 0.35f), 10)
                AmountRow(L("Left within your category limits", "Kilichobaki ndani ya vikomo"), kes(inLimits))
                AmountRow(if (free >= 0) L("Not in any limit (buffer)", "Nje ya vikomo (akiba ya dharura)") else L("Limits go beyond what's left", "Vikomo vinazidi kilichobaki"), signed(free))
                Muted(if (free >= 0) L("The buffer covers unplanned spending and anything over a limit.", "Akiba hii inagharamia matumizi bila mpango na chochote kinachozidi kikomo.")
                else L("Your remaining limits add up to more than you have left, so not every limit can be fully used.", "Vikomo vilivyobaki vinazidi pesa uliyonayo, kwa hiyo si kila kikomo kinaweza kutumika kikamilifu."))
            }
        }
        val top = c.byCat.entries.sortedByDescending { it.value }
        if (top.isNotEmpty()) {
            SecHead(L("Spent so far", "Umetumia hadi sasa"), kes(c.spent))
            SectionCard(pad = false) {
                top.forEachIndexed { i, (id, v) ->
                    if (i > 0) HorizontalDivider(color = P.line)
                    Row(Modifier.fillMaxWidth().clickable { onCat(id) }.padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                        CatBadge(ctx.cat(id))
                        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                            Text(ctx.catName(id), fontWeight = FontWeight.SemiBold)
                            val pct = if (c.spent > 0) (v * 100 / c.spent) else 0
                            Text(L("$pct% of spending", "$pct% ya matumizi") + if (c.cats.none { it.catId == id }) L(" · unplanned", " · bila mpango") else "",
                                color = P.muted, style = MaterialTheme.typography.bodySmall)
                        }
                        Text(kes(v), fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}

/* ---------- Reserved ---------- */
@Composable
private fun ReservedSheet(ctx: Ctx, close: () -> Unit, onBill: (String) -> Unit, onBudget: () -> Unit) {
    val c = ctx.c
    val lines = BudgetMapper.linesOf(ctx.snap, c.ym)
    val fixed = lines.filter { it.str("type") == "fixed" }
    val unpaid = fixed.filter { !it.bool("paid") }
    val paid = fixed.filter { it.bool("paid") }
    val saves = lines.filter { it.str("type") == "save" }
    Sheet(L("Reserved", "Kilichotengwa"), close) {
        SectionCard {
            Big(kes(c.unpaidFixed + c.saveTotal))
            Muted(L("Money set aside for bills and loans you haven't paid yet and for savings. It's already taken out of your spendable money, so you don't spend it by accident.",
                "Pesa iliyotengwa kwa bili na mikopo ambayo bado hujalipa, na kwa akiba. Tayari imetolewa kwenye pesa ya kutumia, ili usiitumie kwa bahati mbaya."))
        }
        @Composable
        fun group(title: String, total: Long, list: List<Rec>, empty: String) {
            SecHead(title, kes(total))
            if (list.isEmpty()) { Muted(empty); return }
            SectionCard(pad = false) {
                byDue(list).forEachIndexed { i, b ->
                    if (i > 0) HorizontalDivider(color = P.line)
                    val due = dueText(b, ctx.today)
                    Row(Modifier.fillMaxWidth().clickable { onBill(b.id) }.padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(b.str("name") ?: "", fontWeight = FontWeight.SemiBold)
                            Text(listOfNotNull(if (app.mysalio.android.data.BillPay.isPart(b)) billStatus(b) else null, due?.first ?: if (!app.mysalio.android.data.BillPay.isPart(b)) L("Not paid yet", "Bado haijalipwa") else null).joinToString(" · "),
                                color = if (due?.second == true) P.redInk else P.muted, style = MaterialTheme.typography.bodySmall)
                        }
                        Text(kes((b.long("amount") ?: 0) - (b.long("paid_amt") ?: 0)), fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
        val loans = fixed.filter { it.str("kind") == "loan" }
        group(L("Bills not paid yet", "Bili ambazo hazijalipwa"), c.unpaidBills, unpaid.filter { it.str("kind") != "loan" }, L("Every bill is paid for ${monthLabel(c.ym)}.", "Bili zote zimelipwa kwa ${monthLabel(c.ym)}."))
        if (loans.isNotEmpty()) group(L("Loans & contributions not paid yet", "Mikopo na michango ambayo haijalipwa"), c.unpaidLoans, unpaid.filter { it.str("kind") == "loan" }, L("All paid for this month.", "Yote yamelipwa mwezi huu."))
        SecHead(L("Savings", "Akiba"), kes(c.saveTotal))
        if (saves.isEmpty()) Muted(L("No savings set for ${monthLabel(c.ym)}. Add one on the Budget screen.", "Hakuna akiba iliyowekwa ${monthLabel(c.ym)}. Ongeza kwenye Bajeti."))
        else SectionCard { for (s in saves) AmountRow(s.str("name") ?: L("Savings", "Akiba"), kes(s.long("amount") ?: 0)) }
        if (paid.isNotEmpty()) Muted(L("${paid.size} already paid (${kes(c.paidFixed)}). Paid bills are no longer reserved; they've left your money.",
            "${paid.size} zimeshalipwa (${kes(c.paidFixed)}). Bili zilizolipwa hazitengwi tena; pesa hiyo imeshatoka."))
        OutlinedButton(onClick = onBudget, Modifier.fillMaxWidth()) { Text(L("Edit bills and savings in Budget", "Badilisha bili na akiba kwenye Bajeti")) }
    }
}

/* ---------- Unplanned ---------- */
@Composable
private fun UnplannedSheet(ctx: Ctx, close: () -> Unit, onCat: (String) -> Unit, onBudget: () -> Unit) {
    val c = ctx.c
    val ids = c.byCat.keys.filter { id -> c.cats.none { it.catId == id } }
    val list = newest(c.tx.filter { it.catId in ids })
    Sheet(L("Unplanned spending", "Matumizi bila mpango"), close) {
        SectionCard {
            Big(kes(c.unplanned))
            Muted(L("Spent on categories with no limit this month. It still comes out of Safe to spend; a limit makes it part of the plan.",
                "Imetumika kwenye kategoria zisizo na kikomo mwezi huu. Bado inatoka kwenye Salama kutumia; kikomo kinaifanya iwe sehemu ya mpango."))
        }
        SectionCard(pad = false) {
            ids.sortedByDescending { c.byCat[it] }.forEachIndexed { i, id ->
                if (i > 0) HorizontalDivider(color = P.line)
                Row(Modifier.fillMaxWidth().clickable { onCat(id) }.padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Badge(ctx.catIcon(id), P.unplInk, P.unpl)
                    Text(ctx.catName(id), Modifier.weight(1f).padding(horizontal = 12.dp), fontWeight = FontWeight.SemiBold)
                    Text(kes(c.byCat[id] ?: 0), fontWeight = FontWeight.SemiBold)
                }
            }
        }
        SecHead(L("Purchases", "Manunuzi"), purchases(list.size))
        TxList(ctx, list, "")
        OutlinedButton(onClick = onBudget, Modifier.fillMaxWidth()) { Text(L("Set limits in Budget", "Weka vikomo kwenye Bajeti")) }
    }
}

/* ---------- One category ---------- */
@Composable
private fun CatSheet(ctx: Ctx, catId: String, close: () -> Unit, onAdd: () -> Unit) {
    val c = ctx.c
    val x = c.cats.firstOrNull { it.catId == catId }
    val list = newest(c.tx.filter { it.catId == catId })
    val spent = list.sumOf { it.amount }
    val name = ctx.catName(catId)
    Sheet("${ctx.catIcon(catId)} $name", close) {
        if (x != null) {
            val over = x.pct > 100
            val perDay = if (c.daysLeft > 0 && x.left > 0) x.left / c.daysLeft else 0
            SectionCard {
                Row(verticalAlignment = Alignment.Bottom) {
                    Big(if (over) L("${kes(-x.left)} over", "${kes(-x.left)} zaidi") else L("${kes(x.left)} left", "${kes(x.left)} imebaki"), over)
                    Text(L("  ${x.pct.toInt()}% used", "  ${x.pct.toInt()}% imetumika"), color = P.muted, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(bottom = 6.dp))
                }
                Bar((x.pct / 100).toFloat().coerceIn(0f, 1f), toneColor(x.tone), P.track, 10)
                Row(Modifier.padding(top = 4.dp)) {
                    Stat(L("Spent", "Umetumia"), kes(x.spent), Modifier.weight(1f))
                    Stat(L("Limit", "Kikomo"), kes(x.limit), Modifier.weight(1f))
                    Stat(L("Top purchase", "Kubwa zaidi"), list.maxOfOrNull { it.amount }?.let(::kes) ?: "–", Modifier.weight(1f))
                }
                if (x.carried > 0) Muted(L("Includes ${kes(x.carried)} carried from ${monthName(Dates.ymAdd(c.ym, -1))}.", "Pamoja na ${kes(x.carried)} kutoka ${monthName(Dates.ymAdd(c.ym, -1))}."))
                Note(if (over) L("Two ways forward: raise the limit in Budget, or hold off until ${monthName(Dates.ymAdd(c.ym, 1))}.", "Njia mbili: ongeza kikomo kwenye Bajeti, au subiri hadi ${monthName(Dates.ymAdd(c.ym, 1))}.")
                else if (perDay > 0) L("You can spend about ${kes(perDay)} a day on ${name.lowercase()} for the ${days(c.daysLeft)} left.", "Unaweza kutumia takriban ${kes(perDay)} kwa siku kwa ${name.lowercase()} kwa siku ${c.daysLeft} zilizobaki.")
                else null)
            }
        } else {
            SectionCard {
                Big(L("${kes(spent)} spent", "${kes(spent)} imetumika"))
                Muted(L("No limit this month, so this spending counts as unplanned.", "Hakuna kikomo mwezi huu, kwa hiyo matumizi haya ni bila mpango."))
            }
        }
        SecHead(L("Purchases", "Manunuzi"), "${purchases(list.size)} · ${kes(spent)}")
        TxList(ctx, list, L("Nothing spent on ${name.lowercase()} in ${monthLabel(c.ym)} yet.", "Bado hakuna matumizi ya ${name.lowercase()} ${monthLabel(c.ym)}."), showCat = false)
        Button(onClick = onAdd, Modifier.fillMaxWidth().height(52.dp)) { Text(L("Add ${name.lowercase()} spending", "Ongeza matumizi ya ${name.lowercase()}")) }
    }
}

@Composable
private fun Stat(k: String, v: String, modifier: Modifier) {
    Column(modifier) {
        Text(k, color = P.muted, style = MaterialTheme.typography.bodySmall)
        Text(v, fontWeight = FontWeight.Bold)
    }
}

/** Short amounts for tight spots (calendar cells, chart labels): 950 · 1.3k · 45k · 1.2M. */
fun shortAmt(v: Long): String = when {
    v >= 10_000_000 -> "${v / 1_000_000}M"
    v >= 1_000_000 -> String.format(java.util.Locale.UK, "%.1fM", v / 1_000_000.0).replace(".0M", "M")
    v >= 10_000 -> "${v / 1000}k"
    v >= 1_000 -> String.format(java.util.Locale.UK, "%.1fk", v / 1000.0).replace(".0k", "k")
    else -> v.toString()
}


/* ---------- This week (in Safe to spend): each day against that day's guide ---------- */
@Composable
private fun WeekChart(ctx: Ctx) {
    val w = app.mysalio.android.data.Reviews.week(ctx.core, app.mysalio.android.data.Reviews.weekStart(ctx.today))
    val week = w.days.map { it to (it.date > ctx.today) }
    fun over(d: app.mysalio.android.data.Reviews.Day, fut: Boolean) = !fut && d.guide > 0 && d.spent > d.guide
    val max = maxOf(1.0, week.maxOf { (d, fut) -> if (fut) 0.0 else maxOf(d.spent.toDouble(), d.guide) })
    val overN = week.count { (d, fut) -> over(d, fut) }
    val h = 78f
    SecHead(L("This week", "Wiki hii"), L("Today's guide ${kes(ctx.c.dailyGuide)}", "Mwongozo wa leo ${kes(ctx.c.dailyGuide)}"))
    SectionCard {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.Bottom) {
            for ((d, fut) in week) {
                val isOver = over(d, fut)
                val today = d.date == ctx.today
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(if (fut) "" else if (d.spent > 0) shortAmt(d.spent) else "0", style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold, color = if (isOver) P.redInk else MaterialTheme.colorScheme.onSurface, maxLines = 1)
                    androidx.compose.foundation.layout.Box(Modifier.fillMaxWidth().height((h + 4).dp), contentAlignment = Alignment.BottomCenter) {
                        if (!fut) {
                            // The bar's track reaches the day's guide or its spending, whichever is higher
                            val trackH = (maxOf(d.spent.toDouble(), d.guide) / max * h).toFloat() + 4f
                            // Faint, so a day with no spending never reads as a bar
                            androidx.compose.foundation.layout.Box(Modifier.fillMaxWidth().height(trackH.dp).background(P.track.copy(alpha = 0.45f), MaterialTheme.shapes.small))
                            val barH = (d.spent / max * h).toFloat() * growTo(1f, delayMs = 60 * week.indexOfFirst { it.first.date == d.date })
                            if (barH > 0) androidx.compose.foundation.layout.Box(Modifier.fillMaxWidth().height(barH.dp).background(if (isOver) P.red else P.ok, MaterialTheme.shapes.small))
                            if (d.guide > 0) androidx.compose.foundation.layout.Box(
                                Modifier.fillMaxWidth().padding(bottom = (d.guide / max * h).toFloat().dp).height(2.dp).background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)))
                        }
                    }
                    Text(if (today) L("Today", "Leo") else weekdayShort(d.date), style = MaterialTheme.typography.labelSmall, maxLines = 1,
                        color = if (today) MaterialTheme.colorScheme.onSurface else P.muted, fontWeight = if (today) FontWeight.Bold else FontWeight.Normal)
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Key(P.ok, L("Within guide", "Ndani ya mwongozo"))
            Key(P.red, L("Over", "Zaidi"))
            Key(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f), L("That day's guide", "Mwongozo wa siku"), line = true)
        }
        Muted((if (overN > 0) L("${days(overN)} over the guide so far this week. ", "Siku $overN zimezidi mwongozo wiki hii. ")
            else L("Every day within its guide so far this week. ", "Kila siku iko ndani ya mwongozo wiki hii. ")) +
            L("The guide is what was left that morning, shared over the days remaining: the same number Home shows as \"a day\". It drops after a heavy day and rises after a light one.",
                "Mwongozo ni kilichobaki asubuhi hiyo, kikigawanywa kwa siku zilizobaki: namba ile ile Nyumbani inaonyesha kama \"kwa siku\". Hushuka baada ya siku nzito na kupanda baada ya siku nyepesi."))
    }
}

@Composable
private fun Key(color: Color, text: String, line: Boolean = false) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        androidx.compose.foundation.layout.Box(Modifier.size(width = 12.dp, height = if (line) 2.dp else 10.dp).background(color, MaterialTheme.shapes.extraSmall))
        Text(text, Modifier.padding(start = 6.dp), color = P.muted, style = MaterialTheme.typography.labelSmall)
    }
}

/* ---------- Month calendar (opens from Home's dates) ---------- */
@Composable
private fun MonthSheet(ctx: Ctx, close: () -> Unit) {
    val c = ctx.c
    val cal = ctx.core.calendar
    val start = java.time.LocalDate.parse(cal.ymStart(c.ym))
    val end = java.time.LocalDate.parse(cal.ymEnd(c.ym))
    val total = java.time.temporal.ChronoUnit.DAYS.between(start, end).toInt() + 1
    val dayN = java.time.temporal.ChronoUnit.DAYS.between(start, java.time.LocalDate.parse(ctx.today)).toInt() + 1
    val byDay = c.tx.groupBy { it.date }.mapValues { (_, v) -> v.sumOf { it.amount } }
    val g = app.mysalio.android.data.Reviews.guides(ctx.core, c.ym)
    fun overOn(d: String) = c.hasPlan && (byDay[d] ?: 0) > (g[d] ?: 0.0)
    val avg = maxOf(0L, c.income - c.fixedTotal - c.saveTotal) / total
    var sel by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf(ctx.today) }
    val overDays = byDay.keys.count(::overOn)
    Sheet(monthLabel(c.ym), close) {
        if (cal.startDay != 1) Muted(L("${shortDate(start.toString())} – ${shortDate(end.toString())} · payday to payday", "${shortDate(start.toString())} – ${shortDate(end.toString())} · mshahara hadi mshahara"))
        SectionCard {
            Row(verticalAlignment = Alignment.Bottom) {
                Text(L("Day $dayN of $total", "Siku $dayN kati ya $total"), style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                Muted(L("${days(c.daysLeft)} left", "${days(c.daysLeft)} zimebaki"))
            }
            Bar(dayN.toFloat() / total, P.ok, P.track, 10)
            Row(Modifier.padding(top = 4.dp)) {
                Stat(L("Spent", "Umetumia"), kes(c.spent), Modifier.weight(1f))
                Stat(L("Spent a day", "Kwa siku"), kes(if (dayN > 0) c.spent / dayN else 0), Modifier.weight(1f))
                Stat(L("Today's guide", "Mwongozo wa leo"), kes(c.dailyGuide), Modifier.weight(1f))
            }
        }
        SecHead(L("Daily spending", "Matumizi ya kila siku"), L("${days(overDays)} over the guide", "siku $overDays zimezidi mwongozo"))
        SectionCard {
            val wd = (0..6).map(::weekdayShort)
            Row(Modifier.fillMaxWidth()) { for (x in wd) Text(x, Modifier.weight(1f), color = P.muted, style = MaterialTheme.typography.labelSmall, textAlign = androidx.compose.ui.text.style.TextAlign.Center) }
            val lead = start.dayOfWeek.value - 1 // Monday first
            val cells = List(lead) { null } + List(total) { start.plusDays(it.toLong()).toString() }
            for (week in cells.chunked(7)) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                for (i in 0 until 7) {
                    val d = week.getOrNull(i)
                    if (d == null) { androidx.compose.foundation.layout.Spacer(Modifier.weight(1f)); continue }
                    val fut = d > ctx.today
                    val v = byDay[d] ?: 0
                    val hi = !fut && overOn(d)
                    val bg = when { fut -> Color.Transparent; hi -> P.redSoft; v > 0 -> P.okSoft; else -> P.chip }
                    val border = if (d == sel) MaterialTheme.colorScheme.onSurface else if (d == ctx.today) P.accent else Color.Transparent
                    Column(
                        Modifier.weight(1f).padding(vertical = 2.dp).clip(MaterialTheme.shapes.small).background(bg)
                            .border(if (d == sel || d == ctx.today) 2.dp else 0.dp, border, MaterialTheme.shapes.small)
                            .choice(d == sel, enabled = !fut, tab = true) { sel = d }
                            // "5 Dec: KES 1,200, over the guide" in place of "5, ▲1.2k"
                            .says(shortDate(d) + when {
                                fut -> ""
                                v > 0 -> L(": ${kes(v)}", ": ${kes(v)}") + if (hi) L(", over the guide", ", juu ya mwongozo") else ""
                                else -> L(": nothing spent", ": hakuna matumizi")
                            })
                            .padding(vertical = 6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(d.substring(8).trimStart('0'), fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodySmall,
                            color = if (fut) P.muted else MaterialTheme.colorScheme.onSurface)
                        // Over days get a ▲ as well as red, so the difference doesn't rely on colour alone
                        Text(if (fut) " " else if (v > 0) (if (hi) "▲" else "") + shortAmt(v) else "–", style = MaterialTheme.typography.labelSmall, maxLines = 1,
                            color = if (hi) P.redInk else if (v > 0) P.okInk else P.muted)
                    }
                }
            }
            Muted(L("Green: within that day's guide · Red ▲: over. Tap a day to see it.", "Kijani: ndani ya mwongozo wa siku · Nyekundu ▲: zaidi. Gusa siku kuiona."))
            Muted(L("Each morning the money left for spending is shared over the days remaining: that's the day's guide. Day 1's guide is your budget shared evenly (${kes(avg)}).",
                "Kila asubuhi pesa iliyobaki kwa matumizi hugawanywa kwa siku zilizobaki: huo ndio mwongozo wa siku. Mwongozo wa siku ya 1 ni bajeti yako ikigawanywa sawa (${kes(avg)})."))
        }
        val list = newest(c.tx.filter { it.date == sel })
        SecHead(dayLabel(sel, ctx.today), "${purchases(list.size)} · ${kes(list.sumOf { it.amount })}")
        TxList(ctx, list, L("Nothing spent this day.", "Hakuna matumizi siku hii."))
        val noSpend = maxOf(0, dayN - byDay.size)
        Muted(L("${days(byDay.size)} with spending so far", "Siku ${byDay.size} zenye matumizi hadi sasa") +
            if (noSpend > 0) L(", ${days(noSpend)} with none.", ", siku $noSpend bila.") else L(", none skipped.", ", hakuna iliyorukwa."))
    }
}

@Composable
private fun Note(text: String?) {
    if (text == null) return
    Text(text, color = P.okInk, style = MaterialTheme.typography.bodyMedium,
        modifier = Modifier.fillMaxWidth().padding(top = 4.dp).background(P.okSoft, MaterialTheme.shapes.small).padding(12.dp))
}
