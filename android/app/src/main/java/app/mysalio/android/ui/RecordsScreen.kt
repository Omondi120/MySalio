package app.mysalio.android.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.mysalio.android.data.Col
import app.mysalio.android.data.Defaults
import app.mysalio.android.data.L
import app.mysalio.android.data.Period
import app.mysalio.android.data.Purchases
import app.mysalio.android.data.Rec
import app.mysalio.android.data.Snapshot
import app.mysalio.android.data.catLabel
import app.mysalio.android.data.days
import app.mysalio.android.data.methodLabel
import app.mysalio.android.data.purchases
import app.mysalio.core.Dates
import app.mysalio.core.MySalioCore
import java.time.LocalDate

private const val ALL = "all"
private const val UNPLANNED = "unplanned"

/**
 * Purchases for a period (Today · Yesterday · Week · Month · Custom), filtered by Unplanned, how they were paid or a
 * category, or searched across every month. Tap a purchase to change or delete it.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RecordsScreen(snap: Snapshot, core: MySalioCore, today: String, onEdit: (Rec) -> Unit, onPremium: () -> Unit = {}, modifier: Modifier = Modifier) {
    val cal = core.calendar
    // On Free, last month stays open; the months before it are Premium (as in the one-file app)
    val freeYm = Dates.ymAdd(core.currentMonth, -1)
    val freeFrom = if (Device.premium) "" else cal.ymStart(freeYm)
    var ym by rememberSaveable { mutableStateOf(core.currentMonth) }
    var period by rememberSaveable { mutableStateOf(Period.MONTH) }
    // Kept as two dates so a custom range survives turning the phone, like the period chip that shows it
    var customFrom by rememberSaveable { mutableStateOf<String?>(null) }
    var customTo by rememberSaveable { mutableStateOf<String?>(null) }
    val custom: Pair<String, String>? = customFrom?.let { a -> customTo?.let { b -> a to b } }
    fun setCustom(v: Pair<String, String>?) { customFrom = v?.first; customTo = v?.second }
    var filter by rememberSaveable { mutableStateOf(ALL) }
    var query by rememberSaveable { mutableStateOf("") }
    var choosingRange by remember { mutableStateOf(false) }

    val current = ym == core.currentMonth
    val range = Purchases.range(period, today, custom, current)
    val everything = snap.live(Col.TX).filter { it.str("date") != null }
    val inScope = if (range == null) everything.filter { cal.ymOf(it.str("date")!!) == ym }
    else everything.filter { it.str("date")!! in range.first..range.second }

    fun catName(r: Rec) = catLabel(r.str("cat_id") ?: "", snap.get(Col.CATEGORIES, r.str("cat_id") ?: "")?.str("name"))
    // Unplanned is judged by each purchase's own month plan
    fun unplanned(r: Rec): Boolean = core.month(cal.ymOf(r.str("date")!!)).let { m -> m.hasPlan && m.cats.none { it.catId == r.str("cat_id") } }

    val q = query.trim()
    val list = when {
        q.isNotEmpty() -> everything.filter { it.str("date")!! >= freeFrom }.filter { r ->
            val hay = listOfNotNull(r.str("note"), catName(r), methodLabel(r.str("method")), r.str("method"), dayLabel(r.str("date")!!, today), monthLabel(cal.ymOf(r.str("date")!!))).joinToString(" ")
            Purchases.matches(hay, r.long("amount") ?: 0, q)
        }
        filter == ALL -> inScope
        filter == UNPLANNED -> inScope.filter(::unplanned)
        filter.startsWith("m:") -> inScope.filter { it.str("method") == filter.drop(2) }
        else -> inScope.filter { it.str("cat_id") == filter }
    }
    val byDay = list.groupBy { it.str("date")!! }.toSortedMap(compareByDescending { it })

    LazyColumn(modifier, contentPadding = PaddingValues(start = 16.dp, top = 12.dp, end = 16.dp, bottom = 96.dp)) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                // Other months: only Month and Custom make sense (Today and This week belong to the current month)
                val periods = if (current) Period.entries else listOf(Period.MONTH, Period.CUSTOM)
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    for (p in periods) {
                        val on = period == p || (p == Period.MONTH && !current && period != Period.CUSTOM)
                        FilterChip(on, onClick = {
                            if (p == Period.CUSTOM) choosingRange = true
                            else { period = p; query = ""; if (p != Period.MONTH && !current) ym = core.currentMonth }
                        }, label = { Text(periodLabel(p)) })
                    }
                }

                when {
                    range == null -> Row(verticalAlignment = Alignment.CenterVertically) {
                        val prevLocked = freeFrom.isNotEmpty() && Dates.ymAdd(ym, -1) < freeYm
                        IconButton(onClick = { if (prevLocked) onPremium() else { ym = Dates.ymAdd(ym, -1); period = Period.MONTH } }) {
                            if (prevLocked) Text("🔒", style = MaterialTheme.typography.bodySmall, modifier = Modifier.semantics { contentDescription = L("Earlier months: Premium", "Miezi ya awali: Premium") })
                            else Icon(LineIcons.Left, L("Previous month", "Mwezi uliopita"))
                        }
                        Text(monthLabel(ym), Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold,
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                        IconButton(onClick = { ym = Dates.ymAdd(ym, 1) }, enabled = !current) { Icon(LineIcons.Right, L("Next month", "Mwezi ujao")) }
                    }
                    period == Period.CUSTOM -> Row(verticalAlignment = Alignment.CenterVertically) {
                        Muted(rangeLabel(range), Modifier.weight(1f))
                        TextButton(onClick = { choosingRange = true }) { Text(L("Change", "Badilisha")) }
                    }
                    else -> Muted("${periodName(period)} · " + if (range.first == range.second) dayLabel(range.first, today) else "${shortDate(range.first)} – ${shortDate(range.second)}")
                }

                if (everything.isNotEmpty()) {
                    OutlinedTextField(
                        query, { query = it.take(60) },
                        placeholder = { Text(L("Search all purchases", "Tafuta manunuzi yote")) },
                        leadingIcon = { Icon(LineIcons.Search, null) },
                        trailingIcon = { if (q.isNotEmpty()) IconButton(onClick = { query = "" }) { Icon(LineIcons.Close, L("Clear search", "Futa utafutaji")) } },
                        singleLine = true, modifier = Modifier.fillMaxWidth(),
                    )
                }

                // Filter chips: plain on/off, hidden while searching (search has its own scope) or when there's nothing here
                if (q.isEmpty() && (inScope.isNotEmpty() || filter != ALL)) {
                    val used = inScope.mapNotNull { it.str("cat_id") }.distinct().toMutableList()
                    if (filter != ALL && filter != UNPLANNED && !filter.startsWith("m:") && filter !in used) used += filter
                    // One scrolling row, so the purchases start near the top of the screen; categories by spend, biggest first
                    used.sortByDescending { id -> inScope.filter { it.str("cat_id") == id }.sumOf { it.long("amount") ?: 0 } }
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(filter == ALL, { filter = ALL }, label = { Text(L("All", "Zote")) })
                        FilterChip(filter == UNPLANNED, { filter = UNPLANNED }, label = { Text(L("Unplanned", "Bila mpango") + " · ${inScope.count(::unplanned)}") })
                        for (m in Defaults.METHODS) FilterChip(filter == "m:$m", { filter = "m:$m" }, label = { Text(methodLabel(m)!!) })
                        for (id in used) {
                            val cat = snap.get(Col.CATEGORIES, id)
                            FilterChip(filter == id, { filter = id }, label = { Text(listOfNotNull(cat?.str("icon"), catLabel(id, cat?.str("name"))).joinToString(" ")) })
                        }
                    }
                }

                val total = list.sumOf { it.long("amount") ?: 0 }
                when {
                    q.isNotEmpty() && freeFrom.isNotEmpty() -> {
                        Muted(if (list.isEmpty()) L("No matches since ${shortDate(freeFrom)}", "Hakuna matokeo tangu ${shortDate(freeFrom)}")
                            else L("${list.size} ${if (list.size == 1) "match" else "matches"} since ${shortDate(freeFrom)} · ${kes(total)}", "Matokeo ${list.size} tangu ${shortDate(freeFrom)} · ${kes(total)}"))
                        TextButton(onClick = onPremium) { Text(L("Search all months with Premium ›", "Tafuta miezi yote kwa Premium ›")) }
                    }
                    q.isNotEmpty() -> Muted(if (list.isEmpty()) L("No matches in all months", "Hakuna matokeo katika miezi yote")
                        else L("${list.size} ${if (list.size == 1) "match" else "matches"} in all months · ${kes(total)}", "Matokeo ${list.size} katika miezi yote · ${kes(total)}"))
                    list.isNotEmpty() -> Muted("${purchases(list.size)} · ${kes(total)}")
                }
            }
        }

        if (list.isEmpty()) item {
            Muted(
                when {
                    q.isNotEmpty() -> L("Nothing matches “$q”. Try a shorter word, a category or an amount.", "Hakuna kinacholingana na “$q”. Jaribu neno fupi, kategoria au kiasi.")
                    range == null -> L("No spending here for ${monthLabel(ym)}. Tap + to add some.", "Hakuna matumizi hapa kwa ${monthLabel(ym)}. Gusa + kuongeza.")
                    else -> L("No spending here for this period. Tap + to add some.", "Hakuna matumizi hapa kwa kipindi hiki. Gusa + kuongeza.")
                },
                Modifier.padding(vertical = 24.dp),
            )
        }

        for ((day, dayList) in byDay) {
            item(key = "h$day") {
                Row(Modifier.fillMaxWidth().readTogether().asHeading().padding(top = 16.dp, bottom = 4.dp)) {
                    Text(dayLabel(day, today), Modifier.weight(1f), fontWeight = FontWeight.SemiBold)
                    Muted("${purchases(dayList.size)} · ${kes(dayList.sumOf { it.long("amount") ?: 0 })}")
                }
                HorizontalDivider()
            }
            items(dayList.sortedByDescending { it.updatedAt }, key = { it.id }) { r ->
                val cat = snap.get(Col.CATEGORIES, r.str("cat_id") ?: "")
                val name = catName(r)
                Row(
                    Modifier.fillMaxWidth().clickable { onEdit(r) }.padding(vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    CatBadge(cat)
                    Column(Modifier.weight(1f)) {
                        Text(r.str("note") ?: name)
                        Muted(listOfNotNull(
                            name.takeIf { r.str("note") != null },
                            methodLabel(r.str("method")),
                            L("unplanned", "bila mpango").takeIf { unplanned(r) },
                        ).joinToString(" · "))
                    }
                    Text(kes(r.long("amount") ?: 0), fontWeight = FontWeight.Medium)
                }
            }
        }
    }

    if (choosingRange) RangeSheet(
        snap, core, today, current = if (period == Period.CUSTOM) custom else null, minDate = freeFrom, onPremium = onPremium,
        // On Free a range can't reach before last month: it starts where the free months start
        onApply = { r -> setCustom((if (r.first < freeFrom) freeFrom else r.first).let { s -> s to maxOf(s, r.second) }); period = Period.CUSTOM; query = ""; choosingRange = false },
        onClear = { setCustom(null); period = Period.MONTH; choosingRange = false },
        onDismiss = { choosingRange = false },
    )
}

private fun periodLabel(p: Period) = p.label
private fun periodName(p: Period) = p.full

private fun rangeLabel(r: Pair<String, String>) =
    if (r.first == r.second) shortDate(r.first) else "${shortDate(r.first)} – ${shortDate(r.second)} · ${days(Purchases.daysBetween(r.first, r.second))}"

/** Custom range: quick picks, or any from–to dates from the phone's calendar. */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun RangeSheet(
    snap: Snapshot, core: MySalioCore, today: String, current: Pair<String, String>?, minDate: String, onPremium: () -> Unit,
    onApply: (Pair<String, String>) -> Unit, onClear: () -> Unit, onDismiss: () -> Unit,
) {
    val t = LocalDate.parse(today)
    var draft by remember { mutableStateOf(current ?: (t.minusDays(13).toString() to today)) }
    var picking by remember { mutableStateOf(false) }
    val prev = Dates.ymAdd(core.currentMonth, -1)
    val lastWeek = LocalDate.parse(Purchases.weekStart(today)).minusDays(7)
    val picks = listOf(
        L("Last 7 days", "Siku 7 zilizopita") to (t.minusDays(6).toString() to today),
        L("Last 30 days", "Siku 30 zilizopita") to (t.minusDays(29).toString() to today),
        L("Last week", "Wiki iliyopita") to (lastWeek.toString() to lastWeek.plusDays(6).toString()),
        monthName(prev) to (core.calendar.ymStart(prev) to core.calendar.ymEnd(prev)),
        L("This year", "Mwaka huu") to ("${today.take(4)}-01-01" to today),
    )
    val n = snap.live(Col.TX).count { (it.str("date") ?: "") in draft.first..draft.second }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.padding(horizontal = 20.dp).padding(bottom = 16.dp).navigationBarsPadding(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(L("Custom range", "Tarehe ulizochagua"), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
            Muted(L("Records will show only spending between these dates.", "Rekodi zitaonyesha matumizi kati ya tarehe hizi tu.") +
                if (minDate.isNotEmpty()) L(" Dates before ${shortDate(minDate)} are part of Premium.", " Tarehe kabla ya ${shortDate(minDate)} ni sehemu ya Premium.") else "")
            if (minDate.isNotEmpty()) TextButton(onClick = onPremium) { Text(L("See plans", "Ona mipango")) }
            OutlinedButton(onClick = { picking = true }, Modifier.fillMaxWidth()) {
                Icon(LineIcons.Calendar, null)
                Text("  ${shortDate(draft.first)} – ${shortDate(draft.second)}")
            }
            Muted("${days(Purchases.daysBetween(draft.first, draft.second))} · ${purchases(n)}")
            Text(L("Quick picks", "Chaguo za haraka"), style = MaterialTheme.typography.labelLarge)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                for ((label, r) in picks) FilterChip(draft == r, { draft = r }, label = { Text(label) })
            }
            Button(onClick = { onApply(draft) }, Modifier.fillMaxWidth()) { Text(L("Show this range", "Onyesha tarehe hizi")) }
            if (current != null) TextButton(onClick = onClear, Modifier.fillMaxWidth()) { Text(L("Clear custom range", "Ondoa tarehe ulizochagua")) }
        }
    }
    if (picking) RangePickerDialog(draft, today, onPick = { draft = it }, onDismiss = { picking = false })
}
