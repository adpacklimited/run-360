package com.example.domain

import com.example.data.RoutineItem
import com.example.data.SessionBlock
import java.util.Locale
import java.util.UUID
import kotlin.math.roundToLong

object SessionBuilder {

    val DEFAULT_WARMUP_ITEMS = listOf(
        "Mobility drills",
        "Easy jog",
        "Single-file loops",
        "Dynamic stretches",
        "High knees",
        "Butt kicks",
        "A and B skips",
        "Side shuffles",
        "Leg swings",
        "Strides",
        "Easy bike spin",
    )

    val DEFAULT_COOLDOWN_ITEMS = listOf(
        "Easy jog",
        "Walk",
        "Static stretches",
        "Easy bike spin",
    )

    val DEFAULT_ACTIVITY_ITEMS = listOf(
        "Relay races",
        "Baton practice",
        "Start practice",
        "Hill sprints",
        "Ladder drills",
        "Cone/agility drills",
        "Hurdle drills",
        "Running form",
        "Plyometric jumps",
        "Core",
        "Squats",
        "Lunges",
        "Push-ups",
        "Planks",
        "Balance work",
        "Team games",
        "Bike handling",
    )

    val ROUTINE_UNITS = listOf("min", "reps", "sets", "loops")
    val BLOCK_UNITS = listOf("m", "km", "loops", "min", "laps", "reps")

    data class BlockPreset(
        val category: String,
        val label: String,
        val value: String,
        val unit: String,
        val defaultReps: Long = 1L,
        val defaultTimed: Boolean = false,
    )

    val BLOCK_PRESETS: List<BlockPreset> = listOf(
        // Sprints
        BlockPreset(SessionBlock.CATEGORY_SPRINTS, "40 m", "40", "m", 2L),
        BlockPreset(SessionBlock.CATEGORY_SPRINTS, "60 m", "60", "m", 2L),
        BlockPreset(SessionBlock.CATEGORY_SPRINTS, "80 m", "80", "m", 2L),
        BlockPreset(SessionBlock.CATEGORY_SPRINTS, "100 m", "100", "m", 2L),
        BlockPreset(SessionBlock.CATEGORY_SPRINTS, "120 m", "120", "m", 2L),
        BlockPreset(SessionBlock.CATEGORY_SPRINTS, "150 m", "150", "m", 2L),
        BlockPreset(SessionBlock.CATEGORY_SPRINTS, "200 m", "200", "m", 2L),
        // Short
        BlockPreset(SessionBlock.CATEGORY_SHORT, "300 m", "300", "m", 2L),
        BlockPreset(SessionBlock.CATEGORY_SHORT, "400 m", "400", "m", 2L),
        BlockPreset(SessionBlock.CATEGORY_SHORT, "600 m", "600", "m", 1L),
        BlockPreset(SessionBlock.CATEGORY_SHORT, "800 m", "800", "m", 1L),
        BlockPreset(SessionBlock.CATEGORY_SHORT, "1/2 loop", "1/2", "loops", 2L),
        BlockPreset(SessionBlock.CATEGORY_SHORT, "3/4 loop", "3/4", "loops", 4L),
        BlockPreset(SessionBlock.CATEGORY_SHORT, "1 loop", "1", "loops", 1L, defaultTimed = true),
        // Long
        BlockPreset(SessionBlock.CATEGORY_LONG, "1 km", "1", "km", 1L),
        BlockPreset(SessionBlock.CATEGORY_LONG, "2 km", "2", "km", 1L),
        BlockPreset(SessionBlock.CATEGORY_LONG, "3 km", "3", "km", 1L, defaultTimed = true),
        BlockPreset(SessionBlock.CATEGORY_LONG, "5 km", "5", "km", 1L, defaultTimed = true),
        BlockPreset(SessionBlock.CATEGORY_LONG, "2 loops", "2", "loops", 1L, defaultTimed = true),
        BlockPreset(SessionBlock.CATEGORY_LONG, "3 loops", "3", "loops", 1L),
        BlockPreset(SessionBlock.CATEGORY_LONG, "Timed run", "10", "min", 1L, defaultTimed = true),
        // Bike
        BlockPreset(SessionBlock.CATEGORY_BIKE, "Laps", "4", "laps", 1L),
        BlockPreset(SessionBlock.CATEGORY_BIKE, "Minutes", "10", "min", 1L),
        BlockPreset(SessionBlock.CATEGORY_BIKE, "Hill repeats", "4", "reps", 1L),
    )

    val CATEGORIES = listOf(
        SessionBlock.CATEGORY_SPRINTS,
        SessionBlock.CATEGORY_SHORT,
        SessionBlock.CATEGORY_LONG,
        SessionBlock.CATEGORY_BIKE,
    )

    fun newBlockId(): String = "blk_${UUID.randomUUID().toString().replace("-", "").take(8)}"

    fun blockFromPreset(preset: BlockPreset): SessionBlock = SessionBlock(
        id = newBlockId(),
        category = preset.category,
        label = preset.label,
        reps = preset.defaultReps,
        value = preset.value,
        unit = preset.unit,
        recovery = SessionBlock.RECOVERY_FULL,
        timed = preset.defaultTimed,
    )

    fun parseNumericOrFraction(raw: String): Double {
        val text = raw.trim().replace(',', '.')
        if (text.isBlank()) return 0.0
        if (text.contains('/')) {
            val parts = text.split('/')
            if (parts.size == 2) {
                val num = parts[0].trim().toDoubleOrNull() ?: 0.0
                val den = parts[1].trim().toDoubleOrNull() ?: 1.0
                return if (den > 0.0) num / den else 0.0
            }
        }
        return text.toDoubleOrNull() ?: 0.0
    }

    fun metersForRoutineItem(item: RoutineItem, loopLengthMeters: Long?): Double {
        val amountVal = parseNumericOrFraction(item.amount)
        if (amountVal <= 0.0) return 0.0
        return when (item.unit.lowercase(Locale.ENGLISH)) {
            "loops", "loop" -> if (loopLengthMeters != null && loopLengthMeters > 0L) amountVal * loopLengthMeters else 0.0
            else -> 0.0
        }
    }

    fun metersForBlock(block: SessionBlock, loopLengthMeters: Long?): Double {
        val reps = block.reps.coerceAtLeast(1L).toDouble()
        val valNum = parseNumericOrFraction(block.value)
        if (valNum <= 0.0) return 0.0
        return when (block.unit.lowercase(Locale.ENGLISH)) {
            "m" -> reps * valNum
            "km" -> reps * valNum * 1000.0
            "loops", "loop", "laps", "lap" -> {
                if (loopLengthMeters != null && loopLengthMeters > 0L) reps * valNum * loopLengthMeters else 0.0
            }
            else -> 0.0
        }
    }

    fun calculateTotalMeters(
        warmupItems: List<RoutineItem>,
        blocks: List<SessionBlock>,
        activityItems: List<RoutineItem>,
        loopLengthMeters: Long?,
    ): Long {
        val total = warmupItems.sumOf { metersForRoutineItem(it, loopLengthMeters) } +
            blocks.sumOf { metersForBlock(it, loopLengthMeters) } +
            activityItems.sumOf { metersForRoutineItem(it, loopLengthMeters) }
        return total.roundToLong()
    }

    fun formatDistance(meters: Long?): String {
        if (meters == null || meters <= 0L) return ""
        return if (meters >= 1000L) {
            val km = meters / 1000.0
            val kmStr = if (meters % 100L == 0L) {
                String.format(Locale.ENGLISH, "%.1f", km)
            } else {
                String.format(Locale.ENGLISH, "%.2f", km)
            }
            "${kmStr} km (${CoachFormat.formatNumber(meters)} m)"
        } else {
            "${CoachFormat.formatNumber(meters)} m"
        }
    }

    fun formatRoutineItem(item: RoutineItem): String {
        val name = item.name.trim()
        val amount = item.amount.trim()
        val unit = item.unit.trim()
        return if (amount.isBlank()) {
            name
        } else if (unit == "loops" || unit == "reps" || unit == "sets") {
            if (name.lowercase(Locale.ENGLISH).contains(unit.removeSuffix("s"))) {
                "$name × $amount"
            } else {
                "$amount $unit $name"
            }
        } else if (unit.isNotBlank()) {
            "$amount $unit $name"
        } else {
            "$name × $amount"
        }
    }

    fun formatBlockLine(block: SessionBlock): String {
        val unitText = when {
            block.unit == "loops" && parseNumericOrFraction(block.value) == 1.0 -> "loop"
            else -> block.unit
        }
        val core = if (block.value.isNotBlank()) {
            if (block.reps > 1L) "${block.reps} × ${block.value} $unitText" else "${block.value} $unitText"
        } else {
            if (block.reps > 1L) "${block.reps} × ${block.label.ifBlank { block.category }}" else block.label.ifBlank { block.category }
        }
        val timedTag = if (block.timed) " timed" else ""
        val rec = if (block.recovery.isNotBlank()) " (${block.recovery.lowercase(Locale.ENGLISH)} recovery)" else ""
        val note = if (block.note.isNotBlank()) " — ${block.note.trim()}" else ""
        return "$core$timedTag$rec$note"
    }

    fun shortBlockColumnLabel(block: SessionBlock): String {
        val unitText = when {
            block.unit == "loops" && parseNumericOrFraction(block.value) == 1.0 -> "loop"
            else -> block.unit
        }
        return if (block.value.isNotBlank()) {
            "${block.value} $unitText"
        } else {
            block.label.ifBlank { block.category }
        }
    }

    /**
     * Sprint efforts are typically <= 200 m (seconds by default, e.g. 9.8).
     */
    fun isSprintEffort(block: SessionBlock): Boolean {
        val v = parseNumericOrFraction(block.value)
        return block.unit == "m" && v > 0.0 && v <= 250.0
    }

    fun isLongTimedEffort(block: SessionBlock): Boolean {
        return block.unit == "km" || block.unit == "loops" || block.unit == "min" ||
            (block.unit == "m" && parseNumericOrFraction(block.value) >= 400.0)
    }

    fun formatBlocksSummary(blocks: List<SessionBlock>): String =
        blocks.joinToString("; ") { formatBlockLine(it) }
}
