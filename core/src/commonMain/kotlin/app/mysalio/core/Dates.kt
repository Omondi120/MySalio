package app.mysalio.core

/*
 * Plain date maths on ISO strings ("2026-12-13") and month keys ("2026-12"), with no platform date library, so the
 * same code runs on Android, iOS, the JVM server tools and the web. Days are counted as epoch days (1970-01-01 = 0).
 */

internal fun pad2(n: Int): String = if (n < 10) "0$n" else n.toString()

object Dates {
    // Howard Hinnant's days-from-civil algorithm (proleptic Gregorian calendar)
    fun epochDay(y: Int, m: Int, d: Int): Long {
        val yy = (if (m <= 2) y - 1 else y).toLong()
        val era = (if (yy >= 0) yy else yy - 399) / 400
        val yoe = yy - era * 400
        val mp = (m + 9) % 12
        val doy = (153 * mp + 2) / 5 + d - 1
        val doe = yoe * 365 + yoe / 4 - yoe / 100 + doy
        return era * 146097 + doe - 719468
    }

    fun fromEpochDay(z0: Long): String {
        val z = z0 + 719468
        val era = (if (z >= 0) z else z - 146096) / 146097
        val doe = z - era * 146097
        val yoe = (doe - doe / 1460 + doe / 36524 - doe / 146096) / 365
        val doy = doe - (365 * yoe + yoe / 4 - yoe / 100)
        val mp = (5 * doy + 2) / 153
        val d = (doy - (153 * mp + 2) / 5 + 1).toInt()
        val m = (if (mp < 10) mp + 3 else mp - 9).toInt()
        val y = (yoe + era * 400 + (if (m <= 2) 1 else 0)).toInt()
        return "${y.toString().padStart(4, '0')}-${pad2(m)}-${pad2(d)}"
    }

    fun parse(ds: String): Long = epochDay(ds.substring(0, 4).toInt(), ds.substring(5, 7).toInt(), ds.substring(8, 10).toInt())

    fun addDays(ds: String, n: Int): String = fromEpochDay(parse(ds) + n)

    /** Whole days from [a] to [b] (b − a). */
    fun between(a: String, b: String): Long = parse(b) - parse(a)

    fun daysInCalendarMonth(y: Int, m: Int): Int = when (m) {
        2 -> if ((y % 4 == 0 && y % 100 != 0) || y % 400 == 0) 29 else 28
        4, 6, 9, 11 -> 30
        else -> 31
    }

    /** "2026-12" plus n months. */
    fun ymAdd(ym: String, n: Int): String {
        var y = ym.substring(0, 4).toInt()
        var m = ym.substring(5, 7).toInt() + n
        while (m > 12) { m -= 12; y++ }
        while (m < 1) { m += 12; y-- }
        return "$y-${pad2(m)}"
    }

    /** Months from [a] to [b] ("2026-12" → "2027-08" is 8). */
    fun ymDiff(a: String, b: String): Int =
        (b.substring(0, 4).toInt() - a.substring(0, 4).toInt()) * 12 + (b.substring(5, 7).toInt() - a.substring(5, 7).toInt())
}

/**
 * Budget months, payday to payday. [startDay] (1–28) is the day a budget month starts, usually payday. A budget month is
 * named after the calendar month most of its days fall in: start 1–15 → it begins in that month; start 16–28 → it ends
 * in that month (start 25: 25 Nov – 24 Dec is "2026-12"). With the default start of 1 these are plain calendar months.
 */
class BudgetCalendar(startDay: Int) {
    val startDay: Int = if (startDay in 1..28) startDay else 1

    fun ymStart(ym: String): String = when {
        startDay == 1 -> "$ym-01"
        startDay <= 15 -> "$ym-${pad2(startDay)}"
        else -> "${Dates.ymAdd(ym, -1)}-${pad2(startDay)}"
    }

    fun ymEnd(ym: String): String = Dates.addDays(ymStart(Dates.ymAdd(ym, 1)), -1)

    /** The budget month a date belongs to. */
    fun ymOf(ds: String): String {
        val ym = ds.substring(0, 7)
        if (startDay == 1) return ym
        val d = ds.substring(8, 10).toInt()
        return if (startDay <= 15) (if (d >= startDay) ym else Dates.ymAdd(ym, -1))
        else (if (d >= startDay) Dates.ymAdd(ym, 1) else ym)
    }

    /** Day number inside its budget month (1 = the start day). */
    fun dayNo(ym: String, ds: String): Int = (Dates.between(ymStart(ym), ds) + 1).toInt()

    /** The date of day [n] of a budget month. */
    fun cycleDate(ym: String, n: Int): String = Dates.addDays(ymStart(ym), n - 1)

    fun daysIn(ym: String): Int =
        if (startDay != 1) dayNo(ym, ymEnd(ym))
        else Dates.daysInCalendarMonth(ym.substring(0, 4).toInt(), ym.substring(5, 7).toInt())
}
