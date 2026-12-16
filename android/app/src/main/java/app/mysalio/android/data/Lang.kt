package app.mysalio.android.data

import androidx.compose.runtime.mutableStateOf
import java.util.Locale

/*
 * English or Kiswahili, the same choice as the web app's: stored as the "lang" setting, so it follows the person to
 * their other phones. L("English", "Kiswahili") picks the text; dates and month names follow the same choice.
 * The wording comes from the one-file web app, so both apps say the same thing.
 */
object Lang {
    // Compose state, so every screen redraws when the language changes
    private val state = mutableStateOf(false)

    val sw: Boolean get() = state.value

    fun set(sw: Boolean) {
        if (state.value != sw) state.value = sw
    }

    val locale: Locale get() = if (sw) SWAHILI else Locale.UK

    private val SWAHILI: Locale = Locale.forLanguageTag("sw")
}

fun L(en: String, sw: String): String = if (Lang.sw) sw else en

/** "3 days" / "siku 3": in Kiswahili the noun comes first. */
fun count(n: Int, en: String, enMany: String, sw: String, swMany: String = sw): String =
    if (Lang.sw) "${if (n == 1) sw else swMany} $n" else "$n ${if (n == 1) en else enMany}"

fun days(n: Int) = count(n, "day", "days", "siku")
fun purchases(n: Int) = count(n, "purchase", "purchases", "ununuzi", "manunuzi")
fun categories(n: Int) = count(n, "category", "categories", "kategoria")

/** Built-in categories the person hasn't renamed show their Kiswahili name. Display only: the stored name stays. */
private val SW_CATS = mapOf(
    "food" to ("Food" to "Chakula"), "transport" to ("Transport" to "Usafiri"), "airtime" to ("Airtime & data" to "Vocha na data"),
    "household" to ("Household" to "Vya nyumbani"), "personal" to ("Personal" to "Binafsi"), "entertainment" to ("Entertainment" to "Burudani"),
    "family" to ("Family support" to "Msaada wa familia"), "health" to ("Health" to "Afya"), "other" to ("Other" to "Mengineyo"),
)

fun catLabel(id: String, name: String?): String {
    val n = name ?: L("Removed category", "Kategoria iliyoondolewa")
    val sw = SW_CATS[id]
    return if (Lang.sw && sw != null && sw.first == n) sw.second else n
}

/** How it was paid, for display ("Cash" is stored, "Taslimu" is shown). */
fun methodLabel(m: String?): String? = when (m) {
    "Cash" -> L("Cash", "Taslimu")
    "Bank" -> L("Bank", "Benki")
    else -> m
}
