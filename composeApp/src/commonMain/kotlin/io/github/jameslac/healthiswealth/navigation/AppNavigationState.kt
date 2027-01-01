package io.github.jameslac.healthiswealth.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.rememberDecoratedNavEntries
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow

/**
 * Multi-tab Navigation 3 state holder preserving independent per-destination [NavBackStack]s,
 * a dedicated [settingsStack] (opened from the persistent top-bar Settings action and supporting
 * nested sub-menus), chromeless full-screen [OnboardingRoute] presentation, and per-stack
 * `SaveableStateHolder` + `ViewModelStore` scopes across tab switches and foldable resize events.
 */
@Stable
class AppNavigationState(
    val startDestination: TopLevelDestination = TopLevelDestination.START_DESTINATION,
    private val selectedDestinationNameState: MutableState<String>,
    private val isSettingsActiveState: MutableState<Boolean>,
    private val isOnboardingActiveState: MutableState<Boolean>,
    val backStacks: Map<TopLevelDestination, NavBackStack<NavKey>>,
    val settingsStack: NavBackStack<NavKey>,
    val onboardingStack: NavBackStack<NavKey>
) {
    init {
        for (destination in TopLevelDestination.entries) {
            val stack = requireNotNull(backStacks[destination]) {
                "Missing back stack for top-level destination $destination"
            }
            require(stack.isNotEmpty()) {
                "Back stack for $destination must contain at least its root route"
            }
        }
        require(settingsStack.isNotEmpty()) {
            "Settings back stack must contain SettingsRoute"
        }
        require(onboardingStack.isNotEmpty()) {
            "Onboarding back stack must contain OnboardingRoute"
        }
    }

    var selectedDestination: TopLevelDestination
        get() = TopLevelDestination.entries.firstOrNull {
            it.name == selectedDestinationNameState.value
        } ?: startDestination
        internal set(value) {
            selectedDestinationNameState.value = value.name
        }

    var isSettingsActive: Boolean
        get() = isSettingsActiveState.value
        internal set(value) {
            isSettingsActiveState.value = value
        }

    var isOnboardingActive: Boolean
        get() = isOnboardingActiveState.value
        internal set(value) {
            isOnboardingActiveState.value = value
        }

    /**
     * `true` when bottom `NavigationBar` or leading `NavigationRail` chrome should be shown.
     * Hidden only during chromeless full-screen [OnboardingRoute].
     */
    val shouldShowNavigationChrome: Boolean
        get() = !isOnboardingActive

    /**
     * `true` when the persistent top Quick-Stats & Settings utility bar should be shown.
     * Hidden during chromeless onboarding and while already inside the Settings flow.
     */
    val shouldShowPersistentTopBar: Boolean
        get() = !isOnboardingActive && !isSettingsActive

    /**
     * Tab highlighted as selected in `NavigationBar` / `NavigationRail`, or `null` when viewing
     * the top-bar Settings flow so tapping any tab (including the previously active tab) returns
     * directly to that tab in a single tap.
     */
    val highlightedTabDestination: TopLevelDestination?
        get() = if (isSettingsActive || isOnboardingActive) null else selectedDestination

    val currentTabBackStack: NavBackStack<NavKey>
        get() = backStacks.getValue(selectedDestination)

    val currentRoute: NavKey
        get() = when {
            isOnboardingActive -> onboardingStack.last()
            isSettingsActive -> settingsStack.last()
            else -> currentTabBackStack.last()
        }

    /**
     * Whether an in-app back action can be handled before yielding system back to the host OS.
     */
    val canNavigateBack: Boolean
        get() = isOnboardingActive ||
            isSettingsActive ||
            currentTabBackStack.size > 1 ||
            selectedDestination != startDestination

    /**
     * Ordered list of top-level destinations whose entries are active in `NavDisplay`, following
     * the "exit through Today" pattern so pressing system back at the root of another tab returns
     * cleanly to [startDestination].
     */
    fun activeDestinationsInUse(): List<TopLevelDestination> = if (selectedDestination == startDestination) {
        listOf(startDestination)
    } else {
        listOf(startDestination, selectedDestination)
    }

    /**
     * Decorates every tab's back stack plus the Settings and Onboarding stacks with their own
     * `SaveableStateHolder` and `ViewModelStore` decorators so switching tabs, opening Settings
     * sub-menus, or folding/unfolding a device never discards scroll position or ViewModels.
     */
    @Composable
    fun toDecoratedEntries(entryProvider: (NavKey) -> NavEntry<NavKey>): List<NavEntry<NavKey>> {
        val decoratedByTab = buildMap {
            for (destination in TopLevelDestination.entries) {
                val stack = backStacks.getValue(destination)
                val decorators = listOf(
                    rememberSaveableStateHolderNavEntryDecorator<NavKey>(),
                    rememberViewModelStoreNavEntryDecorator<NavKey>()
                )
                put(
                    destination,
                    rememberDecoratedNavEntries(
                        backStack = stack,
                        entryDecorators = decorators,
                        entryProvider = entryProvider
                    )
                )
            }
        }
        val settingsDecorators = listOf(
            rememberSaveableStateHolderNavEntryDecorator<NavKey>(),
            rememberViewModelStoreNavEntryDecorator<NavKey>()
        )
        val decoratedSettings = rememberDecoratedNavEntries(
            backStack = settingsStack,
            entryDecorators = settingsDecorators,
            entryProvider = entryProvider
        )
        val onboardingDecorators = listOf(
            rememberSaveableStateHolderNavEntryDecorator<NavKey>(),
            rememberViewModelStoreNavEntryDecorator<NavKey>()
        )
        val decoratedOnboarding = rememberDecoratedNavEntries(
            backStack = onboardingStack,
            entryDecorators = onboardingDecorators,
            entryProvider = entryProvider
        )

        return buildList {
            for (destination in activeDestinationsInUse()) {
                addAll(decoratedByTab[destination].orEmpty())
            }
            if (isSettingsActive) {
                addAll(decoratedSettings)
            }
            if (isOnboardingActive) {
                addAll(decoratedOnboarding)
            }
        }
    }
}

/**
 * Remembers an [AppNavigationState] backed by multiplatform polymorphic serialization via
 * [AppNavSavedStateConfiguration] so per-tab back stacks and Settings sub-menus survive
 * configuration changes, foldable posture transitions, and process restoration on Android and iOS.
 */
@Composable
fun rememberAppNavigationState(
    startDestination: TopLevelDestination = TopLevelDestination.START_DESTINATION,
    startInOnboarding: Boolean = false
): AppNavigationState {
    val selectedDestinationName = rememberSaveable(startDestination) {
        mutableStateOf(startDestination.name)
    }
    val isSettingsActive = rememberSaveable {
        mutableStateOf(false)
    }
    val isOnboardingActive = rememberSaveable(startInOnboarding) {
        mutableStateOf(startInOnboarding)
    }
    val backStacks = buildMap {
        for (destination in TopLevelDestination.entries) {
            put(
                destination,
                rememberNavBackStack(AppNavSavedStateConfiguration, destination.rootRoute)
            )
        }
    }
    val settingsStack = rememberNavBackStack(AppNavSavedStateConfiguration, SettingsRoute)
    val onboardingStack = rememberNavBackStack(AppNavSavedStateConfiguration, OnboardingRoute)

    return remember(startDestination, backStacks, settingsStack, onboardingStack) {
        AppNavigationState(
            startDestination = startDestination,
            selectedDestinationNameState = selectedDestinationName,
            isSettingsActiveState = isSettingsActive,
            isOnboardingActiveState = isOnboardingActive,
            backStacks = backStacks,
            settingsStack = settingsStack,
            onboardingStack = onboardingStack
        )
    }
}

/**
 * Deterministic controller mutating [AppNavigationState] in response to tab selection, top-bar
 * Settings & sub-menu navigation, quick-stat drill-downs, onboarding entry/completion, and back
 * gestures.
 */
@Stable
class AppNavigator(val state: AppNavigationState) {
    private val _reselectEvents = MutableSharedFlow<TopLevelDestination>(extraBufferCapacity = 1)
    val reselectEvents: SharedFlow<TopLevelDestination> = _reselectEvents.asSharedFlow()

    /**
     * Switches to [destination] (exiting Settings or Onboarding if active), or when [destination]
     * is already the visible tab, pops any drill-down routes back to [destination]'s root (or
     * emits a reselect event if already at root).
     */
    fun selectTab(destination: TopLevelDestination) {
        val wasOverlayActive = state.isOnboardingActive || state.isSettingsActive
        state.isOnboardingActive = false
        if (state.isSettingsActive) {
            closeSettings()
        }

        if (!wasOverlayActive && destination == state.selectedDestination) {
            val stack = state.currentTabBackStack
            if (stack.size > 1) {
                popStackToRoot(stack)
            } else {
                _reselectEvents.tryEmit(destination)
            }
        } else {
            state.selectedDestination = destination
        }
    }

    /**
     * Opens the Settings root menu (or pops back to [SettingsRoute] if already inside a Settings
     * sub-menu).
     */
    fun openSettings() {
        state.isOnboardingActive = false
        if (state.settingsStack.isEmpty()) {
            state.settingsStack.add(SettingsRoute)
        } else {
            popStackToRoot(state.settingsStack)
        }
        state.isSettingsActive = true
    }

    /**
     * Navigates to any [AppRoute]:
     * - Opens chromeless onboarding for [OnboardingRoute]
     * - Opens Settings or pushes a Settings sub-menu for [SettingsFlowRoute]
     * - Switches tabs for top-level root routes
     * - Pushes onto the active tab's back stack for content drill-downs
     */
    fun navigate(route: AppRoute) {
        when (route) {
            OnboardingRoute -> openOnboarding()
            SettingsRoute -> openSettings()
            is SettingsFlowRoute -> {
                state.isOnboardingActive = false
                if (state.settingsStack.isEmpty()) {
                    state.settingsStack.add(SettingsRoute)
                }
                state.isSettingsActive = true
                if (state.settingsStack.lastOrNull() != route) {
                    state.settingsStack.add(route)
                }
            }
            else -> {
                val matchingTopLevel = TopLevelDestination.fromRoute(route)
                if (matchingTopLevel != null) {
                    selectTab(matchingTopLevel)
                } else {
                    state.isOnboardingActive = false
                    if (state.isSettingsActive) {
                        closeSettings()
                    }
                    val stack = state.currentTabBackStack
                    if (stack.lastOrNull() != route) {
                        stack.add(route)
                    }
                }
            }
        }
    }

    fun openOnboarding() {
        if (state.onboardingStack.isEmpty()) {
            state.onboardingStack.add(OnboardingRoute)
        }
        state.isOnboardingActive = true
    }

    fun completeOnboarding(targetDestination: TopLevelDestination = TopLevelDestination.START_DESTINATION) {
        state.isOnboardingActive = false
        if (state.isSettingsActive) {
            closeSettings()
        }
        state.selectedDestination = targetDestination
    }

    /**
     * Handles Up / Back navigation across Onboarding, Settings sub-menus, and per-tab stacks.
     */
    fun goBack(): Boolean {
        val currentStack = state.currentTabBackStack
        return when {
            state.isOnboardingActive -> {
                state.isOnboardingActive = false
                true
            }
            state.isSettingsActive -> {
                if (state.settingsStack.size > 1) {
                    state.settingsStack.removeAt(state.settingsStack.lastIndex)
                } else {
                    closeSettings()
                }
                true
            }
            currentStack.size > 1 -> {
                currentStack.removeAt(currentStack.lastIndex)
                true
            }
            state.selectedDestination != state.startDestination -> {
                state.selectedDestination = state.startDestination
                true
            }
            else -> false
        }
    }

    private fun closeSettings() {
        popStackToRoot(state.settingsStack)
        state.isSettingsActive = false
    }

    private fun popStackToRoot(stack: NavBackStack<NavKey>) {
        while (stack.size > 1) {
            stack.removeAt(stack.lastIndex)
        }
    }
}
