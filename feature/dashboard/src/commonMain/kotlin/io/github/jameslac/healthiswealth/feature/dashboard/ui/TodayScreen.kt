package io.github.jameslac.healthiswealth.feature.dashboard.ui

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.jameslac.healthiswealth.core.designsystem.component.AdaptivePageContainer
import io.github.jameslac.healthiswealth.core.designsystem.component.EmptyState
import io.github.jameslac.healthiswealth.core.designsystem.component.ErrorBanner
import io.github.jameslac.healthiswealth.core.designsystem.component.LoadingSkeleton
import io.github.jameslac.healthiswealth.core.designsystem.foundation.HealthCategory
import io.github.jameslac.healthiswealth.core.designsystem.foundation.HealthIcons
import io.github.jameslac.healthiswealth.core.designsystem.foundation.HealthStatus
import io.github.jameslac.healthiswealth.core.designsystem.theme.HealthIsWealthTheme
import io.github.jameslac.healthiswealth.core.designsystem.theme.HealthTheme
import io.github.jameslac.healthiswealth.core.designsystem.theme.SurfacePalettePreset
import io.github.jameslac.healthiswealth.core.designsystem.theme.TodayLayoutPreset
import io.github.jameslac.healthiswealth.core.domain.model.profile.QuickStatMetricIds
import io.github.jameslac.healthiswealth.core.domain.repository.HealthRepository
import io.github.jameslac.healthiswealth.feature.dashboard.DashboardPreviewMode
import io.github.jameslac.healthiswealth.feature.dashboard.HeroContributorChipUiModel
import io.github.jameslac.healthiswealth.feature.dashboard.HeroSynthesisUiModel
import io.github.jameslac.healthiswealth.feature.dashboard.PillarGaugeUiModel
import io.github.jameslac.healthiswealth.feature.dashboard.SecondaryVitalChipUiModel
import io.github.jameslac.healthiswealth.feature.dashboard.TodayBodyState
import io.github.jameslac.healthiswealth.feature.dashboard.TodayDateHeaderUiModel
import io.github.jameslac.healthiswealth.feature.dashboard.TodayDemoChipUiModel
import io.github.jameslac.healthiswealth.feature.dashboard.TodayUiState
import io.github.jameslac.healthiswealth.feature.dashboard.TodayViewModel
import io.github.jameslac.healthiswealth.feature.dashboard.VendorSignalItemUiModel
import io.github.jameslac.healthiswealth.feature.dashboard.VendorSignalVisualUiModel
import io.github.jameslac.healthiswealth.feature.dashboard.VendorSignalsSectionUiModel
import io.github.jameslac.healthiswealth.feature.dashboard.VitalMicroVisualUiModel
import io.github.jameslac.healthiswealth.feature.dashboard.VitalTileUiModel
import io.github.jameslac.healthiswealth.feature.dashboard.WorkoutRowUiModel
import io.github.jameslac.healthiswealth.feature.dashboard.WorkoutZoneShareUiModel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.datetime.LocalDate

/**
 * Stateful Navigation 3 destination composable for `TodayRoute` wired to [HealthRepository] via
 * [TodayViewModel], preserving `selectedDate` across fold/unfold transitions and process death.
 */
@Composable
fun TodayRouteScreen(
    healthRepository: HealthRepository,
    onMetricClick: (String) -> Unit,
    onWorkoutClick: (String) -> Unit,
    modifier: Modifier = Modifier,
    onMetricClickWithDate: ((metricId: String, anchorDateIso: String?) -> Unit)? = null,
    demoChip: TodayDemoChipUiModel? = null,
    previewModeFlow: Flow<DashboardPreviewMode> = MutableStateFlow(DashboardPreviewMode.Live),
    onResetPreviewMode: (() -> Unit)? = null,
    jumpToTodayRequests: Flow<Unit> = emptyFlow(),
    scrollToTopRequests: Flow<Unit> = emptyFlow(),
    onViewingPastDateChange: ((Boolean) -> Unit)? = null,
    viewModel: TodayViewModel = viewModel {
        TodayViewModel(
            healthRepository = healthRepository,
            previewModeFlow = previewModeFlow,
            onResetPreviewMode = onResetPreviewMode
        )
    }
) {
    var savedSelectedDateIso by rememberSaveable { mutableStateOf("") }
    var restoredInitialDate by rememberSaveable { mutableStateOf(false) }
    val uiState by viewModel.uiState.collectAsState()

    LaunchedEffect(viewModel) {
        if (!restoredInitialDate && savedSelectedDateIso.isNotBlank()) {
            TodayViewModel.parseIsoLocalDateOrNull(savedSelectedDateIso)?.let(viewModel::selectDate)
        }
        restoredInitialDate = true
    }

    LaunchedEffect(uiState.header?.selectedDate, uiState.header?.latestDate) {
        val header = uiState.header ?: return@LaunchedEffect
        savedSelectedDateIso = if (header.isViewingPastDate) header.selectedDate.toString() else ""
        onViewingPastDateChange?.invoke(header.isViewingPastDate)
    }

    LaunchedEffect(jumpToTodayRequests) {
        jumpToTodayRequests.collect {
            viewModel.jumpToToday()
        }
    }

    TodayScreen(
        uiState = uiState,
        onStepPreviousDay = viewModel::stepPreviousDay,
        onStepNextDay = viewModel::stepNextDay,
        onJumpToToday = viewModel::jumpToToday,
        onRetry = viewModel::retry,
        onMetricClick = { metricId ->
            val pastAnchorIso = uiState.header?.takeIf { it.isViewingPastDate }?.selectedDate?.toString()
            if (onMetricClickWithDate != null) {
                onMetricClickWithDate(metricId, pastAnchorIso)
            } else {
                onMetricClick(metricId)
            }
        },
        onWorkoutClick = onWorkoutClick,
        demoChip = demoChip,
        scrollToTopRequests = scrollToTopRequests,
        modifier = modifier
    )
}

/**
 * Stateless adaptive `Today` dashboard rendering single-column mobile (`< 600.dp`) and centered
 * `~960.dp` 2-column foldable (`>= 600.dp`) layouts across all three [TodayLayoutPreset] styles.
 */
@Composable
fun TodayScreen(
    uiState: TodayUiState,
    onStepPreviousDay: () -> Unit,
    onStepNextDay: () -> Unit,
    onJumpToToday: () -> Unit,
    onRetry: () -> Unit,
    onMetricClick: (String) -> Unit,
    onWorkoutClick: (String) -> Unit,
    modifier: Modifier = Modifier,
    demoChip: TodayDemoChipUiModel? = null,
    scrollToTopRequests: Flow<Unit> = emptyFlow()
) {
    val scrollState = rememberScrollState()
    val layoutPreset = HealthTheme.config.todayLayoutPreset

    LaunchedEffect(scrollToTopRequests) {
        scrollToTopRequests.collect {
            scrollState.animateScrollTo(0)
        }
    }

    AdaptivePageContainer(
        verticalPadding = 18.dp,
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
    ) { widthClass ->
        val useTwoColumns = widthClass.useTwoColumnLayout

        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            if (uiState.header != null) {
                TodayDateHeader(
                    header = uiState.header,
                    demoChip = demoChip,
                    onStepPreviousDay = onStepPreviousDay,
                    onStepNextDay = onStepNextDay
                )
            }

            when (val body = uiState.body) {
                TodayBodyState.Loading -> TodayLoadingSkeleton(useTwoColumns = useTwoColumns)
                is TodayBodyState.EmptyDay -> {
                    EmptyState(
                        icon = HealthIcons.EmptyTray,
                        title = body.emptyTitle,
                        description = body.emptyDescription,
                        actionLabel = if (uiState.header?.isViewingPastDate == true) {
                            "Jump to Today"
                        } else {
                            "Refresh"
                        },
                        onActionClick = if (uiState.header?.isViewingPastDate == true) {
                            onJumpToToday
                        } else {
                            onRetry
                        }
                    )
                }
                is TodayBodyState.Ready -> {
                    TodayReadyBody(
                        body = body,
                        overlapSummary = uiState.header?.overlapSummary,
                        layoutPreset = layoutPreset,
                        useTwoColumns = useTwoColumns,
                        onRetry = onRetry,
                        onMetricClick = onMetricClick,
                        onWorkoutClick = onWorkoutClick
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}

@Composable
private fun TodayDateHeader(
    header: TodayDateHeaderUiModel,
    demoChip: TodayDemoChipUiModel?,
    onStepPreviousDay: () -> Unit,
    onStepNextDay: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    text = header.titleText,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.alignByBaseline()
                )
                Text(
                    text = header.relativeLabel,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = if (header.isViewingPastDate) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    maxLines = 1,
                    modifier = Modifier.alignByBaseline()
                )
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                DateStepButton(
                    icon = HealthIcons.ChevronLeft,
                    contentDescription = "Previous day",
                    enabled = true,
                    onClick = onStepPreviousDay
                )
                DateStepButton(
                    icon = HealthIcons.ChevronRight,
                    contentDescription = "Next day",
                    enabled = header.canStepForward,
                    onClick = onStepNextDay
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = header.provenanceText,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )

            if (demoChip != null) {
                DemoFeedHeaderPill(demoChip = demoChip)
            }
        }
    }
}

@Composable
private fun DateStepButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    enabled: Boolean,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(9.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
        modifier = Modifier
            .size(32.dp)
            .semantics {
                role = Role.Button
                this.contentDescription = contentDescription
            }
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (enabled) {
                    MaterialTheme.colorScheme.onSurface
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
                },
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

@Composable
private fun DemoFeedHeaderPill(demoChip: TodayDemoChipUiModel) {
    Surface(
        onClick = demoChip.onOpenDemoControls,
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
        modifier = Modifier
            .height(26.dp)
            .semantics(mergeDescendants = true) {
                role = Role.Button
                contentDescription =
                    "Demo data scenario: ${demoChip.activeFeedLabel}. Double-tap to switch sample feeds."
            }
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary)
            )
            Text(
                text = "Demo: ${demoChip.activeFeedLabel}",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun TodayReadyBody(
    body: TodayBodyState.Ready,
    overlapSummary: String?,
    layoutPreset: TodayLayoutPreset,
    useTwoColumns: Boolean,
    onRetry: () -> Unit,
    onMetricClick: (String) -> Unit,
    onWorkoutClick: (String) -> Unit
) {
    if (body.syncErrorMessage != null) {
        ErrorBanner(
            title = "Sync interrupted",
            message = body.syncErrorMessage,
            onRetry = onRetry
        )
    }

    if (useTwoColumns) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(18.dp),
            verticalAlignment = Alignment.Top
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    DashboardSectionOverline(title = "Daily Synthesis")
                    TodayHeroSynthesisSection(
                        hero = body.hero,
                        layoutPreset = layoutPreset,
                        onMetricClick = onMetricClick
                    )
                }
                if (body.vendorSignals != null) {
                    VendorSignalsSection(
                        section = body.vendorSignals,
                        layoutPreset = layoutPreset,
                        onMetricClick = onMetricClick
                    )
                } else {
                    TodayWorkoutsSection(
                        workouts = body.workouts,
                        overlapSummary = overlapSummary,
                        layoutPreset = layoutPreset,
                        onWorkoutClick = onWorkoutClick
                    )
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                CoreVitalsGridSection(
                    vitals = body.coreVitals,
                    layoutPreset = layoutPreset,
                    onMetricClick = onMetricClick
                )
                SecondaryVitalsSection(
                    chips = body.secondaryVitals,
                    layoutPreset = layoutPreset,
                    onMetricClick = onMetricClick
                )
                if (body.vendorSignals != null) {
                    TodayWorkoutsSection(
                        workouts = body.workouts,
                        overlapSummary = overlapSummary,
                        layoutPreset = layoutPreset,
                        onWorkoutClick = onWorkoutClick
                    )
                }
            }
        }
    } else {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            TodayHeroSynthesisSection(
                hero = body.hero,
                layoutPreset = layoutPreset,
                onMetricClick = onMetricClick
            )
            if (body.vendorSignals != null) {
                VendorSignalsSection(
                    section = body.vendorSignals,
                    layoutPreset = layoutPreset,
                    onMetricClick = onMetricClick
                )
            }
            CoreVitalsGridSection(
                vitals = body.coreVitals,
                layoutPreset = layoutPreset,
                onMetricClick = onMetricClick
            )
            SecondaryVitalsSection(
                chips = body.secondaryVitals,
                layoutPreset = layoutPreset,
                onMetricClick = onMetricClick
            )
            TodayWorkoutsSection(
                workouts = body.workouts,
                overlapSummary = overlapSummary,
                layoutPreset = layoutPreset,
                onWorkoutClick = onWorkoutClick
            )
        }
    }
}

@Composable
private fun TodayLoadingSkeleton(useTwoColumns: Boolean) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        LoadingSkeleton(
            modifier = Modifier
                .fillMaxWidth()
                .height(148.dp),
            shape = MaterialTheme.shapes.medium,
            loadingDescription = "Loading daily health dashboard"
        )
        if (useTwoColumns) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                LoadingSkeleton(
                    modifier = Modifier
                        .weight(1f)
                        .height(110.dp),
                    shape = MaterialTheme.shapes.medium,
                    loadingDescription = null
                )
                LoadingSkeleton(
                    modifier = Modifier
                        .weight(1f)
                        .height(110.dp),
                    shape = MaterialTheme.shapes.medium,
                    loadingDescription = null
                )
            }
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                LoadingSkeleton(
                    modifier = Modifier
                        .weight(1f)
                        .height(104.dp),
                    shape = MaterialTheme.shapes.medium,
                    loadingDescription = null
                )
                LoadingSkeleton(
                    modifier = Modifier
                        .weight(1f)
                        .height(104.dp),
                    shape = MaterialTheme.shapes.medium,
                    loadingDescription = null
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                LoadingSkeleton(
                    modifier = Modifier
                        .weight(1f)
                        .height(104.dp),
                    shape = MaterialTheme.shapes.medium,
                    loadingDescription = null
                )
                LoadingSkeleton(
                    modifier = Modifier
                        .weight(1f)
                        .height(104.dp),
                    shape = MaterialTheme.shapes.medium,
                    loadingDescription = null
                )
            }
            LoadingSkeleton(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(76.dp),
                shape = MaterialTheme.shapes.medium,
                loadingDescription = null
            )
        }
    }
}

@Suppress("MagicNumber", "LongMethod")
private fun buildPreviewReadyUiState(syncError: String? = null): TodayUiState = TodayUiState(
    header = TodayDateHeaderUiModel(
        selectedDate = LocalDate(2027, 1, 1),
        latestDate = LocalDate(2027, 1, 1),
        titleText = "Fri, Jan 1",
        relativeLabel = "Today",
        provenanceText = "Synthetic Forerunner 965 · Synced 19:00",
        overlapSummary = null,
        canStepForward = false
    ),
    body = TodayBodyState.Ready(
        hero = HeroSynthesisUiModel(
            recovery = PillarGaugeUiModel(
                metricId = QuickStatMetricIds.DAILY_RECOVERY,
                label = "Recovery",
                score = 89,
                status = HealthStatus.Optimal,
                statusWord = "Optimal",
                category = HealthCategory.Recovery,
                primaryDeltaText = "HRV +4 ms",
                spokenSummary = "Recovery pillar: 89 out of 100, Optimal."
            ),
            sleep = PillarGaugeUiModel(
                metricId = QuickStatMetricIds.SLEEP_SCORE,
                label = "Sleep",
                score = 86,
                status = HealthStatus.Optimal,
                statusWord = "Optimal",
                category = HealthCategory.Sleep,
                primaryDeltaText = "Duration +3m",
                spokenSummary = "Sleep pillar: 86 out of 100, Optimal."
            ),
            load = PillarGaugeUiModel(
                metricId = QuickStatMetricIds.DAILY_LOAD,
                label = "Day Load",
                score = 78,
                status = HealthStatus.Moderate,
                statusWord = "Steady",
                category = HealthCategory.Load,
                primaryDeltaText = "TRIMP 1.14x",
                spokenSummary = "Day Load pillar: 78 out of 100, Steady."
            ),
            briefingHeadline = "Primed for high-output training",
            confidenceNote = null,
            contributors = listOf(
                HeroContributorChipUiModel("Overnight HRV", "+4 ms"),
                HeroContributorChipUiModel("Resting HR", "-2 bpm"),
                HeroContributorChipUiModel("Sleep Score", "86 / 100"),
                HeroContributorChipUiModel("Sleep Need", "+3m")
            )
        ),
        vendorSignals = VendorSignalsSectionUiModel(
            sectionTitle = "Device Signals",
            sourceAttribution = "Synthetic Forerunner 965",
            items = listOf(
                VendorSignalItemUiModel(
                    metricId = "garmin-bb",
                    title = "Body Battery",
                    formattedValue = "89",
                    unitLabel = "/ 100",
                    statusLabel = "Peak 89",
                    status = HealthStatus.Optimal,
                    category = HealthCategory.Recovery,
                    visual = VendorSignalVisualUiModel.IntradaySparkline(
                        points = listOf(58f, 70f, 82f, 89f, 76f, 62f, 49f, 39f),
                        minScale = 0f,
                        maxScale = 100f,
                        startFootnote = "Charged +31 · Drained -50",
                        endFootnote = "End 39"
                    ),
                    spokenSummary = "Body Battery: 89 / 100."
                ),
                VendorSignalItemUiModel(
                    metricId = "garmin-stress",
                    title = "Stress",
                    formattedValue = "24",
                    unitLabel = "/ 100",
                    statusLabel = "Low",
                    status = HealthStatus.Optimal,
                    category = HealthCategory.Vitals,
                    visual = VendorSignalVisualUiModel.BoundedBar(
                        progressFraction = 0.24f,
                        footnote = "Low"
                    ),
                    spokenSummary = "Stress: 24 / 100. Low."
                )
            )
        ),
        coreVitals = listOf(
            VitalTileUiModel(
                metricId = QuickStatMetricIds.OVERNIGHT_HRV,
                title = "Overnight HRV",
                value = "66",
                unit = "ms",
                trailingHeaderText = null,
                deltaOrSubtext = "+4 ms vs 62 ms 7d",
                category = HealthCategory.Vitals,
                status = HealthStatus.Optimal,
                microVisual = VitalMicroVisualUiModel.RangeAndSpark(
                    markerFraction = 0.74f,
                    bandStartFraction = 0.25f,
                    bandEndFraction = 0.75f,
                    trailingSparkValues = listOf(60f, 62f, 59f, 63f, 61f, 64f, 66f)
                ),
                spokenSummary = "Overnight HRV: 66 ms."
            ),
            VitalTileUiModel(
                metricId = QuickStatMetricIds.RESTING_HR,
                title = "Resting HR",
                value = "49",
                unit = "bpm",
                trailingHeaderText = null,
                deltaOrSubtext = "-2 bpm vs 51 bpm 7d",
                category = HealthCategory.Vitals,
                status = HealthStatus.Optimal,
                microVisual = VitalMicroVisualUiModel.RangeAndSpark(
                    markerFraction = 0.24f,
                    bandStartFraction = 0.25f,
                    bandEndFraction = 0.75f,
                    trailingSparkValues = listOf(52f, 51f, 52f, 50f, 51f, 50f, 49f)
                ),
                spokenSummary = "Resting HR: 49 bpm."
            ),
            VitalTileUiModel(
                metricId = QuickStatMetricIds.SLEEP_DURATION,
                title = "Sleep",
                value = "7h 48m",
                unit = null,
                trailingHeaderText = "95% eff",
                deltaOrSubtext = "Deep 1h 38m · REM 1h 47m",
                category = HealthCategory.Sleep,
                status = HealthStatus.Optimal,
                microVisual = VitalMicroVisualUiModel.SleepStagesAndSpark(
                    deepFraction = 0.21f,
                    remFraction = 0.23f,
                    lightFraction = 0.51f,
                    awakeFraction = 0.05f,
                    trailingSparkValues = listOf(7.2f, 7.5f, 6.9f, 7.6f, 7.4f, 7.7f, 7.8f)
                ),
                spokenSummary = "Sleep: 7h 48m."
            ),
            VitalTileUiModel(
                metricId = QuickStatMetricIds.DAILY_STEPS,
                title = "Steps & Energy",
                value = "9,840",
                unit = null,
                trailingHeaderText = "766 kcal",
                deltaOrSubtext = "15.9 km · 98% of 10k rhythm",
                category = HealthCategory.Load,
                status = HealthStatus.Optimal,
                microVisual = VitalMicroVisualUiModel.ProgressAndSpark(
                    progressFraction = 0.98f,
                    trailingSparkValues = listOf(8400f, 7200f, 11300f, 6900f, 9400f, 13800f, 9840f)
                ),
                spokenSummary = "Steps: 9,840."
            )
        ),
        secondaryVitals = listOf(
            SecondaryVitalChipUiModel(QuickStatMetricIds.RESPIRATION_RATE, "Resp", "14.9 brpm", false, "Resp 14.9"),
            SecondaryVitalChipUiModel(QuickStatMetricIds.SPO2, "SpO2", "97%", false, "SpO2 97%"),
            SecondaryVitalChipUiModel(QuickStatMetricIds.SKIN_TEMP_DELTA, "Skin Temp", "+0.00°C", false, "Temp 0")
        ),
        workouts = listOf(
            WorkoutRowUiModel(
                workoutId = "w1",
                sportTag = "RUN",
                title = "Threshold Tempo Run",
                durationText = "48m",
                metaSummary = "8.6 km · 164 bpm avg · 512 kcal",
                zoneShares = listOf(
                    WorkoutZoneShareUiModel(1, 0.08f),
                    WorkoutZoneShareUiModel(2, 0.22f),
                    WorkoutZoneShareUiModel(3, 0.26f),
                    WorkoutZoneShareUiModel(4, 0.36f),
                    WorkoutZoneShareUiModel(5, 0.08f)
                ),
                spokenSummary = "Threshold Tempo Run, 48m."
            )
        ),
        syncErrorMessage = syncError
    )
)

@Preview
@Composable
private fun TodayEditorialDarkPreview() {
    HealthIsWealthTheme(
        darkTheme = true,
        surfacePreset = SurfacePalettePreset.Midnight,
        todayLayoutPreset = TodayLayoutPreset.Editorial
    ) {
        Surface {
            TodayScreen(
                uiState = buildPreviewReadyUiState(),
                onStepPreviousDay = {},
                onStepNextDay = {},
                onJumpToToday = {},
                onRetry = {},
                onMetricClick = {},
                onWorkoutClick = {},
                demoChip = TodayDemoChipUiModel("Garmin", {})
            )
        }
    }
}

@Preview
@Composable
private fun TodayChronoLightPreview() {
    HealthIsWealthTheme(
        darkTheme = false,
        surfacePreset = SurfacePalettePreset.Slate,
        todayLayoutPreset = TodayLayoutPreset.Chrono
    ) {
        Surface {
            TodayScreen(
                uiState = buildPreviewReadyUiState(),
                onStepPreviousDay = {},
                onStepNextDay = {},
                onJumpToToday = {},
                onRetry = {},
                onMetricClick = {},
                onWorkoutClick = {}
            )
        }
    }
}

@Preview(widthDp = 780, heightDp = 720)
@Composable
private fun TodayFoldableBentoPreview() {
    HealthIsWealthTheme(
        darkTheme = true,
        surfacePreset = SurfacePalettePreset.Slate,
        todayLayoutPreset = TodayLayoutPreset.Bento
    ) {
        Surface {
            TodayScreen(
                uiState = buildPreviewReadyUiState(syncError = "Network timeout — showing cached local snapshot."),
                onStepPreviousDay = {},
                onStepNextDay = {},
                onJumpToToday = {},
                onRetry = {},
                onMetricClick = {},
                onWorkoutClick = {}
            )
        }
    }
}
