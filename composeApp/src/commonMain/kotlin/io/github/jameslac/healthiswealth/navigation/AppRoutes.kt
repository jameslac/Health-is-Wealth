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
 * Top-level Tab 2: Multi-day trends overview and workout log.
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
 * Top-level Tab 5: Appearance & health palettes, wearable connections, local backup, build
 * metadata, and Android GitHub Releases app updates.
 */
@Serializable
data object SettingsRoute : AppRoute

/**
 * Drill-down route for inspecting an individual biometric or synthesized pillar across 7d/30d/90d.
 */
@Serializable
data class MetricDetailRoute(val metricId: String) : AppRoute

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
