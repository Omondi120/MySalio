package app.mysalio.android.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.mysalio.android.data.Coach
import app.mysalio.android.data.Col
import app.mysalio.android.data.L
import app.mysalio.android.data.Snapshot
import app.mysalio.android.data.catLabel
import app.mysalio.core.MySalioCore

private val Gold = Color(0xFFB9832A)
private val GoldSoft = Color(0xFFF6EAD0)

@Composable
private fun rememberCoach(snap: Snapshot, core: MySalioCore, today: String): Coach.Result = remember(snap, today) {
    Coach.of(snap, core, today, Coach.Names(
        kes = { kes(it) }, date = { shortDate(it) },
        cat = { id -> catLabel(id, snap.get(Col.CATEGORIES, id)?.str("name")) },
    ))
}

/** Home: one row about what Money Coach found. On Free it shows what Premium adds instead of the numbers. */
@Composable
fun CoachCard(snap: Snapshot, core: MySalioCore, today: String, onOpen: () -> Unit) {
    val sub = if (!Device.premium) L("Premium · ideas from how you spend", "Premium · mawazo kutokana na jinsi unavyotumia") else {
        val r = rememberCoach(snap, core, today)
        val ideas = r.tips.count { !it.strength }
        when {
            r.canFree > 0 -> L("$ideas ideas for you · up to ${kes(r.canFree)} a month to free up", "Mawazo $ideas kwako · hadi ${kes(r.canFree)} kwa mwezi ya kuokoa")
            ideas > 0 -> L("$ideas ${if (ideas == 1) "idea" else "ideas"} for you, from how you spend", "Mawazo $ideas kwako, kutokana na jinsi unavyotumia")
            else -> L("See what's working for you", "Ona kinachokufaa")
        }
    }
    Row(
        Modifier.fillMaxWidth().clip(MaterialTheme.shapes.large).background(MaterialTheme.colorScheme.surface)
            .clickable(role = Role.Button, onClick = onOpen).heightIn(min = 64.dp).padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(36.dp).clip(CircleShape).background(GoldSoft), contentAlignment = Alignment.Center) { Text("✦", color = Gold, fontSize = 17.sp) }
        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(L("Money Coach", "Kocha wa Pesa"), fontWeight = FontWeight.SemiBold)
                Text("Premium", color = Color(0xFF8A5F17), style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(start = 6.dp).clip(CircleShape).background(GoldSoft).padding(horizontal = 7.dp, vertical = 1.dp))
            }
            Text(sub, color = P.muted, style = MaterialTheme.typography.bodySmall)
        }
        Text("›", color = P.muted, fontSize = 20.sp)
    }
}

/** Money Coach: what was noticed, one thing to try, and what's already working. The person decides; nothing changes by itself. */
@Composable
fun CoachSheet(snap: Snapshot, core: MySalioCore, today: String, onGo: (Coach.Go) -> Unit, onDismiss: () -> Unit) {
    val r = rememberCoach(snap, core, today)
    val tips = r.tips.filter { !it.strength }
    val strengths = r.tips.filter { it.strength }
    Sheet(L("Money Coach", "Kocha wa Pesa"), onDismiss) {
        Text(
            if (r.canFree > 0) L("Up to ${kes(r.canFree)} a month you could free up, from your own habits.", "Hadi ${kes(r.canFree)} kwa mwezi unaweza kuokoa, kutokana na tabia zako.")
            else L("Ideas from your own habits, to keep more of your money.", "Mawazo kutokana na tabia zako, ili ubaki na pesa zaidi."),
            fontWeight = FontWeight.SemiBold,
        )
        val weeks = Math.round(minOf(r.dataDays, 56) / 7.0)
        Muted(if (r.dataDays >= 14) L("Read from your last $weeks weeks of records and your plan. You decide what to try; nothing changes by itself.",
            "Kutoka rekodi zako za wiki $weeks zilizopita na mpango wako. Wewe ndiye unaamua; hakuna kinachobadilika chenyewe.")
        else L("You decide what to try; nothing changes by itself.", "Wewe ndiye unaamua; hakuna kinachobadilika chenyewe."))
        Muted(L("General budgeting ideas, not financial advice.", "Mawazo ya jumla ya bajeti, si ushauri wa kifedha."))
        if (tips.isNotEmpty()) Text(L("Try this", "Jaribu hivi"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        tips.forEach { TipCard(it, onGo) }
        if (strengths.isNotEmpty()) Text(L("What's working", "Kinachofanya kazi"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        strengths.forEach { TipCard(it, onGo) }
    }
}

@Composable
private fun TipCard(t: Coach.Tip, onGo: (Coach.Go) -> Unit) {
    SectionCard {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            if (t.strength) Badge("✓", P.okInk, P.okSoft) else Badge("→", P.amberInk, P.amberSoft)
            Text(t.title, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            t.saving?.takeIf { it > 0 }?.let {
                Text("+${kes(it)}/${L("mo", "mwezi")}", color = P.okInk, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold,
                    modifier = Modifier.clip(CircleShape).background(P.okSoft).padding(horizontal = 8.dp, vertical = 2.dp))
            }
        }
        Muted(t.why)
        Text(t.action)
        t.go?.let { g ->
            TextButton(onClick = { onGo(g) }) {
                Text(when (g) {
                    Coach.Go.BUDGET -> L("Change it in Budget ›", "Badilisha kwenye Bajeti ›")
                    Coach.Go.ADD -> L("Add a purchase ›", "Ongeza ununuzi ›")
                    Coach.Go.INSIGHTS -> L("See it in Insights ›", "Ona kwenye Uchambuzi ›")
                })
            }
        }
    }
}
