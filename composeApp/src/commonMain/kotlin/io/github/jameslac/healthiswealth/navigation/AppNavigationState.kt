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
 * Multi-tab Navigation 3 state holder preserving independent per-destination [NavBackStack]
 * back stacks, chromeless full-screen [OnboardingRoute] presentation, and per-tab
 * `SaveableStateHolder` + `ViewModelStore` scopes across tab switches and foldable resize events.
 */
@Stable
class AppNavigationState(
    val startDestination: TopLevelDestination = TopLevelDestination.START_DESTINATION,
    private val selectedDestinationNameState: MutableState<String>,
    private val isOnboardingActiveState: MutableState<Boolean>,
    val backStacks: Map<TopLevelDestination, NavBackStack<NavKey>>,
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

    var isOnboardingActive: Boolean
        get() = isOnboardingActiveState.value
        internal set(value) {
            isOnboardingActiveState.value = value
        }

    /**
     * `true` when bottom `NavigationBar` or leading `NavigationRail` chrome should be shown.
     */
    val shouldShowNavigationChrome: Boolean
        get() = !isOnboardingActive

    val currentTabBackStack: NavBackStack<NavKey>
        get() = backStacks.getValue(selectedDestination)

    val currentRoute: NavKey
        get() = if (isOnboardingActive) {
            onboardingStack.last()
        } else {
            currentTabBackStack.last()
        }

    /**
     * Whether an in-app back action can be handled before yielding system back to the host OS.
     */
    val canNavigateBack: Boolean
        get() = isOnboardingActive ||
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
     * Decorates every tab's back stack with its own `SaveableStateHolder` and `ViewModelStore`
     * decorators so switching tabs or folding/unfolding a device never discards scroll position,
     * saved UI state, or entry-scoped ViewModels.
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
        val onboardingDecorators = listOf(
            rememberSaveableStateHolderNavEntryDecorator<NavKey>(),
            rememberViewModelStoreNavEntryDecorator<NavKey>()
        )
        val decoratedOnboarding = rememberDecoratedNavEntries(
            backStack = onboardingStack,
            entryDecorators = onboardingDecorators,
            entryProvider = entryProvider
        )

        val activeTabEntries = activeDestinationsInUse().flatMap { destination ->
            decoratedByTab[destination].orEmpty()
        }
        return if (isOnboardingActive) {
            activeTabEntries + decoratedOnboarding
        } else {
            activeTabEntries
        }
    }
}

/**
 * Remembers an [AppNavigationState] backed by multiplatform polymorphic serialization via
 * [AppNavSavedStateConfiguration] so all per-tab back stacks survive configuration changes,
 * foldable posture transitions, and process restoration on Android and iOS.
 */
@Composable
fun rememberAppNavigationState(
    startDestination: TopLevelDestination = TopLevelDestination.START_DESTINATION,
    startInOnboarding: Boolean = false
): AppNavigationState {
    val selectedDestinationName = rememberSaveable(startDestination) {
        mutableStateOf(startDestination.name)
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
    val onboardingStack = rememberNavBackStack(AppNavSavedStateConfiguration, OnboardingRoute)

    return remember(startDestination, backStacks, onboardingStack) {
        AppNavigationState(
            startDestination = startDestination,
            selectedDestinationNameState = selectedDestinationName,
            isOnboardingActiveState = isOnboardingActive,
            backStacks = backStacks,
            onboardingStack = onboardingStack
        )
    }
}

/**
 * Deterministic controller mutating [AppNavigationState] in response to tab selection, drill-down
 * pushes, onboarding entry/completion, and back gestures.
 */
@Stable
class AppNavigator(val state: AppNavigationState) {
    private val _reselectEvents = MutableSharedFlow<TopLevelDestination>(extraBufferCapacity = 1)
    val reselectEvents: SharedFlow<TopLevelDestination> = _reselectEvents.asSharedFlow()

    /**
     * Switches to [destination], or when [destination] is already active, pops any drill-down
     * routes back to [destination]'s root (or emits a reselect event if already at root).
     */
    fun selectTab(destination: TopLevelDestination) {
        val wasInOnboarding = state.isOnboardingActive
        state.isOnboardingActive = false

        if (!wasInOnboarding && destination == state.selectedDestination) {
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
     * Navigates to any [AppRoute]: opens chromeless onboarding for [OnboardingRoute], switches
     * tabs for top-level root routes, or pushes onto the active tab's back stack for drill-downs.
     */
    fun navigate(route: AppRoute) {
        if (route == OnboardingRoute) {
            openOnboarding()
            return
        }

        val matchingTopLevel = TopLevelDestination.fromRoute(route)
        if (matchingTopLevel != null) {
            selectTab(matchingTopLevel)
            return
        }

        state.isOnboardingActive = false
        val stack = state.currentTabBackStack
        if (stack.lastOrNull() != route) {
            stack.add(route)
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
        state.selectedDestination = targetDestination
    }

    /**
     * Handles Up / Back navigation. Returns `true` if a route or non-home tab was popped, or
     * `false` if already at the root of [AppNavigationState.startDestination].
     */
    fun goBack(): Boolean {
        if (state.isOnboardingActive) {
            state.isOnboardingActive = false
            return true
        }

        val currentStack = state.currentTabBackStack
        return when {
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

    private fun popStackToRoot(stack: NavBackStack<NavKey>) {
        while (stack.size > 1) {
            stack.removeAt(stack.lastIndex)
        }
    }
}
