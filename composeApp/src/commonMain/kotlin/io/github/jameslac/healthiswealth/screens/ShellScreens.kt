package io.github.jameslac.healthiswealth.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.jameslac.healthiswealth.core.designsystem.component.AdaptivePageContainer
import io.github.jameslac.healthiswealth.core.designsystem.component.EmptyState
import io.github.jameslac.healthiswealth.core.designsystem.foundation.HealthIcons
import io.github.jameslac.healthiswealth.navigation.TopLevelDestination

/**
 * Fallback route screen for reserved Milestone 4 (`CoachRoute`) and Milestone 5 (`ChallengesRoute`)
 * destinations so every [TopLevelDestination] in the 5-tab contract resolves cleanly in
 * `entryProvider`.
 */
@Composable
fun ReservedDestinationShellScreen(
    destination: TopLevelDestination,
    onReturnToToday: () -> Unit,
    modifier: Modifier = Modifier
) {
    val milestoneLabel = destination.plannedMilestone ?: "a future milestone"
    AdaptivePageContainer(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
    ) {
        EmptyState(
            icon = destination.icon,
            title = "${destination.label} arrives in $milestoneLabel",
            description = "This destination slot is reserved in the Navigation 3 route contract " +
                "and hidden from the Milestone 1 navigation bar until its feature module lands.",
            actionLabel = "Back to Today",
            onActionClick = onReturnToToday
        )
    }
}

@Composable
internal fun DrillDownTopBar(title: String, onBack: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        IconButton(onClick = onBack) {
            Icon(
                imageVector = HealthIcons.ArrowBack,
                contentDescription = "Navigate back"
            )
        }
        Text(
            text = title,
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground
        )
    }
}
