package app.mysalio.android.ui

import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import app.mysalio.android.data.Rec
import app.mysalio.android.data.Col
import androidx.activity.compose.BackHandler
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import app.mysalio.android.MySalioApplication
import app.mysalio.android.data.BudgetMapper
import app.mysalio.android.data.L
import app.mysalio.android.data.Lang
import app.mysalio.core.MySalioCore
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalDate

private enum class Tab(private val en: String, private val sw: String, val icon: ImageVector) {
    Home("Home", "Nyumbani", LineIcons.Home),
    Records("Records", "Rekodi", LineIcons.Records),
    Insights("Insights", "Uchambuzi", LineIcons.Insights),
    Budget("Budget", "Bajeti", LineIcons.Budget),
    Account("Account", "Akaunti", LineIcons.Account);

    val label: String get() = L(en, sw)
}

@Composable
fun MySalioApp(app: MySalioApplication) {
    val snap by app.store.state.collectAsState()
    // The language setting, before anything is drawn, so no screen shows a flash of the other language
    Lang.set(snap.setting("lang") == "sw")
    var tab by rememberSaveable { mutableStateOf(Tab.Home) }
    // What's open survives turning the phone (the purchase being edited is kept by its id)
    var adding by rememberSaveable { mutableStateOf(false) }
    var editingId by rememberSaveable { mutableStateOf<String?>(null) }
    val editingTx: Rec? = editingId?.let { snap.get(Col.TX, it) }
    var addCat by rememberSaveable { mutableStateOf<String?>(null) }      // Add spending opened from a category: that category picked
    var showGoals by rememberSaveable { mutableStateOf(false) }           // Home's goals card opens Budget's goals
    var premium by rememberSaveable { mutableStateOf<Perk?>(null) }       // the Premium sheet, for what was tapped
    var review by rememberSaveable { mutableStateOf<String?>(null) }      // "w:<monday>" or "y:<year>"
    // Back goes to Home first; only Back on Home leaves the app
    BackHandler(enabled = tab != Tab.Home) { tab = Tab.Home }
    // The year in review is Premium
    val openYear: (String) -> Unit = { y -> if (Device.premium) review = "y:$y" else premium = Perk.YEAR }
    // Summaries' "This month": Insights with the month summary open (Insights is Premium)
    var monthSummary by rememberSaveable { mutableStateOf(false) }
    val openMonth: () -> Unit = { if (Device.premium) { monthSummary = true; tab = Tab.Insights } else premium = Perk.INSIGHTS }
    androidx.compose.runtime.LaunchedEffect(tab) { if (tab != Tab.Insights) monthSummary = false }
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    // A short message; with an undo action it offers Undo for a few seconds longer
    val notify: Notify = { text, undo ->
        scope.launch {
            snackbar.currentSnackbarData?.dismiss()
            val r = snackbar.showSnackbar(text, actionLabel = undo?.let { L("Undo", "Tendua") },
                duration = if (undo != null) SnackbarDuration.Long else SnackbarDuration.Short)
            if (r == SnackbarResult.ActionPerformed) undo?.invoke()
        }
    }
    val message: (String) -> Unit = { notify(it, null) }

    // Today, as the app keeps it: refreshed when the app comes back to the front, and at midnight while it's open
    val today by app.today.collectAsState()
    LaunchedEffect(today) {
        val now = java.time.LocalDateTime.now()
        delay(java.time.Duration.between(now, now.toLocalDate().plusDays(1).atStartOfDay()).toMillis() + 1_000)
        app.refreshToday()
    }
    val core = remember(snap, today) { MySalioCore(BudgetMapper.toBudget(snap), today) }

    // Sync a few seconds after the last change (a burst of changes syncs once); failures retry by themselves
    val unsynced = snap.unsynced
    LaunchedEffect(snap.signedIn, unsynced) {
        if (snap.signedIn && unsynced > 0) app.requestSync(3_000)
    }

    // The saved budget couldn't be read at start-up
    val loadProblem by app.loadProblem.collectAsState()
    if (loadProblem) androidx.compose.material3.AlertDialog(
        onDismissRequest = { app.loadProblem.value = false },
        title = { Text(L("Your saved budget couldn't be read", "Bajeti yako iliyohifadhiwa haikuweza kusomwa")) },
        text = { Text(L(
            "MySalio started with an empty budget and kept a copy of the damaged file. To get your budget back, sign in (if you used sync) or restore a backup from Account.",
            "MySalio imeanza na bajeti tupu na imehifadhi nakala ya faili iliyoharibika. Kurudisha bajeti yako, ingia (kama ulitumia usawazishaji) au rejesha nakala kutoka Akaunti.",
        )) },
        confirmButton = { androidx.compose.material3.TextButton(onClick = { app.loadProblem.value = false; tab = Tab.Account }) { Text(L("Go to Account", "Nenda Akaunti")) } },
    )

    // Saving to the phone failed (storage full, say): said once each time it starts failing; it keeps retrying
    val saveProblem by app.saveProblem.collectAsState()
    var saveSeen by remember { mutableStateOf(false) }
    if (!saveProblem) saveSeen = false
    if (saveProblem && !saveSeen) androidx.compose.material3.AlertDialog(
        onDismissRequest = { saveSeen = true },
        title = { Text(L("Your changes couldn't be saved", "Mabadiliko yako hayakuweza kuhifadhiwa")) },
        text = { Text(L(
            "MySalio couldn't write to your phone's storage, which may be full. Free up some space; MySalio keeps trying, and your changes are safe while the app stays open.",
            "MySalio haikuweza kuandika kwenye hifadhi ya simu yako, ambayo huenda imejaa. Toa nafasi; MySalio inaendelea kujaribu, na mabadiliko yako yako salama programu ikiwa wazi.",
        )) },
        confirmButton = { androidx.compose.material3.TextButton(onClick = { saveSeen = true }) { Text("OK") } },
    )

    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) { androidx.compose.material3.Snackbar(it, Modifier.toastIn()) } },
        floatingActionButton = {
            if (tab == Tab.Home || tab == Tab.Records) {
                FloatingActionButton(onClick = { addCat = null; adding = true }, Modifier.pressScale(0.92f), containerColor = P.hero, contentColor = Color.White) {
                    Icon(LineIcons.Plus, L("Add spending", "Ongeza matumizi"))
                }
            }
        },
        bottomBar = {
            NavigationBar {
                for (t in Tab.entries) {
                    NavigationBarItem(selected = tab == t, onClick = { monthSummary = false; tab = t }, icon = { Icon(t.icon, null, Modifier.popWhen(tab == t)) }, label = { Text(t.label) })
                }
            }
        },
    ) { padding ->
        val m = Modifier.padding(padding)
        // Each tab fades in and rises a little, as the one-file app's screens do
        androidx.compose.animation.AnimatedContent(
            tab, label = "tab",
            transitionSpec = {
                (androidx.compose.animation.fadeIn(androidx.compose.animation.core.tween(260, easing = EaseOut)) +
                    androidx.compose.animation.slideInVertically(androidx.compose.animation.core.tween(320, easing = EaseOut)) { it / 40 }) togetherWith
                    androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(120))
            },
        ) { shown ->
        when (shown) {
            Tab.Home -> HomeScreen(snap, app.store, core, today, notify, onPlan = { tab = Tab.Budget }, onSample = {
                app.store.loadSample(today)
                message(L("2026 test data loaded", "Data ya majaribio ya 2026 imepakiwa"))
            }, onAdd = { addCat = it; adding = true }, onEditTx = { editingId = it.id },
                onGoals = { if (Device.premium) { showGoals = true; tab = Tab.Budget } else premium = Perk.GOALS },
                onPremium = { premium = it }, onWeek = { review = "w:$it" }, onYear = openYear, onMonth = openMonth,
                onInsights = { tab = Tab.Insights }, modifier = m)
            Tab.Records -> RecordsScreen(snap, core, today, onEdit = { editingId = it.id }, onPremium = { premium = Perk.HISTORY }, modifier = m)
            // Insights is Premium: on Free, what it adds and the way to the plans
            Tab.Insights -> if (Device.premium) InsightsScreen(snap, core, today, onBudget = { monthSummary = false; tab = Tab.Budget }, startSummary = monthSummary, modifier = m)
                else LockedView(Perk.INSIGHTS, onPlans = { premium = Perk.INSIGHTS }, modifier = m)
            Tab.Budget -> BudgetScreen(snap, app.store, core, today, notify, showGoals = showGoals, onGoalsShown = { showGoals = false },
                onPremium = { premium = it }, modifier = m)
            Tab.Account -> AccountScreen(snap, app, core, message, today, onPremium = { premium = Perk.PLAN }, onYear = openYear,
                onWeek = { review = "w:$it" }, onMonth = openMonth, onHome = { tab = Tab.Home }, modifier = m)
        }
        }
    }

    // The opening screen, once per launch (not again when the phone turns)
    var splashed by rememberSaveable { mutableStateOf(false) }
    if (!splashed) Splash { splashed = true }

    premium?.let { PremiumSheet(it, notify) { premium = null } }
    review?.let { r ->
        val v = r.substring(2)
        if (r.startsWith("w:")) WeekSheet(snap, core, v) { review = null } else YearSheet(snap, core, v) { review = null }
    }

    if (adding || editingTx != null) {
        // The purchase being edited was deleted elsewhere (another phone): nothing to edit
        // A new key per purchase, so the sheet starts from that purchase's values
        androidx.compose.runtime.key(editingTx?.id) {
            AddSpendingSheet(snap, app.store, core, today, editing = editingTx, notify = notify, startCat = addCat,
                onClose = { adding = false; editingId = null; addCat = null })
        }
    }
}
