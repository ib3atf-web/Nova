package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.domain.ThemePalette

@Immutable
data class NovaExtendedColors(
    val isDark: Boolean,
    val backgroundPrimary: Color,
    val backgroundSecondary: Color,
    val surface: Color,
    val elevatedSurface: Color,
    val activeSurface: Color,
    val purplePrimary: Color,
    val purpleDeep: Color,
    val purpleLight: Color,
    val lavender: Color,
    val glow: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textTertiary: Color,
    val textDisabled: Color,
    val borderPrimary: Color,
    val borderSecondary: Color,
    val success: Color,
    val warning: Color,
    val error: Color,
    val info: Color
)

@Immutable
data class NovaAccentColors(
    val orbPrimary: Color,
    val orbSecondary: Color,
    val orbTertiary: Color,
    val backgroundTop: Color,
    val backgroundBottom: Color,
    val glassSurface: Color,
    val glassBorder: Color,
    val buttonGradientStart: Color = NovaPurpleDeep,
    val buttonGradientEnd: Color = NovaPurplePrimary,
    val activeGlowBorder: Color = NovaPurplePrimary,
    val glassSpecularRim: Color = NovaDarkBorderPrimary,
    val glassInnerSheen: Color = NovaDarkBorderSecondary,
    val glassElevatedSurface: Color = NovaDarkElevated
)

val LocalNovaColors = staticCompositionLocalOf {
    NovaExtendedColors(
        isDark = true,
        backgroundPrimary = NovaDarkBgPrimary,
        backgroundSecondary = NovaDarkBgSecondary,
        surface = NovaDarkSurface,
        elevatedSurface = NovaDarkElevated,
        activeSurface = NovaDarkActive,
        purplePrimary = NovaPurplePrimary,
        purpleDeep = NovaPurpleDeep,
        purpleLight = NovaPurpleLight,
        lavender = NovaLavender,
        glow = NovaGlow,
        textPrimary = NovaDarkTextPrimary,
        textSecondary = NovaDarkTextSecondary,
        textTertiary = NovaDarkTextTertiary,
        textDisabled = NovaDarkTextDisabled,
        borderPrimary = NovaDarkBorderPrimary,
        borderSecondary = NovaDarkBorderSecondary,
        success = NovaSuccess,
        warning = NovaWarning,
        error = NovaError,
        info = NovaInfo
    )
}

val LocalNovaAccents = staticCompositionLocalOf {
    NovaAccentColors(
        orbPrimary = NovaPurplePrimary,
        orbSecondary = NovaPurpleDeep,
        orbTertiary = NovaPurpleLight,
        backgroundTop = NovaDarkBgPrimary,
        backgroundBottom = NovaDarkBgSecondary,
        glassSurface = NovaDarkSurface,
        glassBorder = NovaDarkBorderPrimary,
        buttonGradientStart = NovaPurpleDeep,
        buttonGradientEnd = NovaPurplePrimary,
        activeGlowBorder = NovaPurplePrimary,
        glassSpecularRim = NovaDarkBorderPrimary,
        glassInnerSheen = NovaDarkBorderSecondary,
        glassElevatedSurface = NovaDarkElevated
    )
}

private val NovaShapes = Shapes(
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(26.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

private fun buildColorSystem(
    palette: ThemePalette,
    darkMode: Boolean
): Triple<ColorScheme, NovaAccentColors, NovaExtendedColors> {
    return if (darkMode) {
        val primaryAccent = when (palette) {
            ThemePalette.COSMIC_VIOLET -> NovaPurplePrimary
            ThemePalette.MIDNIGHT_CYAN -> Color(0xFF38BDF8)
            ThemePalette.ROSE_NEBULA -> Color(0xFFE879F9)
            ThemePalette.OBSIDIAN_GOLD -> NovaPurpleLight
        }
        val deepAccent = when (palette) {
            ThemePalette.COSMIC_VIOLET -> NovaPurpleDeep
            ThemePalette.MIDNIGHT_CYAN -> Color(0xFF0284C7)
            ThemePalette.ROSE_NEBULA -> Color(0xFFBE185D)
            ThemePalette.OBSIDIAN_GOLD -> Color(0xFF5B21B6)
        }
        val scheme = darkColorScheme(
            primary = primaryAccent,
            onPrimary = NovaDarkTextPrimary,
            primaryContainer = NovaDarkActive,
            onPrimaryContainer = NovaDarkTextPrimary,
            secondary = NovaLavender,
            onSecondary = NovaDarkBgPrimary,
            secondaryContainer = NovaDarkElevated,
            onSecondaryContainer = NovaDarkTextSecondary,
            tertiary = NovaInfo,
            onTertiary = NovaDarkBgPrimary,
            background = NovaDarkBgPrimary,
            onBackground = NovaDarkTextPrimary,
            surface = NovaDarkSurface,
            onSurface = NovaDarkTextPrimary,
            surfaceVariant = NovaDarkElevated,
            onSurfaceVariant = NovaDarkTextSecondary,
            outline = NovaDarkBorderPrimary,
            outlineVariant = NovaDarkBorderSecondary,
            error = NovaError,
            onError = NovaDarkBgPrimary
        )
        val accents = NovaAccentColors(
            orbPrimary = primaryAccent,
            orbSecondary = deepAccent,
            orbTertiary = NovaGlow,
            backgroundTop = NovaDarkBgPrimary,
            backgroundBottom = NovaDarkBgSecondary,
            glassSurface = NovaDarkSurface,
            glassBorder = NovaDarkBorderPrimary,
            buttonGradientStart = deepAccent,
            buttonGradientEnd = primaryAccent,
            activeGlowBorder = primaryAccent,
            glassSpecularRim = NovaDarkBorderPrimary,
            glassInnerSheen = NovaDarkBorderSecondary,
            glassElevatedSurface = NovaDarkElevated
        )
        val extended = NovaExtendedColors(
            isDark = true,
            backgroundPrimary = NovaDarkBgPrimary,
            backgroundSecondary = NovaDarkBgSecondary,
            surface = NovaDarkSurface,
            elevatedSurface = NovaDarkElevated,
            activeSurface = NovaDarkActive,
            purplePrimary = primaryAccent,
            purpleDeep = deepAccent,
            purpleLight = NovaPurpleLight,
            lavender = NovaLavender,
            glow = NovaGlow,
            textPrimary = NovaDarkTextPrimary,
            textSecondary = NovaDarkTextSecondary,
            textTertiary = NovaDarkTextTertiary,
            textDisabled = NovaDarkTextDisabled,
            borderPrimary = NovaDarkBorderPrimary,
            borderSecondary = NovaDarkBorderSecondary,
            success = NovaSuccess,
            warning = NovaWarning,
            error = NovaError,
            info = NovaInfo
        )
        Triple(scheme, accents, extended)
    } else {
        val primaryAccent = when (palette) {
            ThemePalette.COSMIC_VIOLET -> NovaLightPurplePrimary
            ThemePalette.MIDNIGHT_CYAN -> Color(0xFF0284C7)
            ThemePalette.ROSE_NEBULA -> Color(0xFFDB2777)
            ThemePalette.OBSIDIAN_GOLD -> NovaLightPurpleDeep
        }
        val deepAccent = when (palette) {
            ThemePalette.COSMIC_VIOLET -> NovaLightPurpleDeep
            ThemePalette.MIDNIGHT_CYAN -> Color(0xFF0369A1)
            ThemePalette.ROSE_NEBULA -> Color(0xFFBE185D)
            ThemePalette.OBSIDIAN_GOLD -> Color(0xFF4C1D95)
        }
        val scheme = lightColorScheme(
            primary = primaryAccent,
            onPrimary = Color.White,
            primaryContainer = NovaLightActive,
            onPrimaryContainer = NovaLightTextPrimary,
            secondary = NovaLightPurpleLight,
            onSecondary = Color.White,
            secondaryContainer = NovaLightElevated,
            onSecondaryContainer = NovaLightTextSecondary,
            tertiary = Color(0xFF0284C7),
            onTertiary = Color.White,
            background = NovaLightBgPrimary,
            onBackground = NovaLightTextPrimary,
            surface = NovaLightSurface,
            onSurface = NovaLightTextPrimary,
            surfaceVariant = NovaLightElevated,
            onSurfaceVariant = NovaLightTextSecondary,
            outline = NovaLightBorderPrimary,
            outlineVariant = NovaLightBorderSecondary,
            error = Color(0xFFE11D48),
            onError = Color.White
        )
        val accents = NovaAccentColors(
            orbPrimary = primaryAccent,
            orbSecondary = deepAccent,
            orbTertiary = NovaLightPurpleLight,
            backgroundTop = NovaLightBgPrimary,
            backgroundBottom = NovaLightBgSecondary,
            glassSurface = NovaLightSurface,
            glassBorder = NovaLightBorderPrimary,
            buttonGradientStart = deepAccent,
            buttonGradientEnd = primaryAccent,
            activeGlowBorder = primaryAccent,
            glassSpecularRim = NovaLightBorderPrimary,
            glassInnerSheen = NovaLightBorderSecondary,
            glassElevatedSurface = NovaLightElevated
        )
        val extended = NovaExtendedColors(
            isDark = false,
            backgroundPrimary = NovaLightBgPrimary,
            backgroundSecondary = NovaLightBgSecondary,
            surface = NovaLightSurface,
            elevatedSurface = NovaLightElevated,
            activeSurface = NovaLightActive,
            purplePrimary = primaryAccent,
            purpleDeep = deepAccent,
            purpleLight = NovaLightPurpleLight,
            lavender = NovaLightLavender,
            glow = NovaLightLavender,
            textPrimary = NovaLightTextPrimary,
            textSecondary = NovaLightTextSecondary,
            textTertiary = NovaLightTextTertiary,
            textDisabled = NovaLightTextDisabled,
            borderPrimary = NovaLightBorderPrimary,
            borderSecondary = NovaLightBorderSecondary,
            success = Color(0xFF16A34A),
            warning = Color(0xFFD97706),
            error = Color(0xFFE11D48),
            info = Color(0xFF2563EB)
        )
        Triple(scheme, accents, extended)
    }
}

@Composable
fun NovaTheme(
    palette: ThemePalette = ThemePalette.COSMIC_VIOLET,
    darkMode: Boolean = true,
    content: @Composable () -> Unit
) {
    val (colorScheme, accents, extended) = buildColorSystem(palette, darkMode)
    CompositionLocalProvider(
        LocalNovaAccents provides accents,
        LocalNovaColors provides extended
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = NovaTypography,
            shapes = NovaShapes,
            content = content
        )
    }
}
