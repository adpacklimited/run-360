package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.PlanDay
import com.example.data.RoutineItem
import com.example.data.SessionTemplate
import com.example.domain.CoachFormat
import com.example.domain.PlanDomain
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

/**
 * Full-screen editor shared by Plan days AND Standard plans (`SessionTemplate`).
 * Reuses the exact same full-screen `MainSetBuilderScreen` and solid-green checklist chips
 * as Log a session, with compact summary rows so the whole workout fits comfortably.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PlanEditorScreen(
    title: String,
    data: CoachDataState,
    initialDraft: SessionDraftState,
    initialName: String,
    isStandardPlanMode: Boolean,
    showSaveAsStandardButton: Boolean,
    onCancel: () -> Unit,
    onSavePlanDay: ((planDay: PlanDay, summaryName: String) -> Unit)? = null,
    onSaveAsStandardPlan: (SessionTemplate) -> Unit,
    onAddCustomWarmupItem: (String) -> Unit,
    onAddCustomActivityItem: (String) -> Unit,
    onAddCustomCooldownItem: (String) -> Unit,
    existingTemplateId: String = "",
    existingCompleted: Boolean = false,
) {
    var draft by remember(initialDraft) { mutableStateOf(initialDraft) }
    var planName by remember(initialName) { mutableStateOf(initialName) }
    var expandedSection by remember { mutableStateOf<String?>(null) }
    var showSaveAsStandardDialog by remember { mutableStateOf(false) }

    BackHandler {
        if (draft.isMainSetBuilderOpen) {
            draft = draft.copy(isMainSetBuilderOpen = false)
        } else {
            onCancel()
        }
    }

    if (draft.isMainSetBuilderOpen) {
        MainSetBuilderScreen(
            draft = draft,
            onUpdateDraft = { reducer -> draft = reducer(draft) },
            onDone = { draft = draft.copy(isMainSetBuilderOpen = false) },
        )
        return
    }

    val totalMeters = draft.distanceOverrideText.toLongOrNull()?.takeIf { it > 0L } ?: draft.calculatedMeters
    val distLabel = if (totalMeters > 0L) SessionBuilder.formatDistance(totalMeters) else "0 m"
    val locName = data.locationsById[draft.locationId]?.name.orEmpty()
    val squadSummary = draft.selectedSquadIds.mapNotNull { data.squadsById[it]?.name }.joinToString(", ")

    Scaffold(
        containerColor = CoachBackground,
        topBar = { CoachTopBar(title = title, onBack = onCancel) },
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
                    if (showSaveAsStandardButton && !isStandardPlanMode) {
                        BigOutlinedButton(
                            text = "Save as standard plan",
                            onClick = { showSaveAsStandardDialog = true },
                            modifier = Modifier.testTag("plan_editor_save_as_standard_button"),
                        )
                    }
                    BigPrimaryButton(
                        text = if (isStandardPlanMode) "Save standard plan" else "Save plan",
                        onClick = {
                            if (isStandardPlanMode) {
                                val day = PlanDomain.draftToPlanDay(draft, planName.ifBlank { "Standard plan" })
                                onSaveAsStandardPlan(
                                    PlanDomain.planDayToStandardPlan(
                                        day = day,
                                        name = planName.ifBlank { "Standard plan" },
                                        existingId = existingTemplateId,
                                    )
                                )
                            } else {
                                val day = PlanDomain.draftToPlanDay(
                                    draft = draft,
                                    titleSummary = planName.ifBlank { draft.effectiveSessionLabel },
                                    existingCompleted = existingCompleted,
                                )
                                onSavePlanDay?.invoke(day, planName.ifBlank { day.summary })
                            }
                        },
                        modifier = Modifier.testTag("plan_editor_save_button"),
                    )
                }
            }
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 14.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedTextField(
                value = planName,
                onValueChange = { planName = it },
                label = { Text(if (isStandardPlanMode) "Standard plan name" else "Plan name (optional)") },
                placeholder = { Text("e.g. Loop & sprints") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("plan_editor_name_input"),
            )

            if (!isStandardPlanMode) {
                AccordionSummaryRow(
                    title = "When & where",
                    summary = listOfNotNull(
                        CoachFormat.formatDateIso(draft.dateIso),
                        CoachFormat.formatTime12(draft.timeText).ifBlank { null },
                        locName.ifBlank { null },
                    ).joinToString(" · "),
                    expanded = expandedSection == "when",
                    onToggle = { expandedSection = if (expandedSection == "when") null else "when" },
                    testTag = "plan_row_when",
                ) {
                    DatePickerField(
                        label = "Date",
                        dateIso = draft.dateIso,
                        onDateSelected = { d -> draft = draft.copy(dateIso = d) },
                    )
                    OutlinedTextField(
                        value = draft.timeText,
                        onValueChange = { t -> draft = draft.copy(timeText = t) },
                        label = { Text("Time (HH:mm)") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Text("Location", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        data.activeLocations.forEach { loc ->
                            val selected = draft.locationId == loc.id
                            FilterChip(
                                selected = selected,
                                onClick = {
                                    draft = draft.copy(
                                        locationId = loc.id,
                                        loopLengthMetersText = loc.loopLengthMeters?.toString().orEmpty(),
                                    )
                                },
                                label = { Text(loc.name + (loc.loopLengthMeters?.let { " (${it}m)" } ?: "")) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = CoachTeal,
                                    selectedLabelColor = Color.White,
                                ),
                            )
                        }
                    }
                }

                AccordionSummaryRow(
                    title = "Squad",
                    summary = squadSummary.ifBlank { "All / not picked" },
                    expanded = expandedSection == "squad",
                    onToggle = { expandedSection = if (expandedSection == "squad") null else "squad" },
                    testTag = "plan_row_squad",
                ) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        data.activeSquads.forEach { sq ->
                            val active = sq.id in draft.selectedSquadIds
                            FilterChip(
                                selected = active,
                                onClick = {
                                    draft = draft.copy(
                                        selectedSquadIds = if (active) draft.selectedSquadIds - sq.id else draft.selectedSquadIds + sq.id,
                                    )
                                },
                                label = { Text(sq.name) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = CoachTeal,
                                    selectedLabelColor = Color.White,
                                ),
                            )
                        }
                    }
                }
            }

            AccordionSummaryRow(
                title = "Warm-up",
                summary = if (draft.warmupItems.isEmpty()) "None" else "${draft.warmupItems.size} item${if (draft.warmupItems.size == 1) "" else "s"}",
                expanded = expandedSection == "warmup",
                onToggle = { expandedSection = if (expandedSection == "warmup") null else "warmup" },
                testTag = "plan_row_warmup",
            ) {
                if (draft.warmupItems.isNotEmpty()) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        TextButton(
                            onClick = { draft = draft.copy(warmupItems = emptyList()) },
                            modifier = Modifier.minimumInteractiveComponentSize(),
                        ) { Text("Clear", color = CoachAlertRed, fontWeight = FontWeight.Bold) }
                    }
                }
                RoutineChecklistSection(
                    availableItems = data.allWarmupItems,
                    selectedItems = draft.warmupItems,
                    onToggleItem = { name ->
                        draft = draft.copy(warmupItems = SessionDraftReducer.toggleRoutine(draft.warmupItems, name, "min"))
                    },
                    onUpdateItem = { updated ->
                        draft = draft.copy(warmupItems = SessionDraftReducer.updateRoutine(draft.warmupItems, updated))
                    },
                    onAddCustomItem = { name ->
                        onAddCustomWarmupItem(name)
                        if (draft.warmupItems.none { it.name.equals(name, ignoreCase = true) }) {
                            draft = draft.copy(warmupItems = draft.warmupItems + RoutineItem(name = name, unit = "min"))
                        }
                    },
                    defaultUnit = "min",
                    testTagPrefix = "plan_warmup",
                )
            }

            // Main set row -> opens full-screen MainSetBuilderScreen directly on button tap!
            Surface(
                onClick = { draft = draft.copy(isMainSetBuilderOpen = true) },
                shape = RoundedCornerShape(16.dp),
                color = CoachSurface,
                border = BorderStroke(1.2.dp, CoachTeal.copy(alpha = 0.55f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("plan_row_main_set"),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 58.dp)
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Main set",
                            style = MaterialTheme.typography.titleMedium,
                            color = CoachText,
                        )
                        val blkSummary = if (draft.blocks.isEmpty()) {
                            "Tap to add blocks"
                        } else {
                            "${draft.blocks.size} block${if (draft.blocks.size == 1) "" else "s"}, $distLabel · ${draft.effectiveSessionLabel}"
                        }
                        Text(
                            text = blkSummary,
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (draft.blocks.isEmpty()) CoachTextMuted else CoachTeal,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Text(
                        text = if (draft.blocks.isEmpty()) "Add" else "Edit",
                        style = MaterialTheme.typography.labelLarge,
                        color = CoachTeal,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }

            AccordionSummaryRow(
                title = "Activities",
                summary = if (draft.activityItems.isEmpty()) "None" else "${draft.activityItems.size} item${if (draft.activityItems.size == 1) "" else "s"}",
                expanded = expandedSection == "activities",
                onToggle = { expandedSection = if (expandedSection == "activities") null else "activities" },
                testTag = "plan_row_activities",
            ) {
                if (draft.activityItems.isNotEmpty()) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        TextButton(
                            onClick = { draft = draft.copy(activityItems = emptyList()) },
                            modifier = Modifier.minimumInteractiveComponentSize(),
                        ) { Text("Clear", color = CoachAlertRed, fontWeight = FontWeight.Bold) }
                    }
                }
                RoutineChecklistSection(
                    availableItems = data.allActivityItems,
                    selectedItems = draft.activityItems,
                    onToggleItem = { name ->
                        draft = draft.copy(activityItems = SessionDraftReducer.toggleRoutine(draft.activityItems, name, "sets"))
                    },
                    onUpdateItem = { updated ->
                        draft = draft.copy(activityItems = SessionDraftReducer.updateRoutine(draft.activityItems, updated))
                    },
                    onAddCustomItem = { name ->
                        onAddCustomActivityItem(name)
                        if (draft.activityItems.none { it.name.equals(name, ignoreCase = true) }) {
                            draft = draft.copy(activityItems = draft.activityItems + RoutineItem(name = name, unit = "sets"))
                        }
                    },
                    defaultUnit = "sets",
                    testTagPrefix = "plan_activity",
                )
            }

            AccordionSummaryRow(
                title = "Cool-down & notes",
                summary = listOfNotNull(
                    if (draft.cooldownItems.isNotEmpty()) "${draft.cooldownItems.size} item${if (draft.cooldownItems.size == 1) "" else "s"}" else null,
                    if (draft.groupNote.isNotBlank()) "note" else null,
                    if (totalMeters > 0L) distLabel else null,
                ).joinToString(" · ").ifBlank { "None" },
                expanded = expandedSection == "cooldown",
                onToggle = { expandedSection = if (expandedSection == "cooldown") null else "cooldown" },
                testTag = "plan_row_cooldown",
            ) {
                if (draft.cooldownItems.isNotEmpty()) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        TextButton(
                            onClick = { draft = draft.copy(cooldownItems = emptyList()) },
                            modifier = Modifier.minimumInteractiveComponentSize(),
                        ) { Text("Clear", color = CoachAlertRed, fontWeight = FontWeight.Bold) }
                    }
                }
                RoutineChecklistSection(
                    availableItems = data.allCooldownItems,
                    selectedItems = draft.cooldownItems,
                    onToggleItem = { name ->
                        draft = draft.copy(cooldownItems = SessionDraftReducer.toggleRoutine(draft.cooldownItems, name, "min"))
                    },
                    onUpdateItem = { updated ->
                        draft = draft.copy(cooldownItems = SessionDraftReducer.updateRoutine(draft.cooldownItems, updated))
                    },
                    onAddCustomItem = { name ->
                        onAddCustomCooldownItem(name)
                        if (draft.cooldownItems.none { it.name.equals(name, ignoreCase = true) }) {
                            draft = draft.copy(cooldownItems = draft.cooldownItems + RoutineItem(name = name, unit = "min"))
                        }
                    },
                    defaultUnit = "min",
                    testTagPrefix = "plan_cooldown",
                )
                DistanceSummaryBar(
                    loopLengthMetersText = draft.loopLengthMetersText,
                    onLoopLengthChange = { v -> draft = draft.copy(loopLengthMetersText = v) },
                    calculatedMeters = draft.calculatedMeters,
                    overrideMetersText = draft.distanceOverrideText,
                    onOverrideMetersChange = { v -> draft = draft.copy(distanceOverrideText = v) },
                )
                OutlinedTextField(
                    value = draft.durationMinutesText,
                    onValueChange = { v -> draft = draft.copy(durationMinutesText = v.filter { c -> c.isDigit() }) },
                    label = { Text("Planned duration (minutes, optional)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = draft.groupNote,
                    onValueChange = { n -> draft = draft.copy(groupNote = n) },
                    label = { Text("Notes (optional)") },
                    minLines = 2,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
        }
    }

    if (showSaveAsStandardDialog) {
        var stdName by remember(planName) { mutableStateOf(planName.ifBlank { draft.effectiveSessionLabel }) }
        AlertDialog(
            onDismissRequest = { showSaveAsStandardDialog = false },
            title = { Text("Save as standard plan") },
            text = {
                OutlinedTextField(
                    value = stdName,
                    onValueChange = { stdName = it },
                    label = { Text("Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (stdName.isNotBlank()) {
                            val day = PlanDomain.draftToPlanDay(draft, stdName.trim())
                            onSaveAsStandardPlan(PlanDomain.planDayToStandardPlan(day, stdName.trim()))
                            showSaveAsStandardDialog = false
                        }
                    },
                    modifier = Modifier.height(48.dp),
                ) { Text("Save", color = CoachTeal, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { showSaveAsStandardDialog = false }, modifier = Modifier.height(48.dp)) {
                    Text("Cancel", color = CoachTextMuted)
                }
            },
        )
    }
}

/**
 * Reusable single-line summary row that expands inline when tapped.
 * Used by both Log a session (Part B) and PlanEditorScreen (Part A).
 */
@Composable
fun AccordionSummaryRow(
    title: String,
    summary: String,
    expanded: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
    accentColor: Color = CoachTeal,
    testTag: String = "",
    content: @Composable () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = CoachSurface,
        border = BorderStroke(
            width = if (expanded) 1.5.dp else 1.dp,
            color = if (expanded) accentColor.copy(alpha = 0.7f) else CoachOutline.copy(alpha = 0.55f),
        ),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 54.dp)
                    .clickable(onClick = onToggle)
                    .padding(horizontal = 16.dp, vertical = 10.dp)
                    .let { if (testTag.isNotBlank()) it.testTag(testTag) else it },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = CoachText,
                )
                Text(
                    text = summary,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (expanded) accentColor else CoachTextMuted,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Icon(
                    imageVector = if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                    contentDescription = if (expanded) "Collapse $title" else "Expand $title",
                    tint = CoachTextMuted,
                    modifier = Modifier.size(22.dp),
                )
            }
            AnimatedVisibility(visible = expanded) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 14.dp, end = 14.dp, bottom = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    HorizontalDivider(color = CoachOutline.copy(alpha = 0.35f))
                    content()
                }
            }
        }
    }
}
