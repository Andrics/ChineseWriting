package io.github.andrics.chinesewriting.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.andrics.chinesewriting.settings.ThemeMode

// Ink on rice paper, with the red of a seal stamp and the green of jade.
private val LightColors = lightColorScheme(
    primary = Color(0xFFA63A2B),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFFFDAD3),
    onPrimaryContainer = Color(0xFF40100A),
    secondary = Color(0xFF3D6854),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFD2E8DA),
    onSecondaryContainer = Color(0xFF0C2A1D),
    tertiary = Color(0xFF7A5A14),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFF8E2B0),
    onTertiaryContainer = Color(0xFF281A00),
    error = Color(0xFFB3261E),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFF9DEDC),
    onErrorContainer = Color(0xFF410E0B),
    background = Color(0xFFFAF6EE),
    onBackground = Color(0xFF1F1B16),
    surface = Color(0xFFFAF6EE),
    onSurface = Color(0xFF1F1B16),
    surfaceVariant = Color(0xFFEBE3D6),
    onSurfaceVariant = Color(0xFF544C41),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFFFFCF6),
    surfaceContainer = Color(0xFFF4EEE3),
    surfaceContainerHigh = Color(0xFFEEE7DB),
    surfaceContainerHighest = Color(0xFFE8E0D3),
    outline = Color(0xFF857B6E),
    outlineVariant = Color(0xFFD8CEBF),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFFFFB4A5),
    onPrimary = Color(0xFF5F170D),
    primaryContainer = Color(0xFF822619),
    onPrimaryContainer = Color(0xFFFFDAD3),
    secondary = Color(0xFFA5D0B8),
    onSecondary = Color(0xFF0C3725),
    secondaryContainer = Color(0xFF264E3B),
    onSecondaryContainer = Color(0xFFD2E8DA),
    tertiary = Color(0xFFE6C46C),
    onTertiary = Color(0xFF402D00),
    tertiaryContainer = Color(0xFF5B4300),
    onTertiaryContainer = Color(0xFFF8E2B0),
    error = Color(0xFFF2B8B5),
    onError = Color(0xFF601410),
    errorContainer = Color(0xFF8C1D18),
    onErrorContainer = Color(0xFFF9DEDC),
    background = Color(0xFF151311),
    onBackground = Color(0xFFEBE3D9),
    surface = Color(0xFF151311),
    onSurface = Color(0xFFEBE3D9),
    surfaceVariant = Color(0xFF4C453C),
    onSurfaceVariant = Color(0xFFD0C5B7),
    surfaceContainerLowest = Color(0xFF0F0E0C),
    surfaceContainerLow = Color(0xFF1E1B18),
    surfaceContainer = Color(0xFF23201C),
    surfaceContainerHigh = Color(0xFF2D2925),
    surfaceContainerHighest = Color(0xFF38342F),
    outline = Color(0xFF998F82),
    outlineVariant = Color(0xFF4C453C),
)

/** Colors for writing that Material has no roles for. */
@Immutable
data class InkColors(
    val ink: Color,
    val ghost: Color,
    val outline: Color,
    val grid: Color,
    val hint: Color,
    val mistake: Color,
    val success: Color,
    val paper: Color,
)

val LocalInkColors = staticCompositionLocalOf<InkColors> { error("No theme") }

private val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp),
)

private val AppTypography = Typography().run {
    fun androidx.compose.ui.text.TextStyle.serif() = copy(fontFamily = FontFamily.Serif, fontWeight = FontWeight.SemiBold)
    copy(
        displaySmall = displaySmall.serif(),
        headlineLarge = headlineLarge.serif(),
        headlineMedium = headlineMedium.serif(),
        headlineSmall = headlineSmall.serif(),
        titleLarge = titleLarge.serif(),
        titleMedium = titleMedium.copy(fontWeight = FontWeight.SemiBold),
    )
}

@Composable
fun AppTheme(mode: ThemeMode = ThemeMode.System, dynamicColor: Boolean = false, content: @Composable () -> Unit) {
    val dark = when (mode) {
        ThemeMode.System -> isSystemInDarkTheme()
        ThemeMode.Light -> false
        ThemeMode.Dark -> true
    }
    val colors = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        dark -> DarkColors
        else -> LightColors
    }
    val ink = InkColors(
        ink = colors.onSurface,
        ghost = colors.surfaceContainerHighest,
        outline = colors.outline,
        grid = colors.primary.copy(alpha = if (dark) 0.28f else 0.24f),
        hint = colors.primary,
        mistake = colors.error,
        success = colors.secondary,
        paper = if (dark) colors.surfaceContainerLow else colors.surfaceContainerLowest,
    )
    CompositionLocalProvider(LocalInkColors provides ink) {
        MaterialTheme(colorScheme = colors, typography = AppTypography, shapes = AppShapes, content = content)
    }
}
