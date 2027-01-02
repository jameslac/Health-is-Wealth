package io.github.jameslac.healthiswealth.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.jameslac.healthiswealth.core.designsystem.component.GroupedInsetSection
import io.github.jameslac.healthiswealth.core.designsystem.component.HealthSegmentedControl
import io.github.jameslac.healthiswealth.core.domain.demo.DemoVendorProfile
import io.github.jameslac.healthiswealth.feature.dashboard.DashboardPreviewMode
import io.github.jameslac.healthiswealth.settings.DemoProfileSelectionRow

/**
 * 1-tap Demo Mode modal sheet launched from `Today`'s header pill so testers can switch across the
 * 5 synthetic factor-availability feeds ([DemoVendorProfile]) and UI state simulation modes without
 * navigating into Settings.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun DemoControlsBottomSheet(
    selectedProfile: DemoVendorProfile,
    previewMode: DashboardPreviewMode,
    onSelectProfile: (DemoVendorProfile) -> Unit,
    onSelectPreviewMode: (DashboardPreviewMode) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.background,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "Demo Factor Feed & UI State",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "Test how Today adapts purely to available physiological factors and capabilities.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            GroupedInsetSection(title = "Simulated Data Feed") {
                DemoVendorProfile.entries.forEachIndexed { index, profile ->
                    DemoProfileSelectionRow(
                        profile = profile,
                        isSelected = profile == selectedProfile,
                        showDivider = index < DemoVendorProfile.entries.lastIndex,
                        onClick = {
                            onSelectProfile(profile)
                            if (previewMode != DashboardPreviewMode.Live) {
                                onSelectPreviewMode(DashboardPreviewMode.Live)
                            }
                        }
                    )
                }
            }

            GroupedInsetSection(title = "UI State Simulator") {
                Box(modifier = Modifier.padding(10.dp)) {
                    HealthSegmentedControl(
                        options = DashboardPreviewMode.entries,
                        selectedOption = previewMode,
                        optionLabel = { it.displayName },
                        onOptionSelect = onSelectPreviewMode
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}
