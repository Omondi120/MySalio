package app.mysalio.android.ui

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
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
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val message: (String) -> Unit = { scope.launch { snackbar.showSnackbar(it) } }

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
                FloatingActionButton(onClick = { adding = true }, containerColor = Mint, contentColor = DeepGreen) {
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
            Tab.Home -> HomeScreen(snap, core, onPlan = { tab = Tab.Budget }, onSample = {
                app.store.loadSample(today)
                message(L("December test data loaded", "Data ya majaribio ya Desemba imepakiwa"))
            }, modifier = m)
            Tab.Records -> RecordsScreen(snap, app.store, today, modifier = m)
            Tab.Insights -> InsightsScreen(snap, core, today, onBudget = { tab = Tab.Budget }, modifier = m)
            Tab.Budget -> BudgetScreen(snap, app.store, core, modifier = m)
            Tab.Account -> AccountScreen(snap, app, message, modifier = m)
        }
    }

    if (adding) {
        AddSpendingSheet(snap, app.store, today, onDone = { adding = false; message(it) }, onDismiss = { adding = false })
    }
}
