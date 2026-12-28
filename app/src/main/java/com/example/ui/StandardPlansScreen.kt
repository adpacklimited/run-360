package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FloatingActionButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.SessionTemplate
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
 * Standard plans screen (renamed from saved sessions / `SessionTemplate`).
 * - In picker mode (`onPickForDay != null`): tapping a standard plan copies its contents into that day.
 * - Always supports create, edit, rename, duplicate, and delete with full contents.
 */
@Composable
fun StandardPlansScreen(
    data: CoachDataState,
    pickerTitle: String? = null,
    onBack: () -> Unit,
    onPickForDay: ((SessionTemplate) -> Unit)? = null,
    onSaveTemplate: (SessionTemplate) -> Unit,
    onDeleteTemplate: (SessionTemplate) -> Unit,
    onAddCustomWarmupItem: (String) -> Unit,
    onAddCustomActivityItem: (String) -> Unit,
    onAddCustomCooldownItem: (String) -> Unit,
) {
    var editingTemplate by remember { mutableStateOf<SessionTemplate?>(null) }
    var isCreatingNew by remember { mutableStateOf(false) }
    var renamingTemplate by remember { mutableStateOf<SessionTemplate?>(null) }
    var deletingTemplate by remember { mutableStateOf<SessionTemplate?>(null) }

    BackHandler {
        if (editingTemplate != null || isCreatingNew) {
            editingTemplate = null
            isCreatingNew = false
        } else {
            onBack()
        }
    }

    if (isCreatingNew || editingTemplate != null) {
        val current = editingTemplate
        val initialDraft = remember(current?.id) {
            if (current != null) {
                SessionDraftState(
                    initialized = true,
                    warmupItems = current.warmupItems.map { it.copy() },
                    blocks = current.blocks.map { it.copy(id = SessionBuilder.newBlockId()) },
                    activityItems = current.activityItems.map { it.copy() },
                    cooldownItems = current.cooldownItems.map { it.copy() },
                    loopLengthMetersText = current.loopLengthMeters?.takeIf { it > 0L }?.toString().orEmpty(),
                    durationMinutesText = current.durationMinutes?.takeIf { it > 0L }?.toString().orEmpty(),
                    groupNote = current.notes,
                    legacyWarmupText = data.warmupsById[current.warmupId]?.steps.orEmpty(),
                    legacyMainSetText = if (current.blocks.isEmpty()) current.mainSet else "",
                    legacyCooldownText = data.cooldownsById[current.cooldownId]?.steps.orEmpty(),
                    manualSessionLabel = if (current.blocks.isEmpty() && current.type.isNotBlank()) current.type else null,
                )
            } else {
                SessionDraftState(initialized = true)
            }
        }
        PlanEditorScreen(
            title = if (current == null) "New standard plan" else "Edit standard plan",
            data = data,
            initialDraft = initialDraft,
            initialName = current?.name.orEmpty(),
            isStandardPlanMode = true,
            showSaveAsStandardButton = false,
            existingTemplateId = current?.id.orEmpty(),
            onCancel = {
                editingTemplate = null
                isCreatingNew = false
            },
            onSaveAsStandardPlan = { saved ->
                onSaveTemplate(saved)
                editingTemplate = null
                isCreatingNew = false
            },
            onAddCustomWarmupItem = onAddCustomWarmupItem,
            onAddCustomActivityItem = onAddCustomActivityItem,
            onAddCustomCooldownItem = onAddCustomCooldownItem,
        )
        return
    }

    Scaffold(
        containerColor = CoachBackground,
        topBar = {
            CoachTopBar(
                title = pickerTitle ?: "Standard plans",
                onBack = onBack,
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { isCreatingNew = true },
                containerColor = CoachTeal,
                contentColor = Color.White,
                modifier = Modifier.testTag("new_standard_plan_fab"),
            ) {
                Row(modifier = Modifier.padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Add, contentDescription = "New standard plan")
                    Text(" New", style = MaterialTheme.typography.labelLarge)
                }
            }
        },
    ) { innerPadding ->
        if (data.templates.isEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(24.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = "No standard plans yet.",
                    style = MaterialTheme.typography.titleLarge,
                    color = CoachText,
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Save your regular workouts here so you can copy them into any day with one tap.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = CoachTextMuted,
                )
                Spacer(modifier = Modifier.height(16.dp))
                BigPrimaryButton(
                    text = "Build a standard plan",
                    onClick = { isCreatingNew = true },
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 8.dp, bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (onPickForDay != null) {
                    item {
                        Text(
                            text = "Tap a plan to copy it into this day. Changing the day later will never change the standard plan.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = CoachTextMuted,
                            modifier = Modifier.padding(horizontal = 2.dp, vertical = 4.dp),
                        )
                    }
                }
                items(data.templates.sortedBy { it.name.lowercase() }, key = { it.id }) { tpl ->
                    Surface(
                        onClick = {
                            if (onPickForDay != null) {
                                onPickForDay(tpl)
                            } else {
                                editingTemplate = tpl
                            }
                        },
                        shape = RoundedCornerShape(16.dp),
                        color = CoachSurface,
                        border = BorderStroke(1.dp, CoachOutline.copy(alpha = 0.6f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("standard_plan_card_${tpl.id}"),
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = tpl.name,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = CoachText,
                                    )
                                    val dist = tpl.distanceMeters?.takeIf { it > 0L }?.let { " · ${SessionBuilder.formatDistance(it)}" }.orEmpty()
                                    Text(
                                        text = "${tpl.type}$dist",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = CoachTeal,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                }
                                if (onPickForDay != null) {
                                    Text(
                                        text = "Use",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = CoachTeal,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                            }
                            val preview = if (tpl.blocks.isNotEmpty()) {
                                tpl.blocks.take(4).joinToString(" · ") { SessionDraftReducer.formatCompactBlockSummary(it).substringBefore(",") } +
                                    if (tpl.blocks.size > 4) " +${tpl.blocks.size - 4} more" else ""
                            } else {
                                tpl.mainSet
                            }
                            if (preview.isNotBlank()) {
                                Text(
                                    text = preview,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = CoachTextMuted,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            if (onPickForDay == null) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                        TextButton(
                                            onClick = { renamingTemplate = tpl },
                                            modifier = Modifier.minimumInteractiveComponentSize(),
                                        ) { Text("Rename", color = CoachTeal, fontWeight = FontWeight.SemiBold) }
                                        TextButton(
                                            onClick = { onSaveTemplate(PlanDomain.duplicateStandardPlan(tpl)) },
                                            modifier = Modifier.minimumInteractiveComponentSize(),
                                        ) {
                                            Icon(Icons.Filled.ContentCopy, contentDescription = null, tint = CoachTeal)
                                            Text(" Copy", color = CoachTeal, fontWeight = FontWeight.SemiBold)
                                        }
                                    }
                                    Row {
                                        IconButton(onClick = { editingTemplate = tpl }) {
                                            Icon(Icons.Filled.Edit, contentDescription = "Edit ${tpl.name}", tint = CoachTeal)
                                        }
                                        IconButton(onClick = { deletingTemplate = tpl }) {
                                            Icon(Icons.Filled.DeleteOutline, contentDescription = "Delete ${tpl.name}", tint = CoachAlertRed)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    renamingTemplate?.let { tpl ->
        var newName by remember(tpl.id) { mutableStateOf(tpl.name) }
        AlertDialog(
            onDismissRequest = { renamingTemplate = null },
            title = { Text("Rename standard plan") },
            text = {
                OutlinedTextField(
                    value = newName,
                    onValueChange = { newName = it },
                    label = { Text("Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (newName.isNotBlank()) {
                            onSaveTemplate(tpl.copy(name = newName.trim()))
                            renamingTemplate = null
                        }
                    },
                    modifier = Modifier.height(48.dp),
                ) { Text("Save", color = CoachTeal, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { renamingTemplate = null }, modifier = Modifier.height(48.dp)) {
                    Text("Cancel", color = CoachTextMuted)
                }
            },
        )
    }

    deletingTemplate?.let { tpl ->
        AlertDialog(
            onDismissRequest = { deletingTemplate = null },
            title = { Text("Delete \"${tpl.name}\"?") },
            text = { Text("Plans already copied to days will keep their workouts.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteTemplate(tpl)
                        deletingTemplate = null
                    },
                    modifier = Modifier.height(48.dp),
                ) { Text("Delete", color = CoachAlertRed, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { deletingTemplate = null }, modifier = Modifier.height(48.dp)) {
                    Text("Cancel", color = CoachTextMuted)
                }
            },
        )
    }
}
