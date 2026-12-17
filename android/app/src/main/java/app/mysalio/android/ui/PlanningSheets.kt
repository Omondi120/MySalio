package app.mysalio.android.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.size
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.mysalio.android.data.BudgetMapper
import app.mysalio.android.data.Col
import app.mysalio.android.data.Defaults
import app.mysalio.android.data.L
import app.mysalio.android.data.Planning
import app.mysalio.android.data.Rec
import app.mysalio.android.data.Snapshot
import app.mysalio.android.data.Store
import app.mysalio.android.data.catLabel
import app.mysalio.android.data.count
import app.mysalio.core.Dates
import app.mysalio.core.GoalProgress
import app.mysalio.core.GoalState
import app.mysalio.core.MySalioCore
import java.util.UUID

private fun newId() = UUID.randomUUID().toString()
private fun months(n: Int) = count(n, "month", "months", "mwezi", "miezi")

/** A bottom sheet with a title, scrolling content and room above the navigation bar. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun Sheet(title: String, onDismiss: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(
            Modifier.rise(60).padding(horizontal = 20.dp).padding(bottom = 16.dp).navigationBarsPadding().verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
            content()
        }
    }
}

/* ---------- Month setup ---------- */

/** Plan a month: copy the last plan (with this month's income), the quick setup (payday, income, big bills, then a suggested plan), or start blank. */
@Composable
fun SetupCard(snap: Snapshot, store: Store, core: MySalioCore, ym: String, notify: Notify) {
    val prev = Planning.prevPlan(snap, ym)
    var income by rememberText(prev?.let { snap.get(Col.MONTHS, it)?.long("income") }?.takeIf { it > 0 }?.toString() ?: "")
    val inc = parseKes(income) ?: 0
    val cal = core.calendar
    var quickSetup by remember { mutableStateOf(false) }

    fun create(lines: List<Pair<String, Map<String, Any?>>>, msg: String) {
        store.put(Col.MONTHS, ym, mapOf("ym" to ym, "income" to inc))
        // Ids by month and source line: copying twice (or on two devices) can't double the plan
        lines.forEachIndexed { i, (key, l) -> store.put(Col.LINES, Planning.lineId(ym, key), l + mapOf("ym" to ym, "position" to i.toLong())) }
        notify(msg, null)
    }

    SectionCard {
        Text(L("Plan ${monthLabel(ym)}", "Panga ${monthLabel(ym)}"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        Muted("${shortDate(cal.ymStart(ym))} – ${shortDate(cal.ymEnd(ym))} · ${monthStarts(cal.startDay)}" +
            if (cal.startDay == 1) L(". Paid on another day? Change it in Account.", ". Unalipwa siku nyingine? Badilisha kwenye Akaunti.") else "")
        KesField(income, { income = it }, L("Expected income this month", "Mapato unayotarajia mwezi huu"))
        // Only copying needs the income typed here (the quick setup asks for it itself)
        if (inc == 0L && prev != null) Muted(L("Type your income to copy ${monthLabel(prev)}", "Andika mapato yako ili kunakili ${monthLabel(prev)}"))
        if (prev != null) Button(onClick = {
            create(Planning.copyLines(BudgetMapper.linesOf(snap, prev)), L("${monthLabel(ym)} planned", "${monthLabel(ym)} imepangwa"))
        }, enabled = inc > 0, modifier = Modifier.fillMaxWidth()) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(L("Copy ${monthLabel(prev)}", "Nakili ${monthLabel(prev)}"))
                Text(L("Same bills, limits and savings. Bills reset to not paid.", "Bili, vikomo na akiba zilezile. Bili zinarudi kuwa hazijalipwa."), style = MaterialTheme.typography.labelSmall)
            }
        }
        // The same quick setup as Home's: it asks for the income itself, so it never waits on the box above
        val quick = @Composable {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(L("Set up in a minute", "Panga kwa dakika moja"))
                Text(L("Payday, income and your big bills, then a suggested plan to adjust.", "Mshahara, mapato na bili zako kubwa, kisha mpango wa kuanzia wa kurekebisha."), style = MaterialTheme.typography.labelSmall)
            }
        }
        if (prev == null) Button(onClick = { quickSetup = true }, modifier = Modifier.fillMaxWidth()) { quick() }
        else OutlinedButton(onClick = { quickSetup = true }, modifier = Modifier.fillMaxWidth()) { quick() }
        TextButton(onClick = { create(emptyList(), L("${monthLabel(ym)} started", "${monthLabel(ym)} imeanzishwa")) }, Modifier.fillMaxWidth()) {
            Text(L("Start blank", "Anza bila kitu"))
        }
    }
    if (quickSetup) QuickSetup(snap, store, core, onDone = { quickSetup = false; notify(it, null) }, onDismiss = { quickSetup = false })
}

/* ---------- Extra income ---------- */

@Composable
fun ExtraIncomeDialog(store: Store, ym: String, date: String, notify: Notify, onDismiss: () -> Unit) {
    var amount by rememberText()
    var note by rememberText()
    FormDialog(L("Extra income", "Mapato ya ziada"), canSave = (parseKes(amount) ?: 0) > 0, onSave = {
        val a = parseKes(amount)!!
        store.put(Col.EXTRA, newId(), mapOf("ym" to ym, "amount" to a, "note" to note.trim().ifEmpty { null }, "date" to date))
        notify(L("${kes(a)} added to income", "${kes(a)} imeongezwa kwenye mapato"), null)
    }, onDismiss = onDismiss) {
        KesField(amount, { amount = it }, L("Amount", "Kiasi"))
        OutlinedTextField(note, { note = it.take(60) }, label = { Text(L("Note (optional), e.g. Side gig, bonus", "Maelezo (si lazima), mf. Kazi ya ziada, bonasi")) }, singleLine = true)
    }
}

/** The month's extra income, each removable with Undo. */
@Composable
fun ExtraRows(snap: Snapshot, store: Store, ym: String, notify: Notify) {
    for (x in snap.live(Col.EXTRA).filter { it.str("ym") == ym }.sortedBy { it.str("date") }) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(x.str("note") ?: L("Extra income", "Mapato ya ziada"))
                x.str("date")?.let { Muted(shortDate(it)) }
            }
            Text("+ ${kes(x.long("amount") ?: 0)}")
            IconButton(onClick = {
                val was = x.fields
                store.delete(Col.EXTRA, x.id)
                notify(L("Extra income removed", "Mapato ya ziada yameondolewa")) { store.put(Col.EXTRA, x.id, was) }
            }) { Icon(LineIcons.Close, L("Remove", "Ondoa")) }
        }
    }
}

/* ---------- Carry over ---------- */

/** One row under the limits saying which categories carry over. */
@Composable
fun CarryRow(snap: Snapshot, core: MySalioCore, ym: String, onOpen: () -> Unit) {
    val on = core.month(ym).cats.filter { snap.get(Col.CATEGORIES, it.catId)?.bool("carry") == true }
        .map { catLabel(it.catId, snap.get(Col.CATEGORIES, it.catId)?.str("name")) }
    Row(Modifier.fillMaxWidth().clickable(onClick = onOpen).heightIn(min = 48.dp).padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(L("Carry over what's left", "Hamisha kilichobaki"), fontWeight = FontWeight.Medium)
            Muted(if (on.isNotEmpty()) on.joinToString(", ") else L("Off · unspent money stays in its month", "Imezimwa · pesa isiyotumika inabaki mwezi wake"))
        }
        Text(if (on.isNotEmpty()) L("Change", "Badilisha") else L("Set up", "Weka"), color = P.okInk, fontWeight = FontWeight.Medium)
    }
}

@Composable
fun CarrySheet(snap: Snapshot, store: Store, core: MySalioCore, ym: String, onDismiss: () -> Unit) {
    val prev = monthName(Dates.ymAdd(ym, -1))
    Sheet(L("Carry over what's left", "Hamisha kilichobaki"), onDismiss) {
        Muted(L("Turn it on for a category and whatever it doesn't use moves into next month's limit. It only adds room in that category: your income and Safe to spend don't change.",
            "Iwashe kwa kategoria, na kisichotumika kitaongezwa kwenye kikomo cha mwezi ujao. Inaongeza nafasi kwenye kategoria hiyo tu: mapato na Salama kutumia havibadiliki."))
        val cats = core.month(ym).cats
        if (cats.isEmpty()) Muted(L("Add a spending limit first.", "Weka kikomo cha matumizi kwanza."))
        for (x in cats) {
            val k = snap.get(Col.CATEGORIES, x.catId) ?: continue
            Row(Modifier.toggleRow(k.bool("carry")) { store.patch(Col.CATEGORIES, k.id, mapOf("carry" to it)) }, verticalAlignment = Alignment.CenterVertically) {
                CatBadge(k)
                Column(Modifier.weight(1f).padding(start = 12.dp)) {
                    Text(catLabel(k.id, k.str("name")))
                    Muted(if (x.carried > 0) L("+${kes(x.carried)} from $prev this month", "+${kes(x.carried)} kutoka $prev mwezi huu") else L("Limit ${kes(x.planned)}", "Kikomo ${kes(x.planned)}"))
                }
                Switch(k.bool("carry"), null)
            }
        }
        TextButton(onClick = onDismiss, Modifier.fillMaxWidth()) { Text(L("Done", "Imekamilika")) }
    }
}

/* ---------- Categories ---------- */

@Composable
fun CategoriesSheet(snap: Snapshot, core: MySalioCore, ym: String, onEdit: (Rec?) -> Unit, onDismiss: () -> Unit) {
    val c = core.month(ym)
    val rows = snap.live(Col.CATEGORIES).sortedBy { it.long("position") ?: Long.MAX_VALUE }.sortedByDescending { c.byCat[it.id] ?: 0 }
    Sheet(L("Categories", "Kategoria"), onDismiss) {
        val hidden = rows.count { it.bool("hidden") }
        Muted(L("${rows.size} categories · ${c.cats.size} with a limit", "Kategoria ${rows.size} · ${c.cats.size} zina kikomo") +
            if (hidden > 0) L(" · $hidden hidden from Add spending", " · $hidden zimefichwa") else "")
        for (cat in rows) {
            val v = c.byCat[cat.id] ?: 0
            val lim = c.cats.firstOrNull { it.catId == cat.id }
            val st = when {
                lim != null && lim.pct > 100 -> L("Over its limit", "Imezidi kikomo")
                lim != null -> L("${kes(lim.left)} left of ${kes(lim.limit)}", "${kes(lim.left)} imebaki kati ya ${kes(lim.limit)}")
                v > 0 -> L("Unplanned: no limit", "Bila mpango: hakuna kikomo")
                else -> L("Not used this month", "Haijatumika mwezi huu")
            } + if (cat.bool("hidden")) L(" · hidden", " · imefichwa") else ""
            Row(Modifier.fillMaxWidth().clickable { onEdit(cat) }.heightIn(min = 48.dp).padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                CatBadge(cat)
                Column(Modifier.weight(1f).padding(start = 12.dp)) {
                    Text(catLabel(cat.id, cat.str("name")))
                    Text(st, style = MaterialTheme.typography.bodyMedium, color = if (lim != null && lim.pct > 100) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Text(if (v > 0) kes(v) else "–")
            }
        }
        OutlinedButton(onClick = { onEdit(null) }, Modifier.fillMaxWidth()) { Text(L("New category", "Kategoria mpya")) }
    }
}

private val builtIn = Defaults.CATEGORIES.map { it.first.first }.toSet()

/** The colours a category can take: the starting categories' own. */
private val CAT_COLORS = Defaults.CATEGORIES.map { it.second }

/** New or edit a category: name, emoji (your own categories), and hiding it from Add spending (past purchases stay). */
@Composable
fun CategoryDialog(snap: Snapshot, store: Store, rec: Rec?, onDismiss: () -> Unit) {
    var name by rememberText(rec?.let { catLabel(it.id, it.str("name")) } ?: "")
    var icon by rememberText(rec?.str("icon") ?: "🏷️")
    var hidden by remember { mutableStateOf(rec?.bool("hidden") == true) }
    // A new category takes the next colour not already in use
    var color by remember {
        mutableStateOf(rec?.str("color") ?: CAT_COLORS.firstOrNull { c -> snap.live(Col.CATEGORIES).none { it.str("color").equals(c, true) } } ?: CAT_COLORS[0])
    }
    FormDialog(if (rec == null) L("New category", "Kategoria mpya") else L("Edit category", "Badilisha kategoria"), canSave = name.isNotBlank(), onSave = {
        if (rec == null) {
            val pos = (snap.live(Col.CATEGORIES).maxOfOrNull { it.long("position") ?: 0 } ?: 0) + 1
            store.put(Col.CATEGORIES, newId(), mapOf("name" to name.trim(), "icon" to icon.trim().ifEmpty { "🏷️" }, "color" to color, "position" to pos))
        } else {
            // A built-in name shown in Kiswahili isn't saved as a rename unless it was changed
            val newName = if (name.trim() == catLabel(rec.id, rec.str("name"))) rec.str("name") else name.trim()
            store.patch(Col.CATEGORIES, rec.id, buildMap {
                put("name", newName); put("hidden", hidden); put("color", color)
                if (rec.id !in builtIn) put("icon", icon.trim().ifEmpty { "🏷️" })
            })
        }
    }, onDismiss = onDismiss) {
        OutlinedTextField(name, { name = it.take(30) }, label = { Text(L("Name, e.g. Church & giving", "Jina, mf. Kanisa na sadaka")) }, singleLine = true)
        if (rec == null || rec.id !in builtIn) OutlinedTextField(icon, { icon = it.take(4) }, label = { Text(L("Icon (emoji)", "Alama (emoji)")) }, singleLine = true)
        Text(L("Colour", "Rangi"))
        // 8 swatches must fit a 360dp-wide phone, so they stay 40dp; each says which it is and whether it's chosen
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            CAT_COLORS.forEachIndexed { i, hex ->
                val c = Color(android.graphics.Color.parseColor(hex))
                val on = hex.equals(color, true)
                androidx.compose.foundation.layout.Box(
                    Modifier.size(40.dp).clip(androidx.compose.foundation.shape.CircleShape).background(c)
                        .border(if (on) 3.dp else 0.dp, if (on) MaterialTheme.colorScheme.onSurface else Color.Transparent, androidx.compose.foundation.shape.CircleShape)
                        .choice(on) { color = hex }.named(L("Colour ${i + 1} of ${CAT_COLORS.size}", "Rangi ${i + 1} kati ya ${CAT_COLORS.size}")),
                    contentAlignment = Alignment.Center,
                ) { if (on) Text("✓", color = Color.White, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, modifier = Modifier.silent()) }
            }
        }
        if (rec != null) Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.toggleRow(hidden) { hidden = it }) {
            Column(Modifier.weight(1f)) {
                Text(L("Hide from Add spending", "Ficha kwenye Ongeza matumizi"))
                Muted(L("Past purchases are kept", "Manunuzi ya zamani yanabaki"))
            }
            Switch(hidden, null)
        }
    }
}

/* ---------- Savings goals ---------- */

fun goalStatus(p: GoalProgress, by: String?): String = when (p.state) {
    GoalState.REACHED -> L("Reached", "Limefikiwa")
    GoalState.SHORT -> L("${kes(p.left)} short at ${monthLabel(by!!)}", "Pungufu ${kes(p.left)} ${monthLabel(by)}")
    GoalState.ON_TRACK -> L("On track for ${monthLabel(by!!)}", "Uko kwenye mstari kwa ${monthLabel(by)}")
    GoalState.BEHIND -> if (p.monthly > 0) L("Behind: needs ${kes(p.need)} a month", "Nyuma: inahitaji ${kes(p.need)} kwa mwezi") else L("Needs ${kes(p.need)} a month", "Inahitaji ${kes(p.need)} kwa mwezi")
    GoalState.ETA -> L("Reached around ${monthLabel(p.eta!!)} at this rate", "Litafikiwa karibu ${monthLabel(p.eta!!)} kwa kasi hii")
    GoalState.NOTHING -> L("Nothing going in each month yet", "Hakuna kinachowekwa kila mwezi bado")
}

@Composable
private fun tone(p: GoalProgress): Color = when (p.state) {
    GoalState.SHORT -> P.redInk
    GoalState.BEHIND, GoalState.NOTHING -> P.amberInk
    else -> P.okInk
}

fun progressOf(core: MySalioCore, id: String): GoalProgress? = core.budget.goals.firstOrNull { it.id == id }?.let(core::goalProgress)

@Composable
fun GoalRow(g: Rec, p: GoalProgress, onClick: () -> Unit) {
    Column(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row {
            Text(g.str("name") ?: "", Modifier.weight(1f), fontWeight = FontWeight.SemiBold)
            Text("${p.pct.toInt()}%")
        }
        val grown = growTo((p.pct / 100).toFloat().coerceIn(0f, 1f)); LinearProgressIndicator(progress = { grown }, Modifier.fillMaxWidth(), color = if (p.state == GoalState.SHORT) P.red else P.ok)
        Muted("${kes(p.saved)} " + L("of", "kati ya") + " ${kes(g.long("target") ?: 0)}" + (g.str("by_ym")?.let { " · " + L("by", "kufikia") + " ${monthLabel(it)}" } ?: ""))
        Text(goalStatus(p, g.str("by_ym")), color = tone(p), style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
fun GoalsSheet(snap: Snapshot, core: MySalioCore, onOpen: (String) -> Unit, onNew: () -> Unit, onDismiss: () -> Unit) {
    val goals = snap.live(Col.GOALS).sortedBy { it.updatedAt }
    Sheet(L("Savings goals", "Malengo ya akiba"), onDismiss) {
        if (goals.isEmpty()) {
            Text(L("Save for something specific", "Weka akiba kwa jambo maalum"), fontWeight = FontWeight.SemiBold)
            Muted(L("An emergency fund, school fees, a new phone. Set a target and a date, link a monthly savings line, and see how close you are.",
                "Akiba ya dharura, karo, simu mpya. Weka lengo na tarehe, unganisha akiba ya kila mwezi, na uone umefika wapi."))
        } else {
            val ps = goals.mapNotNull { g -> progressOf(core, g.id)?.let { g to it } }
            Text(kes(ps.sumOf { it.second.saved }), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
            Muted(L("saved towards ${goals.size} ${if (goals.size == 1) "goal" else "goals"}, ${kes(goals.sumOf { it.long("target") ?: 0 })} in all. Tap a goal to add money or change it.",
                "zimewekwa kwa malengo ${goals.size}, ${kes(goals.sumOf { it.long("target") ?: 0 })} kwa jumla. Gusa lengo kuongeza pesa au kulibadilisha."))
            for ((g, p) in ps) { GoalRow(g, p) { onOpen(g.id) }; HorizontalDivider() }
        }
        Button(onClick = onNew, Modifier.fillMaxWidth()) { Text(L("New goal", "Lengo jipya")) }
    }
}

@Composable
fun GoalSheet(
    snap: Snapshot, store: Store, core: MySalioCore, id: String, notify: Notify,
    onEdit: () -> Unit, onMove: (Int) -> Unit, onFund: () -> Unit, onDismiss: () -> Unit,
) {
    val g = snap.get(Col.GOALS, id) ?: return closeLater(onDismiss)
    val p = progressOf(core, id) ?: return closeLater(onDismiss)
    val cur = core.currentMonth
    val target = g.long("target") ?: 0
    val by = g.str("by_ym")
    var confirmDelete by remember { mutableStateOf(false) }
    Sheet(g.str("name") ?: "", onDismiss) {
        Row(verticalAlignment = Alignment.Bottom) {
            Text(kes(p.saved), Modifier.weight(1f), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.SemiBold)
            Text("${p.pct.toInt()}%", fontWeight = FontWeight.SemiBold)
        }
        val grown = growTo((p.pct / 100).toFloat().coerceIn(0f, 1f)); LinearProgressIndicator(progress = { grown }, Modifier.fillMaxWidth(), color = if (p.state == GoalState.SHORT) P.red else P.ok)
        Muted((if (p.left > 0) L("${kes(p.left)} to go of ${kes(target)}", "${kes(p.left)} zimebaki kati ya ${kes(target)}") else L("You reached ${kes(target)}", "Umefikia ${kes(target)}")) +
            (by?.let { " · " + L("target", "lengo") + " ${monthLabel(it)}" } ?: ""))
        Text(goalStatus(p, by), color = tone(p), fontWeight = FontWeight.Medium)
        if (p.left > 0) {
            AmountRow(L("Going in this month", "Inawekwa mwezi huu"), if (p.monthly > 0) kes(p.monthly) else L("Nothing planned yet", "Hakuna kilichopangwa"))
            if (by != null) AmountRow(L("Months left", "Miezi iliyobaki"), if ((p.monthsLeft ?: 0) > 0) months(p.monthsLeft!!) else L("None", "Hakuna"))
            p.eta?.let { AmountRow(L("At this rate, reached by", "Kwa kasi hii, litafikiwa"), monthLabel(it)) }
            if (snap.get(Col.MONTHS, cur) != null || BudgetMapper.linesOf(snap, cur).isNotEmpty())
                OutlinedButton(onClick = onFund, Modifier.fillMaxWidth()) {
                    Text(if (p.monthly > 0) L("Change the monthly amount", "Badilisha kiasi cha kila mwezi")
                    else L("Save for it every month", "Weka akiba kila mwezi") + if (by != null && p.need > 0) " (${kes(p.need)})" else "")
                }
            else Muted(L("Plan ${monthLabel(cur)} in Budget to save for this goal every month.", "Panga ${monthLabel(cur)} kwenye Bajeti ili kuweka akiba kwa lengo hili kila mwezi."))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = { onMove(1) }, Modifier.weight(1f)) { Text(L("Add money", "Ongeza pesa")) }
            OutlinedButton(onClick = { onMove(-1) }, Modifier.weight(1f), enabled = p.saved > 0) { Text(L("Take out", "Toa")) }
        }

        // Where the money came from, newest first
        data class H(val date: String, val title: String, val sub: String, val v: Long, val move: Rec?)
        val hist = buildList {
            snap.live(Col.GOAL_MOVES).filter { it.str("goal_id") == id }.forEach {
                val v = it.long("amount") ?: 0
                add(H(it.str("date") ?: "", it.str("note") ?: if (v > 0) L("Added", "Imeongezwa") else L("Taken out", "Imetolewa"), it.str("date")?.let(::shortDate) ?: "", v, it))
            }
            snap.live(Col.LINES).filter { it.str("goal_id") == id && it.str("type") == "save" && (it.str("ym") ?: "9") <= cur && (it.long("amount") ?: 0) > 0 }.forEach {
                add(H(it.str("ym") + "-01", "${it.str("name") ?: L("Savings", "Akiba")} · ${monthLabel(it.str("ym")!!)}", L("Monthly savings line", "Akiba ya kila mwezi"), it.long("amount") ?: 0, null))
            }
        }.sortedByDescending { it.date } + listOfNotNull((g.long("start") ?: 0).takeIf { it > 0 }?.let { H("", L("Already saved when you started", "Ulichokuwa nacho ulipoanza"), L("Starting amount", "Kiasi cha kuanzia"), it, null) })
        if (hist.isNotEmpty()) {
            Text(L("History", "Historia"), fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 8.dp))
            for (h in hist) Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) { Text(h.title); Muted(h.sub) }
                Text((if (h.v < 0) "− " else "+ ") + kes(kotlin.math.abs(h.v)), color = if (h.v < 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface)
                if (h.move != null) IconButton(onClick = {
                    val m = h.move
                    store.delete(Col.GOAL_MOVES, m.id)
                    notify(L("Entry removed", "Imeondolewa")) { store.put(Col.GOAL_MOVES, m.id, m.fields) }
                }) { Icon(LineIcons.Close, L("Remove this entry", "Ondoa hiki")) }
            }
        }
        OutlinedButton(onClick = onEdit, Modifier.fillMaxWidth()) { Text(L("Edit goal", "Badilisha lengo")) }
        TextButton(onClick = { confirmDelete = true }, Modifier.fillMaxWidth()) { Text(L("Delete this goal", "Futa lengo hili"), color = MaterialTheme.colorScheme.error) }
    }
    if (confirmDelete) ConfirmDialog(
        L("Delete ${g.str("name")}?", "Futa ${g.str("name")}?"),
        L("The goal and its history go. Savings lines linked to it stay in Budget as ordinary savings.", "Lengo na historia yake vitaondoka. Akiba zilizounganishwa zinabaki kwenye Bajeti kama akiba za kawaida."),
        L("Delete goal", "Futa lengo"),
        onConfirm = {
            val moves = snap.live(Col.GOAL_MOVES).filter { it.str("goal_id") == id }
            val linked = snap.live(Col.LINES).filter { it.str("goal_id") == id }
            store.delete(Col.GOALS, id)
            moves.forEach { store.delete(Col.GOAL_MOVES, it.id) }
            linked.forEach { store.patch(Col.LINES, it.id, mapOf("goal_id" to null)) }
            onDismiss()
            notify(L("Goal deleted", "Lengo limefutwa")) {
                store.put(Col.GOALS, id, g.fields)
                moves.forEach { store.put(Col.GOAL_MOVES, it.id, it.fields) }
                linked.forEach { store.patch(Col.LINES, it.id, mapOf("goal_id" to id)) }
            }
        },
        onDismiss = { confirmDelete = false },
    )
}

/** New or edit a goal; a new one can add a monthly savings line sized to reach it, never more than the plan has free. */
@Composable
fun GoalEditDialog(snap: Snapshot, store: Store, core: MySalioCore, id: String?, onSaved: (String) -> Unit, onDismiss: () -> Unit) {
    val g = id?.let { snap.get(Col.GOALS, it) }
    val cur = core.currentMonth
    var name by rememberText(g?.str("name") ?: "")
    var target by rememberText(g?.long("target")?.toString() ?: "")
    var start by rememberText(g?.long("start")?.takeIf { it > 0 }?.toString() ?: "")
    var by by remember { mutableStateOf(g?.str("by_ym")) }
    val planned = snap.get(Col.MONTHS, cur) != null
    var addLine by remember { mutableStateOf(true) }
    val t = parseKes(target) ?: 0
    val st = parseKes(start) ?: 0
    val per = Planning.perMonth(t, st, by, cur)
    val c = core.month(cur)
    val free = if (c.hasPlan) maxOf(0L, c.unallocated) else 0L
    val lineAmt = Planning.lineAmount(per, free)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (g != null) L("Edit goal", "Badilisha lengo") else L("New savings goal", "Lengo jipya la akiba")) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(name, { name = it.take(40) }, label = { Text(L("What are you saving for?", "Unaweka akiba kwa ajili ya nini?")) },
                    placeholder = { Text(L("e.g. Emergency fund, school fees", "mf. Akiba ya dharura, karo")) }, singleLine = true)
                KesField(target, { target = it }, L("Target", "Lengo"))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(L("By", "Kufikia"), Modifier.weight(1f))
                    if (by == null) TextButton(onClick = { by = Dates.ymAdd(cur, 12) }) { Text(L("No date · add one", "Hakuna tarehe · weka")) }
                    else {
                        IconButton(onClick = { by = Dates.ymAdd(by!!, -1) }, enabled = by!! > Dates.ymAdd(cur, 1)) { Icon(LineIcons.Left, L("Earlier", "Mapema")) }
                        Text(monthLabel(by!!))
                        IconButton(onClick = { by = Dates.ymAdd(by!!, 1) }) { Icon(LineIcons.Right, L("Later", "Baadaye")) }
                        IconButton(onClick = { by = null }) { Icon(LineIcons.Close, L("No date", "Hakuna tarehe")) }
                    }
                }
                KesField(start, { start = it }, L("Already saved (optional)", "Ulichonacho tayari (si lazima)"))
                if (t > 0) Muted(when {
                    t - st <= 0 -> L("You already have enough saved for this.", "Tayari una akiba ya kutosha kwa hili.")
                    per > 0 -> L("About ${kes(per)} a month gets you there by ${monthLabel(by!!)}.", "Takriban ${kes(per)} kwa mwezi itakufikisha ${monthLabel(by!!)}.")
                    else -> L("${kes(t - st)} to go. Add a date to see how much to save each month.", "${kes(t - st)} zimebaki. Weka tarehe uone kiasi cha kila mwezi.")
                })
                if (g == null && planned) Row(verticalAlignment = Alignment.Top, modifier = Modifier.toggleRow(addLine, switch = false) { addLine = it }) {
                    Checkbox(addLine, null)
                    Column {
                        Text(L("Add a monthly savings line for it in Budget", "Ongeza akiba ya kila mwezi kwenye Bajeti"))
                        Muted(when {
                            per == 0L -> L("You can set the amount in Budget", "Unaweza kuweka kiasi kwenye Bajeti")
                            lineAmt < per && lineAmt > 0 -> L("${kes(lineAmt)} a month: that's all your ${monthName(cur)} plan has free (raise it later in Budget)", "${kes(lineAmt)} kwa mwezi: ndicho mpango wako wa ${monthName(cur)} unacho bila kazi")
                            lineAmt < per -> L("Your ${monthName(cur)} plan has nothing free, so it starts at KES 0. Lower a limit to fund it.", "Mpango wako wa ${monthName(cur)} hauna nafasi, kwa hiyo unaanza na KES 0. Punguza kikomo ili kuufadhili.")
                            else -> L("${kes(per)} a month, starting ${monthName(cur)}", "${kes(per)} kwa mwezi, kuanzia ${monthName(cur)}")
                        })
                    }
                }
            }
        },
        confirmButton = {
            TextButton(enabled = name.isNotBlank() && t > 0, onClick = {
                val f = mapOf("name" to name.trim(), "target" to t, "start" to st, "by_ym" to by)
                val gid = g?.id ?: newId()
                if (g != null) store.patch(Col.GOALS, gid, f)
                else {
                    store.put(Col.GOALS, gid, f)
                    if (planned && addLine) store.put(Col.LINES, newId(), mapOf("ym" to cur, "type" to "save", "name" to name.trim(), "amount" to lineAmt,
                        "goal_id" to gid, "position" to BudgetMapper.linesOf(snap, cur).size.toLong()))
                }
                onSaved(gid)
            }) { Text(if (g != null) L("Save changes", "Hifadhi") else L("Create goal", "Unda lengo")) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(L("Cancel", "Ghairi")) } },
    )
}

/** Add money to a goal or take some out: one-off amounts outside the monthly plan. */
@Composable
fun GoalMoveDialog(snap: Snapshot, store: Store, core: MySalioCore, id: String, sign: Int, today: String, notify: Notify, onDismiss: () -> Unit) {
    val g = snap.get(Col.GOALS, id) ?: return closeLater(onDismiss)
    val before = progressOf(core, id) ?: return closeLater(onDismiss)
    var amount by rememberText()
    var note by rememberText()
    val a = parseKes(amount) ?: 0
    val tooMuch = sign < 0 && a > before.saved
    FormDialog(if (sign > 0) L("Add to ${g.str("name")}", "Ongeza kwa ${g.str("name")}") else L("Take out of ${g.str("name")}", "Toa kutoka ${g.str("name")}"),
        canSave = a > 0 && !tooMuch, onSave = {
            store.put(Col.GOAL_MOVES, newId(), mapOf("goal_id" to id, "date" to today, "amount" to sign * a, "note" to note.trim().ifEmpty { null }))
            val reached = before.left > 0 && a * sign >= before.left
            notify(when {
                reached -> L("Goal reached: ${g.str("name")}!", "Lengo limefikiwa: ${g.str("name")}!")
                sign > 0 -> L("${kes(a)} added", "${kes(a)} imeongezwa")
                else -> L("${kes(a)} taken out", "${kes(a)} imetolewa")
            }, null)
        }, onDismiss = onDismiss) {
        KesField(amount, { amount = it }, L("Amount", "Kiasi"))
        OutlinedTextField(note, { note = it.take(60) }, singleLine = true, label = {
            Text(if (sign > 0) L("Note (optional), e.g. Bonus", "Maelezo (si lazima), mf. Bonasi") else L("Note (optional), e.g. Car repair", "Maelezo (si lazima), mf. Matengenezo ya gari"))
        })
        if (tooMuch) Text(L("Only ${kes(before.saved)} is saved", "Ni ${kes(before.saved)} tu zilizowekwa"), color = MaterialTheme.colorScheme.error)
        else Muted(if (sign > 0) L("For one-off amounts. Monthly savings lines linked to this goal are counted for you.", "Kwa kiasi cha mara moja. Akiba za kila mwezi zilizounganishwa zinahesabiwa zenyewe.")
            else L("Money you used from this goal. It doesn't change your spending budget.", "Pesa ulizotumia kutoka lengo hili. Haibadilishi bajeti yako ya matumizi."))
    }
}

/** Link (or resize) this month's savings line for a goal, or link an existing unlinked savings line. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GoalFundDialog(snap: Snapshot, store: Store, core: MySalioCore, id: String, notify: Notify, onDismiss: () -> Unit) {
    val g = snap.get(Col.GOALS, id) ?: return closeLater(onDismiss)
    val p = progressOf(core, id) ?: return closeLater(onDismiss)
    val cur = core.currentMonth
    val saves = BudgetMapper.linesOf(snap, cur).filter { it.str("type") == "save" }
    val linked = saves.filter { it.str("goal_id") == id }
    val unlinked = saves.filter { it.str("goal_id") == null }
    var amount by rememberText((p.monthly.takeIf { it > 0 } ?: p.need).takeIf { it > 0 }?.toString() ?: "")
    val c = core.month(cur)
    val free = if (c.hasPlan) maxOf(0L, c.unallocated) else 0L
    FormDialog(L("Save every month", "Weka akiba kila mwezi"), canSave = parseKes(amount) != null, onSave = {
        val a = parseKes(amount)!!
        if (linked.isNotEmpty()) {
            store.patch(Col.LINES, linked.first().id, mapOf("amount" to a))
            linked.drop(1).forEach { store.patch(Col.LINES, it.id, mapOf("goal_id" to null)) }
        } else store.put(Col.LINES, newId(), mapOf("ym" to cur, "type" to "save", "name" to g.str("name"), "amount" to a, "goal_id" to id,
            "position" to BudgetMapper.linesOf(snap, cur).size.toLong()))
        notify(L("${kes(a)} a month for ${g.str("name")}", "${kes(a)} kwa mwezi kwa ${g.str("name")}"), null)
    }, onDismiss = onDismiss) {
        Muted(L("Money for ${g.str("name")} comes from a savings line in your ${monthLabel(cur)} budget. It's set aside before spending, and copying the month keeps it going.",
            "Pesa za ${g.str("name")} zinatoka kwenye akiba ya bajeti yako ya ${monthLabel(cur)}. Inatengwa kabla ya matumizi, na kunakili mwezi kunaiendeleza."))
        KesField(amount, { amount = it }, L("Amount each month", "Kiasi kila mwezi"))
        Muted((if (free > 0) L("${kes(free)} of your ${monthName(cur)} plan is still free.", "${kes(free)} ya mpango wako wa ${monthName(cur)} bado haijapangwa.")
            else L("Your ${monthName(cur)} plan has nothing free, so more here means less in a spending limit.", "Mpango wako wa ${monthName(cur)} hauna nafasi, kwa hiyo zaidi hapa ni kidogo kwenye kikomo.")) +
            if (g.str("by_ym") != null && p.need > 0) L(" Needed: ${kes(p.need)} a month.", " Inahitajika: ${kes(p.need)} kwa mwezi.") else "")
        if (unlinked.isNotEmpty() && p.monthly == 0L) {
            Text(L("Or use an existing savings line", "Au tumia akiba iliyopo"), style = MaterialTheme.typography.labelLarge)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                for (l in unlinked) FilterChip(false, {
                    store.patch(Col.LINES, l.id, mapOf("goal_id" to id))
                    notify(L("${l.str("name")} now goes to ${g.str("name")}", "${l.str("name")} sasa inaenda kwa ${g.str("name")}"), null)
                    onDismiss()
                }, label = { Text("${l.str("name")} · ${kes(l.long("amount") ?: 0)}") })
            }
        }
    }
}

/** A sensible date inside [ym]: today in the current month, else its last day (past) or first day (future). */
fun dateInView(core: MySalioCore, ym: String, today: String): String = when {
    ym == core.currentMonth -> today
    ym < core.currentMonth -> core.calendar.ymEnd(ym)
    else -> core.calendar.ymStart(ym)
}

/** The thing a sheet shows is gone (deleted, maybe on another phone): close the sheet after this frame, not while drawing it. */
@Composable
internal fun closeLater(close: () -> Unit) {
    androidx.compose.runtime.LaunchedEffect(Unit) { close() }
}