package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.PlanDay
import com.example.data.SessionTemplate
import com.example.data.TrainingPlan
import com.example.domain.CoachFormat
import com.example.domain.MessageComposer
import com.example.domain.PlanDomain
import com.example.domain.SessionBuilder
import com.example.domain.SessionDraftReducer
import com.example.domain.SessionDraftState
import com.example.ui.theme.CoachAlertRed
import com.example.ui.theme.CoachAmber
import com.example.ui.theme.CoachBackground
import com.example.ui.theme.CoachOutline
import com.example.ui.theme.CoachPaidGreen
import com.example.ui.theme.CoachSurface
import com.example.ui.theme.CoachTeal
import com.example.ui.theme.CoachTealSoft
import com.example.ui.theme.CoachText
import com.example.ui.theme.CoachTextMuted

private data class PlannedDayEntry(
    val plan: TrainingPlan,
    val dayIndex: Int,
    val rawDay: PlanDay,
    val resolvedDay: PlanDay,
)

@Composable
fun PlansScreen(
    data: CoachDataState,
    onBack: () -> Unit,
    onSavePlan: (TrainingPlan, String) -> Unit,
    onDeletePlanDay: (TrainingPlan, Int) -> Unit,
    onSaveTemplate: (SessionTemplate) -> Unit,
    onDeleteTemplate: (SessionTemplate) -> Unit,
    onStartSession: (SessionPrefill) -> Unit,
    onSharePlanMessage: (MessageDraftRequest) -> Unit,
    onAddCustomWarmupItem: (String) -> Unit,
    onAddCustomActivityItem: (String) -> Unit,
    onAddCustomCooldownItem: (String) -> Unit,
) {
    val todayIso = remember { CoachFormat.todayIso() }
    var selectedDateIso by remember { mutableStateOf(todayIso) }
    var showStandardPlansManage by remember { mutableStateOf(false) }
    var showStandardPlansPicker by remember { mutableStateOf(false) }
    var editingEntry by remember { mutableStateOf<PlannedDayEntry?>(null) }
    var isBuildingNewDay by remember { mutableStateOf(false) }
    var copyingEntry by remember { mutableStateOf<PlannedDayEntry?>(null) }
    var saveStandardEntry by remember { mutableStateOf<PlannedDayEntry?>(null) }
    var deletingEntry by remember { mutableStateOf<PlannedDayEntry?>(null) }

    val weekDates = remember(selectedDateIso) { PlanDomain.buildWeekDates(selectedDateIso) }
    val allEntries = remember(data.plans, data.locationsById, data.templatesById, data.warmupsById, data.cooldownsById) {
        data.plans.flatMap { plan ->
            plan.days.mapIndexed { idx, day ->
                val resolved = PlanDomain.resolvePlanDay(
                    plan = plan,
                    day = day,
                    locationsById = data.locationsById,
                    templatesById = data.templatesById,
                    warmupsById = data.warmupsById,
                    cooldownsById = data.cooldownsById,
                )
                PlannedDayEntry(plan, idx, day, resolved)
            }
        }
    }
    val entriesForDay = remember(allEntries, selectedDateIso) {
        allEntries.filter { it.rawDay.dateIso == selectedDateIso }
            .sortedBy { it.rawDay.timeText }
    }
    val datesWithPlans = remember(allEntries) { allEntries.map { it.rawDay.dateIso }.toSet() }
    val entriesForWeek = remember(allEntries, weekDates) {
        val weekSet = weekDates.toSet()
        allEntries.filter { it.rawDay.dateIso in weekSet }
    }

    // Sub-screens
    if (showStandardPlansManage) {
        StandardPlansScreen(
            data = data,
            onBack = { showStandardPlansManage = false },
            onSaveTemplate = onSaveTemplate,
            onDeleteTemplate = onDeleteTemplate,
            onAddCustomWarmupItem = onAddCustomWarmupItem,
            onAddCustomActivityItem = onAddCustomActivityItem,
            onAddCustomCooldownItem = onAddCustomCooldownItem,
        )
        return
    }

    if (showStandardPlansPicker) {
        StandardPlansScreen(
            data = data,
            pickerTitle = "Pick a standard plan",
            onBack = { showStandardPlansPicker = false },
            onPickForDay = { tpl ->
                val defaultLoc = data.activeLocations.firstOrNull()
                val copiedDay = PlanDomain.copyTemplateIntoPlanDay(
                    template = tpl,
                    dateIso = selectedDateIso,
                    timeText = "07:00",
                    locationId = defaultLoc?.id.orEmpty(),
                    squadIds = data.activeSquads.firstOrNull()?.let { listOf(it.id) }.orEmpty(),
                    locationLoopMeters = defaultLoc?.loopLengthMeters,
                    warmupsById = data.warmupsById,
                    cooldownsById = data.cooldownsById,
                )
                val newPlan = TrainingPlan(
                    title = copiedDay.summary,
                    startDateIso = selectedDateIso,
                    endDateIso = selectedDateIso,
                    squadIds = copiedDay.squadIds,
                    days = listOf(copiedDay),
                )
                onSavePlan(newPlan, "Copied \"${tpl.name}\" into ${CoachFormat.formatDateIso(selectedDateIso)}")
                showStandardPlansPicker = false
            },
            onSaveTemplate = onSaveTemplate,
            onDeleteTemplate = onDeleteTemplate,
            onAddCustomWarmupItem = onAddCustomWarmupItem,
            onAddCustomActivityItem = onAddCustomActivityItem,
            onAddCustomCooldownItem = onAddCustomCooldownItem,
        )
        return
    }

    if (isBuildingNewDay || editingEntry != null) {
        val current = editingEntry
        val initialDraft = remember(current?.plan?.id, current?.dayIndex, selectedDateIso) {
            if (current != null) {
                PlanDomain.planDayToDraft(current.resolvedDay, data.locationsById)
            } else {
                val defaultLoc = data.activeLocations.firstOrNull()
                SessionDraftState(
                    initialized = true,
                    dateIso = selectedDateIso,
                    timeText = "07:00",
                    locationId = defaultLoc?.id.orEmpty(),
                    loopLengthMetersText = defaultLoc?.loopLengthMeters?.toString().orEmpty(),
                    selectedSquadIds = setOfNotNull(data.activeSquads.firstOrNull()?.id),
                )
            }
        }
        PlanEditorScreen(
            title = if (current == null) "New plan" else "Edit plan",
            data = data,
            initialDraft = initialDraft,
            initialName = current?.rawDay?.summary.orEmpty(),
            isStandardPlanMode = false,
            showSaveAsStandardButton = true,
            existingCompleted = current?.rawDay?.completed ?: false,
            onCancel = {
                isBuildingNewDay = false
                editingEntry = null
            },
            onSavePlanDay = { updatedDay, summaryName ->
                val dayWithName = updatedDay.copy(summary = summaryName.ifBlank { updatedDay.summary })
                if (current == null) {
                    val plan = TrainingPlan(
                        title = dayWithName.summary,
                        startDateIso = dayWithName.dateIso,
                        endDateIso = dayWithName.dateIso,
                        squadIds = dayWithName.squadIds,
                        days = listOf(dayWithName),
                    )
                    onSavePlan(plan, "Plan saved")
                } else {
                    val nextDays = current.plan.days.mapIndexed { idx, d ->
                        if (idx == current.dayIndex) dayWithName else d
                    }
                    val updatedPlan = current.plan.copy(
                        startDateIso = nextDays.minOf { it.dateIso },
                        endDateIso = nextDays.maxOf { it.dateIso },
                        days = nextDays,
                    )
                    onSavePlan(updatedPlan, "Plan updated")
                }
                selectedDateIso = dayWithName.dateIso
                isBuildingNewDay = false
                editingEntry = null
            },
            onSaveAsStandardPlan = { onSaveTemplate(it) },
            onAddCustomWarmupItem = onAddCustomWarmupItem,
            onAddCustomActivityItem = onAddCustomActivityItem,
            onAddCustomCooldownItem = onAddCustomCooldownItem,
        )
        return
    }

    BackHandler { onBack() }

    Scaffold(
        containerColor = CoachBackground,
        topBar = {
            CoachTopBar(
                title = "Plans",
                onBack = onBack,
                actions = {
                    TextButton(
                        onClick = { showStandardPlansManage = true },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("open_standard_plans_button"),
                    ) {
                        Text("Standard", color = CoachTeal, fontWeight = FontWeight.Bold)
                    }
                    if (entriesForWeek.isNotEmpty()) {
                        IconButton(
                            onClick = {
                                val squadNames = entriesForWeek
                                    .flatMap { it.resolvedDay.squadIds }
                                    .distinct()
                                    .mapNotNull { data.squadsById[it]?.name }
                                val msg = MessageComposer.weekPlanMessage(
                                    title = "Week of ${PlanDomain.formatWeekRange(weekDates)}",
                                    entries = entriesForWeek.map { it.plan to it.rawDay },
                                    locationsById = data.locationsById,
                                    templatesById = data.templatesById,
                                    squadNames = squadNames,
                                    showNames = false,
                                    namedChildren = emptyList(),
                                )
                                onSharePlanMessage(
                                    MessageDraftRequest(
                                        type = MessageComposer.TYPE_PLAN_AHEAD,
                                        recipientLabel = squadNames.joinToString(", ").ifBlank { "Parents group" },
                                        prefilledText = msg,
                                    )
                                )
                            },
                            modifier = Modifier.testTag("share_week_plan_message_button"),
                        ) {
                            Icon(Icons.Filled.Share, contentDescription = "This week's plan message", tint = CoachTeal)
                        }
                    }
                },
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 14.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            // Compact week strip
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = CoachSurface,
                border = BorderStroke(1.dp, CoachOutline.copy(alpha = 0.6f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        IconButton(
                            onClick = { selectedDateIso = PlanDomain.shiftWeeksIso(selectedDateIso, -1) },
                            modifier = Modifier.testTag("plans_prev_week_button"),
                        ) {
                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Previous week", tint = CoachText)
                        }
                        Text(
                            text = PlanDomain.formatWeekRange(weekDates),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = CoachText,
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            TextButton(
                                onClick = { selectedDateIso = todayIso },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("plans_today_button"),
                            ) {
                                Text("Today", color = CoachTeal, fontWeight = FontWeight.Bold)
                            }
                            IconButton(
                                onClick = { selectedDateIso = PlanDomain.shiftWeeksIso(selectedDateIso, 1) },
                                modifier = Modifier.testTag("plans_next_week_button"),
                            ) {
                                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Next week", tint = CoachText)
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        weekDates.forEach { dateIso ->
                            val isSelected = dateIso == selectedDateIso
                            val isToday = dateIso == todayIso
                            val hasPlan = dateIso in datesWithPlans
                            Surface(
                                onClick = { selectedDateIso = dateIso },
                                shape = RoundedCornerShape(12.dp),
                                color = if (isSelected) CoachTeal else Color.Transparent,
                                border = if (isToday && !isSelected) BorderStroke(1.5.dp, CoachAmber) else null,
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 52.dp)
                                    .testTag("plans_day_$dateIso"),
                            ) {
                                Column(
                                    modifier = Modifier.padding(vertical = 6.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(2.dp),
                                ) {
                                    Text(
                                        text = PlanDomain.formatShortDayName(dateIso),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (isSelected) Color.White.copy(alpha = 0.9f) else CoachTextMuted,
                                    )
                                    Text(
                                        text = PlanDomain.formatDayNumber(dateIso),
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isSelected) Color.White else CoachText,
                                    )
                                    Box(
                                        modifier = Modifier
                                            .size(6.dp)
                                            .clip(CircleShape)
                                            .background(
                                                when {
                                                    !hasPlan -> Color.Transparent
                                                    isSelected -> CoachAmber
                                                    else -> CoachTeal
                                                }
                                            ),
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Day heading
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = PlanDomain.formatFullDateWithDay(selectedDateIso),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = CoachText,
                )
                if (entriesForDay.isNotEmpty()) {
                    Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        TextButton(
                            onClick = { showStandardPlansPicker = true },
                            modifier = Modifier.minimumInteractiveComponentSize(),
                        ) { Text("+ Standard", color = CoachTeal, fontWeight = FontWeight.SemiBold) }
                        TextButton(
                            onClick = { isBuildingNewDay = true },
                            modifier = Modifier.minimumInteractiveComponentSize(),
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = null, tint = CoachTeal, modifier = Modifier.size(18.dp))
                            Text(" New", color = CoachTeal, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            // Empty day: two large buttons
            if (entriesForDay.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = CoachSurface,
                    border = BorderStroke(1.dp, CoachOutline.copy(alpha = 0.55f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            text = "Nothing planned for this day yet.",
                            style = MaterialTheme.typography.bodyLarge,
                            color = CoachTextMuted,
                        )
                        BigPrimaryButton(
                            text = "Use a standard plan",
                            onClick = { showStandardPlansPicker = true },
                            modifier = Modifier.testTag("empty_day_use_standard_button"),
                        )
                        BigOutlinedButton(
                            text = "Build a new plan",
                            onClick = { isBuildingNewDay = true },
                            modifier = Modifier.testTag("empty_day_build_new_button"),
                        )
                    }
                }
            } else {
                // One compact card per plan on this day (fits a normal session on ONE S20 screen!)
                entriesForDay.forEach { entry ->
                    DayPlanCompactCard(
                        entry = entry,
                        data = data,
                        onStartSession = {
                            onStartSession(
                                PlanDomain.planDayToSessionPrefill(
                                    plan = entry.plan,
                                    dayIndex = entry.dayIndex,
                                    day = entry.rawDay,
                                    activeChildren = data.activeChildren,
                                    locationsById = data.locationsById,
                                    templatesById = data.templatesById,
                                    warmupsById = data.warmupsById,
                                    cooldownsById = data.cooldownsById,
                                )
                            )
                        },
                        onEdit = { editingEntry = entry },
                        onCopyToAnotherDay = { copyingEntry = entry },
                        onSaveAsStandard = { saveStandardEntry = entry },
                        onDelete = { deletingEntry = entry },
                    )
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }

    copyingEntry?.let { entry ->
        var targetDate by remember(entry.rawDay.dateIso) {
            mutableStateOf(CoachFormat.shiftDaysIso(entry.rawDay.dateIso, 2))
        }
        AlertDialog(
            onDismissRequest = { copyingEntry = null },
            title = { Text("Copy to another day") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Makes a separate copy — changing either day won't affect the other.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = CoachTextMuted,
                    )
                    DatePickerField(label = "Day", dateIso = targetDate, onDateSelected = { targetDate = it })
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val copied = PlanDomain.copyPlanDayToDate(entry.resolvedDay, targetDate)
                        val newPlan = TrainingPlan(
                            title = copied.summary.ifBlank { "Training plan" },
                            startDateIso = targetDate,
                            endDateIso = targetDate,
                            squadIds = copied.squadIds,
                            childIds = copied.childIds,
                            days = listOf(copied),
                        )
                        onSavePlan(newPlan, "Copied to ${CoachFormat.formatDateIso(targetDate)}")
                        selectedDateIso = targetDate
                        copyingEntry = null
                    },
                    modifier = Modifier.height(48.dp),
                ) { Text("Copy plan", color = CoachTeal, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { copyingEntry = null }, modifier = Modifier.height(48.dp)) {
                    Text("Cancel", color = CoachTextMuted)
                }
            },
        )
    }

    saveStandardEntry?.let { entry ->
        var stdName by remember(entry.resolvedDay.summary) {
            mutableStateOf(entry.resolvedDay.summary.ifBlank { "Standard plan" })
        }
        AlertDialog(
            onDismissRequest = { saveStandardEntry = null },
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
                            onSaveTemplate(PlanDomain.planDayToStandardPlan(entry.resolvedDay, stdName.trim()))
                            saveStandardEntry = null
                        }
                    },
                    modifier = Modifier.height(48.dp),
                ) { Text("Save", color = CoachTeal, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { saveStandardEntry = null }, modifier = Modifier.height(48.dp)) {
                    Text("Cancel", color = CoachTextMuted)
                }
            },
        )
    }

    deletingEntry?.let { entry ->
        AlertDialog(
            onDismissRequest = { deletingEntry = null },
            title = { Text("Remove this plan day?") },
            text = { Text("This removes \"${entry.resolvedDay.summary}\" from ${PlanDomain.formatFullDateWithDay(entry.rawDay.dateIso)}.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeletePlanDay(entry.plan, entry.dayIndex)
                        deletingEntry = null
                    },
                    modifier = Modifier.height(48.dp),
                ) { Text("Remove", color = CoachAlertRed, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { deletingEntry = null }, modifier = Modifier.height(48.dp)) {
                    Text("Cancel", color = CoachTextMuted)
                }
            },
        )
    }
}

@Composable
private fun DayPlanCompactCard(
    entry: PlannedDayEntry,
    data: CoachDataState,
    onStartSession: () -> Unit,
    onEdit: () -> Unit,
    onCopyToAnotherDay: () -> Unit,
    onSaveAsStandard: () -> Unit,
    onDelete: () -> Unit,
) {
    val day = entry.resolvedDay
    val loc = data.locationsById[day.locationId]
    val squadNames = day.squadIds.mapNotNull { data.squadsById[it]?.name }.joinToString(", ")
    val timeText = CoachFormat.formatTime12(day.timeText)
    val totalMeters = PlanDomain.effectiveDistanceMeters(day, loc?.loopLengthMeters)
    val metaLine = listOfNotNull(
        timeText.ifBlank { null },
        loc?.name?.ifBlank { null },
        squadNames.ifBlank { null },
    ).joinToString(" · ")

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = CoachSurface,
        border = BorderStroke(1.2.dp, if (day.completed) CoachPaidGreen.copy(alpha = 0.6f) else CoachOutline.copy(alpha = 0.65f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = day.summary.ifBlank { day.type.ifBlank { "Training session" } },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = CoachText,
                    )
                    if (metaLine.isNotBlank()) {
                        Text(
                            text = metaLine,
                            style = MaterialTheme.typography.bodySmall,
                            color = CoachTeal,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                if (day.completed) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Icon(Icons.Filled.CheckCircle, contentDescription = "Done", tint = CoachPaidGreen, modifier = Modifier.size(18.dp))
                        Text("Done", style = MaterialTheme.typography.labelMedium, color = CoachPaidGreen, fontWeight = FontWeight.Bold)
                    }
                } else if (totalMeters > 0L) {
                    Text(
                        text = SessionBuilder.formatDistance(totalMeters),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = CoachText,
                    )
                }
            }

            HorizontalDivider(color = CoachOutline.copy(alpha = 0.35f))

            // Compact one-line items (fits a normal session on ONE S20 screen without scrolling)
            if (day.warmupItems.isNotEmpty()) {
                CompactPlanLine("Warm-up", day.warmupItems.joinToString(", ") { SessionBuilder.formatRoutineItem(it) })
            } else if (day.warmupText.isNotBlank()) {
                CompactPlanLine("Warm-up", day.warmupText)
            }

            if (day.blocks.isNotEmpty()) {
                day.blocks.forEach { blk ->
                    Text(
                        text = "• ${SessionDraftReducer.formatCompactBlockSummary(blk)}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = CoachText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            } else if (day.mainSetText.isNotBlank()) {
                CompactPlanLine("Main set", day.mainSetText)
            }

            if (day.activityItems.isNotEmpty()) {
                CompactPlanLine("Activities", day.activityItems.joinToString(", ") { SessionBuilder.formatRoutineItem(it) })
            }

            if (day.cooldownItems.isNotEmpty()) {
                CompactPlanLine("Cool-down", day.cooldownItems.joinToString(", ") { SessionBuilder.formatRoutineItem(it) })
            } else if (day.cooldownText.isNotBlank()) {
                CompactPlanLine("Cool-down", day.cooldownText)
            }

            val effLoop = day.loopLengthMeters?.takeIf { it > 0L } ?: loc?.loopLengthMeters?.takeIf { it > 0L }
            if (day.completed && totalMeters > 0L) {
                Text(
                    text = listOfNotNull(
                        effLoop?.let { "1 loop = ${CoachFormat.formatNumber(it)} m" },
                        "Total: ${SessionBuilder.formatDistance(totalMeters)}",
                    ).joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall,
                    color = CoachTextMuted,
                )
            } else if (effLoop != null) {
                Text(
                    text = "1 loop = ${CoachFormat.formatNumber(effLoop)} m",
                    style = MaterialTheme.typography.bodySmall,
                    color = CoachTextMuted,
                )
            }

            if (day.notes.isNotBlank()) {
                Text(
                    text = day.notes,
                    style = MaterialTheme.typography.bodySmall,
                    color = CoachTextMuted,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Spacer(modifier = Modifier.height(2.dp))
            BigPrimaryButton(
                text = if (day.completed) "Start session again" else "Start session",
                onClick = onStartSession,
                modifier = Modifier.testTag("start_session_from_plan_${entry.plan.id}_${entry.dayIndex}"),
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    TextButton(
                        onClick = onEdit,
                        modifier = Modifier.minimumInteractiveComponentSize(),
                    ) {
                        Icon(Icons.Filled.Edit, contentDescription = null, tint = CoachTeal, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Edit", color = CoachTeal, fontWeight = FontWeight.SemiBold)
                    }
                    TextButton(
                        onClick = onCopyToAnotherDay,
                        modifier = Modifier.minimumInteractiveComponentSize(),
                    ) {
                        Icon(Icons.Filled.ContentCopy, contentDescription = null, tint = CoachTeal, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Copy", color = CoachTeal, fontWeight = FontWeight.SemiBold)
                    }
                    TextButton(
                        onClick = onSaveAsStandard,
                        modifier = Modifier.minimumInteractiveComponentSize(),
                    ) {
                        Text("Save std", color = CoachTeal, fontWeight = FontWeight.SemiBold)
                    }
                }
                IconButton(onClick = onDelete) {
                    Icon(Icons.Filled.DeleteOutline, contentDescription = "Remove plan day", tint = CoachAlertRed)
                }
            }
        }
    }
}

@Composable
private fun CompactPlanLine(label: String, text: String) {
    Text(
        text = "$label: $text",
        style = MaterialTheme.typography.bodyMedium,
        color = CoachText,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}
