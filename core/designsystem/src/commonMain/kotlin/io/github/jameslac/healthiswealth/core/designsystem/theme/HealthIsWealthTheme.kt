package io.github.jameslac.healthiswealth.core.designsystem.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.unit.dp

internal val LocalHealthThemeConfig = staticCompositionLocalOf {
    HealthThemeConfig()
}

private val HealthShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

/**
 * Accessor for extended Health-is-Wealth design system tokens beyond Material 3's [MaterialTheme].
 */
object HealthTheme {
    val colors: HealthSemanticColors
        @Composable
        @ReadOnlyComposable
        get() = LocalHealthSemanticColors.current

    val numericTypography: HealthNumericTypography
        @Composable
        @ReadOnlyComposable
        get() = LocalHealthNumericTypography.current

    val config: HealthThemeConfig
        @Composable
        @ReadOnlyComposable
        get() = LocalHealthThemeConfig.current
}

/**
 * Root Compose Multiplatform theme for Health-is-Wealth.
 *
 * Supports two independent theme axes ready for user Settings customization:
 * 1. [surfacePreset] — Base surface & brand aesthetic ([SurfacePalettePreset]).
 * 2. [healthPalettePreset] — Colorblind-safe semantic health palette ([HealthPalettePreset]).
 */
@Composable
fun HealthIsWealthTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    surfacePreset: SurfacePalettePreset = SurfacePalettePreset.Slate,
    healthPalettePreset: HealthPalettePreset = HealthPalettePreset.Spectrum,
    todayLayoutPreset: TodayLayoutPreset = TodayLayoutPreset.Editorial,
    content: @Composable () -> Unit
) {
    val colorScheme = surfaceColorScheme(preset = surfacePreset, darkTheme = darkTheme)
    val semanticColors = healthSemanticColors(preset = healthPalettePreset, darkTheme = darkTheme)
    val themeConfig = HealthThemeConfig(
        surfacePreset = surfacePreset,
        healthPalettePreset = healthPalettePreset,
        todayLayoutPreset = todayLayoutPreset,
        isDark = darkTheme
    )

    CompositionLocalProvider(
        LocalHealthSemanticColors provides semanticColors,
        LocalHealthNumericTypography provides DefaultHealthNumericTypography,
        LocalHealthThemeConfig provides themeConfig
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = HealthTypography,
            shapes = HealthShapes,
            content = content
        )
    }
}

/**
 * Resolves an [AppThemeMode] setting against the OS dark-theme state.
 */
@Composable
@ReadOnlyComposable
fun AppThemeMode.isDarkTheme(): Boolean = when (this) {
    AppThemeMode.System -> isSystemInDarkTheme()
    AppThemeMode.Light -> false
    AppThemeMode.Dark -> true
}
