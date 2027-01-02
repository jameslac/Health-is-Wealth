package io.github.jameslac.healthiswealth.feature.dashboard.drilldown.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.jameslac.healthiswealth.core.designsystem.component.AdaptivePageContainer
import io.github.jameslac.healthiswealth.core.designsystem.component.EmptyState
import io.github.jameslac.healthiswealth.core.designsystem.component.GroupedInsetSection
import io.github.jameslac.healthiswealth.core.designsystem.component.HealthMetricCard
import io.github.jameslac.healthiswealth.core.designsystem.component.HealthSegmentedControl
import io.github.jameslac.healthiswealth.core.designsystem.component.IntradayCurveChart
import io.github.jameslac.healthiswealth.core.designsystem.component.IntradayCurveChartOptions
import io.github.jameslac.healthiswealth.core.designsystem.component.LineTrendChart
import io.github.jameslac.healthiswealth.core.designsystem.component.LineTrendChartOptions
import io.github.jameslac.healthiswealth.core.designsystem.component.LoadingSkeleton
import io.github.jameslac.healthiswealth.core.designsystem.component.SectionHeader
import io.github.jameslac.healthiswealth.core.designsystem.component.SleepStageTimeline
import io.github.jameslac.healthiswealth.core.designsystem.component.SleepStageTimelineOptions
import io.github.jameslac.healthiswealth.core.designsystem.foundation.colors
import io.github.jameslac.healthiswealth.core.designsystem.theme.HealthTheme
import io.github.jameslac.healthiswealth.core.domain.repository.HealthRepository
import io.github.jameslac.healthiswealth.feature.dashboard.drilldown.DailyMetricBreakdownRowUiModel
import io.github.jameslac.healthiswealth.feature.dashboard.drilldown.MetricCompanionChartUiModel
import io.github.jameslac.healthiswealth.feature.dashboard.drilldown.MetricDetailBodyState
import io.github.jameslac.healthiswealth.feature.dashboard.drilldown.MetricDetailUiState
import io.github.jameslac.healthiswealth.feature.dashboard.drilldown.MetricDetailViewModel
import io.github.jameslac.healthiswealth.feature.dashboard.drilldown.MetricStatCellUiModel
import io.github.jameslac.healthiswealth.feature.dashboard.drilldown.TrendWindow

private const val INITIAL_BREAKDOWN_ROWS = 14

/**
 * Stateful Navigation 3 screen for `MetricDetailRoute(metricId, anchorDateIso)`.
 */
@Composable
fun MetricDetailRouteScreen(
    metricId: String,
    healthRepository: HealthRepository,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    anchorDateIso: String? = null,
    viewModel: MetricDetailViewModel = viewModel(key = "$metricId:${anchorDateIso.orEmpty()}") {
        MetricDetailViewModel(
            metricId = metricId,
            healthRepository = healthRepository,
            initialAnchorDateIso = anchorDateIso
        )
    }
) {
    var savedWindowLabel by rememberSaveable(metricId) { mutableStateOf(TrendWindow.THIRTY_DAYS.label) }
    val uiState by viewModel.uiState.collectAsState()

    LaunchedEffect(savedWindowLabel) {
        val target = TrendWindow.fromLabel(savedWindowLabel)
        if (uiState.selectedWindow != target) {
            viewModel.selectWindow(target)
        }
    }

    MetricDetailScreen(
        uiState = uiState,
        onSelectWindow = { window ->
            savedWindowLabel = window.label
            viewModel.selectWindow(window)
        },
        onJumpToLatestDate = viewModel::jumpToLatestDate,
        onBack = onBack,
        modifier = modifier
    )
}

/**
 * Stateless adaptive `Metric Detail` screen rendering `7D / 30D / 90D` interactive [LineTrendChart],
 * rolling baseline comparison grid, optional [SleepStageTimeline] / [IntradayCurveChart] companion
 * session view, Two-Tier domain context, and source-badged daily raw breakdown rows.
 */
@Composable
fun MetricDetailScreen(
    uiState: MetricDetailUiState,
    onSelectWindow: (TrendWindow) -> Unit,
    onJumpToLatestDate: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scrollState = rememberScrollState()
    val headerTitle = (uiState.body as? MetricDetailBodyState.Ready)?.title ?: "Metric Detail"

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
            DrillDownBackHeader(
                title = headerTitle,
                onBack = onBack
            )

            HealthSegmentedControl(
                options = TrendWindow.entries,
                selectedOption = uiState.selectedWindow,
                optionLabel = { it.label },
                onOptionSelect = onSelectWindow,
                useTabularNumerals = true
            )

            when (val body = uiState.body) {
                MetricDetailBodyState.Loading -> {
                    LoadingSkeleton(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(220.dp),
                        shape = MaterialTheme.shapes.medium,
                        loadingDescription = "Loading metric trend detail"
                    )
                }
                is MetricDetailBodyState.NotFound -> {
                    EmptyState(
                        title = "Metric not available in active feed",
                        description = body.message,
                        actionLabel = "Go Back",
                        onActionClick = onBack
                    )
                }
                is MetricDetailBodyState.Ready -> {
                    MetricDetailReadyContent(
                        body = body,
                        window = uiState.selectedWindow,
                        useTwoColumns = useTwoColumns,
                        onJumpToLatestDate = onJumpToLatestDate
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}

@Composable
private fun MetricDetailReadyContent(
    body: MetricDetailBodyState.Ready,
    window: TrendWindow,
    useTwoColumns: Boolean,
    onJumpToLatestDate: () -> Unit
) {
    if (body.isHistoricalAnchor) {
        HistoricalAnchorNoticeBar(
            anchorDateLabel = body.anchorDateLabel,
            onJumpToLatestDate = onJumpToLatestDate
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
                MetricHeadlineAndTrendSection(body = body, window = window)
                if (body.companionChart != null) {
                    MetricCompanionChartCard(body = body, companion = body.companionChart)
                }
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                BaselineComparisonGridCard(cells = body.comparisonCells)
                TwoTierExplanationCard(body = body)
                DailyRawBreakdownSection(rows = body.dailyBreakdown, windowLabel = window.label)
            }
        }
    } else {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            MetricHeadlineAndTrendSection(body = body, window = window)
            BaselineComparisonGridCard(cells = body.comparisonCells)
            if (body.companionChart != null) {
                MetricCompanionChartCard(body = body, companion = body.companionChart)
            }
            TwoTierExplanationCard(body = body)
            DailyRawBreakdownSection(rows = body.dailyBreakdown, windowLabel = window.label)
        }
    }
}

@Composable
private fun HistoricalAnchorNoticeBar(anchorDateLabel: String, onJumpToLatestDate: () -> Unit) {
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Anchored to $anchorDateLabel",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = "Jump to Today",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .clickable(onClick = onJumpToLatestDate)
                    .padding(horizontal = 8.dp, vertical = 4.dp)
                    .semantics { role = Role.Button }
            )
        }
    }
}

@Composable
private fun MetricHeadlineAndTrendSection(body: MetricDetailBodyState.Ready, window: TrendWindow) {
    val accentColor = body.category.colors().accent

    HealthMetricCard(
        title = "${body.title} · ${body.anchorDateLabel}",
        value = body.headlineValue,
        unit = body.headlineUnit,
        category = body.category,
        status = body.headlineStatus,
        statusLabel = body.headlineStatusLabel,
        deltaText = body.headlineDeltaText,
        subtitle = body.sourceSummary
    )

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            SectionHeader(
                title = "${window.label} Trend & Rolling Baseline",
                subtitle = "Tap or drag horizontally to inspect daily readings (◇ marks out-of-band days)"
            )
            LineTrendChart(
                points = body.trendPoints,
                accentColor = accentColor,
                baselineBand = body.baselineBand,
                accessibilitySummary = body.trendAccessibilitySummary,
                options = LineTrendChartOptions(
                    chartHeight = 168.dp,
                    interactive = true,
                    showInspectionBar = true,
                    defaultCalloutText = body.trendCalloutText
                )
            )
        }
    }
}

@Composable
private fun BaselineComparisonGridCard(cells: List<MetricStatCellUiModel>) {
    if (cells.isEmpty()) return
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "ROLLING BASELINE COMPARISON",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.8.sp
                ),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.semantics { heading() }
            )
            for (pair in cells.chunked(2)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(IntrinsicSize.Min),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ComparisonStatTile(cell = pair[0], modifier = Modifier.weight(1f).fillMaxHeight())
                    if (pair.size > 1) {
                        ComparisonStatTile(cell = pair[1], modifier = Modifier.weight(1f).fillMaxHeight())
                    } else {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun ComparisonStatTile(cell: MetricStatCellUiModel, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surfaceContainer
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Text(
                text = cell.label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = cell.value,
                style = HealthTheme.numericTypography.compactMetric.copy(fontSize = 17.sp),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (!cell.supportingText.isNullOrBlank()) {
                Text(
                    text = cell.supportingText,
                    style = HealthTheme.numericTypography.chartAxis,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun MetricCompanionChartCard(body: MetricDetailBodyState.Ready, companion: MetricCompanionChartUiModel) {
    val accent = body.category.colors().accent
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            when (companion) {
                is MetricCompanionChartUiModel.SleepHypnogram -> {
                    SectionHeader(title = companion.sectionTitle, subtitle = companion.sectionSubtitle)
                    SleepStageTimeline(
                        blocks = companion.blocks,
                        sleepStartLabel = companion.sleepStartLabel,
                        midSleepLabel = companion.midSleepLabel,
                        wakeTimeLabel = companion.wakeTimeLabel,
                        accessibilitySummary = companion.accessibilitySummary,
                        options = SleepStageTimelineOptions(
                            interactive = true,
                            defaultCalloutText = companion.defaultCalloutText,
                            stageTotals = companion.stageTotals
                        )
                    )
                    if (!companion.napCallout.isNullOrBlank()) {
                        Text(
                            text = companion.napCallout,
                            style = MaterialTheme.typography.labelMedium,
                            color = HealthTheme.colors.sleep.accent
                        )
                    }
                }
                is MetricCompanionChartUiModel.IntradayCurve -> {
                    SectionHeader(title = companion.sectionTitle, subtitle = companion.sectionSubtitle)
                    IntradayCurveChart(
                        points = companion.points,
                        accentColor = accent,
                        accessibilitySummary = companion.accessibilitySummary,
                        options = IntradayCurveChartOptions(
                            interactive = true,
                            fixedScaleMin = companion.fixedScaleMin,
                            fixedScaleMax = companion.fixedScaleMax,
                            defaultCalloutText = companion.defaultCalloutText,
                            referenceLines = companion.referenceLines
                        )
                    )
                }
            }
        }
    }
}

@Composable
private fun TwoTierExplanationCard(body: MetricDetailBodyState.Ready) {
    GroupedInsetSection(title = body.tierBadge.shortTag) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = body.domainNotes,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            for (contributor in body.contributorItems) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = contributor.label,
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        if (!contributor.supportingText.isNullOrBlank()) {
                            Text(
                                text = contributor.supportingText,
                                style = HealthTheme.numericTypography.chartAxis,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = contributor.value,
                        style = HealthTheme.numericTypography.tableValue,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
    }
}

@Composable
private fun DailyRawBreakdownSection(rows: List<DailyMetricBreakdownRowUiModel>, windowLabel: String) {
    if (rows.isEmpty()) return
    var showAllRows by rememberSaveable(windowLabel, rows.size) { mutableStateOf(false) }
    val visibleRows = if (showAllRows || rows.size <= INITIAL_BREAKDOWN_ROWS) {
        rows
    } else {
        rows.take(INITIAL_BREAKDOWN_ROWS)
    }

    GroupedInsetSection(title = "Daily Raw Breakdown (${rows.size} Recorded)") {
        visibleRows.forEachIndexed { index, row ->
            DailyBreakdownRowItem(
                row = row,
                showDivider = index < visibleRows.lastIndex || visibleRows.size < rows.size
            )
        }
        if (visibleRows.size < rows.size) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { showAllRows = true }
                    .padding(vertical = 12.dp, horizontal = 14.dp)
                    .semantics { role = Role.Button },
                horizontalArrangement = Arrangement.Center
            ) {
                Text(
                    text = "Show all ${rows.size} recorded days",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

@Composable
private fun DailyBreakdownRowItem(row: DailyMetricBreakdownRowUiModel, showDivider: Boolean) {
    val statusColors = row.status.colors()
    val spoken = "${row.dateLabel}: ${row.formattedValue}, ${row.deltaOrStatusText}. Source: ${row.sourceBadge}."
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 11.dp)
                .semantics(mergeDescendants = true) { contentDescription = spoken },
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = row.status.icon,
                        contentDescription = null,
                        tint = statusColors.accent,
                        modifier = Modifier.size(13.dp)
                    )
                    Text(
                        text = row.dateLabel,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = if (row.isAnchorDate) FontWeight.Bold else FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                Text(
                    text = row.deltaOrStatusText,
                    style = HealthTheme.numericTypography.chartAxis,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.width(10.dp))

            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(
                    text = row.formattedValue,
                    style = HealthTheme.numericTypography.tableValue,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Surface(
                    shape = RoundedCornerShape(5.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh
                ) {
                    Text(
                        text = row.sourceBadge,
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }
        }
        if (showDivider) {
            HorizontalDivider(
                modifier = Modifier.padding(start = 14.dp),
                thickness = 1.dp,
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
            )
        }
    }
}
