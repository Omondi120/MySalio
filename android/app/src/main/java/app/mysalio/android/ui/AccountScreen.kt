package app.mysalio.android.ui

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
    snap: Snapshot, app: MySalioApplication, onMessage: (String) -> Unit, today: String,
    onPremium: () -> Unit, onYear: (String) -> Unit, modifier: Modifier = Modifier,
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

        // Start the fields afresh when the whole budget is swapped (test data loaded or erased, signed out, a backup restored)
        key(snap.meta.sample, snap.signedIn, Device.backupAt) { SettingsCard(snap, app) }

        PlanCard(onPremium)
        val backup = rememberBackup(snap, app.store, today) { t, _ -> onMessage(t) }
        BackupCard(snap, backup)
        // Any year's review, from here as well as Home's January card
        val years = (snap.live(Col.TX).mapNotNull { it.str("date")?.take(4) } + snap.live(Col.MONTHS).map { it.id.take(4) }).toSortedSet().reversed()
        if (years.isNotEmpty()) SectionCard(pad = false) {
            years.take(3).forEachIndexed { i, y ->
                if (i > 0) androidx.compose.material3.HorizontalDivider(color = P.line)
                DataRow("★", L("Your $y in review", "Mwaka wako wa $y"), L("Every month side by side, with totals", "Kila mwezi bega kwa bega, pamoja na jumla") +
                    if (Device.premium) "" else " · Premium") { onYear(y) }
            }
        }
    }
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
        Muted(L(
            "The sample December isn't backed up or synced. Erase it to start your own budget and sign in.",
            "Desemba ya mfano haihifadhiwi wala kusawazishwa. Ifute uanze bajeti yako na uingie.",
        ))
        Button(onClick = { confirm = "erase" }) { Text(L("Erase test data", "Futa data ya mfano")) }
        OutlinedButton(onClick = { confirm = "reload" }) { Text(L("Reload December test data", "Pakia upya data ya majaribio ya Desemba")) }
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
            text = L("Starts the sample December over, with spending up to today. Anything you changed in it is lost.",
                "Inaanza Desemba ya mfano upya, na matumizi hadi leo. Ulichobadilisha ndani yake kitapotea."),
            confirm = L("Reload", "Pakia upya"),
            onConfirm = {
                app.store.loadSample(java.time.LocalDate.now().toString())
                onMessage(L("December test data loaded", "Data ya majaribio ya Desemba imepakiwa"))
            },
            onDismiss = { confirm = null },
        )
    }
}

/** "1 change" / "mabadiliko 1". */
private fun changes(n: Int) = count(n, "change", "changes", "mabadiliko")

@Composable
private fun SignInCard(app: MySalioApplication, busy: Boolean, call: (suspend () -> Unit) -> Unit, onMessage: (String) -> Unit) {
    var phone by rememberText()
    var code by rememberText()
    var sentTo by rememberSaveable { mutableStateOf<String?>(null) }

    SectionCard {
        Text(L("Back up and sync", "Hifadhi nakala na usawazishe"), fontWeight = FontWeight.SemiBold)
        Muted(L(
            "Sign in with your phone number to keep your budget safe and use it on more than one phone. No password: we send you a code by SMS.",
            "Ingia kwa namba yako ya simu ili bajeti yako iwe salama na uitumie kwenye simu zaidi ya moja. Hakuna nenosiri: tunakutumia msimbo kwa SMS.",
        ))
        if (!app.api.configured) {
            Muted(L("Cloud sync isn't set up in this version of the app.", "Usawazishaji haujawekwa kwenye toleo hili la programu."))
            return@SectionCard
        }
        if (sentTo == null) {
            OutlinedTextField(phone, { phone = it.take(20) }, label = { Text(L("Phone number", "Namba ya simu")) }, placeholder = { Text("0712 345 678") },
                singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone), modifier = Modifier.fillMaxWidth())
            Button(enabled = !busy && phone.count(Char::isDigit) >= 9, onClick = {
                call {
                    val res = withContext(Dispatchers.IO) { app.api.requestCode(phone) }
                    sentTo = res.optString("phone", phone)
                }
            }) { Text(if (busy) L("Sending…", "Inatuma…") else L("Send code", "Tuma msimbo")) }
        } else {
            Muted(L("We sent a 6-digit code to $sentTo.", "Tumetuma msimbo wa tarakimu 6 kwa $sentTo."))
            // The budget here came from another account: say what signing in does to it before it happens
            val other = app.store.snap.meta.phone
            if (other != null && app.store.belongsToOther(sentTo!!)) Text(L(
                "This phone has the budget of $other. Signing in as $sentTo replaces it here with $sentTo's budget (${other}'s stays in its own account; changes not yet synced are lost).",
                "Simu hii ina bajeti ya $other. Kuingia kama $sentTo kutaibadilisha hapa na bajeti ya $sentTo (ya $other inabaki kwenye akaunti yake; mabadiliko ambayo hayajasawazishwa yatapotea).",
            ), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
            OutlinedTextField(code, { code = it.filter(Char::isDigit).take(6) }, label = { Text(L("Code", "Msimbo")) }, singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword), modifier = Modifier.fillMaxWidth())
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(enabled = !busy && code.length == 6, onClick = {
                    call {
                        val res = withContext(Dispatchers.IO) { app.api.verify(sentTo!!, code, app.deviceName) }
                        if (!app.store.signedIn(res.getString("token"), res.getJSONObject("user").getString("phone"))) {
                            onMessage(L("Erase the test data first, then sign in.", "Futa data ya mfano kwanza, kisha uingie."))
                            return@call
                        }
                        val r = app.sync.sync()
                        onMessage(r.problem ?: if (res.optBoolean("new_account")) {
                            L("Account created. Your budget is backed up.", "Akaunti imefunguliwa. Bajeti yako imehifadhiwa.")
                        } else {
                            L("Signed in. Your budget is synced.", "Umeingia. Bajeti yako imesawazishwa.")
                        })
                    }
                }) { Text(if (busy) L("Checking…", "Inakagua…") else L("Sign in", "Ingia")) }
                TextButton(onClick = { sentTo = null; code = "" }) { Text(L("Change number", "Badilisha namba")) }
            }
        }
    }
}

@Composable
private fun SignedInCard(snap: Snapshot, app: MySalioApplication, busy: Boolean, call: (suspend () -> Unit) -> Unit, onMessage: (String) -> Unit) {
    var confirmSignOut by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf(false) }

    SectionCard {
        Text(L("Signed in as ${snap.meta.phone}", "Umeingia kama ${snap.meta.phone}"), fontWeight = FontWeight.SemiBold)
        val last = snap.meta.lastSyncAt?.let { DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT, Lang.locale).format(Date(it)) }
        Muted(listOfNotNull(
            last?.let { L("Last synced $it", "Ilisawazishwa mwisho $it") } ?: L("Not synced yet", "Bado haijasawazishwa"),
            snap.unsynced.takeIf { it > 0 }?.let { L("${changes(it)} waiting", "${changes(it)} yanasubiri") },
        ).joinToString(" · "))
        // The last automatic sync failed: say so, and that it will try again by itself
        val lastSync by app.lastSync.collectAsState()
        lastSync?.problem?.let { Text(it + if (lastSync?.retry == true) L(" It will try again by itself.", " Itajaribu tena yenyewe.") else "",
            color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium) }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(enabled = !busy, onClick = { call { onMessage(app.sync.sync().problem ?: L("Up to date", "Iko sawa")) } }) {
                Text(if (busy) L("Syncing…", "Inasawazisha…") else L("Sync now", "Sawazisha sasa"))
            }
            OutlinedButton(enabled = !busy, onClick = { confirmSignOut = true }) { Text(L("Sign out", "Toka")) }
        }
        TextButton(onClick = { deleting = true }) { Text(L("Delete my account", "Futa akaunti yangu"), color = MaterialTheme.colorScheme.error) }
    }

    if (confirmSignOut) {
        val waiting = snap.unsynced
        ConfirmDialog(
            title = L("Sign out?", "Utoke?"),
            text = L(
                "Your budget will be removed from this phone. It stays in your account: sign in again to get it back.",
                "Bajeti yako itaondolewa kwenye simu hii. Inabaki kwenye akaunti yako: ingia tena kuirudisha.",
            ) + if (waiting > 0) {
                L(
                    " ${changes(waiting)} ${if (waiting == 1) "hasn't" else "haven't"} synced yet and will be lost.",
                    " ${changes(waiting)} bado hayajasawazishwa na yatapotea.",
                )
            } else "",
            confirm = L("Sign out", "Toka"),
            onConfirm = {
                call {
                    // While no sync runs, so one finishing afterwards can't put the account's data back
                    app.sync.exclusive {
                        val token = app.store.snap.meta.token
                        if (token != null) runCatching { withContext(Dispatchers.IO) { app.api.logout(token) } }
                        app.store.wipe(Defaults.seed())
                    }
                    onMessage(L("Signed out", "Umetoka"))
                }
            },
            onDismiss = { confirmSignOut = false },
        )
    }

    if (deleting) {
        var typed by rememberText()
        AlertDialog(
            onDismissRequest = { deleting = false },
            title = { Text(L("Delete your account?", "Ufute akaunti yako?")) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(L(
                        "This deletes your account and every budget, purchase and goal in it, on all your devices. It can't be undone.",
                        "Hii inafuta akaunti yako na kila bajeti, ununuzi na lengo ndani yake, kwenye vifaa vyako vyote. Haiwezi kutenduliwa.",
                    ))
                    OutlinedTextField(typed, { typed = it.take(20) }, label = { Text(L("Type your phone number to confirm", "Andika namba yako ya simu kuthibitisha")) },
                        singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone))
                }
            },
            confirmButton = {
                TextButton(enabled = !busy && typed.count(Char::isDigit) >= 9, onClick = {
                    call {
                        val gone = app.sync.exclusive {
                            // The sign-in as it is now: it may have ended since this dialog opened
                            val token = app.store.snap.meta.token ?: return@exclusive false
                            withContext(Dispatchers.IO) { app.api.deleteAccount(token, typed) }
                            app.store.wipe(Defaults.seed())
                            true
                        }
                        deleting = false
                        if (!gone) { onMessage(L("Please sign in again first.", "Tafadhali ingia tena kwanza.")); return@call }
                        onMessage(L("Your account and its data have been deleted.", "Akaunti yako na data yake zimefutwa."))
                    }
                }) { Text(L("Delete everything", "Futa kila kitu"), color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { deleting = false }) { Text(L("Cancel", "Ghairi")) } },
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
    val saveName = { val v = name.trim().ifEmpty { null }; if (v != store.snap.setting("name")) store.setSetting("name", v) }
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