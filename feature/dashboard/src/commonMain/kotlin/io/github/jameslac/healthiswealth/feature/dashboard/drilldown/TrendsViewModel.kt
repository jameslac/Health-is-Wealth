package io.github.jameslac.healthiswealth.feature.dashboard.drilldown

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.jameslac.healthiswealth.core.domain.repository.HealthRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.minus

/**
 * Multiplatform [ViewModel] driving the `Trends` multi-metric overview tab across `7D`, `30D`,
 * and `90D` windows against [HealthRepository].
 */
@OptIn(ExperimentalCoroutinesApi::class)
class TrendsViewModel(
    private val healthRepository: HealthRepository,
    initialWindow: TrendWindow = TrendWindow.THIRTY_DAYS,
    coroutineScope: CoroutineScope? = null
) : ViewModel() {
    private val selectedWindowFlow = MutableStateFlow(initialWindow)

    val uiState: StateFlow<TrendsUiState> = combine(
        selectedWindowFlow,
        healthRepository.latestDate
    ) { window, latestDate ->
        window to latestDate
    }.flatMapLatest { (window, latestDate) ->
        val windowStart = latestDate.minus(window.trailingOffsetDays, DateTimeUnit.DAY)
        val priorEnd = windowStart.minus(1, DateTimeUnit.DAY)
        val priorStart = priorEnd.minus(window.trailingOffsetDays, DateTimeUnit.DAY)

        combine(
            healthRepository.observeSnapshotsInRange(windowStart, latestDate),
            healthRepository.observeSnapshotsInRange(priorStart, priorEnd),
            healthRepository.athleteProfile,
            healthRepository.connectedSources
        ) { windowSnapshots, priorSnapshots, profile, connectedSources ->
            TrendsMapper.map(
                latestDate = latestDate,
                window = window,
                windowSnapshots = windowSnapshots,
                priorSnapshots = priorSnapshots,
                profile = profile,
                connectedSources = connectedSources
            )
        }
    }.stateIn(
        scope = coroutineScope ?: viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = TrendsUiState(selectedWindow = initialWindow, isLoading = true)
    )

    fun selectWindow(window: TrendWindow) {
        selectedWindowFlow.value = window
    }

    companion object {
        private const val STOP_TIMEOUT_MILLIS = 5_000L
    }
}
