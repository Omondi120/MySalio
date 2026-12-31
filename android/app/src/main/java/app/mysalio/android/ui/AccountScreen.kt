package app.mysalio.android.ui

import app.mysalio.core.MySalioCore
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.selection.selectable
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.semantics.Role
import kotlinx.coroutines.delay
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import app.mysalio.android.BuildConfig
import app.mysalio.android.MySalioApplication
import app.mysalio.android.data.Col
import app.mysalio.android.data.Defaults
import app.mysalio.android.data.L
import app.mysalio.android.data.Lang
import app.mysalio.android.data.Snapshot
import app.mysalio.android.data.Tier
import app.mysalio.android.data.count
import app.mysalio.android.data.days
import app.mysalio.android.sync.ApiException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.DateFormat
import java.util.Date

@Composable
fun AccountScreen(
    snap: Snapshot, app: MySalioApplication, core: MySalioCore, onMessage: (String) -> Unit, today: String,
    onPremium: () -> Unit, onYear: (String) -> Unit, onWeek: (String) -> Unit, onMonth: () -> Unit, onHome: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var busy by remember { mutableStateOf(false) }

    /**
     * Runs a server call off the main thread; shows its error, if any. It runs in the app's scope, so switching tabs
     * mid-call never loses a sign-in whose code the server has already used up.
     */
    fun call(block: suspend () -> Unit) {
        if (busy) return
        busy = true
        app.scope.launch {
            try {
                block()
            } catch (e: ApiException) {
                onMessage(e.message ?: L("Something went wrong.", "Kuna hitilafu."))
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                // An answer the app doesn't understand: say so rather than crash
                onMessage(L("Something went wrong. Try again.", "Kuna hitilafu. Jaribu tena."))
            } finally {
                busy = false
            }
        }
    }

    Column(modifier.verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(L("Account", "Akaunti"), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)

        when {
            snap.meta.sample -> TestDataCard(app, onMessage)
            !snap.signedIn -> SignInCard(app, busy, ::call, onMessage)
            else -> SignedInCard(snap, app, busy, ::call, onMessage)
        }
        RecoveryCodeDialog()

        // Start the fields afresh when the whole budget is swapped (test data loaded or erased, signed out, a backup restored)
        key(snap.meta.sample, snap.signedIn, Device.backupAt) { SettingsCard(snap, app) }

        PlanCard(onPremium)
        val backup = rememberBackup(snap, app.store, today) { t, _ -> onMessage(t) }
        BackupCard(snap, backup)
        if (!snap.signedIn && !snap.meta.sample) StartAgainCard(app, backup, onMessage, onHome)
        // Last week, this month and any year's review, from here as well as Home
        Summaries(snap, core, today, years = 3, onWeek = onWeek, onMonth = onMonth, onYear = onYear)
        LegalFooter()
    }
}

/** Erases this phone's own budget and goes back to the empty first screen. Test data has its own button. */
@Composable
private fun StartAgainCard(app: MySalioApplication, backup: BackupActions, onMessage: (String) -> Unit, onHome: () -> Unit) {
    var confirm by remember { mutableStateOf(false) }
    SectionTitle(L("Start again", "Anza upya"))
    SectionCard {
        Muted(L("Go back to an empty MySalio. Download a backup first if you may want this budget again.",
            "Rudi kwenye MySalio tupu. Pakua nakala kwanza kama huenda ukaihitaji bajeti hii tena."))
        OutlinedButton(onClick = backup.backup) { Text(L("Download a backup", "Pakua nakala")) }
        OutlinedButton(onClick = { confirm = true }) { Text(L("Erase all my data", "Futa data yangu yote"), color = MaterialTheme.colorScheme.error) }
    }
    if (confirm) ConfirmDialog(
        title = L("Erase all your data?", "Futa data yako yote?"),
        text = L("All budgets, purchases, goals and settings on this phone are deleted. This can't be undone unless you have a backup file.",
            "Bajeti, manunuzi, malengo na mipangilio yote kwenye simu hii itafutwa. Hili haliwezi kutenduliwa bila faili ya nakala."),
        confirm = L("Erase everything", "Futa kila kitu"),
        onConfirm = {
            if (app.store.startAgain()) {
                Device.forgetBackup()
                onHome()
                onMessage(L("All data erased. You can start again.", "Data yote imefutwa. Unaweza kuanza upya."))
            }
        },
        onDismiss = { confirm = false },
    )
}

/** Your plan: Premium, the trial or Free, and "Preview before launch" to see the app as each one. */
@Composable
private fun PlanCard(onPremium: () -> Unit) {
    val t = Device.tier
    SectionTitle(L("Your plan", "Mpango wako"))
    SectionCard(pad = false) {
        DataRow("★", when (t) { Tier.PAID -> "MySalio Premium"; Tier.TRIAL -> L("Premium free trial", "Jaribio la bure la Premium"); Tier.FREE -> L("MySalio Free", "MySalio Bure") },
            when (t) {
                Tier.PAID -> L("Thank you for supporting MySalio", "Asante kwa kuunga mkono MySalio")
                Tier.TRIAL -> L("${days(Device.trialDaysLeft)} left · until ${msDate(Device.trialEnds)}", "Siku ${Device.trialDaysLeft} zimebaki · hadi ${msDate(Device.trialEnds)}")
                Tier.FREE -> L("Upgrade for Insights, the forecast, your year and goals", "Pandisha upate Uchambuzi, utabiri, mwaka wako na malengo")
            }, onPremium)
        Column(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            // Test builds only: a released app must never let anyone switch themselves to Premium
            if (BuildConfig.DEBUG) {
                Muted(L("Preview before launch (test builds only)", "Jaribu kabla ya uzinduzi (matoleo ya majaribio tu)"))
                val opts = listOf(null, Tier.TRIAL, Tier.FREE, Tier.PAID)
                Segmented(
                    listOf(L("Real", "Halisi"), L("Trial", "Jaribio"), L("Free", "Bure"), L("Paid", "Malipo")),
                    selected = opts.indexOf(Device.preview).coerceAtLeast(0),
                    onSelect = { Device.preview = opts[it] },
                )
            }
        }
    }
}

/**
 * While the phone holds the sample month: reload it, or erase it to start a real budget. Sign-in only comes back once
 * it's erased, so test data never goes into anyone's account.
 */
@Composable
private fun TestDataCard(app: MySalioApplication, onMessage: (String) -> Unit) {
    var confirm by remember { mutableStateOf<String?>(null) }
    SectionCard {
        Text(L("You're trying MySalio with test data", "Unajaribu MySalio na data ya mfano"), fontWeight = FontWeight.SemiBold)
        Muted(if (app.api.configured) L(
            "The sample 2026 isn't backed up or synced. Erase it to start your own budget and sign in.",
            "Mwaka 2026 wa mfano hauhifadhiwi wala kusawazishwa. Ufute uanze bajeti yako na uingie.",
        ) else L("Erase the sample 2026 to start your own budget.", "Futa mwaka 2026 wa mfano uanze bajeti yako."))
        Button(onClick = { confirm = "erase" }) { Text(L("Erase test data", "Futa data ya mfano")) }
        OutlinedButton(onClick = { confirm = "reload" }) { Text(L("Reload 2026 test data", "Pakia upya data ya majaribio ya 2026")) }
    }
    when (confirm) {
        "erase" -> ConfirmDialog(
            title = L("Erase test data?", "Futa data ya mfano?"),
            text = L("The sample budget and purchases, and anything you added while trying it, are removed from this phone.",
                "Bajeti ya mfano na manunuzi yake, na chochote ulichoongeza ukijaribu, vitaondolewa kwenye simu hii."),
            confirm = L("Erase", "Futa"),
            onConfirm = { app.store.eraseSample(); onMessage(L("Test data erased", "Data ya mfano imefutwa")) },
            onDismiss = { confirm = null },
        )
        "reload" -> ConfirmDialog(
            title = L("Reload test data?", "Pakia upya data ya mfano?"),
            text = L("Starts the sample 2026 over, with spending up to today. Anything you changed in it is lost.",
                "Inaanza mwaka 2026 wa mfano upya, na matumizi hadi leo. Ulichobadilisha ndani yake kitapotea."),
            confirm = L("Reload", "Pakia upya"),
            onConfirm = {
                app.store.loadSample(java.time.LocalDate.now().toString())
                onMessage(L("2026 test data loaded", "Data ya majaribio ya 2026 imepakiwa"))
            },
            onDismiss = { confirm = null },
        )
    }
}


@Composable
private fun SettingsCard(snap: Snapshot, app: MySalioApplication) {
    val store = app.store
    var name by rememberText((snap.setting("name") as? String).orEmpty())
    val startDay = (snap.setting("start_day") as? Number)?.toInt() ?: 1
    var pickDay by remember { mutableStateOf(false) }
    // The name is saved once typing pauses, not on every key (each save rewrites the budget and queues a sync)
    // Only a name typed here is saved: on leaving, an untouched field must not write the old name back over a budget that
    // was just erased or signed out of.
    var savedName by remember { mutableStateOf((snap.setting("name") as? String).orEmpty()) }
    val saveName = {
        val v = name.trim()
        if (v != savedName) { savedName = v; store.setSetting("name", v.ifEmpty { null }) }
    }
    LaunchedEffect(name) { delay(700); saveName() }
    // Leaving the screen before the pause still saves it
    val latestSave by rememberUpdatedState(saveName)
    DisposableEffect(Unit) { onDispose { latestSave() } }

    SectionCard {
        Text(L("Settings", "Mipangilio"), fontWeight = FontWeight.SemiBold)
        OutlinedTextField(
            name,
            { name = it.take(40) },
            label = { Text(L("Your first name (optional)", "Jina lako la kwanza (si lazima)")) }, singleLine = true, modifier = Modifier.fillMaxWidth(),
        )
        // One tap opens a picker; the change applies only when confirmed (it re-slices the month you're in)
        Row(Modifier.fillMaxWidth().clickable(role = Role.Button) { pickDay = true }.heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(monthStarts(startDay))
                Muted(L("Usually your payday · tap to change", "Kwa kawaida siku ya mshahara · gusa kubadilisha"))
            }
            Icon(LineIcons.Right, null)
        }
        if (pickDay) StartDayDialog(startDay, onPick = { store.setSetting("start_day", it.toLong()) }, onDismiss = { pickDay = false })
        // Language: every screen, in English or Kiswahili. Saved with the budget, so it follows you to your other phones.
        Text(L("Language", "Lugha"))
        Segmented(
            listOf("English", "Kiswahili"),
            selected = if (Lang.sw) 1 else 0,
            onSelect = { store.setSetting("lang", if (it == 1) "sw" else "en") },
        )
        // Appearance: on this phone only (the one-file app keeps it per device too)
        Text(L("Appearance", "Mwonekano"))
        val looks = listOf("system", "light", "dark")
        Segmented(
            listOf(L("Phone", "Simu"), L("Light", "Mwanga"), L("Dark", "Giza")),
            selected = looks.indexOf(Appearance.choice).coerceAtLeast(0),
            onSelect = { Appearance.set(looks[it]) },
        )
    }
    RemindersCard()
}

/** Picks the day each budget month starts (1–28), applied only on confirm. */
@Composable
private fun StartDayDialog(current: Int, onPick: (Int) -> Unit, onDismiss: () -> Unit) {
    var day by rememberSaveable { mutableStateOf(current) }
    FormDialog(L("Month starts on", "Mwezi unaanza tarehe"), canSave = day != current, onSave = { onPick(day) }, onDismiss = onDismiss) {
        Muted(L("Usually your payday. The month you're in now is re-counted from the new day.",
            "Kwa kawaida siku ya mshahara. Mwezi uliomo sasa utahesabiwa upya kuanzia siku mpya."))
        for (row in (1..28).chunked(7)) Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            for (d in row) {
                val on = d == day
                Box(
                    Modifier.weight(1f).heightIn(min = 44.dp).clip(MaterialTheme.shapes.small)
                        .background(if (on) P.hero else MaterialTheme.colorScheme.surfaceContainerHighest)
                        .selectable(selected = on, role = Role.RadioButton) { day = d },
                    contentAlignment = Alignment.Center,
                ) { Text("$d", color = if (on) androidx.compose.ui.graphics.Color.White else MaterialTheme.colorScheme.onSurface, fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal) }
            }
        }
        Text(monthStarts(day), fontWeight = FontWeight.SemiBold)
    }
}
