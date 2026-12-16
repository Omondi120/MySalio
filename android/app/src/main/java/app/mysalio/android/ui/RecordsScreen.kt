package app.mysalio.android.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.mysalio.android.data.Col
import app.mysalio.android.data.Rec
import app.mysalio.android.data.L
import app.mysalio.android.data.Snapshot
import app.mysalio.android.data.catLabel
import app.mysalio.android.data.methodLabel
import app.mysalio.android.data.purchases
import app.mysalio.android.data.Store
import app.mysalio.core.BudgetCalendar
import app.mysalio.core.Dates

/** This budget month's spending, newest day first, with a total for each day. */
@Composable
fun RecordsScreen(snap: Snapshot, store: Store, today: String, modifier: Modifier = Modifier) {
    val cal = BudgetCalendar((snap.setting("start_day") as? Number)?.toInt() ?: 1)
    var ym by remember { mutableStateOf(cal.ymOf(today)) }
    var confirm by remember { mutableStateOf<Rec?>(null) }
    val tx = snap.live(Col.TX).filter { r -> r.str("date")?.let { cal.ymOf(it) == ym } == true }
    val byDay = tx.groupBy { it.str("date")!! }.toSortedMap(compareByDescending { it })
    val total = tx.sumOf { it.long("amount") ?: 0 }

    LazyColumn(modifier, contentPadding = androidx.compose.foundation.layout.PaddingValues(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 96.dp)) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { ym = Dates.ymAdd(ym, -1) }) { Icon(LineIcons.Left, L("Previous month", "Mwezi uliopita")) }
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(monthLabel(ym), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Muted("${purchases(tx.size)} · ${kes(total)}")
                }
                IconButton(onClick = { ym = Dates.ymAdd(ym, 1) }, enabled = ym < cal.ymOf(today)) { Icon(LineIcons.Right, L("Next month", "Mwezi ujao")) }
            }
        }
        if (tx.isEmpty()) item { Muted(L("Nothing recorded in ${monthLabel(ym)}.", "Hakuna kilichorekodiwa ${monthLabel(ym)}."), Modifier.padding(vertical = 24.dp)) }
        for ((day, list) in byDay) {
            item(key = "h$day") {
                Row(Modifier.fillMaxWidth().padding(top = 16.dp, bottom = 4.dp)) {
                    Text(dayLabel(day, today), Modifier.weight(1f), fontWeight = FontWeight.SemiBold)
                    Muted(kes(list.sumOf { it.long("amount") ?: 0 }))
                }
                HorizontalDivider()
            }
            items(list.sortedByDescending { it.updatedAt }, key = { it.id }) { r ->
                val catId = r.str("cat_id") ?: ""
                val cat = snap.get(Col.CATEGORIES, catId)
                val catName = catLabel(catId, cat?.str("name"))
                Row(
                    Modifier.fillMaxWidth().clickable { confirm = r }.padding(vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(cat?.str("icon") ?: "•")
                    Column(Modifier.weight(1f)) {
                        Text(r.str("note") ?: catName)
                        Muted(listOfNotNull(catName.takeIf { r.str("note") != null }, methodLabel(r.str("method"))).joinToString(" · "))
                    }
                    Text(kes(r.long("amount") ?: 0), fontWeight = FontWeight.Medium)
                }
            }
        }
    }

    confirm?.let { r ->
        ConfirmDialog(
            title = L("Delete this purchase?", "Futa ununuzi huu?"),
            text = L("${kes(r.long("amount") ?: 0)} on ${dayLabel(r.str("date")!!, today)}. Your other devices will remove it too.", "${kes(r.long("amount") ?: 0)}, ${dayLabel(r.str("date")!!, today)}. Vifaa vyako vingine vitauondoa pia."),
            confirm = L("Delete", "Futa"),
            onConfirm = { store.delete(Col.TX, r.id) },
            onDismiss = { confirm = null },
        )
    }
}
