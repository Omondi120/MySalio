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
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.mysalio.android.data.Col
import app.mysalio.android.data.L
import app.mysalio.android.data.Sample
import app.mysalio.android.data.Snapshot
import app.mysalio.android.data.catLabel
import app.mysalio.android.data.days
import app.mysalio.core.CategoryTone
import app.mysalio.core.Forecast
import app.mysalio.core.MySalioCore

@Composable
fun HomeScreen(snap: Snapshot, core: MySalioCore, onPlan: () -> Unit, onSample: () -> Unit, modifier: Modifier = Modifier) {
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
            if (name != null) L("Hi $name", "Habari $name") else "MySalio",
            style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold,
        )
        Muted("${shortDate(cal.ymStart(ym))} – ${shortDate(cal.ymEnd(ym))} · " + L("${days(c.daysLeft)} left", "${days(c.daysLeft)} zimebaki"))

        if (!c.hasPlan) {
            SectionCard {
                Text(L("Plan ${monthLabel(ym)}", "Panga ${monthLabel(ym)}"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Muted(L("Add your income, bills and spending limits, and MySalio turns them into one number: what's safe to spend today.", "Weka mapato, bili na vikomo vya matumizi, na MySalio itavigeuza kuwa namba moja: unachoweza kutumia leo kwa usalama."))
                Button(onClick = onPlan) { Text(L("Set up this month", "Panga mwezi huu")) }
            }
            // A new, empty phone can look around with the sample month first (the one-file app's "Try it with test data")
            if (!snap.signedIn && Sample.isEmpty(snap)) {
                SectionCard {
                    Text(L("Just looking?", "Unaangalia tu?"), fontWeight = FontWeight.SemiBold)
                    Muted(L(
                        "See MySalio with a sample month before you set up your own. Loads a sample December: KES 30,000 budget and spending. Erase it any time from Account.",
                        "Ona MySalio na mwezi wa mfano kabla ya kupanga wako. Inaweka Desemba ya mfano: bajeti ya KES 30,000 na matumizi. Ifute wakati wowote kutoka Akaunti.",
                    ))
                    OutlinedButton(onClick = onSample) { Text(L("Try it with test data", "Jaribu na data ya mfano")) }
                }
            }
            if (c.spent > 0) SectionCard { AmountRow(L("Spent this month", "Umetumia mwezi huu"), kes(c.spent), strong = true) }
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
                    when { monthOver -> L("Over this month's budget by", "Umezidi bajeti ya mwezi kwa"); safe < 0 -> L("Over today's guide by", "Umezidi mwongozo wa leo kwa"); else -> L("Safe to spend today", "Salama kutumia leo") },
                    color = if (over) AmberSoft else Color.White.copy(alpha = 0.8f),
                )
                Row(verticalAlignment = Alignment.Bottom) {
                    Text("KES ", color = Mint, fontSize = 20.sp, modifier = Modifier.padding(bottom = 8.dp))
                    Text(num(big), fontSize = 48.sp, fontWeight = FontWeight.Bold, color = if (over) AmberSoft else Color.White)
                }
                Text(
                    L("Spent ${kes(c.spentToday)} of ${kes(c.dailyGuide)} for today", "Umetumia ${kes(c.spentToday)} kati ya ${kes(c.dailyGuide)} ya leo"),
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
            AmountRow(L("Left to spend this month", "Kilichobaki kutumia mwezi huu"), kes(c.spendable), strong = true)
            AmountRow(L("Spent so far", "Umetumia hadi sasa"), kes(c.spent))
            if (c.unpaidFixed > 0) AmountRow(L("Bills still to pay", "Bili ambazo hazijalipwa") + " (${c.unpaidCount})", kes(c.unpaidFixed))
            if (c.unplanned > 0) AmountRow(L("Spent outside your limits", "Matumizi nje ya vikomo"), kes(c.unplanned))
        }

        ForecastCard(core.forecast())

        if (c.cats.isNotEmpty()) {
            SectionCard {
                SectionTitle(L("Spending limits", "Vikomo vya matumizi"))
                for (x in c.cats) {
                    val cat = snap.get(Col.CATEGORIES, x.catId)
                    val label = listOfNotNull(cat?.str("icon"), catLabel(x.catId, cat?.str("name"))).joinToString(" ")
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(Modifier.fillMaxWidth()) {
                            Text(label, Modifier.weight(1f))
                            Text(
                                if (x.left >= 0) L("${kes(x.left)} left", "${kes(x.left)} imebaki") else L("${kes(-x.left)} over", "${kes(-x.left)} zaidi"),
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
                        Muted(L("${kes(x.spent)} of ${kes(x.limit)}", "${kes(x.spent)} kati ya ${kes(x.limit)}") + if (x.carried > 0) L(" (incl. ${kes(x.carried)} carried over)", " (pamoja na ${kes(x.carried)} iliyohamishwa)") else "")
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
fun ForecastCard(f: Forecast?) {
    if (f == null) return
    SectionCard {
        SectionTitle(L("Will I make it to payday?", "Utafika siku ya mshahara?"))
        when (f) {
            is Forecast.TooEarly -> Muted(
                L("Ask again in ${days(f.needDays)}: MySalio needs a few days of spending to see your pace.", "Uliza tena baada ya ${days(f.needDays)}: MySalio inahitaji siku chache za matumizi kuona kasi yako."),
            )
            is Forecast.Ready -> {
                Text(
                    if (f.ok) L("On track", "Uko sawa") else L("Tight", "Inabana"),
                    color = if (f.ok) Mint else Amber,
                    style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold,
                )
                AmountRow(L("Your pace", "Kasi yako"), L("${kes(f.pace)} a day", "${kes(f.pace)} kwa siku"))
                if (f.ok) {
                    AmountRow(L("Left on ${shortDate(f.lastDay)}", "Itabaki ${shortDate(f.lastDay)}"), kes(f.end), strong = true)
                } else {
                    f.runOut?.let { AmountRow(L("Money runs out", "Pesa itaisha"), shortDate(it), strong = true) }
                    AmountRow(L("Short by ${shortDate(f.lastDay)}", "Upungufu kufikia ${shortDate(f.lastDay)}"), kes(-f.end))
                    Muted(L("Keep to ${kes(f.guide)} a day to last until payday (${shortDate(f.payday)}).", "Tumia ${kes(f.guide)} kwa siku ili pesa itoshe hadi mshahara (${shortDate(f.payday)})."))
                }
            }
        }
    }
}
