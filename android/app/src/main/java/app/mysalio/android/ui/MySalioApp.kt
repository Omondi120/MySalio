package app.mysalio.android.ui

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
    var adding by remember { mutableStateOf(false) }
    var editingTx by remember { mutableStateOf<Rec?>(null) }
    var addCat by remember { mutableStateOf<String?>(null) }      // Add spending opened from a category: that category picked
    var showGoals by remember { mutableStateOf(false) }           // Home's goals card opens Budget's goals
    var premium by remember { mutableStateOf<Perk?>(null) }       // the Premium sheet, for what was tapped
    var review by remember { mutableStateOf<String?>(null) }      // "w:<monday>" or "y:<year>"
    // The year in review is Premium
    val openYear: (String) -> Unit = { y -> if (Device.premium) review = "y:$y" else premium = Perk.YEAR }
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

    // Re-read "today" whenever the data changes, so the app is right after midnight too
    val today = remember(snap) { LocalDate.now().toString() }
    val core = remember(snap, today) { MySalioCore(BudgetMapper.toBudget(snap), today) }

    // Sync a few seconds after the last change, and when the app opens
    val unsynced = snap.unsynced
    LaunchedEffect(snap.signedIn, unsynced) {
        if (!snap.signedIn) return@LaunchedEffect
        delay(if (unsynced > 0) 3_000 else 0)
        app.sync.sync()
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        floatingActionButton = {
            if (tab == Tab.Home || tab == Tab.Records) {
                FloatingActionButton(onClick = { addCat = null; adding = true }, containerColor = P.hero, contentColor = Color.White) {
                    Icon(LineIcons.Plus, L("Add spending", "Ongeza matumizi"))
                }
            }
        },
        bottomBar = {
            NavigationBar {
                for (t in Tab.entries) {
                    NavigationBarItem(selected = tab == t, onClick = { tab = t }, icon = { Icon(t.icon, null) }, label = { Text(t.label) })
                }
            }
        },
    ) { padding ->
        val m = Modifier.padding(padding)
        when (tab) {
            Tab.Home -> HomeScreen(snap, app.store, core, today, notify, onPlan = { tab = Tab.Budget }, onSample = {
                app.store.loadSample(today)
                message(L("December test data loaded", "Data ya majaribio ya Desemba imepakiwa"))
            }, onAdd = { addCat = it; adding = true }, onEditTx = { editingTx = it },
                onGoals = { if (Device.premium) { showGoals = true; tab = Tab.Budget } else premium = Perk.GOALS },
                onPremium = { premium = it }, onWeek = { review = "w:$it" }, onYear = openYear, modifier = m)
            Tab.Records -> RecordsScreen(snap, core, today, onEdit = { editingTx = it }, onPremium = { premium = Perk.HISTORY }, modifier = m)
            // Insights is Premium: on Free, what it adds and the way to the plans
            Tab.Insights -> if (Device.premium) InsightsScreen(snap, core, today, onBudget = { tab = Tab.Budget }, modifier = m)
                else LockedView(Perk.INSIGHTS, onPlans = { premium = Perk.INSIGHTS }, modifier = m)
            Tab.Budget -> BudgetScreen(snap, app.store, core, today, notify, showGoals = showGoals, onGoalsShown = { showGoals = false },
                onPremium = { premium = it }, modifier = m)
            Tab.Account -> AccountScreen(snap, app, message, today, onPremium = { premium = Perk.PLAN }, onYear = openYear, modifier = m)
        }
    }

    premium?.let { PremiumSheet(it, notify) { premium = null } }
    review?.let { r ->
        val v = r.substring(2)
        if (r.startsWith("w:")) WeekSheet(snap, core, v) { review = null } else YearSheet(snap, core, v) { review = null }
    }

    if (adding || editingTx != null) {
        // A new key per purchase, so the sheet starts from that purchase's values
        androidx.compose.runtime.key(editingTx?.id) {
            AddSpendingSheet(snap, app.store, core, today, editing = editingTx, notify = notify, startCat = addCat,
                onClose = { adding = false; editingTx = null; addCat = null })
        }
    }
}
