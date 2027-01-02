package io.github.jameslac.healthiswealth.navigation

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.jameslac.healthiswealth.core.designsystem.component.HealthWindowWidthClass
import io.github.jameslac.healthiswealth.core.designsystem.foundation.HealthIcons
import io.github.jameslac.healthiswealth.core.designsystem.foundation.colors
import io.github.jameslac.healthiswealth.core.designsystem.theme.HealthTheme

private val TOP_BAR_PILL_HEIGHT = 30.dp

/**
 * Persistent top utility bar anchored permanently to **Today's** latest quick-stat values across
 * primary tabs, paired with an explicit leading `TODAY` anchor pill and a 1-tap Settings gear icon.
 *
 * When [isViewingPastDate] is `true`, the leading `TODAY` badge highlights with a reset icon so it
 * is unmistakable that top-bar badges represent Today's live values rather than the historical day
 * below, and tapping `TODAY` jumps the dashboard directly back to Today.
 */
@Composable
fun PersistentQuickStatsTopBar(
    quickStats: List<QuickStatBadgeItem>,
    onQuickStatClick: (String) -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
    isViewingPastDate: Boolean = false,
    onJumpToToday: (() -> Unit)? = null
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
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TodayAnchorChip(
                            isViewingPastDate = isViewingPastDate,
                            onJumpToToday = onJumpToToday
                        )

                        for (item in quickStats) {
                            QuickStatPill(
                                item = item,
                                onClick = { onQuickStatClick(item.metricId) }
                            )
                        }
                        Spacer(modifier = Modifier.width(2.dp))
                    }

                    SettingsHeaderButton(onClick = onOpenSettings)
                }
            }

            HorizontalDivider(
                thickness = 1.dp,
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
            )
        }
    }
}

@Composable
private fun TodayAnchorChip(isViewingPastDate: Boolean, onJumpToToday: (() -> Unit)?) {
    val containerColor = if (isViewingPastDate) {
        MaterialTheme.colorScheme.primaryContainer
    } else {
        MaterialTheme.colorScheme.surfaceContainerHigh
    }
    val contentColor = if (isViewingPastDate) {
        MaterialTheme.colorScheme.onPrimaryContainer
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }
    val borderColor = if (isViewingPastDate) {
        MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
    } else {
        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
    }
    val spoken = if (isViewingPastDate) {
        "Today's live quick stats — top bar always shows Today's values while browsing past days. " +
            "Double-tap to jump back to Today."
    } else {
        "Today's live quick stats — top bar values always reflect Today."
    }

    if (onJumpToToday != null) {
        Surface(
            onClick = onJumpToToday,
            shape = CircleShape,
            color = containerColor,
            border = BorderStroke(1.dp, borderColor),
            modifier = Modifier
                .height(TOP_BAR_PILL_HEIGHT)
                .semantics(mergeDescendants = true) {
                    role = Role.Button
                    contentDescription = spoken
                }
        ) {
            TodayAnchorChipBody(
                isViewingPastDate = isViewingPastDate,
                contentColor = contentColor
            )
        }
    } else {
        Surface(
            shape = CircleShape,
            color = containerColor,
            border = BorderStroke(1.dp, borderColor),
            modifier = Modifier
                .height(TOP_BAR_PILL_HEIGHT)
                .semantics(mergeDescendants = true) {
                    contentDescription = spoken
                }
        ) {
            TodayAnchorChipBody(
                isViewingPastDate = isViewingPastDate,
                contentColor = contentColor
            )
        }
    }
}

@Composable
private fun TodayAnchorChipBody(isViewingPastDate: Boolean, contentColor: androidx.compose.ui.graphics.Color) {
    Row(
        modifier = Modifier
            .fillMaxHeight()
            .padding(horizontal = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "TODAY",
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = FontWeight.Bold,
                fontSize = 10.sp,
                lineHeight = 12.sp,
                letterSpacing = 0.8.sp
            ),
            color = contentColor
        )
        if (isViewingPastDate) {
            Icon(
                imageVector = HealthIcons.Refresh,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(11.dp)
            )
        }
    }
}

@Composable
private fun QuickStatPill(item: QuickStatBadgeItem, onClick: () -> Unit) {
    val statusColors = item.status.colors()
    val spokenLabel = item.spokenSummary
        ?: "Today's ${item.shortLabel}: ${item.value}. Status: ${item.status.defaultLabel}."

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(999.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
        modifier = Modifier
            .height(TOP_BAR_PILL_HEIGHT)
            .semantics(mergeDescendants = true) {
                role = Role.Button
                contentDescription = spokenLabel
            }
    ) {
        Row(
            modifier = Modifier
                .fillMaxHeight()
                .padding(horizontal = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = item.status.icon,
                contentDescription = null,
                tint = statusColors.accent,
                modifier = Modifier.size(12.dp)
            )
            Text(
                text = item.shortLabel.uppercase(),
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.Bold,
                    fontSize = 10.sp,
                    lineHeight = 12.sp,
                    letterSpacing = 0.6.sp
                ),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = item.value,
                style = HealthTheme.numericTypography.deltaLabel.copy(lineHeight = 14.sp),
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
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
        modifier = Modifier
            .size(32.dp)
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
                modifier = Modifier.size(17.dp)
            )
        }
    }
}
