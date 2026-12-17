package app.mysalio.android.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.mysalio.android.data.DateRange
import app.mysalio.android.data.Finding
import app.mysalio.android.data.Go
import app.mysalio.android.data.ITx
import app.mysalio.android.data.Insights
import app.mysalio.android.data.L
import app.mysalio.android.data.categories
import app.mysalio.android.data.methodLabel
import app.mysalio.android.data.purchases
import app.mysalio.android.data.Tone
import app.mysalio.core.CategoryTone
import app.mysalio.core.Dates

/* The views Insights opens: month summary, all spending, one category, one day, unplanned, payment methods, dates. */

@Composable
fun InsightsSheet(ctx: InsightsCtx, sheet: InsightsSheetState, custom: DateRange?, onRange: (DateRange?) -> Unit, onClose: () -> Unit) {
    when (sheet) {
        InsightsSheetState.Summary -> SummarySheet(ctx, onClose)
        InsightsSheetState.All -> AllSpendingSheet(ctx, onClose)
        is InsightsSheetState.Cat -> CategorySheet(ctx, sheet.catId, onClose)
        is InsightsSheetState.Day -> PurchasesSheet(
            ctx, dayLabel(sheet.date, ctx.today), null, ctx.all.filter { it.date == sheet.date }, L("Nothing spent this day.", "Hakuna matumizi siku hii."), onClose,
        )
        InsightsSheetState.Unplanned -> PurchasesSheet(
            ctx, L("Unplanned purchases", "Manunuzi yasiyopangwa"),
            L("Spending in categories that had no limit in that month’s plan.", "Matumizi kwenye kategoria zisizo na kikomo katika mpango wa mwezi huo."),
            ctx.p.tx.filter(ctx.p.isUnplanned), L("Nothing unplanned ${ctx.short}.", "Hakuna yasiyopangwa ${ctx.short}."), onClose,
        )
        InsightsSheetState.Methods -> MethodsSheet(ctx, onClose)
        InsightsSheetState.Range -> RangeSheet(ctx.today, custom, onRange, onClose)
    }
}

/** A bottom sheet with a title, a close button and scrolling content. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun InsightsBottomSheet(title: String, onClose: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    ModalBottomSheet(onDismissRequest = onClose, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(
            Modifier.padding(horizontal = 20.dp).padding(bottom = 16.dp).navigationBarsPadding().verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(title, Modifier.weight(1f).asHeading(), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                IconButton(onClick = onClose) { Icon(LineIcons.Close, L("Close", "Funga")) }
            }
            content()
        }
    }
}

@Composable
private fun BigNum(text: String, small: Boolean = false) {
    Text(text, fontSize = if (small) 24.sp else 32.sp, fontWeight = FontWeight.Bold)
}

@Composable
private fun SheetSection(text: String) {
    Text(text, Modifier.padding(top = 8.dp).asHeading(), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
}

/** Three small figures in a row; each can open something. */
@Composable
private fun StatGrid(stats: List<Triple<String, String, (() -> Unit)?>>, overLast: Boolean = false) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        stats.forEachIndexed { i, (label, value, onClick) ->
            Column(
                Modifier.weight(1f).clip(RoundedCornerShape(12.dp)).background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f))
                    .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier).padding(10.dp),
            ) {
                Text(label, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(value, fontWeight = FontWeight.Bold, color = if (overLast && i == stats.lastIndex) MaterialTheme.colorScheme.error else Color.Unspecified)
            }
        }
    }
}

private val newestFirst = compareByDescending<ITx> { it.date }.thenByDescending { it.amount }

@Composable
private fun TxRow(ctx: InsightsCtx, t: ITx, showCat: Boolean = true) {
    val sub = listOfNotNull(
        if (t.note != null && showCat) ctx.catName(t.catId) else null, methodLabel(t.method), dayLabel(t.date, ctx.today),
        if (ctx.p.isUnplanned(t)) L("Unplanned", "Bila mpango") else null,
    ).joinToString(" · ")
    Row(Modifier.fillMaxWidth().readTogether().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(ctx.catIcon(t.catId), Modifier.silent())
        Column(Modifier.weight(1f)) {
            Text(t.note ?: ctx.catName(t.catId))
            Muted(sub)
        }
        Text(kes(t.amount), fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun PurchasesSheet(ctx: InsightsCtx, title: String, intro: String?, tx: List<ITx>, empty: String, onClose: () -> Unit) {
    InsightsBottomSheet(title, onClose) {
        intro?.let { Muted(it) }
        BigNum(kes(tx.sumOf { it.amount }))
        Muted(purchases(tx.size))
        if (tx.isEmpty()) Muted(empty) else for (t in tx.sortedWith(newestFirst)) TxRow(ctx, t)
    }
}

private fun toneIcon(t: Tone) = when (t) { Tone.RED -> "!"; Tone.AMBER -> "↗"; Tone.GREEN -> "✓"; Tone.INFO -> "i" }

@Composable
private fun toneColor(t: Tone): Color = when (t) {
    Tone.RED -> MaterialTheme.colorScheme.error
    Tone.AMBER -> P.amberInk
    Tone.GREEN -> P.okInk
    Tone.INFO -> MaterialTheme.colorScheme.onSurfaceVariant
}

@Composable
private fun SummarySheet(ctx: InsightsCtx, onClose: () -> Unit) {
    val c = ctx.core.month(ctx.ym)
    val findings = Insights.monthFindings(
        ctx.core, ctx.ym, ctx.snap, ctx.all, ctx::catName, ::monthName, ::shortDate, { kes(it) },
    )
    val toBudget = { onClose(); ctx.onBudget() }
    fun follow(f: Finding) {
        when (val g = f.go) {
            null -> {}
            Go.Budget -> toBudget()
            Go.Trend -> onClose()
            is Go.Cat -> ctx.open(InsightsSheetState.Cat(g.catId))
            is Go.Day -> ctx.open(InsightsSheetState.Day(g.date))
            Go.Unplanned -> ctx.open(InsightsSheetState.Unplanned)
        }
    }
    InsightsBottomSheet(L("${monthLabel(ctx.ym)} summary", "Muhtasari wa ${monthLabel(ctx.ym)}"), onClose) {
        StatGrid(
            listOf(
                Triple(L("Spent", "Umetumia"), kes(c.spent)) { ctx.open(InsightsSheetState.All) },
                Triple(L("Unplanned", "Bila mpango"), kes(c.unplanned)) { ctx.open(InsightsSheetState.Unplanned) },
                Triple(L("Left", "Kilichobaki"), kes(c.spendable), toBudget),
            ),
            overLast = c.spendable < 0,
        )
        if (findings.isEmpty()) Muted(L("Nothing to report yet. Add some spending first.", "Bado hakuna cha kuripoti. Ongeza matumizi kwanza."))
        val groups = listOf(
            L("Worth a look", "Inahitaji umakini") to findings.filter { it.tone == Tone.RED || it.tone == Tone.AMBER },
            L("Going well", "Inaenda vizuri") to findings.filter { it.tone == Tone.GREEN },
            L("Worth knowing", "Vizuri kujua") to findings.filter { it.tone == Tone.INFO },
        )
        for ((title, list) in groups) {
            if (list.isEmpty()) continue
            SheetSection("$title  ${list.size}")
            for (f in list) {
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                        .then(if (f.go != null) Modifier.clickable { follow(f) } else Modifier).padding(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    val tc = toneColor(f.tone)
                    Box(Modifier.size(26.dp).clip(CircleShape).background(tc.copy(alpha = 0.15f)), contentAlignment = Alignment.Center) {
                        Text(toneIcon(f.tone), color = tc, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    }
                    Column(Modifier.weight(1f)) {
                        Text(f.title, fontWeight = FontWeight.SemiBold)
                        Muted(f.detail)
                    }
                    if (f.go != null) Text("›", color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.align(Alignment.CenterVertically))
                }
            }
        }
    }
}

@Composable
private fun AllSpendingSheet(ctx: InsightsCtx, onClose: () -> Unit) {
    val p = ctx.p
    val c = ctx.core.month(ctx.ym)
    val cats = p.byCat.entries.sortedByDescending { it.value }
    InsightsBottomSheet(if (p.monthly) L("All spending", "Matumizi yote") else L("Spending ${ctx.short}", "Matumizi ${ctx.short}"), onClose) {
        BigNum(kes(p.spent))
        StatGrid(
            listOf(
                Triple(L("Purchases", "Manunuzi"), p.tx.size.toString(), null),
                Triple(L("Average purchase", "Wastani wa ununuzi"), kes(if (p.tx.isNotEmpty()) p.spent.toDouble() / p.tx.size else 0.0), null),
                Triple(L("Per day", "Kwa siku"), kes(if (p.days > 0) p.spent.toDouble() / p.days else 0.0), null),
            ),
        )
        if (p.tx.isEmpty()) Muted(L("Nothing spent ${ctx.short} yet.", "Bado hakuna matumizi ${ctx.short}."))
        val biggest = p.tx.sortedByDescending { it.amount }.take(5)
        if (biggest.isNotEmpty()) {
            SheetSection(L("Biggest purchases", "Manunuzi makubwa zaidi"))
            for (t in biggest) TxRow(ctx, t)
        }
        if (cats.isNotEmpty()) {
            SheetSection(L("Every category", "Kila kategoria") + " · ${categories(cats.size)}")
            for ((id, v) in cats) {
                val lim = c.cats.firstOrNull { it.catId == id }
                CategoryLine(
                    ctx, id, "${kes(v)} · ${pct(v, p.spent)}%", v.toFloat() / cats[0].value, P.accent.copy(alpha = 0.55f),
                    unplanned = p.tx.any { it.catId == id && p.isUnplanned(it) }, over = lim != null && lim.pct > 100,
                )
            }
        }
    }
}

@Composable
private fun CategorySheet(ctx: InsightsCtx, catId: String, onClose: () -> Unit) {
    val p = ctx.p
    val c = ctx.core.month(ctx.ym)
    val tx = p.tx.filter { it.catId == catId }
    val spent = tx.sumOf { it.amount }
    val lim = c.cats.firstOrNull { it.catId == catId }
    InsightsBottomSheet("${ctx.catIcon(catId)} ${ctx.catName(catId)}", onClose) {
        BigNum(kes(spent))
        Muted("${purchases(tx.size)} ${ctx.short}" + if (p.spent > 0) L(" · ${pct(spent, p.spent)}% of all spending", " · ${pct(spent, p.spent)}% ya matumizi yote") else "")
        if (lim != null) {
            val col = when (lim.tone) { CategoryTone.OK -> P.ok; CategoryTone.AMBER -> P.amberInk; else -> MaterialTheme.colorScheme.error }
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)).padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Row {
                    Text(L("${monthLabel(ctx.ym)} limit: ${kes(lim.limit)}", "Kikomo cha ${monthLabel(ctx.ym)}: ${kes(lim.limit)}"), Modifier.weight(1f))
                    Text(
                        if (lim.left >= 0) L("${kes(lim.left)} left", "${kes(lim.left)} imebaki") else L("${kes(-lim.left)} over", "${kes(-lim.left)} zaidi"),
                        color = col, fontWeight = FontWeight.SemiBold,
                    )
                }
                ThinBar((lim.pct / 100).toFloat(), col)
                Muted(
                    L("${kes(lim.spent)} spent this month", "Umetumia ${kes(lim.spent)} mwezi huu") +
                        if (lim.carried > 0) L(" · includes ${kes(lim.carried)} carried over", " · pamoja na ${kes(lim.carried)} iliyohamishwa") else "",
                )
            }
        } else {
            val name = ctx.catName(catId)
            val month = monthLabel(ctx.ym)
            Muted(L(
                "There’s no limit for $name in $month, so this spending counts as unplanned. Add a limit on Budget if it’s a regular cost.",
                "Hakuna kikomo cha $name katika $month, kwa hiyo matumizi haya ni bila mpango. Ongeza kikomo kwenye Bajeti kama ni gharama ya kawaida.",
            ))
        }
        for (t in tx.sortedWith(newestFirst)) TxRow(ctx, t, showCat = false)
    }
}

@Composable
private fun MethodsSheet(ctx: InsightsCtx, onClose: () -> Unit) {
    val p = ctx.p
    data class M(val m: String, val v: Long, val n: Int, val top: String?)
    val rows = METHOD_ORDER.map { m ->
        val list = p.tx.filter { it.method == m }
        val top = list.groupBy { it.catId }.mapValues { (_, l) -> l.sumOf { it.amount } }.maxByOrNull { it.value }?.key
        M(m, list.sumOf { it.amount }, list.size, top)
    }.sortedByDescending { it.v }
    val lead = rows[0]
    InsightsBottomSheet(L("Payment methods", "Njia za malipo"), onClose) {
        val any = p.spent > 0 && lead.v > 0
        val leadName = methodLabel(lead.m)
        BigNum(if (any) "$leadName · ${pct(lead.v, p.spent)}%" else L("No spending yet", "Bado hakuna matumizi"), small = true)
        Muted(
            if (any) L("Most of your spending ${ctx.short} went through $leadName.", "Matumizi yako mengi ${ctx.short} yalipitia $leadName.")
            else L("Add a purchase to see how you pay.", "Ongeza ununuzi uone jinsi unavyolipa."),
        )
        MethodStack(rows.map { it.m to it.v }, p.spent)
        for (r in rows) {
            Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Dot(METHOD_COLORS.getValue(r.m), 12)
                Column(Modifier.weight(1f)) {
                    Text(methodLabel(r.m)!!)
                    Muted(
                        if (r.n > 0) {
                            "${purchases(r.n)} · " + L("average ", "wastani ") + kes(r.v.toDouble() / r.n) +
                                (r.top?.let { L(" · mostly ", " · zaidi ") + ctx.catName(it) } ?: "")
                        } else L("Not used ${ctx.short}", "Haikutumika ${ctx.short}"),
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(kes(r.v), fontWeight = FontWeight.Medium)
                    Muted("${pct(r.v, p.spent)}%")
                }
            }
        }
    }
}

private const val DAY_MS = 86_400_000L

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun RangeSheet(today: String, custom: DateRange?, onRange: (DateRange?) -> Unit, onClose: () -> Unit) {
    var from by remember { mutableStateOf(custom?.from ?: Dates.addDays(today, -13)) }
    var to by remember { mutableStateOf(custom?.to ?: today) }
    var picking by remember { mutableStateOf<Int?>(null) } // 0 = From, 1 = To
    val ok = from <= to && to <= today
    val lastWeek = Dates.addDays(Insights.weekStart(today), -7)
    val thisMonth = today.substring(0, 7)
    val prevMonth = Dates.ymAdd(thisMonth, -1)
    val picks = listOf(
        Triple(L("Last 7 days", "Siku 7 zilizopita"), Dates.addDays(today, -6), today),
        Triple(L("Last 30 days", "Siku 30 zilizopita"), Dates.addDays(today, -29), today),
        Triple(L("Last week", "Wiki iliyopita"), lastWeek, Dates.addDays(lastWeek, 6)),
        Triple(monthLabel(prevMonth), "$prevMonth-01", Dates.addDays("$thisMonth-01", -1)),
        Triple(L("This year", "Mwaka huu"), "${today.substring(0, 4)}-01-01", today),
    )
    InsightsBottomSheet(L("Custom range", "Tarehe ulizochagua"), onClose) {
        Muted(L("Insights will show only spending between these dates.", "Uchambuzi utaonyesha matumizi kati ya tarehe hizi tu."))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            for ((i, label, value) in listOf(Triple(0, L("From", "Kuanzia"), from), Triple(1, L("To", "Hadi"), to))) {
                Column(Modifier.weight(1f)) {
                    Text(label, style = MaterialTheme.typography.labelLarge)
                    OutlinedButton(onClick = { picking = i }, modifier = Modifier.fillMaxWidth()) { Text(shortDate(value) + " " + value.substring(0, 4)) }
                }
            }
        }
        if (!ok) {
            Text(
                if (from > to) L("“From” must be on or before “To”.", "“Kuanzia” lazima iwe kabla ya “Hadi” au siku hiyo hiyo.")
                else L("Pick dates up to today.", "Chagua tarehe hadi leo."),
                color = MaterialTheme.colorScheme.error,
            )
        }
        Text(L("Quick picks", "Chaguo za haraka"), style = MaterialTheme.typography.labelLarge)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for ((label, a, b) in picks) FilterChip(selected = from == a && to == b, onClick = { from = a; to = b }, label = { Text(label) })
        }
        Button(onClick = { onRange(DateRange(from, to)); onClose() }, enabled = ok, modifier = Modifier.fillMaxWidth()) { Text(L("Show this range", "Onyesha tarehe hizi")) }
        if (custom != null) {
            TextButton(onClick = { onRange(null); onClose() }, modifier = Modifier.fillMaxWidth()) {
                Text(L("Clear custom range", "Ondoa tarehe ulizochagua"), textAlign = TextAlign.Center)
            }
        }
    }

    picking?.let { which ->
        val initial = if (which == 0) from else to
        val todayMs = Dates.parse(today) * DAY_MS
        val state = rememberDatePickerState(
            initialSelectedDateMillis = Dates.parse(initial) * DAY_MS,
            selectableDates = object : SelectableDates {
                override fun isSelectableDate(utcTimeMillis: Long) = utcTimeMillis <= todayMs
            },
        )
        DatePickerDialog(
            onDismissRequest = { picking = null },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { ms ->
                        val d = Dates.fromEpochDay(Math.floorDiv(ms, DAY_MS))
                        if (which == 0) from = d else to = d
                    }
                    picking = null
                }) { Text(L("OK", "Sawa")) }
            },
            dismissButton = { TextButton(onClick = { picking = null }) { Text(L("Cancel", "Ghairi")) } },
        ) { DatePicker(state) }
    }
}
