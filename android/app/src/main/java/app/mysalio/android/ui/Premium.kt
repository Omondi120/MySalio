package app.mysalio.android.ui

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.mysalio.android.data.L
import app.mysalio.android.data.PlanRules
import app.mysalio.android.data.Tier
import app.mysalio.android.data.days
import java.time.Instant
import java.time.ZoneId

/**
 * What's kept on this phone only, like the one-file app's localStorage: the plan (trial start, Premium until),
 * the last backup, and which week and year reviews were already seen.
 */
object Device {
    private var prefs: SharedPreferences? = null

    var trialStart by mutableLongStateOf(0L); private set
    var until by mutableStateOf<Long?>(null); private set
    var backupAt by mutableStateOf<Long?>(null); private set
    var weekSeen by mutableStateOf<String?>(null); private set
    var yearSeen by mutableStateOf<String?>(null); private set
    var trialSnooze by mutableLongStateOf(0L); private set
    var endSeen by mutableStateOf(false); private set
    /** "Preview before launch": see the app as Trial, Free or Paid. Not saved: back to the real plan next time. */
    var preview by mutableStateOf<Tier?>(null)

    fun init(context: Context) {
        val p = context.getSharedPreferences("mysalio.device", Context.MODE_PRIVATE)
        prefs = p
        // The trial starts on first use
        trialStart = p.getLong("trial_start", 0L).takeIf { it > 0 } ?: System.currentTimeMillis().also { p.edit().putLong("trial_start", it).apply() }
        until = p.getLong("until", 0L).takeIf { it > 0 }
        backupAt = p.getLong("backup_at", 0L).takeIf { it > 0 }
        weekSeen = p.getString("week_seen", null)
        yearSeen = p.getString("year_seen", null)
        trialSnooze = p.getLong("trial_snooze", 0L)
        endSeen = p.getBoolean("end_seen", false)
    }

    /** The budget was erased: the last backup says nothing about the new, empty one. */
    fun forgetBackup() { backupAt = null; prefs?.edit()?.remove("backup_at")?.apply() }
    fun backedUp(at: Long) { backupAt = at; prefs?.edit()?.putLong("backup_at", at)?.apply() }
    fun seeWeek(mon: String) { weekSeen = mon; prefs?.edit()?.putString("week_seen", mon)?.apply() }
    fun seeYear(y: String) { yearSeen = y; prefs?.edit()?.putString("year_seen", y)?.apply() }
    fun snoozeTrial(untilMs: Long) { trialSnooze = untilMs; prefs?.edit()?.putLong("trial_snooze", untilMs)?.apply() }
    fun seeEnd() { endSeen = true; prefs?.edit()?.putBoolean("end_seen", true)?.apply() }

    val realTier: Tier get() = PlanRules.tier(trialStart, until, System.currentTimeMillis())
    val tier: Tier get() = preview ?: realTier
    val premium: Boolean get() = tier != Tier.FREE
    val trialDaysLeft: Int get() = PlanRules.daysLeft(trialStart, System.currentTimeMillis())
    val trialEnds: Long get() = PlanRules.trialEnds(trialStart)
}

fun msDate(ms: Long): String = shortDate(Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault()).toLocalDate().toString())

/** What each Premium entry point offers, so the sheet speaks to what was tapped. */
enum class Perk(private val en: Pair<String, String>, private val sw: Pair<String, String>) {
    PLAN("Get the full picture" to "Money Coach, Insights, a payday forecast, your year in review and savings goals, on top of everything that's free.",
        "Pata picha kamili" to "Kocha wa Pesa, uchambuzi, utabiri wa mshahara, mwaka wako kwa muhtasari na malengo ya akiba, juu ya kila kilicho bure."),
    INSIGHTS("See where your money really goes" to "Spending trends, every category against its limit, and how this month compares with the last.",
        "Ona pesa yako inakoenda" to "Mwenendo wa matumizi, kila kategoria dhidi ya kikomo chake, na mwezi huu ukilinganishwa na uliopita."),
    FORECAST("Know if you'll make it to payday" to "A forecast from your own spending pace: whether this month's money lasts until payday, and the daily amount that gets you there.",
        "Jua kama utafika siku ya mshahara" to "Utabiri kutokana na kasi yako ya matumizi: kama pesa ya mwezi huu itatosha hadi mshahara, na kiasi cha kila siku kitakachokufikisha."),
    YEAR("Your whole year at a glance" to "Every month of the year side by side, with totals and your best months.",
        "Mwaka wako wote kwa mtazamo mmoja" to "Kila mwezi wa mwaka bega kwa bega, pamoja na jumla na miezi yako bora."),
    HISTORY("Look back at every month" to "Last month stays free. Premium opens every month before it: what you planned, what you spent and how each one ended.",
        "Angalia kila mwezi uliopita" to "Mwezi uliopita ni bure. Premium hufungua kila mwezi kabla yake: ulichopanga, ulichotumia na jinsi kila mmoja ulivyoisha."),
    COACH("Your own Money Coach" to "Recommendations from how you actually spend: what to try, what it frees up a month, and what's already working. You decide; nothing changes by itself.",
        "Kocha wako wa Pesa" to "Mapendekezo kutokana na jinsi unavyotumia: cha kujaribu, kinachookoa kwa mwezi, na kinachofanya kazi tayari. Wewe ndiye unaamua; hakuna kinachobadilika chenyewe."),
    GOALS("Save towards what matters" to "Set savings goals and see how close you are, month by month.",
        "Weka akiba kwa kilicho muhimu" to "Weka malengo ya akiba na uone umekaribia kiasi gani, mwezi kwa mwezi.");

    val title: String get() = L(en.first, sw.first)
    val text: String get() = L(en.second, sw.second)
}

/** The plan's status line: Premium until, trial days left, or Free. */
fun planStatus(): String = when (Device.tier) {
    Tier.PAID -> L("You're on Premium${Device.until?.let { " until " + msDate(it) } ?: ""}. Thank you for supporting MySalio.",
        "Uko kwenye Premium${Device.until?.let { " hadi " + msDate(it) } ?: ""}. Asante kwa kuunga mkono MySalio.")
    Tier.TRIAL -> L("Free trial: ${days(Device.trialDaysLeft)} left. Everything is unlocked until ${msDate(Device.trialEnds)}.",
        "Jaribio la bure: siku ${Device.trialDaysLeft} zimebaki. Kila kitu kiko wazi hadi ${msDate(Device.trialEnds)}.")
    Tier.FREE -> L("Your free trial has ended. Safe to spend, logging and your budget stay free, always.",
        "Jaribio lako la bure limeisha. Salama kutumia, kurekodi na bajeti yako vinabaki bure, daima.")
}

/** A crown on a soft gold circle (the one-file app's Premium illustration). */
@Composable
fun Crown(modifier: Modifier = Modifier) {
    val gold = Color(0xFFD9A441)
    androidx.compose.foundation.Canvas(modifier.size(56.dp)) {
        val w = size.width
        drawCircle(gold.copy(alpha = 0.18f), radius = w / 2)
        val p = androidx.compose.ui.graphics.Path().apply {
            moveTo(w * 0.25f, w * 0.66f); lineTo(w * 0.22f, w * 0.36f); lineTo(w * 0.38f, w * 0.50f); lineTo(w * 0.5f, w * 0.30f)
            lineTo(w * 0.62f, w * 0.50f); lineTo(w * 0.78f, w * 0.36f); lineTo(w * 0.75f, w * 0.66f); close()
        }
        drawPath(p, gold)
        drawRect(gold, topLeft = androidx.compose.ui.geometry.Offset(w * 0.25f, w * 0.69f), size = androidx.compose.ui.geometry.Size(w * 0.5f, w * 0.06f))
    }
}

/** MySalio Premium: what it adds, the two plans, and the button. Payments aren't switched on yet, so nothing is charged. */
@Composable
fun PremiumSheet(perk: Perk, notify: Notify, onDismiss: () -> Unit) {
    var yearly by remember { mutableStateOf(true) }
    val t = Device.tier
    Sheet("MySalio Premium", onDismiss) {
        SectionCard {
            Crown(Modifier.align(Alignment.CenterHorizontally))
            Text(perk.title, style = MaterialTheme.typography.titleLarge)
            Muted(perk.text)
            Text(planStatus(), color = if (t == Tier.FREE) P.amberInk else P.okInk, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold,
                modifier = Modifier.fillMaxWidth().clip(MaterialTheme.shapes.small).background(if (t == Tier.FREE) P.amberSoft else P.okSoft).padding(10.dp))
        }
        // What Premium adds, two by two
        val perks = listOf(
            "📊" to (L("Insights", "Uchambuzi") to L("Trends and payday forecast", "Mwenendo na utabiri wa mshahara")),
            "🗂️" to (L("Your year", "Mwaka wako") to L("Every month side by side", "Kila mwezi bega kwa bega")),
            "✦" to (L("Money Coach", "Kocha wa Pesa") to L("Ideas from how you spend", "Mawazo kutokana na matumizi yako")),
            "◎" to (L("Goals", "Malengo") to L("Track how close", "Fuatilia ulipofika")),
        )
        for (row in perks.chunked(2)) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for ((ico, tx) in row) Column(
                Modifier.weight(1f).clip(MaterialTheme.shapes.medium).background(MaterialTheme.colorScheme.surfaceContainer).padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Badge(ico, P.okInk, P.okSoft)
                Text(tx.first, fontWeight = FontWeight.SemiBold)
                Text(tx.second, color = P.muted, style = MaterialTheme.typography.bodySmall)
            }
        }
        val free = L("Always free: Safe to spend, logging purchases, Records, Budget and bills, backup and export.",
            "Bure daima: Salama kutumia, kurekodi manunuzi, Rekodi, Bajeti na bili, nakala na kuhamisha.")
        if (t == Tier.PAID) { Muted(free); return@Sheet }
        PlanOption(yearly, L("Yearly", "Kila mwaka"), L("KES ${PlanRules.yearlyPerMonth} a month · save ${PlanRules.yearlySaving}%", "KES ${PlanRules.yearlyPerMonth} kwa mwezi · okoa ${PlanRules.yearlySaving}%"),
            kes(PlanRules.YEARLY), L("a year", "kwa mwaka"), L("Best value", "Bei bora")) { yearly = true }
        PlanOption(!yearly, L("Monthly", "Kila mwezi"), L("Pay month by month", "Lipa mwezi kwa mwezi"), kes(PlanRules.MONTHLY), L("a month", "kwa mwezi"), null) { yearly = false }
        Muted(free)
        val amt = kes(if (yearly) PlanRules.YEARLY else PlanRules.MONTHLY)
        val per = if (yearly) L("a year", "kwa mwaka") else L("a month", "kwa mwezi")
        val end = msDate(Device.trialEnds)
        // During the trial the button says when the first payment would be, so it never reads as "pay now"
        Button(
            onClick = {
                notify(if (t == Tier.TRIAL) L("Payments open when MySalio launches. Your trial keeps everything unlocked until then.", "Malipo yatafunguliwa MySalio ikizinduliwa. Jaribio lako linaacha kila kitu wazi hadi hapo.")
                else L("Payments open when MySalio launches.", "Malipo yatafunguliwa MySalio ikizinduliwa."), null)
            },
            modifier = Modifier.fillMaxWidth().height(60.dp),
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(if (t == Tier.TRIAL) L("Keep Premium after $end", "Endelea na Premium baada ya $end") else L("M-Pesa · opens at launch", "M-Pesa · itafunguliwa uzinduzi"), fontWeight = FontWeight.Bold)
                Text(if (t == Tier.TRIAL) L("$amt $per from $end · cancel anytime", "$amt $per kuanzia $end · sitisha wakati wowote") else L("$amt $per · cancel anytime", "$amt $per · sitisha wakati wowote"),
                    style = MaterialTheme.typography.labelSmall)
            }
        }
        Muted(if (t == Tier.TRIAL) L("Nothing is charged during your trial.", "Hakuna malipo wakati wa jaribio.") else L("Nothing is charged until payments open.", "Hakuna malipo hadi malipo yafunguliwe."))
    }
}

@Composable
private fun PlanOption(on: Boolean, name: String, note: String, price: String, per: String, tag: String?, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium)
            .border(if (on) 2.dp else 1.dp, if (on) P.accent else P.line, MaterialTheme.shapes.medium)
            .choice(on, onClick = onClick).padding(horizontal = 8.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = on, onClick = null)
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(name, fontWeight = FontWeight.SemiBold)
                if (tag != null) Text(tag, color = P.okInk, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(start = 6.dp).clip(CircleShape).background(P.okSoft).padding(horizontal = 8.dp, vertical = 2.dp))
            }
            Text(note, color = P.muted, style = MaterialTheme.typography.bodySmall)
        }
        Column(horizontalAlignment = Alignment.End) {
            Text(price, fontWeight = FontWeight.Bold)
            Text(per, color = P.muted, style = MaterialTheme.typography.bodySmall)
        }
    }
}

/** In place of a Premium screen on Free: what it adds and the way to the plans. */
@Composable
fun LockedView(perk: Perk, onPlans: () -> Unit, modifier: Modifier = Modifier) {
    Column(modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SectionCard {
            Crown(Modifier.align(Alignment.CenterHorizontally))
            Text(perk.title, style = MaterialTheme.typography.titleLarge, modifier = Modifier.align(Alignment.CenterHorizontally))
            Muted(perk.text)
            Button(onClick = onPlans, Modifier.fillMaxWidth().height(48.dp)) { Text(L("See Premium plans", "Angalia mipango ya Premium")) }
            Muted(L("From KES ${PlanRules.yearlyPerMonth} a month on the yearly plan", "Kuanzia KES ${PlanRules.yearlyPerMonth} kwa mwezi kwa mpango wa mwaka"))
        }
    }
}
