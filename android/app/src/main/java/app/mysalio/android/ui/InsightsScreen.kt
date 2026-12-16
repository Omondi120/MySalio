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
    fun catName(id: String): String = snap.get(Col.CATEGORIES, id)?.str("name") ?: id
    fun catIcon(id: String): String = snap.get(Col.CATEGORIES, id)?.str("icon") ?: "•"
}

fun pct(part: Long, whole: Long): Long = if (whole > 0) Insights.round(part.toDouble() / whole * 100) else 0

/** Where the money went: a headline, the payday forecast, the trend, categories, unplanned spending, payment methods. */
@Composable
fun InsightsScreen(snap: Snapshot, core: MySalioCore, today: String, onBudget: () -> Unit, modifier: Modifier = Modifier) {
    val cur = core.currentMonth
    var picked by rememberSaveable { mutableStateOf<String?>(null) }
    val ym = picked ?: cur
    var period by rememberSaveable { mutableStateOf(Period.MONTH) }
    var customFrom by rememberSaveable { mutableStateOf<String?>(null) }
    var customTo by rememberSaveable { mutableStateOf<String?>(null) }
    val custom = if (customFrom != null && customTo != null) DateRange(customFrom!!, customTo!!) else null
    var mode by rememberSaveable { mutableStateOf(TrendMode.CUM) }
    var table by rememberSaveable { mutableStateOf(false) }
    var sheet by androidx.compose.runtime.remember { mutableStateOf<InsightsSheetState?>(null) }

    val range = Insights.periodRange(period, custom, ym, cur, today)
    val all = Insights.txOf(snap)
    val p = Insights.scopeOf(core, all, ym, range)
    val t = Insights.trendOf(core, ym, all)
    val c = core.month(ym)
    val short = when {
        p.monthly -> if (ym == cur) "this month" else "in ${monthLabel(ym)}"
        period == Period.CUSTOM && range != null ->
            if (range.from == range.to) "on ${shortDate(range.from)}" else "from ${shortDate(range.from)} to ${shortDate(range.to)}"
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
            IconButton(onClick = { goMonth(-1) }) { Icon(LineIcons.Left, "Previous month") }
            Text(
                "Insights · ${monthLabel(ym)}", Modifier.weight(1f), textAlign = TextAlign.Center,
                style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold,
            )
            IconButton(onClick = { goMonth(1) }, enabled = ym < cur) { Icon(LineIcons.Right, "Next month") }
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
                    if (period == Period.CUSTOM) "$dates · ${plural(Insights.daysBetween(range.from, range.to), "day")}" else "${period.full} · $dates",
                    Modifier.weight(1f, fill = false),
                )
                if (period == Period.CUSTOM) TextButton(onClick = { sheet = InsightsSheetState.Range }) { Text("Change") }
            }
        }

        if (!c.hasPlan && p.monthly && p.tx.isEmpty()) {
            SectionCard {
                SectionTitle("Nothing to show for ${monthLabel(ym)} yet")
                Muted("Plan the month and add some spending, and Insights shows where your money goes.")
                Button(onClick = onBudget) { Text("Plan ${monthLabel(ym)}") }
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

fun plural(n: Int, one: String, many: String = one + "s") = "$n ${if (n == 1) one else many}"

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
                    .padding(horizontal = if (small) 14.dp else 2.dp, vertical = 9.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    label, fontSize = 13.sp, maxLines = 1,
                    fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal,
                    color = if (on) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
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
            p.spent == 0L -> "Nothing spent ${ctx.short}"
            gAvg == 0.0 -> "${kes(p.spent)} spent ${ctx.short}"
            p.days > 1 -> "${kes(perDay)} a day ${ctx.short}, ${if (perDay > gAvg) "above" else "within"} your daily guide"
            else -> "${kes(p.spent)} spent ${ctx.short}, ${if (p.spent > gAvg) "above" else "within"} the day’s guide"
        }
        third = (if (p.days > 1) "Guide a day" else "Daily guide") to (if (gAvg > 0) kes(gAvg) else "–")
    } else {
        val name = monthLabel(ctx.ym).substringBefore(' ')
        finding = when {
            !c.hasPlan -> "${monthLabel(ctx.ym)} has no budget yet. Set one up in Budget to track limits"
            c.spent == 0L -> "No spending logged in ${monthLabel(ctx.ym)} yet"
            share >= 25 -> "$share% of $name’s spending was unplanned"
            overs.size == 1 -> "${ctx.catName(overs[0].catId)} went ${kes(overs[0].spent - overs[0].limit)} past its limit"
            overs.size > 1 -> "${overs.size} categories went past their limits"
            else -> "Every category is within its limit so far"
        }
        third = "Spendable left" to kes(c.spendable)
    }
    val unplN = p.tx.count(p.isUnplanned)
    val shareInHead = p.monthly && c.hasPlan && c.spent > 0 && share >= 25
    val soft = Color.White.copy(alpha = 0.75f)
    Card(
        onClick = { ctx.open(if (p.monthly) InsightsSheetState.Summary else InsightsSheetState.All) },
        colors = CardDefaults.cardColors(containerColor = DeepGreen, contentColor = Color.White),
        shape = MaterialTheme.shapes.extraLarge,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(finding, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Figure("Spent", kes(p.spent), Modifier.weight(1f), labelColor = soft)
                Figure(
                    if (shareInHead) "$unplN unplanned" else "Unplanned",
                    if (shareInHead || p.unplanned == 0L) kes(p.unplanned) else "${kes(p.unplanned)} · $share%",
                    Modifier.weight(1f), color = if (p.unplanned > 0) AmberSoft else Color.Unspecified, labelColor = soft,
                )
                Figure(third.first, third.second, Modifier.weight(1f), color = if (third.second.startsWith("−")) AmberSoft else Color.Unspecified, labelColor = soft)
            }
            Text(if (p.monthly) "Month summary ›" else "Details ›", color = soft, fontSize = 13.sp)
        }
    }
}

@Composable
private fun TrendCard(ctx: InsightsCtx, mode: TrendMode, setMode: (TrendMode) -> Unit, table: Boolean, setTable: (Boolean) -> Unit) {
    val t = ctx.t
    SectionCard {
        SectionTitle("Spending trend${if (ctx.p.monthly) "" else " · this month"}")
        if (t.dayN == 0) {
            Muted("The trend starts once ${monthLabel(ctx.ym)} begins.")
            return@SectionCard
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Segmented(listOf("Running total", "Daily"), if (mode == TrendMode.CUM) 0 else 1, { setMode(if (it == 0) TrendMode.CUM else TrendMode.DAILY) }, small = true)
            Spacer(Modifier.weight(1f))
            TextButton(onClick = { setTable(!table) }) { Text(if (table) "Hide table" else "Table") }
        }
        if (mode == TrendMode.CUM && t.hasPlan) {
            val end = t.cum[t.dayN]
            val pace = t.paceBy(t.dayN)
            val gap = end - pace
            Row {
                Figure("Spent", kes(end), Modifier.weight(1f))
                Figure("Plan pace", kes(pace), Modifier.weight(1f))
                Figure(if (gap > 0) "Over by" else "Under by", kes(abs(gap)), Modifier.weight(1f), color = if (gap > 0) Amber else Mint)
            }
            Muted("${if (gap > 0) "Ease off a little and you’re back on pace." else "Nicely paced so far."} Figures to ${shortDate(t.dates[t.dayN])}.")
        } else {
            Muted(trendSummary(t, mode))
        }
        TrendChart(t, mode, ctx.today) { ctx.open(InsightsSheetState.Day(it)) }
        Text(
            (if (mode == TrendMode.CUM) "Line: spent so far. Dashed: where your plan says you should be"
            else "Columns: spent each day. Dashed: that day’s guide, as shown on Home") +
                (if (t.hasPlan) "" else " (set a budget to see the plan)") + ".",
            fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (table) {
            Column(Modifier.horizontalScroll(rememberScrollState())) {
                TableRow(listOf("Day", "Spent", "Running total") + if (t.hasPlan) listOf("Plan by then") else emptyList(), head = true)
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
    Box(modifier.fillMaxWidth().height(6.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceVariant)) {
        if (fraction > 0f) Box(Modifier.fillMaxWidth(fraction.coerceIn(0f, 1f)).height(6.dp).clip(CircleShape).background(color))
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
                Text("${ctx.catIcon(id)} ${ctx.catName(id)}", fontWeight = FontWeight.Medium, maxLines = 1)
                if (unplanned || over) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (unplanned) Tag("Unplanned")
                        if (over) Tag("Over limit", over = true)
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
            Text("Spending by category", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            if (p.monthly) {
                Dot(Mint); Text(" Within  ", fontSize = 12.sp); Dot(MaterialTheme.colorScheme.error); Text(" Over", fontSize = 12.sp)
            } else Muted(kes(p.spent))
        }
        if (ids.isEmpty()) Muted(if (p.monthly) "No spending or limits yet this month." else "Nothing spent ${ctx.short}.")
        for (id in ids.take(show)) {
            val v = p.byCat[id] ?: 0L
            val lim = c.cats.firstOrNull { it.catId == id }
            val over = lim != null && lim.pct > 100
            val unpl = p.tx.firstOrNull { it.catId == id }?.let(p.isUnplanned) ?: (lim == null)
            CategoryLine(
                ctx, id,
                amount = if (p.monthly && lim != null) "${kes(v)} of ${kes(lim.limit)}" else kes(v) + if (p.spent > 0) " · ${pct(v, p.spent)}%" else "",
                fraction = if (p.monthly) lim?.let { (it.pct / 100).toFloat() } else v.toFloat() / topV,
                barColor = if (over) MaterialTheme.colorScheme.error else if (p.monthly) Mint else DeepGreen.copy(alpha = 0.55f),
                unplanned = unpl, over = over,
            )
        }
        if (ids.isNotEmpty()) {
            TextButton(onClick = { ctx.open(InsightsSheetState.All) }) {
                Text(if (ids.size > show) "See all ${ids.size} categories ›" else "All spending details ›")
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
            Text("Unplanned, by category", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Muted(kes(p.unplanned))
        }
        if (rows.isEmpty()) {
            Muted("Nothing unplanned ${ctx.short}.")
        } else {
            for ((id, v) in rows) {
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).clickable { ctx.open(InsightsSheetState.Cat(id)) }.padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(ctx.catName(id), Modifier.weight(1.1f), maxLines = 1)
                    ThinBar(v.toFloat() / rows[0].value, Amber, Modifier.weight(1f))
                    Text(kes(v), Modifier.width(88.dp), textAlign = TextAlign.End, fontSize = 14.sp)
                }
            }
            TextButton(onClick = { ctx.open(InsightsSheetState.Unplanned) }) { Text("See unplanned purchases ›") }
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
            Text("By payment method", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Muted(kes(p.spent))
        }
        MethodStack(totals, p.spent)
        Row {
            for ((m, v) in totals) {
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) { Dot(METHOD_COLORS.getValue(m)); Text(" $m", fontSize = 13.sp) }
                    Text(kes(v), fontWeight = FontWeight.Bold)
                }
            }
        }
        TextButton(onClick = { ctx.open(InsightsSheetState.Methods) }) { Text("Payment method details ›") }
    }
}
