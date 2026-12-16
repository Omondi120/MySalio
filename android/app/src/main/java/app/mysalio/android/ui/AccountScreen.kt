package app.mysalio.android.ui

import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import app.mysalio.android.MySalioApplication
import app.mysalio.android.data.Defaults
import app.mysalio.android.data.Snapshot
import app.mysalio.android.sync.ApiException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.DateFormat
import java.util.Date

@Composable
fun AccountScreen(snap: Snapshot, app: MySalioApplication, onMessage: (String) -> Unit, modifier: Modifier = Modifier) {
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }

    /** Runs a server call off the main thread; shows its error, if any. */
    fun call(block: suspend () -> Unit) {
        if (busy) return
        busy = true
        scope.launch {
            try {
                block()
            } catch (e: ApiException) {
                onMessage(e.message ?: "Something went wrong.")
            } finally {
                busy = false
            }
        }
    }

    Column(modifier.verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Account", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)

        if (!snap.signedIn) SignInCard(app, busy, ::call, onMessage)
        else SignedInCard(snap, app, busy, ::call, onMessage)

        SettingsCard(snap, app)
    }
}

@Composable
private fun SignInCard(app: MySalioApplication, busy: Boolean, call: (suspend () -> Unit) -> Unit, onMessage: (String) -> Unit) {
    var phone by rememberText()
    var code by rememberText()
    var sentTo by remember { mutableStateOf<String?>(null) }

    SectionCard {
        Text("Back up and sync", fontWeight = FontWeight.SemiBold)
        Muted("Sign in with your phone number to keep your budget safe and use it on more than one phone. No password: we send you a code by SMS.")
        if (!app.api.configured) {
            Muted("Cloud sync isn't set up in this version of the app.")
            return@SectionCard
        }
        if (sentTo == null) {
            OutlinedTextField(phone, { phone = it.take(20) }, label = { Text("Phone number") }, placeholder = { Text("0712 345 678") },
                singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone), modifier = Modifier.fillMaxWidth())
            Button(enabled = !busy && phone.count(Char::isDigit) >= 9, onClick = {
                call {
                    val res = withContext(Dispatchers.IO) { app.api.requestCode(phone) }
                    sentTo = res.optString("phone", phone)
                }
            }) { Text(if (busy) "Sendingâ€¦" else "Send code") }
        } else {
            Muted("We sent a 6-digit code to $sentTo.")
            OutlinedTextField(code, { code = it.filter(Char::isDigit).take(6) }, label = { Text("Code") }, singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword), modifier = Modifier.fillMaxWidth())
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(enabled = !busy && code.length == 6, onClick = {
                    call {
                        val res = withContext(Dispatchers.IO) { app.api.verify(sentTo!!, code, app.deviceName) }
                        app.store.signedIn(res.getString("token"), res.getJSONObject("user").getString("phone"))
                        val r = app.sync.sync()
                        onMessage(r.problem ?: if (res.optBoolean("new_account")) "Account created. Your budget is backed up." else "Signed in. Your budget is synced.")
                    }
                }) { Text(if (busy) "Checkingâ€¦" else "Sign in") }
                TextButton(onClick = { sentTo = null; code = "" }) { Text("Change number") }
            }
        }
    }
}

@Composable
private fun SignedInCard(snap: Snapshot, app: MySalioApplication, busy: Boolean, call: (suspend () -> Unit) -> Unit, onMessage: (String) -> Unit) {
    var confirmSignOut by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf(false) }

    SectionCard {
        Text("Signed in as ${snap.meta.phone}", fontWeight = FontWeight.SemiBold)
        val last = snap.meta.lastSyncAt?.let { DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(it)) }
        Muted(listOfNotNull(
            last?.let { "Last synced $it" } ?: "Not synced yet",
            snap.unsynced.takeIf { it > 0 }?.let { "$it change${if (it == 1) "" else "s"} waiting" },
        ).joinToString(" Â· "))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(enabled = !busy, onClick = { call { onMessage(app.sync.sync().problem ?: "Up to date") } }) { Text(if (busy) "Syncingâ€¦" else "Sync now") }
            OutlinedButton(enabled = !busy, onClick = { confirmSignOut = true }) { Text("Sign out") }
        }
        TextButton(onClick = { deleting = true }) { Text("Delete my account", color = MaterialTheme.colorScheme.error) }
    }

    if (confirmSignOut) {
        val waiting = snap.unsynced
        ConfirmDialog(
            title = "Sign out?",
            text = "Your budget will be removed from this phone. It stays in your account: sign in again to get it back." +
                if (waiting > 0) " $waiting change${if (waiting == 1) " hasn't" else "s haven't"} synced yet and will be lost." else "",
            confirm = "Sign out",
            onConfirm = {
                call {
                    val token = snap.meta.token
                    if (token != null) runCatching { withContext(Dispatchers.IO) { app.api.logout(token) } }
                    app.store.wipe(Defaults.seed())
                    onMessage("Signed out")
                }
            },
            onDismiss = { confirmSignOut = false },
        )
    }

    if (deleting) {
        var typed by rememberText()
        AlertDialog(
            onDismissRequest = { deleting = false },
            title = { Text("Delete your account?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("This deletes your account and every budget, purchase and goal in it, on all your devices. It can't be undone.")
                    OutlinedTextField(typed, { typed = it.take(20) }, label = { Text("Type your phone number to confirm") }, singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone))
                }
            },
            confirmButton = {
                TextButton(enabled = !busy && typed.count(Char::isDigit) >= 9, onClick = {
                    call {
                        withContext(Dispatchers.IO) { app.api.deleteAccount(snap.meta.token!!, typed) }
                        app.store.wipe(Defaults.seed())
                        deleting = false
                        onMessage("Your account and its data have been deleted.")
                    }
                }) { Text("Delete everything", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { deleting = false }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun SettingsCard(snap: Snapshot, app: MySalioApplication) {
    val store = app.store
    var name by rememberText((snap.setting("name") as? String).orEmpty())
    val startDay = (snap.setting("start_day") as? Number)?.toInt() ?: 1

    SectionCard {
        Text("Settings", fontWeight = FontWeight.SemiBold)
        OutlinedTextField(
            name,
            {
                name = it.take(40)
                store.setSetting("name", name.trim().ifEmpty { null })
            },
            label = { Text("Your first name (optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth(),
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Month starts on the ${ordinal(startDay)}")
                Muted("Usually your payday")
            }
            IconButton(enabled = startDay > 1, onClick = { store.setSetting("start_day", (startDay - 1).toLong()) }) { Icon(LineIcons.Left, "Earlier") }
            IconButton(enabled = startDay < 28, onClick = { store.setSetting("start_day", (startDay + 1).toLong()) }) { Icon(LineIcons.Right, "Later") }
        }
    }
}
