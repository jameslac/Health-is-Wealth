package io.github.jameslac.healthiswealth.core.designsystem.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.jameslac.healthiswealth.core.designsystem.foundation.HealthCategory
import io.github.jameslac.healthiswealth.core.designsystem.foundation.HealthStatus
import io.github.jameslac.healthiswealth.core.designsystem.theme.HealthIsWealthTheme

/**
 * Responsive page wrapper that constrains content to [maxContentWidth] (centering on unfolded
 * foldables and tablets so cards never stretch edge-to-edge) and supplies the resolved
 * [HealthWindowWidthClass].
 */
@Composable
fun AdaptivePageContainer(
    modifier: Modifier = Modifier,
    maxContentWidth: Dp = HealthWindowWidthClass.MAX_PAGE_CONTENT_WIDTH,
    verticalPadding: Dp = 28.dp,
    content: @Composable (HealthWindowWidthClass) -> Unit
) {
    BoxWithConstraints(
        modifier = modifier.fillMaxWidth(),
        contentAlignment = Alignment.TopCenter
    ) {
        val widthClass = HealthWindowWidthClass.fromWidth(maxWidth)
        Box(
            modifier = Modifier
                .widthIn(max = maxContentWidth)
                .fillMaxWidth()
                .padding(horizontal = widthClass.horizontalMargin, vertical = verticalPadding)
        ) {
            content(widthClass)
        }
    }
}

/**
 * Renders [cards] in a single vertical column on folded/compact screens (`< 600.dp`) and in a
 * balanced 2-column grid on unfolded foldables and tablets (`>= 600.dp`).
 *
 * Safe to embed inside a parent `verticalScroll` container without nested-lazy-scroll conflicts.
 */
@Composable
fun AdaptiveCardGrid(
    cards: List<@Composable () -> Unit>,
    useTwoColumns: Boolean,
    modifier: Modifier = Modifier,
    spacing: Dp = 12.dp
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(spacing)
    ) {
        if (!useTwoColumns) {
            for (card in cards) {
                card()
            }
        } else {
            for (rowCards in cards.chunked(2)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(spacing)
                ) {
                    Box(modifier = Modifier.weight(1f)) {
                        rowCards[0]()
                    }
                    if (rowCards.size > 1) {
                        Box(modifier = Modifier.weight(1f)) {
                            rowCards[1]()
                        }
                    } else {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Preview(widthDp = 760)
@Composable
private fun AdaptiveCardGridFoldablePreview() {
    HealthIsWealthTheme {
        Surface {
            AdaptivePageContainer { widthClass ->
                AdaptiveCardGrid(
                    useTwoColumns = widthClass.useTwoColumnLayout,
                    cards = listOf(
                        {
                            HealthMetricCard(
                                title = "Daily Recovery",
                                value = "84",
                                unit = "/ 100",
                                category = HealthCategory.Recovery,
                                status = HealthStatus.Optimal
                            )
                        },
                        {
                            HealthMetricCard(
                                title = "Overnight HRV",
                                value = "62",
                                unit = "ms",
                                category = HealthCategory.Vitals,
                                status = HealthStatus.Moderate
                            )
                        },
                        {
                            HealthMetricCard(
                                title = "Sleep Duration",
                                value = "6h 18m",
                                category = HealthCategory.Sleep,
                                status = HealthStatus.Attention
                            )
                        }
                    )
                )
            }
        }
    }
}
