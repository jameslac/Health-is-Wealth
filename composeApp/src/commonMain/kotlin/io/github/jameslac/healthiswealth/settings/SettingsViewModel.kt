package io.github.jameslac.healthiswealth.settings

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.jameslac.healthiswealth.core.designsystem.theme.AppThemeMode
import io.github.jameslac.healthiswealth.core.designsystem.theme.HealthPalettePreset
import io.github.jameslac.healthiswealth.core.designsystem.theme.SurfacePalettePreset
import io.github.jameslac.healthiswealth.core.designsystem.theme.TodayLayoutPreset
import io.github.jameslac.healthiswealth.core.domain.demo.DemoVendorProfile
import io.github.jameslac.healthiswealth.core.domain.demo.FakeHealthRepository
import io.github.jameslac.healthiswealth.di.OnboardingSessionRepository
import io.github.jameslac.healthiswealth.di.OnboardingSessionState
import io.github.jameslac.healthiswealth.di.ThemeSettingsRepository
import io.github.jameslac.healthiswealth.di.ThemeUserSettings
import io.github.jameslac.healthiswealth.feature.dashboard.DashboardPreviewMode
import io.github.jameslac.healthiswealth.navigation.SettingsFlowRoute
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

private const val STOP_TIMEOUT_MILLIS = 5_000L

/**
 * Extensible menu entry descriptor for the grouped-inset Settings hub screen so future sections
 * (Connections, Encrypted Local Backup, Quick-Stat Customization, Privacy) can be added, renamed,
 * or reordered cleanly.
 */
@Immutable
data class SettingsMenuItem(
    val title: String,
    val subtitle: String = "",
    val trailingValue: String = "",
    val icon: ImageVector,
    val targetRoute: SettingsFlowRoute
)

@Immutable
data class SettingsUiState(
    val themeSettings: ThemeUserSettings = ThemeUserSettings(),
    val onboardingState: OnboardingSessionState = OnboardingSessionState(),
    val demoVendorProfile: DemoVendorProfile = DemoVendorProfile.GARMIN
)

/**
 * Multiplatform [ViewModel] scoped to Navigation 3 Settings entries via
 * `rememberViewModelStoreNavEntryDecorator`.
 */
class SettingsViewModel(
    private val themeSettingsRepository: ThemeSettingsRepository,
    private val onboardingSessionRepository: OnboardingSessionRepository,
    private val demoHealthRepository: FakeHealthRepository
) : ViewModel() {
    val uiState: StateFlow<SettingsUiState> = combine(
        themeSettingsRepository.settings,
        onboardingSessionRepository.state,
        demoHealthRepository.vendorProfile
    ) { theme, onboarding, vendorProfile ->
        SettingsUiState(
            themeSettings = theme,
            onboardingState = onboarding,
            demoVendorProfile = vendorProfile
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = SettingsUiState(
            themeSettings = themeSettingsRepository.settings.value,
            onboardingState = onboardingSessionRepository.state.value,
            demoVendorProfile = demoHealthRepository.vendorProfile.value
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

    fun onTodayLayoutPresetChange(preset: TodayLayoutPreset) {
        themeSettingsRepository.setTodayLayoutPreset(preset)
    }

    fun onDemoVendorProfileChange(profile: DemoVendorProfile) {
        demoHealthRepository.setVendorProfile(profile)
    }

    fun onDashboardPreviewModeChange(mode: DashboardPreviewMode) {
        onboardingSessionRepository.setDashboardPreviewMode(mode)
    }

    fun onResetToDemoData() {
        onboardingSessionRepository.chooseDemoData()
        onboardingSessionRepository.setDashboardPreviewMode(DashboardPreviewMode.Live)
    }
}
