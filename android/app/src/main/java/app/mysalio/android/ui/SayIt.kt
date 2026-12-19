package app.mysalio.android.ui

import android.content.ActivityNotFoundException
import android.content.Intent
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import app.mysalio.android.data.L
import app.mysalio.android.data.Lang
import app.mysalio.core.Spoken
import app.mysalio.core.SpokenSpending

/**
 * "Chapati 150, M-Pesa": the phone's own speech screen listens and gives back words, and the shared core reads the
 * purchase out of them. MySalio never touches the microphone or keeps a recording. Not shown on a phone without a
 * speech service. [categories] are the ids and names on offer.
 */
@Composable
fun SayIt(categories: List<Pair<String, String>>, today: String, onHeard: (SpokenSpending) -> Unit) {
    val context = LocalContext.current
    val listen = remember(Lang.sw) {
        Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE, if (Lang.sw) "sw-KE" else "en-KE")
            .putExtra(RecognizerIntent.EXTRA_PROMPT, L("Say it like: Chapati 150, M-Pesa", "Sema hivi: Chapati mia na hamsini, M-Pesa"))
            .putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 5)
    }
    var available by remember { mutableStateOf(listen.resolveActivity(context.packageManager) != null) }
    var said by rememberSaveable { mutableStateOf<String?>(null) }
    var missing by rememberSaveable { mutableStateOf<String?>(null) }

    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val heard = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS).orEmpty().filter { it.isNotBlank() }
        if (heard.isEmpty()) return@rememberLauncherForActivityResult // closed without speaking
        // The phone offers a few guesses, best first: take the first one with an amount in it
        val read = heard.map { it to Spoken.parse(it, categories, today) }
        val (text, purchase) = read.firstOrNull { it.second.amount != null } ?: read.first()
        said = text
        missing = when {
            purchase.amount == null && purchase.catId == null -> L("No amount or category in that: add them below.", "Hakuna kiasi wala kategoria: ziongeze hapa chini.")
            purchase.amount == null -> L("No amount in that: type it below.", "Hakuna kiasi: kiandike hapa chini.")
            purchase.catId == null -> L("Pick a category below.", "Chagua kategoria hapa chini.")
            else -> null
        }
        onHeard(purchase)
    }
    if (!available) return

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        OutlinedButton(
            onClick = { try { launcher.launch(listen) } catch (_: ActivityNotFoundException) { available = false } },
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
        ) {
            Icon(LineIcons.Mic, null)
            Text(L("Say it", "Sema"), Modifier.padding(start = 8.dp))
        }
        val heard = said
        if (heard == null) Muted(L(
            "e.g. \"Chapati 150, M-Pesa\". Your phone turns speech into words, and may use the internet to do it. MySalio keeps no recording.",
            "mf. \"Chapati mia na hamsini, M-Pesa\". Simu yako hugeuza sauti kuwa maneno, na huenda ikatumia mtandao. MySalio haihifadhi sauti.",
        ))
        else Muted(
            listOfNotNull(L("Heard \"$heard\".", "Imesikia \"$heard\"."), missing ?: L("Check it, then tap Add.", "Hakikisha, kisha gusa Rekodi.")).joinToString(" "),
            Modifier.announced(),
        )
    }
}
