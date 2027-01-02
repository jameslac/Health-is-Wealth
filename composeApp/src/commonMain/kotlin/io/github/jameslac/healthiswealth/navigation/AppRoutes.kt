package io.github.jameslac.healthiswealth.navigation

import androidx.navigation3.runtime.NavKey
import androidx.savedstate.serialization.SavedStateConfiguration
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.Serializable
import kotlinx.serialization.modules.SerializersModule
import kotlinx.serialization.modules.polymorphic
import kotlinx.serialization.modules.subclassesOfSealed

/**
 * Root sealed hierarchy of type-safe Navigation 3 destination keys for `:composeApp`.
 *
 * Registered via [subclassesOfSealed] inside [AppNavSavedStateConfiguration] so polymorphic
 * back-stack state saves and restores cleanly across both Android and non-JVM iOS targets
 * without reflection. As standalone `:feature:*` modules land, their sealed route hierarchies
 * can be aggregated into [AppRoutesSerializersModule] alongside [AppRoute].
 */
@Serializable
sealed interface AppRoute : NavKey

/**
 * Chromeless full-screen first-run entry flow ("Connect a Wearable" vs. "Explore Demo Data").
 */
@Serializable
data object OnboardingRoute : AppRoute

/**
 * Top-level Tab 1: Daily synthesis, vitals overview, and today's workouts.
 */
@Serializable
data object TodayRoute : AppRoute

/**
 * Top-level Tab 2: Rolling trends & workout history (tab role/naming kept flexible as workout and
 * trend views evolve).
 */
@Serializable
data object TrendsRoute : AppRoute

/**
 * Top-level Tab 3 (Reserved for Milestone 4 — `:feature:ai-coach`): Conversational AI Coach.
 */
@Serializable
data object CoachRoute : AppRoute

/**
 * Top-level Tab 4 (Reserved for Milestone 5 — `:feature:challenges`): Friend Challenges &
 * visual leaderboards.
 */
@Serializable
data object ChallengesRoute : AppRoute

/**
 * Top-level Tab 5: Garmin Connect-inspired catch-all directory for deeper sub-categories that do
 * not need a dedicated primary front-page tab.
 */
@Serializable
data object MoreRoute : AppRoute

/**
 * Sub-categories reachable from [MoreRoute]. Designed to expand or reorganize cleanly as new
 * integrations and health domains land.
 */
@Serializable
enum class MoreSectionId(val title: String, val subtitle: String) {
    WorkoutLog(
        title = "Workout Log",
        subtitle = "Recorded sessions, heart-rate zones, and activity breakdowns"
    ),
    VitalsCatalog(
        title = "All Vitals & Baselines",
        subtitle = "Complete Tier 1 biometrics and Tier 2 synthesized pillars"
    ),
    WearableConnections(
        title = "Wearable Connections",
        subtitle = "Garmin Personal API, Apple HealthKit, Polar & Health Connect (Milestones 2–3)"
    ),
    AthleteProfile(
        title = "Athlete Profile & Targets",
        subtitle = "Heart-rate zones, sleep need, and unit preferences (Milestone 2)"
    )
}

/**
 * Drill-down screen for an individual [MoreSectionId] inside the `More` tab's back stack.
 */
@Serializable
data class MoreSectionRoute(val sectionId: MoreSectionId) : AppRoute

/**
 * Marker interface for routes hosted inside the dedicated Settings navigation stack (opened from
 * the persistent top-bar Settings icon).
 */
@Serializable
sealed interface SettingsFlowRoute : AppRoute

/**
 * Settings root menu screen listing extensible sub-menus rather than one long scrolling page.
 */
@Serializable
data object SettingsRoute : SettingsFlowRoute

/**
 * Settings sub-menu: Light/dark mode, Surface Theme, and colorblind-safe Health Signal Palette.
 */
@Serializable
data object SettingsAppearanceRoute : SettingsFlowRoute

/**
 * Settings sub-menu: Active data source mode, first-run welcome screen access, and Milestone 2
 * local backup / wearable connection overview.
 */
@Serializable
data object SettingsDataOnboardingRoute : SettingsFlowRoute

/**
 * Settings sub-menu: Android GitHub Releases updater (`Stable` & `Preview (Open PRs)` channels).
 */
@Serializable
data object SettingsUpdatesRoute : SettingsFlowRoute

/**
 * Settings sub-menu: Installed build metadata and local-first privacy architecture details.
 */
@Serializable
data object SettingsAboutRoute : SettingsFlowRoute

/**
 * Drill-down route for inspecting an individual biometric or synthesized pillar across 7d/30d/90d.
 *
 * When [anchorDateIso] is provided (for example, when drilling down from a historical date on
 * `Today`), the detail screen anchors its headline snapshot and trailing range to that date; when
 * `null` (top-bar `TODAY` pills, `Trends`, or `More`), it anchors to `latestDate`.
 */
@Serializable
data class MetricDetailRoute(val metricId: String, val anchorDateIso: String? = null) : AppRoute

/**
 * Drill-down route for inspecting an individual workout / activity session.
 */
@Serializable
data class WorkoutDetailRoute(val workoutId: String) : AppRoute

/**
 * Multiplatform polymorphic [SerializersModule] covering all [AppRoute] destinations for iOS and
 * Android saved-state restoration.
 */
@OptIn(ExperimentalSerializationApi::class)
val AppRoutesSerializersModule: SerializersModule = SerializersModule {
    polymorphic(NavKey::class) {
        subclassesOfSealed<AppRoute>()
    }
}

/**
 * Shared [SavedStateConfiguration] passed to `rememberNavBackStack` across `:composeApp`.
 */
val AppNavSavedStateConfiguration: SavedStateConfiguration = SavedStateConfiguration {
    serializersModule = AppRoutesSerializersModule
}
