package app.mysalio.android.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

/**
 * The one-file app's motion, in Compose: the same easing and timings as its CSS (--ease-out, grow, rise, draw, bump).
 * Compose follows the phone's "Remove animations" setting, so these become instant when motion is turned off,
 * like the web app's prefers-reduced-motion rule.
 */
val EaseOut = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)

/** A bar or chart's fill fraction that grows from 0 when first shown and glides when the value changes ("grow"). */
@Composable
fun growTo(target: Float, delayMs: Int = 0, durationMs: Int = 600): Float {
    val a = remember { Animatable(0f) }
    LaunchedEffect(target) {
        if (a.value == 0f && delayMs > 0) delay(delayMs.toLong())
        a.animateTo(target, tween(durationMs, easing = EaseOut))
    }
    return a.value
}

/** Fades in and rises 12dp when first shown ("rise"); [delayMs] staggers cards down a screen. */
fun Modifier.rise(delayMs: Int = 0): Modifier = composed {
    val p = remember { Animatable(0f) }
    val dy = with(LocalDensity.current) { 12.dp.toPx() }
    LaunchedEffect(Unit) {
        delay(delayMs.toLong())
        p.animateTo(1f, tween(360, easing = EaseOut))
    }
    graphicsLayer { alpha = p.value; translationY = (1f - p.value) * dy }
}

/** A short swell when [key] changes, as the headline number does after adding spending ("bump"). */
fun Modifier.bump(key: Any?): Modifier = composed {
    val s = remember { Animatable(1f) }
    val first = remember { booleanArrayOf(true) }
    LaunchedEffect(key) {
        if (first[0]) { first[0] = false; return@LaunchedEffect }
        s.snapTo(1.08f)
        s.animateTo(1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMediumLow))
    }
    graphicsLayer { scaleX = s.value; scaleY = s.value }
}

/** A quick pop each time [on] turns true, as the selected tab's icon does ("tabPop"). */
fun Modifier.popWhen(on: Boolean): Modifier = composed {
    val s = remember { Animatable(1f) }
    LaunchedEffect(on) {
        if (!on) return@LaunchedEffect
        s.snapTo(0.82f)
        s.animateTo(1f, spring(dampingRatio = 0.45f, stiffness = Spring.StiffnessMedium))
    }
    graphicsLayer { scaleX = s.value; scaleY = s.value }
}
