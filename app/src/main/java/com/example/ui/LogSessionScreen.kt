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
import androidx.compose.runtime.mutableStateListOf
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
import com.example.data.RoutineItem
import com.example.data.SessionBlock
import com.example.data.SessionTemplate
import com.example.data.TimedEffort
import com.example.data.TrainingSession
import com.example.domain.CoachFormat
import com.example.domain.SessionBuilder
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
    onSaveLocation: (name: String, loopLengthMeters: Long?, onSaved: (String) -> Unit) -> Unit,
    onSaveTemplate: (SessionTemplate) -> Unit,
    onSaveSession: (session: TrainingSession, sourcePlanId: String, sourcePlanDayIndex: Int, onSaved: (String) -> Unit) -> Unit,
    onMakeParentMessage: (sessionId: String) -> Unit,
    onAddCustomWarmupItem: (String) -> Unit,
    onAddCustomActivityItem: (String) -> Unit,
    onAddCustomCooldownItem: (String) -> Unit,
) {
    val initialLocation = remember(data.activeLocations, prefill?.locationId) {
        data.activeLocations.firstOrNull { it.id == prefill?.locationId } ?: data.activeLocations.firstOrNull()
    }
    var dateIso by remember { mutableStateOf(prefill?.dateIso ?: CoachFormat.todayIso()) }
    var timeText by remember { mutableStateOf(prefill?.timeText ?: CoachFormat.nowTimeText()) }
    var locationId by remember { mutableStateOf(initialLocation?.id.orEmpty()) }
    var loopLengthMetersText by remember { mutableStateOf(initialLocation?.loopLengthMeters?.toString().orEmpty()) }
    var distanceOverrideText by remember { mutableStateOf("") }

    var selectedSquadIds by remember { mutableStateOf(prefill?.squadIds?.toSet() ?: emptySet()) }
    var selectedChildIds by remember { mutableStateOf(prefill?.childIds?.toSet() ?: emptySet()) }
    var schoolFilterId by remember { mutableStateOf<String?>(null) }

    val warmupItems = remember { mutableStateListOf<RoutineItem>() }
    val blocks = remember { mutableStateListOf<SessionBlock>() }
    val activityItems = remember { mutableStateListOf<RoutineItem>() }
    val cooldownItems = remember { mutableStateListOf<RoutineItem>() }

    var selectedType by remember { mutableStateOf(SessionTemplate.TYPE_SPRINTS) }
    var durationMinutesText by remember { mutableStateOf("") }
    var groupNote by remember { mutableStateOf("") }
    var appliedTemplateId by remember { mutableStateOf("") }
    var legacyWarmupText by remember { mutableStateOf("") }
    var legacyMainSetText by remember { mutableStateOf("") }
    var legacyCooldownText by remember { mutableStateOf("") }

    // Per-child timed efforts keyed by "childId|blockId"
    val timeEntries = remember { mutableStateMapOf<String, String>() }
    val forcedUnits = remember { mutableStateMapOf<String, String>() }
    val childNoteInputs = remember { mutableStateMapOf<String, String>() }

    var medicalNotePopup by remember { mutableStateOf<Pair<String, String>?>(null) }
    var showAddLocation by remember { mutableStateOf(false) }
    var showSaveTemplate by remember { mutableStateOf(false) }
    var savedSessionIdPrompt by remember { mutableStateOf<String?>(null) }

    val effectiveLoopMeters = loopLengthMetersText.toLongOrNull()?.takeIf { it > 0L }
    val calculatedMeters = SessionBuilder.calculateTotalMeters(
        warmupItems = warmupItems,
        blocks = blocks,
        activityItems = activityItems,
        loopLengthMeters = effectiveLoopMeters,
    )
    val timedBlocks = blocks.filter { it.timed }
    val selectedChildrenList = remember(data.activeChildren, selectedChildIds) {
        data.activeChildren.filter { it.id in selectedChildIds }
    }

    fun toggleRoutineItem(list: MutableList<RoutineItem>, name: String, defaultUnit: String) {
        val idx = list.indexOfFirst { it.name.equals(name, ignoreCase = true) }
        if (idx >= 0) {
            list.removeAt(idx)
        } else {
            list.add(RoutineItem(name = name, amount = "", unit = defaultUnit))
        }
    }

    fun updateRoutineItem(list: MutableList<RoutineItem>, updated: RoutineItem) {
        val idx = list.indexOfFirst { it.name.equals(updated.name, ignoreCase = true) }
        if (idx >= 0) list[idx] = updated
    }

    fun applyTemplate(template: SessionTemplate) {
        appliedTemplateId = template.id
        selectedType = template.type
        durationMinutesText = template.durationMinutes?.toString().orEmpty()
        if (template.loopLengthMeters != null && template.loopLengthMeters > 0L) {
            loopLengthMetersText = template.loopLengthMeters.toString()
        }
        warmupItems.clear()
        if (template.warmupItems.isNotEmpty()) {
            warmupItems.addAll(template.warmupItems)
            legacyWarmupText = ""
        } else {
            legacyWarmupText = data.warmups.firstOrNull { it.id == template.warmupId }?.steps.orEmpty()
        }
        blocks.clear()
        if (template.blocks.isNotEmpty()) {
            blocks.addAll(template.blocks.map { it.copy(id = SessionBuilder.newBlockId()) })
            legacyMainSetText = ""
        } else {
            legacyMainSetText = template.mainSet
        }
        activityItems.clear()
        activityItems.addAll(template.activityItems)
        cooldownItems.clear()
        if (template.cooldownItems.isNotEmpty()) {
            cooldownItems.addAll(template.cooldownItems)
            legacyCooldownText = ""
        } else {
            legacyCooldownText = data.cooldowns.firstOrNull { it.id == template.cooldownId }?.steps.orEmpty()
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
                        val warmupSummary = if (warmupItems.isNotEmpty()) {
                            warmupItems.joinToString(", ") { SessionBuilder.formatRoutineItem(it) }
                        } else {
                            legacyWarmupText
                        }
                        val mainSetSummary = if (blocks.isNotEmpty()) {
                            SessionBuilder.formatBlocksSummary(blocks)
                        } else {
                            legacyMainSetText.ifBlank { "$selectedType training" }
                        }
                        val cooldownSummary = if (cooldownItems.isNotEmpty()) {
                            cooldownItems.joinToString(", ") { SessionBuilder.formatRoutineItem(it) }
                        } else {
                            legacyCooldownText
                        }
                        val timedList = mutableListOf<TimedEffort>()
                        timedBlocks.forEach { block ->
                            val colLabel = SessionBuilder.shortBlockColumnLabel(block)
                            selectedChildIds.forEach { cid ->
                                val key = "$cid|${block.id}"
                                val raw = timeEntries[key].orEmpty().trim()
                                if (raw.isNotBlank()) {
                                    val parsed = CoachFormat.parseSmartTime(
                                        raw = raw,
                                        preferMinSec = SessionBuilder.isLongTimedEffort(block),
                                        preferSeconds = SessionBuilder.isSprintEffort(block),
                                        forcedUnit = forcedUnits[key].orEmpty(),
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
                        val overrideMeters = distanceOverrideText.toLongOrNull()?.takeIf { it > 0L }
                        val session = TrainingSession(
                            dateIso = dateIso,
                            timeText = timeText,
                            locationId = locationId,
                            squadIds = selectedSquadIds.toList(),
                            childIds = selectedChildIds.toList(),
                            warmupText = warmupSummary,
                            warmupItems = warmupItems.toList(),
                            type = selectedType,
                            mainSet = mainSetSummary,
                            blocks = blocks.toList(),
                            activityItems = activityItems.toList(),
                            loopLengthMeters = effectiveLoopMeters,
                            distanceMeters = calculatedMeters.takeIf { it > 0L },
                            distanceOverrideMeters = overrideMeters,
                            durationMinutes = durationMinutesText.toLongOrNull(),
                            cooldownText = cooldownSummary,
                            cooldownItems = cooldownItems.toList(),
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
            // 1. When & where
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
                        val loopSuffix = if (loc.loopLengthMeters != null && loc.loopLengthMeters > 0L) " (${loc.loopLengthMeters} m)" else ""
                        FilterChip(
                            selected = locationId == loc.id,
                            onClick = {
                                locationId = loc.id
                                loopLengthMetersText = loc.loopLengthMeters?.toString().orEmpty()
                            },
                            label = { Text("${loc.name}$loopSuffix") },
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
                                selected = appliedTemplateId == tpl.id,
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

            // 3. Who came?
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

            // 4. Warm-up (multi-tick with optional qty)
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
                RoutineChecklistSection(
                    availableItems = data.allWarmupItems,
                    selectedItems = warmupItems,
                    onToggleItem = { toggleRoutineItem(warmupItems, it, "min") },
                    onUpdateItem = { updateRoutineItem(warmupItems, it) },
                    onAddCustomItem = { name ->
                        onAddCustomWarmupItem(name)
                        if (warmupItems.none { it.name.equals(name, ignoreCase = true) }) {
                            warmupItems.add(RoutineItem(name = name, unit = "min"))
                        }
                    },
                    defaultUnit = "min",
                    testTagPrefix = "warmup",
                )
            }

            // 5. Main set (mixable blocks + live distance calculator)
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
                Text("Session label", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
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
                if (legacyMainSetText.isNotBlank() && blocks.isEmpty()) {
                    OutlinedTextField(
                        value = legacyMainSetText,
                        onValueChange = { legacyMainSetText = it },
                        label = { Text("Saved template note") },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                    )
                }
                MainSetBlocksSection(
                    blocks = blocks,
                    onAddBlock = { blocks.add(it) },
                    onUpdateBlock = { updated ->
                        val idx = blocks.indexOfFirst { it.id == updated.id }
                        if (idx >= 0) blocks[idx] = updated
                    },
                    onMoveUp = { idx ->
                        if (idx > 0) {
                            val item = blocks.removeAt(idx)
                            blocks.add(idx - 1, item)
                        }
                    },
                    onMoveDown = { idx ->
                        if (idx < blocks.lastIndex) {
                            val item = blocks.removeAt(idx)
                            blocks.add(idx + 1, item)
                        }
                    },
                    onDuplicate = { idx ->
                        val copy = blocks[idx].copy(id = SessionBuilder.newBlockId())
                        blocks.add(idx + 1, copy)
                    },
                    onDelete = { idx -> blocks.removeAt(idx) },
                )
                DistanceSummaryBar(
                    loopLengthMetersText = loopLengthMetersText,
                    onLoopLengthChange = { loopLengthMetersText = it },
                    calculatedMeters = calculatedMeters,
                    overrideMetersText = distanceOverrideText,
                    onOverrideMetersChange = { distanceOverrideText = it },
                )
                OutlinedTextField(
                    value = durationMinutesText,
                    onValueChange = { durationMinutesText = it.filter { c -> c.isDigit() } },
                    label = { Text("Total duration minutes (optional)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            // 6. Times per child (shown for Timed blocks when athletes are selected)
            if (timedBlocks.isNotEmpty() && selectedChildrenList.isNotEmpty()) {
                SectionCard {
                    Text("6. Times per child", style = MaterialTheme.typography.titleMedium)
                    TimedEffortsGridSection(
                        timedBlocks = timedBlocks,
                        selectedChildren = selectedChildrenList,
                        timeEntries = timeEntries,
                        forcedUnits = forcedUnits,
                        onTimeChange = { childId, blockId, raw ->
                            timeEntries["$childId|$blockId"] = raw
                            forcedUnits.remove("$childId|$blockId")
                        },
                        onForcedUnitChange = { childId, blockId, unit ->
                            forcedUnits["$childId|$blockId"] = unit
                        },
                    )
                }
            }

            // 7. Activities & exercises (new section after main set)
            SectionCard {
                Text("7. Activities & exercises", style = MaterialTheme.typography.titleMedium)
                RoutineChecklistSection(
                    availableItems = data.allActivityItems,
                    selectedItems = activityItems,
                    onToggleItem = { toggleRoutineItem(activityItems, it, "sets") },
                    onUpdateItem = { updateRoutineItem(activityItems, it) },
                    onAddCustomItem = { name ->
                        onAddCustomActivityItem(name)
                        if (activityItems.none { it.name.equals(name, ignoreCase = true) }) {
                            activityItems.add(RoutineItem(name = name, unit = "sets"))
                        }
                    },
                    defaultUnit = "sets",
                    testTagPrefix = "activity",
                )
            }

            // 8. Cool-down & notes
            SectionCard {
                Text("8. Cool-down & notes", style = MaterialTheme.typography.titleMedium)
                RoutineChecklistSection(
                    availableItems = data.allCooldownItems,
                    selectedItems = cooldownItems,
                    onToggleItem = { toggleRoutineItem(cooldownItems, it, "min") },
                    onUpdateItem = { updateRoutineItem(cooldownItems, it) },
                    onAddCustomItem = { name ->
                        onAddCustomCooldownItem(name)
                        if (cooldownItems.none { it.name.equals(name, ignoreCase = true) }) {
                            cooldownItems.add(RoutineItem(name = name, unit = "min"))
                        }
                    },
                    defaultUnit = "min",
                    testTagPrefix = "cooldown",
                )
                OutlinedTextField(
                    value = groupNote,
                    onValueChange = { groupNote = it },
                    label = { Text("Group note") },
                    minLines = 2,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
                if (selectedChildrenList.isNotEmpty()) {
                    Text("Per-child notes (optional)", style = MaterialTheme.typography.bodyMedium, color = CoachTextMuted)
                    selectedChildrenList.take(15).forEach { child ->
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
                                locationId = id
                                loopLengthMetersText = loopVal?.toString().orEmpty()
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
                                    type = selectedType,
                                    warmupItems = warmupItems.toList(),
                                    mainSet = if (blocks.isNotEmpty()) SessionBuilder.formatBlocksSummary(blocks) else legacyMainSetText.ifBlank { "$selectedType training" },
                                    blocks = blocks.toList(),
                                    activityItems = activityItems.toList(),
                                    cooldownItems = cooldownItems.toList(),
                                    loopLengthMeters = effectiveLoopMeters,
                                    distanceMeters = calculatedMeters.takeIf { it > 0L },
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
