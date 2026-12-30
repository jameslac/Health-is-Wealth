package io.github.jameslac.healthiswealth.core.designsystem.foundation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.graphics.vector.ImageVector
import io.github.jameslac.healthiswealth.core.designsystem.theme.HealthSemanticColors
import io.github.jameslac.healthiswealth.core.designsystem.theme.HealthTheme
import io.github.jameslac.healthiswealth.core.designsystem.theme.HealthToneColors

/**
 * Non-color stroke/fill pattern cue paired with semantic health colors so line charts, timelines,
 * and badges remain distinguishable regardless of color vision deficiency.
 */
enum class StrokePatternCue {
    Solid,
    Dashed,
    Dotted,
    Hatched
}

/**
 * Semantic status level pairing a colorblind-safe [HealthToneColors] token set with mandatory
 * non-color cues ([icon], [defaultLabel], and [patternCue]).
 */
enum class HealthStatus(val defaultLabel: String, val patternCue: StrokePatternCue) {
    Optimal(defaultLabel = "Optimal", patternCue = StrokePatternCue.Solid),
    Moderate(defaultLabel = "Steady", patternCue = StrokePatternCue.Dashed),
    Attention(defaultLabel = "Attention", patternCue = StrokePatternCue.Dotted),
    Neutral(defaultLabel = "Baseline", patternCue = StrokePatternCue.Solid);

    val icon: ImageVector
        get() = when (this) {
            Optimal -> HealthIcons.StatusOptimal
            Moderate -> HealthIcons.StatusModerate
            Attention -> HealthIcons.StatusAttention
            Neutral -> HealthIcons.StatusNeutral
        }

    fun resolveColors(semanticColors: HealthSemanticColors): HealthToneColors = when (this) {
        Optimal -> semanticColors.statusOptimal
        Moderate -> semanticColors.statusModerate
        Attention -> semanticColors.statusAttention
        Neutral -> semanticColors.statusNeutral
    }
}

/**
 * High-level health domain categories pairing semantic accent/container tokens with a distinct icon.
 */
enum class HealthCategory(val displayName: String) {
    Recovery(displayName = "Recovery"),
    Load(displayName = "Load"),
    Sleep(displayName = "Sleep"),
    Vitals(displayName = "Vitals");

    val icon: ImageVector
        get() = when (this) {
            Recovery -> HealthIcons.Recovery
            Load -> HealthIcons.Load
            Sleep -> HealthIcons.Sleep
            Vitals -> HealthIcons.Vitals
        }

    fun resolveColors(semanticColors: HealthSemanticColors): HealthToneColors = when (this) {
        Recovery -> semanticColors.recovery
        Load -> semanticColors.load
        Sleep -> semanticColors.sleep
        Vitals -> semanticColors.vitals
    }
}

/**
 * Sleep stage classification pairing distinct hues/luminance steps with short codes and stroke cues
 * for accessible timelines and breakdowns.
 */
enum class SleepStageType(val displayName: String, val shortCode: String, val patternCue: StrokePatternCue) {
    Deep(displayName = "Deep", shortCode = "DP", patternCue = StrokePatternCue.Solid),
    Rem(displayName = "REM", shortCode = "RM", patternCue = StrokePatternCue.Dashed),
    Light(displayName = "Light", shortCode = "LT", patternCue = StrokePatternCue.Dotted),
    Awake(displayName = "Awake", shortCode = "AW", patternCue = StrokePatternCue.Hatched);

    fun resolveColors(semanticColors: HealthSemanticColors): HealthToneColors = when (this) {
        Deep -> semanticColors.sleepStages.deep
        Rem -> semanticColors.sleepStages.rem
        Light -> semanticColors.sleepStages.light
        Awake -> semanticColors.sleepStages.awake
    }
}

@Composable
@ReadOnlyComposable
fun HealthStatus.colors(): HealthToneColors = resolveColors(HealthTheme.colors)

@Composable
@ReadOnlyComposable
fun HealthCategory.colors(): HealthToneColors = resolveColors(HealthTheme.colors)

@Composable
@ReadOnlyComposable
fun SleepStageType.colors(): HealthToneColors = resolveColors(HealthTheme.colors)
