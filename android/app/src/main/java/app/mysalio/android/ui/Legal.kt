package app.mysalio.android.ui

import android.content.Intent
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import app.mysalio.android.data.L

/** The privacy policy and terms people accept at sign-up: the "Version" in web/public/legal. Change them together. */
const val TERMS_VERSION = "2026-12-19"

/** One of the pages in web/public/legal ("privacy-sw"), packed into the app (build.gradle.kts), so it opens with no connection. */
@Composable
private fun LegalPage(page: String, onClose: () -> Unit) {
    Dialog(onClose, DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize()) {
            Column(Modifier.safeDrawingPadding()) {
                TextButton(onClick = onClose, modifier = Modifier.align(Alignment.End)) { Text(L("Close", "Funga")) }
                // Clipped: a web page otherwise paints over the Close button above it
                AndroidView(modifier = Modifier.fillMaxWidth().weight(1f).clipToBounds(), factory = { context ->
                    WebView(context).apply { // JavaScript stays off: these are plain pages
                        webViewClient = object : WebViewClient() {
                            // The other document or language opens here; websites open in the browser
                            override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                                if (request.url.scheme == "file") return false
                                runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, request.url)) }
                                return true
                            }
                        }
                        loadUrl("file:///android_asset/$page.html")
                    }
                })
            }
        }
    }
}

/** "Privacy Policy" and "Terms of Service", each opening its page. */
@Composable
fun LegalLinks() {
    var page by rememberSaveable { mutableStateOf<String?>(null) }
    Row {
        TextButton(onClick = { page = L("privacy", "privacy-sw") }) { Text(L("Privacy Policy", "Sera ya Faragha")) }
        TextButton(onClick = { page = L("terms", "terms-sw") }) { Text(L("Terms of Service", "Masharti ya Huduma")) }
    }
    page?.let { LegalPage(it) { page = null } }
}

/** At the end of Account: the two documents, the licences of what MySalio is built with, and whose names these are. */
@Composable
fun LegalFooter() {
    var licences by rememberSaveable { mutableStateOf(false) }
    LegalLinks()
    TextButton(onClick = { licences = true }) { Text(L("Licences", "Leseni")) }
    Muted(L(
        "MySalio isn't connected with or approved by Safaricom or any bank. M-Pesa, Fuliza, M-Shwari and other names belong to their owners.",
        "MySalio haihusiani na Safaricom wala benki yoyote, na haijaidhinishwa nazo. M-Pesa, Fuliza, M-Shwari na majina mengine ni mali ya wamiliki wake.",
    ))
    // One page for both languages: the licences themselves are in English
    if (licences) LegalPage("licences") { licences = false }
}

/** What an account stores, said before it's made, and the two things to agree to. Neither box starts ticked. */
@Composable
internal fun SignUpConsent(terms: Boolean, onTerms: (Boolean) -> Unit, storage: Boolean, onStorage: (Boolean) -> Unit) {
    HorizontalDivider(color = P.line)
    Muted(L(
        "An account keeps your budget, username and device names on MySalio's server, to back them up and sync your devices. You can delete them at any time.",
        "Akaunti huhifadhi bajeti yako, jina la mtumiaji na majina ya vifaa vyako kwenye seva ya MySalio, ili kuweka nakala na kusawazisha vifaa vyako. Unaweza kuvifuta wakati wowote.",
    ))
    LegalLinks()
    ConsentRow(terms, onTerms, L("I'm 18 or older and I accept the Terms of Service.", "Nina umri wa miaka 18 au zaidi na ninakubali Masharti ya Huduma."))
    ConsentRow(storage, onStorage, L(
        "I agree to MySalio storing my budget as the Privacy Policy says, including on servers outside Kenya.",
        "Ninakubali MySalio ihifadhi bajeti yangu kama Sera ya Faragha inavyosema, pamoja na kwenye seva zilizo nje ya Kenya.",
    ))
}

@Composable
private fun ConsentRow(on: Boolean, onChange: (Boolean) -> Unit, text: String) {
    Row(Modifier.fillMaxWidth().toggleRow(on, switch = false, onChange = onChange), verticalAlignment = Alignment.CenterVertically) {
        Checkbox(on, null, Modifier.padding(end = 10.dp))
        Text(text, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
    }
}
