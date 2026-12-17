package app.mysalio.android

import app.mysalio.android.data.BudgetMapper
import app.mysalio.android.data.Coach
import app.mysalio.android.data.Col
import app.mysalio.android.data.Defaults
import app.mysalio.android.data.Json
import app.mysalio.android.data.Reviews
import app.mysalio.android.data.Sample
import app.mysalio.android.data.Snapshot
import app.mysalio.android.data.Store
import app.mysalio.core.MySalioCore
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Speed: the work behind each screen, timed on the sample year (about 400 purchases) and on five times that (years of
 * heavy use). Medians of several runs on this computer's JVM; a phone is slower, so the limits leave lots of room.
 * The timings are printed for the audit report (web: data/speed.test.ts).
 */
class SpeedTest {
    private val today = "2026-12-16"
    private val names = Coach.Names(kes = { "KES $it" }, cat = { it }, date = { it })

    private fun sampleYear(): Snapshot = Store(Defaults.seed(), persist = {}, clock = { 1_800_000_000_000 }).also { it.loadSample(today) }.snap

    private fun heavier(n: Int): Snapshot {
        val s = sampleYear()
        val tx = s.data[Col.TX]!!.values.flatMap { r -> (0 until n).map { k -> r.copy(id = "${r.id}-$k") } }.associateBy { it.id }
        return s.copy(data = s.data + (Col.TX to tx))
    }

    private fun median(runs: Int = 9, f: () -> Unit): Double {
        repeat(3) { f() } // warm up the JVM
        return (1..runs).map { val a = System.nanoTime(); f(); (System.nanoTime() - a) / 1e6 }.sorted()[runs / 2]
    }

    private fun time(s: Snapshot): Map<String, Double> {
        val core = MySalioCore(BudgetMapper.toBudget(s), today)
        return linkedMapOf(
            "open" to median { Json.snapshotFrom(Json.snapshot(s)) }, // reading the saved file at start-up
            "home" to median { MySalioCore(BudgetMapper.toBudget(s), today).month(core.currentMonth) },
            "records" to median { val c = MySalioCore(BudgetMapper.toBudget(s), today); (1..12).forEach { c.month("2026-${it.toString().padStart(2, '0')}") } },
            "year" to median { Reviews.year(MySalioCore(BudgetMapper.toBudget(s), today), "2026") },
            "coach" to median { Coach.of(s, MySalioCore(BudgetMapper.toBudget(s), today), today, names) },
        )
    }

    @Test
    fun everyScreenIsFastWithAFullYearAndWithFiveTimesAsMuch() {
        val one = sampleYear()
        val five = heavier(5)
        assertEquals(393, one.live(Col.TX).size)
        assertEquals(393 * 5, five.live(Col.TX).size)
        val a = time(one)
        val b = time(five)
        println("speed (ms, median) year=${a.mapValues { "%.1f".format(it.value) }} fiveTimes=${b.mapValues { "%.1f".format(it.value) }}")
        a.forEach { (k, v) -> assertTrue("$k took $v ms", v < 100) }
        b.forEach { (k, v) -> assertTrue("$k took $v ms with five times the data", v < 300) }
    }
}
