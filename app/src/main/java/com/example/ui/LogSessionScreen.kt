package com.example.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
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
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.SessionTemplate
import com.example.data.TimedEffort
import com.example.data.TrainingSession
import com.example.domain.CoachFormat
import com.example.domain.MessageComposer
import com.example.ui.theme.CoachAmberSoft
import com.example.ui.theme.CoachBackground
import com.example.ui.theme.CoachTeal
import com.example.ui.theme.CoachTealSoft
import com.example.ui.theme.CoachTextMuted

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LogSessionScreen(
    data: CoachDataState,
    prefill: SessionPrefill?,
    onBack: () -> Unit,
    onSaveLocation: (name: String, onSaved: (String) -> Unit) -> Unit,
    onSaveTemplate: (SessionTemplate) -> Unit,
    onSaveSession: (session: TrainingSession, sourcePlanId: String, sourcePlanDayIndex: Int, onSaved: (String) -> Unit) -> Unit,
    onMakeParentMessage: (sessionId: String) -> Unit,
) {
    var dateIso by remember { mutableStateOf(prefill?.dateIso ?: CoachFormat.todayIso()) }
    var timeText by remember { mutableStateOf(prefill?.timeText ?: CoachFormat.nowTimeText()) }
    var locationId by remember { mutableStateOf(prefill?.locationId?.ifBlank { null } ?: data.activeLocations.firstOrNull()?.id.orEmpty()) }
    var selectedSquadIds by remember { mutableStateOf(prefill?.squadIds?.toSet() ?: emptySet()) }
    var selectedChildIds by remember { mutableStateOf(prefill?.childIds?.toSet() ?: emptySet()) }
    var schoolFilterId by remember { mutableStateOf<String?>(null) }

    var selectedWarmupId by remember { mutableStateOf("") }
    var warmupText by remember { mutableStateOf("") }
    var selectedType by remember { mutableStateOf(SessionTemplate.TYPE_SPRINTS) }
    var mainSet by remember { mutableStateOf("") }
    var distanceMetersText by remember { mutableStateOf("") }
    var durationMinutesText by remember { mutableStateOf("") }
    var selectedCooldownId by remember { mutableStateOf("") }
    var cooldownText by remember { mutableStateOf("") }
    var groupNote by remember { mutableStateOf("") }

    var timedDistance by remember { mutableStateOf("200m") }
    val timeInputs = remember { mutableStateMapOf<String, String>() }
    val childNoteInputs = remember { mutableStateMapOf<String, String>() }

    var medicalNotePopup by remember { mutableStateOf<Pair<String, String>?>(null) }
    var showAddLocation by remember { mutableStateOf(false) }
    var showSaveTemplate by remember { mutableStateOf(false) }
    var savedSessionIdPrompt by remember { mutableStateOf<String?>(null) }

    fun applyTemplate(template: SessionTemplate) {
        selectedType = template.type
        mainSet = template.mainSet
        distanceMetersText = template.distanceMeters?.toString().orEmpty()
        durationMinutesText = template.durationMinutes?.toString().orEmpty()
        if (template.warmupId.isNotBlank()) {
            selectedWarmupId = template.warmupId
            warmupText = data.warmups.firstOrNull { it.id == template.warmupId }?.steps.orEmpty()
        }
        if (template.cooldownId.isNotBlank()) {
            selectedCooldownId = template.cooldownId
            cooldownText = data.cooldowns.firstOrNull { it.id == template.cooldownId }?.steps.orEmpty()
        }
        if (template.notes.isNotBlank() && groupNote.isBlank()) groupNote = template.notes
    }

    LaunchedEffect(prefill?.templateId, data.templates) {
        val tid = prefill?.templateId.orEmpty()
        if (tid.isNotBlank()) {
            data.templatesById[tid]?.let { applyTemplate(it) }
        }
    }

    val visibleChildren = remember(data.activeChildren, schoolFilterId) {
        data.activeChildren.filter { schoolFilterId == null || it.schoolId == schoolFilterId }
    }

    Scaffold(
        containerColor = CoachBackground,
        topBar = { CoachTopBar("Log a session", onBack = onBack) },
        bottomBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(CoachBackground)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
            ) {
                BigPrimaryButton(
                    text = "Save session (${selectedChildIds.size} athletes)",
                    onClick = {
                        val timedList = selectedChildIds.mapNotNull { cid ->
                            val raw = timeInputs[cid].orEmpty().trim()
                            if (raw.isBlank()) null else TimedEffort(
                                childId = cid,
                                distance = timedDistance.ifBlank { "Effort" },
                                timeDisplay = raw,
                                timeMs = CoachFormat.parseTimeToMs(raw),
                            )
                        }
                        val session = TrainingSession(
                            dateIso = dateIso,
                            timeText = timeText,
                            locationId = locationId,
                            squadIds = selectedSquadIds.toList(),
                            childIds = selectedChildIds.toList(),
                            warmupId = selectedWarmupId,
                            warmupText = warmupText,
                            type = selectedType,
                            mainSet = mainSet.ifBlank { "$selectedType training" },
                            distanceMeters = distanceMetersText.toLongOrNull(),
                            durationMinutes = durationMinutesText.toLongOrNull(),
                            cooldownId = selectedCooldownId,
                            cooldownText = cooldownText,
                            groupNote = groupNote,
                            childNotes = childNoteInputs.filter { it.key in selectedChildIds && it.value.isNotBlank() }.toMap(),
                            times = timedList,
                        )
                        onSaveSession(
                            session,
                            prefill?.sourcePlanId.orEmpty(),
                            prefill?.sourcePlanDayIndex ?: -1,
                        ) { newId -> savedSessionIdPrompt = newId }
                    },
                    modifier = Modifier.testTag("save_session_button"),
                )
            }
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // 1. Date, time & location
            SectionCard {
                Text("1. When & where", style = MaterialTheme.typography.titleMedium)
                DatePickerField(label = "Date", dateIso = dateIso, onDateSelected = { dateIso = it })
                OutlinedTextField(
                    value = timeText,
                    onValueChange = { timeText = it },
                    label = { Text("Time (HH:mm)") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
                Text("Location", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    data.activeLocations.forEach { loc ->
                        FilterChip(
                            selected = locationId == loc.id,
                            onClick = { locationId = loc.id },
                            label = { Text(loc.name) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = CoachTealSoft,
                                selectedLabelColor = CoachTeal,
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
                            FilterChip(
                                selected = mainSet == tpl.mainSet && selectedType == tpl.type,
                                onClick = { applyTemplate(tpl) },
                                label = { Text(tpl.name) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = CoachTealSoft,
                                    selectedLabelColor = CoachTeal,
                                ),
                            )
                        }
                    }
                }
            }

            // 3. Squad & attendance
            SectionCard {
                Text("3. Who came?", style = MaterialTheme.typography.titleMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    data.activeSquads.forEach { squad ->
                        val active = squad.id in selectedSquadIds
                        FilterChip(
                            selected = active,
                            onClick = {
                                val members = data.activeChildren.filter { squad.id in it.squadIds }.map { it.id }.toSet()
                                if (active) {
                                    selectedSquadIds = selectedSquadIds - squad.id
                                    selectedChildIds = selectedChildIds - members
                                } else {
                                    selectedSquadIds = selectedSquadIds + squad.id
                                    selectedChildIds = selectedChildIds + members
                                }
                            },
                            label = { Text(squad.name) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = CoachTealSoft,
                                selectedLabelColor = CoachTeal,
                            ),
                        )
                    }
                }
                if (data.activeSchools.size > 1) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = schoolFilterId == null, onClick = { schoolFilterId = null }, label = { Text("All schools") })
                        data.activeSchools.forEach { sch ->
                            FilterChip(selected = schoolFilterId == sch.id, onClick = { schoolFilterId = sch.id }, label = { Text(sch.name) })
                        }
                    }
                }
                visibleChildren.forEach { child ->
                    val checked = child.id in selectedChildIds
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Checkbox(
                            checked = checked,
                            onCheckedChange = { on ->
                                selectedChildIds = if (on) selectedChildIds + child.id else selectedChildIds - child.id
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
            SectionCard {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    TintedLineIconBadge(
                        resId = R.drawable.ic_warmup,
                        contentDescription = "Warm-up",
                        containerSize = 44.dp,
                        iconSize = 28.dp,
                        containerColor = CoachAmberSoft,
                        iconTint = Color(0xFFB37400),
                        cornerRadius = 14.dp,
                    )
                    Text("4. Warm-up", style = MaterialTheme.typography.titleMedium)
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    data.warmups.forEach { wu ->
                        FilterChip(
                            selected = selectedWarmupId == wu.id,
                            onClick = {
                                selectedWarmupId = wu.id
                                warmupText = wu.steps
                            },
                            label = { Text(wu.name) },
                            colors = FilterChipDefaults.filterChipColors(selectedContainerColor = CoachTealSoft, selectedLabelColor = CoachTeal),
                        )
                    }
                }
                OutlinedTextField(
                    value = warmupText,
                    onValueChange = { warmupText = it },
                    label = { Text("Warm-up details") },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                )
            }

            // 5. Main set
            SectionCard {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    TintedLineIconBadge(
                        resId = sessionTypeIconRes(selectedType),
                        contentDescription = selectedType,
                        containerSize = 44.dp,
                        iconSize = 28.dp,
                        containerColor = if (selectedType == SessionTemplate.TYPE_BIKE) CoachAmberSoft else CoachTealSoft,
                        iconTint = if (selectedType == SessionTemplate.TYPE_BIKE) Color(0xFFB37400) else CoachTeal,
                        cornerRadius = 14.dp,
                    )
                    Text("5. Main set", style = MaterialTheme.typography.titleMedium)
                }
                AnimatedContent(
                    targetState = sessionTypeIllustrationRes(selectedType),
                    transitionSpec = { fadeIn() togetherWith fadeOut() },
                    label = "session_type_art",
                ) { artRes ->
                    StoryIllustration(
                        resId = artRes,
                        contentDescription = if (selectedType == SessionTemplate.TYPE_BIKE) {
                            "Smiling child riding a bike"
                        } else {
                            "Smiling child running on a track"
                        },
                        aspectRatio = 16f / 9f,
                        cornerRadius = 18.dp,
                    )
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    data.allSessionTypes.forEach { typeName ->
                        FilterChip(
                            selected = selectedType == typeName,
                            onClick = { selectedType = typeName },
                            leadingIcon = {
                                LineIcon(
                                    resId = sessionTypeIconRes(typeName),
                                    contentDescription = null,
                                    size = 20.dp,
                                    tint = if (selectedType == typeName) CoachTeal else CoachTextMuted,
                                )
                            },
                            label = { Text(typeName) },
                            colors = FilterChipDefaults.filterChipColors(selectedContainerColor = CoachTealSoft, selectedLabelColor = CoachTeal),
                        )
                    }
                }
                OutlinedTextField(
                    value = mainSet,
                    onValueChange = { mainSet = it },
                    label = { Text("Work blocks (e.g. 6 × 200 m, 90 s rest)") },
                    minLines = 2,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("session_main_set_input"),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = distanceMetersText,
                        onValueChange = { distanceMetersText = it.filter { c -> c.isDigit() } },
                        label = { Text("Meters (opt)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = durationMinutesText,
                        onValueChange = { durationMinutesText = it.filter { c -> c.isDigit() } },
                        label = { Text("Minutes (opt)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            // 6. Optional times grid
            if (selectedChildIds.isNotEmpty()) {
                SectionCard {
                    Text("6. Times (optional)", style = MaterialTheme.typography.titleMedium)
                    OutlinedTextField(
                        value = timedDistance,
                        onValueChange = { timedDistance = it },
                        label = { Text("Distance / effort (e.g. 200m, 60m, 3km)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    data.activeChildren.filter { it.id in selectedChildIds }.forEach { child ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Text(child.firstName, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                            OutlinedTextField(
                                value = timeInputs[child.id].orEmpty(),
                                onValueChange = { timeInputs[child.id] = it },
                                placeholder = { Text("mm:ss") },
                                singleLine = true,
                                modifier = Modifier.width(120.dp),
                            )
                        }
                    }
                }
            }

            // 7. Cool-down & notes
            SectionCard {
                Text("7. Cool-down & notes", style = MaterialTheme.typography.titleMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    data.cooldowns.forEach { cd ->
                        FilterChip(
                            selected = selectedCooldownId == cd.id,
                            onClick = {
                                selectedCooldownId = cd.id
                                cooldownText = cd.steps
                            },
                            label = { Text(cd.name) },
                            colors = FilterChipDefaults.filterChipColors(selectedContainerColor = CoachTealSoft, selectedLabelColor = CoachTeal),
                        )
                    }
                }
                OutlinedTextField(
                    value = cooldownText,
                    onValueChange = { cooldownText = it },
                    label = { Text("Cool-down details") },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                )
                OutlinedTextField(
                    value = groupNote,
                    onValueChange = { groupNote = it },
                    label = { Text("Group note") },
                    minLines = 2,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
                if (selectedChildIds.isNotEmpty()) {
                    Text("Per-child notes (optional)", style = MaterialTheme.typography.bodyMedium, color = CoachTextMuted)
                    data.activeChildren.filter { it.id in selectedChildIds }.take(15).forEach { child ->
                        OutlinedTextField(
                            value = childNoteInputs[child.id].orEmpty(),
                            onValueChange = { childNoteInputs[child.id] = it },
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
        AlertDialog(
            onDismissRequest = { showAddLocation = false },
            title = { Text("Add location") },
            text = { OutlinedTextField(value = newLoc, onValueChange = { newLoc = it }, label = { Text("Location name") }, singleLine = true) },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (newLoc.isNotBlank()) {
                            onSaveLocation(newLoc) { id -> locationId = id }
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
                    label = { Text("Template name (e.g. Hill sprints)") },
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
                                    type = selectedType,
                                    warmupId = selectedWarmupId,
                                    mainSet = mainSet.ifBlank { "$selectedType training" },
                                    cooldownId = selectedCooldownId,
                                    distanceMeters = distanceMetersText.toLongOrNull(),
                                    durationMinutes = durationMinutesText.toLongOrNull(),
                                    notes = groupNote,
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
