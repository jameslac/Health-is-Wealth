package io.github.jameslac.healthiswealth.feature.dashboard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.jameslac.healthiswealth.core.domain.repository.HealthRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.minus
import kotlinx.datetime.plus

/**
 * Multiplatform [ViewModel] driving the `Today` dashboard strictly against [HealthRepository].
 *
 * Preserves [selectedDate] across fold/unfold transitions and tab switches while keeping top-bar
 * Quick-Stats separately anchored to [HealthRepository.latestDate] via [observeTodayQuickStats].
 */
@OptIn(ExperimentalCoroutinesApi::class)
class TodayViewModel(
    private val healthRepository: HealthRepository,
    private val previewModeFlow: Flow<DashboardPreviewMode> = MutableStateFlow(DashboardPreviewMode.Live),
    private val onResetPreviewMode: (() -> Unit)? = null,
    initialSelectedDateIso: String? = null,
    coroutineScope: CoroutineScope? = null
) : ViewModel() {
    private val explicitSelectedDate = MutableStateFlow(parseIsoLocalDateOrNull(initialSelectedDateIso))
    private val retryTrigger = MutableStateFlow(0)

    val uiState: StateFlow<TodayUiState> = combine(
        explicitSelectedDate,
        healthRepository.latestDate,
        retryTrigger
    ) { selectedOverride, latest, _ ->
        val resolvedSelected = selectedOverride?.coerceAtMost(latest) ?: latest
        resolvedSelected to latest
    }.flatMapLatest { (selected, latest) ->
        val windowStart = selected.minus(TRAILING_WINDOW_OFFSET_DAYS, DateTimeUnit.DAY)
        combine(
            healthRepository.observeDailySnapshot(selected),
            healthRepository.observeSnapshotsInRange(windowStart, selected),
            healthRepository.athleteProfile,
            healthRepository.connectedSources,
            previewModeFlow
        ) { currentSnapshot, trailing, profile, sources, previewMode ->
            TodaySnapshotMapper.map(
                TodaySnapshotMapper.MappingInput(
                    selectedDate = selected,
                    latestDate = latest,
                    currentSnapshot = currentSnapshot,
                    trailingSnapshots = trailing,
                    profile = profile,
                    connectedSources = sources,
                    previewMode = previewMode
                )
            )
        }.catch { throwable ->
            val fallbackSnapshot = runCatching { healthRepository.getDailySnapshot(selected) }.getOrNull()
            if (fallbackSnapshot != null) {
                emit(
                    TodaySnapshotMapper.map(
                        TodaySnapshotMapper.MappingInput(
                            selectedDate = selected,
                            latestDate = latest,
                            currentSnapshot = fallbackSnapshot,
                            trailingSnapshots = listOf(fallbackSnapshot),
                            profile = healthRepository.getAthleteProfile(),
                            connectedSources = healthRepository.getConnectedSources(),
                            previewMode = DashboardPreviewMode.SyncError,
                            repositoryErrorMessage = throwable.message ?: "Unable to refresh health snapshot."
                        )
                    )
                )
            } else {
                emit(
                    TodayUiState(
                        header = null,
                        body = TodayBodyState.EmptyDay(
                            emptyTitle = "Unable to load daily health records",
                            emptyDescription = throwable.message ?: "Check local database status and retry."
                        )
                    )
                )
            }
        }
    }.stateIn(
        scope = coroutineScope ?: viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = TodayUiState(
            header = null,
            body = TodayBodyState.Loading
        )
    )

    val selectedDateIso: Flow<String?> = uiState.map { state ->
        state.header?.selectedDate?.toString()
    }

    fun stepPreviousDay() {
        val current = uiState.value.header?.selectedDate ?: return
        explicitSelectedDate.value = current.minus(1, DateTimeUnit.DAY)
    }

    fun stepNextDay() {
        val header = uiState.value.header ?: return
        if (header.selectedDate < header.latestDate) {
            val next = header.selectedDate.plus(1, DateTimeUnit.DAY)
            explicitSelectedDate.value = if (next >= header.latestDate) null else next
        }
    }

    fun jumpToToday() {
        explicitSelectedDate.value = null
        onResetPreviewMode?.invoke()
    }

    fun selectDate(date: LocalDate) {
        val latest = uiState.value.header?.latestDate
        explicitSelectedDate.value = if (latest != null && date >= latest) null else date
    }

    fun retry() {
        onResetPreviewMode?.invoke()
        retryTrigger.update { it + 1 }
    }

    companion object {
        private const val STOP_TIMEOUT_MILLIS = 5_000L
        private const val TRAILING_WINDOW_OFFSET_DAYS = 6

        /**
         * Reactive stream of Quick-Stats badges permanently anchored to **Today** (`latestDate`)
         * so the persistent top bar never shows stale past-day numbers when browsing history.
         */
        fun observeTodayQuickStats(healthRepository: HealthRepository): Flow<List<DashboardQuickStatUiModel>> =
            healthRepository.latestDate.flatMapLatest { latest ->
                combine(
                    healthRepository.observeDailySnapshot(latest),
                    healthRepository.athleteProfile
                ) { todaySnapshot, profile ->
                    QuickStatsMapper.mapTodayQuickStats(
                        todaySnapshot = todaySnapshot,
                        profile = profile
                    )
                }
            }

        internal fun parseIsoLocalDateOrNull(iso: String?): LocalDate? = iso?.takeIf { it.isNotBlank() }?.let { raw ->
            runCatching { LocalDate.parse(raw) }.getOrNull()
        }
    }
}
