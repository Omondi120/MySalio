package app.mysalio.android.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.mysalio.android.data.Col
import app.mysalio.android.data.Defaults
import app.mysalio.android.data.L
import app.mysalio.android.data.Purchases
import app.mysalio.android.data.Rec
import app.mysalio.android.data.Snapshot
import app.mysalio.android.data.Store
import app.mysalio.android.data.catLabel
import app.mysalio.android.data.methodLabel
import app.mysalio.core.MySalioCore
import java.time.LocalDate
import java.util.UUID

/** Shows a short message; with an undo action, the message offers Undo. */
typealias Notify = (text: String, undo: (() -> Unit)?) -> Unit

/**
 * Add spending in a few taps, or with [editing] change a purchase already logged (and delete it from the header).
 * As in the one-file app: repeat a recent purchase with one tap, any date up to today, and a line saying what
 * the purchase does to its spending limit and to today's Safe to spend before it's saved.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AddSpendingSheet(snap: Snapshot, store: Store, core: MySalioCore, today: String, editing: Rec?, notify: Notify, startCat: String? = null, onClose: () -> Unit) {
    val all = snap.live(Col.CATEGORIES).sortedBy { it.long("position") ?: Long.MAX_VALUE }
    val cats = Purchases.byUse(all.filter { !it.bool("hidden") || it.id == editing?.str("cat_id") }, snap, today)
    // Everything typed so far survives turning the phone
    var amount by rememberSaveable { mutableStateOf(editing?.long("amount")?.toString() ?: "") }
    var catId by rememberSaveable { mutableStateOf(editing?.str("cat_id") ?: startCat) }
    var method by rememberSaveable {
        mutableStateOf(editing?.str("method") ?: (snap.setting("last_method") as? String)?.takeIf { it in Defaults.METHODS } ?: "M-Pesa")
    }
    var note by rememberSaveable { mutableStateOf(editing?.str("note") ?: "") }
    var date by rememberSaveable { mutableStateOf(editing?.str("date") ?: today) }
    var pickingDate by rememberSaveable { mutableStateOf(false) }
    // A quick double tap on Save or a recent purchase logs it once, never twice
    var saved by remember { mutableStateOf(false) }
    val yesterday = LocalDate.parse(today).minusDays(1).toString()
    val value = parseKes(amount) ?: 0
    val recents = if (editing == null) Purchases.recents(snap) else emptyList()

    fun catName(id: String?) = catLabel(id ?: "", snap.get(Col.CATEGORIES, id ?: "")?.str("name") ?: all.firstOrNull { it.id == id }?.str("name"))

    // Safe to spend today once this is saved (an edit gives back what the purchase took before)
    fun safeAfter(d: String, n: Long): Double? {
        val c = core.month(core.currentMonth)
        if (d != today || !c.hasPlan) return null
        return c.safeToday - n + (if (editing?.str("date") == today) editing.long("amount") ?: 0 else 0)
    }

    fun added(rec: Map<String, Any?>): String {
        val n = rec["amount"] as Long
        val after = safeAfter(rec["date"] as String, n)
        return "${kes(n)} ${catName(rec["cat_id"] as String)}" + (after?.let { L(" · safe today ${kes(it)}", " · salama leo ${kes(it)}") } ?: "")
    }

    fun log(fields: Map<String, Any?>) {
        if (saved) return
        saved = true
        val id = UUID.randomUUID().toString()
        store.put(Col.TX, id, fields)
        if (snap.setting("last_method") != fields["method"]) store.setSetting("last_method", fields["method"])
        notify(added(fields)) { store.delete(Col.TX, id) }
        onClose()
    }

    ModalBottomSheet(onDismissRequest = onClose, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        // The fields scroll; Save stays pinned at the bottom, always in reach of the thumb
        Column(Modifier.navigationBarsPadding().imePadding()) {
        Column(
            Modifier.weight(1f, fill = false).padding(horizontal = 20.dp).verticalScroll(rememberScrollState()).padding(bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    if (editing != null) L("Edit spending", "Badilisha matumizi") else L("Add spending", "Ongeza matumizi"),
                    Modifier.weight(1f), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold,
                )
                // Editing: Delete is up in the header, well away from Save; Undo brings it back
                if (editing != null) IconButton(onClick = {
                    val was = editing.fields
                    store.delete(Col.TX, editing.id)
                    notify(L("Purchase deleted", "Ununuzi umefutwa")) { store.put(Col.TX, editing.id, was) }
                    onClose()
                }) { Icon(LineIcons.Trash, L("Delete this purchase", "Futa ununuzi huu"), tint = MaterialTheme.colorScheme.error) }
            }

            // Say it: fills in what was heard and leaves the rest; saving is still a tap on the button below
            if (editing == null) SayIt(cats.map { it.id to catName(it.id) }, today) { s ->
                s.amount?.takeIf { "$it".length <= MAX_DIGITS }?.let { amount = "$it" }
                s.catId?.let { catId = it }
                s.method?.let { method = it }
                s.date?.let { date = it }
                s.note?.let { note = it }
            }

            if (recents.isNotEmpty()) {
                Muted(L("Repeat recent · one tap logs it again", "Rudia ya karibuni · gusa mara moja kurekodi tena"))
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (t in recents) {
                        val n = t.long("amount") ?: 0
                        val label = t.str("note") ?: catName(t.str("cat_id"))
                        OutlinedCard(
                            Modifier.widthIn(max = 160.dp).tap(L("Log this again today", "Ingiza hii tena leo")) {
                                log(mapOf("date" to today, "amount" to n, "cat_id" to t.str("cat_id"), "method" to t.str("method"), "note" to t.str("note")))
                            },
                            shape = RoundedCornerShape(14.dp),
                        ) {
                            Column(Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                                Text(listOfNotNull(snap.get(Col.CATEGORIES, t.str("cat_id") ?: "")?.str("icon"), label).joinToString(" "),
                                    maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyMedium)
                                Text(kes(n), fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }
                }
            }

            // The amount, big, typed on MySalio's own keypad (as in the one-file app): no phone keyboard covering the sheet
            AmountDisplay(value)
            Keypad(amount) { amount = it }

            Impact(core, today, catId, catName(catId), value, date, editing, safeAfter(date, value))

            Text(L("Category", "Kategoria"), style = MaterialTheme.typography.labelLarge)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for (cat in cats) {
                    FilterChip(
                        selected = catId == cat.id,
                        onClick = { catId = cat.id },
                        modifier = Modifier.swellWhen(catId == cat.id),
                        label = { Text(listOfNotNull(cat.str("icon"), catLabel(cat.id, cat.str("name"))).joinToString(" ")) },
                    )
                }
            }

            Text(L("Paid with", "Umelipa kwa"), style = MaterialTheme.typography.labelLarge)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for (m in Defaults.METHODS) FilterChip(selected = method == m, onClick = { method = m }, label = { Text(methodLabel(m)!!) })
            }

            // Today and Yesterday are one tap; any other day comes from the phone's calendar
            val other = date != today && date != yesterday
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = date == today, onClick = { date = today }, label = { Text(L("Today", "Leo")) })
                FilterChip(selected = date == yesterday, onClick = { date = yesterday }, label = { Text(L("Yesterday", "Jana")) })
                FilterChip(
                    selected = other, onClick = { pickingDate = true },
                    leadingIcon = { Icon(LineIcons.Calendar, null) },
                    label = { Text(if (other) dayLabel(date, today) else L("Other day", "Siku nyingine")) },
                )
            }

            OutlinedTextField(
                value = note, onValueChange = { note = it.take(60) },
                label = { Text(L("What was it? e.g. Mama mboga (optional)", "Ilikuwa nini? mf. Mama mboga (si lazima)")) },
                singleLine = true, modifier = Modifier.fillMaxWidth(),
            )
        }

            Button(
                onClick = {
                    val cat = catId ?: return@Button
                    val fields = mapOf("date" to date, "amount" to value, "cat_id" to cat, "method" to method, "note" to note.trim().ifEmpty { null })
                    if (editing == null) log(fields)
                    else if (!saved) {
                        saved = true
                        val was = editing.fields
                        store.put(Col.TX, editing.id, fields)
                        notify(L("Purchase updated", "Ununuzi umesasishwa")) { store.put(Col.TX, editing.id, was) }
                        onClose()
                    }
                },
                enabled = value > 0 && catId != null,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(top = 4.dp, bottom = 12.dp).heightIn(min = 56.dp),
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        when {
                            editing != null -> L("Update purchase", "Hifadhi mabadiliko")
                            value > 0 && catId != null -> L("Add ${kes(value)} spent", "Rekodi ${kes(value)}")
                            else -> L("Add spending", "Ongeza matumizi")
                        },
                    )
                    // How and when it was paid, so a wrong default is caught before saving
                    Text("${methodLabel(method)} · ${dayLabel(date, today)}", style = MaterialTheme.typography.labelSmall)
                }
            }
        }
    }

    if (pickingDate) DayPickerDialog(date, today, onPick = { date = it }, onDismiss = { pickingDate = false })
}

@Composable
private fun AmountDisplay(value: Long) {
    // Read as one value, and again each time a key changes it
    Row(Modifier.fillMaxWidth().announced().says("KES ${num(value)}"), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.Top) {
        Text("KES", color = P.muted, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, modifier = Modifier.padding(top = 8.dp, end = 6.dp))
        Text(
            if (value > 0) num(value) else "0",
            style = BigMoney.copy(fontSize = 44.sp),
            color = if (value > 0) MaterialTheme.colorScheme.onSurface else P.muted,
        )
    }
}

/** 1–9, 00, 0 and delete; up to 9 digits. Long-press delete clears. */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun Keypad(amount: String, onChange: (String) -> Unit) {
    fun press(k: String) {
        val next = when (k) {
            "⌫" -> amount.dropLast(1)
            else -> (amount + k).trimStart('0').take(MAX_DIGITS)
        }
        onChange(next)
    }
    val rows = listOf(listOf("1", "2", "3"), listOf("4", "5", "6"), listOf("7", "8", "9"), listOf("00", "0", "⌫"))
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        for (r in rows) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for (k in r) {
                Box(
                    Modifier.weight(1f).height(52.dp).pressScale(0.95f).clip(MaterialTheme.shapes.small)
                        .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                        .combinedClickable(
                            onClick = { press(k) },
                            onLongClick = if (k == "⌫") ({ onChange("") }) else null,
                            onClickLabel = if (k == "⌫") L("Delete a digit", "Futa tarakimu") else null,
                            onLongClickLabel = if (k == "⌫") L("Clear the amount", "Futa kiasi") else null,
                            role = androidx.compose.ui.semantics.Role.Button,
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    if (k == "⌫") Icon(LineIcons.Left, L("Delete a digit", "Futa tarakimu"))
                    else Text(k, fontSize = 24.sp, fontWeight = FontWeight.SemiBold, fontFamily = Grotesk)
                }
            }
        }
    }
}

/** What adding this does: its spending limit first (going over shows under Needs attention), then today's Safe to spend. */
@Composable
private fun Impact(core: MySalioCore, today: String, catId: String?, catName: String, n: Long, date: String, editing: Rec?, after: Double?) {
    if (catId == null) {
        Muted(if (n > 0) L("Pick a category to save ${kes(n)}", "Chagua kategoria ili kuhifadhi ${kes(n)}") else L("Pick a category and type the amount", "Chagua kategoria na uandike kiasi"))
        return
    }
    val cm = core.month(core.calendar.ymOf(date))
    val lim = cm.cats.firstOrNull { it.catId == catId }
    var limOver = 0L
    if (lim != null && lim.limit > 0) {
        var left = lim.left - n
        if (editing != null && editing.str("cat_id") == catId && core.calendar.ymOf(editing.str("date") ?: "") == cm.ym) left += editing.long("amount") ?: 0
        if (left < 0) limOver = -left
    }
    val unplanned = if (cm.hasPlan && lim == null) L(" · unplanned", " · bila mpango") else ""
    val bad = limOver > 0 || (after != null && after < 0)
    val main = if (limOver > 0) L("$catName · ${kes(limOver)} over its limit", "$catName · ${kes(limOver)} zaidi ya kikomo")
    else "$catName$unplanned · " + when {
        after == null -> dayLabel(date, today)
        after < 0 -> L("puts you ${kes(-after)} over today", "utazidi leo kwa ${kes(-after)}")
        else -> L("leaves ${kes(after)} safe today", "inabaki ${kes(after)} salama leo")
    }
    val small = when {
        limOver == 0L -> null
        after == null -> dayLabel(date, today)
        after < 0 -> L("Also ${kes(-after)} over today", "Pia utazidi leo kwa ${kes(-after)}")
        else -> L("Still ${kes(after)} safe today", "Bado ${kes(after)} salama leo")
    }
    Column {
        Text(main, color = if (bad) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
            fontWeight = if (bad) FontWeight.Medium else null, style = MaterialTheme.typography.bodyMedium)
        if (small != null) Muted(small)
    }
}
