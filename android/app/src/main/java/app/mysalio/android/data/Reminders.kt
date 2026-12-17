package app.mysalio.android.data

import app.mysalio.android.ui.kes
import app.mysalio.android.ui.monthName
import app.mysalio.core.MySalioCore
import java.time.LocalDate

/**
 * What the morning reminders say, worked out on the phone from the budget alone (no server, no account needed).
 * Pure, so tested: the alarm and the notifications are in notify/ReminderAlarm.kt.
 *
 *  - Daily: today's Safe to spend number, the same one Home shows (nothing is spent yet in the morning).
 *  - Bills: unpaid bills due today or tomorrow, so there's a day to find the money.
 *  - On payday, a month with no plan yet gets one nudge to set it up; other days stay quiet.
 */
object ReminderRules {
    data class Note(val id: Int, val title: String, val body: String)

    const val DAILY = 1
    const val BILLS = 2

    fun daily(snap: Snapshot, core: MySalioCore, today: String): Note? {
        val ym = core.currentMonth
        val c = core.month(ym)
        val firstDay = core.calendar.ymStart(ym) == today
        if (!planned(snap, ym)) return if (firstDay) Note(DAILY,
            L("Payday: plan ${monthName(ym)}", "Siku ya mshahara: panga ${monthName(ym)}"),
            L("Three quick questions and MySalio works out what's safe to spend each day.",
                "Maswali matatu mafupi na MySalio itakokotoa unachoweza kutumia kwa usalama kila siku."),
        ) else null
        val left = L("Left for ${days(c.daysLeft)}: ${kes(c.spendable)}.", "Kimebaki kwa ${days(c.daysLeft)}: ${kes(c.spendable)}.")
        return when {
            c.spendable < 0 -> Note(DAILY,
                L("Over this month by ${kes(-c.spendable)}", "Umezidi mwezi huu kwa ${kes(-c.spendable)}"),
                L("Payday is in ${days(c.daysLeft)}. Holding off on extras until then keeps it from growing.",
                    "Mshahara ni baada ya ${days(c.daysLeft)}. Kuacha matumizi ya ziada hadi hapo kutazuia isiongezeke."))
            c.safeToday < 1 -> Note(DAILY,
                L("Nothing safe to spend today", "Hakuna cha kutumia kwa usalama leo"),
                L("Bills and savings take what's left. $left", "Bili na akiba zinachukua kilichobaki. $left"))
            firstDay -> Note(DAILY,
                L("New month: ${kes(c.safeToday)} a day is safe to spend", "Mwezi mpya: ${kes(c.safeToday)} kwa siku ni salama kutumia"),
                left)
            else -> Note(DAILY, L("Safe to spend today: ${kes(c.safeToday)}", "Salama kutumia leo: ${kes(c.safeToday)}"), left)
        }
    }

    fun bills(snap: Snapshot, core: MySalioCore, today: String): Note? {
        val ym = core.currentMonth
        val t = LocalDate.parse(today)
        val end = LocalDate.parse(core.calendar.ymEnd(ym))
        // A due day past the month's length means its last day (31 → 30 in November), the same as Home
        fun falls(due: Int, d: LocalDate) = minOf(due, d.lengthOfMonth()) == d.dayOfMonth
        val soon = BudgetMapper.linesOf(snap, ym)
            .filter { it.str("type") == "fixed" && !it.bool("paid") }
            .mapNotNull { b ->
                val due = b.long("due")?.toInt() ?: return@mapNotNull null
                val owed = (b.long("amount") ?: 0) - (b.long("paid_amt") ?: 0)
                when {
                    owed <= 0 -> null
                    falls(due, t) -> Triple(b, owed, 0)
                    t.plusDays(1) <= end && falls(due, t.plusDays(1)) -> Triple(b, owed, 1)
                    else -> null
                }
            }
            .sortedBy { it.third }
        if (soon.isEmpty()) return null
        fun name(b: Rec) = b.str("name") ?: L("Bill", "Bili")
        fun whenText(n: Int) = if (n == 0) L("today", "leo") else L("tomorrow", "kesho")
        if (soon.size == 1) {
            val (b, owed, n) = soon[0]
            return Note(BILLS,
                L("${name(b)} is due ${whenText(n)}", "${name(b)} inalipwa ${whenText(n)}"),
                L("${kes(owed)}. Open MySalio to mark it paid.", "${kes(owed)}. Fungua MySalio uweke kuwa imelipwa."))
        }
        return Note(BILLS,
            L("${soon.size} bills due soon: ${kes(soon.sumOf { it.second })}", "Bili ${soon.size} zinakaribia: ${kes(soon.sumOf { it.second })}"),
            soon.joinToString("\n") { (b, owed, n) -> "${name(b)} · ${kes(owed)} · ${whenText(n)}" })
    }

    private fun planned(snap: Snapshot, ym: String) = snap.get(Col.MONTHS, ym) != null || BudgetMapper.linesOf(snap, ym).isNotEmpty()
}
