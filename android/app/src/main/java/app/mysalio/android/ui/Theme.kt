package app.mysalio.android.ui

import android.content.Context
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import app.mysalio.android.R
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp

// Brand colours, as in the one-file app (index.html :root)
val DeepGreen = Color(0xFF0B3D2E)
val Mint = Color(0xFF3FB979)
val Cream = Color(0xFFF5F3EE)
val Amber = Color(0xFF9A4A06)
val AmberSoft = Color(0xFFFBBF24)
val Danger = Color(0xFFB42318)
/** Mint is too light for text on white; this green reads at small sizes. */
val PaidGreen = Color(0xFF1F7A4D)

/** The one-file app's own colour roles, light and dark, for what Material's scheme has no slot for. */
@Immutable
data class Palette(
    val dark: Boolean,
    val hero: Color, val heroInk: Color, val heroSub: Color, val heroTrack: Color, val heroFill: Color, val heroNeg: Color,
    val muted: Color, val line: Color, val chip: Color, val track: Color,
    val accent: Color, val ok: Color, val okSoft: Color, val okInk: Color,
    val red: Color, val redInk: Color, val redSoft: Color,
    val amberInk: Color, val amberSoft: Color, val unpl: Color, val unplInk: Color,
    /** Bars and marks nearing a limit (not text). */
    val amber: Color,
)

private val LightPalette = Palette(
    dark = false,
    hero = DeepGreen, heroInk = Color(0xFFF2FBF6), heroSub = Color(0xFFA9DCC3), heroTrack = Color(0xFF1C5A46), heroFill = Color(0xFF5BE3A4), heroNeg = Color(0xFF8F1D1D),
    muted = Color(0xFF4A5851), line = Color(0xFFE6E2D8), chip = Color(0xFFECE9E1), track = Color(0xFFECE9E1),
    accent = Color(0xFF0B7A4B), ok = Color(0xFF1F8A4C), okSoft = Color(0xFFE3F4EA), okInk = Color(0xFF145C35),
    red = Color(0xFFC62828), redInk = Danger, redSoft = Color(0xFFFBE4E4),
    amberInk = Amber, amberSoft = Color(0xFFFDF0DC), unpl = Color(0xFFFFF7E8), unplInk = Color(0xFF6B4E1F), amber = Color(0xFFD08A1E),
)

private val DarkPalette = Palette(
    dark = true,
    hero = Color(0xFF124A38), heroInk = Color(0xFFF2FBF6), heroSub = Color(0xFFA9DCC3), heroTrack = Color(0xFF1E604B), heroFill = Color(0xFF5BE3A4), heroNeg = Color(0xFF7A1F1F),
    muted = Color(0xFFA7B6B0), line = Color(0xFF2A3530), chip = Color(0xFF222B27), track = Color(0xFF26302C),
    accent = Color(0xFF4ADE9B), ok = Color(0xFF34C27A), okSoft = Color(0xFF15372A), okInk = Color(0xFF8FE3B8),
    red = Color(0xFFF26B6B), redInk = Color(0xFFF58A8A), redSoft = Color(0xFF3A1B1B),
    amberInk = Color(0xFFF5B455), amberSoft = Color(0xFF3A2A12), unpl = Color(0xFF2E2614), unplInk = Color(0xFFE9C98A), amber = Color(0xFFE6A23C),
)

val LocalPalette = staticCompositionLocalOf { LightPalette }

/** The current palette: `P.hero`, `P.muted`… */
val P: Palette @Composable get() = LocalPalette.current

private val Light = lightColorScheme(
    primary = DeepGreen, onPrimary = Color.White,
    primaryContainer = Color(0xFFE3F4EA), onPrimaryContainer = Color(0xFF145C35),
    secondary = Mint, onSecondary = DeepGreen,
    secondaryContainer = Color(0xFFE3F4EA), onSecondaryContainer = DeepGreen,   // selected tab pill
    background = Cream, onBackground = Color(0xFF13221B),
    surface = Cream, onSurface = Color(0xFF13221B),
    surfaceContainer = Color.White, surfaceContainerHigh = Color.White, surfaceContainerLow = Color(0xFFFAF9F5),
    surfaceContainerLowest = Color.White, surfaceContainerHighest = Color(0xFFECE9E1),
    surfaceVariant = Color(0xFFECE9E1), onSurfaceVariant = Color(0xFF4A5851),
    // Field borders at 3:1 on white (WCAG non-text contrast); dividers stay light (outlineVariant)
    outline = Color(0xFF8A8F8B), outlineVariant = Color(0xFFE6E2D8), error = Color(0xFFB42318),
)

private val Dark = darkColorScheme(
    primary = Color(0xFF4ADE9B), onPrimary = Color(0xFF062118),
    primaryContainer = Color(0xFF15372A), onPrimaryContainer = Color(0xFF8FE3B8),
    secondary = Mint, onSecondary = Color(0xFF062118),
    secondaryContainer = Color(0xFF15372A), onSecondaryContainer = Color(0xFF8FE3B8),
    background = Color(0xFF0E1412), onBackground = Color(0xFFE7EEEB),
    surface = Color(0xFF0E1412), onSurface = Color(0xFFE7EEEB),
    surfaceContainer = Color(0xFF17201D), surfaceContainerHigh = Color(0xFF1D2723), surfaceContainerLow = Color(0xFF131B18),
    surfaceContainerLowest = Color(0xFF0E1412), surfaceContainerHighest = Color(0xFF222B27),
    surfaceVariant = Color(0xFF222B27), onSurfaceVariant = Color(0xFFA7B6B0),
    outline = Color(0xFF3A4A43), outlineVariant = Color(0xFF2A3530), error = Color(0xFFF58A8A),
)

// Rounder, as in the one-file app: cards 20, the hero 24, chips and keys 14
private val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp), small = RoundedCornerShape(14.dp), medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(20.dp), extraLarge = RoundedCornerShape(24.dp),
)

// The one-file app's two faces, bundled (SIL Open Font Licence, in assets/licenses): Inter for text,
// Space Grotesk for headings and money. Both are variable fonts, so each weight is a setting of one file.
private fun weights(res: Int) = FontFamily(
    listOf(400, 500, 600, 700).map { w -> Font(res, FontWeight(w), variationSettings = FontVariation.Settings(FontVariation.weight(w))) },
)
val Inter = weights(R.font.inter)
val Grotesk = weights(R.font.space_grotesk)

// Inter everywhere; bold, tight Space Grotesk for headings
private val AppType = Typography().let { t ->
    // Inter is drawn for screens with its own spacing: Material's extra letter-spacing made body text look loose
    fun TextStyle.inter() = copy(fontFamily = Inter, letterSpacing = 0.sp)
    fun TextStyle.head(w: FontWeight, ls: Double) = copy(fontFamily = Grotesk, fontWeight = w, letterSpacing = ls.em)
    Typography(
        displayLarge = t.displayLarge.head(FontWeight.Bold, -0.035), displayMedium = t.displayMedium.head(FontWeight.Bold, -0.035),
        displaySmall = t.displaySmall.head(FontWeight.Bold, -0.035),
        headlineLarge = t.headlineLarge.head(FontWeight.Bold, -0.02), headlineMedium = t.headlineMedium.head(FontWeight.Bold, -0.02),
        headlineSmall = t.headlineSmall.head(FontWeight.Bold, -0.02),
        titleLarge = t.titleLarge.head(FontWeight.Bold, -0.01), titleMedium = t.titleMedium.inter().copy(fontWeight = FontWeight.SemiBold),
        titleSmall = t.titleSmall.inter(),
        bodyLarge = t.bodyLarge.inter(), bodyMedium = t.bodyMedium.inter(), bodySmall = t.bodySmall.inter(),
        labelLarge = t.labelLarge.inter(), labelMedium = t.labelMedium.inter(), labelSmall = t.labelSmall.inter(),
    )
}

/** Big money: bold Space Grotesk with tight letter spacing (the hero, tiles, keypad and the detail views). */
val BigMoney = TextStyle(fontFamily = Grotesk, fontWeight = FontWeight.Bold, fontSize = 32.sp, letterSpacing = (-0.02).em)

/** Appearance: follow the phone, or always light or dark. Kept on this phone only, like the one-file app. */
object Appearance {
    private const val KEY = "theme"
    var choice by mutableStateOf("system")   // "system" | "light" | "dark"
        private set
    private var prefs: android.content.SharedPreferences? = null

    fun init(context: Context) {
        prefs = context.getSharedPreferences("mysalio.device", Context.MODE_PRIVATE)
        choice = prefs?.getString(KEY, "system") ?: "system"
    }

    fun set(v: String) {
        choice = v
        prefs?.edit()?.putString(KEY, v)?.apply()
    }
}

@Composable
fun MySalioTheme(content: @Composable () -> Unit) {
    val dark = when (Appearance.choice) { "light" -> false; "dark" -> true; else -> isSystemInDarkTheme() }
    CompositionLocalProvider(LocalPalette provides if (dark) DarkPalette else LightPalette) {
        MaterialTheme(colorScheme = if (dark) Dark else Light, shapes = AppShapes, typography = AppType, content = content)
    }
}
