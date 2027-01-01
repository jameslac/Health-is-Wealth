package io.github.jameslac.healthiswealth.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.jameslac.healthiswealth.core.designsystem.component.AdaptiveCardGrid
import io.github.jameslac.healthiswealth.core.designsystem.component.AdaptivePageContainer
import io.github.jameslac.healthiswealth.core.designsystem.component.StatusBadge
import io.github.jameslac.healthiswealth.core.designsystem.foundation.HealthIcons
import io.github.jameslac.healthiswealth.core.designsystem.foundation.HealthStatus
import io.github.jameslac.healthiswealth.core.designsystem.theme.HealthIsWealthTheme
import io.github.jameslac.healthiswealth.core.domain.AppBuildInfo
import io.github.jameslac.healthiswealth.di.AppContainer
import io.github.jameslac.healthiswealth.navigation.SettingsAboutRoute
import io.github.jameslac.healthiswealth.navigation.SettingsAppearanceRoute
import io.github.jameslac.healthiswealth.navigation.SettingsDataOnboardingRoute
import io.github.jameslac.healthiswealth.navigation.SettingsFlowRoute
import io.github.jameslac.healthiswealth.navigation.SettingsUpdatesRoute

/**
 * Stateful Navigation 3 route destination for `SettingsRoute` (Settings sub-menu index).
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
    val menuItems = buildSettingsMenuItems(
        uiState = uiState,
        buildInfo = appContainer.buildInfo,
        isAppUpdaterSupported = appContainer.appUpdater.isSupported
    )

    SettingsMenuScreen(
        buildInfo = appContainer.buildInfo,
        menuItems = menuItems,
        onSelectSubMenu = onSelectSubMenu,
        onBack = onCloseSettings,
        modifier = modifier
    )
}

internal fun buildSettingsMenuItems(
    uiState: SettingsUiState,
    buildInfo: AppBuildInfo,
    isAppUpdaterSupported: Boolean
): List<SettingsMenuItem> {
    val theme = uiState.themeSettings
    return buildList {
        add(
            SettingsMenuItem(
                title = "Appearance",
                subtitle = "${theme.themeMode.displayName} · " +
                    "${theme.surfacePreset.displayName} · " +
                    theme.healthPalettePreset.displayName,
                icon = HealthIcons.Palette,
                targetRoute = SettingsAppearanceRoute
            )
        )
        add(
            SettingsMenuItem(
                title = "Data & Onboarding",
                subtitle = "${uiState.onboardingState.entryMode.displayName} · First-run setup",
                icon = HealthIcons.Wearable,
                targetRoute = SettingsDataOnboardingRoute
            )
        )
        if (isAppUpdaterSupported) {
            add(
                SettingsMenuItem(
                    title = "Check for Updates",
                    subtitle = if (buildInfo.isDebug) {
                        "Stable releases & side-by-side PR preview builds"
                    } else {
                        "Signed in-place updates via GitHub Releases"
                    },
                    icon = HealthIcons.DownloadUpdate,
                    targetRoute = SettingsUpdatesRoute
                )
            )
        }
        add(
            SettingsMenuItem(
                title = "About",
                subtitle = "${buildInfo.formattedVersion} · ${buildInfo.buildType}",
                icon = HealthIcons.StatusNeutral,
                targetRoute = SettingsAboutRoute
            )
        )
    }
}

/**
 * Stateless Settings hub displaying focused sub-menu cards instead of one long scrolling page.
 */
@Composable
fun SettingsMenuScreen(
    buildInfo: AppBuildInfo,
    menuItems: List<SettingsMenuItem>,
    onSelectSubMenu: (SettingsFlowRoute) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    AdaptivePageContainer(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
    ) { widthClass ->
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            SettingsSubPageTopBar(
                title = "Settings",
                onBack = onBack,
                trailingBadge = {
                    StatusBadge(
                        status = if (buildInfo.isDebug) {
                            HealthStatus.Moderate
                        } else {
                            HealthStatus.Optimal
                        },
                        label = if (buildInfo.isDebug) "DEBUG PREVIEW" else "RELEASE"
                    )
                }
            )

            AdaptiveCardGrid(
                useTwoColumns = widthClass.useTwoColumnLayout,
                cards = menuItems.map { item ->
                    {
                        SettingsDirectoryRowCard(
                            title = item.title,
                            subtitle = item.subtitle,
                            icon = item.icon,
                            onClick = { onSelectSubMenu(item.targetRoute) }
                        )
                    }
                }
            )

            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}

@Composable
internal fun SettingsDirectoryRowCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(20.dp)
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Icon(
                imageVector = HealthIcons.ChevronRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
internal fun SettingsSubPageTopBar(title: String, onBack: () -> Unit, trailingBadge: (@Composable () -> Unit)? = null) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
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
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onBackground
            )
        }
        if (trailingBadge != null) {
            trailingBadge()
        }
    }
}

@Preview
@Composable
private fun SettingsMenuScreenPreview() {
    HealthIsWealthTheme {
        Surface {
            SettingsMenuScreen(
                buildInfo = AppBuildInfo(
                    appName = "Health is Wealth",
                    versionName = "0.1.0",
                    versionCode = 100,
                    buildType = "debug"
                ),
                menuItems = listOf(
                    SettingsMenuItem(
                        title = "Appearance",
                        subtitle = "System · Slate · Spectrum",
                        icon = HealthIcons.Palette,
                        targetRoute = SettingsAppearanceRoute
                    ),
                    SettingsMenuItem(
                        title = "Data & Onboarding",
                        subtitle = "Demo Data Mode · First-run setup",
                        icon = HealthIcons.Wearable,
                        targetRoute = SettingsDataOnboardingRoute
                    ),
                    SettingsMenuItem(
                        title = "Check for Updates",
                        subtitle = "Stable releases & side-by-side PR preview builds",
                        icon = HealthIcons.DownloadUpdate,
                        targetRoute = SettingsUpdatesRoute
                    ),
                    SettingsMenuItem(
                        title = "About",
                        subtitle = "0.1.0 (100) · debug",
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
