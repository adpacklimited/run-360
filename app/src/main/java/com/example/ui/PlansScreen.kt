package com.example.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.PlanDay
import com.example.data.SessionTemplate
import com.example.data.TrainingPlan
import com.example.domain.CoachFormat
import com.example.domain.MessageComposer
import com.example.ui.theme.CoachBackground
import com.example.ui.theme.CoachPaidGreen
import com.example.ui.theme.CoachTeal
import com.example.ui.theme.CoachTealSoft
import com.example.ui.theme.CoachTextMuted

@Composable
fun PlansScreen(
    data: CoachDataState,
    onBack: () -> Unit,
    onSavePlan: (TrainingPlan) -> Unit,
    onMarkAsDone: (SessionPrefill) -> Unit,
    onSharePlanMessage: (MessageDraftRequest) -> Unit,
) {
    var showCreateDialog by remember { mutableStateOf(false) }

    Scaffold(
        containerColor = CoachBackground,
        topBar = { CoachTopBar("Plans", onBack = onBack) },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showCreateDialog = true },
                containerColor = CoachTeal,
                contentColor = Color.White,
                modifier = Modifier.testTag("add_plan_fab"),
            ) {
                Row(modifier = Modifier.padding(horizontal = 16.dp)) {
                    Icon(Icons.Filled.Add, contentDescription = "New plan")
                    Text(" New plan", style = MaterialTheme.typography.labelLarge)
                }
            }
        },
    ) { innerPadding ->
        if (data.plans.isEmpty()) {
            IllustratedEmptyState(
                imageRes = R.drawable.img_child_cycling_1798467626916,
                imageDescription = "Smiling child riding a bicycle",
                message = "No training plans yet. Create a single session or week plan.",
                actionLabel = "Create plan",
                onAction = { showCreateDialog = true },
                modifier = Modifier.padding(innerPadding),
            )
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                items(data.plans, key = { it.id }) { plan ->
                    val squadNames = plan.squadIds.mapNotNull { data.squadsById[it]?.name }
                    val hasBike = plan.days.any { d ->
                        data.templatesById[d.templateId]?.type == SessionTemplate.TYPE_BIKE ||
                            d.summary.contains("bike", ignoreCase = true) ||
                            d.summary.contains("cycl", ignoreCase = true)
                    }
                    SectionCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(plan.title, style = MaterialTheme.typography.titleLarge)
                                Text(
                                    text = "${CoachFormat.formatDateIso(plan.startDateIso)}" +
                                        (if (plan.endDateIso.isNotBlank() && plan.endDateIso != plan.startDateIso) " – ${CoachFormat.formatDateIso(plan.endDateIso)}" else "") +
                                        (if (squadNames.isNotEmpty()) " · ${squadNames.joinToString(", ")}" else ""),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = CoachTextMuted,
                                )
                            }
                            StoryThumbnail(
                                resId = if (hasBike) R.drawable.img_child_cycling_1798467626916 else R.drawable.img_child_running_1798467626384,
                                contentDescription = if (hasBike) "Cycling plan" else "Running plan",
                                width = 84.dp,
                                height = 62.dp,
                            )
                        }

                        plan.days.forEachIndexed { idx, day ->
                            val locName = data.locationsById[day.locationId]?.name.orEmpty()
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = "${CoachFormat.formatDateIso(day.dateIso)} ${CoachFormat.formatTime12(day.timeText)}: ${day.summary}",
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                if (locName.isNotBlank() || day.notes.isNotBlank()) {
                                    Text(
                                        text = listOfNotNull(locName.ifBlank { null }, day.notes.ifBlank { null }).joinToString(" · "),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = CoachTextMuted,
                                    )
                                }
                                if (day.completed) {
                                    Text("Logged as done", style = MaterialTheme.typography.labelMedium, color = CoachPaidGreen)
                                } else {
                                    TextButton(
                                        onClick = {
                                            val members = data.activeChildren
                                                .filter { c -> plan.squadIds.any { it in c.squadIds } || c.id in plan.childIds }
                                                .map { it.id }
                                            onMarkAsDone(
                                                SessionPrefill(
                                                    dateIso = day.dateIso,
                                                    timeText = day.timeText,
                                                    locationId = day.locationId,
                                                    squadIds = plan.squadIds,
                                                    childIds = members,
                                                    templateId = day.templateId,
                                                    sourcePlanId = plan.id,
                                                    sourcePlanDayIndex = idx,
                                                )
                                            )
                                        },
                                        modifier = Modifier.height(48.dp),
                                    ) { Text("Mark as done", color = CoachTeal, fontWeight = FontWeight.Bold) }
                                }
                            }
                        }

                        BigOutlinedButton(
                            text = "Make \"This week's plan\" message",
                            onClick = {
                                val text = MessageComposer.planAhead(
                                    plan = plan,
                                    locationsById = data.locationsById,
                                    templatesById = data.templatesById,
                                    squadNames = squadNames,
                                    showNames = false,
                                    namedChildren = plan.childIds.mapNotNull { data.childrenById[it] },
                                )
                                onSharePlanMessage(
                                    MessageDraftRequest(
                                        type = MessageComposer.TYPE_PLAN_AHEAD,
                                        planId = plan.id,
                                        recipientLabel = squadNames.joinToString(", ").ifBlank { "Parents group" },
                                        prefilledText = text,
                                    )
                                )
                            },
                            modifier = Modifier.testTag("plan_to_message_${plan.id}"),
                        )
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        CreatePlanDialog(
            data = data,
            onDismiss = { showCreateDialog = false },
            onSave = { plan ->
                onSavePlan(plan)
                showCreateDialog = false
            },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CreatePlanDialog(
    data: CoachDataState,
    onDismiss: () -> Unit,
    onSave: (TrainingPlan) -> Unit,
) {
    var title by remember { mutableStateOf("Next week's plan") }
    var startDate by remember { mutableStateOf(CoachFormat.todayIso()) }
    var selectedSquadIds by remember { mutableStateOf(setOfNotNull(data.activeSquads.firstOrNull()?.id)) }
    val draftDays = remember { mutableStateListOf<PlanDay>() }
    var dayDate by remember { mutableStateOf(CoachFormat.todayIso()) }
    var dayTime by remember { mutableStateOf("16:00") }
    var dayLocationId by remember { mutableStateOf(data.activeLocations.firstOrNull()?.id.orEmpty()) }
    var dayTemplateId by remember { mutableStateOf(data.templates.firstOrNull()?.id.orEmpty()) }
    var daySummary by remember { mutableStateOf(data.templates.firstOrNull()?.name.orEmpty()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("New training plan") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Plan title") }, singleLine = true)
                DatePickerField(label = "Start", dateIso = startDate, onDateSelected = { startDate = it })
                Text("Squad", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    data.activeSquads.forEach { sq ->
                        val picked = sq.id in selectedSquadIds
                        FilterChip(
                            selected = picked,
                            onClick = { selectedSquadIds = if (picked) selectedSquadIds - sq.id else selectedSquadIds + sq.id },
                            label = { Text(sq.name) },
                            colors = FilterChipDefaults.filterChipColors(selectedContainerColor = CoachTealSoft, selectedLabelColor = CoachTeal),
                        )
                    }
                }
                Spacer(Modifier.height(4.dp))
                Text("Add day from saved session", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                DatePickerField(label = "Day", dateIso = dayDate, onDateSelected = { dayDate = it })
                OutlinedTextField(value = dayTime, onValueChange = { dayTime = it }, label = { Text("Time (HH:mm)") }, singleLine = true)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    data.templates.forEach { tpl ->
                        FilterChip(
                            selected = dayTemplateId == tpl.id,
                            onClick = {
                                dayTemplateId = tpl.id
                                daySummary = tpl.name
                            },
                            label = { Text(tpl.name) },
                        )
                    }
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    data.activeLocations.forEach { loc ->
                        FilterChip(selected = dayLocationId == loc.id, onClick = { dayLocationId = loc.id }, label = { Text(loc.name) })
                    }
                }
                OutlinedTextField(value = daySummary, onValueChange = { daySummary = it }, label = { Text("Session label") }, singleLine = true)
                TextButton(
                    onClick = {
                        draftDays.add(
                            PlanDay(
                                dateIso = dayDate,
                                timeText = dayTime,
                                locationId = dayLocationId,
                                templateId = dayTemplateId,
                                summary = daySummary.ifBlank { "Training session" },
                            )
                        )
                        dayDate = CoachFormat.shiftDaysIso(dayDate, 2)
                    },
                    modifier = Modifier.height(48.dp),
                ) { Text("+ Add day to plan", color = CoachTeal, fontWeight = FontWeight.Bold) }

                draftDays.forEach { d ->
                    Text(
                        text = "• ${CoachFormat.formatDateIso(d.dateIso)}: ${d.summary}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = CoachTextMuted,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val daysToSave = if (draftDays.isEmpty()) {
                        listOf(PlanDay(dayDate, dayTime, dayLocationId, dayTemplateId, daySummary.ifBlank { "Training session" }))
                    } else {
                        draftDays.toList()
                    }
                    onSave(
                        TrainingPlan(
                            title = title.ifBlank { "Training plan" },
                            startDateIso = startDate,
                            endDateIso = daysToSave.maxOfOrNull { it.dateIso } ?: startDate,
                            squadIds = selectedSquadIds.toList(),
                            days = daysToSave,
                        )
                    )
                },
                modifier = Modifier.height(48.dp),
            ) { Text("Save plan", color = CoachTeal, fontWeight = FontWeight.Bold) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.height(48.dp)) {
                Text("Cancel", color = CoachTextMuted)
            }
        },
    )
}
