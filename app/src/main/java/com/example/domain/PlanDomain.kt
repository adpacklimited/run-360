package com.example.domain

import com.example.data.Child
import com.example.data.PlanDay
import com.example.data.Routine
import com.example.data.RoutineItem
import com.example.data.SessionBlock
import com.example.data.SessionTemplate
import com.example.data.TrainingLocation
import com.example.data.TrainingPlan
import com.example.ui.SessionPrefill
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Pure domain helpers for weekly Plans, Standard plans (templates), copying,
 * resolving legacy plans, and starting a session from a plan without mutating the plan.
 */
object PlanDomain {

    private val isoFormatter = DateTimeFormatter.ISO_LOCAL_DATE
    private val fullDayDateFormatter = DateTimeFormatter.ofPattern("EEEE d MMMM", Locale.ENGLISH)
    private val dayShortFormatter = DateTimeFormatter.ofPattern("EEE", Locale.ENGLISH)
    private val monthDayFormatter = DateTimeFormatter.ofPattern("d MMM", Locale.ENGLISH)

    /**
     * Returns true when a PlanDay stores its own copied workout contents
     * (rather than being an older plan that only points to `templateId`/`summary`).
     */
    fun hasOwnWorkoutContent(day: PlanDay): Boolean =
        day.blocks.isNotEmpty() ||
            day.warmupItems.isNotEmpty() ||
            day.activityItems.isNotEmpty() ||
            day.cooldownItems.isNotEmpty() ||
            day.mainSetText.isNotBlank() ||
            day.warmupText.isNotBlank() ||
            day.cooldownText.isNotBlank()

    /**
     * Deep-copies a Standard plan (`SessionTemplate`) into a `PlanDay`.
     * Gives every block a fresh ID so editing the day never changes the Standard plan,
     * and editing or deleting the Standard plan never changes the day.
     */
    fun copyTemplateIntoPlanDay(
        template: SessionTemplate,
        dateIso: String,
        timeText: String = "07:00",
        locationId: String = "",
        squadIds: List<String> = emptyList(),
        childIds: List<String> = emptyList(),
        locationLoopMeters: Long? = null,
        warmupsById: Map<String, Routine> = emptyMap(),
        cooldownsById: Map<String, Routine> = emptyMap(),
    ): PlanDay {
        val copiedBlocks = template.blocks.map { it.copy(id = SessionBuilder.newBlockId()) }
        val copiedWarmupItems = template.warmupItems.map { it.copy() }
        val copiedActivityItems = template.activityItems.map { it.copy() }
        val copiedCooldownItems = template.cooldownItems.map { it.copy() }
        val legacyWarmup = if (copiedWarmupItems.isEmpty()) warmupsById[template.warmupId]?.steps.orEmpty() else ""
        val legacyCooldown = if (copiedCooldownItems.isEmpty()) cooldownsById[template.cooldownId]?.steps.orEmpty() else ""
        val effectiveLoop = template.loopLengthMeters?.takeIf { it > 0L } ?: locationLoopMeters?.takeIf { it > 0L }
        val calcMeters = SessionBuilder.calculateTotalMeters(
            warmupItems = copiedWarmupItems,
            blocks = copiedBlocks,
            activityItems = copiedActivityItems,
            loopLengthMeters = effectiveLoop,
        ).takeIf { it > 0L } ?: template.distanceMeters?.takeIf { it > 0L }

        return PlanDay(
            dateIso = dateIso,
            timeText = timeText,
            locationId = locationId,
            templateId = "", // Decoupled copy — never linked to the source template
            summary = template.name.ifBlank { template.type.ifBlank { "Training session" } },
            notes = template.notes,
            completed = false,
            type = template.type,
            squadIds = squadIds.distinct(),
            childIds = childIds.distinct(),
            warmupItems = copiedWarmupItems,
            warmupText = legacyWarmup,
            blocks = copiedBlocks,
            mainSetText = if (copiedBlocks.isEmpty()) template.mainSet else SessionBuilder.formatBlocksSummary(copiedBlocks),
            activityItems = copiedActivityItems,
            cooldownItems = copiedCooldownItems,
            cooldownText = legacyCooldown,
            loopLengthMeters = effectiveLoop,
            distanceMeters = calcMeters,
            durationMinutes = template.durationMinutes,
        )
    }

    /**
     * Resolves a PlanDay for display, message generation, or starting a session.
     * - If the day already holds its own copied content, uses that directly.
     * - If it is an older plan (empty structured fields + `templateId` or `summary`),
     *   reads fallback details from the referenced template and routines without mutating either.
     */
    fun resolvePlanDay(
        plan: TrainingPlan,
        day: PlanDay,
        locationsById: Map<String, TrainingLocation> = emptyMap(),
        templatesById: Map<String, SessionTemplate> = emptyMap(),
        warmupsById: Map<String, Routine> = emptyMap(),
        cooldownsById: Map<String, Routine> = emptyMap(),
    ): PlanDay {
        val locLoop = locationsById[day.locationId]?.loopLengthMeters?.takeIf { it > 0L }
        val resolvedSquads = if (day.squadIds.isNotEmpty()) day.squadIds else plan.squadIds
        val resolvedChildren = if (day.childIds.isNotEmpty()) day.childIds else plan.childIds

        if (hasOwnWorkoutContent(day)) {
            val effLoop = day.loopLengthMeters?.takeIf { it > 0L } ?: locLoop
            val effDist = day.distanceOverrideMeters?.takeIf { it > 0L }
                ?: day.distanceMeters?.takeIf { it > 0L }
                ?: SessionBuilder.calculateTotalMeters(
                    warmupItems = day.warmupItems,
                    blocks = day.blocks,
                    activityItems = day.activityItems,
                    loopLengthMeters = effLoop,
                ).takeIf { it > 0L }
            return day.copy(
                squadIds = resolvedSquads,
                childIds = resolvedChildren,
                loopLengthMeters = effLoop,
                distanceMeters = effDist,
                type = day.type.ifBlank { SessionDraftReducer.deriveSessionLabel(day.blocks) },
            )
        }

        // Legacy plan fallback: populate from templateId if available
        val tpl = day.templateId.takeIf { it.isNotBlank() }?.let { templatesById[it] }
        if (tpl != null) {
            return copyTemplateIntoPlanDay(
                template = tpl,
                dateIso = day.dateIso,
                timeText = day.timeText,
                locationId = day.locationId,
                squadIds = resolvedSquads,
                childIds = resolvedChildren,
                locationLoopMeters = locLoop,
                warmupsById = warmupsById,
                cooldownsById = cooldownsById,
            ).copy(
                templateId = day.templateId,
                summary = day.summary.ifBlank { tpl.name },
                notes = day.notes.ifBlank { tpl.notes },
                completed = day.completed,
            )
        }

        // Very minimal legacy plan (only summary/notes)
        return day.copy(
            squadIds = resolvedSquads,
            childIds = resolvedChildren,
            mainSetText = day.summary.ifBlank { "Training session" },
            loopLengthMeters = locLoop,
        )
    }

    /**
     * Deep-copies a PlanDay onto a new date (fresh block IDs, completed = false).
     */
    fun copyPlanDayToDate(day: PlanDay, targetDateIso: String): PlanDay =
        day.copy(
            dateIso = targetDateIso,
            completed = false,
            blocks = day.blocks.map { it.copy(id = SessionBuilder.newBlockId()) },
            warmupItems = day.warmupItems.map { it.copy() },
            activityItems = day.activityItems.map { it.copy() },
            cooldownItems = day.cooldownItems.map { it.copy() },
        )

    /**
     * Converts a PlanDay into a fresh Standard plan (`SessionTemplate`) for reuse.
     */
    fun planDayToStandardPlan(day: PlanDay, name: String, existingId: String = ""): SessionTemplate {
        val cleanName = name.trim().ifBlank { day.summary.ifBlank { "Standard plan" } }
        val derivedType = day.type.ifBlank { SessionDraftReducer.deriveSessionLabel(day.blocks) }
        val mainSummary = if (day.blocks.isNotEmpty()) {
            SessionBuilder.formatBlocksSummary(day.blocks)
        } else {
            day.mainSetText.ifBlank { day.summary.ifBlank { "$derivedType training" } }
        }
        val dist = day.distanceOverrideMeters?.takeIf { it > 0L }
            ?: day.distanceMeters?.takeIf { it > 0L }
            ?: SessionBuilder.calculateTotalMeters(day.warmupItems, day.blocks, day.activityItems, day.loopLengthMeters).takeIf { it > 0L }
        return SessionTemplate(
            id = existingId,
            name = cleanName,
            type = derivedType,
            warmupItems = day.warmupItems.map { it.copy() },
            mainSet = mainSummary,
            blocks = day.blocks.map { it.copy(id = SessionBuilder.newBlockId()) },
            activityItems = day.activityItems.map { it.copy() },
            cooldownItems = day.cooldownItems.map { it.copy() },
            loopLengthMeters = day.loopLengthMeters?.takeIf { it > 0L },
            distanceMeters = dist,
            durationMinutes = day.durationMinutes?.takeIf { it > 0L },
            notes = day.notes,
        )
    }

    /**
     * Creates a detached copy of an existing Standard plan (`SessionTemplate`).
     */
    fun duplicateStandardPlan(template: SessionTemplate): SessionTemplate =
        template.copy(
            id = "",
            name = "${template.name.trim()} (copy)",
            warmupItems = template.warmupItems.map { it.copy() },
            blocks = template.blocks.map { it.copy(id = SessionBuilder.newBlockId()) },
            activityItems = template.activityItems.map { it.copy() },
            cooldownItems = template.cooldownItems.map { it.copy() },
            sampleData = false,
        )

    /**
     * Converts a `SessionDraftState` edited in the full-screen builder back into a `PlanDay`.
     */
    fun draftToPlanDay(draft: SessionDraftState, titleSummary: String, existingCompleted: Boolean = false): PlanDay {
        val warmupText = if (draft.warmupItems.isEmpty()) draft.legacyWarmupText else ""
        val mainSetText = if (draft.blocks.isNotEmpty()) {
            SessionBuilder.formatBlocksSummary(draft.blocks)
        } else {
            draft.legacyMainSetText.ifBlank { titleSummary.trim() }
        }
        val cooldownText = if (draft.cooldownItems.isEmpty()) draft.legacyCooldownText else ""
        val summary = titleSummary.trim().ifBlank {
            if (draft.blocks.isNotEmpty()) draft.effectiveSessionLabel else "Training session"
        }
        return PlanDay(
            dateIso = draft.dateIso.ifBlank { CoachFormat.todayIso() },
            timeText = draft.timeText.ifBlank { "07:00" },
            locationId = draft.locationId,
            templateId = "",
            summary = summary,
            notes = draft.groupNote,
            completed = existingCompleted,
            type = draft.effectiveSessionLabel,
            squadIds = draft.selectedSquadIds.toList(),
            childIds = draft.selectedChildIds.toList(),
            warmupItems = draft.warmupItems.map { it.copy() },
            warmupText = warmupText,
            blocks = draft.blocks.map { it.copy() },
            mainSetText = mainSetText,
            activityItems = draft.activityItems.map { it.copy() },
            cooldownItems = draft.cooldownItems.map { it.copy() },
            cooldownText = cooldownText,
            loopLengthMeters = draft.effectiveLoopMeters,
            distanceMeters = draft.calculatedMeters.takeIf { it > 0L },
            distanceOverrideMeters = draft.distanceOverrideText.toLongOrNull()?.takeIf { it > 0L },
            durationMinutes = draft.durationMinutesText.toLongOrNull()?.takeIf { it > 0L },
        )
    }

    /**
     * Loads a `PlanDay` into a detached `SessionDraftState` (fresh block IDs).
     */
    fun planDayToDraft(
        resolvedDay: PlanDay,
        locationsById: Map<String, TrainingLocation> = emptyMap(),
    ): SessionDraftState {
        val locLoop = resolvedDay.loopLengthMeters?.takeIf { it > 0L }
            ?: locationsById[resolvedDay.locationId]?.loopLengthMeters?.takeIf { it > 0L }
        val copiedBlocks = resolvedDay.blocks.map { it.copy(id = SessionBuilder.newBlockId()) }
        return SessionDraftState(
            initialized = true,
            dateIso = resolvedDay.dateIso.ifBlank { CoachFormat.todayIso() },
            timeText = resolvedDay.timeText.ifBlank { "07:00" },
            locationId = resolvedDay.locationId,
            loopLengthMetersText = locLoop?.toString().orEmpty(),
            distanceOverrideText = resolvedDay.distanceOverrideMeters?.takeIf { it > 0L }?.toString().orEmpty(),
            selectedSquadIds = resolvedDay.squadIds.toSet(),
            selectedChildIds = resolvedDay.childIds.toSet(),
            warmupItems = resolvedDay.warmupItems.map { it.copy() },
            blocks = copiedBlocks,
            activityItems = resolvedDay.activityItems.map { it.copy() },
            cooldownItems = resolvedDay.cooldownItems.map { it.copy() },
            manualSessionLabel = if (copiedBlocks.isEmpty() && resolvedDay.type.isNotBlank()) resolvedDay.type else null,
            durationMinutesText = resolvedDay.durationMinutes?.takeIf { it > 0L }?.toString().orEmpty(),
            groupNote = resolvedDay.notes,
            legacyWarmupText = resolvedDay.warmupText,
            legacyMainSetText = if (copiedBlocks.isEmpty()) resolvedDay.mainSetText else "",
            legacyCooldownText = resolvedDay.cooldownText,
        )
    }

    /**
     * Builds a detached `SessionPrefill` to launch Log a session from a plan day.
     */
    fun planDayToSessionPrefill(
        plan: TrainingPlan,
        dayIndex: Int,
        day: PlanDay,
        activeChildren: List<Child>,
        locationsById: Map<String, TrainingLocation>,
        templatesById: Map<String, SessionTemplate>,
        warmupsById: Map<String, Routine> = emptyMap(),
        cooldownsById: Map<String, Routine> = emptyMap(),
    ): SessionPrefill {
        val resolved = resolvePlanDay(plan, day, locationsById, templatesById, warmupsById, cooldownsById)
        val squadIds = resolved.squadIds
        val athleteIds = if (resolved.childIds.isNotEmpty()) {
            resolved.childIds
        } else {
            activeChildren
                .filter { c -> squadIds.any { it in c.squadIds } || c.id in plan.childIds }
                .map { it.id }
        }
        return SessionPrefill(
            dateIso = resolved.dateIso,
            timeText = resolved.timeText,
            locationId = resolved.locationId,
            squadIds = squadIds,
            childIds = athleteIds,
            templateId = day.templateId,
            sourcePlanId = plan.id,
            sourcePlanDayIndex = dayIndex,
            resolvedPlanDay = resolved.copy(
                blocks = resolved.blocks.map { it.copy(id = SessionBuilder.newBlockId()) },
                warmupItems = resolved.warmupItems.map { it.copy() },
                activityItems = resolved.activityItems.map { it.copy() },
                cooldownItems = resolved.cooldownItems.map { it.copy() },
            ),
        )
    }

    /**
     * Returns the 7 ISO dates (Monday..Sunday) for the week containing `anchorDateIso`.
     */
    fun buildWeekDates(anchorDateIso: String = CoachFormat.todayIso()): List<String> {
        val anchor = try {
            LocalDate.parse(anchorDateIso, isoFormatter)
        } catch (_: Exception) {
            CoachFormat.todayNairobi()
        }
        val monday = anchor.with(DayOfWeek.MONDAY)
        return (0L..6L).map { monday.plusDays(it).format(isoFormatter) }
    }

    fun shiftWeeksIso(anchorDateIso: String, weeks: Long): String {
        val anchor = try {
            LocalDate.parse(anchorDateIso, isoFormatter)
        } catch (_: Exception) {
            CoachFormat.todayNairobi()
        }
        return anchor.plusWeeks(weeks).format(isoFormatter)
    }

    fun formatFullDateWithDay(dateIso: String): String {
        return try {
            LocalDate.parse(dateIso, isoFormatter).format(fullDayDateFormatter)
        } catch (_: Exception) {
            dateIso
        }
    }

    fun formatShortDayName(dateIso: String): String {
        return try {
            LocalDate.parse(dateIso, isoFormatter).format(dayShortFormatter)
        } catch (_: Exception) {
            ""
        }
    }

    fun formatDayNumber(dateIso: String): String {
        return try {
            LocalDate.parse(dateIso, isoFormatter).dayOfMonth.toString()
        } catch (_: Exception) {
            ""
        }
    }

    fun formatWeekRange(weekDates: List<String>): String {
        if (weekDates.isEmpty()) return ""
        return try {
            val start = LocalDate.parse(weekDates.first(), isoFormatter).format(monthDayFormatter)
            val end = LocalDate.parse(weekDates.last(), isoFormatter).format(monthDayFormatter)
            "$start – $end"
        } catch (_: Exception) {
            "${weekDates.first()} – ${weekDates.last()}"
        }
    }

    fun effectiveDistanceMeters(day: PlanDay, locationLoopMeters: Long? = null): Long {
        day.distanceOverrideMeters?.takeIf { it > 0L }?.let { return it }
        val effLoop = day.loopLengthMeters?.takeIf { it > 0L } ?: locationLoopMeters?.takeIf { it > 0L }
        val calc = SessionBuilder.calculateTotalMeters(day.warmupItems, day.blocks, day.activityItems, effLoop)
        if (calc > 0L) return calc
        return day.distanceMeters?.takeIf { it > 0L } ?: 0L
    }
}
