package app.mysalio.android.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.mysalio.android.data.Col
import app.mysalio.android.data.DateRange
import app.mysalio.android.data.ITx
import app.mysalio.android.data.Insights
import app.mysalio.android.data.L
import app.mysalio.android.data.catLabel
import app.mysalio.android.data.days
import app.mysalio.android.data.methodLabel
import app.mysalio.android.data.Period
import app.mysalio.android.data.Scope
import app.mysalio.android.data.Snapshot
import app.mysalio.android.data.Trend
import app.mysalio.core.Dates
import app.mysalio.core.MySalioCore
import kotlin.math.abs

val METHOD_ORDER = listOf("M-Pesa", "Bank", "Cash")
val METHOD_COLORS = mapOf("M-Pesa" to Color(0xFF2E9E5B), "Bank" to Color(0xFF1F5FA8), "Cash" to Color(0xFFC27C0E))

/** The views Insights opens. */
sealed class InsightsSheetState {
    data object Summary : InsightsSheetState()
    data object All : InsightsSheetState()
    data class Cat(val catId: String) : InsightsSheetState()
    data class Day(val date: String) : InsightsSheetState()
    data object Unplanned : InsightsSheetState()
    data object Methods : InsightsSheetState()
    data object Range : InsightsSheetState()
}

/** What every Insights view needs to know. */
class InsightsCtx(
    val snap: Snapshot,
    val core: MySalioCore,
    val ym: String,
    val today: String,
    val all: List<ITx>,
    val p: Scope,
    val t: Trend,
    /** "this month", "this week", "from 10 Dec to 16 Dec"… */
    val short: String,
    val open: (InsightsSheetState) -> Unit,
    val onBudget: () -> Unit,
) {
    fun catName(id: String): String = catLabel(id, snap.get(Col.CATEGORIES, id)?.str("name"))
    fun catIcon(id: String): String = snap.get(Col.CATEGORIES, id)?.str("icon") ?: "•"
}

fun pct(part: Long, whole: Long): Long = if (whole > 0) Insights.round(part.toDouble() / whole * 100) else 0

/** Where the money went: a headline, the payday forecast, the trend, categories, unplanned spending, payment methods.
 * [startSummary]: opened from Summaries' "This month", so the month summary shows straight away.
 */
@Composable
fun InsightsScreen(snap: Snapshot, core: MySalioCore, today: String, onBudget: () -> Unit, startSummary: Boolean = false, modifier: Modifier = Modifier) {
    val cur = core.currentMonth
    var picked by rememberSaveable { mutableStateOf<String?>(null) }
    val ym = picked ?: cur
    var period by rememberSaveable { mutableStateOf(Period.MONTH) }
    var customFrom by rememberSaveable { mutableStateOf<String?>(null) }
    var customTo by rememberSaveable { mutableStateOf<String?>(null) }
    val custom = if (customFrom != null && customTo != null) DateRange(customFrom!!, customTo!!) else null
    var mode by rememberSaveable { mutableStateOf(TrendMode.CUM) }
    var table by rememberSaveable { mutableStateOf(false) }
    var sheet by androidx.compose.runtime.remember { mutableStateOf<InsightsSheetState?>(if (startSummary) InsightsSheetState.Summary else null) }

    val range = Insights.periodRange(period, custom, ym, cur, today)
    // Worked out once per change of data or period, not on every redraw (switching Chart/Table, opening a sheet)
    val all = androidx.compose.runtime.remember(snap) { Insights.txOf(snap) }
    val p = androidx.compose.runtime.remember(core, all, ym, range) { Insights.scopeOf(core, all, ym, range) }
    val t = androidx.compose.runtime.remember(core, ym, all) { Insights.trendOf(core, ym, all) }
    val c = core.month(ym)
    val short = when {
        p.monthly -> if (ym == cur) L("this month", "mwezi huu") else L("in ${monthLabel(ym)}", "katika ${monthLabel(ym)}")
        period == Period.CUSTOM && range != null ->
            if (range.from == range.to) L("on ${shortDate(range.from)}", "tarehe ${shortDate(range.from)}")
            else L("from ${shortDate(range.from)} to ${shortDate(range.to)}", "kuanzia ${shortDate(range.from)} hadi ${shortDate(range.to)}")
        else -> period.full.lowercase()
    }
    val ctx = InsightsCtx(snap, core, ym, today, all, p, t, short, { sheet = it }, onBudget)

    fun goMonth(n: Int) {
        val next = Dates.ymAdd(ym, n)
        picked = if (next == cur) null else next
        if (period != Period.CUSTOM) period = Period.MONTH
    }

    Column(
        modifier.verticalScroll(rememberScrollState()).padding(start = 16.dp, top = 8.dp, end = 16.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { goMonth(-1) }) { Icon(LineIcons.Left, L("Previous month", "Mwezi uliopita")) }
            Text(
                L("Insights", "Uchambuzi") + " · ${monthLabel(ym)}",Modifier.weight(1f), textAlign = TextAlign.Center,
                style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold,
            )
            IconButton(onClick = { goMonth(1) }, enabled = ym < cur) { Icon(LineIcons.Right, L("Next month", "Mwezi ujao")) }
        }

        val list = if (ym == cur) Period.entries else listOf(Period.MONTH, Period.CUSTOM)
        Segmented(
            list.map { it.label },
            selected = list.indexOfFirst { k ->
                if (p.monthly) (k == Period.MONTH && period != Period.CUSTOM) || (k == Period.CUSTOM && period == Period.CUSTOM) else period == k
            },
            onSelect = { i -> if (list[i] == Period.CUSTOM) sheet = InsightsSheetState.Range else period = list[i] },
        )
        if (!p.monthly && range != null) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                val dates = if (range.from == range.to) shortDate(range.from) else "${shortDate(range.from)} – ${shortDate(range.to)}"
                Muted(
                    if (period == Period.CUSTOM) "$dates · ${days(Insights.daysBetween(range.from, range.to))}" else "${period.full} · $dates",
                    Modifier.weight(1f, fill = false),
                )
                if (period == Period.CUSTOM) TextButton(onClick = { sheet = InsightsSheetState.Range }) { Text(L("Change", "Badilisha")) }
            }
        }

        if (!c.hasPlan && p.monthly && p.tx.isEmpty()) {
            SectionCard {
                SectionTitle(L("Nothing to show for ${monthLabel(ym)} yet", "Bado hakuna cha kuonyesha kwa ${monthLabel(ym)}"))
                Muted(L(
                    "Plan the month and add some spending, and Insights shows where your money goes.",
                    "Panga mwezi na uongeze matumizi, na Uchambuzi utaonyesha pesa zako zinakoenda.",
                ))
                Button(onClick = onBudget) { Text(L("Plan ${monthLabel(ym)}", "Panga ${monthLabel(ym)}")) }
            }
        } else {
            Hero(ctx)
            if (p.monthly && ym == cur) ForecastCard(core.forecast())
            TrendCard(ctx, mode, { mode = it }, table, { table = it })
            CategoriesCard(ctx)
            UnplannedCard(ctx)
            MethodsCard(ctx)
        }
    }

    sheet?.let { s ->
        InsightsSheet(
            ctx, s, custom,
            onRange = { r ->
                customFrom = r?.from; customTo = r?.to
                period = if (r != null) Period.CUSTOM else Period.MONTH
            },
            onClose = { sheet = null },
        )
    }
}

/** A row of equal buttons where one is chosen, like the web app's segmented control. */
@Composable
fun Segmented(labels: List<String>, selected: Int, onSelect: (Int) -> Unit, small: Boolean = false) {
    Row(
        Modifier.then(if (small) Modifier else Modifier.fillMaxWidth()).clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant).padding(3.dp),
    ) {
        labels.forEachIndexed { i, label ->
            val on = i == selected
            Box(
                Modifier.then(if (small) Modifier else Modifier.weight(1f)).clip(RoundedCornerShape(9.dp))
                    .background(if (on) MaterialTheme.colorScheme.surfaceContainer else Color.Transparent)
                    .semantics { this.selected = on }
                    .clickable(role = Role.Tab) { onSelect(i) }
                    .heightIn(min = 48.dp).padding(horizontal = if (small) 14.dp else 2.dp, vertical = 6.dp),
                contentAlignment = Alignment.Center,
            ) {
                // Shrinks a long label (Kiswahili, large text) to fit its segment instead of cutting it off
                androidx.compose.foundation.text.BasicText(
                    label, maxLines = 1, softWrap = false,
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (on) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                    ),
                    autoSize = androidx.compose.foundation.text.TextAutoSize.StepBased(minFontSize = 9.sp, maxFontSize = 14.sp),
                )
            }
        }
    }
}

@Composable
private fun Figure(label: String, value: String, modifier: Modifier = Modifier, color: Color = Color.Unspecified, labelColor: Color = Color.Unspecified) {
    Column(modifier) {
        Text(label, fontSize = 12.sp, color = labelColor)
        Text(value, fontWeight = FontWeight.Bold, color = color)
    }
}

/** The headline: one plain finding, then Spent · Unplanned · a third figure. Opens the month summary or the period. */
@Composable
private fun Hero(ctx: InsightsCtx) {
    val p = ctx.p
    val c = ctx.core.month(ctx.ym)
    val share = pct(p.unplanned, p.spent)
    val overs = c.cats.filter { it.pct > 100 }
    val finding: String
    val third: Pair<String, String>
    val range = p.range
    if (!p.monthly && range != null) {
        val perDay = p.spent.toDouble() / p.days
        val gAvg = Insights.averageGuide(ctx.core, range)
        finding = when {
            p.spent == 0L -> L("Nothing spent ${ctx.short}", "Hakuna matumizi ${ctx.short}")
            gAvg == 0.0 -> L("${kes(p.spent)} spent ${ctx.short}", "Umetumia ${kes(p.spent)} ${ctx.short}")
            p.days > 1 -> L(
                "${kes(perDay)} a day ${ctx.short}, ${if (perDay > gAvg) "above" else "within"} your daily guide",
                "${kes(perDay)} kwa siku ${ctx.short}, ${if (perDay > gAvg) "juu ya" else "ndani ya"} mwongozo wako wa kila siku",
            )
            else -> L(
                "${kes(p.spent)} spent ${ctx.short}, ${if (p.spent > gAvg) "above" else "within"} the day’s guide",
                "Umetumia ${kes(p.spent)} ${ctx.short}, ${if (p.spent > gAvg) "juu ya" else "ndani ya"} mwongozo wa siku",
            )
        }
        third = (if (p.days > 1) L("Guide a day", "Mwongozo kwa siku") else L("Daily guide", "Mwongozo wa siku")) to (if (gAvg > 0) kes(gAvg) else "–")
    } else {
        val name = monthName(ctx.ym)
        val month = monthLabel(ctx.ym)
        finding = when {
            !c.hasPlan -> L(
                "$month has no budget yet. Set one up in Budget to track limits",
                "$month bado haina bajeti. Weka moja kwenye Bajeti kufuatilia vikomo",
            )
            c.spent == 0L -> L("No spending logged in $month yet", "Bado hakuna matumizi yaliyorekodiwa $month")
            share >= 25 -> L("$share% of $name’s spending was unplanned", "$share% ya matumizi ya $name hayakupangwa")
            overs.size == 1 -> (ctx.catName(overs[0].catId) to kes(overs[0].spent - overs[0].limit)).let { (n, v) ->
                L("$n went $v past its limit", "$n imezidi kikomo kwa $v")
            }
            overs.size > 1 -> L("${overs.size} categories went past their limits", "Kategoria ${overs.size} zimezidi vikomo vyao")
            else -> L("Every category is within its limit so far", "Kila kategoria iko ndani ya kikomo hadi sasa")
        }
        third = L("Spendable left", "Kilichobaki") to kes(c.spendable)
    }
    val unplN = p.tx.count(p.isUnplanned)
    val shareInHead = p.monthly && c.hasPlan && c.spent > 0 && share >= 25
    val soft = Color.White.copy(alpha = 0.75f)
    Card(
        onClick = { ctx.open(if (p.monthly) InsightsSheetState.Summary else InsightsSheetState.All) },
        colors = CardDefaults.cardColors(containerColor = P.hero, contentColor = Color.White),
        shape = MaterialTheme.shapes.extraLarge,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(finding, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Figure(L("Spent", "Umetumia"), kes(p.spent), Modifier.weight(1f), labelColor = soft)
                Figure(
                    if (shareInHead) L("$unplN unplanned", "$unplN bila mpango") else L("Unplanned", "Bila mpango"),
                    if (shareInHead || p.unplanned == 0L) kes(p.unplanned) else "${kes(p.unplanned)} · $share%",
                    Modifier.weight(1f), color = if (p.unplanned > 0) AmberSoft else Color.Unspecified, labelColor = soft,
                )
                Figure(third.first, third.second, Modifier.weight(1f), color = if (third.second.startsWith("−")) AmberSoft else Color.Unspecified, labelColor = soft)
            }
            Text(if (p.monthly) L("Month summary ›", "Muhtasari wa mwezi ›") else L("Details ›", "Maelezo ›"), color = soft, fontSize = 13.sp)
        }
    }
}

@Composable
private fun TrendCard(ctx: InsightsCtx, mode: TrendMode, setMode: (TrendMode) -> Unit, table: Boolean, setTable: (Boolean) -> Unit) {
    val t = ctx.t
    SectionCard {
        SectionTitle(L("Spending trend", "Mwenendo wa matumizi") + if (ctx.p.monthly) "" else L(" · this month", " · mwezi huu"))
        if (t.dayN == 0) {
            Muted(L("The trend starts once ${monthLabel(ctx.ym)} begins.", "Mwenendo unaanza ${monthName(ctx.ym)} ikianza."))
            return@SectionCard
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Segmented(
                listOf(L("Running total", "Jumla"), L("Daily", "Kila siku")), if (mode == TrendMode.CUM) 0 else 1,
                { setMode(if (it == 0) TrendMode.CUM else TrendMode.DAILY) }, small = true,
            )
            Spacer(Modifier.weight(1f))
            TextButton(onClick = { setTable(!table) }) { Text(if (table) L("Hide table", "Ficha jedwali") else L("Table", "Jedwali")) }
        }
        if (mode == TrendMode.CUM && t.hasPlan) {
            val end = t.cum[t.dayN]
            val pace = t.paceBy(t.dayN)
            val gap = end - pace
            Row {
                Figure(L("Spent", "Umetumia"), kes(end), Modifier.weight(1f))
                Figure(L("Plan pace", "Kasi ya mpango"), kes(pace), Modifier.weight(1f))
                Figure(if (gap > 0) L("Over by", "Juu kwa") else L("Under by", "Chini kwa"), kes(abs(gap)), Modifier.weight(1f), color = if (gap > 0) P.amberInk else P.okInk)
            }
            Muted(
                (if (gap > 0) L("Ease off a little and you’re back on pace.", "Punguza kidogo na utarudi kwenye mpango.")
                else L("Nicely paced so far.", "Uko sawa hadi sasa.")) +
                    L(" Figures to ${shortDate(t.dates[t.dayN])}.", " Takwimu hadi ${shortDate(t.dates[t.dayN])}."),
            )
        } else {
            Muted(trendSummary(t, mode))
        }
        TrendChart(t, mode, ctx.today) { ctx.open(InsightsSheetState.Day(it)) }
        Text(
            (if (mode == TrendMode.CUM) L("Line: spent so far. Dashed: where your plan says you should be", "Mstari: ulichotumia hadi sasa. Vistari: mpango wako unasema uwe wapi")
            else L("Columns: spent each day. Dashed: that day’s guide, as shown on Home", "Nguzo: matumizi ya kila siku. Vistari: mwongozo wa siku hiyo, kama ulivyoonyeshwa Nyumbani")) +
                (if (t.hasPlan) "" else L(" (set a budget to see the plan)", " (weka bajeti uone mpango)")) + ".",
            fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (table) {
            Column(Modifier.horizontalScroll(rememberScrollState())) {
                TableRow(
                    listOf(L("Day", "Siku"), L("Spent", "Umetumia"), L("Running total", "Jumla")) +
                        if (t.hasPlan) listOf(L("Plan by then", "Mpango hadi hapo")) else emptyList(),
                    head = true,
                )
                for (d in t.dayN downTo 1) {
                    TableRow(listOf(shortDate(t.dates[d]), kes(t.byDay[d]), kes(t.cum[d])) + if (t.hasPlan) listOf(kes(t.paceBy(d))) else emptyList())
                }
            }
        }
    }
}

@Composable
private fun TableRow(cells: List<String>, head: Boolean = false) {
    Row(Modifier.padding(vertical = 4.dp)) {
        cells.forEachIndexed { i, s ->
            Text(
                s, Modifier.width(if (i == 0) 64.dp else 100.dp), textAlign = if (i == 0) TextAlign.Start else TextAlign.End,
                fontSize = 13.sp, fontWeight = if (head) FontWeight.SemiBold else FontWeight.Normal,
                color = if (head) MaterialTheme.colorScheme.onSurfaceVariant else Color.Unspecified,
            )
        }
    }
}

/** A thin bar: [fraction] of the width filled. */
@Composable
fun ThinBar(fraction: Float, color: Color, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().height(6.dp).progress(fraction).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceVariant)) {
        val g = growTo(fraction.coerceIn(0f, 1f))
        if (g > 0f) Box(Modifier.fillMaxWidth(g).height(6.dp).clip(CircleShape).background(color))
    }
}

@Composable
fun Tag(text: String, over: Boolean = false) {
    Text(
        text,
        Modifier.clip(RoundedCornerShape(6.dp))
            .background(if (over) MaterialTheme.colorScheme.error.copy(alpha = 0.12f) else MaterialTheme.colorScheme.surfaceVariant)
            .padding(horizontal = 6.dp, vertical = 1.dp),
        fontSize = 11.sp, color = if (over) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

/** One category line: name and tags, the amount, and a bar. */
@Composable
fun CategoryLine(ctx: InsightsCtx, id: String, amount: String, fraction: Float?, barColor: Color, unplanned: Boolean, over: Boolean) {
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).clickable { ctx.open(InsightsSheetState.Cat(id)) }.padding(vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            // Name and tags take what the amount leaves; tags wrap under the name when space is short
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("${ctx.catIcon(id)} ${ctx.catName(id)}", fontWeight = FontWeight.Medium, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                if (unplanned || over) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (unplanned) Tag(L("Unplanned", "Bila mpango"))
                        if (over) Tag(L("Over limit", "Imezidi"), over = true)
                    }
                }
            }
            Text(amount, fontSize = 14.sp, color = if (over) MaterialTheme.colorScheme.error else Color.Unspecified)
        }
        if (fraction != null) ThinBar(fraction, barColor)
    }
}

/** One list for categories: limited ones as spent of limit; the rest show what was spent, tagged Unplanned. */
@Composable
private fun CategoriesCard(ctx: InsightsCtx) {
    val p = ctx.p
    val c = ctx.core.month(ctx.ym)
    val show = 6
    val ids = (p.byCat.keys + (if (p.monthly) c.cats.map { it.catId } else emptyList())).distinct()
        .sortedByDescending { p.byCat[it] ?: 0L }
    val topV = maxOf(1L, ids.maxOfOrNull { p.byCat[it] ?: 0L } ?: 0L)
    SectionCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(L("Spending by category", "Matumizi kwa kategoria"), Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            if (p.monthly) {
                Dot(P.ok); Text(L(" Within  ", " Ndani  "), fontSize = 12.sp); Dot(MaterialTheme.colorScheme.error); Text(L(" Over", " Zaidi"), fontSize = 12.sp)
            } else Muted(kes(p.spent))
        }
        if (ids.isEmpty()) {
            Muted(if (p.monthly) L("No spending or limits yet this month.", "Bado hakuna matumizi wala vikomo mwezi huu.") else L("Nothing spent ${ctx.short}.", "Hakuna matumizi ${ctx.short}."))
        }
        for (id in ids.take(show)) {
            val v = p.byCat[id] ?: 0L
            val lim = c.cats.firstOrNull { it.catId == id }
            val over = lim != null && lim.pct > 100
            val unpl = p.tx.firstOrNull { it.catId == id }?.let(p.isUnplanned) ?: (lim == null)
            CategoryLine(
                ctx, id,
                amount = if (p.monthly && lim != null) L("${kes(v)} of ${kes(lim.limit)}", "${kes(v)} kati ya ${kes(lim.limit)}") else kes(v) + if (p.spent > 0) " · ${pct(v, p.spent)}%" else "",
                fraction = if (p.monthly) lim?.let { (it.pct / 100).toFloat() } else v.toFloat() / topV,
                barColor = if (over) MaterialTheme.colorScheme.error else if (p.monthly) P.ok else P.accent.copy(alpha = 0.55f),
                unplanned = unpl, over = over,
            )
        }
        if (ids.isNotEmpty()) {
            TextButton(onClick = { ctx.open(InsightsSheetState.All) }) {
                Text(
                    if (ids.size > show) L("See all ${ids.size} categories ›", "Ona kategoria zote ${ids.size} ›")
                    else L("All spending details ›", "Maelezo yote ya matumizi ›"),
                )
            }
        }
    }
}

@Composable
fun Dot(color: Color, size: Int = 8) {
    Box(Modifier.size(size.dp).clip(CircleShape).background(color))
}

@Composable
private fun UnplannedCard(ctx: InsightsCtx) {
    val p = ctx.p
    val rows = p.tx.filter(p.isUnplanned).groupBy { it.catId }.mapValues { (_, l) -> l.sumOf { it.amount } }
        .entries.sortedByDescending { it.value }
    SectionCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(L("Unplanned, by category", "Bila mpango, kwa kategoria"), Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Muted(kes(p.unplanned))
        }
        if (rows.isEmpty()) {
            Muted(L("Nothing unplanned ${ctx.short}.", "Hakuna yasiyopangwa ${ctx.short}."))
        } else {
            for ((id, v) in rows) {
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).clickable { ctx.open(InsightsSheetState.Cat(id)) }.padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(ctx.catName(id), Modifier.weight(1.1f), maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                    ThinBar(v.toFloat() / rows[0].value, P.amber, Modifier.weight(1f))
                    Text(kes(v), Modifier.widthIn(min = 88.dp), textAlign = TextAlign.End, fontSize = 14.sp)
                }
            }
            TextButton(onClick = { ctx.open(InsightsSheetState.Unplanned) }) { Text(L("See unplanned purchases ›", "Ona manunuzi yasiyopangwa ›")) }
        }
    }
}

/** The three payment methods as one stacked bar. */
@Composable
fun MethodStack(totals: List<Pair<String, Long>>, spent: Long) {
    Row(Modifier.fillMaxWidth().height(10.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceVariant)) {
        if (spent > 0) for ((m, v) in totals) if (v > 0) Box(Modifier.weight(v.toFloat()).height(10.dp).background(METHOD_COLORS.getValue(m)))
    }
}

@Composable
private fun MethodsCard(ctx: InsightsCtx) {
    val p = ctx.p
    val totals = METHOD_ORDER.map { m -> m to p.tx.filter { it.method == m }.sumOf { it.amount } }
    SectionCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(L("By payment method", "Kwa njia ya malipo"), Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Muted(kes(p.spent))
        }
        MethodStack(totals, p.spent)
        Row {
            for ((m, v) in totals) {
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) { Dot(METHOD_COLORS.getValue(m)); Text(" ${methodLabel(m)}", fontSize = 13.sp) }
                    Text(kes(v), fontWeight = FontWeight.Bold)
                }
            }
        }
        TextButton(onClick = { ctx.open(InsightsSheetState.Methods) }) { Text(L("Payment method details ›", "Maelezo ya njia za malipo ›")) }
    }
}
