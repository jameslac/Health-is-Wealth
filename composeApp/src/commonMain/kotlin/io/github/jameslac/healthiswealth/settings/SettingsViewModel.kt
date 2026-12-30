package io.github.jameslac.healthiswealth.settings

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.jameslac.healthiswealth.core.designsystem.theme.AppThemeMode
import io.github.jameslac.healthiswealth.core.designsystem.theme.HealthPalettePreset
import io.github.jameslac.healthiswealth.core.designsystem.theme.SurfacePalettePreset
import io.github.jameslac.healthiswealth.di.OnboardingSessionRepository
import io.github.jameslac.healthiswealth.di.OnboardingSessionState
import io.github.jameslac.healthiswealth.di.ThemeSettingsRepository
import io.github.jameslac.healthiswealth.di.ThemeUserSettings
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

private const val STOP_TIMEOUT_MILLIS = 5_000L

@Immutable
data class SettingsUiState(
    val themeSettings: ThemeUserSettings = ThemeUserSettings(),
    val onboardingState: OnboardingSessionState = OnboardingSessionState()
)

/**
 * Multiplatform [ViewModel] scoped to the `SettingsRoute` Navigation 3 entry via
 * `rememberViewModelStoreNavEntryDecorator`.
 */
class SettingsViewModel(
    private val themeSettingsRepository: ThemeSettingsRepository,
    private val onboardingSessionRepository: OnboardingSessionRepository
) : ViewModel() {
    val uiState: StateFlow<SettingsUiState> = combine(
        themeSettingsRepository.settings,
        onboardingSessionRepository.state
    ) { theme, onboarding ->
        SettingsUiState(
            themeSettings = theme,
            onboardingState = onboarding
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = SettingsUiState(
            themeSettings = themeSettingsRepository.settings.value,
            onboardingState = onboardingSessionRepository.state.value
        )
    )

    fun onThemeModeChange(mode: AppThemeMode) {
        themeSettingsRepository.setThemeMode(mode)
    }

    fun onSurfacePresetChange(preset: SurfacePalettePreset) {
        themeSettingsRepository.setSurfacePreset(preset)
    }

    fun onHealthPalettePresetChange(preset: HealthPalettePreset) {
        themeSettingsRepository.setHealthPalettePreset(preset)
    }

    fun onResetToDemoData() {
        onboardingSessionRepository.chooseDemoData()
    }
}
