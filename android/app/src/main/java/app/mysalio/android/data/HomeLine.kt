package app.mysalio.android.data

import java.time.DayOfWeek
import java.time.LocalDate

/**
 * A short, personal line under Home's greeting: whatever matters most about today, said kindly. The first rule that
 * fits wins: no plan, payday, last day, a bill due today, a tight month, over today's amount, how the evening went,
 * the weekend, and otherwise a line for the time of day. The web app's homeLine.ts says the same.
 */
object HomeLine {
    data class Day(
        val hour: Int, val today: String, val hasPlan: Boolean, val firstDay: Boolean, val daysLeft: Int,
        val spentToday: Long, val safeToday: Double, val spendable: Long, val billsToday: List<String>,
    )

    fun of(d: Day): String {
        val evening = d.hour >= 17 || d.hour < 5
        return when {
            !d.hasPlan -> L("Let's plan this month together. It takes a minute.", "Tupange mwezi huu pamoja. Inachukua dakika moja.")
            d.firstDay -> L("Payday! A fresh month starts today.", "Siku ya mshahara! Mwezi mpya unaanza leo.")
            d.daysLeft == 1 -> L("Last day of the month: payday is tomorrow.", "Siku ya mwisho ya mwezi: mshahara ni kesho.")
            d.billsToday.size == 1 -> L("${d.billsToday[0]} is due today.", "${d.billsToday[0]} inalipwa leo.")
            d.billsToday.size > 1 -> L("${d.billsToday.size} bills are due today.", "Bili ${d.billsToday.size} zinalipwa leo.")
            d.spendable < 0 -> L("A tight month. Every shilling you hold back helps.", "Mwezi mgumu. Kila shilingi unayobakiza inasaidia.")
            d.safeToday < 0 -> L("Today's gone over. Tomorrow is a fresh start.", "Leo umezidi. Kesho ni mwanzo mpya.")
            evening && d.spentToday == 0L -> L("Nothing spent today. Well done.", "Hujatumia chochote leo. Hongera.")
            evening -> L("You stayed within today's amount. Well done.", "Umebaki ndani ya kiasi cha leo. Hongera.")
            LocalDate.parse(d.today).dayOfWeek in setOf(DayOfWeek.SATURDAY, DayOfWeek.SUNDAY) -> L("Enjoy your weekend.", "Furahia wikendi yako.")
            d.hour >= 12 -> L("Here's how today is going.", "Hivi ndivyo leo inavyoendelea.")
            else -> L("Here's what you can spend today.", "Hiki ndicho unachoweza kutumia leo.")
        }
    }

    /** Unpaid bills falling due on [today] (a day past the month's length means its last day, as everywhere). */
    fun billsDue(snap: Snapshot, ym: String, today: String): List<String> {
        val t = LocalDate.parse(today)
        return BudgetMapper.linesOf(snap, ym)
            .filter { it.str("type") == "fixed" && !it.bool("paid") }
            .filter { b -> b.long("due")?.toInt()?.let { minOf(it, t.lengthOfMonth()) == t.dayOfMonth } == true }
            .map { it.str("name") ?: L("Bill", "Bili") }
    }
}
