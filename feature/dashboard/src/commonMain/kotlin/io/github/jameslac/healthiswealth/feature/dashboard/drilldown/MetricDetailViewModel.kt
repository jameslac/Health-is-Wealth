package io.github.jameslac.healthiswealth.feature.dashboard.drilldown

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.jameslac.healthiswealth.core.domain.repository.HealthRepository
import io.github.jameslac.healthiswealth.feature.dashboard.TodayViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.minus

/**
 * Multiplatform [ViewModel] driving `MetricDetailRoute(metricId, anchorDateIso)` across `7D`,
 * `30D`, and `90D` windows against [HealthRepository].
 */
@OptIn(ExperimentalCoroutinesApi::class)
class MetricDetailViewModel(
    private val metricId: String,
    private val healthRepository: HealthRepository,
    initialAnchorDateIso: String? = null,
    initialWindow: TrendWindow = TrendWindow.THIRTY_DAYS,
    coroutineScope: CoroutineScope? = null
) : ViewModel() {
    private val selectedWindowFlow = MutableStateFlow(initialWindow)
    private val anchorOverrideFlow = MutableStateFlow(TodayViewModel.parseIsoLocalDateOrNull(initialAnchorDateIso))

    val uiState: StateFlow<MetricDetailUiState> = combine(
        selectedWindowFlow,
        anchorOverrideFlow,
        healthRepository.latestDate
    ) { window, anchorOverride, latest ->
        val resolvedAnchor = anchorOverride?.coerceAtMost(latest) ?: latest
        Triple(window, resolvedAnchor, latest)
    }.flatMapLatest { (window, anchorDate, latestDate) ->
        val windowStart = anchorDate.minus(window.trailingOffsetDays, DateTimeUnit.DAY)
        val priorEnd = windowStart.minus(1, DateTimeUnit.DAY)
        val priorStart = priorEnd.minus(window.trailingOffsetDays, DateTimeUnit.DAY)

        combine(
            healthRepository.observeSnapshotsInRange(windowStart, anchorDate),
            healthRepository.observeSnapshotsInRange(priorStart, priorEnd),
            healthRepository.athleteProfile
        ) { windowSnapshots, priorSnapshots, profile ->
            MetricDetailMapper.map(
                MetricDetailMapper.MappingInput(
                    metricId = metricId,
                    anchorDate = anchorDate,
                    latestDate = latestDate,
                    window = window,
                    windowSnapshots = windowSnapshots,
                    priorSnapshots = priorSnapshots,
                    profile = profile
                )
            )
        }
    }.stateIn(
        scope = coroutineScope ?: viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = MetricDetailUiState(
            selectedWindow = initialWindow,
            body = MetricDetailBodyState.Loading
        )
    )

    fun selectWindow(window: TrendWindow) {
        selectedWindowFlow.value = window
    }

    fun selectAnchorDate(date: LocalDate?) {
        anchorOverrideFlow.value = date
    }

    fun jumpToLatestDate() {
        anchorOverrideFlow.value = null
    }

    companion object {
        private const val STOP_TIMEOUT_MILLIS = 5_000L
    }
}
