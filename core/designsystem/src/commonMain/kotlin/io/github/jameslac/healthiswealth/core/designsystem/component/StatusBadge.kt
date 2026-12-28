package io.github.jameslac.healthiswealth.core.designsystem.component

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import io.github.jameslac.healthiswealth.core.designsystem.foundation.HealthStatus
import io.github.jameslac.healthiswealth.core.designsystem.foundation.colors
import io.github.jameslac.healthiswealth.core.designsystem.theme.HealthIsWealthTheme

/**
 * Accessible status pill that always pairs semantic container/outline colors with both a
 * distinct leading icon and a visible text label (never relying on color alone).
 */
@Composable
fun StatusBadge(
    status: HealthStatus,
    modifier: Modifier = Modifier,
    label: String = status.defaultLabel,
    leadingIcon: ImageVector = status.icon
) {
    val tone = status.colors()

    Surface(
        modifier = modifier.semantics(mergeDescendants = true) {
            stateDescription = label
        },
        color = tone.container,
        contentColor = tone.onContainer,
        shape = RoundedCornerShape(percent = 50),
        border = BorderStroke(width = 1.dp, color = tone.outline)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = leadingIcon,
                contentDescription = null,
                tint = tone.onContainer,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = tone.onContainer
            )
        }
    }
}

@Preview
@Composable
private fun StatusBadgeLightPreview() {
    HealthIsWealthTheme(darkTheme = false) {
        Row(
            modifier = Modifier.padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            StatusBadge(status = HealthStatus.Optimal)
            StatusBadge(status = HealthStatus.Moderate)
            StatusBadge(status = HealthStatus.Attention)
            StatusBadge(status = HealthStatus.Neutral)
        }
    }
}

@Preview
@Composable
private fun StatusBadgeDarkPreview() {
    HealthIsWealthTheme(darkTheme = true) {
        Row(
            modifier = Modifier.padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            StatusBadge(status = HealthStatus.Optimal)
            StatusBadge(status = HealthStatus.Moderate)
            StatusBadge(status = HealthStatus.Attention)
        }
    }
}
