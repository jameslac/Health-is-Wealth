package io.github.jameslac.healthiswealth.core.designsystem.foundation

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathBuilder
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/**
 * Lightweight, zero-dependency 24dp vector icons for semantic status cues, health domains,
 * and shared UI state primitives (`StatusBadge`, `HealthMetricCard`, `EmptyState`, `ErrorBanner`).
 */
object HealthIcons {
    val StatusOptimal: ImageVector by lazy {
        strokeIcon(name = "StatusOptimal") {
            // Outer circle
            circlePath(cx = 12f, cy = 12f, r = 9f)
            // Checkmark
            moveTo(8.2f, 12.3f)
            lineTo(10.8f, 14.9f)
            lineTo(15.8f, 9.5f)
        }
    }

    val StatusModerate: ImageVector by lazy {
        strokeIcon(name = "StatusModerate") {
            circlePath(cx = 12f, cy = 12f, r = 9f)
            // Steady baseline bar
            moveTo(8f, 12f)
            lineTo(16f, 12f)
        }
    }

    val StatusAttention: ImageVector by lazy {
        strokeIcon(name = "StatusAttention") {
            // Warning triangle
            moveTo(12f, 3.8f)
            lineTo(21f, 19.5f)
            lineTo(3f, 19.5f)
            close()
            // Exclamation stem & dot
            moveTo(12f, 9.5f)
            lineTo(12f, 13.8f)
            moveTo(12f, 16.7f)
            lineTo(12.01f, 16.7f)
        }
    }

    val StatusNeutral: ImageVector by lazy {
        strokeIcon(name = "StatusNeutral") {
            circlePath(cx = 12f, cy = 12f, r = 9f)
            moveTo(12f, 11f)
            lineTo(12f, 15.8f)
            moveTo(12f, 8.2f)
            lineTo(12.01f, 8.2f)
        }
    }

    val Recovery: ImageVector by lazy {
        strokeIcon(name = "Recovery") {
            // Shield outline
            moveTo(12f, 3f)
            lineTo(19f, 6f)
            verticalLineTo(11.5f)
            curveTo(19f, 16.2f, 15.9f, 19.8f, 12f, 21f)
            curveTo(8.1f, 19.8f, 5f, 16.2f, 5f, 11.5f)
            verticalLineTo(6f)
            close()
            // Upward recovery check
            moveTo(9f, 12.2f)
            lineTo(11.2f, 14.4f)
            lineTo(15.2f, 10f)
        }
    }

    val Load: ImageVector by lazy {
        strokeIcon(name = "Load") {
            // Lightning bolt
            moveTo(13.2f, 3f)
            lineTo(5.8f, 13.2f)
            horizontalLineTo(11.6f)
            lineTo(10.8f, 21f)
            lineTo(18.2f, 10.8f)
            horizontalLineTo(12.4f)
            close()
        }
    }

    val Sleep: ImageVector by lazy {
        strokeIcon(name = "Sleep") {
            // Crescent moon
            moveTo(19.5f, 14.5f)
            curveTo(18.2f, 15.1f, 16.8f, 15.4f, 15.3f, 15.4f)
            curveTo(10.7f, 15.4f, 7f, 11.7f, 7f, 7.1f)
            curveTo(7f, 5.7f, 7.3f, 4.4f, 7.9f, 3.2f)
            curveTo(4.9f, 4.5f, 3f, 7.5f, 3f, 11f)
            curveTo(3f, 15.9f, 7f, 19.9f, 11.9f, 19.9f)
            curveTo(15.3f, 19.9f, 18.2f, 17.7f, 19.5f, 14.5f)
            close()
        }
    }

    val Vitals: ImageVector by lazy {
        strokeIcon(name = "Vitals") {
            // ECG pulse waveform
            moveTo(2.5f, 12f)
            horizontalLineTo(6.5f)
            lineTo(9.2f, 6.2f)
            lineTo(13.2f, 17.8f)
            lineTo(16.2f, 10.2f)
            lineTo(17.8f, 12f)
            horizontalLineTo(21.5f)
        }
    }

    val ErrorAlert: ImageVector by lazy {
        strokeIcon(name = "ErrorAlert") {
            circlePath(cx = 12f, cy = 12f, r = 9f)
            moveTo(12f, 8f)
            lineTo(12f, 12.8f)
            moveTo(12f, 16f)
            lineTo(12.01f, 16f)
        }
    }

    val EmptyTray: ImageVector by lazy {
        strokeIcon(name = "EmptyTray") {
            moveTo(4f, 7f)
            lineTo(6.5f, 4f)
            horizontalLineTo(17.5f)
            lineTo(20f, 7f)
            verticalLineTo(18f)
            curveTo(20f, 19.1f, 19.1f, 20f, 18f, 20f)
            horizontalLineTo(6f)
            curveTo(4.9f, 20f, 4f, 19.1f, 4f, 18f)
            close()
            moveTo(4f, 13f)
            horizontalLineTo(8.5f)
            lineTo(10f, 15f)
            horizontalLineTo(14f)
            lineTo(15.5f, 13f)
            horizontalLineTo(20f)
        }
    }

    val Refresh: ImageVector by lazy {
        strokeIcon(name = "Refresh") {
            moveTo(19.5f, 12f)
            curveTo(19.5f, 16.1f, 16.1f, 19.5f, 12f, 19.5f)
            curveTo(7.9f, 19.5f, 4.5f, 16.1f, 4.5f, 12f)
            curveTo(4.5f, 7.9f, 7.9f, 4.5f, 12f, 4.5f)
            curveTo(14.7f, 4.5f, 17f, 5.9f, 18.4f, 8f)
            moveTo(18.8f, 4.5f)
            verticalLineTo(8.3f)
            horizontalLineTo(15f)
        }
    }

    val Close: ImageVector by lazy {
        strokeIcon(name = "Close") {
            moveTo(7f, 7f)
            lineTo(17f, 17f)
            moveTo(17f, 7f)
            lineTo(7f, 17f)
        }
    }

    val ChevronLeft: ImageVector by lazy {
        strokeIcon(name = "ChevronLeft") {
            moveTo(14.5f, 6.5f)
            lineTo(9f, 12f)
            lineTo(14.5f, 17.5f)
        }
    }

    val ChevronRight: ImageVector by lazy {
        strokeIcon(name = "ChevronRight") {
            moveTo(9.5f, 6.5f)
            lineTo(15f, 12f)
            lineTo(9.5f, 17.5f)
        }
    }

    val ArrowBack: ImageVector by lazy {
        strokeIcon(name = "ArrowBack") {
            moveTo(19f, 12f)
            horizontalLineTo(5f)
            moveTo(11.5f, 5.5f)
            lineTo(5f, 12f)
            lineTo(11.5f, 18.5f)
        }
    }

    val NavToday: ImageVector by lazy {
        strokeIcon(name = "NavToday") {
            // Top-left hero tile
            roundedRectPath(left = 3.5f, top = 3.5f, right = 10.5f, bottom = 12.5f)
            // Top-right tile
            roundedRectPath(left = 13.5f, top = 3.5f, right = 20.5f, bottom = 9.5f)
            // Bottom-left tile
            roundedRectPath(left = 3.5f, top = 15.5f, right = 10.5f, bottom = 20.5f)
            // Bottom-right tile
            roundedRectPath(left = 13.5f, top = 12.5f, right = 20.5f, bottom = 20.5f)
        }
    }

    val NavTrends: ImageVector by lazy {
        strokeIcon(name = "NavTrends") {
            // Ascending trend polyline
            moveTo(3.5f, 17f)
            lineTo(9f, 11.5f)
            lineTo(13.2f, 15f)
            lineTo(20.5f, 7f)
            // Arrow head
            moveTo(15.5f, 7f)
            horizontalLineTo(20.5f)
            verticalLineTo(12f)
        }
    }

    val NavCoach: ImageVector by lazy {
        strokeIcon(name = "NavCoach") {
            // Four-point AI insight star
            moveTo(12f, 3f)
            curveTo(12.6f, 8.2f, 15.8f, 11.4f, 21f, 12f)
            curveTo(15.8f, 12.6f, 12.6f, 15.8f, 12f, 21f)
            curveTo(11.4f, 15.8f, 8.2f, 12.6f, 3f, 12f)
            curveTo(8.2f, 11.4f, 11.4f, 8.2f, 12f, 3f)
            close()
        }
    }

    val NavChallenges: ImageVector by lazy {
        strokeIcon(name = "NavChallenges") {
            // Trophy bowl
            moveTo(7f, 4f)
            horizontalLineTo(17f)
            verticalLineTo(9.5f)
            curveTo(17f, 12.5f, 14.8f, 14.8f, 12f, 14.8f)
            curveTo(9.2f, 14.8f, 7f, 12.5f, 7f, 9.5f)
            close()
            // Left handle
            moveTo(7f, 6f)
            horizontalLineTo(4.5f)
            curveTo(3.7f, 6f, 3.5f, 9.8f, 6.8f, 10.8f)
            // Right handle
            moveTo(17f, 6f)
            horizontalLineTo(19.5f)
            curveTo(20.3f, 6f, 20.5f, 9.8f, 17.2f, 10.8f)
            // Stem & podium base
            moveTo(12f, 14.8f)
            verticalLineTo(19.5f)
            moveTo(8f, 19.5f)
            horizontalLineTo(16f)
        }
    }

    val NavSettings: ImageVector by lazy {
        strokeIcon(name = "NavSettings") {
            // Outer 6-tooth curved-rim gear wheel
            moveTo(10.27f, 5.32f)
            lineTo(10.57f, 2.41f)
            lineTo(13.43f, 2.41f)
            lineTo(13.73f, 5.32f)
            curveTo(14.94f, 5.63f, 16.04f, 6.27f, 16.92f, 7.16f)
            lineTo(19.59f, 5.96f)
            lineTo(21.03f, 8.44f)
            lineTo(18.65f, 10.16f)
            curveTo(18.98f, 11.36f, 18.98f, 12.64f, 18.65f, 13.84f)
            lineTo(21.03f, 15.56f)
            lineTo(19.59f, 18.04f)
            lineTo(16.92f, 16.84f)
            curveTo(16.04f, 17.73f, 14.94f, 18.37f, 13.73f, 18.68f)
            lineTo(13.43f, 21.59f)
            lineTo(10.57f, 21.59f)
            lineTo(10.27f, 18.68f)
            curveTo(9.06f, 18.37f, 7.96f, 17.73f, 7.08f, 16.84f)
            lineTo(4.41f, 18.04f)
            lineTo(2.97f, 15.56f)
            lineTo(5.35f, 13.84f)
            curveTo(5.02f, 12.64f, 5.02f, 11.36f, 5.35f, 10.16f)
            lineTo(2.97f, 8.44f)
            lineTo(4.41f, 5.96f)
            lineTo(7.08f, 7.16f)
            curveTo(7.96f, 6.27f, 9.06f, 5.63f, 10.27f, 5.32f)
            close()
            // Inner gear axle
            circlePath(cx = 12f, cy = 12f, r = 3f)
        }
    }

    val Wearable: ImageVector by lazy {
        strokeIcon(name = "Wearable") {
            // Top strap
            moveTo(9f, 2.8f)
            horizontalLineTo(15f)
            lineTo(15.6f, 6.5f)
            horizontalLineTo(8.4f)
            close()
            // Watch case
            roundedRectPath(left = 6.5f, top = 6.5f, right = 17.5f, bottom = 17.5f)
            // Bottom strap
            moveTo(8.4f, 17.5f)
            horizontalLineTo(15.6f)
            lineTo(15f, 21.2f)
            horizontalLineTo(9f)
            close()
            // Pulse blip on watch face
            moveTo(9.2f, 12f)
            horizontalLineTo(10.8f)
            lineTo(11.7f, 10.2f)
            lineTo(12.9f, 13.8f)
            lineTo(13.8f, 12f)
            horizontalLineTo(14.8f)
        }
    }

    val NavMore: ImageVector by lazy {
        strokeIcon(name = "NavMore") {
            circlePath(cx = 12f, cy = 12f, r = 9f)
            circlePath(cx = 8f, cy = 12f, r = 1f)
            circlePath(cx = 12f, cy = 12f, r = 1f)
            circlePath(cx = 16f, cy = 12f, r = 1f)
        }
    }

    val Palette: ImageVector by lazy {
        strokeIcon(name = "Palette") {
            // Contrast theme circle split vertically
            circlePath(cx = 12f, cy = 12f, r = 8.8f)
            moveTo(12f, 3.2f)
            verticalLineTo(20.8f)
            moveTo(12f, 7.5f)
            lineTo(18.5f, 7.5f)
            moveTo(12f, 12f)
            lineTo(20.5f, 12f)
            moveTo(12f, 16.5f)
            lineTo(18.5f, 16.5f)
        }
    }

    val DownloadUpdate: ImageVector by lazy {
        strokeIcon(name = "DownloadUpdate") {
            moveTo(12f, 4f)
            verticalLineTo(15f)
            moveTo(7.8f, 10.8f)
            lineTo(12f, 15f)
            lineTo(16.2f, 10.8f)
            moveTo(5f, 19f)
            horizontalLineTo(19f)
        }
    }

    val AthleteProfile: ImageVector by lazy {
        strokeIcon(name = "AthleteProfile") {
            circlePath(cx = 12f, cy = 8f, r = 3.5f)
            moveTo(5.5f, 19.5f)
            curveTo(5.5f, 15.8f, 8.4f, 13.8f, 12f, 13.8f)
            curveTo(15.6f, 13.8f, 18.5f, 15.8f, 18.5f, 19.5f)
        }
    }
}

private const val ICON_VIEWPORT_SIZE = 24f
private const val ICON_STROKE_WIDTH = 2f
private const val CIRCLE_KAPPA = 0.5522848f
private const val DEFAULT_CORNER_RADIUS = 1.8f

private fun strokeIcon(name: String, block: PathBuilder.() -> Unit): ImageVector = ImageVector.Builder(
    name = name,
    defaultWidth = 24.dp,
    defaultHeight = 24.dp,
    viewportWidth = ICON_VIEWPORT_SIZE,
    viewportHeight = ICON_VIEWPORT_SIZE
).apply {
    path(
        fill = null,
        stroke = SolidColor(Color.Black),
        strokeLineWidth = ICON_STROKE_WIDTH,
        strokeLineCap = StrokeCap.Round,
        strokeLineJoin = StrokeJoin.Round,
        pathBuilder = block
    )
}.build()

private fun PathBuilder.circlePath(cx: Float, cy: Float, r: Float) {
    val c = r * CIRCLE_KAPPA
    moveTo(cx, cy - r)
    curveTo(cx + c, cy - r, cx + r, cy - c, cx + r, cy)
    curveTo(cx + r, cy + c, cx + c, cy + r, cx, cy + r)
    curveTo(cx - c, cy + r, cx - r, cy + c, cx - r, cy)
    curveTo(cx - r, cy - c, cx - c, cy - r, cx, cy - r)
    close()
}

private fun PathBuilder.roundedRectPath(
    left: Float,
    top: Float,
    right: Float,
    bottom: Float,
    radius: Float = DEFAULT_CORNER_RADIUS
) {
    val c = radius * CIRCLE_KAPPA
    moveTo(left + radius, top)
    horizontalLineTo(right - radius)
    curveTo(right - radius + c, top, right, top + radius - c, right, top + radius)
    verticalLineTo(bottom - radius)
    curveTo(right, bottom - radius + c, right - radius + c, bottom, right - radius, bottom)
    horizontalLineTo(left + radius)
    curveTo(left + radius - c, bottom, left, bottom - radius + c, left, bottom - radius)
    verticalLineTo(top + radius)
    curveTo(left, top + radius - c, left + radius - c, top, left + radius, top)
    close()
}
