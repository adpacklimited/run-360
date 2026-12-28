package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Straighten
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.Child
import com.example.data.RoutineItem
import com.example.data.SessionBlock
import com.example.domain.CoachFormat
import com.example.domain.SessionBuilder
import com.example.ui.theme.CoachAlertRed
import com.example.ui.theme.CoachAmberSoft
import com.example.ui.theme.CoachSurface
import com.example.ui.theme.CoachTeal
import com.example.ui.theme.CoachTealSoft
import com.example.ui.theme.CoachTextMuted
import com.example.ui.theme.CoachText

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RoutineChecklistSection(
    availableItems: List<String>,
    selectedItems: List<RoutineItem>,
    onToggleItem: (String) -> Unit,
    onUpdateItem: (RoutineItem) -> Unit,
    onAddCustomItem: (String) -> Unit,
    addButtonLabel: String = "+ Add my own",
    defaultUnit: String = "min",
    testTagPrefix: String = "routine",
) {
    var showAddDialog by remember { mutableStateOf(false) }

    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        availableItems.forEach { name ->
            val selected = selectedItems.any { it.name.equals(name, ignoreCase = true) }
            FilterChip(
                selected = selected,
                onClick = { onToggleItem(name) },
                label = { Text(name) },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = CoachTealSoft,
                    selectedLabelColor = CoachTeal,
                ),
                modifier = Modifier.testTag("${testTagPrefix}_chip_${name.lowercase().replace(" ", "_")}"),
            )
        }
        FilterChip(
            selected = false,
            onClick = { showAddDialog = true },
            leadingIcon = { Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp)) },
            label = { Text(addButtonLabel.removePrefix("+ ")) },
            modifier = Modifier.testTag("${testTagPrefix}_add_custom_button"),
        )
    }

    if (selectedItems.isNotEmpty()) {
        Spacer(modifier = Modifier.height(6.dp))
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            selectedItems.forEach { item ->
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = CoachTealSoft.copy(alpha = 0.45f),
                    border = BorderStroke(1.dp, CoachTeal.copy(alpha = 0.25f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = item.name,
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = CoachText,
                                modifier = Modifier.weight(1f),
                            )
                            IconButton(
                                onClick = { onToggleItem(item.name) },
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.DeleteOutline,
                                    contentDescription = "Remove ${item.name}",
                                    tint = CoachTextMuted,
                                )
                            }
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            OutlinedTextField(
                                value = item.amount,
                                onValueChange = { v ->
                                    val filtered = v.filter { it.isDigit() || it == '/' || it == '.' }
                                    val unit = item.unit.ifBlank { defaultUnit }
                                    onUpdateItem(item.copy(amount = filtered, unit = unit))
                                },
                                label = { Text("Opt. qty") },
                                placeholder = { Text("e.g. 10") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.width(100.dp),
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                modifier = Modifier.weight(1f),
                            ) {
                                SessionBuilder.ROUTINE_UNITS.forEach { u ->
                                    val active = item.unit.ifBlank { defaultUnit } == u
                                    FilterChip(
                                        selected = active,
                                        onClick = { onUpdateItem(item.copy(unit = u)) },
                                        label = { Text(u) },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = CoachTeal,
                                            selectedLabelColor = CoachSurface,
                                        ),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        var newName by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            title = { Text("Add my own") },
            text = {
                OutlinedTextField(
                    value = newName,
                    onValueChange = { newName = it },
                    label = { Text("Name (saved for next time)") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val clean = newName.trim()
                        if (clean.isNotBlank()) {
                            onAddCustomItem(clean)
                            showAddDialog = false
                        }
                    },
                    modifier = Modifier.height(48.dp),
                ) { Text("Add", color = CoachTeal, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(
                    onClick = { showAddDialog = false },
                    modifier = Modifier.height(48.dp),
                ) { Text("Cancel", color = CoachTextMuted) }
            },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MainSetBlocksSection(
    blocks: List<SessionBlock>,
    onAddBlock: (SessionBlock) -> Unit,
    onUpdateBlock: (SessionBlock) -> Unit,
    onMoveUp: (Int) -> Unit,
    onMoveDown: (Int) -> Unit,
    onDuplicate: (Int) -> Unit,
    onDelete: (Int) -> Unit,
) {
    var showCustomBlockDialog by remember { mutableStateOf(false) }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            text = "Tap any block to add — mix sprints, short, long and bike in one session.",
            style = MaterialTheme.typography.bodyMedium,
            color = CoachTextMuted,
        )

        SessionBuilder.CATEGORIES.forEach { cat ->
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = cat,
                    style = MaterialTheme.typography.labelLarge,
                    color = CoachTeal,
                    fontWeight = FontWeight.Bold,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    SessionBuilder.BLOCK_PRESETS.filter { it.category == cat }.forEach { preset ->
                        FilterChip(
                            selected = false,
                            onClick = { onAddBlock(SessionBuilder.blockFromPreset(preset)) },
                            leadingIcon = {
                                Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp), tint = CoachTeal)
                            },
                            label = { Text(preset.label) },
                            modifier = Modifier.testTag("add_block_${preset.category.lowercase()}_${preset.label.lowercase().replace(" ", "_").replace("/", "_")}"),
                        )
                    }
                }
            }
        }

        BigOutlinedButton(
            text = "+ Custom block",
            onClick = { showCustomBlockDialog = true },
            modifier = Modifier.testTag("add_custom_block_button"),
        )

        if (blocks.isNotEmpty()) {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Your blocks (${blocks.size})",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
            )
            blocks.forEachIndexed { index, block ->
                SessionBlockCard(
                    index = index,
                    totalCount = blocks.size,
                    block = block,
                    onUpdate = onUpdateBlock,
                    onMoveUp = { onMoveUp(index) },
                    onMoveDown = { onMoveDown(index) },
                    onDuplicate = { onDuplicate(index) },
                    onDelete = { onDelete(index) },
                )
            }
        }
    }

    if (showCustomBlockDialog) {
        var label by remember { mutableStateOf("") }
        var value by remember { mutableStateOf("") }
        var unit by remember { mutableStateOf(SessionBlock.UNIT_METERS) }
        var reps by remember { mutableStateOf("1") }
        var timed by remember { mutableStateOf(false) }

        AlertDialog(
            onDismissRequest = { showCustomBlockDialog = false },
            title = { Text("Custom block") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = label,
                        onValueChange = { label = it },
                        label = { Text("Name (e.g. Uphill strides)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = reps,
                            onValueChange = { reps = it.filter { c -> c.isDigit() } },
                            label = { Text("Reps") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                        )
                        OutlinedTextField(
                            value = value,
                            onValueChange = { value = it.filter { c -> c.isDigit() || c == '/' || c == '.' } },
                            label = { Text("Amount") },
                            placeholder = { Text("e.g. 3/4") },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        SessionBuilder.BLOCK_UNITS.forEach { u ->
                            FilterChip(selected = unit == u, onClick = { unit = u }, label = { Text(u) })
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text("Timed effort", style = MaterialTheme.typography.bodyLarge)
                        Switch(checked = timed, onCheckedChange = { timed = it })
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val finalLabel = label.trim().ifBlank { "$value $unit".trim() }.ifBlank { "Custom block" }
                        onAddBlock(
                            SessionBlock(
                                id = SessionBuilder.newBlockId(),
                                category = SessionBlock.CATEGORY_CUSTOM,
                                label = finalLabel,
                                reps = (reps.toLongOrNull() ?: 1L).coerceAtLeast(1L),
                                value = value.trim(),
                                unit = unit,
                                recovery = SessionBlock.RECOVERY_FULL,
                                timed = timed,
                            )
                        )
                        showCustomBlockDialog = false
                    },
                    modifier = Modifier.height(48.dp),
                ) { Text("Add block", color = CoachTeal, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { showCustomBlockDialog = false }, modifier = Modifier.height(48.dp)) {
                    Text("Cancel", color = CoachTextMuted)
                }
            },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SessionBlockCard(
    index: Int,
    totalCount: Int,
    block: SessionBlock,
    onUpdate: (SessionBlock) -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onDuplicate: () -> Unit,
    onDelete: () -> Unit,
) {
    val isPresetRecovery = block.recovery in SessionBlock.RECOVERY_OPTIONS.dropLast(1)
    var customRecoveryMode by remember(block.id) { mutableStateOf(!isPresetRecovery && block.recovery.isNotBlank()) }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = CoachSurface,
        border = BorderStroke(1.dp, if (block.timed) CoachTeal else CoachTextMuted.copy(alpha = 0.25f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("session_block_card_$index"),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            // Header row with title + reorder/duplicate/delete buttons (48dp touch targets)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${index + 1}. ${block.label.ifBlank { block.category }}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = block.category,
                        style = MaterialTheme.typography.bodySmall,
                        color = CoachTextMuted,
                    )
                }
                IconButton(onClick = onMoveUp, enabled = index > 0) {
                    Icon(Icons.Filled.ArrowUpward, contentDescription = "Move up")
                }
                IconButton(onClick = onMoveDown, enabled = index < totalCount - 1) {
                    Icon(Icons.Filled.ArrowDownward, contentDescription = "Move down")
                }
                IconButton(onClick = onDuplicate) {
                    Icon(Icons.Filled.ContentCopy, contentDescription = "Duplicate block", tint = CoachTeal)
                }
                IconButton(onClick = onDelete) {
                    Icon(Icons.Filled.DeleteOutline, contentDescription = "Delete block", tint = CoachAlertRed)
                }
            }

            // Reps stepper + value + unit
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = CoachTealSoft,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = { if (block.reps > 1L) onUpdate(block.copy(reps = block.reps - 1L)) },
                        ) {
                            Icon(Icons.Filled.Remove, contentDescription = "Fewer reps", tint = CoachTeal)
                        }
                        Text(
                            text = "${block.reps}×",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = CoachTeal,
                        )
                        IconButton(
                            onClick = { onUpdate(block.copy(reps = (block.reps + 1L).coerceAtMost(99L))) },
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = "More reps", tint = CoachTeal)
                        }
                    }
                }
                OutlinedTextField(
                    value = block.value,
                    onValueChange = { v ->
                        val cleaned = v.filter { it.isDigit() || it == '/' || it == '.' }
                        onUpdate(block.copy(value = cleaned))
                    },
                    label = { Text("Dist/qty") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f),
                )
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                SessionBuilder.BLOCK_UNITS.forEach { u ->
                    FilterChip(
                        selected = block.unit == u,
                        onClick = { onUpdate(block.copy(unit = u)) },
                        label = { Text(u) },
                    )
                }
            }

            // Recovery picker
            Text("Recovery", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                SessionBlock.RECOVERY_OPTIONS.forEach { opt ->
                    val isSelected = if (opt == "Custom") customRecoveryMode else (!customRecoveryMode && block.recovery == opt)
                    FilterChip(
                        selected = isSelected,
                        onClick = {
                            if (opt == "Custom") {
                                customRecoveryMode = true
                            } else {
                                customRecoveryMode = false
                                onUpdate(block.copy(recovery = opt))
                            }
                        },
                        label = { Text(opt) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = CoachAmberSoft,
                            selectedLabelColor = CoachText,
                        ),
                    )
                }
            }
            if (customRecoveryMode) {
                OutlinedTextField(
                    value = block.recovery,
                    onValueChange = { onUpdate(block.copy(recovery = it)) },
                    label = { Text("Custom recovery (e.g. walk back, 3 min)") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            // Timed switch
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(Icons.Filled.Timer, contentDescription = null, tint = if (block.timed) CoachTeal else CoachTextMuted)
                    Text("Timed (show in times grid)", style = MaterialTheme.typography.bodyLarge)
                }
                Switch(
                    checked = block.timed,
                    onCheckedChange = { onUpdate(block.copy(timed = it)) },
                    modifier = Modifier.testTag("block_timed_switch_$index"),
                )
            }

            // Optional note
            OutlinedTextField(
                value = block.note,
                onValueChange = { onUpdate(block.copy(note = it)) },
                label = { Text("Note (optional)") },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
fun DistanceSummaryBar(
    loopLengthMetersText: String,
    onLoopLengthChange: (String) -> Unit,
    calculatedMeters: Long,
    overrideMetersText: String,
    onOverrideMetersChange: (String) -> Unit,
) {
    val overrideVal = overrideMetersText.toLongOrNull()
    val shownTotal = overrideVal?.takeIf { it > 0L } ?: calculatedMeters

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = CoachTealSoft,
        border = BorderStroke(1.dp, CoachTeal.copy(alpha = 0.35f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(Icons.Filled.Straighten, contentDescription = null, tint = CoachTeal)
                    Text(
                        text = "Total distance",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = CoachTeal,
                    )
                }
                Text(
                    text = if (shownTotal > 0L) SessionBuilder.formatDistance(shownTotal) else "0 m",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = CoachText,
                    modifier = Modifier.testTag("calculated_total_distance_text"),
                )
            }
            if (overrideVal != null && overrideVal > 0L && calculatedMeters > 0L) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "Auto-calculated: ${SessionBuilder.formatDistance(calculatedMeters)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = CoachTextMuted,
                    )
                    TextButton(onClick = { onOverrideMetersChange("") }, modifier = Modifier.height(48.dp)) {
                        Text("Use auto", color = CoachTeal, fontWeight = FontWeight.Bold)
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = loopLengthMetersText,
                    onValueChange = { onLoopLengthChange(it.filter { c -> c.isDigit() }) },
                    label = { Text("1 loop (m)") },
                    placeholder = { Text("e.g. 380") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f),
                )
                OutlinedTextField(
                    value = overrideMetersText,
                    onValueChange = { onOverrideMetersChange(it.filter { c -> c.isDigit() }) },
                    label = { Text("Override total (m)") },
                    placeholder = { Text(if (calculatedMeters > 0L) "$calculatedMeters" else "Opt.") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
fun TimedEffortsGridSection(
    timedBlocks: List<SessionBlock>,
    selectedChildren: List<Child>,
    timeEntries: Map<String, String>,
    forcedUnits: Map<String, String>,
    onTimeChange: (childId: String, blockId: String, raw: String) -> Unit,
    onForcedUnitChange: (childId: String, blockId: String, unit: String) -> Unit,
) {
    val hScroll = rememberScrollState()
    val nameColWidth = 110.dp
    val cellColWidth = 132.dp

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = "Type 2.50 or 2:50 for 2 min 50 s, or 9.8 for sprints. Blanks are fine.",
            style = MaterialTheme.typography.bodyMedium,
            color = CoachTextMuted,
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(hScroll),
        ) {
            // Header row
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .background(CoachTealSoft, RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp))
                    .padding(vertical = 8.dp, horizontal = 6.dp),
            ) {
                Text(
                    text = "Athlete",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = CoachTeal,
                    modifier = Modifier.width(nameColWidth),
                )
                timedBlocks.forEach { block ->
                    Text(
                        text = SessionBuilder.shortBlockColumnLabel(block),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = CoachTeal,
                        modifier = Modifier
                            .width(cellColWidth)
                            .padding(horizontal = 4.dp),
                    )
                }
            }
            HorizontalDivider()

            // Rows per child
            selectedChildren.forEachIndexed { rIdx, child ->
                Row(
                    verticalAlignment = Alignment.Top,
                    modifier = Modifier
                        .background(if (rIdx % 2 == 0) CoachSurface else CoachTealSoft.copy(alpha = 0.2f))
                        .padding(vertical = 8.dp, horizontal = 6.dp),
                ) {
                    Text(
                        text = child.firstName,
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier
                            .width(nameColWidth)
                            .padding(top = 14.dp, end = 4.dp),
                    )
                    timedBlocks.forEach { block ->
                        val key = "${child.id}|${block.id}"
                        val raw = timeEntries[key].orEmpty()
                        val forced = forcedUnits[key].orEmpty()
                        val parsed = CoachFormat.parseSmartTime(
                            raw = raw,
                            preferMinSec = SessionBuilder.isLongTimedEffort(block),
                            preferSeconds = SessionBuilder.isSprintEffort(block),
                            forcedUnit = forced,
                        )
                        Column(
                            modifier = Modifier
                                .width(cellColWidth)
                                .padding(horizontal = 4.dp),
                        ) {
                            OutlinedTextField(
                                value = raw,
                                onValueChange = { onTimeChange(child.id, block.id, it) },
                                placeholder = {
                                    Text(if (SessionBuilder.isSprintEffort(block)) "9.8" else "2:50")
                                },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("time_cell_${child.id}_${block.id}"),
                            )
                            if (raw.isNotBlank() && parsed.display.isNotBlank()) {
                                if (parsed.isAmbiguous && forced.isBlank()) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                        TextButton(
                                            onClick = { onForcedUnitChange(child.id, block.id, "min_sec") },
                                            modifier = Modifier.height(48.dp),
                                        ) {
                                            Text(parsed.asMinSecDisplay, color = CoachTeal, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                                        }
                                        TextButton(
                                            onClick = { onForcedUnitChange(child.id, block.id, "sec") },
                                            modifier = Modifier.height(48.dp),
                                        ) {
                                            Text(parsed.asSecDisplay, color = CoachText, style = MaterialTheme.typography.labelSmall)
                                        }
                                    }
                                } else {
                                    Text(
                                        text = "→ ${parsed.display}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = CoachTeal,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.padding(start = 4.dp, top = 2.dp),
                                    )
                                }
                            }
                        }
                    }
                }
                HorizontalDivider()
            }
        }
    }
}
