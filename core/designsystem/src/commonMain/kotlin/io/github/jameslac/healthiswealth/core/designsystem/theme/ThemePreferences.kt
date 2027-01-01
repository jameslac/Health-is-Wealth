package io.github.jameslac.healthiswealth.core.designsystem.theme

import androidx.compose.runtime.Immutable

/**
 * Light/dark appearance mode preference exposed for Settings UI and root theme resolution.
 */
enum class AppThemeMode(val displayName: String, val helpText: String) {
    System(
        displayName = "System",
        helpText = "Automatically matches your device light or dark appearance."
    ),
    Light(
        displayName = "Light",
        helpText = "Bright, high-clarity surfaces for daytime readability."
    ),
    Dark(
        displayName = "Dark",
        helpText = "Low-glare dark surfaces for morning and evening checks."
    )
}

/**
 * Theme Section 1 — Base surface and brand accent theme.
 *
 * Kept orthogonal from [HealthPalettePreset] so users can independently choose card/canvas surfaces
 * and semantic health signal colors in Settings. Each preset carries [helpText] explaining its
 * visual character or display benefit (e.g., OLED battery/contrast optimization).
 */
enum class SurfacePalettePreset(val displayName: String, val helpText: String) {
    Slate(
        displayName = "Slate",
        helpText = "Crisp neutral slate and charcoal surfaces with emerald accents " +
            "so multi-color health metrics stand out."
    ),
    Midnight(
        displayName = "Midnight",
        helpText = "True near-black dark mode with high-contrast card borders—ideal " +
            "for OLED screens and low-light battery savings."
    ),
    Sage(
        displayName = "Sage",
        helpText = "Soft botanical mint-tinted surfaces for a calmer, warmer Material look."
    )
}

/**
 * Theme Section 2 — Colorblind-safe semantic health signal palette.
 *
 * All presets are paired with non-color cues (icons, text labels, and stroke patterns) so color is
 * never the sole indicator of status or sleep stage.
 */
enum class HealthPalettePreset(val displayName: String, val helpText: String) {
    Spectrum(
        displayName = "Spectrum",
        helpText = "Colorblind-safe teal, amber, and coral status hues paired with " +
            "indigo-to-amber sleep stage steps."
    ),
    Horizon(
        displayName = "Horizon",
        helpText = "Red-free blue, gold, and warm orange status scale—reserves rose " +
            "tones strictly for heart rate and vitals."
    )
}

/**
 * Theme Section 3 — Selectable visual layout preset for the `Today` dashboard.
 *
 * Scoped specifically to `Today`'s Hero synthesis and vital micro-visual presentation while inner
 * drill-downs, `Trends`, `More`, and `Settings` share a unified grouped-inset & segmented-pill aesthetic.
 */
enum class TodayLayoutPreset(val displayName: String, val helpText: String) {
    Editorial(
        displayName = "Editorial",
        helpText = "Unboxed focal Recovery arc paired with horizontal Sleep & Load meters, " +
            "7-day trailing mini-sparkbars, and clean hairline rules."
    ),
    Chrono(
        displayName = "Chrono",
        helpText = "Precision triple open radial dials, horizontal 7-day baseline range pins, " +
            "and recessed hairline instrument panels."
    ),
    Bento(
        displayName = "Bento",
        helpText = "High-density 3-up Bento pillar tiles, borderless tonal telemetry blocks, " +
            "and 4-up secondary vital micro-chips."
    )
}

/**
 * Active resolved configuration exposed via [HealthTheme.config].
 */
@Immutable
data class HealthThemeConfig(
    val surfacePreset: SurfacePalettePreset = SurfacePalettePreset.Slate,
    val healthPalettePreset: HealthPalettePreset = HealthPalettePreset.Spectrum,
    val todayLayoutPreset: TodayLayoutPreset = TodayLayoutPreset.Editorial,
    val isDark: Boolean = false
)
