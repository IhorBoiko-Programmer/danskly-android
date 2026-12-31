package app.danskly.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import app.danskly.core.model.AccentColor

/** Danskly's colours. Surfaces are translucent to give the frosted-glass look. */
@Immutable
data class Palette(
    val background: Color,
    val glass: Color,
    val ink: Color,
    val muted: Color,
    val line: Color,
    val accent: Color,
    /** The accent behind white text: buttons, chosen chips and segments, my messages. */
    val fill: Color,
    val ok: Color,
    val bad: Color,
)

/** Light: a near-white ground washed with the accent colour at the top, frosted white cards. */
val LightPalette = Palette(
    background = Color(0xFFF5F5F8),
    glass = Color(0x9EFFFFFF),
    ink = Color(0xFF14152A),
    muted = Color(0xFF5A5D7C),
    line = Color(0x1F14152A),
    accent = Color(0xFFC8102E),
    fill = Color(0xFFC8102E),
    ok = Color(0xFF1F7A36),
    bad = Color(0xFFC40012),
)

/** Dark: a near-black ground washed with the accent colour at the top, smoky glass cards. */
val DarkPalette = Palette(
    background = Color(0xFF0C0D12),
    glass = Color(0x8C1E2036),
    ink = Color(0xFFF2F3FA),
    muted = Color(0xFFA2A5C0),
    line = Color(0x1FFFFFFF),
    accent = Color(0xFFFF6B81),
    fill = Color(0xFFDF3250),
    ok = Color(0xFF30D158),
    bad = Color(0xFFFF6961),
)

val LocalPalette = staticCompositionLocalOf { LightPalette }

/**
 * Colours of the home-screen tiles: (main, light). Every section has its own hue, matching its icon,
 * so no two outlines on the home screen look alike.
 */
object TileColors {
    val today = Color(0xFFFF9500) to Color(0xFFFFD60A)
    val words = Color(0xFF0A84FF) to Color(0xFF64D2FF)
    val exercises = Color(0xFF5E5CE6) to Color(0xFF7DD3FC)
    val reading = Color(0xFF00A8A0) to Color(0xFF7EE8DF)
    val grammar = Color(0xFFE6B800) to Color(0xFFFFE34D)
    val pronunciation = Color(0xFFFF2D55) to Color(0xFFFF8FA3)
    val writing = Color(0xFF34C759) to Color(0xFFA3F0A0)
    val quiz = Color(0xFFFF5E1A) to Color(0xFFFFA24D)
    val tutor = Color(0xFFAF52DE) to Color(0xFF7D7AFF)
    val stats = Color(0xFF32ADE6) to Color(0xFF8BE8D4)
    val exam = Color(0xFF7D7AFF) to Color(0xFF32ADE6)

    /** Rotating colours for list icons. */
    val list = listOf(
        Color(0xFF0A84FF), Color(0xFFFF9F0A), Color(0xFF30D158), Color(0xFFBF5AF2),
        Color(0xFFFF453A), Color(0xFF64D2FF), Color(0xFFFF375F), Color(0xFF5E5CE6),
    )
}

@Composable
fun DansklyTheme(dark: Boolean = isSystemInDarkTheme(), accent: AccentColor = AccentColor.RED, content: @Composable () -> Unit) {
    val base = if (dark) DarkPalette else LightPalette
    val palette = base.copy(accent = Color(if (dark) accent.dark else accent.light), fill = Color(if (dark) accent.darkFill else accent.light))
    // Dialogs and menus sit on a plain card colour instead of Material's default lilac tint.
    val card = if (dark) Color(0xFF1B1C27) else Color.White
    val scheme = if (dark) {
        darkColorScheme(
            primary = palette.accent, background = palette.background, surface = palette.background, onSurface = palette.ink, onBackground = palette.ink,
            onSurfaceVariant = palette.muted, surfaceContainerLowest = card, surfaceContainerLow = card, surfaceContainer = card,
            surfaceContainerHigh = card, surfaceContainerHighest = card, surfaceTint = Color.Transparent,
        )
    } else {
        lightColorScheme(
            primary = palette.accent, background = palette.background, surface = palette.background, onSurface = palette.ink, onBackground = palette.ink,
            onSurfaceVariant = palette.muted, surfaceContainerLowest = card, surfaceContainerLow = card, surfaceContainer = card,
            surfaceContainerHigh = card, surfaceContainerHighest = card, surfaceTint = Color.Transparent,
        )
    }
    MaterialTheme(colorScheme = scheme) {
        CompositionLocalProvider(LocalPalette provides palette, content = content)
    }
}
