package io.github.jameslac.healthiswealth.core.designsystem.theme

import androidx.compose.runtime.Immutable

/**
 * Light/dark appearance mode preference exposed for Settings UI and root theme resolution.
 */
enum class AppThemeMode(val displayName: String, val description: String) {
    System(
        displayName = "System default",
        description = "Follows your device light or dark appearance"
    ),
    Light(
        displayName = "Light",
        description = "High-clarity daylight surfaces"
    ),
    Dark(
        displayName = "Dark",
        description = "Low-glare dark surfaces for morning and evening checks"
    )
}

/**
 * Theme Section 1 — Base surface and brand accent aesthetic.
 *
 * Kept orthogonal from [HealthPalettePreset] so users can independently choose card/canvas surfaces
 * and semantic health signal colors in Settings.
 */
enum class SurfacePalettePreset(val displayName: String, val description: String) {
    NeutralSlate(
        displayName = "Neutral Slate",
        description = "Crisp slate and charcoal surfaces with emerald brand accents so health signals pop"
    ),
    OledPerformance(
        displayName = "OLED Performance",
        description = "Deep near-black dark mode with high-contrast cards paired with crisp daylight surfaces"
    ),
    MintTinted(
        displayName = "Organic Mint",
        description = "Soft emerald-tinted Material 3 surfaces"
    )
}

/**
 * Theme Section 2 — Colorblind-safe semantic health signal palette.
 *
 * All presets are paired with non-color cues (icons, text labels, and stroke patterns) so color is
 * never the sole indicator of status or sleep stage.
 */
enum class HealthPalettePreset(val displayName: String, val description: String) {
    TealAmberCoral(
        displayName = "Teal · Amber · Coral",
        description = "Okabe-Ito-inspired status scale with Indigo, Violet, Sky, and Amber sleep stages"
    ),
    BlueGoldOrange(
        displayName = "Blue · Gold · Orange",
        description = "Strict red-free status scale reserving coral-rose exclusively for heart rate and vitals"
    )
}

/**
 * Active resolved configuration exposed via [HealthTheme.config].
 */
@Immutable
data class HealthThemeConfig(
    val surfacePreset: SurfacePalettePreset = SurfacePalettePreset.NeutralSlate,
    val healthPalettePreset: HealthPalettePreset = HealthPalettePreset.TealAmberCoral,
    val isDark: Boolean = false
)
