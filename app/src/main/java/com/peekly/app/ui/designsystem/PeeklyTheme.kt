package com.peekly.app.ui.designsystem

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import com.peekly.app.data.preferences.ThemePreference

@Immutable
data class PeeklyColors(
    val isDark: Boolean,
    val canvas: Color,
    val surface: Color,
    val surfaceSecondary: Color,
    val separator: Color,
    val labelPrimary: Color,
    val labelSecondary: Color,
    val labelTertiary: Color,
    val accentBlue: Color,
    val accentBlueContainer: Color,
    val accentBlueOnContainer: Color,
    val semanticGreen: Color,
    val semanticOrange: Color,
    val semanticOrangeContainer: Color,
    val semanticOrangeText: Color,
    val semanticRed: Color,
    val semanticRedContainer: Color,
    val semanticRedText: Color,
    val barGlass: Color
)

@Immutable
data class CategoryBlockPalette(
    val container: Color,
    val title: Color,
    val time: Color,
    val checkBorder: Color,
    val dot: Color
)

private val LightPeeklyColors = PeeklyColors(
    isDark = false,
    canvas = Color(0xFFF2F2F7),
    surface = Color(0xFFFFFFFF),
    surfaceSecondary = Color(0xFFF6F6FA),
    separator = Color(0xFFE5E5EA),
    labelPrimary = Color(0xFF000000),
    labelSecondary = Color(0xFF525257),
    labelTertiary = Color(0xFF5C5C62),
    accentBlue = Color(0xFF0062CC),
    accentBlueContainer = Color(0xFFE3F0FF),
    accentBlueOnContainer = Color(0xFF0052AD),
    semanticGreen = Color(0xFF34C759),
    semanticOrange = Color(0xFFFF9500),
    semanticOrangeContainer = Color(0xFFFFF2DE),
    semanticOrangeText = Color(0xFF8F4D00),
    semanticRed = Color(0xFFFF3B30),
    semanticRedContainer = Color(0xFFFDE8E7),
    semanticRedText = Color(0xFFA31B15),
    barGlass = Color(0xE8F9F9FB)
)

private val DarkPeeklyColors = PeeklyColors(
    isDark = true,
    canvas = Color(0xFF000000),
    surface = Color(0xFF1C1C1E),
    surfaceSecondary = Color(0xFF2C2C2E),
    separator = Color(0xFF2C2C2E),
    labelPrimary = Color(0xFFFFFFFF),
    labelSecondary = Color(0xFFAEAEB2),
    labelTertiary = Color(0xFFAEAEB2),
    accentBlue = Color(0xFF64B5FF),
    accentBlueContainer = Color(0xFF1A2F47),
    accentBlueOnContainer = Color(0xFF7CC2FF),
    semanticGreen = Color(0xFF30D158),
    semanticOrange = Color(0xFFFF9F0A),
    semanticOrangeContainer = Color(0xFF33240C),
    semanticOrangeText = Color(0xFFFFB340),
    semanticRed = Color(0xFFFF453A),
    semanticRedContainer = Color(0xFF381817),
    semanticRedText = Color(0xFFFF7B73),
    barGlass = Color(0xE81C1C1E)
)

val LocalPeeklyColors = staticCompositionLocalOf { LightPeeklyColors }

object PeeklyTheme {
    val colors: PeeklyColors
        @Composable
        @ReadOnlyComposable
        get() = LocalPeeklyColors.current
}

/**
 * Returns a calm, hue-matched, high-contrast palette for category-tinted blocks
 * with no left vertical stripe bars and no gray text on tinted surfaces.
 */
fun categoryBlockPalette(colorArgb: Long, isDark: Boolean): CategoryBlockPalette {
    val normalized = colorArgb and 0x00FFFFFFL
    return when (normalized) {
        // Academics — Indigo
        0x5856D6L -> if (isDark) {
            CategoryBlockPalette(
                container = Color(0xFF1E1D3B),
                title = Color(0xFFEDECFF),
                time = Color(0xFFB8B6FF),
                checkBorder = Color(0x6BB8B6FF),
                dot = Color(0xFF7B79F2)
            )
        } else {
            CategoryBlockPalette(
                container = Color(0xFFECECFA),
                title = Color(0xFF1F1D57),
                time = Color(0xFF3D3A94),
                checkBorder = Color(0x573D3A94),
                dot = Color(0xFF5856D6)
            )
        }
        // Extracurriculars / Orgs — Teal
        0x30B0C7L -> if (isDark) {
            CategoryBlockPalette(
                container = Color(0xFF132B30),
                title = Color(0xFFE2F8FC),
                time = Color(0xFF8FDCEB),
                checkBorder = Color(0x6B8FDCEB),
                dot = Color(0xFF40C8E0)
            )
        } else {
            CategoryBlockPalette(
                container = Color(0xFFE4F3F6),
                title = Color(0xFF0C3640),
                time = Color(0xFF1A5C6B),
                checkBorder = Color(0x571A5C6B),
                dot = Color(0xFF30B0C7)
            )
        }
        // Personal Dev — Green
        0x34C759L -> if (isDark) {
            CategoryBlockPalette(
                container = Color(0xFF132C1B),
                title = Color(0xFFE4FDE9),
                time = Color(0xFF8BE3A6),
                checkBorder = Color(0x6B8BE3A6),
                dot = Color(0xFF30D158)
            )
        } else {
            CategoryBlockPalette(
                container = Color(0xFFE5F6EB),
                title = Color(0xFF0F3B1D),
                time = Color(0xFF1C6131),
                checkBorder = Color(0x571C6131),
                dot = Color(0xFF34C759)
            )
        }
        // Hobbies — Pink
        0xFF2D55L -> if (isDark) {
            CategoryBlockPalette(
                container = Color(0xFF33141E),
                title = Color(0xFFFFE6EC),
                time = Color(0xFFFF9EB4),
                checkBorder = Color(0x6BFF9EB4),
                dot = Color(0xFFFF375F)
            )
        } else {
            CategoryBlockPalette(
                container = Color(0xFFFDECEF),
                title = Color(0xFF570F22),
                time = Color(0xFF8A1D3A),
                checkBorder = Color(0x578A1D3A),
                dot = Color(0xFFFF2D55)
            )
        }
        // Errands — Orange
        0xFF9500L -> if (isDark) {
            CategoryBlockPalette(
                container = Color(0xFF33240C),
                title = Color(0xFFFFF1DB),
                time = Color(0xFFFFC46B),
                checkBorder = Color(0x6BFFC46B),
                dot = Color(0xFFFF9F0A)
            )
        } else {
            CategoryBlockPalette(
                container = Color(0xFFFFF2DE),
                title = Color(0xFF542D00),
                time = Color(0xFF7A4400),
                checkBorder = Color(0x577A4400),
                dot = Color(0xFFFF9500)
            )
        }
        // Misc — Slate
        0x8E8E93L -> if (isDark) {
            CategoryBlockPalette(
                container = Color(0xFF242428),
                title = Color(0xFFF2F2F7),
                time = Color(0xFFC7C7CC),
                checkBorder = Color(0x6BC7C7CC),
                dot = Color(0xFF98989F)
            )
        } else {
            CategoryBlockPalette(
                container = Color(0xFFEAEAEF),
                title = Color(0xFF252529),
                time = Color(0xFF48484F),
                checkBorder = Color(0x5748484F),
                dot = Color(0xFF8E8E93)
            )
        }
        // Clean hue-matched fallback for custom user-added colors
        else -> {
            val base = Color(colorArgb)
            if (isDark) {
                val container = lerp(Color(0xFF141416), base, 0.20f)
                val title = lerp(base, Color.White, 0.85f)
                val time = lerp(base, Color.White, 0.60f)
                CategoryBlockPalette(
                    container = container,
                    title = title,
                    time = time,
                    checkBorder = time.copy(alpha = 0.42f),
                    dot = lerp(base, Color.White, 0.15f)
                )
            } else {
                val container = lerp(Color.White, base, 0.13f)
                val title = lerp(base, Color.Black, 0.64f)
                val time = lerp(base, Color.Black, 0.42f)
                CategoryBlockPalette(
                    container = container,
                    title = title,
                    time = time,
                    checkBorder = time.copy(alpha = 0.34f),
                    dot = base
                )
            }
        }
    }
}

@Composable
fun PeeklyTheme(
    themePreference: ThemePreference = ThemePreference.SYSTEM,
    content: @Composable () -> Unit
) {
    val isDark = when (themePreference) {
        ThemePreference.SYSTEM -> isSystemInDarkTheme()
        ThemePreference.LIGHT -> false
        ThemePreference.DARK -> true
    }

    val peeklyColors = if (isDark) DarkPeeklyColors else LightPeeklyColors

    val materialScheme = if (isDark) {
        darkColorScheme(
            primary = peeklyColors.accentBlue,
            onPrimary = Color(0xFF00244D),
            primaryContainer = peeklyColors.accentBlueContainer,
            onPrimaryContainer = peeklyColors.accentBlueOnContainer,
            background = peeklyColors.canvas,
            onBackground = peeklyColors.labelPrimary,
            surface = peeklyColors.surface,
            onSurface = peeklyColors.labelPrimary,
            surfaceVariant = peeklyColors.surfaceSecondary,
            onSurfaceVariant = peeklyColors.labelSecondary,
            outline = peeklyColors.separator,
            error = peeklyColors.semanticRed
        )
    } else {
        lightColorScheme(
            primary = peeklyColors.accentBlue,
            onPrimary = Color.White,
            primaryContainer = peeklyColors.accentBlueContainer,
            onPrimaryContainer = peeklyColors.accentBlueOnContainer,
            background = peeklyColors.canvas,
            onBackground = peeklyColors.labelPrimary,
            surface = peeklyColors.surface,
            onSurface = peeklyColors.labelPrimary,
            surfaceVariant = peeklyColors.surfaceSecondary,
            onSurfaceVariant = peeklyColors.labelSecondary,
            outline = peeklyColors.separator,
            error = peeklyColors.semanticRed
        )
    }

    CompositionLocalProvider(LocalPeeklyColors provides peeklyColors) {
        MaterialTheme(
            colorScheme = materialScheme,
            typography = PeeklyMaterialTypography,
            content = content
        )
    }
}
