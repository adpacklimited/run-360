package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.RoutineItem
import com.example.data.SessionTemplate
import com.example.data.TimedEffort
import com.example.data.TrainingSession
import com.example.domain.CoachFormat
import com.example.domain.RoutineUndoAction
import com.example.domain.SessionBuilder
import com.example.domain.SessionDraftReducer
import com.example.domain.SessionDraftState
import com.example.ui.theme.CoachAlertRed
import com.example.ui.theme.CoachAmberSoft
import com.example.ui.theme.CoachBackground
import com.example.ui.theme.CoachOutline
import com.example.ui.theme.CoachSurface
import com.example.ui.theme.CoachTeal
import com.example.ui.theme.CoachTealSoft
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
    // Initialize draft once when empty (or when a plan prefill is passed)
    LaunchedEffect(prefill, data.activeLocations, data.templates) {
        if (prefill != null) {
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
    var athletesSectionY by remember { mutableIntStateOf(0) }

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
                        Text(
                            text = "Start over",
                            color = CoachAlertRed,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                },
            )
        },
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        bottomBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(CoachBackground)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
            ) {
                if (draft.selectedChildIds.isEmpty()) {
                    BigPrimaryButton(
                        text = "Choose athletes first",
                        onClick = {
                            scope.launch {
                                scrollState.animateScrollTo(athletesSectionY.coerceAtLeast(0))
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
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(scrollState)
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // 1. When & where
            SectionCard {
                Text("1. When & where", style = MaterialTheme.typography.titleMedium)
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
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
                Text("Location", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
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

            // 2. Start from a saved session
            if (data.templates.isNotEmpty()) {
                SectionCard {
                    Text("2. Start from a saved session (optional)", style = MaterialTheme.typography.titleMedium)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        data.templates.forEach { tpl ->
                            val selected = draft.appliedTemplateId == tpl.id
                            FilterChip(
                                selected = selected,
                                onClick = { onUpdateDraft { applyTemplateToDraft(it, tpl, data) } },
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

            // 3. Who came? (scroll target when "Choose athletes first" is tapped)
            SectionCard(
                modifier = Modifier.onGloballyPositioned { coords ->
                    athletesSectionY = coords.positionInParent().y.toInt()
                },
            ) {
                Text("3. Who came?", style = MaterialTheme.typography.titleMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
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
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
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

            // 4. Warm-up (tidy solid-green chips + Clear link with Undo)
            SectionCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        TintedLineIconBadge(
                            resId = R.drawable.ic_warmup,
                            contentDescription = "Warm-up",
                            containerSize = 40.dp,
                            iconSize = 24.dp,
                            containerColor = CoachAmberSoft,
                            iconTint = Color(0xFFB37400),
                            cornerRadius = 12.dp,
                        )
                        Text("4. Warm-up", style = MaterialTheme.typography.titleMedium)
                    }
                    if (draft.warmupItems.isNotEmpty()) {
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

            // 5. Main set (compact summary card — no big picture, no Session label chips!)
            SectionCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        TintedLineIconBadge(
                            resId = sessionTypeIconRes(draft.effectiveSessionLabel),
                            contentDescription = draft.effectiveSessionLabel,
                            containerSize = 40.dp,
                            iconSize = 24.dp,
                            containerColor = CoachTealSoft,
                            iconTint = CoachTeal,
                            cornerRadius = 12.dp,
                        )
                        Column {
                            Text("5. Main set", style = MaterialTheme.typography.titleMedium)
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = draft.effectiveSessionLabel,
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
                                ) {
                                    Text("Change", style = MaterialTheme.typography.labelLarge, color = CoachTextMuted)
                                }
                            }
                        }
                    }
                    Text(
                        text = totalDistLabel,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = CoachText,
                    )
                }

                if (draft.blocks.isEmpty()) {
                    Text(
                        text = if (draft.legacyMainSetText.isNotBlank()) draft.legacyMainSetText else "No blocks added yet.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = CoachTextMuted,
                    )
                } else {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = CoachBackground,
                        border = BorderStroke(1.dp, CoachOutline.copy(alpha = 0.5f)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            draft.blocks.forEach { block ->
                                Text(
                                    text = "• ${SessionDraftReducer.formatCompactBlockSummary(block)}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium,
                                    color = CoachText,
                                )
                            }
                        }
                    }
                }

                BigPrimaryButton(
                    text = if (draft.blocks.isEmpty()) "Add blocks" else "Edit blocks (${draft.blocks.size})",
                    onClick = { onUpdateDraft { it.copy(isMainSetBuilderOpen = true) } },
                    modifier = Modifier.testTag("open_main_set_builder_button"),
                )

                DistanceSummaryBar(
                    loopLengthMetersText = draft.loopLengthMetersText,
                    onLoopLengthChange = { v -> onUpdateDraft { it.copy(loopLengthMetersText = v) } },
                    calculatedMeters = draft.calculatedMeters,
                    overrideMetersText = draft.distanceOverrideText,
                    onOverrideMetersChange = { v -> onUpdateDraft { it.copy(distanceOverrideText = v) } },
                )
            }

            // 6. Times per child (for Timed blocks when athletes are ticked)
            if (timedBlocks.isNotEmpty() && selectedChildrenList.isNotEmpty()) {
                SectionCard {
                    Text("6. Times per child", style = MaterialTheme.typography.titleMedium)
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

            // 7. Activities & exercises (tidy solid-green chips + Clear link with Undo)
            SectionCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text("7. Activities & exercises", style = MaterialTheme.typography.titleMedium)
                    if (draft.activityItems.isNotEmpty()) {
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

            // 8. Cool-down & notes (tidy solid-green chips + Clear link with Undo)
            SectionCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text("8. Cool-down & notes", style = MaterialTheme.typography.titleMedium)
                    if (draft.cooldownItems.isNotEmpty()) {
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
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = draft.groupNote,
                    onValueChange = { n -> onUpdateDraft { it.copy(groupNote = n) } },
                    label = { Text("Group note") },
                    minLines = 2,
                    shape = RoundedCornerShape(14.dp),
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

            BigOutlinedButton(
                text = "Save as saved session",
                onClick = { showSaveTemplate = true },
                modifier = Modifier.testTag("save_as_template_button"),
            )
            Spacer(modifier = Modifier.height(16.dp))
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
            title = { Text("Save as saved session") },
            text = {
                OutlinedTextField(
                    value = tplName,
                    onValueChange = { tplName = it },
                    label = { Text("Template name (e.g. Tuesday mixed loops)") },
                    singleLine = true,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (tplName.isNotBlank()) {
                            onSaveTemplate(
                                SessionTemplate(
                                    name = tplName,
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
                ) { Text("Save template", color = CoachTeal, fontWeight = FontWeight.Bold) }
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
    val newWarmups = if (template.warmupItems.isNotEmpty()) template.warmupItems else emptyList()
    val newLegacyWu = if (template.warmupItems.isEmpty()) {
        data.warmups.firstOrNull { it.id == template.warmupId }?.steps.orEmpty()
    } else ""
    val newBlocks = if (template.blocks.isNotEmpty()) {
        template.blocks.map { it.copy(id = SessionBuilder.newBlockId()) }
    } else emptyList()
    val newLegacyMain = if (template.blocks.isEmpty()) template.mainSet else ""
    val newCooldowns = if (template.cooldownItems.isNotEmpty()) template.cooldownItems else emptyList()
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
        activityItems = template.activityItems,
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
