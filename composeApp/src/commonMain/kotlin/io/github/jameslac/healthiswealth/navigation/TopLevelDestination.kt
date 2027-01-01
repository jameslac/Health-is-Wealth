package io.github.jameslac.healthiswealth.navigation

import androidx.compose.ui.graphics.vector.ImageVector
import io.github.jameslac.healthiswealth.core.designsystem.foundation.HealthIcons

/**
 * Primary top-level tab slots in the bottom `NavigationBar` (`< 600dp`) and leading
 * `NavigationRail` (`>= 600dp`).
 *
 * Designed around a **Customizable 5-Tab Bar ↔ `More` Catalog** model (inspired by Garmin Connect's
 * editable tab bar):
 * - **[Today]** anchors the leading slot and **[More]** anchors the trailing slot, while Settings
 *   lives in the persistent top utility bar (gear icon alongside customizable quick-stat badges).
 * - Up to **3 middle tab slots** (keeping total visible tabs between 3 and 5) are intended to be
 *   user-customizable, letting users promote any destination from the [More] directory (such as
 *   Workout Log, Trends/Baselines, AI Coach, Friend Challenges, Sleep, or Connections) directly
 *   into their primary bar/rail while keeping unpinned items accessible inside [More].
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
    More(
        label = "More",
        rootRoute = MoreRoute,
        isVisibleInShell = true
    );

    val icon: ImageVector
        get() = when (this) {
            Today -> HealthIcons.NavToday
            Trends -> HealthIcons.NavTrends
            Coach -> HealthIcons.NavCoach
            Challenges -> HealthIcons.NavChallenges
            More -> HealthIcons.NavMore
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
