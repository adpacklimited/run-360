package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.RoutineItem
import com.example.data.SessionTemplate
import com.example.data.TimedEffort
import com.example.data.TrainingSession
import com.example.domain.CoachFormat
import com.example.domain.PlanDomain
import com.example.domain.RoutineUndoAction
import com.example.domain.SessionBuilder
import com.example.domain.SessionDraftReducer
import com.example.domain.SessionDraftState
import com.example.ui.theme.CoachAlertRed
import com.example.ui.theme.CoachBackground
import com.example.ui.theme.CoachOutline
import com.example.ui.theme.CoachSurface
import com.example.ui.theme.CoachTeal
import com.example.ui.theme.CoachText
import com.example.ui.theme.CoachTextMuted
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LogSessionScreen(
    data: CoachDataState,
    draft: SessionDraftState,
    prefill: SessionPrefill?,
    onUpdateDraft: ((SessionDraftState) -> SessionDraftState) -> Unit,
    onResetDraft: () -> Unit,
    onBack: () -> Unit,
    onSaveLocation: (name: String, loopLengthMeters: Long?, onSaved: (String) -> Unit) -> Unit,
    onSaveTemplate: (SessionTemplate) -> Unit,
    onSaveSession: (session: TrainingSession, sourcePlanId: String, sourcePlanDayIndex: Int, onSaved: (String) -> Unit) -> Unit,
    onMakeParentMessage: (sessionId: String) -> Unit,
    onAddCustomWarmupItem: (String) -> Unit,
    onAddCustomActivityItem: (String) -> Unit,
    onAddCustomCooldownItem: (String) -> Unit,
) {
    // Initialize draft once when empty, or apply full detached plan prefill when started from a Plan
    LaunchedEffect(prefill, data.activeLocations, data.templates) {
        if (prefill != null) {
            val resolvedDay = prefill.resolvedPlanDay
            if (resolvedDay != null) {
                val baseDraft = PlanDomain.planDayToDraft(resolvedDay, data.locationsById)
                val loc = data.locationsById[prefill.locationId] ?: data.activeLocations.firstOrNull()
                onUpdateDraft {
                    baseDraft.copy(
                        initialized = true,
                        dateIso = prefill.dateIso,
                        timeText = prefill.timeText,
                        locationId = loc?.id ?: baseDraft.locationId,
                        loopLengthMetersText = baseDraft.loopLengthMetersText.ifBlank { loc?.loopLengthMeters?.toString().orEmpty() },
                        selectedSquadIds = prefill.squadIds.toSet(),
                        selectedChildIds = prefill.childIds.toSet(),
                        sourcePlanId = prefill.sourcePlanId,
                        sourcePlanDayIndex = prefill.sourcePlanDayIndex,
                    )
                }
            } else {
                val loc = data.activeLocations.firstOrNull { it.id == prefill.locationId }
                    ?: data.activeLocations.firstOrNull()
                val tpl = prefill.templateId.takeIf { it.isNotBlank() }?.let { data.templatesById[it] }
                onUpdateDraft { cur ->
                    val base = cur.copy(
                        initialized = true,
                        dateIso = prefill.dateIso,
                        timeText = prefill.timeText,
                        locationId = loc?.id.orEmpty(),
                        loopLengthMetersText = tpl?.loopLengthMeters?.takeIf { it > 0L }?.toString()
                            ?: loc?.loopLengthMeters?.toString().orEmpty(),
                        selectedSquadIds = prefill.squadIds.toSet(),
                        selectedChildIds = prefill.childIds.toSet(),
                        sourcePlanId = prefill.sourcePlanId,
                        sourcePlanDayIndex = prefill.sourcePlanDayIndex,
                    )
                    if (tpl != null) applyTemplateToDraft(base, tpl, data) else base
                }
            }
        } else if (!draft.initialized) {
            val defaultLoc = data.activeLocations.firstOrNull()
            onUpdateDraft { cur ->
                if (cur.initialized) cur else cur.copy(
                    initialized = true,
                    dateIso = CoachFormat.todayIso(),
                    timeText = CoachFormat.nowTimeText(),
                    locationId = defaultLoc?.id.orEmpty(),
                    loopLengthMetersText = defaultLoc?.loopLengthMeters?.toString().orEmpty(),
                )
            }
        }
    }

    // Full-screen Main Set Builder
    if (draft.isMainSetBuilderOpen) {
        MainSetBuilderScreen(
            draft = draft,
            onUpdateDraft = onUpdateDraft,
            onDone = { onUpdateDraft { it.copy(isMainSetBuilderOpen = false) } },
        )
        return
    }

    val scrollState = rememberScrollState()
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    // Part B: one compact summary row per section; only one expanded at a time
    var expandedSection by remember { mutableStateOf<String?>(null) }
    var medicalNotePopup by remember { mutableStateOf<Pair<String, String>?>(null) }
    var showAddLocation by remember { mutableStateOf(false) }
    var showSaveTemplate by remember { mutableStateOf(false) }
    var showStartOverDialog by remember { mutableStateOf(false) }
    var showChangeLabelDialog by remember { mutableStateOf(false) }
    var savedSessionIdPrompt by remember { mutableStateOf<String?>(null) }
    var routineUndo by remember { mutableStateOf<RoutineUndoAction?>(null) }

    LaunchedEffect(routineUndo) {
        val undo = routineUndo ?: return@LaunchedEffect
        val result = snackbarHostState.showSnackbar(
            message = "Cleared ${undo.sectionName}",
            actionLabel = "Undo",
            duration = SnackbarDuration.Long,
        )
        if (result == SnackbarResult.ActionPerformed) {
            onUpdateDraft { cur ->
                when (undo.sectionName) {
                    "warm-up" -> cur.copy(warmupItems = undo.previousItems)
                    "activities" -> cur.copy(activityItems = undo.previousItems)
                    "cool-down" -> cur.copy(cooldownItems = undo.previousItems)
                    else -> cur
                }
            }
        }
        routineUndo = null
    }

    val visibleChildren = remember(data.activeChildren, draft.schoolFilterId) {
        data.activeChildren.filter { draft.schoolFilterId == null || it.schoolId == draft.schoolFilterId }
    }
    val selectedChildrenList = remember(data.activeChildren, draft.selectedChildIds) {
        data.activeChildren.filter { it.id in draft.selectedChildIds }
    }
    val effectiveTotalMeters = draft.distanceOverrideText.toLongOrNull()?.takeIf { it > 0L }
        ?: draft.calculatedMeters
    val totalDistLabel = if (effectiveTotalMeters > 0L) SessionBuilder.formatDistance(effectiveTotalMeters) else "0 m"
    val timedBlocks = draft.timedBlocks
    val locName = data.locationsById[draft.locationId]?.name.orEmpty()
    val squadNames = draft.selectedSquadIds.mapNotNull { data.squadsById[it]?.name }.joinToString(", ")

    val whenSummary = listOfNotNull(
        CoachFormat.formatDateIso(draft.dateIso),
        CoachFormat.formatTime12(draft.timeText).ifBlank { null },
        locName.ifBlank { null },
    ).joinToString(" · ").ifBlank { "Tap to set" }

    val athletesSummary = when {
        draft.selectedChildIds.isEmpty() -> "None ticked yet"
        squadNames.isNotBlank() -> "${draft.selectedChildIds.size} athlete${if (draft.selectedChildIds.size == 1) "" else "s"} · $squadNames"
        else -> "${draft.selectedChildIds.size} athlete${if (draft.selectedChildIds.size == 1) "" else "s"}"
    }

    val warmupSummary = when {
        draft.warmupItems.isNotEmpty() -> "${draft.warmupItems.size} item${if (draft.warmupItems.size == 1) "" else "s"}"
        draft.legacyWarmupText.isNotBlank() -> draft.legacyWarmupText
        else -> "None"
    }

    val mainSetSummary = when {
        draft.blocks.isNotEmpty() -> "${draft.blocks.size} block${if (draft.blocks.size == 1) "" else "s"}, $totalDistLabel"
        draft.legacyMainSetText.isNotBlank() -> draft.legacyMainSetText
        else -> "0 blocks"
    }

    val timedEnteredCount = remember(timedBlocks, selectedChildrenList, draft.timeEntries) {
        timedBlocks.sumOf { blk ->
            selectedChildrenList.count { c -> draft.timeEntries["${c.id}|${blk.id}"].orEmpty().isNotBlank() }
        }
    }

    val activitiesSummary = if (draft.activityItems.isEmpty()) {
        "None"
    } else {
        "${draft.activityItems.size} item${if (draft.activityItems.size == 1) "" else "s"}"
    }

    val cooldownSummary = listOfNotNull(
        if (draft.cooldownItems.isNotEmpty()) "${draft.cooldownItems.size} item${if (draft.cooldownItems.size == 1) "" else "s"}"
        else draft.legacyCooldownText.takeIf { it.isNotBlank() },
        if (draft.groupNote.isNotBlank()) "note" else null,
        draft.durationMinutesText.takeIf { it.isNotBlank() }?.let { "${it} min" },
    ).joinToString(" · ").ifBlank { "None" }

    Scaffold(
        containerColor = CoachBackground,
        topBar = {
            CoachTopBar(
                title = "Log a session",
                onBack = onBack,
                actions = {
                    TextButton(
                        onClick = { showStartOverDialog = true },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("log_session_start_over_button"),
                    ) {
                        Text("Start over", color = CoachAlertRed, fontWeight = FontWeight.Bold)
                    }
                },
            )
        },
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        bottomBar = {
            Surface(
                color = CoachBackground,
                shadowElevation = 6.dp,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (draft.selectedChildIds.isEmpty()) {
                        BigPrimaryButton(
                            text = "Choose athletes first",
                            onClick = {
                                expandedSection = "who"
                                scope.launch {
                                    scrollState.animateScrollTo(0)
                                    snackbarHostState.showSnackbar("Tick who came before saving.")
                                }
                            },
                            containerColor = CoachTextMuted,
                            modifier = Modifier.testTag("choose_athletes_first_button"),
                        )
                    } else {
                        val count = draft.selectedChildIds.size
                        val unitWord = if (count == 1) "athlete" else "athletes"
                        BigPrimaryButton(
                            text = "Save session ($count $unitWord)",
                            onClick = {
                                val session = buildSessionFromDraft(draft)
                                onSaveSession(session, draft.sourcePlanId, draft.sourcePlanDayIndex) { newId ->
                                    savedSessionIdPrompt = newId
                                }
                            },
                            modifier = Modifier.testTag("save_session_button"),
                        )
                    }
                }
            }
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(scrollState)
                .padding(horizontal = 14.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            // 1. When & where
            AccordionSummaryRow(
                title = "When & where",
                summary = whenSummary,
                expanded = expandedSection == "when",
                onToggle = { expandedSection = if (expandedSection == "when") null else "when" },
                testTag = "log_row_when",
            ) {
                DatePickerField(
                    label = "Date",
                    dateIso = draft.dateIso,
                    onDateSelected = { d -> onUpdateDraft { it.copy(dateIso = d) } },
                )
                OutlinedTextField(
                    value = draft.timeText,
                    onValueChange = { t -> onUpdateDraft { it.copy(timeText = t) } },
                    label = { Text("Time (HH:mm)") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
                Text("Location", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    data.activeLocations.forEach { loc ->
                        val loopSuffix = if (loc.loopLengthMeters != null && loc.loopLengthMeters > 0L) " (${loc.loopLengthMeters} m)" else ""
                        val selected = draft.locationId == loc.id
                        FilterChip(
                            selected = selected,
                            onClick = {
                                onUpdateDraft {
                                    it.copy(
                                        locationId = loc.id,
                                        loopLengthMetersText = loc.loopLengthMeters?.toString().orEmpty(),
                                    )
                                }
                            },
                            label = { Text("${loc.name}$loopSuffix") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = CoachTeal,
                                selectedLabelColor = Color.White,
                            ),
                        )
                    }
                    FilterChip(
                        selected = false,
                        onClick = { showAddLocation = true },
                        label = { Text("+ Add location") },
                    )
                }
            }

            // 2. Standard plan (optional copy)
            if (data.templates.isNotEmpty()) {
                val appliedName = data.templatesById[draft.appliedTemplateId]?.name
                AccordionSummaryRow(
                    title = "Standard plan",
                    summary = appliedName ?: "Copy one (optional)",
                    expanded = expandedSection == "standard",
                    onToggle = { expandedSection = if (expandedSection == "standard") null else "standard" },
                    testTag = "log_row_standard",
                ) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        data.templates.forEach { tpl ->
                            val selected = draft.appliedTemplateId == tpl.id
                            FilterChip(
                                selected = selected,
                                onClick = {
                                    onUpdateDraft { applyTemplateToDraft(it, tpl, data) }
                                    expandedSection = null
                                },
                                label = { Text(tpl.name) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = CoachTeal,
                                    selectedLabelColor = Color.White,
                                ),
                            )
                        }
                    }
                }
            }

            // 3. Who came?
            AccordionSummaryRow(
                title = "Who came?",
                summary = athletesSummary,
                expanded = expandedSection == "who",
                onToggle = { expandedSection = if (expandedSection == "who") null else "who" },
                accentColor = if (draft.selectedChildIds.isEmpty()) CoachAlertRed else CoachTeal,
                testTag = "log_row_who",
            ) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    data.activeSquads.forEach { squad ->
                        val active = squad.id in draft.selectedSquadIds
                        FilterChip(
                            selected = active,
                            onClick = {
                                val members = data.activeChildren.filter { squad.id in it.squadIds }.map { it.id }.toSet()
                                onUpdateDraft { cur ->
                                    if (active) {
                                        cur.copy(
                                            selectedSquadIds = cur.selectedSquadIds - squad.id,
                                            selectedChildIds = cur.selectedChildIds - members,
                                        )
                                    } else {
                                        cur.copy(
                                            selectedSquadIds = cur.selectedSquadIds + squad.id,
                                            selectedChildIds = cur.selectedChildIds + members,
                                        )
                                    }
                                }
                            },
                            label = { Text(squad.name) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = CoachTeal,
                                selectedLabelColor = Color.White,
                            ),
                        )
                    }
                }
                if (data.activeSchools.size > 1) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(
                            selected = draft.schoolFilterId == null,
                            onClick = { onUpdateDraft { it.copy(schoolFilterId = null) } },
                            label = { Text("All schools") },
                        )
                        data.activeSchools.forEach { sch ->
                            FilterChip(
                                selected = draft.schoolFilterId == sch.id,
                                onClick = { onUpdateDraft { it.copy(schoolFilterId = sch.id) } },
                                label = { Text(sch.name) },
                            )
                        }
                    }
                }
                visibleChildren.forEach { child ->
                    val checked = child.id in draft.selectedChildIds
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Checkbox(
                            checked = checked,
                            onCheckedChange = { on ->
                                onUpdateDraft { cur ->
                                    cur.copy(
                                        selectedChildIds = if (on) cur.selectedChildIds + child.id else cur.selectedChildIds - child.id
                                    )
                                }
                            },
                        )
                        Text(
                            text = child.fullName.ifBlank { child.firstName },
                            style = MaterialTheme.typography.bodyLarge,
                            modifier = Modifier.weight(1f),
                        )
                        if (child.hasMedicalNotes) {
                            MedicalCrossBadge(onClick = { medicalNotePopup = child.firstName to child.medicalNotes })
                        }
                    }
                }
            }

            // 4. Warm-up
            AccordionSummaryRow(
                title = "Warm-up",
                summary = warmupSummary,
                expanded = expandedSection == "warmup",
                onToggle = { expandedSection = if (expandedSection == "warmup") null else "warmup" },
                testTag = "log_row_warmup",
            ) {
                if (draft.warmupItems.isNotEmpty()) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        TextButton(
                            onClick = {
                                routineUndo = RoutineUndoAction("warm-up", draft.warmupItems)
                                onUpdateDraft { it.copy(warmupItems = emptyList()) }
                            },
                            modifier = Modifier.minimumInteractiveComponentSize(),
                        ) { Text("Clear", color = CoachAlertRed, fontWeight = FontWeight.Bold) }
                    }
                }
                RoutineChecklistSection(
                    availableItems = data.allWarmupItems,
                    selectedItems = draft.warmupItems,
                    onToggleItem = { name ->
                        onUpdateDraft { cur ->
                            cur.copy(warmupItems = SessionDraftReducer.toggleRoutine(cur.warmupItems, name, "min"))
                        }
                    },
                    onUpdateItem = { updated ->
                        onUpdateDraft { cur ->
                            cur.copy(warmupItems = SessionDraftReducer.updateRoutine(cur.warmupItems, updated))
                        }
                    },
                    onAddCustomItem = { name ->
                        onAddCustomWarmupItem(name)
                        onUpdateDraft { cur ->
                            if (cur.warmupItems.any { it.name.equals(name, ignoreCase = true) }) cur
                            else cur.copy(warmupItems = cur.warmupItems + RoutineItem(name = name, unit = "min"))
                        }
                    },
                    defaultUnit = "min",
                    testTagPrefix = "warmup",
                )
            }

            // 5. Main set (compact summary row — opens inline details & distance bar, or jumps straight to builder!)
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = CoachSurface,
                border = BorderStroke(
                    width = if (expandedSection == "main") 1.5.dp else 1.2.dp,
                    color = CoachTeal.copy(alpha = 0.6f),
                ),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 54.dp)
                            .clickable {
                                expandedSection = if (expandedSection == "main") null else "main"
                            }
                            .padding(start = 16.dp, end = 6.dp, top = 6.dp, bottom = 6.dp)
                            .testTag("log_row_main_set"),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Main set",
                            style = MaterialTheme.typography.titleMedium,
                            color = CoachText,
                        )
                        Text(
                            text = "  $mainSetSummary",
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (draft.blocks.isEmpty()) CoachTextMuted else CoachTeal,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(
                            onClick = { onUpdateDraft { it.copy(isMainSetBuilderOpen = true) } },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("open_main_set_builder_button"),
                        ) {
                            Text(
                                text = if (draft.blocks.isEmpty()) "Add blocks" else "Edit",
                                color = CoachTeal,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }

                    if (expandedSection == "main") {
                        Column(
                            modifier = Modifier.padding(start = 14.dp, end = 14.dp, bottom = 14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = "Label: ${draft.effectiveSessionLabel}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = CoachTeal,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.testTag("session_auto_label_text"),
                                )
                                TextButton(
                                    onClick = { showChangeLabelDialog = true },
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("change_session_label_button"),
                                ) { Text("Change", color = CoachTextMuted) }
                            }
                            if (draft.blocks.isNotEmpty()) {
                                draft.blocks.forEach { blk ->
                                    Text(
                                        text = "• ${SessionDraftReducer.formatCompactBlockSummary(blk)}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = CoachText,
                                    )
                                }
                            }
                            BigPrimaryButton(
                                text = if (draft.blocks.isEmpty()) "Add blocks" else "Edit blocks (${draft.blocks.size})",
                                onClick = { onUpdateDraft { it.copy(isMainSetBuilderOpen = true) } },
                            )
                            DistanceSummaryBar(
                                loopLengthMetersText = draft.loopLengthMetersText,
                                onLoopLengthChange = { v -> onUpdateDraft { it.copy(loopLengthMetersText = v) } },
                                calculatedMeters = draft.calculatedMeters,
                                overrideMetersText = draft.distanceOverrideText,
                                onOverrideMetersChange = { v -> onUpdateDraft { it.copy(distanceOverrideText = v) } },
                            )
                        }
                    }
                }
            }

            // 6. Times per child (when Timed blocks & athletes exist)
            if (timedBlocks.isNotEmpty() && selectedChildrenList.isNotEmpty()) {
                AccordionSummaryRow(
                    title = "Times",
                    summary = "${timedBlocks.size} timed · $timedEnteredCount entered",
                    expanded = expandedSection == "times",
                    onToggle = { expandedSection = if (expandedSection == "times") null else "times" },
                    testTag = "log_row_times",
                ) {
                    TimedEffortsGridSection(
                        timedBlocks = timedBlocks,
                        selectedChildren = selectedChildrenList,
                        timeEntries = draft.timeEntries,
                        forcedUnits = draft.forcedUnits,
                        onTimeChange = { childId, blockId, raw ->
                            val key = "$childId|$blockId"
                            onUpdateDraft { cur ->
                                cur.copy(
                                    timeEntries = cur.timeEntries + (key to raw),
                                    forcedUnits = cur.forcedUnits - key,
                                )
                            }
                        },
                        onForcedUnitChange = { childId, blockId, unit ->
                            val key = "$childId|$blockId"
                            onUpdateDraft { cur ->
                                cur.copy(forcedUnits = cur.forcedUnits + (key to unit))
                            }
                        },
                    )
                }
            }

            // 7. Activities & exercises
            AccordionSummaryRow(
                title = "Activities",
                summary = activitiesSummary,
                expanded = expandedSection == "activities",
                onToggle = { expandedSection = if (expandedSection == "activities") null else "activities" },
                testTag = "log_row_activities",
            ) {
                if (draft.activityItems.isNotEmpty()) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        TextButton(
                            onClick = {
                                routineUndo = RoutineUndoAction("activities", draft.activityItems)
                                onUpdateDraft { it.copy(activityItems = emptyList()) }
                            },
                            modifier = Modifier.minimumInteractiveComponentSize(),
                        ) { Text("Clear", color = CoachAlertRed, fontWeight = FontWeight.Bold) }
                    }
                }
                RoutineChecklistSection(
                    availableItems = data.allActivityItems,
                    selectedItems = draft.activityItems,
                    onToggleItem = { name ->
                        onUpdateDraft { cur ->
                            cur.copy(activityItems = SessionDraftReducer.toggleRoutine(cur.activityItems, name, "sets"))
                        }
                    },
                    onUpdateItem = { updated ->
                        onUpdateDraft { cur ->
                            cur.copy(activityItems = SessionDraftReducer.updateRoutine(cur.activityItems, updated))
                        }
                    },
                    onAddCustomItem = { name ->
                        onAddCustomActivityItem(name)
                        onUpdateDraft { cur ->
                            if (cur.activityItems.any { it.name.equals(name, ignoreCase = true) }) cur
                            else cur.copy(activityItems = cur.activityItems + RoutineItem(name = name, unit = "sets"))
                        }
                    },
                    defaultUnit = "sets",
                    testTagPrefix = "activity",
                )
            }

            // 8. Cool-down & notes
            AccordionSummaryRow(
                title = "Cool-down & notes",
                summary = cooldownSummary,
                expanded = expandedSection == "cooldown",
                onToggle = { expandedSection = if (expandedSection == "cooldown") null else "cooldown" },
                testTag = "log_row_cooldown",
            ) {
                if (draft.cooldownItems.isNotEmpty()) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        TextButton(
                            onClick = {
                                routineUndo = RoutineUndoAction("cool-down", draft.cooldownItems)
                                onUpdateDraft { it.copy(cooldownItems = emptyList()) }
                            },
                            modifier = Modifier.minimumInteractiveComponentSize(),
                        ) { Text("Clear", color = CoachAlertRed, fontWeight = FontWeight.Bold) }
                    }
                }
                RoutineChecklistSection(
                    availableItems = data.allCooldownItems,
                    selectedItems = draft.cooldownItems,
                    onToggleItem = { name ->
                        onUpdateDraft { cur ->
                            cur.copy(cooldownItems = SessionDraftReducer.toggleRoutine(cur.cooldownItems, name, "min"))
                        }
                    },
                    onUpdateItem = { updated ->
                        onUpdateDraft { cur ->
                            cur.copy(cooldownItems = SessionDraftReducer.updateRoutine(cur.cooldownItems, updated))
                        }
                    },
                    onAddCustomItem = { name ->
                        onAddCustomCooldownItem(name)
                        onUpdateDraft { cur ->
                            if (cur.cooldownItems.any { it.name.equals(name, ignoreCase = true) }) cur
                            else cur.copy(cooldownItems = cur.cooldownItems + RoutineItem(name = name, unit = "min"))
                        }
                    },
                    defaultUnit = "min",
                    testTagPrefix = "cooldown",
                )
                OutlinedTextField(
                    value = draft.durationMinutesText,
                    onValueChange = { v -> onUpdateDraft { it.copy(durationMinutesText = v.filter { c -> c.isDigit() }) } },
                    label = { Text("Total duration minutes (optional)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = draft.groupNote,
                    onValueChange = { n -> onUpdateDraft { it.copy(groupNote = n) } },
                    label = { Text("Group note") },
                    minLines = 2,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
                if (selectedChildrenList.isNotEmpty()) {
                    Text("Per-child notes (optional)", style = MaterialTheme.typography.bodyMedium, color = CoachTextMuted)
                    selectedChildrenList.take(15).forEach { child ->
                        OutlinedTextField(
                            value = draft.childNoteInputs[child.id].orEmpty(),
                            onValueChange = { n ->
                                onUpdateDraft { cur -> cur.copy(childNoteInputs = cur.childNoteInputs + (child.id to n)) }
                            },
                            label = { Text(child.firstName) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }

            if (draft.sourcePlanId.isNotBlank()) {
                Text(
                    text = "Started from a plan — changes here will not change the plan.",
                    style = MaterialTheme.typography.bodySmall,
                    color = CoachTextMuted,
                    modifier = Modifier.padding(horizontal = 4.dp),
                )
            }

            TextButton(
                onClick = { showSaveTemplate = true },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("save_as_template_button"),
            ) {
                Text("Save as standard plan", color = CoachTeal, fontWeight = FontWeight.Bold)
            }
            Spacer(modifier = Modifier.height(8.dp))
        }
    }

    if (showChangeLabelDialog) {
        val options = (listOf("Auto (from blocks)", SessionDraftReducer.LABEL_MIXED) + data.allSessionTypes).distinct()
        AlertDialog(
            onDismissRequest = { showChangeLabelDialog = false },
            title = { Text("Session label") },
            text = {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    options.forEach { opt ->
                        val isAuto = opt == "Auto (from blocks)"
                        val selected = if (isAuto) draft.manualSessionLabel == null else draft.manualSessionLabel == opt
                        FilterChip(
                            selected = selected,
                            onClick = {
                                onUpdateDraft { it.copy(manualSessionLabel = if (isAuto) null else opt) }
                                showChangeLabelDialog = false
                            },
                            label = { Text(opt) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = CoachTeal,
                                selectedLabelColor = Color.White,
                            ),
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showChangeLabelDialog = false }, modifier = Modifier.height(48.dp)) {
                    Text("Close", color = CoachTeal, fontWeight = FontWeight.Bold)
                }
            },
        )
    }

    if (showStartOverDialog) {
        AlertDialog(
            onDismissRequest = { showStartOverDialog = false },
            title = { Text("Start over?") },
            text = { Text("This clears everything you entered on this session form.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showStartOverDialog = false
                        expandedSection = null
                        onResetDraft()
                    },
                    modifier = Modifier.height(48.dp).testTag("confirm_start_over_button"),
                ) { Text("Clear form", color = CoachAlertRed, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { showStartOverDialog = false }, modifier = Modifier.height(48.dp)) {
                    Text("Keep editing", color = CoachTextMuted)
                }
            },
        )
    }

    medicalNotePopup?.let { (name, note) ->
        AlertDialog(
            onDismissRequest = { medicalNotePopup = null },
            title = { Text("Medical note: $name") },
            text = { Text(note, style = MaterialTheme.typography.bodyLarge) },
            confirmButton = {
                TextButton(onClick = { medicalNotePopup = null }, modifier = Modifier.height(48.dp)) {
                    Text("Got it", color = CoachTeal, fontWeight = FontWeight.Bold)
                }
            },
        )
    }

    if (showAddLocation) {
        var newLoc by remember { mutableStateOf("") }
        var newLoop by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAddLocation = false },
            title = { Text("Add location") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = newLoc, onValueChange = { newLoc = it }, label = { Text("Location name") }, singleLine = true)
                    OutlinedTextField(
                        value = newLoop,
                        onValueChange = { newLoop = it.filter { c -> c.isDigit() } },
                        label = { Text("Loop length in metres (optional)") },
                        placeholder = { Text("e.g. 380") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (newLoc.isNotBlank()) {
                            val loopVal = newLoop.toLongOrNull()?.takeIf { it > 0L }
                            onSaveLocation(newLoc, loopVal) { id ->
                                onUpdateDraft {
                                    it.copy(locationId = id, loopLengthMetersText = loopVal?.toString().orEmpty())
                                }
                            }
                            showAddLocation = false
                        }
                    },
                    modifier = Modifier.height(48.dp),
                ) { Text("Add", color = CoachTeal, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { showAddLocation = false }, modifier = Modifier.height(48.dp)) {
                    Text("Cancel", color = CoachTextMuted)
                }
            },
        )
    }

    if (showSaveTemplate) {
        var tplName by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showSaveTemplate = false },
            title = { Text("Save as standard plan") },
            text = {
                OutlinedTextField(
                    value = tplName,
                    onValueChange = { tplName = it },
                    label = { Text("Name (e.g. Tuesday mixed loops)") },
                    singleLine = true,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (tplName.isNotBlank()) {
                            onSaveTemplate(
                                SessionTemplate(
                                    name = tplName.trim(),
                                    type = draft.effectiveSessionLabel,
                                    warmupItems = draft.warmupItems,
                                    mainSet = if (draft.blocks.isNotEmpty()) SessionBuilder.formatBlocksSummary(draft.blocks) else draft.legacyMainSetText.ifBlank { "${draft.effectiveSessionLabel} training" },
                                    blocks = draft.blocks,
                                    activityItems = draft.activityItems,
                                    cooldownItems = draft.cooldownItems,
                                    loopLengthMeters = draft.effectiveLoopMeters,
                                    distanceMeters = draft.calculatedMeters.takeIf { it > 0L },
                                    durationMinutes = draft.durationMinutesText.toLongOrNull(),
                                    notes = draft.groupNote,
                                )
                            )
                            showSaveTemplate = false
                        }
                    },
                    modifier = Modifier.height(48.dp),
                ) { Text("Save", color = CoachTeal, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { showSaveTemplate = false }, modifier = Modifier.height(48.dp)) {
                    Text("Cancel", color = CoachTextMuted)
                }
            },
        )
    }

    savedSessionIdPrompt?.let { sessionId ->
        AlertDialog(
            onDismissRequest = {
                savedSessionIdPrompt = null
                onBack()
            },
            title = { Text("Session saved") },
            text = { Text("Make the parent message now?") },
            confirmButton = {
                TextButton(
                    onClick = {
                        savedSessionIdPrompt = null
                        onMakeParentMessage(sessionId)
                    },
                    modifier = Modifier.height(48.dp),
                ) { Text("Make message", color = CoachTeal, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        savedSessionIdPrompt = null
                        onBack()
                    },
                    modifier = Modifier.height(48.dp),
                ) { Text("Done", color = CoachTextMuted) }
            },
        )
    }
}

private fun applyTemplateToDraft(
    current: SessionDraftState,
    template: SessionTemplate,
    data: CoachDataState,
): SessionDraftState {
    val newWarmups = template.warmupItems.map { it.copy() }
    val newLegacyWu = if (template.warmupItems.isEmpty()) {
        data.warmups.firstOrNull { it.id == template.warmupId }?.steps.orEmpty()
    } else ""
    val newBlocks = template.blocks.map { it.copy(id = SessionBuilder.newBlockId()) }
    val newLegacyMain = if (template.blocks.isEmpty()) template.mainSet else ""
    val newCooldowns = template.cooldownItems.map { it.copy() }
    val newLegacyCd = if (template.cooldownItems.isEmpty()) {
        data.cooldowns.firstOrNull { it.id == template.cooldownId }?.steps.orEmpty()
    } else ""

    return current.copy(
        appliedTemplateId = template.id,
        manualSessionLabel = if (newBlocks.isEmpty()) template.type else null,
        durationMinutesText = template.durationMinutes?.toString().orEmpty(),
        loopLengthMetersText = template.loopLengthMeters?.takeIf { it > 0L }?.toString()
            ?: current.loopLengthMetersText,
        warmupItems = newWarmups,
        legacyWarmupText = newLegacyWu,
        blocks = newBlocks,
        legacyMainSetText = newLegacyMain,
        activityItems = template.activityItems.map { it.copy() },
        cooldownItems = newCooldowns,
        legacyCooldownText = newLegacyCd,
        groupNote = if (template.notes.isNotBlank() && current.groupNote.isBlank()) template.notes else current.groupNote,
    )
}

private fun buildSessionFromDraft(draft: SessionDraftState): TrainingSession {
    val warmupSummary = if (draft.warmupItems.isNotEmpty()) {
        draft.warmupItems.joinToString(", ") { SessionBuilder.formatRoutineItem(it) }
    } else draft.legacyWarmupText
    val mainSetSummary = if (draft.blocks.isNotEmpty()) {
        SessionBuilder.formatBlocksSummary(draft.blocks)
    } else draft.legacyMainSetText.ifBlank { "${draft.effectiveSessionLabel} training" }
    val cooldownSummary = if (draft.cooldownItems.isNotEmpty()) {
        draft.cooldownItems.joinToString(", ") { SessionBuilder.formatRoutineItem(it) }
    } else draft.legacyCooldownText

    val timedList = mutableListOf<TimedEffort>()
    draft.timedBlocks.forEach { block ->
        val colLabel = SessionBuilder.shortBlockColumnLabel(block)
        draft.selectedChildIds.forEach { cid ->
            val key = "$cid|${block.id}"
            val raw = draft.timeEntries[key].orEmpty().trim()
            if (raw.isNotBlank()) {
                val parsed = CoachFormat.parseSmartTime(
                    raw = raw,
                    preferMinSec = SessionBuilder.isLongTimedEffort(block),
                    preferSeconds = SessionBuilder.isSprintEffort(block),
                    forcedUnit = draft.forcedUnits[key].orEmpty(),
                )
                timedList.add(
                    TimedEffort(
                        childId = cid,
                        distance = colLabel,
                        timeDisplay = parsed.display.ifBlank { raw },
                        timeMs = parsed.ms,
                        blockId = block.id,
                        effortLabel = colLabel,
                        unit = parsed.unit,
                    )
                )
            }
        }
    }

    return TrainingSession(
        dateIso = draft.dateIso,
        timeText = draft.timeText,
        locationId = draft.locationId,
        squadIds = draft.selectedSquadIds.toList(),
        childIds = draft.selectedChildIds.toList(),
        warmupText = warmupSummary,
        warmupItems = draft.warmupItems,
        type = draft.effectiveSessionLabel,
        mainSet = mainSetSummary,
        blocks = draft.blocks,
        activityItems = draft.activityItems,
        loopLengthMeters = draft.effectiveLoopMeters,
        distanceMeters = draft.calculatedMeters.takeIf { it > 0L },
        distanceOverrideMeters = draft.distanceOverrideText.toLongOrNull()?.takeIf { it > 0L },
        durationMinutes = draft.durationMinutesText.toLongOrNull(),
        cooldownText = cooldownSummary,
        cooldownItems = draft.cooldownItems,
        groupNote = draft.groupNote,
        childNotes = draft.childNoteInputs.filter { it.key in draft.selectedChildIds && it.value.isNotBlank() },
        times = timedList,
    )
}
