package app.mysalio.android.ui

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

private val DAY = DateTimeFormatter.ofPattern("EEE d MMM", Locale.UK)
private val SHORT = DateTimeFormatter.ofPattern("d MMM", Locale.UK)
private val MONTH = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.UK)

fun dayLabel(iso: String, today: String): String = when (iso) {
    today -> "Today"
    LocalDate.parse(today).minusDays(1).toString() -> "Yesterday"
    else -> LocalDate.parse(iso).format(DAY)
}

fun shortDate(iso: String): String = LocalDate.parse(iso).format(SHORT)

fun monthLabel(ym: String): String = LocalDate.parse("$ym-01").format(MONTH)

fun ordinal(n: Int): String = n.toString() + when {
    n % 100 in 11..13 -> "th"
    n % 10 == 1 -> "st"
    n % 10 == 2 -> "nd"
    n % 10 == 3 -> "rd"
    else -> "th"
}

/** Digits only, as a whole number of shillings (null when empty). */
fun parseKes(text: String): Long? = text.filter { it.isDigit() }.take(12).toLongOrNull()
