package io.github.jameslac.healthiswealth.di

import androidx.compose.runtime.Immutable
import io.github.jameslac.healthiswealth.core.designsystem.theme.AppThemeMode
import io.github.jameslac.healthiswealth.core.designsystem.theme.HealthPalettePreset
import io.github.jameslac.healthiswealth.core.designsystem.theme.SurfacePalettePreset
import io.github.jameslac.healthiswealth.core.designsystem.theme.TodayLayoutPreset
import io.github.jameslac.healthiswealth.core.domain.AppBuildInfo
import io.github.jameslac.healthiswealth.core.domain.demo.FakeHealthRepository
import io.github.jameslac.healthiswealth.core.domain.repository.HealthRepository
import io.github.jameslac.healthiswealth.feature.dashboard.DashboardPreviewMode
import io.github.jameslac.healthiswealth.settings.SettingsViewModel
import io.github.jameslac.healthiswealth.update.AppUpdater
import io.github.jameslac.healthiswealth.update.UnsupportedAppUpdater
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * Snapshot of user-selected appearance, Today layout style, and semantic health palette preferences.
 */
@Immutable
data class ThemeUserSettings(
    val themeMode: AppThemeMode = AppThemeMode.System,
    val surfacePreset: SurfacePalettePreset = SurfacePalettePreset.Slate,
    val healthPalettePreset: HealthPalettePreset = HealthPalettePreset.Spectrum,
    val todayLayoutPreset: TodayLayoutPreset = TodayLayoutPreset.Chrono
)

/**
 * Repository contract for observing and updating theme preferences across the app shell and
 * Settings. Backed in-memory during Milestone 1 and swapped to local persistence in Milestone 2.
 */
interface ThemeSettingsRepository {
    val settings: StateFlow<ThemeUserSettings>

    fun setThemeMode(mode: AppThemeMode)

    fun setSurfacePreset(preset: SurfacePalettePreset)

    fun setHealthPalettePreset(preset: HealthPalettePreset)

    fun setTodayLayoutPreset(preset: TodayLayoutPreset)
}

class InMemoryThemeSettingsRepository(initialSettings: ThemeUserSettings = ThemeUserSettings()) :
    ThemeSettingsRepository {
    private val _settings = MutableStateFlow(initialSettings)
    override val settings: StateFlow<ThemeUserSettings> = _settings.asStateFlow()

    override fun setThemeMode(mode: AppThemeMode) {
        _settings.update { it.copy(themeMode = mode) }
    }

    override fun setSurfacePreset(preset: SurfacePalettePreset) {
        _settings.update { it.copy(surfacePreset = preset) }
    }

    override fun setHealthPalettePreset(preset: HealthPalettePreset) {
        _settings.update { it.copy(healthPalettePreset = preset) }
    }

    override fun setTodayLayoutPreset(preset: TodayLayoutPreset) {
        _settings.update { it.copy(todayLayoutPreset = preset) }
    }
}

/**
 * Active data-source mode chosen from the first-run welcome flow or Settings.
 */
enum class DataEntryMode(val displayName: String, val badgeLabel: String, val summaryText: String) {
    DemoData(
        displayName = "Demo Data Mode",
        badgeLabel = "DEMO DATA MODE",
        summaryText = "Exploring synthetic local sample data — zero personal records or network calls."
    ),
    WearablePreview(
        displayName = "Wearable Setup Preview",
        badgeLabel = "WEARABLE SETUP PREVIEW",
        summaryText = "Garmin Personal API & encrypted SecretStore setup land in Milestones 2–3; " +
            "showing synthetic sample metrics meanwhile."
    )
}

@Immutable
data class OnboardingSessionState(
    val entryMode: DataEntryMode = DataEntryMode.DemoData,
    val hasCompletedWelcomeInSession: Boolean = false,
    val dashboardPreviewMode: DashboardPreviewMode = DashboardPreviewMode.Live
)

interface OnboardingSessionRepository {
    val state: StateFlow<OnboardingSessionState>

    fun chooseDemoData()

    fun chooseConnectWearablePreview()

    fun setDashboardPreviewMode(mode: DashboardPreviewMode)
}

class InMemoryOnboardingSessionRepository(initialState: OnboardingSessionState = OnboardingSessionState()) :
    OnboardingSessionRepository {
    private val _state = MutableStateFlow(initialState)
    override val state: StateFlow<OnboardingSessionState> = _state.asStateFlow()

    override fun chooseDemoData() {
        _state.update {
            it.copy(
                entryMode = DataEntryMode.DemoData,
                hasCompletedWelcomeInSession = true
            )
        }
    }

    override fun chooseConnectWearablePreview() {
        _state.update {
            it.copy(
                entryMode = DataEntryMode.WearablePreview,
                hasCompletedWelcomeInSession = true
            )
        }
    }

    override fun setDashboardPreviewMode(mode: DashboardPreviewMode) {
        _state.update { it.copy(dashboardPreviewMode = mode) }
    }
}

/**
 * Lightweight manual Dependency Injection graph in `commonMain`.
 *
 * Centralizes shared repositories, build metadata, and platform services without reflection or
 * code-gen overhead while keeping clean seams for Milestone 2–5 repositories (or a future DI
 * framework migration if the graph outgrows manual wiring).
 */
interface AppContainer {
    val buildInfo: AppBuildInfo
    val applicationId: String
    val appUpdater: AppUpdater
    val healthRepository: HealthRepository
    val demoHealthRepository: FakeHealthRepository
    val themeSettingsRepository: ThemeSettingsRepository
    val onboardingSessionRepository: OnboardingSessionRepository

    fun createSettingsViewModel(): SettingsViewModel
}

class DefaultAppContainer(
    override val buildInfo: AppBuildInfo,
    override val applicationId: String,
    override val appUpdater: AppUpdater = UnsupportedAppUpdater,
    override val demoHealthRepository: FakeHealthRepository = FakeHealthRepository(
        historyDays = FakeHealthRepository.EXTENDED_HISTORY_DAYS
    ),
    override val healthRepository: HealthRepository = demoHealthRepository,
    override val themeSettingsRepository: ThemeSettingsRepository = InMemoryThemeSettingsRepository(),
    override val onboardingSessionRepository: OnboardingSessionRepository =
        InMemoryOnboardingSessionRepository()
) : AppContainer {
    override fun createSettingsViewModel(): SettingsViewModel = SettingsViewModel(
        themeSettingsRepository = themeSettingsRepository,
        onboardingSessionRepository = onboardingSessionRepository,
        demoHealthRepository = demoHealthRepository
    )
}
