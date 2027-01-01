package io.github.jameslac.healthiswealth.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import io.github.jameslac.healthiswealth.core.designsystem.component.AdaptiveCardGrid
import io.github.jameslac.healthiswealth.core.designsystem.component.AdaptivePageContainer
import io.github.jameslac.healthiswealth.core.designsystem.component.StatusBadge
import io.github.jameslac.healthiswealth.core.designsystem.foundation.HealthIcons
import io.github.jameslac.healthiswealth.core.designsystem.foundation.HealthStatus
import io.github.jameslac.healthiswealth.core.designsystem.theme.HealthIsWealthTheme

/**
 * Chromeless full-screen first-run entry route ("Explore Demo Data" vs. "Connect a Wearable").
 *
 * Rendered without bottom bar or side rail chrome. In Milestone 1 cold launches default directly
 * into `Today` in Demo Data Mode while keeping this route launchable from `Today` and `Settings`;
 * Milestone 2 (`#Step 8`) persists first-run completion and connects live `SecretStore` setup.
 */
@Composable
fun OnboardingScreen(
    appName: String,
    onExploreDemoData: () -> Unit,
    onConnectWearable: () -> Unit,
    onBack: (() -> Unit)?,
    modifier: Modifier = Modifier
) {
    AdaptivePageContainer(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
    ) { widthClass ->
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            if (onBack != null) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = HealthIcons.ArrowBack,
                            contentDescription = "Navigate back"
                        )
                    }
                    Text(
                        text = "Return to App",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            StatusBadge(
                status = HealthStatus.Optimal,
                label = "100% LOCAL-FIRST & PRIVATE"
            )

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Welcome to $appName",
                    style = MaterialTheme.typography.headlineLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "Your raw biometrics and personal wearable keys never leave your " +
                        "phone. Choose how you would like to start:",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            AdaptiveCardGrid(
                useTwoColumns = widthClass.useTwoColumnLayout,
                cards = listOf(
                    {
                        OnboardingOptionCard(
                            icon = HealthIcons.NavToday,
                            title = "Explore Demo Data",
                            badge = "READY NOW",
                            description = "Inspect daily recovery synthesis, overnight HRV, " +
                                "sleep breakdown, and multi-day trends using deterministic " +
                                "synthetic athlete data.",
                            actionLabel = "Start Exploring Demo Data",
                            isPrimary = true,
                            onAction = onExploreDemoData
                        )
                    },
                    {
                        OnboardingOptionCard(
                            icon = HealthIcons.Wearable,
                            title = "Connect a Wearable",
                            badge = "MILESTONES 2–3",
                            description = "Connect Garmin Connect Personal API, Apple HealthKit, " +
                                "Polar AccessLink, or Android Health Connect with hardware-backed " +
                                "encrypted credential storage.",
                            actionLabel = "Preview Wearable Setup",
                            isPrimary = false,
                            onAction = onConnectWearable
                        )
                    }
                )
            )

            LocalOnlyNoticeCard()

            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}

@Composable
private fun OnboardingOptionCard(
    icon: ImageVector,
    title: String,
    badge: String,
    description: String,
    actionLabel: String,
    isPrimary: Boolean,
    onAction: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        ),
        border = BorderStroke(
            width = 1.dp,
            color = if (isPrimary) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.outlineVariant
            }
        )
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(22.dp)
                    )
                }
                StatusBadge(
                    status = if (isPrimary) HealthStatus.Optimal else HealthStatus.Neutral,
                    label = badge
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (isPrimary) {
                Button(
                    onClick = onAction,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(actionLabel)
                }
            } else {
                OutlinedButton(
                    onClick = onAction,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(actionLabel)
                }
            }
        }
    }
}

@Composable
private fun LocalOnlyNoticeCard() {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = "No Cloud Backups by Design",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "OS cloud backup and unencrypted device transfers are disabled to " +
                    "protect sensitive health data. Passphrase-encrypted local backup archives " +
                    "arrive alongside SQLite persistence in Milestone 2.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Preview
@Composable
private fun OnboardingScreenPreview() {
    HealthIsWealthTheme {
        Surface {
            OnboardingScreen(
                appName = "Health is Wealth",
                onExploreDemoData = {},
                onConnectWearable = {},
                onBack = {}
            )
        }
    }
}
