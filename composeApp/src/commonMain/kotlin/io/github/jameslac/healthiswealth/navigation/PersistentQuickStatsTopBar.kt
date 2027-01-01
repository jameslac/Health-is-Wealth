package io.github.jameslac.healthiswealth.navigation

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.jameslac.healthiswealth.core.designsystem.component.HealthWindowWidthClass
import io.github.jameslac.healthiswealth.core.designsystem.foundation.HealthIcons
import io.github.jameslac.healthiswealth.core.designsystem.foundation.colors
import io.github.jameslac.healthiswealth.core.designsystem.theme.HealthTheme

/**
 * Persistent top utility bar pairing horizontally scrollable pinned [quickStats] badges on the
 * leading side with a 1-tap **Settings** icon button on the trailing side.
 */
@Composable
fun PersistentQuickStatsTopBar(
    quickStats: List<QuickStatBadgeItem>,
    onQuickStatClick: (String) -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            BoxWithConstraints(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                val widthClass = HealthWindowWidthClass.fromWidth(maxWidth)
                Row(
                    modifier = Modifier
                        .widthIn(max = HealthWindowWidthClass.MAX_PAGE_CONTENT_WIDTH)
                        .fillMaxWidth()
                        .padding(
                            horizontal = widthClass.horizontalMargin,
                            vertical = 8.dp
                        ),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        for (item in quickStats) {
                            QuickStatPill(
                                item = item,
                                onClick = { onQuickStatClick(item.metricId) }
                            )
                        }
                    }

                    SettingsHeaderButton(onClick = onOpenSettings)
                }
            }

            HorizontalDivider(
                thickness = 1.dp,
                color = MaterialTheme.colorScheme.outlineVariant
            )
        }
    }
}

@Composable
private fun QuickStatPill(item: QuickStatBadgeItem, onClick: () -> Unit) {
    val statusColors = item.status.colors()
    val spokenLabel = "${item.shortLabel}: ${item.value}. Status: ${item.status.defaultLabel}."

    Surface(
        onClick = onClick,
        shape = MaterialTheme.shapes.small,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.semantics(mergeDescendants = true) {
            role = Role.Button
            contentDescription = spokenLabel
        }
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = item.category.icon,
                contentDescription = null,
                tint = statusColors.accent,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = item.shortLabel,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = item.value,
                style = HealthTheme.numericTypography.tableValue,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
private fun SettingsHeaderButton(onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .size(40.dp)
            .semantics {
                role = Role.Button
                contentDescription = "Settings"
            }
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = HealthIcons.NavSettings,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}
