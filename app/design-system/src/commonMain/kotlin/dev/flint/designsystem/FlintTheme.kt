package dev.flint.designsystem

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/**
 * OpenWork-inspired high-density dark palette:
 * subtle surface layering, 1px hairline borders, crisp syntax colors.
 */
@Immutable
data class FlintColors(
    val surface0: Color = Color(0xFF0B0C0E),      // Editor canvas background
    val surface1: Color = Color(0xFF111317),      // Top bar, sidebar, drawers, status bar
    val surface2: Color = Color(0xFF181B22),      // Active tab, hover, active row, palette
    val surface3: Color = Color(0xFF212630),      // Elevated button / keycap
    val hairline: Color = Color(0xFF232833),      // 1px structural border
    val textPrimary: Color = Color(0xFFE6E9EF),
    val textSecondary: Color = Color(0xFF9AA3B2),
    val textMuted: Color = Color(0xFF60697A),
    val accent: Color = Color(0xFF6E9BFF),
    val accentSoft: Color = Color(0x246E9BFF),
    val statusSuccess: Color = Color(0xFF3FB950),
    val statusWarning: Color = Color(0xFFD29922),
    val statusError: Color = Color(0xFFF85149),
    val syntaxKeyword: Color = Color(0xFFC792EA),
    val syntaxType: Color = Color(0xFF82AAFF),
    val syntaxFunction: Color = Color(0xFF7FDCFF),
    val syntaxString: Color = Color(0xFFA5D6A7),
    val syntaxNumber: Color = Color(0xFFF78C6C),
    val syntaxComment: Color = Color(0xFF636D83),
    val syntaxAnnotation: Color = Color(0xFFE5C07B),
)

val LocalFlintColors = staticCompositionLocalOf { FlintColors() }

object FlintTheme {
    val colors: FlintColors
        @Composable get() = LocalFlintColors.current
}

@Composable
fun FlintTheme(
    colors: FlintColors = FlintColors(),
    content: @Composable () -> Unit,
) {
    val materialScheme = darkColorScheme(
        background = colors.surface0,
        surface = colors.surface1,
        surfaceVariant = colors.surface2,
        primary = colors.accent,
        onBackground = colors.textPrimary,
        onSurface = colors.textPrimary,
        outline = colors.hairline,
    )

    CompositionLocalProvider(LocalFlintColors provides colors) {
        MaterialTheme(
            colorScheme = materialScheme,
            content = content,
        )
    }
}
