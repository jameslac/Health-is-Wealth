package io.github.jameslac.healthiswealth.core.designsystem.component

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import io.github.jameslac.healthiswealth.core.designsystem.theme.HealthIsWealthTheme

private const val SKELETON_MIN_ALPHA = 0.35f
private const val SKELETON_MAX_ALPHA = 0.85f
private const val SKELETON_STATIC_ALPHA = 0.6f
private const val SKELETON_PULSE_DURATION_MS = 900

/**
 * Accessible placeholder block used while local queries or wearable syncs are loading.
 *
 * Collapses decorative placeholder geometry behind a single polite screen-reader announcement
 * (or suppresses semantics when [loadingDescription] is `null` inside a grouped parent skeleton).
 */
@Composable
fun LoadingSkeleton(
    modifier: Modifier = Modifier,
    shape: Shape = MaterialTheme.shapes.small,
    animated: Boolean = true,
    loadingDescription: String? = "Loading content"
) {
    val pulseAlpha = rememberSkeletonAlpha(animated = animated)
    val semanticsModifier = if (loadingDescription != null) {
        Modifier.clearAndSetSemantics {
            contentDescription = loadingDescription
            liveRegion = LiveRegionMode.Polite
        }
    } else {
        Modifier.clearAndSetSemantics {}
    }

    Box(
        modifier = modifier
            .then(semanticsModifier)
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = pulseAlpha))
    )
}

/**
 * Structured loading placeholder matching [HealthMetricCard] dimensions with a single consolidated
 * screen-reader announcement.
 */
@Composable
fun HealthMetricCardSkeleton(
    modifier: Modifier = Modifier,
    animated: Boolean = true,
    loadingDescription: String = "Loading health metric"
) {
    Card(
        modifier = modifier
            .fillMaxWidth()
            .clearAndSetSemantics {
                contentDescription = loadingDescription
                liveRegion = LiveRegionMode.Polite
            },
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                LoadingSkeleton(
                    modifier = Modifier
                        .width(120.dp)
                        .height(16.dp),
                    animated = animated,
                    loadingDescription = null
                )
                LoadingSkeleton(
                    modifier = Modifier
                        .width(72.dp)
                        .height(22.dp),
                    animated = animated,
                    loadingDescription = null
                )
            }
            LoadingSkeleton(
                modifier = Modifier
                    .width(96.dp)
                    .height(32.dp),
                animated = animated,
                loadingDescription = null
            )
            LoadingSkeleton(
                modifier = Modifier
                    .fillMaxWidth(fraction = 0.65f)
                    .height(14.dp),
                animated = animated,
                loadingDescription = null
            )
        }
    }
}

@Composable
private fun rememberSkeletonAlpha(animated: Boolean): Float {
    if (!animated) return SKELETON_STATIC_ALPHA
    val transition = rememberInfiniteTransition(label = "LoadingSkeletonPulse")
    val alpha by transition.animateFloat(
        initialValue = SKELETON_MIN_ALPHA,
        targetValue = SKELETON_MAX_ALPHA,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = SKELETON_PULSE_DURATION_MS),
            repeatMode = RepeatMode.Reverse
        ),
        label = "SkeletonAlpha"
    )
    return alpha
}

@Preview
@Composable
private fun LoadingSkeletonPreview() {
    HealthIsWealthTheme {
        Surface {
            HealthMetricCardSkeleton(
                animated = false,
                modifier = Modifier.padding(16.dp)
            )
        }
    }
}
