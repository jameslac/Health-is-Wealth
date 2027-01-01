package io.github.jameslac.healthiswealth.navigation

import androidx.compose.ui.graphics.vector.ImageVector
import io.github.jameslac.healthiswealth.core.designsystem.foundation.HealthIcons

/**
 * Primary top-level tab slots in the bottom `NavigationBar` (`< 600dp`) and leading
 * `NavigationRail` (`>= 600dp`).
 *
 * Settings lives in the persistent top utility bar (alongside customizable quick-stat badges) so
 * the 5-slot primary navigation budget stays dedicated to health & activity views ([Today],
 * [Trends], reserved [Coach] & [Challenges], and a Garmin Connect-inspired [More] catch-all hub).
 * Tab names and groupings are intentionally modular so they can evolve as workout, coach, and
 * challenge flows mature.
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
