package app.mysalio.android.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.mysalio.android.data.BillPay
import app.mysalio.android.data.Col
import app.mysalio.android.data.L
import app.mysalio.android.data.Rec
import app.mysalio.android.data.Store

private fun name(b: Rec) = b.str("name") ?: L("Bill", "Bili")

/** "KES 500 of KES 1,500 paid", "Paid KES 1,800 · KES 300 over plan", "Paid", "Not paid yet". */
fun billStatus(b: Rec): String {
    val amt = b.long("amount") ?: 0
    val d = BillPay.diff(b)
    return when {
        BillPay.isPart(b) -> L("${kes(b.long("paid_amt")!!)} of ${kes(amt)} paid", "${kes(b.long("paid_amt")!!)} kati ya ${kes(amt)} imelipwa")
        !b.bool("paid") -> L("Not paid yet", "Bado haijalipwa")
        d > 0 -> L("Paid ${kes(b.long("paid_amt")!!)} · ${kes(d)} over plan", "Imelipwa ${kes(b.long("paid_amt")!!)} · ${kes(d)} zaidi ya mpango")
        d < 0 -> L("Paid ${kes(b.long("paid_amt")!!)} · ${kes(-d)} under plan", "Imelipwa ${kes(b.long("paid_amt")!!)} · ${kes(-d)} chini ya mpango")
        else -> L("Paid", "Imelipwa")
    }
}

private fun restore(store: Store, b: Rec) = store.patch(Col.LINES, b.id, mapOf("paid" to b.bool("paid"), "paid_amt" to b.long("paid_amt")))

/** One tap: paid in full at the planned amount, or back to not paid. Undo puts back what it was, part payment included. */
fun togglePaid(store: Store, b: Rec, notify: Notify) {
    val paid = !b.bool("paid")
    store.patch(Col.LINES, b.id, mapOf("paid" to paid, "paid_amt" to null))
    notify(if (paid) L("${name(b)} marked paid", "${name(b)}: imelipwa") else L("${name(b)} marked not paid", "${name(b)}: haijalipwa")) { restore(store, b) }
}

/** A bill: what's paid, one tap to pay it, "Paid a different amount", and the other bills this month. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BillSheet(store: Store, b: Rec, ym: String, bills: List<Rec>, notify: Notify, onOpen: (String) -> Unit, onEdit: () -> Unit, onDismiss: () -> Unit) {
    var payingOther by remember { mutableStateOf(false) }
    val amt = b.long("amount") ?: 0
    val part = BillPay.isPart(b)
    val d = BillPay.diff(b)
    val paidAmt = b.long("paid_amt") ?: 0

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(
            Modifier.padding(horizontal = 20.dp).padding(bottom = 16.dp).navigationBarsPadding().verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(name(b), Modifier.weight(1f), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                TextButton(onClick = onEdit) { Text(L("Edit", "Badilisha")) }
            }
            Row(verticalAlignment = Alignment.Bottom) {
                Text(kes(if (b.bool("paid")) paidAmt.takeIf { b.long("paid_amt") != null } ?: amt else amt),
                    Modifier.weight(1f), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.SemiBold)
                Text(
                    when { part -> L("Part paid", "Imelipwa sehemu"); b.bool("paid") -> L("Paid", "Imelipwa"); else -> L("Not paid yet", "Bado haijalipwa") },
                    color = if (b.bool("paid")) P.okInk else MaterialTheme.colorScheme.onSurfaceVariant, fontWeight = FontWeight.Medium,
                )
            }
            if (part) { val grown = growTo((paidAmt.toFloat() / (amt.takeIf { it > 0 } ?: 1)).coerceIn(0f, 1f)); LinearProgressIndicator(progress = { grown }, Modifier.fillMaxWidth()) }
            Muted(
                when {
                    part -> L("${kes(paidAmt)} paid so far, ${kes(amt - paidAmt)} still to pay. The full ${kes(amt)} stays set aside until it's settled.",
                        "${kes(paidAmt)} imelipwa hadi sasa, ${kes(amt - paidAmt)} bado kulipwa. ${kes(amt)} yote inabaki imetengwa hadi ilipwe.")
                    d > 0 -> L("Paid ${kes(paidAmt)}, which is ${kes(d)} more than the ${kes(amt)} planned. The extra came out of your spending money. If it'll stay at this level, raise the planned amount so next month plans for it.",
                        "Umelipa ${kes(paidAmt)}, ${kes(d)} zaidi ya ${kes(amt)} iliyopangwa. Ziada imetoka kwenye pesa zako za matumizi. Kama itabaki hivi, ongeza kiasi kilichopangwa ili mwezi ujao uipangie.")
                    d < 0 -> L("Paid ${kes(paidAmt)}, which is ${kes(-d)} less than the ${kes(amt)} planned. The difference went back to your spending money.",
                        "Umelipa ${kes(paidAmt)}, ${kes(-d)} chini ya ${kes(amt)} iliyopangwa. Tofauti imerudi kwenye pesa zako za matumizi.")
                    b.bool("paid") -> L("Paid for ${monthLabel(ym)}. It's already out of your spendable money.", "Imelipwa kwa ${monthLabel(ym)}. Tayari imetolewa kwenye pesa za matumizi.")
                    else -> L("This is reserved, so it's already taken out of your spendable money and Safe to spend. Marking it paid won't change those figures; it just clears the reminder.",
                        "Hii imetengwa, kwa hiyo tayari imetolewa kwenye pesa za matumizi na Salama kutumia. Kuiweka kama imelipwa hakubadilishi takwimu hizo; inaondoa tu kikumbusho.")
                },
            )
            if (b.bool("paid")) {
                OutlinedButton(onClick = { togglePaid(store, b, notify) }, Modifier.fillMaxWidth()) { Text(L("Mark as not paid", "Weka kama haijalipwa")) }
                TextButton(onClick = { payingOther = true }, Modifier.fillMaxWidth()) { Text(L("Change the amount paid", "Badilisha kiasi kilicholipwa")) }
            } else {
                Button(onClick = { togglePaid(store, b, notify) }, Modifier.fillMaxWidth()) {
                    Text(if (part) L("Paid the rest · ${kes(amt - paidAmt)}", "Lipa kilichobaki · ${kes(amt - paidAmt)}") else L("Mark paid · ${kes(amt)}", "Weka imelipwa · ${kes(amt)}"))
                }
                OutlinedButton(onClick = { payingOther = true }, Modifier.fillMaxWidth()) {
                    Text(if (part) L("Change the amount paid", "Badilisha kiasi kilicholipwa") else L("Paid a different amount", "Nimelipa kiasi tofauti"))
                }
            }

            if (bills.size > 1) {
                val paid = bills.sumOf { BillPay.paidSoFar(it) }
                val all = bills.sumOf { if (it.bool("paid")) BillPay.paidSoFar(it) else maxOf(it.long("amount") ?: 0, it.long("paid_amt") ?: 0) }
                Row(Modifier.padding(top = 8.dp)) {
                    Text(L("All bills", "Bili zote"), Modifier.weight(1f), fontWeight = FontWeight.SemiBold)
                    Muted(L("${kes(paid)} of ${kes(all)} paid", "${kes(paid)} kati ya ${kes(all)} imelipwa"))
                }
                HorizontalDivider()
                for (o in bills) {
                    Row(
                        Modifier.fillMaxWidth().clickable(enabled = o.id != b.id) { onOpen(o.id) }.padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(name(o), fontWeight = if (o.id == b.id) FontWeight.SemiBold else null)
                            Muted(if (BillPay.isPart(o) || BillPay.diff(o) != 0L) billStatus(o) else kes(o.long("amount") ?: 0))
                        }
                        Text(
                            when { BillPay.isPart(o) -> L("Part paid", "Sehemu"); o.bool("paid") -> L("Paid", "Imelipwa"); else -> L("Not paid", "Haijalipwa") },
                            color = if (o.bool("paid")) P.okInk else MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelLarge,
                        )
                    }
                }
            }
        }
    }

    if (payingOther) PayDifferentDialog(store, b, ym, notify, onDismiss = { payingOther = false })
}

/** Paid a different amount: part payments, overpayments, and bills settled for less. */
@Composable
private fun PayDifferentDialog(store: Store, b: Rec, ym: String, notify: Notify, onDismiss: () -> Unit) {
    val p = b.long("amount") ?: 0
    var text by rememberText((BillPay.paidSoFar(b).takeIf { it > 0 } ?: p).toString())
    var settled by remember { mutableStateOf(b.bool("paid") && BillPay.diff(b) < 0) }
    val x = parseKes(text) ?: 0
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(L("Pay ${name(b)}", "Lipa ${name(b)}")) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                AmountRow(L("Planned for ${monthName(ym)}", "Iliyopangwa ${monthName(ym)}"), kes(p))
                KesField(text, { text = it }, L("How much have you paid in total?", "Umelipa kiasi gani kwa jumla?"))
                when {
                    x == 0L -> Muted(L("Nothing paid yet. This marks the bill as not paid, with the full ${kes(p)} still set aside.", "Hakuna kilicholipwa bado. Hii inaweka bili kama haijalipwa, ${kes(p)} yote ikibaki imetengwa."))
                    x == p -> Text(L("Paid in full, exactly as planned.", "Imelipwa yote, kama ilivyopangwa."), color = P.okInk)
                    x > p -> Text(L("${kes(x - p)} more than planned. The extra comes out of your spending money, so Safe to spend goes down.",
                        "${kes(x - p)} zaidi ya mpango. Ziada inatoka kwenye pesa zako za matumizi, kwa hiyo Salama kutumia inapungua."), color = MaterialTheme.colorScheme.error)
                    else -> Column {
                        Choice(!settled, L("I still owe ${kes(p - x)}", "Bado nadaiwa ${kes(p - x)}"), L("It stays set aside until you pay the rest.", "Inabaki imetengwa hadi ulipe kilichobaki.")) { settled = false }
                        Choice(settled, L("That settles it", "Hiyo imemaliza"), L("The bill came in lower. ${kes(p - x)} goes back to your spending money.", "Bili ilikuja chini. ${kes(p - x)} inarudi kwenye pesa zako za matumizi.")) { settled = true }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                store.patch(Col.LINES, b.id, BillPay.fields(p, x, settled))
                val now = b.copy(fields = b.fields + BillPay.fields(p, x, settled))
                notify("${name(b)}: ${billStatus(now)}") { restore(store, b) }
                onDismiss()
            }) {
                Text(when { x == 0L -> L("Mark as not paid", "Weka haijalipwa"); x == p -> L("Mark paid in full", "Weka imelipwa yote"); else -> L("Mark ${kes(x)} paid", "Weka ${kes(x)} imelipwa") })
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(L("Cancel", "Ghairi")) } },
    )
}

@Composable
private fun Choice(selected: Boolean, title: String, sub: String, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().selectable(selected, onClick = onClick).padding(vertical = 4.dp), verticalAlignment = Alignment.Top) {
        RadioButton(selected, onClick = null, Modifier.padding(top = 2.dp, end = 8.dp))
        Column { Text(title, fontWeight = FontWeight.Medium); Muted(sub) }
    }
}
