package io.github.jameslac.healthiswealth.core.designsystem.component

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Material 3 window width size classes supporting standard phones, unfolded foldable inner
 * displays (`>= 600.dp`), and tablets (`>= 840.dp`).
 */
enum class HealthWindowWidthClass(val horizontalMargin: Dp) {
    Compact(horizontalMargin = 20.dp),
    Medium(horizontalMargin = 28.dp),
    Expanded(horizontalMargin = 32.dp);

    /**
     * `true` on unfolded foldables and tablets (`>= 600.dp`), enabling balanced 2-column card grids.
     */
    val useTwoColumnLayout: Boolean
        get() = this != Compact

    /**
     * `true` on unfolded foldables and tablets (`>= 600.dp`), where navigation switches from a
     * bottom `NavigationBar` to a leading `NavigationRail`.
     */
    val useNavigationRail: Boolean
        get() = this != Compact

    companion object {
        val MEDIUM_MIN_WIDTH: Dp = 600.dp
        val EXPANDED_MIN_WIDTH: Dp = 840.dp
        val MAX_PAGE_CONTENT_WIDTH: Dp = 960.dp

        fun fromWidth(width: Dp): HealthWindowWidthClass = when {
            width < MEDIUM_MIN_WIDTH -> Compact
            width < EXPANDED_MIN_WIDTH -> Medium
            else -> Expanded
        }
    }
}
