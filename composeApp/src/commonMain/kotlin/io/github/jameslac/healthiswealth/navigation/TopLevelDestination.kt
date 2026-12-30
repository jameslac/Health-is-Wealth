package io.github.jameslac.healthiswealth.navigation

import androidx.compose.ui.graphics.vector.ImageVector
import io.github.jameslac.healthiswealth.core.designsystem.foundation.HealthIcons

/**
 * Canonical 5-tab top-level navigation architecture across Milestone 1–5.
 *
 * Milestone 4 ([Coach]) and Milestone 5 ([Challenges]) slots are reserved upfront in the route
 * and back-stack contracts so future feature modules plug in without restructuring navigation,
 * while [visibleDestinations] exposes only active destinations in the Milestone 1 bar and rail.
 */
enum class TopLevelDestination(
    val label: String,
    val rootRoute: AppRoute,
    val isVisibleInShell: Boolean,
    val plannedMilestone: String? = null
) {
    Today(
        label = "Today",
        rootRoute = TodayRoute,
        isVisibleInShell = true
    ),
    Trends(
        label = "Trends",
        rootRoute = TrendsRoute,
        isVisibleInShell = true
    ),
    Coach(
        label = "Coach",
        rootRoute = CoachRoute,
        isVisibleInShell = false,
        plannedMilestone = "Milestone 4"
    ),
    Challenges(
        label = "Challenges",
        rootRoute = ChallengesRoute,
        isVisibleInShell = false,
        plannedMilestone = "Milestone 5"
    ),
    Settings(
        label = "Settings",
        rootRoute = SettingsRoute,
        isVisibleInShell = true
    );

    val icon: ImageVector
        get() = when (this) {
            Today -> HealthIcons.NavToday
            Trends -> HealthIcons.NavTrends
            Coach -> HealthIcons.NavCoach
            Challenges -> HealthIcons.NavChallenges
            Settings -> HealthIcons.NavSettings
        }

    companion object {
        val START_DESTINATION: TopLevelDestination = Today

        /**
         * Destinations rendered in the bottom `NavigationBar` (`< 600dp`) and leading
         * `NavigationRail` (`>= 600dp`).
         */
        val visibleDestinations: List<TopLevelDestination> =
            entries.filter { it.isVisibleInShell }

        fun fromRoute(route: AppRoute): TopLevelDestination? = entries.firstOrNull { it.rootRoute == route }
    }
}
