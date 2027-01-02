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
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.minus

private const val WORKOUT_ARCHIVE_OFFSET_DAYS = 89
private const val CATALOG_LOOKBACK_OFFSET_DAYS = 29
private const val STOP_TIMEOUT_MS = 5_000L

/**
 * Multiplatform [ViewModel] driving the full `Workout Log` screen with live sport filtering.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class WorkoutLogViewModel(private val healthRepository: HealthRepository, coroutineScope: CoroutineScope? = null) :
    ViewModel() {
    private val selectedFilterFlow = MutableStateFlow(WorkoutSportFilter.ALL)

    val uiState: StateFlow<WorkoutLogUiState> = healthRepository.latestDate
        .flatMapLatest { latestDate ->
            val startDate = latestDate.minus(WORKOUT_ARCHIVE_OFFSET_DAYS, DateTimeUnit.DAY)
            combine(
                healthRepository.observeSnapshotsInRange(startDate, latestDate),
                healthRepository.athleteProfile,
                selectedFilterFlow
            ) { snapshots, profile, filter ->
                val allWorkoutsDesc = snapshots
                    .sortedByDescending { it.date }
                    .flatMap { it.workouts }
                WorkoutDrillDownMapper.mapWorkoutLog(
                    allWorkoutsDesc = allWorkoutsDesc,
                    selectedFilter = filter,
                    profile = profile
                )
            }
        }
        .stateIn(
            scope = coroutineScope ?: viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            initialValue = WorkoutLogUiState(isLoading = true)
        )

    fun selectFilter(filter: WorkoutSportFilter) {
        selectedFilterFlow.value = filter
    }
}

/**
 * Multiplatform [ViewModel] driving `WorkoutDetailRoute(workoutId)` against [HealthRepository].
 */
@OptIn(ExperimentalCoroutinesApi::class)
class WorkoutDetailViewModel(
    private val workoutId: String,
    private val healthRepository: HealthRepository,
    coroutineScope: CoroutineScope? = null
) : ViewModel() {

    val uiState: StateFlow<WorkoutDetailUiState> = combine(
        healthRepository.latestDate,
        healthRepository.connectedSources,
        healthRepository.athleteProfile
    ) { _, _, profile ->
        profile
    }.map { profile ->
        val record = healthRepository.getWorkoutById(workoutId)
        WorkoutDrillDownMapper.mapWorkoutDetail(
            workout = record,
            workoutId = workoutId,
            profile = profile
        )
    }.stateIn(
        scope = coroutineScope ?: viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
        initialValue = WorkoutDetailUiState.Loading
    )
}

/**
 * Multiplatform [ViewModel] driving `More -> All Vitals & Baselines` catalog against [HealthRepository].
 */
@OptIn(ExperimentalCoroutinesApi::class)
class VitalsCatalogViewModel(private val healthRepository: HealthRepository, coroutineScope: CoroutineScope? = null) :
    ViewModel() {

    val uiState: StateFlow<VitalsCatalogUiState> = healthRepository.latestDate
        .flatMapLatest { latestDate ->
            val start = latestDate.minus(CATALOG_LOOKBACK_OFFSET_DAYS, DateTimeUnit.DAY)
            combine(
                healthRepository.observeDailySnapshot(latestDate),
                healthRepository.observeSnapshotsInRange(start, latestDate),
                healthRepository.athleteProfile
            ) { todaySnapshot, history, profile ->
                WorkoutDrillDownMapper.mapVitalsCatalog(
                    todaySnapshot = todaySnapshot,
                    historySnapshots = history.sortedBy { it.date },
                    profile = profile
                )
            }
        }
        .stateIn(
            scope = coroutineScope ?: viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            initialValue = VitalsCatalogUiState(isLoading = true)
        )
}
