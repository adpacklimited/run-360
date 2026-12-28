package com.example.domain

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import com.example.data.Child
import com.example.data.RaceResult
import com.example.data.SessionTemplate
import com.example.data.TrainingLocation
import com.example.data.TrainingPlan
import com.example.data.TrainingSession

/**
 * Privacy-safe message generator matching Coach Don's non-negotiable rules:
 * - "Show children's names" defaults to OFF.
 * - Even when ON, any child whose `nameShareAllowed` is false is NEVER named in group messages.
 * - Warm, short, plain English, at most one emoji, no coach sign-off.
 */
object MessageComposer {

    const val TYPE_SESSION_UPDATE = "Session update"
    const val TYPE_PLAN_AHEAD = "Plan ahead"
    const val TYPE_CANCELLATION = "Cancellation or change"
    const val TYPE_PAYMENT_REMINDER = "Payment reminder"
    const val TYPE_TERMS_REQUEST = "Terms request"
    const val TYPE_PROGRESS_REPORT = "Term progress report"

    val ALL_TYPES = listOf(
        TYPE_SESSION_UPDATE,
        TYPE_PLAN_AHEAD,
        TYPE_CANCELLATION,
        TYPE_PAYMENT_REMINDER,
        TYPE_TERMS_REQUEST,
        TYPE_PROGRESS_REPORT,
    )

    val CANCELLATION_REASONS = listOf("Rain", "Venue unavailable", "Coach unwell", "Other")

    fun sessionUpdate(
        session: TrainingSession,
        locationName: String,
        childrenById: Map<String, Child>,
        showNames: Boolean,
        nextSessionText: String = "",
        locationLoopMeters: Long? = null,
    ): String {
        val sb = StringBuilder()
        val place = locationName.ifBlank { "the track" }
        val dateLabel = CoachFormat.formatDateIso(session.dateIso)
        sb.appendLine("Today's session — ${session.type} at $place ($dateLabel)")

        // Warm-up (one per line when structured, else legacy text)
        if (session.warmupItems.isNotEmpty()) {
            sb.appendLine()
            sb.appendLine("Warm-up:")
            session.warmupItems.forEach { sb.appendLine("- ${SessionBuilder.formatRoutineItem(it)}") }
        } else if (session.warmupText.isNotBlank()) {
            sb.appendLine()
            sb.appendLine("Warm-up: ${session.warmupText}")
        }

        // Main set blocks (one per line when structured, else legacy mainSet)
        if (session.blocks.isNotEmpty()) {
            sb.appendLine()
            sb.appendLine("Main set:")
            session.blocks.forEach { sb.appendLine("- ${SessionBuilder.formatBlockLine(it)}") }
        } else if (session.mainSet.isNotBlank()) {
            sb.appendLine()
            sb.appendLine("Main set: ${session.mainSet}")
        }

        // Activities & exercises
        if (session.activityItems.isNotEmpty()) {
            sb.appendLine()
            sb.appendLine("Activities:")
            session.activityItems.forEach { sb.appendLine("- ${SessionBuilder.formatRoutineItem(it)}") }
        }

        // Cool-down
        if (session.cooldownItems.isNotEmpty()) {
            sb.appendLine()
            sb.appendLine("Cool-down:")
            session.cooldownItems.forEach { sb.appendLine("- ${SessionBuilder.formatRoutineItem(it)}") }
        } else if (session.cooldownText.isNotBlank()) {
            sb.appendLine()
            sb.appendLine("Cool-down: ${session.cooldownText}")
        }

        // Loop length, recovery summary & total distance
        val effectiveLoop = session.loopLengthMeters?.takeIf { it > 0L } ?: locationLoopMeters?.takeIf { it > 0L }
        val effectiveTotal = session.distanceOverrideMeters?.takeIf { it > 0L }
            ?: session.distanceMeters?.takeIf { it > 0L }
            ?: if (session.blocks.isNotEmpty() || session.warmupItems.isNotEmpty() || session.activityItems.isNotEmpty()) {
                SessionBuilder.calculateTotalMeters(session.warmupItems, session.blocks, session.activityItems, effectiveLoop)
                    .takeIf { it > 0L }
            } else {
                null
            }
        val recoveries = session.blocks.mapNotNull { it.recovery.trim().ifBlank { null } }.distinct()
        val summaryParts = mutableListOf<String>()
        if (effectiveLoop != null && effectiveLoop > 0L) summaryParts.add("1 loop = ${CoachFormat.formatNumber(effectiveLoop)} m")
        if (recoveries.isNotEmpty()) summaryParts.add("Recovery: ${recoveries.joinToString(", ")}")
        if (effectiveTotal != null && effectiveTotal > 0L) summaryParts.add("Total: ${SessionBuilder.formatDistance(effectiveTotal)}")
        if (summaryParts.isNotEmpty()) {
            sb.appendLine()
            sb.appendLine(summaryParts.joinToString(" · "))
        }

        sb.appendLine()
        if (session.groupNote.isNotBlank()) {
            sb.appendLine(session.groupNote)
        } else {
            sb.appendLine("Great effort from the group today.")
        }

        if (showNames) {
            val allowedLines = mutableListOf<String>()
            session.childIds.forEach { childId ->
                val child = childrenById[childId] ?: return@forEach
                // HARD PRIVACY INVARIANT: Never name a child without parent consent!
                if (!child.nameShareAllowed) return@forEach
                val note = session.childNotes[childId].orEmpty().trim()
                val times = session.times.filter { it.childId == childId && it.timeDisplay.isNotBlank() }
                val parts = mutableListOf<String>()
                if (times.isNotEmpty()) {
                    parts.add(times.joinToString(", ") { "${it.effortLabel.ifBlank { it.distance }}: ${it.timeDisplay}" })
                }
                if (note.isNotBlank()) parts.add(note)
                if (parts.isNotEmpty()) {
                    allowedLines.add("- ${child.firstName}: ${parts.joinToString(" — ")}")
                }
            }
            if (allowedLines.isNotEmpty()) {
                sb.appendLine()
                sb.appendLine("Highlights:")
                allowedLines.forEach { sb.appendLine(it) }
            }
        }

        if (nextSessionText.isNotBlank()) {
            sb.appendLine()
            sb.appendLine("Next session: $nextSessionText")
        }
        return sb.toString().trim()
    }

    fun planAhead(
        plan: TrainingPlan,
        locationsById: Map<String, TrainingLocation>,
        templatesById: Map<String, SessionTemplate>,
        squadNames: List<String>,
        showNames: Boolean,
        namedChildren: List<Child>,
    ): String {
        val entries = plan.days.map { day ->
            plan to day
        }
        return weekPlanMessage(
            title = plan.title,
            entries = entries,
            locationsById = locationsById,
            templatesById = templatesById,
            squadNames = squadNames,
            showNames = showNames,
            namedChildren = namedChildren,
        )
    }

    fun weekPlanMessage(
        title: String,
        entries: List<Pair<TrainingPlan, com.example.data.PlanDay>>,
        locationsById: Map<String, TrainingLocation>,
        templatesById: Map<String, SessionTemplate>,
        squadNames: List<String>,
        showNames: Boolean,
        namedChildren: List<Child>,
    ): String {
        val sb = StringBuilder()
        val target = if (showNames && namedChildren.isNotEmpty()) {
            val allowedNames = namedChildren.filter { it.nameShareAllowed }.map { it.firstName }
            if (allowedNames.isNotEmpty()) allowedNames.joinToString(", ") else "the group"
        } else if (squadNames.isNotEmpty()) {
            squadNames.joinToString(", ")
        } else {
            "the group"
        }

        sb.appendLine("Hi everyone, here is the training plan for $target ($title).")
        entries
            .sortedWith(compareBy({ it.second.dateIso }, { it.second.timeText }))
            .forEach { (plan, rawDay) ->
                val day = PlanDomain.resolvePlanDay(plan, rawDay, locationsById, templatesById)
                val dayLabel = PlanDomain.formatFullDateWithDay(day.dateIso)
                val timeLabel = CoachFormat.formatTime12(day.timeText)
                val place = locationsById[day.locationId]?.name?.ifBlank { "" } ?: ""
                val placePart = if (place.isNotBlank()) " at $place" else ""
                val summary = day.summary.ifBlank { day.type }.ifBlank { "Training session" }
                sb.appendLine()
                sb.appendLine("$dayLabel${if (timeLabel.isNotBlank()) ", $timeLabel" else ""}$placePart — $summary")

                if (day.warmupItems.isNotEmpty()) {
                    sb.appendLine("Warm-up: ${day.warmupItems.joinToString(", ") { SessionBuilder.formatRoutineItem(it) }}")
                } else if (day.warmupText.isNotBlank()) {
                    sb.appendLine("Warm-up: ${day.warmupText}")
                }
                if (day.blocks.isNotEmpty()) {
                    sb.appendLine("Main set:")
                    day.blocks.forEach { sb.appendLine("- ${SessionDraftReducer.formatCompactBlockSummary(it)}") }
                } else if (day.mainSetText.isNotBlank()) {
                    sb.appendLine("Main set: ${day.mainSetText}")
                }
                if (day.activityItems.isNotEmpty()) {
                    sb.appendLine("Activities: ${day.activityItems.joinToString(", ") { SessionBuilder.formatRoutineItem(it) }}")
                }
                if (day.cooldownItems.isNotEmpty()) {
                    sb.appendLine("Cool-down: ${day.cooldownItems.joinToString(", ") { SessionBuilder.formatRoutineItem(it) }}")
                } else if (day.cooldownText.isNotBlank()) {
                    sb.appendLine("Cool-down: ${day.cooldownText}")
                }
                val locLoop = locationsById[day.locationId]?.loopLengthMeters
                val effLoop = day.loopLengthMeters?.takeIf { it > 0L } ?: locLoop?.takeIf { it > 0L }
                val totalDist = PlanDomain.effectiveDistanceMeters(day, locLoop)
                val meta = mutableListOf<String>()
                if (effLoop != null && effLoop > 0L) meta.add("1 loop = ${CoachFormat.formatNumber(effLoop)} m")
                if (totalDist > 0L) meta.add("Total: ${SessionBuilder.formatDistance(totalDist)}")
                if (meta.isNotEmpty()) sb.appendLine(meta.joinToString(" · "))
                if (day.notes.isNotBlank()) sb.appendLine("Note: ${day.notes}")
            }
        sb.appendLine()
        sb.appendLine("Please arrive 10 minutes early with water and running shoes.")
        return sb.toString().trim()
    }

    fun cancellation(
        locationName: String,
        reason: String,
        nextSessionText: String,
    ): String {
        val place = locationName.ifBlank { "the venue" }
        val reasonPhrase = when (reason.lowercase()) {
            "rain" -> "because of rain"
            "venue unavailable" -> "because the venue is unavailable"
            "coach unwell" -> "because I am unwell today"
            else -> "due to an unexpected change"
        }
        val next = if (nextSessionText.isNotBlank()) " Next session: $nextSessionText." else ""
        return "Hi everyone, today's session at $place is cancelled $reasonPhrase.$next Thank you for understanding."
    }

    fun paymentReminder(
        parentRow: ParentBalanceRow,
        monthLabel: String,
    ): String {
        val names = parentRow.children.joinToString(" and ") { it.firstName }
        val dueText = CoachFormat.formatKes(parentRow.balanceKes.coerceAtLeast(0L))
        return "Hi ${parentRow.parentName}, a quick gentle reminder for $monthLabel training fees for $names " +
            "(${parentRow.sessionsAttendedThisMonth} session${if (parentRow.sessionsAttendedThisMonth == 1) "" else "s"} attended). " +
            "Balance due is $dueText. M-Pesa, cash or bank transfer all work — thank you."
    }

    fun termsRequest(
        child: Child,
        termsText: String,
        versionNumber: Long,
    ): String {
        val parentFirst = child.primaryParent?.name?.split(" ")?.firstOrNull().orEmpty().ifBlank { "there" }
        return """
            Hi $parentFirst, please read our short training terms (Version $versionNumber) for ${child.firstName} and reply to confirm:
            1. I accept these terms
            2. May ${child.firstName}'s name be shared in group messages? (Yes / No)

            $termsText
        """.trimIndent()
    }

    fun progressReport(
        child: Child,
        sessionsThisTerm: Int,
        bestTimes: List<Pair<String, String>>,
        results: List<RaceResult>,
        coachComment: String,
    ): String {
        val sb = StringBuilder()
        sb.appendLine("Progress report for ${child.firstName}")
        sb.appendLine("Sessions attended this term: $sessionsThisTerm")
        if (bestTimes.isNotEmpty()) {
            sb.appendLine()
            sb.appendLine("Best times:")
            bestTimes.forEach { (distance, best) ->
                sb.appendLine("- $distance: $best")
            }
        }
        if (results.isNotEmpty()) {
            sb.appendLine()
            sb.appendLine("Race & sports day results:")
            results.take(5).forEach { r ->
                val pos = if (r.position.isNotBlank()) " (${r.position})" else ""
                val time = if (r.timeDisplay.isNotBlank()) " - ${r.timeDisplay}" else ""
                sb.appendLine("- ${r.event}$time$pos")
            }
        }
        if (coachComment.isNotBlank()) {
            sb.appendLine()
            sb.appendLine("Coach note: $coachComment")
        }
        sb.appendLine()
        sb.appendLine("(Private report for ${child.firstName}'s parent only.)")
        return sb.toString().trim()
    }
}

object CoachIntents {

    fun openWhatsApp(context: Context, phone: String, message: String) {
        val digits = CoachFormat.phoneForWaMe(phone)
        val encoded = Uri.encode(message)
        val url = if (digits.isNotBlank()) {
            "https://wa.me/$digits?text=$encoded"
        } else {
            "https://wa.me/?text=$encoded"
        }
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
        try {
            context.startActivity(intent)
        } catch (_: Exception) {
            shareText(context, message, "Send via WhatsApp")
        }
    }

    fun shareText(context: Context, text: String, chooserTitle: String = "Share message") {
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text)
        }
        val chooser = Intent.createChooser(sendIntent, chooserTitle)
        try {
            context.startActivity(chooser)
        } catch (_: Exception) {
            Toast.makeText(context, "Could not open share menu.", Toast.LENGTH_SHORT).show()
        }
    }

    fun openEmail(context: Context, email: String, subject: String, body: String) {
        val uri = Uri.parse("mailto:${Uri.encode(email)}?subject=${Uri.encode(subject)}&body=${Uri.encode(body)}")
        val intent = Intent(Intent.ACTION_SENDTO, uri)
        try {
            context.startActivity(intent)
        } catch (_: Exception) {
            shareText(context, "$subject\n\n$body", "Send email")
        }
    }

    fun copyToClipboard(context: Context, text: String) {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText("RUN 360 Message", text))
        Toast.makeText(context, "Copied", Toast.LENGTH_SHORT).show()
    }

    fun openHttpsUrl(context: Context, url: String) {
        val clean = url.trim()
        if (!clean.startsWith("https://")) {
            Toast.makeText(context, "Only secure HTTPS links can be opened.", Toast.LENGTH_SHORT).show()
            return
        }
        try {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(clean))
            context.startActivity(intent)
        } catch (_: Exception) {
            Toast.makeText(context, "Could not open browser.", Toast.LENGTH_SHORT).show()
        }
    }
}
