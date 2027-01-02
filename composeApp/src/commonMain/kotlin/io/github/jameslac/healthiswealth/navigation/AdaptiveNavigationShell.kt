package io.github.jameslac.healthiswealth.navigation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.ui.NavDisplay
import io.github.jameslac.healthiswealth.core.designsystem.component.HealthWindowWidthClass

/**
 * Adaptive foldable & tablet shell switching automatically between:
 * - Bottom [NavigationBar] on compact/folded displays (`< 600.dp`)
 * - Leading [NavigationRail] on unfolded foldables and tablets (`>= 600.dp`, via
 *   [HealthWindowWidthClass.useNavigationRail])
 *
 * Also docks [PersistentQuickStatsTopBar] (pinned quick-stat badges + top-right Settings icon)
 * across tab screens while keeping a **single stable [NavDisplay] call site** in the composition
 * tree so back stacks, scroll positions, and entry-scoped ViewModels survive fold/unfold transitions.
 */
@Composable
fun AdaptiveNavigationShell(
    navigationState: AppNavigationState,
    navigator: AppNavigator,
    quickStats: List<QuickStatBadgeItem>,
    entryProvider: (NavKey) -> NavEntry<NavKey>,
    modifier: Modifier = Modifier,
    isViewingPastDate: Boolean = false,
    onJumpToToday: (() -> Unit)? = null,
    destinations: List<TopLevelDestination> = TopLevelDestination.visibleDestinations
) {
    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val widthClass = HealthWindowWidthClass.fromWidth(maxWidth)
        val useNavigationRail = widthClass.useNavigationRail
        val showChrome = navigationState.shouldShowNavigationChrome
        val highlightedDestination = navigationState.highlightedTabDestination

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = MaterialTheme.colorScheme.background,
            bottomBar = {
                if (showChrome && !useNavigationRail) {
                    HealthBottomNavigationBar(
                        destinations = destinations,
                        selectedDestination = highlightedDestination,
                        onSelectDestination = navigator::selectTab
                    )
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (showChrome && useNavigationRail) {
                    HealthSideNavigationRail(
                        destinations = destinations,
                        selectedDestination = highlightedDestination,
                        onSelectDestination = navigator::selectTab
                    )
                    VerticalDivider(
                        thickness = 1.dp,
                        color = MaterialTheme.colorScheme.outlineVariant
                    )
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxSize()
                ) {
                    if (navigationState.shouldShowPersistentTopBar) {
                        PersistentQuickStatsTopBar(
                            quickStats = quickStats,
                            onQuickStatClick = { metricId ->
                                navigator.navigate(MetricDetailRoute(metricId = metricId))
                            },
                            onOpenSettings = navigator::openSettings,
                            isViewingPastDate = isViewingPastDate,
                            onJumpToToday = onJumpToToday
                        )
                    }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxSize()
                    ) {
                        NavDisplay(
                            entries = navigationState.toDecoratedEntries(entryProvider),
                            onBack = { navigator.goBack() },
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HealthBottomNavigationBar(
    destinations: List<TopLevelDestination>,
    selectedDestination: TopLevelDestination?,
    onSelectDestination: (TopLevelDestination) -> Unit
) {
    NavigationBar(
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        for (destination in destinations) {
            val isSelected = destination == selectedDestination
            NavigationBarItem(
                selected = isSelected,
                onClick = { onSelectDestination(destination) },
                icon = {
                    Icon(
                        imageVector = destination.icon,
                        contentDescription = destination.label
                    )
                },
                label = {
                    Text(text = destination.label)
                }
            )
        }
    }
}

@Composable
private fun HealthSideNavigationRail(
    destinations: List<TopLevelDestination>,
    selectedDestination: TopLevelDestination?,
    onSelectDestination: (TopLevelDestination) -> Unit
) {
    NavigationRail(
        modifier = Modifier.fillMaxHeight(),
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        windowInsets = WindowInsets(0, 0, 0, 0)
    ) {
        Spacer(modifier = Modifier.weight(1f))
        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            for (destination in destinations) {
                val isSelected = destination == selectedDestination
                NavigationRailItem(
                    selected = isSelected,
                    onClick = { onSelectDestination(destination) },
                    icon = {
                        Icon(
                            imageVector = destination.icon,
                            contentDescription = destination.label
                        )
                    },
                    label = {
                        Text(text = destination.label)
                    }
                )
            }
        }
        Spacer(modifier = Modifier.weight(1f))
    }
}
