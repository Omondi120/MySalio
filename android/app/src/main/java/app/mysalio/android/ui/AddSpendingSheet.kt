package app.mysalio.android.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.LaunchedEffect
import app.mysalio.android.data.Col
import app.mysalio.android.data.Defaults
import app.mysalio.android.data.L
import app.mysalio.android.data.Snapshot
import app.mysalio.android.data.catLabel
import app.mysalio.android.data.methodLabel
import app.mysalio.android.data.Store
import java.time.LocalDate
import java.util.UUID

/** Add spending in a few taps: amount, category, how it was paid, and an optional note. */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AddSpendingSheet(snap: Snapshot, store: Store, today: String, onDone: (String) -> Unit, onDismiss: () -> Unit) {
    val cats = snap.live(Col.CATEGORIES).filter { !it.bool("hidden") }.sortedBy { it.long("position") ?: Long.MAX_VALUE }
    var amount by remember { mutableStateOf("") }
    var catId by remember { mutableStateOf<String?>(null) }
    var method by remember { mutableStateOf((snap.setting("last_method") as? String)?.takeIf { it in Defaults.METHODS } ?: "M-Pesa") }
    var note by remember { mutableStateOf("") }
    var date by remember { mutableStateOf(today) }
    val yesterday = LocalDate.parse(today).minusDays(1).toString()
    val focus = remember { FocusRequester() }
    val value = parseKes(amount) ?: 0

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(
            Modifier.padding(horizontal = 20.dp).padding(bottom = 16.dp).navigationBarsPadding().imePadding()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(L("Add spending", "Ongeza matumizi"), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
            OutlinedTextField(
                value = amount,
                onValueChange = { amount = it.filter(Char::isDigit).take(9) },
                label = { Text(L("Amount", "Kiasi")) },
                prefix = { Text("KES ") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                textStyle = MaterialTheme.typography.headlineSmall,
                modifier = Modifier.fillMaxWidth().focusRequester(focus),
            )
            LaunchedEffect(Unit) { focus.requestFocus() }

            Text(L("Category", "Kategoria"), style = MaterialTheme.typography.labelLarge)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for (cat in cats) {
                    FilterChip(
                        selected = catId == cat.id,
                        onClick = { catId = cat.id },
                        label = { Text(listOfNotNull(cat.str("icon"), catLabel(cat.id, cat.str("name"))).joinToString(" ")) },
                    )
                }
            }

            Text(L("Paid with", "Umelipa kwa"), style = MaterialTheme.typography.labelLarge)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for (m in Defaults.METHODS) FilterChip(selected = method == m, onClick = { method = m }, label = { Text(methodLabel(m)!!) })
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = date == today, onClick = { date = today }, label = { Text(L("Today", "Leo")) })
                FilterChip(selected = date == yesterday, onClick = { date = yesterday }, label = { Text(L("Yesterday", "Jana")) })
            }

            OutlinedTextField(
                value = note, onValueChange = { note = it.take(120) },
                label = { Text(L("Note (optional)", "Maelezo (si lazima)")) }, singleLine = true, modifier = Modifier.fillMaxWidth(),
            )

            Button(
                onClick = {
                    val cat = catId ?: return@Button
                    store.put(Col.TX, UUID.randomUUID().toString(), mapOf(
                        "date" to date, "amount" to value, "cat_id" to cat, "method" to method,
                        "note" to note.trim().ifEmpty { null },
                    ))
                    if (snap.setting("last_method") != method) store.setSetting("last_method", method)
                    onDone(L("Added ${kes(value)}", "${kes(value)} imerekodiwa"))
                },
                enabled = value > 0 && catId != null,
                modifier = Modifier.fillMaxWidth(),
            ) { Text(if (value > 0) L("Add ${kes(value)}", "Rekodi ${kes(value)}") else L("Add", "Ongeza")) }
        }
    }
}
