package io.github.jameslac.healthiswealth.core.designsystem.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/**
 * Paired semantic token group for a health domain or status level:
 * - [accent]: high-visibility stroke, sparkline, and leading icon tint (WCAG >= 3:1 against card surfaces).
 * - [container]: subtle tinted fill for badges, bands, and callouts.
 * - [onContainer]: high-contrast text/icon color rendered on top of [container] (WCAG >= 4.5:1).
 * - [outline]: subtle border stroke for badges and reference bands.
 */
@Immutable
data class HealthToneColors(val accent: Color, val container: Color, val onContainer: Color, val outline: Color)

/**
 * Semantic color tokens for overnight sleep stage breakdowns.
 * Separated by both hue and luminance steps and paired with [SleepStageType] non-color cues.
 */
@Immutable
data class SleepStageColors(
    val deep: HealthToneColors,
    val rem: HealthToneColors,
    val light: HealthToneColors,
    val awake: HealthToneColors
)

/**
 * Colorblind-safe semantic health token set provided through [HealthTheme.colors].
 */
@Immutable
data class HealthSemanticColors(
    val statusOptimal: HealthToneColors,
    val statusModerate: HealthToneColors,
    val statusAttention: HealthToneColors,
    val statusNeutral: HealthToneColors,
    val recovery: HealthToneColors,
    val load: HealthToneColors,
    val sleep: HealthToneColors,
    val vitals: HealthToneColors,
    val sleepStages: SleepStageColors
)

internal val LocalHealthSemanticColors = staticCompositionLocalOf {
    healthSemanticColors(preset = HealthPalettePreset.TealAmberCoral, darkTheme = false)
}

internal fun healthSemanticColors(preset: HealthPalettePreset, darkTheme: Boolean): HealthSemanticColors =
    when (preset) {
        HealthPalettePreset.TealAmberCoral ->
            if (darkTheme) tealAmberCoralDarkTokens else tealAmberCoralLightTokens
        HealthPalettePreset.BlueGoldOrange ->
            if (darkTheme) blueGoldOrangeDarkTokens else blueGoldOrangeLightTokens
    }

private val sharedSleepStagesLight = SleepStageColors(
    deep = HealthToneColors(
        accent = Color(0xFF2E3A8C),
        container = Color(0xFFE0E4FF),
        onContainer = Color(0xFF131B52),
        outline = Color(0xFF9AA6F2)
    ),
    rem = HealthToneColors(
        accent = Color(0xFF6E3CBC),
        container = Color(0xFFEDE2FF),
        onContainer = Color(0xFF2E115E),
        outline = Color(0xFFC2A3F7)
    ),
    light = HealthToneColors(
        accent = Color(0xFF006A94),
        container = Color(0xFFD6F1FF),
        onContainer = Color(0xFF00293D),
        outline = Color(0xFF7CCBF0)
    ),
    awake = HealthToneColors(
        accent = Color(0xFFA85500),
        container = Color(0xFFFFE8CE),
        onContainer = Color(0xFF472000),
        outline = Color(0xFFF2B372)
    )
)

private val sharedSleepStagesDark = SleepStageColors(
    deep = HealthToneColors(
        accent = Color(0xFF8EA0FF),
        container = Color(0xFF1D265E),
        onContainer = Color(0xFFE2E6FF),
        outline = Color(0xFF4E5DB3)
    ),
    rem = HealthToneColors(
        accent = Color(0xFFC8A2FF),
        container = Color(0xFF361D63),
        onContainer = Color(0xFFF0E3FF),
        outline = Color(0xFF7C54BF)
    ),
    light = HealthToneColors(
        accent = Color(0xFF5CD0FF),
        container = Color(0xFF0B374D),
        onContainer = Color(0xFFD8F3FF),
        outline = Color(0xFF2D7CA1)
    ),
    awake = HealthToneColors(
        accent = Color(0xFFFFB469),
        container = Color(0xFF4F2804),
        onContainer = Color(0xFFFFE7CE),
        outline = Color(0xFFA35D1C)
    )
)

private val neutralStatusLight = HealthToneColors(
    accent = Color(0xFF475467),
    container = Color(0xFFE8EDF3),
    onContainer = Color(0xFF1D2939),
    outline = Color(0xFFB5C0CE)
)

private val neutralStatusDark = HealthToneColors(
    accent = Color(0xFFB8C4D4),
    container = Color(0xFF232C38),
    onContainer = Color(0xFFE4EBF3),
    outline = Color(0xFF4D5B6E)
)

private val tealAmberCoralLightTokens = HealthSemanticColors(
    statusOptimal = HealthToneColors(
        accent = Color(0xFF006C5B),
        container = Color(0xFFD1F7EE),
        onContainer = Color(0xFF002B23),
        outline = Color(0xFF6CCFBE)
    ),
    statusModerate = HealthToneColors(
        accent = Color(0xFF945800),
        container = Color(0xFFFFECC8),
        onContainer = Color(0xFF3D2200),
        outline = Color(0xFFE8B054)
    ),
    statusAttention = HealthToneColors(
        accent = Color(0xFFBD3616),
        container = Color(0xFFFFE2DA),
        onContainer = Color(0xFF4D1103),
        outline = Color(0xFFF29B85)
    ),
    statusNeutral = neutralStatusLight,
    recovery = HealthToneColors(
        accent = Color(0xFF096B58),
        container = Color(0xFFD2F5EC),
        onContainer = Color(0xFF002920),
        outline = Color(0xFF71CEB9)
    ),
    load = HealthToneColors(
        accent = Color(0xFF175CD3),
        container = Color(0xFFDCE9FF),
        onContainer = Color(0xFF08255E),
        outline = Color(0xFF84ADFF)
    ),
    sleep = HealthToneColors(
        accent = Color(0xFF5338B8),
        container = Color(0xFFE7E1FF),
        onContainer = Color(0xFF211061),
        outline = Color(0xFFAEA0F5)
    ),
    vitals = HealthToneColors(
        accent = Color(0xFFB02265),
        container = Color(0xFFFFDFED),
        onContainer = Color(0xFF4A0726),
        outline = Color(0xFFF092BC)
    ),
    sleepStages = sharedSleepStagesLight
)

private val tealAmberCoralDarkTokens = HealthSemanticColors(
    statusOptimal = HealthToneColors(
        accent = Color(0xFF47DBC2),
        container = Color(0xFF063D34),
        onContainer = Color(0xFFCFF9F0),
        outline = Color(0xFF1E7D6D)
    ),
    statusModerate = HealthToneColors(
        accent = Color(0xFFF7BC48),
        container = Color(0xFF472C03),
        onContainer = Color(0xFFFFEBC4),
        outline = Color(0xFF996712)
    ),
    statusAttention = HealthToneColors(
        accent = Color(0xFFFF886B),
        container = Color(0xFF54190A),
        onContainer = Color(0xFFFFE0D9),
        outline = Color(0xFFA84228)
    ),
    statusNeutral = neutralStatusDark,
    recovery = HealthToneColors(
        accent = Color(0xFF55DBBF),
        container = Color(0xFF083D32),
        onContainer = Color(0xFFD1F9EF),
        outline = Color(0xFF217A68)
    ),
    load = HealthToneColors(
        accent = Color(0xFF78AEFF),
        container = Color(0xFF102E63),
        onContainer = Color(0xFFDEEBFF),
        outline = Color(0xFF396AC2)
    ),
    sleep = HealthToneColors(
        accent = Color(0xFFB39EFF),
        container = Color(0xFF291B63),
        onContainer = Color(0xFFEAE3FF),
        outline = Color(0xFF6650BD)
    ),
    vitals = HealthToneColors(
        accent = Color(0xFFFF82B8),
        container = Color(0xFF521131),
        onContainer = Color(0xFFFFDFEC),
        outline = Color(0xFFA6376B)
    ),
    sleepStages = sharedSleepStagesDark
)

private val blueGoldOrangeLightTokens = HealthSemanticColors(
    statusOptimal = HealthToneColors(
        accent = Color(0xFF0B61B5),
        container = Color(0xFFD9ECFF),
        onContainer = Color(0xFF04264D),
        outline = Color(0xFF7BB8F5)
    ),
    statusModerate = HealthToneColors(
        accent = Color(0xFF8A5E00),
        container = Color(0xFFFFEEBF),
        onContainer = Color(0xFF382400),
        outline = Color(0xFFE2B548)
    ),
    statusAttention = HealthToneColors(
        accent = Color(0xFFB04700),
        container = Color(0xFFFFE5D1),
        onContainer = Color(0xFF471A00),
        outline = Color(0xFFF0A26E)
    ),
    statusNeutral = neutralStatusLight,
    recovery = HealthToneColors(
        accent = Color(0xFF0B61B5),
        container = Color(0xFFD9ECFF),
        onContainer = Color(0xFF04264D),
        outline = Color(0xFF7BB8F5)
    ),
    load = HealthToneColors(
        accent = Color(0xFF006B78),
        container = Color(0xFFD0F4F9),
        onContainer = Color(0xFF002A30),
        outline = Color(0xFF6CCAD6)
    ),
    sleep = HealthToneColors(
        accent = Color(0xFF5638BA),
        container = Color(0xFFE8E1FF),
        onContainer = Color(0xFF221061),
        outline = Color(0xFFB1A0F5)
    ),
    vitals = HealthToneColors(
        accent = Color(0xFFBA2353),
        container = Color(0xFFFFDFE8),
        onContainer = Color(0xFF4D071E),
        outline = Color(0xFFF291AF)
    ),
    sleepStages = sharedSleepStagesLight
)

private val blueGoldOrangeDarkTokens = HealthSemanticColors(
    statusOptimal = HealthToneColors(
        accent = Color(0xFF6BB8FF),
        container = Color(0xFF0D335C),
        onContainer = Color(0xFFDBEEFF),
        outline = Color(0xFF2F6FB3)
    ),
    statusModerate = HealthToneColors(
        accent = Color(0xFFF5C64E),
        container = Color(0xFF453003),
        onContainer = Color(0xFFFFEEBF),
        outline = Color(0xFF946B11)
    ),
    statusAttention = HealthToneColors(
        accent = Color(0xFFFF9A4D),
        container = Color(0xFF4F2204),
        onContainer = Color(0xFFFFE5D0),
        outline = Color(0xFFA65217)
    ),
    statusNeutral = neutralStatusDark,
    recovery = HealthToneColors(
        accent = Color(0xFF6BB8FF),
        container = Color(0xFF0D335C),
        onContainer = Color(0xFFDBEEFF),
        outline = Color(0xFF2F6FB3)
    ),
    load = HealthToneColors(
        accent = Color(0xFF4AD6E6),
        container = Color(0xFF073B42),
        onContainer = Color(0xFFD2F7FC),
        outline = Color(0xFF1F7C87)
    ),
    sleep = HealthToneColors(
        accent = Color(0xFFB59EFF),
        container = Color(0xFF2A1B63),
        onContainer = Color(0xFFEAE3FF),
        outline = Color(0xFF6850BD)
    ),
    vitals = HealthToneColors(
        accent = Color(0xFFFF80A6),
        container = Color(0xFF541026),
        onContainer = Color(0xFFFFDFE8),
        outline = Color(0xFFA8365A)
    ),
    sleepStages = sharedSleepStagesDark
)
