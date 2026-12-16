package app.mysalio.android.ui

import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.sp
import app.mysalio.android.data.Insights
import app.mysalio.android.data.L
import app.mysalio.android.data.days
import app.mysalio.android.data.Trend
import java.util.Locale
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.log10
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt

enum class TrendMode { CUM, DAILY }

/** A round top for the axis: 1, 2, 2.5 or 5 × a power of ten. */
private fun niceMax(v: Double): Double {
    if (v <= 0) return 100.0
    val p = 10.0.pow(floor(log10(v)))
    val n = v / p
    return (if (n <= 1) 1.0 else if (n <= 2) 2.0 else if (n <= 2.5) 2.5 else if (n <= 5) 5.0 else 10.0) * p
}

private fun tick(v: Double): String =
    if (v >= 10000) String.format(Locale.US, "%.1f", v / 1000).removeSuffix(".0") + "K" else String.format(Locale.US, "%,d", v.roundToInt())

/** One sentence that says what the chart shows (also its screen-reader label). */
fun trendSummary(t: Trend, mode: TrendMode): String {
    if (t.dayN == 0) return L("No spending yet in ${monthLabel(t.ym)}.", "Bado hakuna matumizi ${monthLabel(t.ym)}.")
    val end = t.cum[t.dayN]
    val whenText = if (t.dayN == t.days) L("in ${monthLabel(t.ym)}", "katika ${monthLabel(t.ym)}")
    else L("by ${shortDate(t.dates[t.dayN])}", "kufikia ${shortDate(t.dates[t.dayN])}")
    if (mode == TrendMode.CUM) {
        if (!t.hasPlan) return L("${kes(end)} spent $whenText. No budget to compare against.", "Umetumia ${kes(end)} $whenText. Hakuna bajeti ya kulinganisha.")
        val pace = t.paceBy(t.dayN)
        val gap = end - pace
        return L(
            "${kes(end)} spent $whenText. Plan pace by now: ${kes(pace)}, so you’re ${kes(abs(gap))} ${if (gap > 0) "over" else "under"} plan pace.",
            "Umetumia ${kes(end)} $whenText. Kasi ya mpango hadi sasa: ${kes(pace)}, kwa hiyo uko ${kes(abs(gap))} ${if (gap > 0) "juu ya" else "chini ya"} kasi ya mpango.",
        )
    }
    val g = Insights.guideDays(t)
    if (!t.hasPlan) return L("You spent on ${g.spentDays} of ${days(t.dayN)}.", "Ulitumia siku ${g.spentDays} kati ya ${t.dayN}.")
    return L(
        "${g.within} of ${days(t.dayN)} within that day’s guide; ${days(g.over)} went over.",
        "Siku ${g.within} kati ya ${t.dayN} ndani ya mwongozo wa siku hiyo; siku ${g.over} zilizidi.",
    )
}

/**
 * The month's spending: a running total against plan pace, or each day's spending against that day's guide.
 * Drag across it to read a day; tap a day to open it.
 */
@Composable
fun TrendChart(t: Trend, mode: TrendMode, today: String, onDay: (String) -> Unit) {
    var hover by remember(t, mode) { mutableStateOf<Int?>(null) }
    val measurer = rememberTextMeasurer()
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val card = MaterialTheme.colorScheme.surfaceContainer
    val grid = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
    val cum = mode == TrendMode.CUM
    val dayN = t.dayN
    val over = cum && t.hasPlan && dayN > 0 && t.cum[dayN] > t.paceBy(dayN)
    val lineCol = if (over) P.amber else P.ok
    val danger = MaterialTheme.colorScheme.error
    val okCol = P.ok
    // The line draws itself left to right when the chart first shows ("draw")
    val reveal = growTo(1f, delayMs = 100, durationMs = 900)
    val dotPop = growTo(1f, delayMs = 850, durationMs = 400, easing = EaseSpring)
    val small = TextStyle(fontSize = 10.sp, color = muted)
    val label = TextStyle(fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.SemiBold)

    val ymax = if (cum) niceMax(maxOf(if (t.hasPlan) t.pot.toDouble() else 0.0, t.cum[dayN].toDouble()) * 1.05)
    else niceMax(maxOf((1..dayN).maxOfOrNull { t.byDay[it].toDouble() } ?: 0.0, if (t.hasPlan) (1..dayN).maxOfOrNull { t.guide[it] } ?: 0.0 else 0.0) * 1.08)

    // Chart geometry in dp-free units: the canvas is 340 × 176 like the web app's, scaled to the width
    val vw = 340f
    val vh = 176f
    val l = 38f; val r = 46f; val top = 16f; val b = 24f
    val pw = vw - l - r; val ph = vh - top - b
    val slot = pw / t.days
    fun dayAt(x: Float, width: Float): Int? {
        val vx = x / width * vw
        val d = if (cum) ((vx - l) / pw * t.days).roundToInt() else ceil((vx - l) / slot).toInt()
        return if (d in 1..dayN) d else null
    }

    Column {
        Canvas(
            Modifier.fillMaxWidth().aspectRatio(vw / vh)
                .semantics { contentDescription = trendSummary(t, mode) }
                .pointerInput(t, mode) {
                    detectTapGestures { o -> dayAt(o.x, size.width.toFloat())?.let { hover = it; onDay(t.dates[it]) } }
                }
                .pointerInput(t, mode) {
                    detectHorizontalDragGestures(
                        onDragStart = { o -> hover = dayAt(o.x, size.width.toFloat()) },
                        onHorizontalDrag = { ch, _ -> dayAt(ch.position.x, size.width.toFloat())?.let { hover = it } },
                    )
                },
        ) {
            val k = size.width / vw
            fun X(d: Double) = (if (cum) l + d / t.days * pw else l + (d - 0.5) * slot).toFloat() * k
            fun Y(v: Double) = (top + ph - v / ymax * ph).toFloat() * k
            val base = (top + ph) * k
            fun text(s: String, x: Float, y: Float, style: TextStyle = small, align: Int = -1) {
                val lay = measurer.measure(s, style)
                val dx = when (align) { 1 -> -lay.size.width.toFloat(); 0 -> -lay.size.width / 2f; else -> 0f }
                drawText(lay, topLeft = Offset(x + dx, y - lay.size.height / 2f))
            }

            for (f in listOf(0.0, 0.5, 1.0)) {
                val y = (top + ph - f * ph).toFloat() * k
                drawLine(grid, Offset(l * k, y), Offset((vw - r) * k, y), 1f)
                text(tick(ymax * f), (l - 6) * k, y, align = 1)
            }
            val dash = PathEffect.dashPathEffect(floatArrayOf(4f * k, 4f * k))
            clipRect(right = l * k + (size.width - l * k) * reveal) {

            if (cum) {
                if (t.hasPlan) drawLine(muted, Offset(X(0.0), Y(0.0)), Offset(X(t.days.toDouble()), Y(t.pot.toDouble())), 1.5f * k, pathEffect = dash)
                if (dayN > 0) {
                    val line = Path().apply {
                        moveTo(X(0.0), Y(0.0))
                        for (d in 1..dayN) lineTo(X(d.toDouble()), Y(t.cum[d].toDouble()))
                    }
                    val area = Path().apply { addPath(line); lineTo(X(dayN.toDouble()), base); lineTo(X(0.0), base); close() }
                    drawPath(area, lineCol.copy(alpha = 0.12f))
                    drawPath(line, lineCol, style = Stroke(2.5f * k, cap = StrokeCap.Round, join = StrokeJoin.Round))
                    drawCircle(card, 6.5f * k * dotPop, Offset(X(dayN.toDouble()), Y(t.cum[dayN].toDouble())))
                    drawCircle(lineCol, 4.5f * k * dotPop, Offset(X(dayN.toDouble()), Y(t.cum[dayN].toDouble())))
                }
                if (t.hasPlan) {
                    text(L("Plan", "Mpango"), X(t.days.toDouble()) + 5 * k, Y(t.pot.toDouble()), label)
                    text(tick(t.pot.toDouble()), X(t.days.toDouble()) + 5 * k, Y(t.pot.toDouble()) + 12 * k)
                }
            } else {
                for (d in 1..dayN) {
                    val v = t.byDay[d].toDouble()
                    if (v <= 0) continue
                    val bw = min(24f, slot - 2f)
                    val x = (l + (d - 1) * slot + (slot - bw) / 2) * k
                    val y = Y(v)
                    val col = if (t.hasPlan && v > t.guide[d]) danger else okCol
                    val w = bw * k
                    val rad = min(4f * k, min(w / 2, base - y))
                    // Rounded top, flat on the axis
                    drawPath(Path().apply {
                        moveTo(x, base); lineTo(x, y + rad); quadraticTo(x, y, x + rad, y)
                        lineTo(x + w - rad, y); quadraticTo(x + w, y, x + w, y + rad); lineTo(x + w, base); close()
                    }, col)
                }
                if (t.hasPlan && dayN > 0) {
                    val g = Path()
                    for (d in 1..dayN) {
                        val y = Y(t.guide[d])
                        if (d == 1) g.moveTo(l * k, y) else g.lineTo((l + (d - 1) * slot) * k, y)
                        g.lineTo((l + d * slot) * k, y)
                    }
                    drawPath(g, muted, style = Stroke(1.5f * k, pathEffect = dash))
                    val gx = min(l + dayN * slot + 5, vw - r + 5) * k
                    text(L("Guide", "Mwongozo"), gx, Y(t.guide[dayN]) - 6 * k, label)
                    text(tick(t.guide[dayN]), gx, Y(t.guide[dayN]) + 6 * k)
                }
            }
            }

            for (d in listOf(1, 8, 15, 22, t.days)) text(t.dates[d].substring(8).toInt().toString(), X(d.toDouble()), (vh - 8) * k, align = 0)

            hover?.let { h ->
                drawLine(muted, Offset(X(h.toDouble()), top * k), Offset(X(h.toDouble()), base), 1f * k)
                if (cum) {
                    drawCircle(card, 6.5f * k, Offset(X(h.toDouble()), Y(t.cum[h].toDouble())))
                    drawCircle(lineCol, 4.5f * k, Offset(X(h.toDouble()), Y(t.cum[h].toDouble())))
                }
            }
        }
        val h = hover
        if (h == null) {
            Muted(L("Drag across the chart to read each day, or tap a day to open it.", "Buruta kwenye chati kusoma kila siku, au gusa siku kuifungua."))
        } else {
            Text(
                buildAnnotatedString {
                    withStyle(SpanStyle(fontWeight = FontWeight.SemiBold)) { append(dayLabel(t.dates[h], today)) }
                    append(L(" · spent ", " · umetumia ") + kes(t.byDay[h]))
                    if (cum) append(" · ${kes(t.cum[h])}" + L(" so far", " hadi sasa") + if (t.hasPlan) L(" (plan ", " (mpango ") + kes(t.paceBy(h)) + ")" else "")
                    else if (t.hasPlan) append(L(" · guide ", " · mwongozo ") + kes(t.guide[h]))
                },
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    }
}
