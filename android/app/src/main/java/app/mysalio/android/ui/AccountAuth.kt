package app.mysalio.android.ui

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.DialogProperties
import app.mysalio.android.MySalioApplication
import app.mysalio.android.data.Defaults
import app.mysalio.android.data.L
import app.mysalio.android.data.Lang
import app.mysalio.android.data.Snapshot
import app.mysalio.android.data.count
import app.mysalio.android.sync.Push
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.text.DateFormat
import java.util.Date

/* Sign-in with a username and password, and the ways back in: a reset code sent to the account's phones as a
   notification, or the recovery code shown when the account was made (docs/auth-password.md). */

/** A recovery code waiting to be shown: kept outside the screen so switching tabs can't lose it before it's seen. */
private val recoveryToShow = MutableStateFlow<String?>(null)

private val usernameRule = Regex("^[A-Za-z0-9._]{3,30}$")

/** "1 change" / "mabadiliko 1". */
internal fun changes(n: Int) = count(n, "change", "changes", "mabadiliko")

@Composable
private fun PasswordField(value: String, onChange: (String) -> Unit, label: String, new: Boolean = false) {
    var show by remember { mutableStateOf(false) }
    OutlinedTextField(
        value, { onChange(it.take(128)) }, label = { Text(label) }, singleLine = true, modifier = Modifier.fillMaxWidth(),
        visualTransformation = if (show) VisualTransformation.None else PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
        supportingText = if (new) ({ Text(L("At least 8 characters", "Angalau herufi 8")) }) else null,
        trailingIcon = { TextButton(onClick = { show = !show }) { Text(if (show) L("Hide", "Ficha") else L("Show", "Onyesha")) } },
    )
}

@Composable
private fun UsernameField(value: String, onChange: (String) -> Unit) {
    OutlinedTextField(
        value, { onChange(it.filter { c -> c.isLetterOrDigit() || c == '.' || c == '_' }.take(30)) },
        label = { Text(L("Username", "Jina la mtumiaji")) }, singleLine = true, modifier = Modifier.fillMaxWidth(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii),
    )
}

/** Asks once for permission to show notifications (Android 13+), so reset codes can appear. */
@Composable
private fun rememberAskNotifications(): () -> Unit {
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    return { if (Push.enabled && Build.VERSION.SDK_INT >= 33) launcher.launch(Manifest.permission.POST_NOTIFICATIONS) }
}

@Composable
internal fun SignInCard(app: MySalioApplication, busy: Boolean, call: (suspend () -> Unit) -> Unit, onMessage: (String) -> Unit) {
    var mode by rememberSaveable { mutableStateOf("in") } // in, new, forgot
    var username by rememberText()
    var password by rememberText()
    var again by rememberText()
    var terms by rememberSaveable { mutableStateOf(false) }
    var storage by rememberSaveable { mutableStateOf(false) }
    val askNotifications = rememberAskNotifications()

    /** Saves the sign-in, syncs, and links this phone for reset codes. */
    suspend fun signedIn(res: JSONObject, made: Boolean) {
        val name = res.getJSONObject("user").optString("username").ifEmpty { username.lowercase() }
        if (!app.store.signedIn(res.getString("token"), name)) {
            onMessage(L("Erase the test data first, then sign in.", "Futa data ya mfano kwanza, kisha uingie."))
            return
        }
        res.optString("recovery_code").takeIf { it.isNotEmpty() && !res.isNull("recovery_code") }?.let { recoveryToShow.value = it }
        Push.register(app)
        askNotifications()
        val r = app.sync.sync()
        onMessage(r.problem ?: if (made) L("Account created. Your budget is backed up.", "Akaunti imefunguliwa. Bajeti yako imehifadhiwa.")
        else L("Signed in. Your budget is synced.", "Umeingia. Bajeti yako imesawazishwa."))
        password = ""; again = ""
    }

    SectionCard {
        Text(L("Back up and sync", "Hifadhi nakala na usawazishe"), fontWeight = FontWeight.SemiBold)
        if (!app.api.configured) { // no accounts in this build, so don't suggest making one
            Muted(L(
                "This version has no accounts or sync: your budget stays on this phone. To keep a copy, use \"Download full backup\" below.",
                "Toleo hili halina akaunti wala usawazishaji: bajeti yako inabaki kwenye simu hii. Ili kuweka nakala, tumia \"Pakua nakala kamili\" hapa chini.",
            ))
            return@SectionCard
        }
        Muted(L(
            "Make an account to keep your budget safe and use it on more than one phone.",
            "Fungua akaunti ili bajeti yako iwe salama na uitumie kwenye simu zaidi ya moja.",
        ))
        if (mode == "forgot") {
            ForgotPassword(app, busy, call, onMessage, username, onBack = { mode = "in" }) { res -> signedIn(res, false) }
            return@SectionCard
        }
        Segmented(listOf(L("Sign in", "Ingia"), L("Create account", "Fungua akaunti")), selected = if (mode == "new") 1 else 0,
            onSelect = { mode = if (it == 1) "new" else "in" })
        UsernameField(username) { username = it }
        PasswordField(password, { password = it }, L("Password", "Nenosiri"), new = mode == "new")
        if (mode == "new") PasswordField(again, { again = it }, L("Password again", "Nenosiri tena"))

        // The budget here came from another account: say what signing in does to it before it happens
        val other = app.store.snap.meta.phone
        if (other != null && username.length >= 3 && app.store.belongsToOther(username.lowercase())) Text(L(
            "This phone has the budget of $other. Signing in as ${username.lowercase()} replaces it here (the other account keeps its own; changes not yet synced are lost).",
            "Simu hii ina bajeti ya $other. Kuingia kama ${username.lowercase()} kutaibadilisha hapa (akaunti nyingine inabaki na yake; mabadiliko ambayo hayajasawazishwa yatapotea).",
        ), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)

        if (mode == "new") {
            val problem = when {
                username.isNotEmpty() && !usernameRule.matches(username) -> L("Use 3 to 30 letters, numbers, dots or underscores.", "Tumia herufi au tarakimu 3 hadi 30, nukta au mistari _.")
                again.isNotEmpty() && again != password -> L("The two passwords don't match.", "Manenosiri mawili hayalingani.")
                else -> null
            }
            problem?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium) }
            SignUpConsent(terms, { terms = it }, storage, { storage = it })
            Button(enabled = !busy && terms && storage && problem == null && usernameRule.matches(username) && password.length >= 8 && again == password, onClick = {
                call { signedIn(withContext(Dispatchers.IO) { app.api.register(username, password, app.deviceName, TERMS_VERSION) }, true) }
            }) { Text(if (busy) L("Creating…", "Inafungua…") else L("Create account", "Fungua akaunti")) }
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(enabled = !busy && username.length >= 3 && password.isNotEmpty(), onClick = {
                    call { signedIn(withContext(Dispatchers.IO) { app.api.login(username, password, app.deviceName) }, false) }
                }) { Text(if (busy) L("Signing in…", "Inaingia…") else L("Sign in", "Ingia")) }
                TextButton(onClick = { mode = "forgot" }) { Text(L("Forgot password?", "Umesahau nenosiri?")) }
            }
        }
    }
}

/** Step 1: ask for a code on the phone. Step 2: that code (or the recovery code) and a new password. */
@Composable
private fun ForgotPassword(
    app: MySalioApplication, busy: Boolean, call: (suspend () -> Unit) -> Unit, onMessage: (String) -> Unit,
    typedName: String, onBack: () -> Unit, onDone: suspend (JSONObject) -> Unit,
) {
    var username by rememberText(typedName)
    var asked by rememberSaveable { mutableStateOf(false) }
    var useRecovery by rememberSaveable { mutableStateOf(false) }
    var code by rememberText()
    var recovery by rememberText()
    var password by rememberText()
    var again by rememberText()

    Text(L("Reset your password", "Weka nenosiri jipya"), fontWeight = FontWeight.SemiBold)
    UsernameField(username) { username = it; asked = false }
    if (!asked && !useRecovery) {
        Muted(L("We'll send a reset code as a notification to the phones signed in to your account.",
            "Tutatuma msimbo kama arifa kwa simu zilizoingia kwenye akaunti yako."))
        Button(enabled = !busy && username.length >= 3, onClick = {
            call {
                val res = withContext(Dispatchers.IO) { app.api.forgot(username) }
                asked = true
                onMessage(if (Lang.sw) "Kama akaunti hii ina simu iliyoingia, msimbo unakuja kama arifa." else res.optString("message"))
            }
        }) { Text(if (busy) L("Sending…", "Inatuma…") else L("Send reset code", "Tuma msimbo")) }
    } else if (!useRecovery) {
        Muted(L("Check the notification on your phone. The code works for 10 minutes.", "Angalia arifa kwenye simu yako. Msimbo unafanya kazi kwa dakika 10."))
        OutlinedTextField(code, { code = it.filter(Char::isDigit).take(6) }, label = { Text(L("6-digit code", "Msimbo wa tarakimu 6")) }, singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword), modifier = Modifier.fillMaxWidth())
    } else {
        Muted(L("The code you saved when you made the account, like ABCD-EFGH-JKLM-NPQR.", "Msimbo ulioweka ulipofungua akaunti, kama ABCD-EFGH-JKLM-NPQR."))
        OutlinedTextField(recovery, { recovery = it.uppercase().take(24) }, label = { Text(L("Recovery code", "Msimbo wa kurejesha")) }, singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii), modifier = Modifier.fillMaxWidth())
    }
    if (asked || useRecovery) {
        PasswordField(password, { password = it }, L("New password", "Nenosiri jipya"), new = true)
        PasswordField(again, { again = it }, L("New password again", "Nenosiri jipya tena"))
        if (again.isNotEmpty() && again != password) Text(L("The two passwords don't match.", "Manenosiri mawili hayalingani."),
            color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
        val proof = if (useRecovery) recovery.count(Char::isLetterOrDigit) == 16 else code.length == 6
        Button(enabled = !busy && proof && password.length >= 8 && again == password, onClick = {
            call {
                val res = withContext(Dispatchers.IO) {
                    app.api.reset(username, code.takeIf { !useRecovery }, recovery.takeIf { useRecovery }, password, app.deviceName)
                }
                onDone(res)
            }
        }) { Text(if (busy) L("Saving…", "Inahifadhi…") else L("Save new password", "Hifadhi nenosiri jipya")) }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        TextButton(onClick = { useRecovery = !useRecovery }) {
            Text(if (useRecovery) L("Use a code on my phone", "Tumia msimbo kwenye simu") else L("Use my recovery code", "Tumia msimbo wangu wa kurejesha"))
        }
        TextButton(onClick = onBack) { Text(L("Back to sign in", "Rudi kuingia")) }
    }
}

/** Shows a new recovery code until the person says it's saved. It can't be closed by accident. */
@Composable
internal fun RecoveryCodeDialog() {
    val code by recoveryToShow.collectAsState()
    val shown = code ?: return
    val context = LocalContext.current
    AlertDialog(
        onDismissRequest = {},
        properties = DialogProperties(dismissOnBackPress = false, dismissOnClickOutside = false),
        title = { Text(L("Save your recovery code", "Hifadhi msimbo wako wa kurejesha")) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(L(
                    "If you forget your password and no phone is signed in, this code is the only way back into your account. Write it down or take a screenshot, and keep it private. It's shown only now.",
                    "Ukisahau nenosiri na hakuna simu iliyoingia, msimbo huu ndio njia pekee ya kurudi kwenye akaunti yako. Uandike au piga picha ya skrini, na uuweke siri. Unaonyeshwa sasa tu.",
                ))
                Text(shown, fontFamily = FontFamily.Monospace, fontSize = 22.sp, fontWeight = FontWeight.SemiBold)
                OutlinedButton(onClick = {
                    (context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(ClipData.newPlainText("MySalio recovery code", shown))
                }) { Text(L("Copy", "Nakili")) }
            }
        },
        confirmButton = { Button(onClick = { recoveryToShow.value = null }) { Text(L("I've saved it", "Nimeuhifadhi")) } },
    )
}

@Composable
internal fun SignedInCard(snap: Snapshot, app: MySalioApplication, busy: Boolean, call: (suspend () -> Unit) -> Unit, onMessage: (String) -> Unit) {
    var confirmSignOut by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf(false) }
    var changing by remember { mutableStateOf(false) }
    var newRecovery by remember { mutableStateOf(false) }
    val who = snap.meta.phone.orEmpty()
    // Older accounts were made with a phone number and have no password
    val phoneAccount = who.startsWith("+")

    SectionCard {
        Text(L("Signed in as $who", "Umeingia kama $who"), fontWeight = FontWeight.SemiBold)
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
        if (!phoneAccount) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TextButton(onClick = { changing = true }) { Text(L("Change password", "Badilisha nenosiri")) }
            TextButton(onClick = { newRecovery = true }) { Text(L("New recovery code", "Msimbo mpya wa kurejesha")) }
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
                    var sent = true
                    // While no sync runs, so one finishing afterwards can't put the account's data back
                    app.sync.exclusive {
                        val token = app.store.snap.meta.token
                        // With the push token, this phone also stops getting the account's reset codes. Offline,
                        // the sign-out is sent again later, so the old sign-in doesn't stay valid on the server.
                        if (token != null) sent = app.logout(token, runCatching { Push.token() }.getOrNull())
                        app.store.wipe(Defaults.seed())
                    }
                    onMessage(if (sent) L("Signed out", "Umetoka")
                        else L("Signed out. We'll tell the server when you're back online.", "Umetoka. Tutaiarifu seva ukirudi mtandaoni."))
                }
            },
            onDismiss = { confirmSignOut = false },
        )
    }

    if (changing) {
        var current by rememberText()
        var password by rememberText()
        var again by rememberText()
        AlertDialog(
            onDismissRequest = { changing = false },
            title = { Text(L("Change password", "Badilisha nenosiri")) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    PasswordField(current, { current = it }, L("Current password", "Nenosiri la sasa"))
                    PasswordField(password, { password = it }, L("New password", "Nenosiri jipya"), new = true)
                    PasswordField(again, { again = it }, L("New password again", "Nenosiri jipya tena"))
                    if (again.isNotEmpty() && again != password) Text(L("The two passwords don't match.", "Manenosiri mawili hayalingani."),
                        color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
                    Muted(L("Your other phones will need to sign in again.", "Simu zako nyingine zitahitaji kuingia tena."))
                }
            },
            confirmButton = {
                TextButton(enabled = !busy && current.isNotEmpty() && password.length >= 8 && again == password, onClick = {
                    call {
                        val token = app.store.snap.meta.token ?: return@call
                        withContext(Dispatchers.IO) { app.api.changePassword(token, current, password) }
                        // The server unlinks every phone from reset codes on a change: this one links itself again
                        Push.register(app)
                        changing = false
                        onMessage(L("Password changed", "Nenosiri limebadilishwa"))
                    }
                }) { Text(L("Change", "Badilisha")) }
            },
            dismissButton = { TextButton(onClick = { changing = false }) { Text(L("Cancel", "Ghairi")) } },
        )
    }

    if (newRecovery) {
        var current by rememberText()
        AlertDialog(
            onDismissRequest = { newRecovery = false },
            title = { Text(L("New recovery code", "Msimbo mpya wa kurejesha")) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(L("Your old recovery code will stop working.", "Msimbo wako wa zamani utaacha kufanya kazi."))
                    PasswordField(current, { current = it }, L("Current password", "Nenosiri la sasa"))
                }
            },
            confirmButton = {
                TextButton(enabled = !busy && current.isNotEmpty(), onClick = {
                    call {
                        val token = app.store.snap.meta.token ?: return@call
                        val res = withContext(Dispatchers.IO) { app.api.newRecoveryCode(token, current) }
                        newRecovery = false
                        recoveryToShow.value = res.getString("recovery_code")
                    }
                }) { Text(L("Make a new code", "Tengeneza msimbo mpya")) }
            },
            dismissButton = { TextButton(onClick = { newRecovery = false }) { Text(L("Cancel", "Ghairi")) } },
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
                        "This deletes your account and every budget, purchase and goal in it, and the copy on this phone. It can't be undone. Other devices you're signed in on keep their own copy: uninstall the app there, or clear its data, to remove it.",
                        "Hii inafuta akaunti yako na kila bajeti, ununuzi na lengo ndani yake, pamoja na nakala iliyo kwenye simu hii. Haiwezi kutenduliwa. Vifaa vingine ulivyoingia navyo hubaki na nakala yao: ondoa programu huko, au futa data yake, ili kuiondoa.",
                    ))
                    OutlinedTextField(typed, { typed = it.take(30) }, singleLine = true,
                        label = { Text(if (phoneAccount) L("Type your phone number to confirm", "Andika namba yako ya simu kuthibitisha")
                            else L("Type your username to confirm", "Andika jina lako la mtumiaji kuthibitisha")) },
                        keyboardOptions = KeyboardOptions(keyboardType = if (phoneAccount) KeyboardType.Phone else KeyboardType.Ascii))
                }
            },
            confirmButton = {
                val ok = if (phoneAccount) typed.count(Char::isDigit) >= 9 else typed.trim().equals(who, ignoreCase = true)
                TextButton(enabled = !busy && ok, onClick = {
                    call {
                        val gone = app.sync.exclusive {
                            // The sign-in as it is now: it may have ended since this dialog opened
                            val token = app.store.snap.meta.token ?: return@exclusive false
                            withContext(Dispatchers.IO) { app.api.deleteAccount(token, typed.trim()) }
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
