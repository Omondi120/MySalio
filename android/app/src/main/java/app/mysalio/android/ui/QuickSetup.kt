package app.mysalio.android.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.mysalio.android.data.Col
import app.mysalio.android.data.L
import app.mysalio.android.data.Planning
import app.mysalio.android.data.Snapshot
import app.mysalio.android.data.Store
import app.mysalio.android.data.catLabel
import app.mysalio.android.data.days
import app.mysalio.core.MySalioCore
import java.util.UUID
import kotlin.math.max

/**
 * Quick setup, about a minute: payday, income, the big bills, then a suggested plan to adjust and use. Ends with the
 * first Safe to spend number. The web app's Setup screen does the same, with the same rules (Planning.suggest).
 */
@Composable
fun QuickSetup(snap: Snapshot, store: Store, core: MySalioCore, onDone: (String) -> Unit, onDismiss: () -> Unit) {
    var step by rememberSaveable { mutableStateOf(0) }
    val savedDay = (snap.setting("start_day") as? Number)?.toInt() ?: 1
    var payday by rememberSaveable { mutableStateOf(savedDay) }
    var income by rememberText()
    val common = remember { mutableStateListOf(*Array(Planning.COMMON_BILLS.size) { "" }) }
    val extraNames = remember { mutableStateListOf<String>() }
    val extraAmounts = remember { mutableStateListOf<String>() }
    val edits = remember { mutableStateOf(mapOf<String, String>()) }
    // A plan just made is the moment the morning reminders become useful: ask for notifications then (Android 13+)
    val askReminders = rememberAskReminders()

    // The month follows the payday chosen in step 1 (saved when leaving that step)
    val ym = core.currentMonth
    val c = core.month(ym)
    val inc = parseKes(income) ?: 0L
    val bills = Planning.COMMON_BILLS.mapIndexed { i, (en, sw, loan) -> Planning.SetupBill(L(en, sw), parseKes(common[i]) ?: 0, loan, "c$i") } +
        extraNames.indices.map { Planning.SetupBill(extraNames[it].trim(), parseKes(extraAmounts[it]) ?: 0, false) }
    val real = bills.filter { it.amount > 0 && it.name.isNotEmpty() }
    val cats = snap.live(Col.CATEGORIES).filter { !it.bool("hidden") }.map { it.id }.toSet()
    val s = Planning.suggest(inc, real, cats)
    fun amountOf(key: String, fallback: Long) = edits.value[key]?.let { parseKes(it) ?: 0L } ?: fallback
    val save = amountOf("save", s.save)
    val limits = s.limits.map { (id, a) -> id to amountOf(id, a) }
    val billTotal = real.sumOf { it.amount }
    val perDay = if (c.daysLeft > 0) max(0L, inc - billTotal - save - c.spent).toDouble() / c.daysLeft else 0.0

    fun use() {
        store.put(Col.MONTHS, ym, mapOf("ym" to ym, "income" to inc))
        var pos = 0L
        // Ids by month and purpose: a second tap, or another device doing the same setup, can't double the plan
        val keys = Planning.setupKeys(real.map { it.key ?: it.name })
        real.forEachIndexed { i, b ->
            store.put(Col.LINES, Planning.lineId(ym, keys[i]), mapOf("ym" to ym, "type" to "fixed", "name" to b.name, "amount" to b.amount, "kind" to if (b.loan) "loan" else null, "paid" to false, "position" to pos++))
        }
        if (save > 0) store.put(Col.LINES, Planning.lineId(ym, "save"), mapOf("ym" to ym, "type" to "save", "name" to L("Savings", "Akiba"), "amount" to save, "position" to pos++))
        limits.filter { it.second > 0 }.forEach { (cat, a) -> store.put(Col.LINES, Planning.lineId(ym, "limit-$cat"), mapOf("ym" to ym, "type" to "spend", "cat_id" to cat, "amount" to a, "position" to pos++)) }
        askReminders()
        onDone(L("${monthLabel(ym)} is planned. Change anything in Budget.", "${monthLabel(ym)} imepangwa. Badilisha chochote kwenye Bajeti."))
    }

    Sheet(L("Set up your month", "Panga mwezi wako"), onDismiss) {
        Muted(L("Step ${step + 1} of 4", "Hatua ${step + 1} kati ya 4"), Modifier.announced())
        when (step) {
            0 -> {
                Text(L("When do you get paid?", "Unalipwa tarehe ngapi?"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Muted(L("Your budget month runs from payday to the day before the next one.", "Mwezi wa bajeti yako unaanza siku ya mshahara hadi siku moja kabla ya mshahara unaofuata."))
                for (row in (1..28).chunked(7)) Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    for (d in row) {
                        val on = d == payday
                        Box(
                            Modifier.weight(1f).heightIn(min = 48.dp).clip(MaterialTheme.shapes.small)
                                .background(if (on) P.hero else MaterialTheme.colorScheme.surfaceContainerHighest)
                                .selectable(selected = on, role = Role.RadioButton) { payday = d },
                            contentAlignment = Alignment.Center,
                        ) { Text("$d", color = if (on) Color.White else MaterialTheme.colorScheme.onSurface, fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal) }
                    }
                }
                Muted(L("The ${ordinal(payday)} of each month. Paid at the month's end? Pick 1.", "Tarehe $payday kila mwezi. Unalipwa mwisho wa mwezi? Chagua 1."))
            }
            1 -> {
                Text(L("How much do you get a month?", "Unapata kiasi gani kwa mwezi?"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                KesField(income, { income = it }, L("Salary and other money you expect", "Mshahara na pesa nyingine unazotarajia"), Modifier.fillMaxWidth())
                Muted(L("After tax and deductions: what lands in M-Pesa or the bank.", "Baada ya kodi na makato: kinachoingia M-Pesa au benki."))
            }
            2 -> {
                Text(L("Your big bills", "Bili zako kubwa"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Muted(L("Fill in the ones you pay each month. Leave the rest empty.", "Jaza unazolipa kila mwezi. Acha nyingine wazi."))
                Planning.COMMON_BILLS.forEachIndexed { i, (en, sw, _) -> KesField(common[i], { common[i] = it }, L(en, sw), Modifier.fillMaxWidth()) }
                extraNames.indices.forEach { i ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(extraNames[i], { extraNames[i] = it.take(40) }, label = { Text(L("Bill name", "Jina la bili")) }, singleLine = true, modifier = Modifier.weight(1.3f))
                        KesField(extraAmounts[i], { extraAmounts[i] = it }, L("Amount", "Kiasi"), Modifier.weight(1f))
                    }
                }
                TextButton(onClick = { extraNames.add(""); extraAmounts.add("") }) { Text(L("+ Add another bill", "+ Ongeza bili nyingine")) }
                if (billTotal > 0) AmountRow(L("Bills in total", "Jumla ya bili"), kes(billTotal), strong = true)
            }
            else -> {
                Text(L("Here's a plan to start with", "Huu hapa mpango wa kuanzia"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                if (s.left <= 0) Muted(L(
                    "Your bills are ${kes(-s.left)} more than your income, so there's nothing left to plan yet. Use the plan anyway and look at the bills in Budget.",
                    "Bili zako zimezidi mapato kwa ${kes(-s.left)}, kwa hiyo hakuna kilichobaki kupanga. Tumia mpango hata hivyo uangalie bili kwenye Bajeti.",
                )) else {
                    Muted(L(
                        "After bills you have ${kes(s.left)}. A tenth goes to savings and four everyday limits share most of the rest. Change any amount.",
                        "Baada ya bili una ${kes(s.left)}. Sehemu ya kumi inaenda akiba na vikomo vinne vya kila siku vinagawana kilichobaki. Badilisha kiasi chochote.",
                    ))
                    KesField(edits.value["save"] ?: s.save.toString(), { edits.value = edits.value + ("save" to it) }, L("Savings", "Akiba"), Modifier.fillMaxWidth())
                    s.limits.forEach { (id, a) ->
                        val cat = snap.get(Col.CATEGORIES, id)
                        KesField(edits.value[id] ?: a.toString(), { edits.value = edits.value + (id to it) },
                            "${cat?.str("icon").orEmpty()} ${catLabel(id, cat?.str("name"))} · ${L("limit", "kikomo")}", Modifier.fillMaxWidth())
                    }
                }
                Column(Modifier.fillMaxWidth().clip(MaterialTheme.shapes.large).background(P.hero).padding(16.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(L("Safe to spend today", "Salama kutumia leo"), color = P.heroSub)
                    Text(kes(perDay), color = P.heroFill, fontSize = 30.sp, fontWeight = FontWeight.SemiBold)
                    Text(L("About this much a day for the ${days(c.daysLeft)} until payday", "Takriban kiasi hiki kwa siku kwa ${days(c.daysLeft)} hadi mshahara"),
                        color = P.heroInk.copy(alpha = 0.85f), style = MaterialTheme.typography.bodySmall)
                }
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (step > 0) OutlinedButton(onClick = { step-- }, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) { Text(L("Back", "Rudi")) }
            if (step < 3) Button(
                enabled = step != 1 || inc > 0,
                onClick = { if (step == 0 && payday != savedDay) store.setSetting("start_day", payday.toLong()); step++ },
                modifier = Modifier.weight(1f).heightIn(min = 48.dp),
            ) { Text(if (step == 2 && billTotal == 0L) L("No bills, next", "Hakuna bili, endelea") else L("Next", "Endelea")) }
            else Button(onClick = ::use, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) { Text(L("Use this plan", "Tumia mpango huu")) }
        }
    }
}
