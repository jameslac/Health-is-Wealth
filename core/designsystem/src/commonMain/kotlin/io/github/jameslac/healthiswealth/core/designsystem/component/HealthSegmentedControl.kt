package io.github.jameslac.healthiswealth.core.designsystem.component

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import io.github.jameslac.healthiswealth.core.designsystem.theme.HealthIsWealthTheme
import io.github.jameslac.healthiswealth.core.designsystem.theme.HealthTheme
import io.github.jameslac.healthiswealth.core.designsystem.theme.withTabularNumerals

/**
 * Tight, editorial segmented pill switcher replacing stock checkmark `FilterChip` rows across
 * timeframe selectors (`7D / 30D / 90D`), theme pickers, and update channels.
 *
 * Exposes `Role.Tab` and `selected` semantics per segment for TalkBack and VoiceOver.
 */
@Composable
fun <T> HealthSegmentedControl(
    options: List<T>,
    selectedOption: T,
    optionLabel: (T) -> String,
    onOptionSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    useTabularNumerals: Boolean = false
) {
    val isDark = HealthTheme.config.isDark
    val trackShape = RoundedCornerShape(12.dp)
    val segmentShape = RoundedCornerShape(9.dp)
    val trackColor = if (isDark) {
        MaterialTheme.colorScheme.surfaceContainerHigh
    } else {
        MaterialTheme.colorScheme.surfaceContainer
    }
    val activeSegmentColor = if (isDark) {
        MaterialTheme.colorScheme.surfaceBright
    } else {
        MaterialTheme.colorScheme.surfaceContainerLowest
    }
    val activeBorder = BorderStroke(
        width = 1.dp,
        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = if (isDark) 0.75f else 0.55f)
    )

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(trackShape)
            .background(trackColor)
            .padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(3.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        for (option in options) {
            val isSelected = option == selectedOption
            val label = optionLabel(option)
            SegmentPillItem(
                label = label,
                isSelected = isSelected,
                enabled = enabled,
                shape = segmentShape,
                activeContainerColor = activeSegmentColor,
                activeBorder = activeBorder,
                useTabularNumerals = useTabularNumerals,
                onClick = {
                    if (enabled && !isSelected) {
                        onOptionSelect(option)
                    }
                },
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun SegmentPillItem(
    label: String,
    isSelected: Boolean,
    enabled: Boolean,
    shape: RoundedCornerShape,
    activeContainerColor: Color,
    activeBorder: BorderStroke,
    useTabularNumerals: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val baseStyle = MaterialTheme.typography.labelMedium
    val textStyle = if (useTabularNumerals) baseStyle.withTabularNumerals() else baseStyle
    val textColor = when {
        !enabled -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
        isSelected -> MaterialTheme.colorScheme.onSurface
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    Surface(
        modifier = modifier
            .defaultMinSize(minHeight = 36.dp)
            .clip(shape)
            .clickable(enabled = enabled, onClick = onClick)
            .semantics(mergeDescendants = true) {
                role = Role.Tab
                selected = isSelected
            },
        shape = shape,
        color = if (isSelected) activeContainerColor else Color.Transparent,
        border = if (isSelected) activeBorder else null
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                style = textStyle,
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                color = textColor,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Preview
@Composable
private fun HealthSegmentedControlPreview() {
    HealthIsWealthTheme {
        Surface {
            Box(modifier = Modifier.padding(16.dp)) {
                HealthSegmentedControl(
                    options = listOf("7D", "30D", "90D"),
                    selectedOption = "30D",
                    optionLabel = { it },
                    onOptionSelect = {},
                    useTabularNumerals = true
                )
            }
        }
    }
}
