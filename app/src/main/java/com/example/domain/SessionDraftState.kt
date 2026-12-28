package com.example.domain

import com.example.data.RoutineItem
import com.example.data.SessionBlock
import com.example.data.SessionTemplate

/**
 * Undo snapshot for main-set block removal or Clear all.
 */
data class MainSetUndoAction(
    val message: String,
    val previousBlocks: List<SessionBlock>,
    val previousOverriddenIds: Set<String>,
)

/**
 * Undo snapshot for clearing a routine checklist section (Warm-up, Activities, Cool-down).
 */
data class RoutineUndoAction(
    val sectionName: String,
    val previousItems: List<RoutineItem>,
)

/**
 * Pure, immutable state for the Log a session screen and its full-screen Main set builder.
 * Held inside a ViewModel so unsaved entries survive screen rotation and builder transitions.
 */
data class SessionDraftState(
    val initialized: Boolean = false,
    val dateIso: String = CoachFormat.todayIso(),
    val timeText: String = CoachFormat.nowTimeText(),
    val locationId: String = "",
    val loopLengthMetersText: String = "",
    val distanceOverrideText: String = "",
    val selectedSquadIds: Set<String> = emptySet(),
    val selectedChildIds: Set<String> = emptySet(),
    val schoolFilterId: String? = null,
    val warmupItems: List<RoutineItem> = emptyList(),
    val blocks: List<SessionBlock> = emptyList(),
    val activityItems: List<RoutineItem> = emptyList(),
    val cooldownItems: List<RoutineItem> = emptyList(),
    val defaultRecovery: String = SessionBlock.RECOVERY_FULL,
    val overriddenRecoveryBlockIds: Set<String> = emptySet(),
    val manualSessionLabel: String? = null,
    val durationMinutesText: String = "",
    val groupNote: String = "",
    val appliedTemplateId: String = "",
    val legacyWarmupText: String = "",
    val legacyMainSetText: String = "",
    val legacyCooldownText: String = "",
    val timeEntries: Map<String, String> = emptyMap(),
    val forcedUnits: Map<String, String> = emptyMap(),
    val childNoteInputs: Map<String, String> = emptyMap(),
    val sourcePlanId: String = "",
    val sourcePlanDayIndex: Int = -1,
    val isMainSetBuilderOpen: Boolean = false,
    val selectedBuilderTab: String = SessionBlock.CATEGORY_SPRINTS,
    val lastChangedBlockId: String? = null,
    val pendingUndo: MainSetUndoAction? = null,
) {
    val effectiveSessionLabel: String
        get() = manualSessionLabel?.takeIf { it.isNotBlank() }
            ?: SessionDraftReducer.deriveSessionLabel(blocks)

    val effectiveLoopMeters: Long?
        get() = loopLengthMetersText.toLongOrNull()?.takeIf { it > 0L }

    val calculatedMeters: Long
        get() = SessionBuilder.calculateTotalMeters(
            warmupItems = warmupItems,
            blocks = blocks,
            activityItems = activityItems,
            loopLengthMeters = effectiveLoopMeters,
        )

    val timedBlocks: List<SessionBlock>
        get() = blocks.filter { it.timed }
}

object SessionDraftReducer {

    const val LABEL_MIXED = "Mixed"

    fun matchesPreset(block: SessionBlock, preset: SessionBuilder.BlockPreset): Boolean {
        if (block.category != preset.category) return false
        if (block.unit != preset.unit) return false
        return if (preset.category == SessionBlock.CATEGORY_BIKE) {
            block.label.equals(preset.label, ignoreCase = true)
        } else {
            block.value.trim() == preset.value.trim() &&
                (block.label.equals(preset.label, ignoreCase = true) || block.label.isBlank())
        }
    }

    fun matchingBlockIndices(
        blocks: List<SessionBlock>,
        preset: SessionBuilder.BlockPreset,
    ): List<Int> = blocks.mapIndexedNotNull { idx, blk ->
        if (matchesPreset(blk, preset)) idx else null
    }

    fun countBlocksInCategory(blocks: List<SessionBlock>, category: String): Int =
        blocks.count { it.category == category }

    fun deriveSessionLabel(blocks: List<SessionBlock>): String {
        val categories = blocks
            .map { it.category }
            .filter { it != SessionBlock.CATEGORY_CUSTOM }
            .distinct()
        return when {
            categories.isEmpty() -> {
                if (blocks.isNotEmpty()) SessionTemplate.TYPE_OTHER else SessionTemplate.TYPE_SPRINTS
            }
            categories.size > 1 -> LABEL_MIXED
            else -> when (categories.first()) {
                SessionBlock.CATEGORY_SPRINTS -> SessionTemplate.TYPE_SPRINTS
                SessionBlock.CATEGORY_SHORT -> SessionTemplate.TYPE_SHORT_DISTANCE
                SessionBlock.CATEGORY_LONG -> SessionTemplate.TYPE_LONG_DISTANCE
                SessionBlock.CATEGORY_BIKE -> SessionTemplate.TYPE_BIKE
                else -> SessionTemplate.TYPE_OTHER
            }
        }
    }

    /**
     * Tapping a distance button:
     * - If NOT chosen yet: adds ONE block with its usual default reps and current default recovery.
     * - If chosen ONCE: increments reps on that SAME block (NEVER creates a second block).
     * - If chosen 2+ times: leaves blocks unchanged (UI opens the block sheet for the first match).
     */
    fun tapPreset(state: SessionDraftState, preset: SessionBuilder.BlockPreset): SessionDraftState {
        val matches = matchingBlockIndices(state.blocks, preset)
        return when (matches.size) {
            0 -> {
                val created = SessionBuilder.blockFromPreset(preset).copy(
                    recovery = state.defaultRecovery,
                )
                state.copy(
                    blocks = state.blocks + created,
                    lastChangedBlockId = created.id,
                    pendingUndo = null,
                )
            }
            1 -> {
                val idx = matches.first()
                val current = state.blocks[idx]
                val updated = current.copy(reps = (current.reps + 1L).coerceAtMost(99L))
                val nextBlocks = state.blocks.toMutableList().apply { this[idx] = updated }
                state.copy(
                    blocks = nextBlocks,
                    lastChangedBlockId = updated.id,
                    pendingUndo = null,
                )
            }
            else -> state
        }
    }

    /**
     * Decrement reps on the single matching block for a preset; removing it when reps == 1.
     */
    fun decrementPreset(state: SessionDraftState, preset: SessionBuilder.BlockPreset): SessionDraftState {
        val matches = matchingBlockIndices(state.blocks, preset)
        if (matches.size != 1) return state
        return decrementBlockAt(state, matches.first())
    }

    fun incrementBlockAt(state: SessionDraftState, index: Int): SessionDraftState {
        if (index !in state.blocks.indices) return state
        val current = state.blocks[index]
        val updated = current.copy(reps = (current.reps + 1L).coerceAtMost(99L))
        val nextBlocks = state.blocks.toMutableList().apply { this[index] = updated }
        return state.copy(blocks = nextBlocks, lastChangedBlockId = updated.id)
    }

    fun decrementBlockAt(state: SessionDraftState, index: Int): SessionDraftState {
        if (index !in state.blocks.indices) return state
        val current = state.blocks[index]
        return if (current.reps <= 1L) {
            removeBlockAt(state, index)
        } else {
            val updated = current.copy(reps = current.reps - 1L)
            val nextBlocks = state.blocks.toMutableList().apply { this[index] = updated }
            state.copy(blocks = nextBlocks, lastChangedBlockId = updated.id)
        }
    }

    fun addCustomBlock(state: SessionDraftState, block: SessionBlock): SessionDraftState {
        val prepared = block.copy(
            id = block.id.ifBlank { SessionBuilder.newBlockId() },
            recovery = block.recovery.ifBlank { state.defaultRecovery },
        )
        return state.copy(
            blocks = state.blocks + prepared,
            lastChangedBlockId = prepared.id,
            pendingUndo = null,
        )
    }

    fun updateBlock(
        state: SessionDraftState,
        updated: SessionBlock,
        overrideRecovery: Boolean? = null,
    ): SessionDraftState {
        val idx = state.blocks.indexOfFirst { it.id == updated.id }
        if (idx < 0) return state
        val nextBlocks = state.blocks.toMutableList().apply { this[idx] = updated }
        val nextOverrides = when (overrideRecovery) {
            true -> state.overriddenRecoveryBlockIds + updated.id
            false -> state.overriddenRecoveryBlockIds - updated.id
            null -> state.overriddenRecoveryBlockIds
        }
        return state.copy(
            blocks = nextBlocks,
            overriddenRecoveryBlockIds = nextOverrides,
            lastChangedBlockId = updated.id,
        )
    }

    fun moveBlockUp(state: SessionDraftState, index: Int): SessionDraftState {
        if (index <= 0 || index >= state.blocks.size) return state
        val next = state.blocks.toMutableList()
        val item = next.removeAt(index)
        next.add(index - 1, item)
        return state.copy(blocks = next, lastChangedBlockId = item.id)
    }

    fun moveBlockDown(state: SessionDraftState, index: Int): SessionDraftState {
        if (index < 0 || index >= state.blocks.lastIndex) return state
        val next = state.blocks.toMutableList()
        val item = next.removeAt(index)
        next.add(index + 1, item)
        return state.copy(blocks = next, lastChangedBlockId = item.id)
    }

    /**
     * Explicit "Add again as a separate block" action from the block bottom sheet.
     * This is the only way to have the same distance twice.
     */
    fun duplicateBlockAsSeparate(state: SessionDraftState, index: Int): SessionDraftState {
        if (index !in state.blocks.indices) return state
        val original = state.blocks[index]
        val copy = original.copy(id = SessionBuilder.newBlockId())
        val next = state.blocks.toMutableList().apply { add(index + 1, copy) }
        val nextOverrides = if (original.id in state.overriddenRecoveryBlockIds) {
            state.overriddenRecoveryBlockIds + copy.id
        } else {
            state.overriddenRecoveryBlockIds
        }
        return state.copy(
            blocks = next,
            overriddenRecoveryBlockIds = nextOverrides,
            lastChangedBlockId = copy.id,
            pendingUndo = null,
        )
    }

    fun removeBlockAt(state: SessionDraftState, index: Int): SessionDraftState {
        if (index !in state.blocks.indices) return state
        val removed = state.blocks[index]
        val shortLabel = formatCompactBlockSummary(removed).substringBefore(",")
        val next = state.blocks.toMutableList().apply { removeAt(index) }
        return state.copy(
            blocks = next,
            overriddenRecoveryBlockIds = state.overriddenRecoveryBlockIds - removed.id,
            pendingUndo = MainSetUndoAction(
                message = "Removed $shortLabel",
                previousBlocks = state.blocks,
                previousOverriddenIds = state.overriddenRecoveryBlockIds,
            ),
        )
    }

    fun clearAllBlocks(state: SessionDraftState): SessionDraftState {
        if (state.blocks.isEmpty()) return state
        val count = state.blocks.size
        return state.copy(
            blocks = emptyList(),
            overriddenRecoveryBlockIds = emptySet(),
            lastChangedBlockId = null,
            pendingUndo = MainSetUndoAction(
                message = "Cleared $count block${if (count == 1) "" else "s"}",
                previousBlocks = state.blocks,
                previousOverriddenIds = state.overriddenRecoveryBlockIds,
            ),
        )
    }

    fun undoLastBlockChange(state: SessionDraftState): SessionDraftState {
        val undo = state.pendingUndo ?: return state
        return state.copy(
            blocks = undo.previousBlocks,
            overriddenRecoveryBlockIds = undo.previousOverriddenIds,
            pendingUndo = null,
        )
    }

    fun setDefaultRecovery(state: SessionDraftState, recovery: String): SessionDraftState {
        val clean = recovery.ifBlank { SessionBlock.RECOVERY_FULL }
        val updatedBlocks = state.blocks.map { blk ->
            if (blk.id in state.overriddenRecoveryBlockIds) blk else blk.copy(recovery = clean)
        }
        return state.copy(
            defaultRecovery = clean,
            blocks = updatedBlocks,
        )
    }

    /**
     * Compact one-line summary for `Your session` and Section 5, e.g.:
     * `2 × 120 m, Full rest`
     */
    fun formatCompactBlockSummary(block: SessionBlock): String {
        val unitText = when {
            block.unit == "loops" && SessionBuilder.parseNumericOrFraction(block.value) == 1.0 -> "loop"
            else -> block.unit
        }
        val mainPart = if (block.value.isNotBlank()) {
            if (block.reps > 1L) "${block.reps} × ${block.value} $unitText" else "${block.value} $unitText"
        } else {
            val lbl = block.label.ifBlank { block.category }
            if (block.reps > 1L) "${block.reps} × $lbl" else lbl
        }
        val recPart = block.recovery.trim().takeIf { it.isNotBlank() }?.let { rec ->
            if (rec.equals("Full", ignoreCase = true)) "Full rest" else "$rec rest"
        }
        val parts = mutableListOf(mainPart)
        if (recPart != null) parts.add(recPart)
        if (block.timed) parts.add("Timed")
        if (block.note.isNotBlank()) parts.add(block.note.trim())
        return parts.joinToString(", ")
    }

    fun toggleRoutine(
        items: List<RoutineItem>,
        name: String,
        defaultUnit: String,
    ): List<RoutineItem> {
        val idx = items.indexOfFirst { it.name.equals(name, ignoreCase = true) }
        return if (idx >= 0) {
            items.toMutableList().apply { removeAt(idx) }
        } else {
            items + RoutineItem(name = name, amount = "", unit = defaultUnit)
        }
    }

    fun updateRoutine(items: List<RoutineItem>, updated: RoutineItem): List<RoutineItem> {
        val idx = items.indexOfFirst { it.name.equals(updated.name, ignoreCase = true) }
        return if (idx >= 0) {
            items.toMutableList().apply { this[idx] = updated }
        } else {
            items
        }
    }
}
