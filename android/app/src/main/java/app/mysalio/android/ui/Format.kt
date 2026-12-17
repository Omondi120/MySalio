package app.mysalio.android.ui

import app.mysalio.android.data.L
import app.mysalio.android.data.Lang
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs
import kotlin.math.floor

/** Rounds half up, like the web app's Math.round, so the same budget shows the same shillings everywhere. */
fun roundKes(v: Double): Long = floor(v + 0.5).toLong()

fun num(v: Long): String = String.format(Locale.US, "%,d", abs(v)).let { if (v < 0) "−$it" else it }

fun kes(v: Long): String = if (v < 0) "−KES ${num(-v)}" else "KES ${num(v)}"

fun kes(v: Double): String = kes(roundKes(v))

// Day and month names follow the app's language ("Wed 16 Dec" / "Jumatano 16 Des")
private fun fmt(pattern: String) = DateTimeFormatter.ofPattern(pattern, Lang.locale)

fun dayLabel(iso: String, today: String): String = when (iso) {
    today -> L("Today", "Leo")
    LocalDate.parse(today).minusDays(1).toString() -> L("Yesterday", "Jana")
    else -> LocalDate.parse(iso).format(fmt("EEE d MMM"))
}

fun shortDate(iso: String): String = LocalDate.parse(iso).format(fmt("d MMM"))

fun monthLabel(ym: String): String = LocalDate.parse("$ym-01").format(fmt("MMMM yyyy"))

/** Just the month's name: "December" / "Desemba". */
fun monthName(ym: String): String = LocalDate.parse("$ym-01").format(fmt("MMMM"))

fun ordinal(n: Int): String = n.toString() + when {
    n % 100 in 11..13 -> "th"
    n % 10 == 1 -> "st"
    n % 10 == 2 -> "nd"
    n % 10 == 3 -> "rd"
    else -> "th"
}

/** "Months start on the 25th" / "Mwezi unaanza tarehe 25". */
fun monthStarts(day: Int): String = L("Month starts on the ${ordinal(day)}", "Mwezi unaanza tarehe $day")

/** Digits only, as a whole number of shillings (null when empty). Cents after a decimal point are dropped: "1500.50" is 1,500. */
fun parseKes(text: String): Long? = text.substringBefore('.').filter { it.isDigit() }.take(12).toLongOrNull()

private val WD_EN = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")
// The usual Kiswahili short forms: Jumatatu, Jumanne, Jumatano, Alhamisi, Ijumaa, Jumamosi, Jumapili
private val WD_SW = listOf("Jtt", "Jnn", "Jtn", "Alh", "Iju", "Jmo", "Jpi")

/** "Mon" / "Jtt" for a date; three letters in both languages, so narrow columns never clip them. */
fun weekdayShort(date: String): String = weekdayShort(java.time.LocalDate.parse(date).dayOfWeek.value - 1)

/** [i] = 0 for Monday … 6 for Sunday. */
fun weekdayShort(i: Int): String = (if (app.mysalio.android.data.Lang.sw) WD_SW else WD_EN)[i]
/**
 * Home's greeting, by the hour on this phone: "Good morning, Isaya" / "Habari za asubuhi, Isaya". Morning 5–11,
 * afternoon 12–16, evening 17–21, then night (still "Good evening" in English). The web app's greeting() matches.
 */
fun greeting(hour: Int, name: String?): String {
    val (en, sw) = when (hour) {
        in 5..11 -> "Good morning" to "Habari za asubuhi"
        in 12..16 -> "Good afternoon" to "Habari za mchana"
        in 17..21 -> "Good evening" to "Habari za jioni"
        else -> "Good evening" to "Habari za usiku"
    }
    val n = name?.trim()?.takeIf { it.isNotEmpty() }
    return app.mysalio.android.data.L(if (n != null) "$en, $n" else en, if (n != null) "$sw, $n" else sw)
}