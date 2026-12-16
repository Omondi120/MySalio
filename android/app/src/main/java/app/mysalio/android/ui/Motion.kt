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
import kotlinx.coroutines.launch
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.animation.core.Easing

/**
 * The one-file app's motion, in Compose: the same easing and timings as its CSS (--ease-out, grow, rise, draw, bump).
 * Compose follows the phone's "Remove animations" setting, so these become instant when motion is turned off,
 * like the web app's prefers-reduced-motion rule.
 */
val EaseOut = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)

/** A bar or chart's fill fraction that grows from 0 when first shown and glides when the value changes ("grow"). */
@Composable
fun growTo(target: Float, delayMs: Int = 0, durationMs: Int = 600, easing: Easing = EaseOut): Float {
    val a = remember { Animatable(0f) }
    LaunchedEffect(target) {
        if (a.value == 0f && delayMs > 0) delay(delayMs.toLong())
        a.animateTo(target, tween(durationMs, easing = easing))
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

/** The web app's --ease-spring: a little overshoot, then settle. */
val EaseSpring = CubicBezierEasing(0.34f, 1.56f, 0.64f, 1f)

/** A swell (1 to 1.08 and back) each time [on] turns true, but not when first shown: a chosen category ("bump"). */
fun Modifier.swellWhen(on: Boolean): Modifier = composed {
    val s = remember { Animatable(1f) }
    val first = remember { booleanArrayOf(true) }
    LaunchedEffect(on) {
        if (first[0]) { first[0] = false; return@LaunchedEffect }
        if (!on) return@LaunchedEffect
        s.snapTo(1.08f)
        s.animateTo(1f, tween(280, easing = EaseOut))
    }
    graphicsLayer { scaleX = s.value; scaleY = s.value }
}

/**
 * Shrinks slightly while a finger is down, as the web app's :active rules do (cards 0.985, buttons 0.95, the + 0.92).
 * It only watches the touch, so the tap itself still reaches the card's own click.
 */
fun Modifier.pressScale(scale: Float = 0.985f): Modifier = composed {
    val s = remember { Animatable(1f) }
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    pointerInput(Unit) {
        awaitEachGesture {
            awaitFirstDown(requireUnconsumed = false)
            scope.launch { s.animateTo(scale, tween(140, easing = EaseOut)) }
            waitForUpOrCancellation()
            scope.launch { s.animateTo(1f, tween(180, easing = EaseOut)) }
        }
    }.graphicsLayer { scaleX = s.value; scaleY = s.value }
}

/** A message slides up and settles with a small spring ("toastIn"). */
fun Modifier.toastIn(): Modifier = composed {
    val p = remember { Animatable(0f) }
    val dy = with(LocalDensity.current) { 16.dp.toPx() }
    LaunchedEffect(Unit) { p.animateTo(1f, tween(300, easing = EaseSpring)) }
    graphicsLayer {
        alpha = p.value.coerceIn(0f, 1f); translationY = (1f - p.value) * dy
        val s = 0.94f + 0.06f * p.value; scaleX = s; scaleY = s
    }
}

/**
 * The opening screen: MySalio's mint ring grows in on deep green, then the whole screen fades away
 * ("splashIn", 0.5s, then a 0.35s fade), as the one-file app does when it opens.
 */
@androidx.compose.runtime.Composable
fun Splash(onDone: () -> Unit) {
    val mark = remember { Animatable(0f) }
    val fade = remember { Animatable(1f) }
    LaunchedEffect(Unit) {
        mark.animateTo(1f, tween(500, easing = EaseOut))
        delay(250)
        fade.animateTo(0f, tween(350))
        onDone()
    }
    androidx.compose.foundation.layout.Box(
        Modifier.fillMaxSize().graphicsLayer { alpha = fade.value }.background(androidx.compose.ui.graphics.Color(0xFF0B3D2E)),
        contentAlignment = androidx.compose.ui.Alignment.Center,
    ) {
        androidx.compose.foundation.Canvas(
            Modifier.size(88.dp).graphicsLayer { alpha = mark.value; val s = 0.86f + 0.14f * mark.value; scaleX = s; scaleY = s },
        ) {
            val d = size.minDimension
            drawCircle(androidx.compose.ui.graphics.Color(0xFF3FB979), radius = d * 0.36f,
                style = androidx.compose.ui.graphics.drawscope.Stroke(d * 0.14f))
        }
    }
}
