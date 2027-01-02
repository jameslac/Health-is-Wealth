package io.github.jameslac.healthiswealth.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.jameslac.healthiswealth.core.designsystem.component.AdaptivePageContainer
import io.github.jameslac.healthiswealth.core.designsystem.component.GroupedInsetNavRow
import io.github.jameslac.healthiswealth.core.designsystem.component.GroupedInsetSection
import io.github.jameslac.healthiswealth.core.designsystem.foundation.HealthIcons
import io.github.jameslac.healthiswealth.core.designsystem.theme.HealthIsWealthTheme
import io.github.jameslac.healthiswealth.core.domain.AppBuildInfo
import io.github.jameslac.healthiswealth.core.domain.demo.DemoVendorProfile
import io.github.jameslac.healthiswealth.di.AppContainer
import io.github.jameslac.healthiswealth.navigation.SettingsAboutRoute
import io.github.jameslac.healthiswealth.navigation.SettingsAppearanceRoute
import io.github.jameslac.healthiswealth.navigation.SettingsDataOnboardingRoute
import io.github.jameslac.healthiswealth.navigation.SettingsFlowRoute
import io.github.jameslac.healthiswealth.navigation.SettingsUpdatesRoute

/**
 * Stateful Navigation 3 route destination for `SettingsRoute` (grouped-inset Settings index).
 */
@Composable
fun SettingsRouteScreen(
    appContainer: AppContainer,
    onSelectSubMenu: (SettingsFlowRoute) -> Unit,
    onCloseSettings: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: SettingsViewModel = viewModel { appContainer.createSettingsViewModel() }
) {
    val uiState by viewModel.uiState.collectAsState()
    val preferencesGroup = buildPreferencesSettingsItems(uiState = uiState)
    val systemGroup = buildSystemSettingsItems(
        buildInfo = appContainer.buildInfo,
        isAppUpdaterSupported = appContainer.appUpdater.isSupported
    )

    SettingsMenuScreen(
        preferencesGroup = preferencesGroup,
        systemGroup = systemGroup,
        onSelectSubMenu = onSelectSubMenu,
        onBack = onCloseSettings,
        modifier = modifier
    )
}

internal fun buildSettingsMenuItems(
    uiState: SettingsUiState,
    buildInfo: AppBuildInfo,
    isAppUpdaterSupported: Boolean
): List<SettingsMenuItem> = buildPreferencesSettingsItems(uiState) +
    buildSystemSettingsItems(buildInfo = buildInfo, isAppUpdaterSupported = isAppUpdaterSupported)

private fun buildPreferencesSettingsItems(uiState: SettingsUiState): List<SettingsMenuItem> {
    val theme = uiState.themeSettings
    return listOf(
        SettingsMenuItem(
            title = "Appearance",
            subtitle = "${theme.themeMode.displayName} · ${theme.healthPalettePreset.displayName}",
            trailingValue = "${theme.todayLayoutPreset.displayName} · ${theme.surfacePreset.displayName}",
            icon = HealthIcons.Palette,
            targetRoute = SettingsAppearanceRoute
        ),
        SettingsMenuItem(
            title = "Data & Demo Feed",
            subtitle = "Factor availability scenarios & first-run onboarding",
            trailingValue = shortVendorLabel(uiState.demoVendorProfile),
            icon = HealthIcons.Wearable,
            targetRoute = SettingsDataOnboardingRoute
        )
    )
}

private fun buildSystemSettingsItems(buildInfo: AppBuildInfo, isAppUpdaterSupported: Boolean): List<SettingsMenuItem> =
    buildList {
        if (isAppUpdaterSupported) {
            add(
                SettingsMenuItem(
                    title = "Check for Updates",
                    subtitle = if (buildInfo.isDebug) {
                        "Stable releases & side-by-side PR preview builds"
                    } else {
                        "Signed in-place updates via GitHub Releases"
                    },
                    trailingValue = if (buildInfo.isDebug) "Preview" else "Stable",
                    icon = HealthIcons.DownloadUpdate,
                    targetRoute = SettingsUpdatesRoute
                )
            )
        }
        add(
            SettingsMenuItem(
                title = "About",
                subtitle = "Local-first architecture & build metadata",
                trailingValue = buildInfo.formattedVersion,
                icon = HealthIcons.StatusNeutral,
                targetRoute = SettingsAboutRoute
            )
        )
    }

/**
 * Stateless Settings hub organizing sub-menus into sleek grouped inset containers with
 * right-aligned active summaries and zero repetitive status-badge clutter.
 */
@Composable
fun SettingsMenuScreen(
    preferencesGroup: List<SettingsMenuItem>,
    systemGroup: List<SettingsMenuItem>,
    onSelectSubMenu: (SettingsFlowRoute) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    AdaptivePageContainer(
        verticalPadding = 20.dp,
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            SettingsSubPageTopBar(
                title = "Settings",
                onBack = onBack
            )

            if (preferencesGroup.isNotEmpty()) {
                GroupedInsetSection(title = "Preferences & Display") {
                    preferencesGroup.forEachIndexed { index, item ->
                        GroupedInsetNavRow(
                            title = item.title,
                            subtitle = item.subtitle.takeIf { it.isNotBlank() },
                            trailingValue = item.trailingValue.takeIf { it.isNotBlank() },
                            leadingIcon = item.icon,
                            showDivider = index < preferencesGroup.lastIndex,
                            onClick = { onSelectSubMenu(item.targetRoute) }
                        )
                    }
                }
            }

            if (systemGroup.isNotEmpty()) {
                GroupedInsetSection(
                    title = "App & Privacy",
                    footerText = "All biometric history and personal wearable keys remain strictly on-device."
                ) {
                    systemGroup.forEachIndexed { index, item ->
                        GroupedInsetNavRow(
                            title = item.title,
                            subtitle = item.subtitle.takeIf { it.isNotBlank() },
                            trailingValue = item.trailingValue.takeIf { it.isNotBlank() },
                            leadingIcon = item.icon,
                            showDivider = index < systemGroup.lastIndex,
                            onClick = { onSelectSubMenu(item.targetRoute) }
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}

@Composable
internal fun SettingsSubPageTopBar(title: String, onBack: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        IconButton(onClick = onBack) {
            Icon(
                imageVector = HealthIcons.ArrowBack,
                contentDescription = "Navigate back"
            )
        }
        Text(
            text = title,
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground
        )
    }
}

internal fun shortVendorLabel(profile: DemoVendorProfile): String = when (profile) {
    DemoVendorProfile.GARMIN -> "Garmin"
    DemoVendorProfile.POLAR -> "Polar"
    DemoVendorProfile.GOOGLE_HEALTH -> "Google Health"
    DemoVendorProfile.APPLE_HEALTH -> "Apple (Raw)"
    DemoVendorProfile.GARMIN_AND_APPLE_HEALTH_OVERLAP -> "2-Source Overlap"
}

@Preview
@Composable
private fun SettingsMenuScreenPreview() {
    HealthIsWealthTheme {
        Surface {
            SettingsMenuScreen(
                preferencesGroup = listOf(
                    SettingsMenuItem(
                        title = "Appearance",
                        subtitle = "System · Spectrum",
                        trailingValue = "Editorial · Slate",
                        icon = HealthIcons.Palette,
                        targetRoute = SettingsAppearanceRoute
                    ),
                    SettingsMenuItem(
                        title = "Data & Demo Feed",
                        subtitle = "Factor availability scenarios & first-run onboarding",
                        trailingValue = "Garmin",
                        icon = HealthIcons.Wearable,
                        targetRoute = SettingsDataOnboardingRoute
                    )
                ),
                systemGroup = listOf(
                    SettingsMenuItem(
                        title = "Check for Updates",
                        subtitle = "Stable releases & side-by-side PR preview builds",
                        trailingValue = "Preview",
                        icon = HealthIcons.DownloadUpdate,
                        targetRoute = SettingsUpdatesRoute
                    ),
                    SettingsMenuItem(
                        title = "About",
                        subtitle = "Local-first architecture & build metadata",
                        trailingValue = "v0.1.0",
                        icon = HealthIcons.StatusNeutral,
                        targetRoute = SettingsAboutRoute
                    )
                ),
                onSelectSubMenu = {},
                onBack = {}
            )
        }
    }
}
