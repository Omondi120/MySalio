package app.mysalio.android.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.mysalio.android.data.Col
import app.mysalio.android.data.Snapshot
import app.mysalio.core.CategoryTone
import app.mysalio.core.Forecast
import app.mysalio.core.MySalioCore

@Composable
fun HomeScreen(snap: Snapshot, core: MySalioCore, onPlan: () -> Unit, modifier: Modifier = Modifier) {
    val ym = core.currentMonth
    val c = core.month(ym)
    val cal = core.calendar
    val name = (snap.setting("name") as? String)?.takeIf { it.isNotBlank() }

    Column(
        // Extra bottom space so the + button never covers the last row
        modifier.verticalScroll(rememberScrollState()).padding(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            if (name != null) "Hi $name" else "MySalio",
            style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold,
        )
        Muted("${shortDate(cal.ymStart(ym))} – ${shortDate(cal.ymEnd(ym))} · ${c.daysLeft} day${if (c.daysLeft == 1) "" else "s"} left")

        if (!c.hasPlan) {
            SectionCard {
                Text("Plan ${monthLabel(ym)}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Muted("Add your income, bills and spending limits, and MySalio turns them into one number: what's safe to spend today.")
                Button(onClick = onPlan) { Text("Set up this month") }
            }
            if (c.spent > 0) SectionCard { AmountRow("Spent this month", kes(c.spent), strong = true) }
            return@Column
        }

        // The one number
        // Same wording as the web app: once over, say "over by" with a positive amount, never a minus sign
        val monthOver = c.spendable < 0          // the whole month is overspent: a daily guide no longer means anything
        val safe = roundKes(c.safeToday)
        val over = monthOver || safe < 0
        val big = if (monthOver) -c.spendable else if (safe < 0) -safe else safe
        Card(
            colors = CardDefaults.cardColors(containerColor = DeepGreen, contentColor = Color.White),
            shape = MaterialTheme.shapes.extraLarge,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(Modifier.padding(20.dp)) {
                Text(
                    when { monthOver -> "Over this month's budget by"; safe < 0 -> "Over today's guide by"; else -> "Safe to spend today" },
                    color = if (over) AmberSoft else Color.White.copy(alpha = 0.8f),
                )
                Row(verticalAlignment = Alignment.Bottom) {
                    Text("KES ", color = Mint, fontSize = 20.sp, modifier = Modifier.padding(bottom = 8.dp))
                    Text(num(big), fontSize = 48.sp, fontWeight = FontWeight.Bold, color = if (over) AmberSoft else Color.White)
                }
                Text(
                    "Spent ${kes(c.spentToday)} of ${kes(c.dailyGuide)} for today",
                    color = Color.White.copy(alpha = 0.8f),
                )
                Spacer(Modifier.height(10.dp))
                val used = if (c.dailyGuide > 0) (c.spentToday / c.dailyGuide).toFloat().coerceIn(0f, 1f) else 1f
                LinearProgressIndicator(
                    progress = { used },
                    modifier = Modifier.fillMaxWidth().height(6.dp),
                    color = if (over) AmberSoft else Mint,
                    trackColor = Color.White.copy(alpha = 0.15f),
                    gapSize = 0.dp,
                    drawStopIndicator = {},
                )
            }
        }

        SectionCard {
            AmountRow("Left to spend this month", kes(c.spendable), strong = true)
            AmountRow("Spent so far", kes(c.spent))
            if (c.unpaidFixed > 0) AmountRow("Bills still to pay (${c.unpaidCount})", kes(c.unpaidFixed))
            if (c.unplanned > 0) AmountRow("Spent outside your limits", kes(c.unplanned))
        }

        ForecastCard(core.forecast())

        if (c.cats.isNotEmpty()) {
            SectionCard {
                SectionTitle("Spending limits")
                for (x in c.cats) {
                    val cat = snap.get(Col.CATEGORIES, x.catId)
                    val label = listOfNotNull(cat?.str("icon"), cat?.str("name") ?: x.catId).joinToString(" ")
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(Modifier.fillMaxWidth()) {
                            Text(label, Modifier.weight(1f))
                            Text(
                                if (x.left >= 0) "${kes(x.left)} left" else "${kes(-x.left)} over",
                                color = toneColor(x.tone),
                                fontWeight = FontWeight.Medium,
                            )
                        }
                        LinearProgressIndicator(
                            progress = { (x.pct / 100).toFloat().coerceIn(0f, 1f) },
                            color = toneColor(x.tone),
                            trackColor = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier.fillMaxWidth(),
                            gapSize = 0.dp,
                            drawStopIndicator = {},
                        )
                        Muted("${kes(x.spent)} of ${kes(x.limit)}" + if (x.carried > 0) " (incl. ${kes(x.carried)} carried over)" else "")
                    }
                }
            }
        }
    }
}

@Composable
private fun toneColor(t: CategoryTone): Color = when (t) {
    CategoryTone.OK -> Mint
    CategoryTone.AMBER -> Amber
    CategoryTone.LIMIT_REACHED, CategoryTone.OVER -> MaterialTheme.colorScheme.error
}

@Composable
private fun ForecastCard(f: Forecast?) {
    if (f == null) return
    SectionCard {
        SectionTitle("Will I make it to payday?")
        when (f) {
            is Forecast.TooEarly -> Muted(
                "Ask again in ${f.needDays} day${if (f.needDays == 1) "" else "s"}: MySalio needs a few days of spending to see your pace.",
            )
            is Forecast.Ready -> {
                Text(
                    if (f.ok) "On track" else "Tight",
                    color = if (f.ok) Mint else Amber,
                    style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold,
                )
                AmountRow("Your pace", "${kes(f.pace)} a day")
                if (f.ok) {
                    AmountRow("Left on ${shortDate(f.lastDay)}", kes(f.end), strong = true)
                } else {
                    f.runOut?.let { AmountRow("Money runs out", shortDate(it), strong = true) }
                    AmountRow("Short by ${shortDate(f.lastDay)}", kes(-f.end))
                    Muted("Keep to ${kes(f.guide)} a day to last until payday (${shortDate(f.payday)}).")
                }
            }
        }
    }
}
