package app.mysalio.android.ui

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Button
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import app.mysalio.android.MySalioApplication
import app.mysalio.android.data.L
import app.mysalio.android.notify.Reminders

/** Asks for the notification permission (Android 13+) when it's missing; does nothing otherwise. */
@Composable
fun rememberAskReminders(onResult: (Boolean) -> Unit = {}): () -> Unit {
    val context = LocalContext.current
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { onResult(it) }
    return {
        if (Build.VERSION.SDK_INT >= 33 && !Reminders.allowed(context) && (Reminders.daily || Reminders.bills))
            launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
    }
}

/** Account: the morning reminders, on this phone. */
@Composable
fun RemindersCard() {
    val context = LocalContext.current
    var allowed by remember { mutableStateOf(Reminders.allowed(context)) }
    var shown by remember { mutableStateOf<String?>(null) }
    val ask = rememberAskReminders { allowed = Reminders.allowed(context) }

    SectionCard {
        SectionTitle(L("Reminders", "Vikumbusho"))
        Muted(L("Each morning, worked out on this phone. Nothing is sent anywhere.", "Kila asubuhi, zinakokotolewa kwenye simu hii. Hakuna kinachotumwa popote."))
        @Composable
        fun toggle(title: String, sub: String, on: Boolean, set: (Boolean) -> Unit) = Row(
            Modifier.fillMaxWidth().heightIn(min = 56.dp).toggleable(on, role = Role.Switch, onValueChange = set),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) { Text(title); Muted(sub) }
            Switch(checked = on, onCheckedChange = null)
        }
        toggle(L("Safe to spend today", "Salama kutumia leo"), L("Today's number, and a nudge on payday", "Namba ya leo, na ukumbusho siku ya mshahara"), Reminders.daily) {
            Reminders.set(context, daily = it); if (it) ask()
        }
        toggle(L("Bills due", "Bili zinazokaribia"), L("Unpaid bills due today or tomorrow", "Bili ambazo hazijalipwa za leo au kesho"), Reminders.bills) {
            Reminders.set(context, bills = it); if (it) ask()
        }
        if (Reminders.daily || Reminders.bills) {
            Text(L("At", "Saa"))
            Segmented(Reminders.HOURS.map { "$it:00" }, Reminders.HOURS.indexOf(Reminders.hour).coerceAtLeast(0), { Reminders.set(context, hour = Reminders.HOURS[it]) }, small = true)
            if (!allowed) {
                Muted(L("Notifications are off for MySalio, so reminders can't show.", "Arifa zimezimwa kwa MySalio, kwa hiyo vikumbusho haviwezi kuonekana."))
                if (Build.VERSION.SDK_INT >= 33) Button(onClick = ask, modifier = Modifier.fillMaxWidth()) { Text(L("Allow notifications", "Ruhusu arifa")) }
                else Muted(L("Turn them on in the phone's Settings › Apps › MySalio.", "Ziwashe kwenye Mipangilio ya simu › Programu › MySalio."))
            } else TextButton(onClick = {
                val n = Reminders.post(context.applicationContext as MySalioApplication, now = true)
                shown = if (n == 0) L("Nothing to remind you of today.", "Hakuna cha kukumbusha leo.") else L("Sent: look at your notifications.", "Imetumwa: angalia arifa zako.")
            }) { Text(L("Show today's reminders now", "Onyesha vikumbusho vya leo sasa")) }
            shown?.let { Muted(it) }
        }
    }
}
