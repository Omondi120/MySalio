package app.mysalio.android.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import app.mysalio.android.data.Col
import app.mysalio.android.data.L
import app.mysalio.android.data.Reviews
import app.mysalio.android.data.Snapshot
import app.mysalio.android.data.Tier
import app.mysalio.android.data.catLabel
import app.mysalio.android.data.count
import app.mysalio.android.data.purchases
import app.mysalio.core.Dates
import app.mysalio.core.MySalioCore
import java.time.LocalDate

private fun weekday(d: String) = weekdayShort(d)

/** A Home card: a review, the trial, with View and ×. */
@Composable
fun ReviewCard(icon: String, title: String, line: String, warn: Boolean, onView: () -> Unit, onDismiss: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(MaterialTheme.shapes.large).background(MaterialTheme.colorScheme.surfaceContainer).clickable(onClick = onView).padding(start = 12.dp, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Badge(icon, if (warn) P.amberInk else P.okInk, if (warn) P.amberSoft else P.okSoft)
        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
            Text(title, fontWeight = FontWeight.SemiBold)
            Text(line, color = P.muted, style = MaterialTheme.typography.bodySmall)
        }
        androidx.compose.material3.IconButton(onClick = onDismiss) { androidx.compose.material3.Icon(LineIcons.Close, L("Dismiss", "Ondoa"), tint = P.muted) }
    }
}

/** The cards Home shows at the top when there's something to see: last year (January), last week (Mon–Wed), the trial. */
@Composable
fun HomeCards(core: MySalioCore, today: String, notify: Notify, onYear: (String) -> Unit, onWeek: (String) -> Unit, onPremium: () -> Unit) {
    Reviews.yearToShow(core, today, Device.yearSeen)?.let { y ->
        val d = Reviews.year(core, y)
        ReviewCard("★", L("Your $y in review", "Mwaka wako wa $y"),
            L("${kes(d.spent)} spent", "${kes(d.spent)} imetumika") + if (d.saved > 0) L(" · ${kes(d.saved)} saved", " · ${kes(d.saved)} akiba") else "",
            warn = d.planned.isNotEmpty() && d.leftOver < 0,
            onView = { Device.seeYear(y); onYear(y) },
            onDismiss = { Device.seeYear(y); notify(L("You can open any year from Account", "Unaweza kufungua mwaka wowote kutoka Akaunti"), null) })
    }
    Reviews.weekToShow(core, today, Device.weekSeen)?.let { mon ->
        val w = Reviews.week(core, mon)
        val line = if (w.plan > 0) L("${kes(w.spent)} spent · ${kes(kotlin.math.abs(w.spent - w.plan))} ${if (w.over) "over" else "under"} your weekly plan",
            "${kes(w.spent)} imetumika · ${kes(kotlin.math.abs(w.spent - w.plan))} ${if (w.over) "zaidi ya" else "chini ya"} mpango wa wiki") else L("${kes(w.spent)} spent", "${kes(w.spent)} imetumika")
        ReviewCard("7", L("Your week in review", "Wiki yako kwa muhtasari"), "${shortDate(mon)} – ${shortDate(w.end)} · $line", w.over,
            onView = { Device.seeWeek(mon); onWeek(mon) },
            onDismiss = { Device.seeWeek(mon); notify(L("Last week is always under Summaries", "Wiki iliyopita iko kwenye Muhtasari kila wakati"), null) })
    }
    // The trial: a quiet card in its last 7 days (× hides it for 2 days), and once when it ends
    val t = Device.tier
    val now = System.currentTimeMillis()
    if (t == Tier.TRIAL && Device.trialDaysLeft <= 7 && Device.trialSnooze < now) {
        val left = Device.trialDaysLeft
        ReviewCard("★", if (left <= 1) L("Last day of your free trial", "Siku ya mwisho ya jaribio lako la bure") else L("$left days left in your free trial", "Siku $left zimebaki kwenye jaribio lako la bure"),
            L("Premium unlocked until ${msDate(Device.trialEnds)}", "Premium iko wazi hadi ${msDate(Device.trialEnds)}"), true, onPremium) { Device.snoozeTrial(now + 2 * 86_400_000L) }
    } else if (t == Tier.FREE && !Device.endSeen && Device.preview == null) {
        ReviewCard("★", L("Your free trial has ended", "Jaribio lako la bure limeisha"), L("Your budget stays free", "Bajeti yako inabaki bure"), true, onPremium) { Device.seeEnd() }
    }
}

/** A horizontal bar with a dashed mark for the plan (the day's guide, or the month's plan). */
@Composable
private fun PlanBar(label: String, v: Long, plan: Double, max: Double, over: Boolean, value: String, onClick: (() -> Unit)?) {
    Row(Modifier.fillMaxWidth().let { if (onClick != null) it.clickable(onClick = onClick) else it }.padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.widthIn(min = 44.dp), color = P.muted, style = MaterialTheme.typography.bodySmall)
        var w by remember { mutableIntStateOf(0) }
        val density = LocalDensity.current
        Box(Modifier.weight(1f).height(14.dp).clip(RoundedCornerShape(50)).background(P.track).onSizeChanged { w = it.width }) {
            val f = growTo(if (max > 0) (v / max).toFloat().coerceIn(0f, 1f) else 0f)
            if (f > 0f) Box(Modifier.fillMaxWidth(f).fillMaxHeight().clip(RoundedCornerShape(50)).background(if (over) P.red else P.ok))
            if (plan > 0 && w > 0) {
                val x = with(density) { (w * (plan / max).toFloat().coerceIn(0f, 1f)).toDp() }
                Box(Modifier.offset(x = x - 1.dp).width(2.dp).fillMaxHeight().background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.55f)))
            }
        }
        Text(value, Modifier.widthIn(min = 92.dp).padding(start = 8.dp), color = if (over) P.redInk else MaterialTheme.colorScheme.onSurface,
            fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodySmall, textAlign = androidx.compose.ui.text.style.TextAlign.End)
    }
}

@Composable
private fun TopCats(snap: Snapshot, byCat: Map<String, Long>, total: Long, n: Int, sub: (Long) -> String) {
    val top = byCat.entries.sortedByDescending { it.value }.take(n)
    if (top.isEmpty()) return
    SectionCard(pad = false) {
        top.forEachIndexed { i, (id, v) ->
            if (i > 0) HorizontalDivider(color = P.line)
            val cat = snap.get(Col.CATEGORIES, id)
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                CatBadge(cat)
                Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                    Text(catLabel(id, cat?.str("name")), fontWeight = FontWeight.SemiBold)
                    Text(sub(v) + "", color = P.muted, style = MaterialTheme.typography.bodySmall)
                }
                Text(kes(v), fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
fun WeekSheet(snap: Snapshot, core: MySalioCore, mon: String, onDismiss: () -> Unit) {
    val w = Reviews.week(core, mon)
    Sheet(L("Week of ${shortDate(mon)}", "Wiki ya ${shortDate(mon)}"), onDismiss) {
        SectionCard {
            Muted("${weekday(mon)} ${shortDate(mon)} – ${weekday(w.end)} ${shortDate(w.end)}")
            Text(L("${kes(w.spent)} spent", "${kes(w.spent)} imetumika"), style = BigMoney, color = if (w.over) P.redInk else MaterialTheme.colorScheme.onSurface)
            Muted(if (w.plan > 0) L("${kes(kotlin.math.abs(w.spent - w.plan))} ${if (w.over) "more" else "less"} than your ${kes(w.plan)} plan for the week · ${w.within} of ${w.planned} days within that day's guide",
                "${kes(kotlin.math.abs(w.spent - w.plan))} ${if (w.over) "zaidi ya" else "chini ya"} mpango wako wa wiki wa ${kes(w.plan)} · siku ${w.within} kati ya ${w.planned} ndani ya mwongozo")
            else L("No budget for these days, so there's no plan to compare with.", "Hakuna bajeti kwa siku hizi, kwa hiyo hakuna mpango wa kulinganisha."))
        }
        SecHead(L("Each day", "Kila siku"), L("line: that day's guide", "mstari: mwongozo wa siku"))
        SectionCard {
            val max = maxOf(1.0, w.days.maxOf { maxOf(it.spent.toDouble(), it.guide) })
            for (d in w.days) PlanBar(weekday(d.date), d.spent, d.guide, max, d.over, if (d.spent > 0) kes(d.spent) else "–", null)
        }
        if (w.byCat.isNotEmpty()) {
            SecHead(L("Where it went", "Ilikoenda"))
            TopCats(snap, w.byCat, w.spent, 3) { v -> L("${v * 100 / maxOf(1, w.spent)}% of the week", "${v * 100 / maxOf(1, w.spent)}% ya wiki") }
        }
        val notes = buildList {
            if (w.unplanned > 0) add(L("${kes(w.unplanned)} was unplanned (${w.unplanned * 100 / maxOf(1, w.spent)}%).", "${kes(w.unplanned)} ilikuwa bila mpango (${w.unplanned * 100 / maxOf(1, w.spent)}%)."))
            if (w.hasPrev) add(L("${kes(kotlin.math.abs(w.spent - w.prev))} ${if (w.spent > w.prev) "more" else "less"} than the week before (${kes(w.prev)}).",
                "${kes(kotlin.math.abs(w.spent - w.prev))} ${if (w.spent > w.prev) "zaidi ya" else "chini ya"} wiki iliyotangulia (${kes(w.prev)})."))
        }
        if (notes.isNotEmpty()) Muted(notes.joinToString(" "))
    }
}

@Composable
fun YearSheet(snap: Snapshot, core: MySalioCore, y: String, onDismiss: () -> Unit) {
    val d = Reviews.year(core, y)
    Sheet(L("$y in review", "Mwaka $y kwa muhtasari"), onDismiss) {
        if (d.rows.isEmpty()) { Muted(L("Nothing logged in $y.", "Hakuna kilichorekodiwa $y.")); return@Sheet }
        val over = d.planned.isNotEmpty() && d.leftOver < 0
        val cur = core.currentMonth
        SectionCard {
            Muted(if (d.partial) "$y ${L("so far", "hadi sasa")} · ${count(d.rows.size, "month", "months", "mwezi", "miezi")}"
                else "$y · ${count(d.rows.size, "month tracked", "months tracked", "mwezi", "miezi")}")
            Text(L("${kes(d.spent)} spent", "${kes(d.spent)} imetumika"), style = BigMoney, color = if (over) P.redInk else MaterialTheme.colorScheme.onSurface)
            val still = if (d.running) L("${monthName(cur)} is still running", "${monthName(cur)} bado unaendelea") else null
            Muted(when {
                d.planned.isNotEmpty() -> (if (over) L("${kes(-d.leftOver)} over budget", "${kes(-d.leftOver)} zaidi ya bajeti") else L("${kes(d.leftOver)} left over", "${kes(d.leftOver)} ilibaki")) +
                    L(" in finished months · ${d.within} of ${d.planned.size} months within budget", " kwenye miezi iliyoisha · miezi ${d.within} kati ya ${d.planned.size} ndani ya bajeti") + (still?.let { " · $it" } ?: "")
                still != null -> L("$still, so there's no verdict yet. Each month is judged once it ends.", "$still, kwa hiyo bado hakuna uamuzi. Kila mwezi unapimwa ukiisha.")
                else -> L("No budgets set, so there's no plan to compare with.", "Hakuna bajeti, kwa hiyo hakuna mpango wa kulinganisha.")
            })
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for ((k, v) in listOf(L("Income", "Mapato") to d.income, L("Saved", "Akiba") to d.saved, L("Bills", "Bili") to d.bills))
                Column(Modifier.weight(1f).clip(MaterialTheme.shapes.medium).background(P.chip).padding(10.dp)) {
                    Text(k, color = P.muted, style = MaterialTheme.typography.bodySmall)
                    Text(kes(v), fontWeight = FontWeight.Bold)
                }
        }
        // A one-bar chart looks unfinished: it appears once there are two months to compare
        SecHead(L("Each month", "Kila mwezi"), if (d.rows.size > 1) L("line: monthly plan", "mstari: mpango wa mwezi") else null)
        if (d.rows.size < 2) Muted(L("Your month-by-month chart starts once you have two months, in ${monthName(Dates.ymAdd(d.rows[0].ym, 1))}.",
            "Chati ya kila mwezi inaanza ukiwa na miezi miwili, ${monthName(Dates.ymAdd(d.rows[0].ym, 1))}."))
        else SectionCard {
            val max = maxOf(1.0, d.rows.maxOf { maxOf(it.spent, it.plan).toDouble() })
            for (r in d.rows) PlanBar(monthName(r.ym).take(3), r.spent, r.plan.toDouble(), max, r.plan > 0 && r.spent > r.plan, if (r.spent > 0) kes(r.spent) else "–", null)
        }
        if (d.byCat.isNotEmpty()) {
            SecHead(L("Where it went", "Ilikoenda"), L("top ${minOf(5, d.byCat.size)}", "5 bora"))
            TopCats(snap, d.byCat, d.spent, 5) { v ->
                L("${v * 100 / maxOf(1, d.spent)}% of the year", "${v * 100 / maxOf(1, d.spent)}% ya mwaka") +
                    if (d.rows.size > 1) L(" · ${kes(v / d.rows.size)} a month", " · ${kes(v / d.rows.size)} kwa mwezi") else ""
            }
        }
        val notes = buildList {
            val spentRows = d.rows.filter { it.spent > 0 }
            if (spentRows.size > 1) {
                val hi = spentRows.maxBy { it.spent }; val lo = spentRows.minBy { it.spent }
                add(L("Biggest month: ${monthName(hi.ym)} (${kes(hi.spent)}). Lightest: ${monthName(lo.ym)} (${kes(lo.spent)}).",
                    "Mwezi mkubwa: ${monthName(hi.ym)} (${kes(hi.spent)}). Mdogo: ${monthName(lo.ym)} (${kes(lo.spent)})."))
            }
            if (d.spent > 0) add(purchases(d.txCount) + if (d.rows.size > 1) L(", averaging ${kes(d.spent / d.rows.size)} a month.", ", wastani wa ${kes(d.spent / d.rows.size)} kwa mwezi.") else ".")
            if (d.unplanned > 0) add(L("${kes(d.unplanned)} was unplanned (${d.unplanned * 100 / d.spent}%).", "${kes(d.unplanned)} ilikuwa bila mpango (${d.unplanned * 100 / d.spent}%)."))
            if (d.income > 0 && d.saved > 0) add(L("You saved ${d.saved * 100 / d.income}% of your income.", "Uliweka akiba ${d.saved * 100 / d.income}% ya mapato yako."))
        }
        if (notes.isNotEmpty()) Muted(notes.joinToString(" "))
    }
}

/**
 * Last week, this month and the year, always one tap away (Home and Account). The Monday-to-Wednesday card is only a
 * reminder; these rows are the way in. [years]: how many years to list (Home 1, Account 3). Same as the web's Summaries.
 */
@Composable
fun Summaries(snap: Snapshot, core: MySalioCore, today: String, years: Int, onWeek: (String) -> Unit, onMonth: () -> Unit, onYear: (String) -> Unit) {
    val ys = (snap.live(Col.TX).mapNotNull { it.str("date")?.take(4) } + snap.live(Col.MONTHS).map { it.id.take(4) }).distinct().sortedDescending().take(years)
    if (ys.isEmpty()) return
    val mon = Dates.addDays(Reviews.weekStart(today), -7)
    val w = androidx.compose.runtime.remember(core, mon) { Reviews.week(core, mon) }
    val star = if (Device.premium) "" else " · Premium"
    SecHead(L("Summaries", "Muhtasari"))
    SectionCard(pad = false) {
        DataRow("7", L("Last week", "Wiki iliyopita"), "${shortDate(mon)} – ${shortDate(w.end)} · " + L("${kes(w.spent)} spent", "${kes(w.spent)} imetumika")) { onWeek(mon) }
        HorizontalDivider(color = P.line)
        DataRow("◔", L("This month", "Mwezi huu"), L("${monthName(core.currentMonth)} so far: what stood out", "${monthName(core.currentMonth)} hadi sasa: kilichojitokeza") + star, onMonth)
        for (y in ys) {
            HorizontalDivider(color = P.line)
            DataRow("★", L("Your $y in review", "Mwaka wako wa $y"), L("Every month side by side, with totals", "Kila mwezi bega kwa bega, pamoja na jumla") + star) { onYear(y) }
        }
    }
}
