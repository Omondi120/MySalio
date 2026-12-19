package app.mysalio.android.ui

import androidx.compose.foundation.layout.heightIn
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.mysalio.android.data.Backup
import app.mysalio.android.data.BudgetMapper
import app.mysalio.android.data.Col
import app.mysalio.android.data.L
import app.mysalio.android.data.Snapshot
import app.mysalio.android.data.Store
import app.mysalio.android.data.purchases
import app.mysalio.core.MySalioCore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Back up, export CSV and restore, through the phone's own "save to" and "open" screens (no storage permission). */
class BackupActions(val backup: () -> Unit, val csv: () -> Unit, val restore: () -> Unit)

@Composable
fun rememberBackup(snap: Snapshot, store: Store, today: String, notify: Notify): BackupActions {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var pending by remember { mutableStateOf<Backup.Parsed?>(null) }

    fun write(uri: android.net.Uri?, text: () -> String, done: () -> Unit) {
        if (uri == null) { notify(L("Download cancelled", "Upakuaji umesitishwa"), null); return }
        scope.launch {
            val ok = withContext(Dispatchers.IO) {
                runCatching { context.contentResolver.openOutputStream(uri, "wt")!!.use { it.write(text().toByteArray(Charsets.UTF_8)) } }.isSuccess
            }
            if (ok) done() else notify(L("Couldn't save the file", "Imeshindwa kuhifadhi faili"), null)
        }
    }

    val saveJson = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        val s = store.snap
        write(uri, { Backup.toJson(s) }) {
            Device.backedUp(System.currentTimeMillis())
            notify(L("Backup saved", "Nakala imehifadhiwa"), null)
        }
    }
    val saveCsv = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        val s = store.snap
        write(uri, { Backup.csv(s, MySalioCore(BudgetMapper.toBudget(s), today)) }) { notify(L("CSV exported", "CSV imehamishwa"), null) }
    }
    val open = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val text = withContext(Dispatchers.IO) {
                runCatching { context.contentResolver.openInputStream(uri)!!.use { it.readBytes().toString(Charsets.UTF_8) } }.getOrNull()
            }
            val p = withContext(Dispatchers.Default) { text?.let { Backup.parse(it.removePrefix("\uFEFF"), System.currentTimeMillis()) } }
            when {
                p == null -> notify(L("That file isn't a MySalio backup", "Faili hiyo si nakala ya MySalio"), null)
                // Test data never goes into an account
                p.sample && store.snap.signedIn -> notify(L("That backup is test data. Sign out to try it, so it never reaches your account.", "Nakala hiyo ni data ya mfano. Toka kwanza ili isifike kwenye akaunti yako."), null)
                else -> pending = p
            }
        }
    }

    pending?.let { p ->
        ConfirmDialog(
            title = L("Restore backup?", "Rejesha nakala?"),
            text = L("This replaces everything on this phone with the backup (${purchases(p.purchases)}).", "Hii inabadilisha kila kitu kwenye simu hii kwa nakala (${purchases(p.purchases)}).") +
                if (snap.signedIn) L(" Your account will match it after the next sync.", " Akaunti yako itafanana nayo baada ya kusawazisha.") else "",
            confirm = L("Replace my data", "Badilisha data yangu"),
            onConfirm = {
                if (store.restore(p)) {
                    Device.backedUp(System.currentTimeMillis()) // this data now exists as a backup file
                    notify(L("Backup restored", "Nakala imerejeshwa"), null)
                }
            },
            onDismiss = { pending = null },
        )
    }

    return BackupActions(
        backup = { saveJson.launch("mysalio-backup-$today.json") },
        csv = { saveCsv.launch("mysalio-$today.csv") },
        restore = { open.launch(arrayOf("application/json", "text/plain", "application/octet-stream")) },
    )
}

/** "Last backup 3 days ago" and whether the latest changes are in it. */
private fun ago(ms: Long): String {
    val d = ((System.currentTimeMillis() - ms) / 86_400_000L).toInt()
    return when { d <= 0 -> L("today", "leo"); d == 1 -> L("yesterday", "jana"); else -> L("$d days ago", "siku $d zilizopita") }
}

fun backupFresh(snap: Snapshot): Boolean = Device.backupAt?.let { Backup.lastChange(snap) <= it } == true

/** Account › Back up and export. */
@Composable
fun BackupCard(snap: Snapshot, actions: BackupActions) {
    val at = Device.backupAt
    val fresh = backupFresh(snap)
    SectionTitle(L("Back up and export", "Nakala na kuhamisha"))
    SectionCard(pad = false) {
        Column(Modifier.padding(16.dp)) {
            Text(if (at != null) L("Last backup ${ago(at)}", "Nakala ya mwisho: ${ago(at)}") else L("Not backed up yet", "Bado hakuna nakala"), fontWeight = FontWeight.SemiBold,
                color = if (at == null || !fresh) P.amberInk else P.okInk)
            Muted(when {
                at == null -> if (snap.signedIn) L("Your budget syncs to your account. A backup file is a copy you keep yourself.", "Bajeti yako inasawazishwa na akaunti yako. Nakala ni nakala unayoitunza mwenyewe.")
                    else L("A backup keeps your budget safe if this phone is lost or reset.", "Nakala hulinda bajeti yako simu ikipotea au ikifutwa.")
                fresh -> L("Everything is in your latest backup.", "Kila kitu kiko kwenye nakala yako ya mwisho.")
                else -> L("You've made changes since then.", "Umefanya mabadiliko tangu hapo.")
            })
        }
        HorizontalDivider(color = P.line)
        DataRow("⬇", L("Download full backup", "Pakua nakala kamili"), L("A .json file you can restore from later, on any Android phone with MySalio", "Faili ya .json unayoweza kurejesha baadaye, kwenye simu yoyote ya Android yenye MySalio"), actions.backup)
        HorizontalDivider(color = P.line)
        DataRow("▦", L("Export CSV", "Hamisha CSV"), L("Every purchase and budget line, for Excel", "Kila ununuzi na mstari wa bajeti, kwa Excel"), actions.csv)
        HorizontalDivider(color = P.line)
        DataRow("⬆", L("Restore from backup", "Rejesha kutoka nakala"), L("Replaces what's on this phone with the file", "Inabadilisha kilichopo kwenye simu hii kwa faili hiyo"), actions.restore)
    }
    val months = snap.live(Col.MONTHS).map { it.id }.sorted()
    val dates = snap.live(Col.TX).mapNotNull { it.str("date") }.sorted()
    SectionCard {
        AmountRow(L("Months planned", "Miezi iliyopangwa"), "${months.size}" + if (months.isNotEmpty()) " (${monthLabel(months.first())}${if (months.size > 1) " – " + monthLabel(months.last()) else ""})" else "")
        AmountRow(L("Purchases logged", "Manunuzi yaliyorekodiwa"), "${dates.size}")
        AmountRow(L("Date range", "Kipindi"), if (dates.isEmpty()) "–" else "${shortDate(dates.first())} – ${shortDate(dates.last())}")
        AmountRow(L("Categories", "Kategoria"), "${snap.live(Col.CATEGORIES).size}")
    }
}

@Composable
fun DataRow(icon: String, title: String, sub: String, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Badge(icon, P.okInk, P.okSoft)
        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
            Text(title, fontWeight = FontWeight.SemiBold)
            Text(sub, color = P.muted, style = MaterialTheme.typography.bodySmall)
        }
        Text("›", color = P.muted)
    }
}

/** The foot of Home while signed out: calm when the backup is up to date, a one-tap button when it isn't. */
@Composable
fun BackupLine(snap: Snapshot, onBackup: () -> Unit) {
    if (snap.signedIn || snap.meta.sample || !Backup.hasData(snap)) return
    val at = Device.backupAt
    val fresh = backupFresh(snap)
    Row(
        Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium).background(if (fresh) MaterialTheme.colorScheme.surfaceContainer else P.amberSoft).padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(if (fresh) "✓" else "⬇", color = if (fresh) P.okInk else P.amberInk, fontWeight = FontWeight.Bold)
        Text(
            when {
                at == null -> L("Not backed up yet", "Bado hakuna nakala")
                fresh -> L("Backed up ${ago(at)} · up to date", "Nakala ${ago(at)} · iko kamili")
                else -> L("Last backup ${ago(at)}", "Nakala ya mwisho: ${ago(at)}")
            },
            Modifier.weight(1f).padding(horizontal = 10.dp), color = if (fresh) P.muted else P.amberInk, style = MaterialTheme.typography.bodyMedium,
        )
        if (!fresh) Text(L("Back up now", "Hifadhi sasa"), color = P.amberInk, fontWeight = FontWeight.Bold,
            modifier = Modifier.heightIn(min = 48.dp).clip(MaterialTheme.shapes.small).tap(onClick = onBackup).padding(horizontal = 8.dp, vertical = 14.dp))
    }
}
