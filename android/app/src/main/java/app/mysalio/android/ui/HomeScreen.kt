package app.mysalio.android.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.Icon
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import app.mysalio.android.data.BudgetMapper
import app.mysalio.android.data.Col
import app.mysalio.android.data.L
import app.mysalio.android.data.Rec
import app.mysalio.android.data.Sample
import app.mysalio.android.data.Snapshot
import app.mysalio.android.data.Store
import app.mysalio.android.data.catLabel
import androidx.compose.material3.TextButton
import app.mysalio.android.data.days
import app.mysalio.core.CategoryLimit
import app.mysalio.core.CategoryTone
import app.mysalio.core.Forecast
import app.mysalio.core.MySalioCore

/** What's open on top of Home. */
sealed interface HomeSheet {
    data object Safe : HomeSheet
    data object Month : HomeSheet
    data object Spendable : HomeSheet
    data object Reserved : HomeSheet
    data object Limits : HomeSheet
    data object Unplanned : HomeSheet
    data class Cat(val id: String) : HomeSheet
    data class Bill(val id: String) : HomeSheet
}

@Composable
fun HomeScreen(
    snap: Snapshot, store: Store, core: MySalioCore, today: String, notify: Notify,
    onPlan: () -> Unit, onSample: () -> Unit, onAdd: (catId: String?) -> Unit, onEditTx: (Rec) -> Unit, onGoals: () -> Unit,
    onPremium: (Perk) -> Unit, onWeek: (String) -> Unit, onYear: (String) -> Unit, onMonth: () -> Unit,
    onInsights: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val backup = rememberBackup(snap, store, today, notify)
    val ym = core.currentMonth
    val c = core.month(ym)
    val cal = core.calendar
    val name = (snap.setting("name") as? String)?.takeIf { it.isNotBlank() }
    // The greeting follows the clock: checked each minute while Home is showing
    var hour by remember { mutableStateOf(java.time.LocalTime.now().hour) }
    androidx.compose.runtime.LaunchedEffect(Unit) {
        while (true) { kotlinx.coroutines.delay(60_000); hour = java.time.LocalTime.now().hour }
    }
    var sheet by remember { mutableStateOf<HomeSheet?>(null) }
    var quickSetup by remember { mutableStateOf(false) }
    var coachOpen by remember { mutableStateOf(false) }

    Column(
        // Extra bottom space so the + button never covers the last row
        modifier.verticalScroll(rememberScrollState()).padding(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            greeting(hour, name),
            style = MaterialTheme.typography.headlineSmall, modifier = Modifier.rise(0).asHeading(),
        )
        // A personal line: whatever matters most about today (payday, a bill due, how the evening went)
        Text(
            app.mysalio.android.data.HomeLine.of(app.mysalio.android.data.HomeLine.Day(
                hour, today, c.hasPlan, cal.ymStart(ym) == today, c.daysLeft, c.spentToday, c.safeToday, c.spendable,
                app.mysalio.android.data.HomeLine.billsDue(snap, ym, today),
            )),
            style = MaterialTheme.typography.bodyLarge, modifier = Modifier.rise(25).padding(top = 0.dp),
        )
        // The month's dates open the calendar, as the one-file app's header does
        val dates = "${shortDate(cal.ymStart(ym))} – ${shortDate(cal.ymEnd(ym))} · " + L("${days(c.daysLeft)} left", "${days(c.daysLeft)} zimebaki")
        Row(
            Modifier.rise(50).clip(MaterialTheme.shapes.small).heightIn(min = 48.dp)
                .clickable(onClickLabel = L("Open the calendar", "Fungua kalenda")) { sheet = HomeSheet.Month }
                .clearAndSetSemantics { contentDescription = dates; role = Role.Button }.padding(end = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(LineIcons.Calendar, null, tint = P.muted, modifier = Modifier.size(18.dp))
            Text("  $dates", color = P.muted, style = MaterialTheme.typography.bodyMedium)
            Icon(LineIcons.Right, null, tint = P.muted, modifier = Modifier.size(16.dp))
        }

        if (!c.hasPlan) {
            HomeCards(core, today, notify, onYear = onYear, onWeek = onWeek, onPremium = { onPremium(Perk.PLAN) })
            SectionCard {
                Sprout(Modifier.align(Alignment.CenterHorizontally))
                Text(L("Plan ${monthLabel(ym)}", "Panga ${monthLabel(ym)}"), style = MaterialTheme.typography.titleMedium)
                Muted(L("Three quick questions (payday, income, big bills) and MySalio works out what's safe to spend each day.", "Maswali matatu mafupi (mshahara, mapato, bili kubwa) na MySalio itakokotoa unachoweza kutumia kwa usalama kila siku."))
                Button(onClick = { quickSetup = true }, modifier = Modifier.fillMaxWidth().height(48.dp)) { Text(L("Set up in a minute", "Panga kwa dakika moja")) }
                TextButton(onClick = onPlan, modifier = Modifier.fillMaxWidth()) { Text(L("Or plan it yourself in Budget", "Au panga mwenyewe kwenye Bajeti")) }
            }
            // A new, empty phone can look around with the sample year first (the one-file app's "Try it with test data")
            if (!snap.signedIn && Sample.isEmpty(snap)) {
                SectionCard {
                    Text(L("Just looking?", "Unaangalia tu?"), fontWeight = FontWeight.SemiBold)
                    Muted(L(
                        "See MySalio with sample data before you set up your own: a made-up 2026 up to today, with monthly budgets and spending. Erase it any time from Account.",
                        "Ona MySalio na data ya mfano kabla ya kupanga yako: mwaka 2026 wa kubuni hadi leo, na bajeti za kila mwezi na matumizi. Ifute wakati wowote kutoka Akaunti.",
                    ))
                    OutlinedButton(onClick = onSample) { Text(L("Try it with test data", "Jaribu na data ya mfano")) }
                }
            }
            if (c.spent > 0) SectionCard { AmountRow(L("Spent this month", "Umetumia mwezi huu"), kes(c.spent), strong = true) }
            if (quickSetup) QuickSetup(snap, store, core, onDone = { quickSetup = false; notify(it, null) }, onDismiss = { quickSetup = false })
            return@Column
        }

        Box(Modifier.rise(100)) { Hero(c.spendable, c.safeToday, c.spentToday, c.dailyGuide, c.daysLeft) { sheet = HomeSheet.Safe } }

        // Two tiles under the hero, each opening how it's made up; stacked when the phone's text is large
        val tiles: @Composable (Modifier) -> Unit = { m ->
            StatTile(L("Spendable left", "Kilichobaki kutumia"), c.spendable, L("of ${kes(c.income)} income", "kati ya mapato ya ${kes(c.income)}"),
                neg = c.spendable < 0, modifier = m) { sheet = HomeSheet.Spendable }
            StatTile(L("Reserved", "Kilichotengwa"), c.unpaidFixed + c.saveTotal,
                if (c.unpaidLoans > 0) L("Unpaid bills, loans + savings", "Bili, mikopo + akiba") else L("Unpaid bills + savings", "Bili zisizolipwa + akiba"),
                modifier = m) { sheet = HomeSheet.Reserved }
        }
        if (LocalDensity.current.fontScale >= 1.3f) Column(Modifier.rise(150), verticalArrangement = Arrangement.spacedBy(10.dp)) { tiles(Modifier.fillMaxWidth()) }
        else Row(Modifier.rise(150), horizontalArrangement = Arrangement.spacedBy(10.dp)) { tiles(Modifier.weight(1f)) }

        // Last week's and last year's reviews, and the trial: under the main number, never above it
        Column(Modifier.rise(200)) { HomeCards(core, today, notify, onYear = onYear, onWeek = onWeek, onPremium = { onPremium(Perk.PLAN) }) }

        // Needs attention: bills not paid yet, soonest due first, each one tap from paid
        val unpaid = byDue(BudgetMapper.linesOf(snap, ym).filter { it.str("type") == "fixed" && !it.bool("paid") })
        if (unpaid.isNotEmpty()) {
            SecHead(L("Needs attention", "Inahitaji umakini"), "${unpaid.size}")
            for (b in unpaid) BillAlert(b, today) { sheet = HomeSheet.Bill(b.id) }
        }

        // The 3 limits most used up; the rest one tap away
        if (c.cats.isNotEmpty()) {
            SecHead(L("Spending limits ›", "Vikomo vya matumizi ›"), L("${kes(c.spent - c.unplanned)} of ${kes(c.limitTotal)}", "${kes(c.spent - c.unplanned)} kati ya ${kes(c.limitTotal)}")) { sheet = HomeSheet.Limits }
            SectionCard(pad = false) {
                val shown = c.cats.sortedByDescending { it.pct }.take(3)
                shown.forEachIndexed { i, x ->
                    if (i > 0) HorizontalDivider(color = P.line)
                    LimitRow(snap, x, prevYm = app.mysalio.core.Dates.ymAdd(ym, -1)) { sheet = HomeSheet.Cat(x.catId) }
                }
                if (c.cats.size > shown.size) {
                    HorizontalDivider(color = P.line)
                    Text(L("See all ${c.cats.size} limits", "Ona vikomo vyote ${c.cats.size}"), color = P.accent, fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.fillMaxWidth().clickable { sheet = HomeSheet.Limits }.padding(16.dp))
                }
            }
        } else {
            Muted(L("No spending limits yet. Add them in Budget.", "Bado hakuna vikomo vya matumizi. Viweke kwenye Bajeti."),
                Modifier.heightIn(min = 48.dp).tap(L("Open Budget", "Fungua Bajeti"), onPlan).padding(vertical = 14.dp))
        }

        // Unplanned spending: one amber row
        if (c.unplanned > 0) {
            val names = c.byCat.keys.filter { id -> c.cats.none { it.catId == id } }.map { catLabel(it, snap.get(Col.CATEGORIES, it)?.str("name")) }
            Row(
                Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium).background(P.unpl).clickable { sheet = HomeSheet.Unplanned }.padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Badge("!", P.unplInk, P.amberSoft)
                Column(Modifier.weight(1f).padding(start = 12.dp)) {
                    Text(L("${kes(c.unplanned)} unplanned", "${kes(c.unplanned)} bila mpango"), fontWeight = FontWeight.SemiBold, color = P.unplInk)
                    Text(names.joinToString(", "), color = P.unplInk, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Text("›", color = P.unplInk, fontSize = 20.sp)
            }
        }

        // The payday forecast is Premium; on Free, one row says what it is
        if (Device.premium) ForecastCard(core.forecast(), brief = true)
        else Row(Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium).clickable { onPremium(Perk.FORECAST) }.padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Badge("★", P.amberInk, P.amberSoft)
            Column(Modifier.weight(1f).padding(start = 12.dp)) {
                Text(L("Will I make it to payday?", "Utafika siku ya mshahara?"), fontWeight = FontWeight.SemiBold)
                Muted(L("Premium · a forecast from your own spending pace", "Premium · utabiri kutokana na kasi yako ya matumizi"))
            }
        }

        // Money Coach (Premium): recommendations from how this person spends
        CoachCard(snap, core, today) { if (Device.premium) coachOpen = true else onPremium(Perk.COACH) }
        if (coachOpen) CoachSheet(snap, core, today, onGo = { g ->
            coachOpen = false
            when (g) {
                app.mysalio.android.data.Coach.Go.BUDGET -> onPlan()
                app.mysalio.android.data.Coach.Go.ADD -> onAdd(null)
                app.mysalio.android.data.Coach.Go.INSIGHTS -> onInsights()
            }
        }, onDismiss = { coachOpen = false })

        // Savings goals, compact; a quiet pointer while there are none (not on Free: a suggestion that turns out to be a paywall feels like a trick)
        val goals = snap.live(Col.GOALS).sortedBy { it.updatedAt }
        if (goals.isNotEmpty()) {
            SecHead(L("Savings goals ›", "Malengo ya akiba ›"), "${goals.size}", onGoals)
            SectionCard {
                goals.take(3).forEachIndexed { i, g ->
                    if (i > 0) HorizontalDivider(color = P.line)
                    progressOf(core, g.id)?.let { GoalRow(g, it, onGoals) }
                }
            }
        } else if (Device.premium) {
            Row(Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium).clickable(onClick = onGoals).padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Badge("◎", P.accent, P.okSoft)
                Column(Modifier.padding(start = 12.dp)) {
                    Text(L("Saving for something?", "Unaweka akiba kwa kitu?"), fontWeight = FontWeight.SemiBold)
                    Muted(L("Set a goal and see how close you are", "Weka lengo uone umekaribia kiasi gani"))
                }
            }
        }

        // Last week, this month and the year, always here (the Monday-to-Wednesday card is only a reminder)
        Summaries(snap, core, today, years = 1, onWeek = onWeek, onMonth = onMonth, onYear = onYear)

        if (c.tx.isEmpty()) {
            Column(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Sprout()
                Muted(L("Nothing logged in ${monthLabel(ym)} yet. Tap + to add spending.", "Bado hakuna kilichorekodiwa ${monthLabel(ym)}. Gusa + kuongeza matumizi."))
            }
        }
        BackupLine(snap, backup.backup)
    }

    HomeDetail(sheet, snap, store, core, today, notify,
        open = { sheet = it }, onAdd = { sheet = null; onAdd(it) }, onEditTx = { sheet = null; onEditTx(it) }, onBudget = { sheet = null; onPlan() })
}

/** Bills soonest due first; ones with no due day last. */
fun byDue(bills: List<Rec>): List<Rec> = bills.sortedWith(compareBy({ it.long("due") ?: 99 }, { it.long("position") ?: 0 }))

/** Tomorrow's guide if nothing more is spent today: the same formula as Safe to spend, one day on. */
fun tomorrowGuide(spendable: Long, daysLeft: Int): Double = if (daysLeft > 1) maxOf(0L, spendable).toDouble() / (daysLeft - 1) else 0.0

@Composable
private fun Hero(spendable: Long, safeToday: Double, spentToday: Long, guide: Double, daysLeft: Int, onClick: () -> Unit) {
    // Same wording as the web app: once over, say "over by" with a positive amount, never a minus sign
    val monthOver = spendable < 0          // the whole month is overspent: a daily guide no longer means anything
    val safe = roundKes(safeToday)
    val over = monthOver || safe < 0
    val big = if (monthOver) -spendable else if (safe < 0) -safe else safe
    Column(
        Modifier.fillMaxWidth().pressScale().clip(MaterialTheme.shapes.extraLarge).background(if (over) P.heroNeg else P.hero)
            .clickable(onClickLabel = L("How safe to spend is worked out", "Jinsi salama kutumia inavyohesabiwa"), onClick = onClick)
            .padding(start = 20.dp, end = 20.dp, top = 22.dp, bottom = 20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text(
            when { monthOver -> L("Over this month's budget by", "Umezidi bajeti ya mwezi kwa"); safe < 0 -> L("Over today's guide by", "Umezidi mwongozo wa leo kwa"); else -> L("Safe to spend today", "Salama kutumia leo") },
            color = if (over) Color(0xFFFFD0D0) else P.heroSub, fontWeight = FontWeight.SemiBold,
        )
        Money(big, 52, P.heroInk)
        // One text, so it wraps as a sentence at large text sizes. Not once the month is overspent (there is no guide then).
        if (!monthOver) Text(buildAnnotatedString {
            withStyle(SpanStyle(fontWeight = FontWeight.SemiBold, color = P.heroInk)) { append(L("Spent ${kes(spentToday)}", "Umetumia ${kes(spentToday)}")) }
            withStyle(SpanStyle(color = P.heroInk.copy(alpha = 0.85f))) { append(L(" of ${kes(guide)} for today", " kati ya ${kes(guide)} ya leo")) }
        }, style = MaterialTheme.typography.bodyMedium)
        val used = if (guide > 0) (spentToday / guide).toFloat().coerceIn(0f, 1f) else 1f
        Bar(used, if (over) Color(0xFFFFB4B4) else P.heroFill, if (over) Color.White.copy(alpha = 0.2f) else P.heroTrack, 8)
        // Once over, the way back, so Home points forward and never only scolds
        val ahead = when {
            monthOver -> L("Payday is in ${days(daysLeft)}. Holding off on extras until then gets you back on track.",
                "Mshahara ni baada ya ${days(daysLeft)}. Ukiepuka matumizi ya ziada hadi hapo utarudi kwenye mstari.")
            safe < 0 && daysLeft > 1 -> L("Spend nothing more today and tomorrow you'll have ${kes(tomorrowGuide(spendable, daysLeft))} to spend.",
                "Usitumie zaidi leo na kesho utakuwa na ${kes(tomorrowGuide(spendable, daysLeft))} ya kutumia.")
            safe < 0 -> L("Payday is tomorrow: a fresh start.", "Mshahara ni kesho: mwanzo mpya.")
            else -> null
        }
        if (ahead != null) {
            HorizontalDivider(color = Color.White.copy(alpha = 0.18f))
            Text(ahead, color = P.heroInk, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

/** Money with the currency as a small raised label before the number, as in the one-file app. */
@Composable
fun Money(v: Long, size: Int, color: Color, modifier: Modifier = Modifier) {
    Row(modifier.says("KES ${num(v)}"), verticalAlignment = Alignment.Top) {
        Text("KES", color = color.copy(alpha = 0.62f), fontWeight = FontWeight.SemiBold, fontFamily = Inter, fontSize = (size * 0.38f).coerceAtLeast(11f).sp,
            modifier = Modifier.padding(top = (size * 0.12f).dp, end = (size * 0.12f).dp))
        // Shrinks to fit rather than breaking a big amount across lines (large text, millions)
        BasicText(
            num(v), Modifier.bump(v), style = BigMoney.copy(fontSize = size.sp, lineHeight = size.sp, color = color), maxLines = 1, softWrap = false,
            autoSize = TextAutoSize.StepBased(minFontSize = (size * 0.45f).sp, maxFontSize = size.sp),
        )
    }
}

/** A rounded progress bar; [frac] 0–1. */
@Composable
fun Bar(frac: Float, fill: Color, track: Color, height: Int = 6) {
    Box(Modifier.fillMaxWidth().height(height.dp).progress(frac).clip(RoundedCornerShape(50)).background(track)) {
        val g = growTo(frac.coerceIn(0f, 1f))
        if (g > 0f) Box(Modifier.fillMaxWidth(g).height(height.dp).clip(RoundedCornerShape(50)).background(fill))
    }
}

@Composable
private fun StatTile(label: String, v: Long, sub: String, neg: Boolean = false, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Column(
        modifier.pressScale().clip(RoundedCornerShape(18.dp)).background(MaterialTheme.colorScheme.surfaceContainer).clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(label, color = P.muted, style = MaterialTheme.typography.bodySmall)
        Money(if (neg) -v else v, 21, if (neg) P.redInk else MaterialTheme.colorScheme.onSurface)
        Text(sub, color = P.muted, style = MaterialTheme.typography.labelSmall, maxLines = 2)
    }
}

/** A small grey section heading above a card, with a figure on the right; tappable when [onClick] is given. */
@Composable
fun SecHead(text: String, right: String? = null, onClick: (() -> Unit)? = null) {
    Row(
        Modifier.fillMaxWidth().padding(top = 4.dp)
            .let { if (onClick != null) it.clip(MaterialTheme.shapes.extraSmall).heightIn(min = 48.dp).clickable(role = Role.Button, onClick = onClick) else it }
            .padding(horizontal = 4.dp, vertical = 2.dp),
        verticalAlignment = if (onClick != null) Alignment.CenterVertically else Alignment.Bottom,
    ) {
        Text(text, Modifier.weight(1f).asHeading(), color = P.muted, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium)
        if (right != null) Text(right, color = P.muted, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
fun Badge(text: String, ink: Color, bg: Color) {
    // Decoration only: the row it sits in says what it is, so screen readers skip the symbol
    Box(Modifier.size(36.dp).clip(CircleShape).background(bg).clearAndSetSemantics {}, contentAlignment = Alignment.Center) {
        Text(text, color = ink, fontWeight = FontWeight.Bold)
    }
}

/** A category's colour ("#c2410c"), falling back to the brand green. */
fun catColor(cat: Rec?): Color = runCatching { Color(android.graphics.Color.parseColor(cat?.str("color") ?: "")) }.getOrDefault(Color(0xFF0B7A4B))

/** A category's icon on a soft wash of its own colour, as in the one-file app. */
@Composable
fun CatBadge(cat: Rec?) {
    val c = catColor(cat)
    Badge(cat?.str("icon") ?: "•", c, c.copy(alpha = 0.16f))
}

/** A bill not paid yet: name, what's owed and when it's due, and Mark paid. */
@Composable
private fun BillAlert(b: Rec, today: String, onOpen: () -> Unit) {
    val owed = (b.long("amount") ?: 0) - (b.long("paid_amt") ?: 0)
    val due = dueText(b, today)
    Row(
        Modifier.fillMaxWidth().clip(MaterialTheme.shapes.large).background(MaterialTheme.colorScheme.surfaceContainer).clickable(onClick = onOpen).padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Badge(if (b.str("kind") == "loan") "▦" else "ϟ", if (due?.second == true) P.redInk else P.amberInk, if (due?.second == true) P.redSoft else P.amberSoft)
        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
            Text(b.str("name") ?: L("Bill", "Bili"), fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                kes(owed) + " · " + (due?.first ?: if ((b.long("paid_amt") ?: 0) > 0) L("left to pay", "bado kulipa") else L("not paid yet", "bado haijalipwa")),
                color = if (due?.second == true) P.redInk else P.muted, style = MaterialTheme.typography.bodySmall,
            )
        }
        Text(L("Pay ›", "Lipa ›"), color = P.accent, fontWeight = FontWeight.SemiBold)
    }
}

/** "Due 15 Dec · in 2 days" / "3 days late", and whether it's late. */
fun dueText(b: Rec, today: String): Pair<String, Boolean>? {
    val d = b.long("due")?.toInt() ?: return null
    val t = java.time.LocalDate.parse(today)
    val day = d.coerceAtMost(t.lengthOfMonth())
    val due = t.withDayOfMonth(day)
    val n = java.time.temporal.ChronoUnit.DAYS.between(t, due).toInt()
    return when {
        n < 0 -> L("${days(-n)} late", "imechelewa ${days(-n)}") to true
        n == 0 -> L("Due today", "Inalipwa leo") to false
        n == 1 -> L("Due tomorrow", "Inalipwa kesho") to false
        else -> L("Due ${shortDate(due.toString())} · in ${days(n)}", "Tarehe ${shortDate(due.toString())} · baada ya ${days(n)}") to false
    }
}

@Composable
fun LimitRow(snap: Snapshot, x: CategoryLimit, prevYm: String, onClick: () -> Unit) {
    val cat = snap.get(Col.CATEGORIES, x.catId)
    val over = x.pct > 100
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        CatBadge(cat)
        Column(Modifier.weight(1f).padding(start = 12.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Row {
                Text(catLabel(x.catId, cat?.str("name")), Modifier.weight(1f), fontWeight = FontWeight.SemiBold)
                Text(if (over) L("${kes(-x.left)} over", "${kes(-x.left)} zaidi") else L("${kes(x.left)} left", "${kes(x.left)} imebaki"),
                    color = if (over) P.redInk else MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.SemiBold)
            }
            Bar((x.pct / 100).toFloat().coerceIn(0f, 1f), toneColor(x.tone), P.track)
            Text(
                L("${kes(x.spent)} of ${kes(x.limit)}", "${kes(x.spent)} kati ya ${kes(x.limit)}") +
                    (if (x.carried > 0) L(" · +${kes(x.carried)} from ${monthName(prevYm)}", " · +${kes(x.carried)} ya ${monthName(prevYm)}") else "") +
                    " · ${x.pct.toInt()}%",
                color = P.muted, style = MaterialTheme.typography.bodySmall,
            )
        }
    }
}

@Composable
fun toneColor(t: CategoryTone): Color = when (t) {
    CategoryTone.OK -> P.ok
    CategoryTone.AMBER -> P.amber
    CategoryTone.LIMIT_REACHED, CategoryTone.OVER -> P.red
}

@Composable
/** [brief] (Home): the verdict and what to do. Insights shows the full workings. */
fun ForecastCard(f: Forecast?, brief: Boolean = false) {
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
                    color = if (f.ok) P.ok else P.amberInk,
                    style = MaterialTheme.typography.titleLarge,
                )
                if (!brief) AmountRow(L("Your pace", "Kasi yako"), L("${kes(f.pace)} a day", "${kes(f.pace)} kwa siku"))
                if (f.ok) {
                    AmountRow(L("Left on ${shortDate(f.lastDay)}", "Itabaki ${shortDate(f.lastDay)}"), kes(f.end), strong = true)
                } else {
                    f.runOut?.let { AmountRow(if (brief) L("At your pace, money runs out", "Kwa kasi yako, pesa itaisha") else L("Money runs out", "Pesa itaisha"), shortDate(it), strong = true) }
                    if (!brief) AmountRow(L("Short by ${shortDate(f.lastDay)}", "Upungufu kufikia ${shortDate(f.lastDay)}"), kes(-f.end))
                    // On Home the big box above already gives the day's amount
                    if (!brief) Muted(L("Keep to ${kes(f.guide)} a day to last until payday (${shortDate(f.payday)}).", "Tumia ${kes(f.guide)} kwa siku ili pesa itoshe hadi mshahara (${shortDate(f.payday)})."))
                }
            }
        }
    }
}
