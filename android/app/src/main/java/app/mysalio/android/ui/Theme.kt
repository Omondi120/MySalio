package app.mysalio.android.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val DeepGreen = Color(0xFF0B3D2E)
val Mint = Color(0xFF3FB979)
val Cream = Color(0xFFF5F3EE)
val Amber = Color(0xFFB45309)
val AmberSoft = Color(0xFFFBBF24)
val Danger = Color(0xFFB42318)
/** Mint is too light for text on white; this green reads at small sizes. */
val PaidGreen = Color(0xFF1F7A4D)

private val Light = lightColorScheme(
    primary = DeepGreen, onPrimary = Color.White,
    primaryContainer = Color(0xFFD7F0E2), onPrimaryContainer = DeepGreen,
    secondary = Mint, onSecondary = DeepGreen,
    secondaryContainer = Color(0xFFD7F0E2), onSecondaryContainer = DeepGreen,   // selected tab pill
    background = Cream, onBackground = Color(0xFF15211C),
    surface = Cream, onSurface = Color(0xFF15211C),
    surfaceContainer = Color.White, surfaceContainerHigh = Color.White, surfaceContainerLow = Color(0xFFFBFAF7),
    surfaceVariant = Color(0xFFE9E6DF), onSurfaceVariant = Color(0xFF56655D),
    outline = Color(0xFFCFCBC2), error = Danger,
)

private val Dark = darkColorScheme(
    primary = Mint, onPrimary = Color(0xFF062118),
    primaryContainer = Color(0xFF14513D), onPrimaryContainer = Color(0xFFD7F0E2),
    secondary = Mint, onSecondary = Color(0xFF062118),
    secondaryContainer = Color(0xFF14513D), onSecondaryContainer = Color(0xFFD7F0E2),
    background = Color(0xFF0E1714), onBackground = Color(0xFFE6EDE9),
    surface = Color(0xFF0E1714), onSurface = Color(0xFFE6EDE9),
    surfaceContainer = Color(0xFF16221D), surfaceContainerHigh = Color(0xFF1B2923), surfaceContainerLow = Color(0xFF121D19),
    surfaceVariant = Color(0xFF22302A), onSurfaceVariant = Color(0xFFA9B8B0),
    outline = Color(0xFF3A4A43), error = Color(0xFFF97066),
)

@Composable
fun MySalioTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = if (isSystemInDarkTheme()) Dark else Light, content = content)
}
