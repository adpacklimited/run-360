package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.SessionBlock
import com.example.domain.SessionBuilder
import com.example.domain.SessionDraftReducer
import com.example.domain.SessionDraftState
import com.example.ui.theme.CoachAlertRed
import com.example.ui.theme.CoachAmber
import com.example.ui.theme.CoachAmberSoft
import com.example.ui.theme.CoachBackground
import com.example.ui.theme.CoachOutline
import com.example.ui.theme.CoachSurface
import com.example.ui.theme.CoachTeal
import com.example.ui.theme.CoachTealDark
import com.example.ui.theme.CoachTealSoft
import com.example.ui.theme.CoachText
import com.example.ui.theme.CoachTextMuted

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainSetBuilderScreen(
    draft: SessionDraftState,
    onUpdateDraft: ((SessionDraftState) -> SessionDraftState) -> Unit,
    onDone: () -> Unit,
) {
    BackHandler { onDone() }

    val listState = rememberLazyListState()
    val snackbarHostState = remember { SnackbarHostState() }
    var editingBlockId by remember { mutableStateOf<String?>(null) }
    var showCustomBlockDialog by remember { mutableStateOf(false) }
    var showCustomDefaultRecoveryDialog by remember { mutableStateOf(false) }

    // Scroll `Your session` list directly to the block just added or changed
    LaunchedEffect(draft.lastChangedBlockId, draft.blocks.size) {
        val targetId = draft.lastChangedBlockId ?: return@LaunchedEffect
        val idx = draft.blocks.indexOfFirst { it.id == targetId }
        if (idx >= 0) {
            listState.animateScrollToItem(idx)
        }
    }

    // Show Undo snackbar inside the builder whenever a block is removed or Clear all is tapped
    LaunchedEffect(draft.pendingUndo) {
        val undo = draft.pendingUndo ?: return@LaunchedEffect
        val result = snackbarHostState.showSnackbar(
            message = undo.message,
            actionLabel = "Undo",
            duration = SnackbarDuration.Long,
        )
        if (result == SnackbarResult.ActionPerformed) {
            onUpdateDraft { SessionDraftReducer.undoLastBlockChange(it) }
        } else {
            onUpdateDraft { cur ->
                if (cur.pendingUndo == undo) cur.copy(pendingUndo = null) else cur
            }
        }
    }

    val totalDistText = draft.distanceOverrideText.toLongOrNull()?.takeIf { it > 0L }
        ?.let { SessionBuilder.formatDistance(it) }
        ?: if (draft.calculatedMeters > 0L) SessionBuilder.formatDistance(draft.calculatedMeters) else "0 m"
    val blockCountLabel = "${draft.blocks.size} block${if (draft.blocks.size == 1) "" else "s"}"
    val selectedTab = draft.selectedBuilderTab
    val tabPresets = remember(selectedTab) {
        SessionBuilder.BLOCK_PRESETS.filter { it.category == selectedTab }
    }

    Scaffold(
        containerColor = CoachBackground,
        topBar = {
            CoachTopBar(
                title = "Main set",
                onBack = onDone,
                actions = {
                    Text(
                        text = draft.effectiveSessionLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = CoachTeal,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(end = 16.dp),
                    )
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
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                ) {
                    BigPrimaryButton(
                        text = "Done",
                        onClick = onDone,
                        modifier = Modifier.testTag("builder_done_button"),
                    )
                }
            }
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            // PINNED TOP: Your session (always visible, only this list scrolls if long)
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = CoachSurface,
                border = BorderStroke(1.2.dp, CoachOutline.copy(alpha = 0.7f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 44.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Your session",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = CoachText,
                            )
                            Text(
                                text = "$blockCountLabel · $totalDistText",
                                style = MaterialTheme.typography.bodySmall,
                                color = CoachTeal,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.testTag("builder_summary_stats"),
                            )
                        }
                        if (draft.blocks.isNotEmpty()) {
                            TextButton(
                                onClick = {
                                    onUpdateDraft { SessionDraftReducer.clearAllBlocks(it) }
                                },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("builder_clear_all_button"),
                            ) {
                                Text(
                                    text = "Clear all",
                                    color = CoachAlertRed,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                    }

                    HorizontalDivider(color = CoachOutline.copy(alpha = 0.4f))

                    if (draft.blocks.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(44.dp),
                            contentAlignment = Alignment.CenterStart,
                        ) {
                            Text(
                                text = "Tap a distance below to add it.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = CoachTextMuted,
                            )
                        }
                    } else {
                        LazyColumn(
                            state = listState,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp, max = 124.dp)
                                .testTag("builder_your_session_list"),
                        ) {
                            itemsIndexed(
                                items = draft.blocks,
                                key = { _, blk -> blk.id },
                            ) { idx, block ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 44.dp)
                                        .clickable { editingBlockId = block.id }
                                        .padding(start = 2.dp)
                                        .testTag("your_session_row_$idx"),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    if (block.timed) {
                                        Icon(
                                            imageVector = Icons.Filled.Timer,
                                            contentDescription = "Timed",
                                            tint = CoachTeal,
                                            modifier = Modifier
                                                .size(16.dp)
                                                .padding(end = 2.dp),
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                    }
                                    Text(
                                        text = SessionDraftReducer.formatCompactBlockSummary(block),
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = CoachText,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f),
                                    )
                                    IconButton(
                                        onClick = {
                                            onUpdateDraft { SessionDraftReducer.removeBlockAt(it, idx) }
                                        },
                                        modifier = Modifier.testTag("your_session_remove_$idx"),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Close,
                                            contentDescription = "Remove ${block.label}",
                                            tint = CoachTextMuted,
                                            modifier = Modifier.size(20.dp),
                                        )
                                    }
                                }
                                if (idx < draft.blocks.lastIndex) {
                                    HorizontalDivider(color = CoachOutline.copy(alpha = 0.25f))
                                }
                            }
                        }
                    }
                }
            }

            // Recovery for all blocks (one compact horizontal row)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = "Rest for all:",
                    style = MaterialTheme.typography.labelLarge,
                    color = CoachTextMuted,
                    fontWeight = FontWeight.SemiBold,
                )
                val isPresetDefault = draft.defaultRecovery in SessionBlock.RECOVERY_OPTIONS.dropLast(1)
                SessionBlock.RECOVERY_OPTIONS.forEach { opt ->
                    val selected = if (opt == "Custom") !isPresetDefault else draft.defaultRecovery == opt
                    val displayLabel = if (opt == "Custom" && !isPresetDefault) draft.defaultRecovery else opt
                    FilterChip(
                        selected = selected,
                        onClick = {
                            if (opt == "Custom") {
                                showCustomDefaultRecoveryDialog = true
                            } else {
                                onUpdateDraft { SessionDraftReducer.setDefaultRecovery(it, opt) }
                            }
                        },
                        label = { Text(displayLabel, maxLines = 1) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = CoachAmberSoft,
                            selectedLabelColor = CoachText,
                        ),
                        modifier = Modifier.testTag("recovery_all_${opt.lowercase().replace(" ", "_")}"),
                    )
                }
            }

            // 4 category tabs with counts showing mixed selections clearly
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                SessionBuilder.CATEGORIES.forEach { cat ->
                    val active = selectedTab == cat
                    val count = SessionDraftReducer.countBlocksInCategory(draft.blocks, cat)
                    Surface(
                        onClick = { onUpdateDraft { it.copy(selectedBuilderTab = cat) } },
                        shape = RoundedCornerShape(14.dp),
                        color = if (active) CoachTeal else CoachSurface,
                        border = BorderStroke(1.2.dp, if (active) CoachTeal else CoachOutline),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("builder_tab_${cat.lowercase()}"),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                        ) {
                            Text(
                                text = cat,
                                style = MaterialTheme.typography.labelLarge.copy(fontSize = 14.sp),
                                fontWeight = FontWeight.Bold,
                                color = if (active) Color.White else CoachText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (count > 0) {
                                Spacer(modifier = Modifier.width(4.dp))
                                Box(
                                    modifier = Modifier
                                        .size(20.dp)
                                        .clip(CircleShape)
                                        .background(if (active) CoachAmber else CoachTeal),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = count.toString(),
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = if (active) CoachText else Color.White,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Neat 2-column preset grid for ONLY the chosen tab (fits S20 without scrolling!)
            val rows = tabPresets.chunked(2)
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                rows.forEach { rowPresets ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        rowPresets.forEach { preset ->
                            val matches = SessionDraftReducer.matchingBlockIndices(draft.blocks, preset)
                            PresetDistanceTile(
                                preset = preset,
                                matchingBlocks = matches.map { draft.blocks[it] },
                                onTap = {
                                    if (matches.size >= 2) {
                                        val firstId = draft.blocks[matches.first()].id
                                        onUpdateDraft { it.copy(lastChangedBlockId = firstId) }
                                        editingBlockId = firstId
                                    } else {
                                        onUpdateDraft { SessionDraftReducer.tapPreset(it, preset) }
                                    }
                                },
                                onIncrement = {
                                    onUpdateDraft { SessionDraftReducer.tapPreset(it, preset) }
                                },
                                onDecrement = {
                                    onUpdateDraft { SessionDraftReducer.decrementPreset(it, preset) }
                                },
                                modifier = Modifier.weight(1f),
                            )
                        }
                        if (rowPresets.size == 1) {
                            // Keep Custom block button tidy in the spare slot on 7-item tabs!
                            CustomBlockSmallButton(
                                onClick = { showCustomBlockDialog = true },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
                if (tabPresets.size % 2 == 0) {
                    CustomBlockSmallButton(
                        onClick = { showCustomBlockDialog = true },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }

            Spacer(modifier = Modifier.weight(1f))
        }
    }

    // Block Edit Bottom Sheet
    val activeEditIndex = editingBlockId?.let { id -> draft.blocks.indexOfFirst { it.id == id } } ?: -1
    if (activeEditIndex in draft.blocks.indices) {
        val block = draft.blocks[activeEditIndex]
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { editingBlockId = null },
            sheetState = sheetState,
            containerColor = CoachSurface,
        ) {
            BlockEditBottomSheetContent(
                block = block,
                index = activeEditIndex,
                totalCount = draft.blocks.size,
                defaultRecovery = draft.defaultRecovery,
                isRecoveryOverridden = block.id in draft.overriddenRecoveryBlockIds,
                onIncrementReps = {
                    onUpdateDraft { SessionDraftReducer.incrementBlockAt(it, activeEditIndex) }
                },
                onDecrementReps = {
                    if (block.reps <= 1L) {
                        editingBlockId = null
                    }
                    onUpdateDraft { SessionDraftReducer.decrementBlockAt(it, activeEditIndex) }
                },
                onUpdateBlock = { updated, overrideRec ->
                    onUpdateDraft { SessionDraftReducer.updateBlock(it, updated, overrideRec) }
                },
                onMoveUp = {
                    onUpdateDraft { SessionDraftReducer.moveBlockUp(it, activeEditIndex) }
                },
                onMoveDown = {
                    onUpdateDraft { SessionDraftReducer.moveBlockDown(it, activeEditIndex) }
                },
                onAddAgainSeparate = {
                    onUpdateDraft { SessionDraftReducer.duplicateBlockAsSeparate(it, activeEditIndex) }
                    editingBlockId = null
                },
                onRemove = {
                    editingBlockId = null
                    onUpdateDraft { SessionDraftReducer.removeBlockAt(it, activeEditIndex) }
                },
                onClose = { editingBlockId = null },
            )
        }
    }

    if (showCustomDefaultRecoveryDialog) {
        var customRec by remember { mutableStateOf(draft.defaultRecovery) }
        AlertDialog(
            onDismissRequest = { showCustomDefaultRecoveryDialog = false },
            title = { Text("Recovery for all blocks") },
            text = {
                OutlinedTextField(
                    value = customRec,
                    onValueChange = { customRec = it },
                    label = { Text("e.g. Walk back, 3 min") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (customRec.isNotBlank()) {
                            onUpdateDraft { SessionDraftReducer.setDefaultRecovery(it, customRec.trim()) }
                        }
                        showCustomDefaultRecoveryDialog = false
                    },
                    modifier = Modifier.height(48.dp),
                ) { Text("Use", color = CoachTeal, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(
                    onClick = { showCustomDefaultRecoveryDialog = false },
                    modifier = Modifier.height(48.dp),
                ) { Text("Cancel", color = CoachTextMuted) }
            },
        )
    }

    if (showCustomBlockDialog) {
        CustomBlockDialog(
            defaultRecovery = draft.defaultRecovery,
            onDismiss = { showCustomBlockDialog = false },
            onAdd = { block ->
                onUpdateDraft { SessionDraftReducer.addCustomBlock(it, block) }
                showCustomBlockDialog = false
            },
        )
    }
}

@Composable
private fun PresetDistanceTile(
    preset: SessionBuilder.BlockPreset,
    matchingBlocks: List<SessionBlock>,
    onTap: () -> Unit,
    onIncrement: () -> Unit,
    onDecrement: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val slug = "${preset.category.lowercase()}_${preset.label.lowercase().replace(" ", "_").replace("/", "_")}"
    val count = matchingBlocks.size

    when (count) {
        0 -> {
            // Not chosen: simple high-contrast outlined button showing just the distance
            Surface(
                onClick = onTap,
                shape = RoundedCornerShape(14.dp),
                color = CoachSurface,
                border = BorderStroke(1.4.dp, CoachOutline),
                modifier = modifier
                    .height(54.dp)
                    .testTag("preset_tile_$slug"),
            ) {
                Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                    Text(
                        text = preset.label,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = CoachText,
                        maxLines = 1,
                    )
                }
            }
        }
        1 -> {
            // Chosen once: solid green stepper (-  2 × 400 m  +)
            val block = matchingBlocks.first()
            val semanticDesc = "${block.reps} x ${preset.label}"
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = CoachTeal,
                border = BorderStroke(1.4.dp, CoachTealDark),
                modifier = modifier
                    .height(54.dp)
                    .semantics { contentDescription = semanticDesc }
                    .testTag("preset_tile_$slug"),
            ) {
                Row(
                    modifier = Modifier.fillMaxSize(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .width(48.dp)
                            .fillMaxHeight()
                            .clickable(onClick = onDecrement)
                            .testTag("preset_minus_$slug"),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Remove,
                            contentDescription = "Remove one rep of ${preset.label}",
                            tint = Color.White,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clickable(onClick = onIncrement),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            text = "${block.reps} ×",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            maxLines = 1,
                        )
                        Text(
                            text = preset.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.92f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center,
                        )
                    }
                    Box(
                        modifier = Modifier
                            .width(48.dp)
                            .fillMaxHeight()
                            .clickable(onClick = onIncrement)
                            .testTag("preset_plus_$slug"),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Add,
                            contentDescription = "Add one rep of ${preset.label}",
                            tint = Color.White,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }
            }
        }
        else -> {
            // Chosen 2+ times: show total reps across blocks; tap opens list sheet instead of stepper
            val totalReps = matchingBlocks.sumOf { it.reps }
            Surface(
                onClick = onTap,
                shape = RoundedCornerShape(14.dp),
                color = CoachTealDark,
                modifier = modifier
                    .height(54.dp)
                    .testTag("preset_tile_$slug"),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 8.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = "$totalReps × ${preset.label}",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        maxLines = 1,
                    )
                    Text(
                        text = "$count blocks · tap to edit",
                        style = MaterialTheme.typography.labelSmall,
                        color = CoachAmberSoft,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

@Composable
private fun CustomBlockSmallButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    OutlinedButton(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.2.dp, CoachTeal),
        modifier = modifier
            .height(54.dp)
            .testTag("add_custom_block_button"),
    ) {
        Icon(
            imageVector = Icons.Filled.Add,
            contentDescription = null,
            tint = CoachTeal,
            modifier = Modifier.size(18.dp),
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = "Custom block",
            style = MaterialTheme.typography.labelLarge,
            color = CoachTeal,
            maxLines = 1,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BlockEditBottomSheetContent(
    block: SessionBlock,
    index: Int,
    totalCount: Int,
    defaultRecovery: String,
    isRecoveryOverridden: Boolean,
    onIncrementReps: () -> Unit,
    onDecrementReps: () -> Unit,
    onUpdateBlock: (SessionBlock, overrideRecovery: Boolean?) -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onAddAgainSeparate: () -> Unit,
    onRemove: () -> Unit,
    onClose: () -> Unit,
) {
    val isPresetRec = block.recovery in SessionBlock.RECOVERY_OPTIONS.dropLast(1)
    var customRecMode by remember(block.id) {
        mutableStateOf(isRecoveryOverridden && !isPresetRec)
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .padding(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Title + Move up / Move down
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = block.label.ifBlank { "${block.value} ${block.unit}".trim() },
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = "Block ${index + 1} of $totalCount · ${block.category}",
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
        }

        // Reps stepper
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text("Reps", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
            Surface(shape = RoundedCornerShape(14.dp), color = CoachTealSoft) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onDecrementReps) {
                        Icon(Icons.Filled.Remove, contentDescription = "Fewer reps", tint = CoachTeal)
                    }
                    Text(
                        text = "${block.reps} ×",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = CoachTeal,
                        modifier = Modifier.padding(horizontal = 8.dp),
                    )
                    IconButton(onClick = onIncrementReps) {
                        Icon(Icons.Filled.Add, contentDescription = "More reps", tint = CoachTeal)
                    }
                }
            }
        }

        // Recovery override
        Text("Recovery", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            FilterChip(
                selected = !isRecoveryOverridden,
                onClick = {
                    customRecMode = false
                    onUpdateBlock(block.copy(recovery = defaultRecovery), false)
                },
                label = { Text("Same as all ($defaultRecovery)") },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = CoachTeal,
                    selectedLabelColor = Color.White,
                ),
            )
            SessionBlock.RECOVERY_OPTIONS.forEach { opt ->
                val selected = if (opt == "Custom") {
                    customRecMode
                } else {
                    isRecoveryOverridden && !customRecMode && block.recovery == opt
                }
                FilterChip(
                    selected = selected,
                    onClick = {
                        if (opt == "Custom") {
                            customRecMode = true
                            onUpdateBlock(block, true)
                        } else {
                            customRecMode = false
                            onUpdateBlock(block.copy(recovery = opt), true)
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
        if (customRecMode) {
            OutlinedTextField(
                value = block.recovery,
                onValueChange = { onUpdateBlock(block.copy(recovery = it), true) },
                label = { Text("Custom recovery") },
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
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Filled.Timer, contentDescription = null, tint = if (block.timed) CoachTeal else CoachTextMuted)
                Text("Timed (show in times grid)", style = MaterialTheme.typography.bodyLarge)
            }
            Switch(
                checked = block.timed,
                onCheckedChange = { onUpdateBlock(block.copy(timed = it), null) },
                modifier = Modifier.testTag("sheet_block_timed_switch"),
            )
        }

        // Optional note
        OutlinedTextField(
            value = block.note,
            onValueChange = { onUpdateBlock(block.copy(note = it), null) },
            label = { Text("Note (optional)") },
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth(),
        )

        // Add again as a separate block (ONLY way to have the same distance twice!)
        OutlinedButton(
            onClick = onAddAgainSeparate,
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.3.dp, CoachTeal),
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
                .testTag("sheet_add_separate_button"),
        ) {
            Icon(Icons.Filled.ContentCopy, contentDescription = null, tint = CoachTeal, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text("Add again as a separate block", color = CoachTeal, fontWeight = FontWeight.Bold)
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            OutlinedButton(
                onClick = onRemove,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.3.dp, CoachAlertRed),
                modifier = Modifier
                    .weight(1f)
                    .height(52.dp)
                    .testTag("sheet_remove_block_button"),
            ) {
                Icon(Icons.Filled.DeleteOutline, contentDescription = null, tint = CoachAlertRed, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Remove", color = CoachAlertRed, fontWeight = FontWeight.Bold)
            }
            BigPrimaryButton(
                text = "Done",
                onClick = onClose,
                modifier = Modifier
                    .weight(1f)
                    .height(52.dp),
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CustomBlockDialog(
    defaultRecovery: String,
    onDismiss: () -> Unit,
    onAdd: (SessionBlock) -> Unit,
) {
    var label by remember { mutableStateOf("") }
    var value by remember { mutableStateOf("") }
    var unit by remember { mutableStateOf(SessionBlock.UNIT_METERS) }
    var reps by remember { mutableStateOf("1") }
    var timed by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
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
                    onAdd(
                        SessionBlock(
                            id = SessionBuilder.newBlockId(),
                            category = SessionBlock.CATEGORY_CUSTOM,
                            label = finalLabel,
                            reps = (reps.toLongOrNull() ?: 1L).coerceAtLeast(1L),
                            value = value.trim(),
                            unit = unit,
                            recovery = defaultRecovery,
                            timed = timed,
                        )
                    )
                },
                modifier = Modifier.height(48.dp),
            ) { Text("Add block", color = CoachTeal, fontWeight = FontWeight.Bold) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.height(48.dp)) {
                Text("Cancel", color = CoachTextMuted)
            }
        },
    )
}
