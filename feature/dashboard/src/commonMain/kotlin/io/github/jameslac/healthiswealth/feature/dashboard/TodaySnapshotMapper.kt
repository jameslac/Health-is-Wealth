package io.github.jameslac.healthiswealth.feature.dashboard

import io.github.jameslac.healthiswealth.core.designsystem.foundation.HealthCategory
import io.github.jameslac.healthiswealth.core.domain.model.profile.AthleteProfile
import io.github.jameslac.healthiswealth.core.domain.model.profile.QuickStatMetricIds
import io.github.jameslac.healthiswealth.core.domain.model.signals.PillarBand
import io.github.jameslac.healthiswealth.core.domain.model.signals.PillarConfidence
import io.github.jameslac.healthiswealth.core.domain.model.signals.PillarContributor
import io.github.jameslac.healthiswealth.core.domain.model.signals.SynthesizedPillar
import io.github.jameslac.healthiswealth.core.domain.model.signals.SynthesizedSummary
import io.github.jameslac.healthiswealth.core.domain.repository.ConnectedSourceSummary
import io.github.jameslac.healthiswealth.core.domain.repository.DailyHealthSnapshot
import kotlinx.datetime.LocalDate

/**
 * Pure domain-to-presentation mapper assembling [TodayUiState] strictly from [DailyHealthSnapshot]
 * factors, [AthleteProfile], and [ConnectedSourceSummary] metadata.
 */
object TodaySnapshotMapper {
    private const val MAX_CONTRIBUTOR_CHIPS = 4

    internal data class MappingInput(
        val selectedDate: LocalDate,
        val latestDate: LocalDate,
        val currentSnapshot: DailyHealthSnapshot,
        val trailingSnapshots: List<DailyHealthSnapshot>,
        val profile: AthleteProfile,
        val connectedSources: List<ConnectedSourceSummary>,
        val previewMode: DashboardPreviewMode = DashboardPreviewMode.Live,
        val repositoryErrorMessage: String? = null
    )

    internal fun map(input: MappingInput): TodayUiState {
        val header = buildDateHeader(
            selectedDate = input.selectedDate,
            latestDate = input.latestDate,
            snapshot = input.currentSnapshot,
            connectedSources = input.connectedSources
        )

        val body = when (input.previewMode) {
            DashboardPreviewMode.Loading -> TodayBodyState.Loading
            DashboardPreviewMode.Empty -> buildEmptyBody(input.selectedDate)
            DashboardPreviewMode.SyncError -> buildReadyOrEmptyBody(
                input = input,
                errorMessage = input.repositoryErrorMessage
                    ?: "Sync interrupted — showing last locally cached health snapshot."
            )
            DashboardPreviewMode.Live -> {
                if (isSnapshotCompletelyEmpty(input.currentSnapshot)) {
                    buildEmptyBody(input.selectedDate)
                } else {
                    buildReadyOrEmptyBody(input = input, errorMessage = input.repositoryErrorMessage)
                }
            }
        }

        return TodayUiState(header = header, body = body)
    }

    private fun buildReadyOrEmptyBody(input: MappingInput, errorMessage: String?): TodayBodyState {
        if (isSnapshotCompletelyEmpty(input.currentSnapshot) && errorMessage == null) {
            return buildEmptyBody(input.selectedDate)
        }
        val orderedTrailing = input.trailingSnapshots.sortedBy { it.date }
        val hero = buildHeroSynthesis(input.currentSnapshot.synthesized)
        val vendorSignals = VendorSignalMapper.mapSection(
            snapshot = input.currentSnapshot,
            connectedSources = input.connectedSources
        )
        val coreVitals = TodayVitalsMapper.mapCoreVitals(
            snapshot = input.currentSnapshot,
            trailingSnapshots = orderedTrailing,
            profile = input.profile
        )
        val secondaryVitals = TodayVitalsMapper.mapSecondaryVitals(
            snapshot = input.currentSnapshot,
            profile = input.profile
        )
        val workouts = TodayVitalsMapper.mapWorkouts(
            workouts = input.currentSnapshot.workouts,
            profile = input.profile
        )

        return TodayBodyState.Ready(
            hero = hero,
            vendorSignals = vendorSignals,
            coreVitals = coreVitals,
            secondaryVitals = secondaryVitals,
            workouts = workouts,
            syncErrorMessage = errorMessage
        )
    }

    private fun isSnapshotCompletelyEmpty(snapshot: DailyHealthSnapshot): Boolean {
        val synth = snapshot.synthesized
        val allInsufficient = synth.recovery.band == PillarBand.INSUFFICIENT_DATA &&
            synth.sleep.band == PillarBand.INSUFFICIENT_DATA &&
            synth.load.band == PillarBand.INSUFFICIENT_DATA
        val hasNoRawRecords = snapshot.heartRate == null &&
            snapshot.hrv == null &&
            snapshot.primarySleep == null &&
            snapshot.vitals == null &&
            snapshot.workouts.isEmpty() &&
            snapshot.vendorMetrics.isEmpty()
        return allInsufficient && hasNoRawRecords
    }

    private fun buildEmptyBody(date: LocalDate): TodayBodyState.EmptyDay {
        val formattedDate = DashboardDateFormatting.formatFullDayHeader(date)
        return TodayBodyState.EmptyDay(
            emptyTitle = "No physiological records for $formattedDate",
            emptyDescription = "Synthesized pillars degrade cleanly to Insufficient Data rather than " +
                "fabricating scores when raw biometrics are absent."
        )
    }

    private fun buildDateHeader(
        selectedDate: LocalDate,
        latestDate: LocalDate,
        snapshot: DailyHealthSnapshot,
        connectedSources: List<ConnectedSourceSummary>
    ): TodayDateHeaderUiModel {
        val overlapText = snapshot.deduplicatedOverlapCount
            .takeIf { it > 0 }
            ?.let { count -> "$count ${if (count == 1) "overlap" else "overlaps"} merged" }

        val sourceLabel = when {
            connectedSources.size > 1 -> "${connectedSources.size} sources"
            connectedSources.size == 1 ->
                snapshot.primarySleep?.provenance?.originAppOrDevice
                    ?: snapshot.heartRate?.provenance?.originAppOrDevice
                    ?: connectedSources.first().displayName
            else -> "Local health database"
        }
        val latestSyncInstant = connectedSources.mapNotNull { it.lastSyncedAt }.maxOrNull()
        val captureZone = snapshot.primarySleep?.provenance?.timeZone
            ?: snapshot.heartRate?.provenance?.timeZone
            ?: snapshot.vitals?.provenance?.timeZone
        val syncPart = latestSyncInstant?.let {
            "Synced ${DashboardDateFormatting.formatSyncClockTime(it, captureZone)}"
        }
        val provenanceParts = listOfNotNull(sourceLabel, overlapText, syncPart)

        return TodayDateHeaderUiModel(
            selectedDate = selectedDate,
            latestDate = latestDate,
            titleText = DashboardDateFormatting.formatFullDayHeader(selectedDate),
            relativeLabel = DashboardDateFormatting.formatRelativeDayLabel(selectedDate, latestDate),
            provenanceText = provenanceParts.joinToString(" · "),
            overlapSummary = overlapText,
            canStepForward = selectedDate < latestDate
        )
    }

    private fun buildHeroSynthesis(synthesized: SynthesizedSummary): HeroSynthesisUiModel {
        val recoveryGauge = mapPillarGauge(
            metricId = QuickStatMetricIds.DAILY_RECOVERY,
            label = "Recovery",
            pillar = synthesized.recovery,
            category = HealthCategory.Recovery
        )
        val sleepGauge = mapPillarGauge(
            metricId = QuickStatMetricIds.SLEEP_SCORE,
            label = "Sleep",
            pillar = synthesized.sleep,
            category = HealthCategory.Sleep
        )
        val loadGauge = mapPillarGauge(
            metricId = QuickStatMetricIds.DAILY_LOAD,
            label = "Day Load",
            pillar = synthesized.load,
            category = HealthCategory.Load
        )

        val contributorChips = buildList {
            addAll(synthesized.recovery.contributors)
            addAll(synthesized.sleep.contributors)
            addAll(synthesized.load.contributors)
        }
            .distinctBy { it.key }
            .take(MAX_CONTRIBUTOR_CHIPS)
            .map(::mapHeroContributor)

        val baselineDays = synthesized.rollingContext.baselineDaysAvailable
        val confidenceNote = when (synthesized.recovery.confidence) {
            PillarConfidence.MODERATE -> "Calibrating rolling baseline (${baselineDays}d history)"
            PillarConfidence.LOW ->
                "Single-signal estimate — wear device overnight for full HRV + sleep synthesis"
            PillarConfidence.HIGH,
            PillarConfidence.NONE -> null
        }

        return HeroSynthesisUiModel(
            recovery = recoveryGauge,
            sleep = sleepGauge,
            load = loadGauge,
            briefingHeadline = synthesized.recovery.headline,
            confidenceNote = confidenceNote,
            contributors = contributorChips
        )
    }

    private fun mapPillarGauge(
        metricId: String,
        label: String,
        pillar: SynthesizedPillar,
        category: HealthCategory
    ): PillarGaugeUiModel {
        val status = DashboardFormatting.mapPillarBandToStatus(pillar.band)
        val statusWord = DashboardFormatting.mapPillarBandLabel(pillar.band)
        val topContributor = pillar.contributors.firstOrNull()?.let(::mapHeroContributor)
        val deltaText = topContributor?.let { "${it.label} ${it.value}" } ?: statusWord
        val scorePart = pillar.score?.let { "$it out of 100" } ?: "Insufficient data"

        return PillarGaugeUiModel(
            metricId = metricId,
            label = label,
            score = pillar.score,
            status = status,
            statusWord = statusWord,
            category = category,
            primaryDeltaText = deltaText,
            spokenSummary = "$label pillar: $scorePart, $statusWord. ${pillar.headline}"
        )
    }

    private val CONTRIBUTOR_SHORT_LABELS = mapOf(
        "overnight_hrv" to "Overnight HRV",
        "resting_hr" to "Resting HR",
        "sleep_pillar" to "Sleep Score",
        "sleep_duration" to "Sleep Need",
        "sleep_efficiency" to "Efficiency",
        "restorative_stages" to "Deep + REM",
        "workout_impulse" to "Workouts",
        "daily_movement" to "Movement"
    )

    private fun mapHeroContributor(contributor: PillarContributor): HeroContributorChipUiModel {
        val cleanLabel = CONTRIBUTOR_SHORT_LABELS[contributor.key]
            ?: contributor.label.removeSuffix(" vs. Baseline")
        val cleanValue = contributor.formattedDelta
            .substringBefore(" (")
            .substringBefore(" vs ")
            .removeSuffix(" vs need")
            .replace(" session(s)", "")
            .trim()
        return HeroContributorChipUiModel(label = cleanLabel, value = cleanValue)
    }
}
