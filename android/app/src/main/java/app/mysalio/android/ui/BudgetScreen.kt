package app.mysalio.android.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import app.mysalio.android.data.BillPay
import app.mysalio.android.data.BudgetMapper
import app.mysalio.android.data.Col
import app.mysalio.android.data.L
import app.mysalio.android.data.Rec
import app.mysalio.android.data.catLabel
import app.mysalio.android.data.Snapshot
import app.mysalio.android.data.Store
import app.mysalio.core.Dates
import app.mysalio.core.MySalioCore
import java.util.UUID

private sealed interface Editing {
    data object Income : Editing
    data class Bill(val rec: Rec?) : Editing
    data class Save(val rec: Rec?) : Editing
    data class Limit(val rec: Rec?) : Editing
}

private sealed interface PlanSheet {
    data object Extra : PlanSheet
    data object Carry : PlanSheet
    data object Categories : PlanSheet
    data class Category(val rec: Rec?) : PlanSheet
    data object Goals : PlanSheet
    data class Goal(val id: String) : PlanSheet
    data class GoalEdit(val id: String?) : PlanSheet
    data class GoalMove(val id: String, val sign: Int) : PlanSheet
    data class GoalFund(val id: String) : PlanSheet
}

/** This month's plan: income, then bills, savings and spending limits. What's left is spent day by day. */
@Composable
fun BudgetScreen(
    snap: Snapshot, store: Store, core: MySalioCore, today: String, notify: Notify,
    showGoals: Boolean = false, onGoalsShown: () -> Unit = {}, onPremium: (Perk) -> Unit = {}, modifier: Modifier = Modifier,
) {
    val ym = core.currentMonth
    val c = core.month(ym)
    val lines = BudgetMapper.linesOf(snap, ym)
    var editing by remember { mutableStateOf<Editing?>(null) }
    var sheet by remember { mutableStateOf<PlanSheet?>(null) }
    // Opened from Home's savings goals: straight to the goals
    androidx.compose.runtime.LaunchedEffect(showGoals) { if (showGoals) { sheet = PlanSheet.Goals; onGoalsShown() } }
    var paying by remember { mutableStateOf<String?>(null) }
    val cal = core.calendar

    fun ensureMonth() {
        if (snap.get(Col.MONTHS, ym) == null) store.put(Col.MONTHS, ym, mapOf("ym" to ym, "income" to 0L))
    }

    Column(modifier.verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(L("Budget", "Bajeti") + " · ${monthLabel(ym)}", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold, modifier = Modifier.asHeading())
        Muted("${shortDate(cal.ymStart(ym))} – ${shortDate(cal.ymEnd(ym))} · ${monthStarts(cal.startDay)}")

        // A month with no plan yet: set it up first (copy the last plan, the quick setup, or blank)
        val planned = snap.get(Col.MONTHS, ym) != null || lines.isNotEmpty()
        if (!planned) SetupCard(snap, store, core, ym, notify) else {

        SectionCard {
            Row(Modifier.fillMaxWidth().clickable { editing = Editing.Income }, verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(L("Income", "Mapato"), fontWeight = FontWeight.SemiBold)
                    Muted(if (c.extra > 0) L("Includes ${kes(c.extra)} extra", "Pamoja na ${kes(c.extra)} ya ziada") else L("Tap to change", "Gusa kubadilisha"))
                }
                Text(kes(c.income), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            }
            if (c.hasPlan) {
                Muted(
                    when {
                        c.unallocated > 0 -> L("${kes(c.unallocated)} not given a job yet: it still counts towards Safe to spend.", "${kes(c.unallocated)} bado haijagawiwa: bado inahesabiwa kwenye Salama kutumia.")
                        c.unallocated < 0 -> L("Your plan is ${kes(-c.unallocated)} more than your income.", "Mpango wako umezidi mapato kwa ${kes(-c.unallocated)}.")
                        else -> L("Every shilling has a job.", "Kila shilingi imepangwa.")
                    },
                )
            }
            ExtraRows(snap, store, ym, notify)
            TextButton(onClick = { sheet = PlanSheet.Extra }) { Text(L("+ Extra income", "+ Mapato ya ziada")) }
        }

        // Bills and loans
        SectionCard {
            SectionTitle(L("Bills, loans & contributions", "Bili, mikopo na michango"), L("Add", "Ongeza")) { editing = Editing.Bill(null) }
            val bills = lines.filter { it.str("type") == "fixed" }
            if (bills.isEmpty()) Muted(L("Rent, electricity, Fuliza, SACCO, chama…", "Kodi, stima, Fuliza, SACCO, chama…"))
            for (b in bills) {
                Row(Modifier.fillMaxWidth().clickable { paying = b.id }, verticalAlignment = Alignment.CenterVertically) {
                    // One tap: paid in full at the planned amount (a part-paid bill becomes fully paid), or back to not paid
                    val billName = b.str("name") ?: L("Bill", "Bili")
                    Checkbox(checked = b.bool("paid"), onCheckedChange = { togglePaid(store, b, notify) },
                        modifier = Modifier.named(L("$billName paid", "$billName imelipwa")))
                    Column(Modifier.weight(1f)) {
                        Text(b.str("name") ?: L("Bill", "Bili"))
                        val due = b.long("due")?.toInt()
                        val parts = listOfNotNull(
                            if (b.str("kind") == "loan") L("Loan/contribution", "Mkopo/mchango") else null,
                            due?.let { L("Due the ${ordinal(it)}", "Tarehe $it") },
                            if (b.bool("paid") || BillPay.isPart(b)) billStatus(b) else null,
                        )
                        if (parts.isNotEmpty()) Muted(parts.joinToString(" · "))
                    }
                    Text(kes(b.long("amount") ?: 0))
                }
            }
            if (bills.isNotEmpty()) AmountRow(L("Total", "Jumla"), kes(c.fixedTotal), strong = true)
        }

        // Savings
        SectionCard {
            SectionTitle(L("Savings", "Akiba"), L("Add", "Ongeza")) { editing = Editing.Save(null) }
            val saves = lines.filter { it.str("type") == "save" }
            if (saves.isEmpty()) Muted(L("Money you set aside first, before spending.", "Pesa unayotenga kwanza, kabla ya matumizi."))
            for (s in saves) {
                Row(Modifier.fillMaxWidth().clickable { editing = Editing.Save(s) }.heightIn(min = 48.dp).padding(vertical = 6.dp)) {
                    Column(Modifier.weight(1f)) {
                        Text(s.str("name") ?: L("Savings", "Akiba"))
                        s.str("goal_id")?.let { snap.get(Col.GOALS, it) }?.let { Muted(L("Goes to ${it.str("name")}", "Inaenda kwa ${it.str("name")}")) }
                    }
                    Text(kes(s.long("amount") ?: 0))
                }
            }
            val goals = snap.live(Col.GOALS).size
            // Savings goals are Premium: on Free the button says so before it's tapped
            OutlinedButton(onClick = { if (Device.premium) sheet = PlanSheet.Goals else onPremium(Perk.GOALS) }, Modifier.fillMaxWidth()) {
                Text(L("Savings goals", "Malengo ya akiba") + (if (goals > 0) " ($goals)" else "") + if (Device.premium) "" else " · ★ Premium")
            }
        }

        // Spending limits
        SectionCard {
            SectionTitle(L("Spending limits", "Vikomo vya matumizi"), L("Add", "Ongeza")) { editing = Editing.Limit(null) }
            val limits = c.cats
            if (limits.isEmpty()) Muted(L("How much for food, transport, airtime… in this month.", "Kiasi gani kwa chakula, usafiri, vocha… mwezi huu."))
            for (x in limits) {
                val cat = snap.get(Col.CATEGORIES, x.catId)
                Row(Modifier.fillMaxWidth().clickable { editing = Editing.Limit(snap.get(Col.LINES, x.lineId)) }.heightIn(min = 48.dp).padding(vertical = 6.dp)) {
                    Text(listOfNotNull(cat?.str("icon"), catLabel(x.catId, cat?.str("name"))).joinToString(" "), Modifier.weight(1f))
                    Column(horizontalAlignment = Alignment.End) {
                        Text(kes(x.planned))
                        if (x.carried > 0) Muted(L("+${kes(x.carried)} carried", "+${kes(x.carried)} imehamishwa"))
                    }
                }
            }
            if (limits.isNotEmpty()) { HorizontalDivider(); CarryRow(snap, core, ym) { sheet = PlanSheet.Carry } }
            HorizontalDivider()
            Row(Modifier.fillMaxWidth().clickable { sheet = PlanSheet.Categories }.heightIn(min = 48.dp).padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(L("Categories", "Kategoria"), fontWeight = FontWeight.Medium)
                    Muted(L("Add your own, rename or hide them", "Ongeza zako, badilisha jina au ficha"))
                }
                Text(L("Manage", "Simamia"), color = P.okInk, fontWeight = FontWeight.Medium)
            }
        }
        }
    }

    when (val s = sheet) {
        null -> {}
        PlanSheet.Extra -> ExtraIncomeDialog(store, ym, dateInView(core, ym, today), notify) { sheet = null }
        PlanSheet.Carry -> CarrySheet(snap, store, core, ym) { sheet = null }
        PlanSheet.Categories -> CategoriesSheet(snap, core, ym, onEdit = { sheet = PlanSheet.Category(it) }) { sheet = null }
        is PlanSheet.Category -> CategoryDialog(snap, store, s.rec) { sheet = PlanSheet.Categories }
        PlanSheet.Goals -> GoalsSheet(snap, core, onOpen = { sheet = PlanSheet.Goal(it) }, onNew = { sheet = PlanSheet.GoalEdit(null) }) { sheet = null }
        is PlanSheet.Goal -> GoalSheet(snap, store, core, s.id, notify,
            onEdit = { sheet = PlanSheet.GoalEdit(s.id) }, onMove = { sheet = PlanSheet.GoalMove(s.id, it) },
            onFund = { sheet = PlanSheet.GoalFund(s.id) }) { sheet = PlanSheet.Goals }
        is PlanSheet.GoalEdit -> GoalEditDialog(snap, store, core, s.id, onSaved = { sheet = PlanSheet.Goal(it) }) {
            sheet = if (s.id != null) PlanSheet.Goal(s.id) else PlanSheet.Goals
        }
        is PlanSheet.GoalMove -> GoalMoveDialog(snap, store, core, s.id, s.sign, today, notify) { sheet = PlanSheet.Goal(s.id) }
        is PlanSheet.GoalFund -> GoalFundDialog(snap, store, core, s.id, notify) { sheet = PlanSheet.Goal(s.id) }
    }

    paying?.let { id ->
        val b = snap.get(Col.LINES, id)
        if (b == null) androidx.compose.runtime.LaunchedEffect(id) { paying = null }
        else BillSheet(store, b, ym, bills = lines.filter { it.str("type") == "fixed" }, notify,
            onOpen = { paying = it }, onEdit = { paying = null; editing = Editing.Bill(b) }, onDismiss = { paying = null })
    }

    // Removing a bill, saving or limit offers Undo, like every other delete in the app
    fun removeLine(r: Rec) {
        store.delete(Col.LINES, r.id)
        notify(L("Removed from the plan", "Imeondolewa kwenye mpango")) { store.put(Col.LINES, r.id, r.fields) }
    }
    when (val e = editing) {
        null -> {}
        Editing.Income -> {
            var v by rememberText(snap.get(Col.MONTHS, ym)?.long("income")?.toString() ?: "")
            FormDialog(L("Income for ${monthLabel(ym)}", "Mapato ya ${monthLabel(ym)}"), canSave = parseKes(v) != null,
                onSave = { store.put(Col.MONTHS, ym, mapOf("ym" to ym, "income" to (parseKes(v) ?: 0L))) },
                onDismiss = { editing = null }) {
                KesField(v, { v = it }, L("Salary and other money you expect", "Mshahara na pesa nyingine unazotarajia"))
            }
        }
        is Editing.Bill -> BillDialog(e.rec, onSave = { fields ->
            ensureMonth()
            if (e.rec == null) store.put(Col.LINES, UUID.randomUUID().toString(), fields + mapOf("ym" to ym, "type" to "fixed", "paid" to false, "position" to lines.size.toLong()))
            else store.patch(Col.LINES, e.rec.id, fields)
        }, onDelete = { e.rec?.let { removeLine(it) } }, onDismiss = { editing = null })
        is Editing.Save -> {
            var name by rememberText(e.rec?.str("name") ?: "")
            var amount by rememberText(e.rec?.long("amount")?.toString() ?: "")
            FormDialog(if (e.rec == null) L("Add savings", "Ongeza akiba") else L("Savings", "Akiba"), canSave = name.isNotBlank() && parseKes(amount) != null,
                onSave = {
                    ensureMonth()
                    val f = mapOf("name" to name.trim(), "amount" to parseKes(amount))
                    if (e.rec == null) store.put(Col.LINES, UUID.randomUUID().toString(), f + mapOf("ym" to ym, "type" to "save", "position" to lines.size.toLong()))
                    else store.patch(Col.LINES, e.rec.id, f)
                }, onDismiss = { editing = null }) {
                OutlinedTextField(name, { name = it.take(80) }, label = { Text(L("Name, e.g. Emergency fund", "Jina, mf. Akiba ya dharura")) }, singleLine = true)
                KesField(amount, { amount = it }, L("Amount", "Kiasi"))
                if (e.rec != null) DeleteButton { removeLine(e.rec); editing = null }
            }
        }
        is Editing.Limit -> LimitDialog(snap, e.rec, taken = c.cats.map { it.catId }.toSet(), onSave = { catId, amount ->
            ensureMonth()
            val f = mapOf("cat_id" to catId, "amount" to amount)
            if (e.rec == null) store.put(Col.LINES, UUID.randomUUID().toString(), f + mapOf("ym" to ym, "type" to "spend", "position" to lines.size.toLong()))
            else store.patch(Col.LINES, e.rec.id, f)
        }, onDelete = { e.rec?.let { removeLine(it) } }, onDismiss = { editing = null })
    }
}

@Composable
private fun DeleteButton(onClick: () -> Unit) {
    TextButton(onClick = onClick) { Text(L("Remove from plan", "Ondoa kwenye mpango"), color = MaterialTheme.colorScheme.error) }
}

@Composable
private fun BillDialog(rec: Rec?, onSave: (Map<String, Any?>) -> Unit, onDelete: () -> Unit, onDismiss: () -> Unit) {
    var name by rememberText(rec?.str("name") ?: "")
    var amount by rememberText(rec?.long("amount")?.toString() ?: "")
    var due by rememberText(rec?.long("due")?.toString() ?: "")
    var loan by remember { mutableStateOf(rec?.str("kind") == "loan") }
    val dueDay = due.toIntOrNull()
    val dueOk = due.isEmpty() || dueDay in 1..31
    FormDialog(if (rec == null) L("Add a bill", "Ongeza bili") else L("Bill", "Bili"), canSave = name.isNotBlank() && parseKes(amount) != null && dueOk,
        onSave = { onSave(mapOf("name" to name.trim(), "amount" to parseKes(amount), "due" to dueDay?.toLong(), "kind" to if (loan) "loan" else null)) },
        onDismiss = onDismiss) {
        OutlinedTextField(name, { name = it.take(80) }, label = { Text(L("Name, e.g. Rent", "Jina, mf. Kodi")) }, singleLine = true)
        KesField(amount, { amount = it }, L("Amount", "Kiasi"))
        OutlinedTextField(due, { due = it.filter(Char::isDigit).take(2) }, label = { Text(L("Due day (optional)", "Tarehe ya kulipa (si lazima)")) },
            singleLine = true, isError = !dueOk, supportingText = { Text(L("Day of the month, 1–31", "Siku ya mwezi, 1–31")) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.toggleRow(loan, switch = false) { loan = it }) {
            Checkbox(loan, null)
            Text(L("Loan or contribution (Fuliza, SACCO, chama…)", "Mkopo au mchango (Fuliza, SACCO, chama…)"))
        }
        if (rec != null) DeleteButton { onDelete(); onDismiss() }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LimitDialog(snap: Snapshot, rec: Rec?, taken: Set<String>, onSave: (String, Long) -> Unit, onDelete: () -> Unit, onDismiss: () -> Unit) {
    var catId by remember { mutableStateOf(rec?.str("cat_id")) }
    var amount by rememberText(rec?.long("amount")?.toString() ?: "")
    val cats = snap.live(Col.CATEGORIES).filter { !it.bool("hidden") && (it.id !in taken || it.id == rec?.str("cat_id")) }
        .sortedBy { it.long("position") ?: Long.MAX_VALUE }
    FormDialog(if (rec == null) L("Add a spending limit", "Weka kikomo cha matumizi") else L("Spending limit", "Kikomo cha matumizi"), canSave = catId != null && parseKes(amount) != null,
        onSave = { onSave(catId!!, parseKes(amount)!!) }, onDismiss = onDismiss) {
        if (cats.isEmpty()) Muted(L("Every category already has a limit this month.", "Kila kategoria tayari ina kikomo mwezi huu."))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            for (cat in cats) FilterChip(catId == cat.id, { catId = cat.id }, label = { Text(listOfNotNull(cat.str("icon"), catLabel(cat.id, cat.str("name"))).joinToString(" ")) })
        }
        KesField(amount, { amount = it }, L("Limit for the month", "Kikomo cha mwezi"))
        if (rec != null) DeleteButton { onDelete(); onDismiss() }
    }
}
