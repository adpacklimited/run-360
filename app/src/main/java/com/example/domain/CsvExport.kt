package com.example.domain

import com.example.data.Child
import com.example.data.Payment
import com.example.data.RaceResult
import com.example.data.School
import com.example.data.TrainingLocation
import com.example.data.TrainingSession

object CsvExport {

    private fun esc(value: String): String {
        val clean = value.replace("\"", "\"\"").replace("\n", " ")
        return if (clean.contains(",") || clean.contains("\"")) "\"$clean\"" else clean
    }

    fun monthlySummaryText(summary: MonthlySummaryData): String {
        val sb = StringBuilder()
        sb.appendLine("RUN 360 Monthly Summary — ${CoachFormat.formatMonthLabel(summary.monthPrefix)}")
        sb.appendLine("Sessions run: ${summary.sessionsRun}")
        sb.appendLine("Child-sessions attended: ${summary.childSessionsAttended}")
        sb.appendLine("Fees due: ${CoachFormat.formatKes(summary.feesDueKes)}")
        sb.appendLine("Collected: ${CoachFormat.formatKes(summary.collectedKes)}")
        sb.appendLine("Outstanding: ${CoachFormat.formatKes(summary.outstandingKes)}")
        sb.appendLine()
        sb.appendLine("By school:")
        summary.bySchool.forEach { s ->
            sb.appendLine("- ${s.schoolName}: ${s.childCount} athletes, ${s.childSessions} sessions, Due ${CoachFormat.formatKes(s.dueKes)}, Outstanding ${CoachFormat.formatKes(s.outstandingKes)}")
        }
        sb.appendLine()
        sb.appendLine("By parent:")
        summary.byParent.forEach { p ->
            sb.appendLine("- ${p.parentName}: ${p.status.label}, Balance ${CoachFormat.formatKes(p.balanceKes.coerceAtLeast(0L))}")
        }
        return sb.toString().trim()
    }

    fun monthlySummaryCsv(summary: MonthlySummaryData): String {
        val sb = StringBuilder()
        sb.appendLine("Section,Name,AthletesOrSessions,DueKES,PaidKES,BalanceKES,Status")
        summary.bySchool.forEach { s ->
            sb.appendLine("School,${esc(s.schoolName)},${s.childSessions},${s.dueKes},${s.paidKes},${s.outstandingKes},")
        }
        summary.byParent.forEach { p ->
            sb.appendLine("Parent,${esc(p.parentName)},${p.sessionsAttendedThisMonth},${p.totalDueKes},${p.totalPaidKes},${p.balanceKes},${p.status.label}")
        }
        return sb.toString().trim()
    }

    fun exportAllCsv(
        children: List<Child>,
        schools: List<School>,
        locations: List<TrainingLocation>,
        sessions: List<TrainingSession>,
        payments: List<Payment>,
        results: List<RaceResult>,
    ): String {
        val schoolMap = schools.associate { it.id to it.name }
        val locMap = locations.associate { it.id to it.name }
        val sb = StringBuilder()
        sb.appendLine("--- ATHLETES ---")
        sb.appendLine("FirstName,LastName,School,Age,ParentName,ParentPhone,MedicalNotes,NameShareAllowed,TermsStatus,Active")
        children.forEach { c ->
            val p = c.primaryParent
            sb.appendLine(
                listOf(
                    esc(c.firstName),
                    esc(c.lastName),
                    esc(schoolMap[c.schoolId].orEmpty()),
                    CoachFormat.calculateAge(c.dobIso, c.ageFallback).toString(),
                    esc(p?.name.orEmpty()),
                    esc(p?.phone.orEmpty()),
                    esc(c.medicalNotes),
                    if (c.nameShareAllowed) "Yes" else "No",
                    esc(c.termsStatus),
                    if (c.active) "Active" else "Archived",
                ).joinToString(",")
            )
        }
        sb.appendLine()
        sb.appendLine("--- SESSIONS ---")
        sb.appendLine("Date,Location,LoopLengthMeters,Type,WarmUp,MainSet,Activities,CoolDown,TotalDistanceMeters,Recovery,TimesCount,AttendedCount,GroupNote")
        sessions.forEach { s ->
            val loc = locations.firstOrNull { it.id == s.locationId }
            val loopLen = s.loopLengthMeters?.takeIf { it > 0L } ?: loc?.loopLengthMeters?.takeIf { it > 0L }
            val warmupStr = if (s.warmupItems.isNotEmpty()) {
                s.warmupItems.joinToString("; ") { SessionBuilder.formatRoutineItem(it) }
            } else {
                s.warmupText
            }
            val mainSetStr = if (s.blocks.isNotEmpty()) {
                SessionBuilder.formatBlocksSummary(s.blocks)
            } else {
                s.mainSet
            }
            val activitiesStr = s.activityItems.joinToString("; ") { SessionBuilder.formatRoutineItem(it) }
            val cooldownStr = if (s.cooldownItems.isNotEmpty()) {
                s.cooldownItems.joinToString("; ") { SessionBuilder.formatRoutineItem(it) }
            } else {
                s.cooldownText
            }
            val totalDist = s.distanceOverrideMeters?.takeIf { it > 0L }
                ?: s.distanceMeters?.takeIf { it > 0L }
                ?: SessionBuilder.calculateTotalMeters(s.warmupItems, s.blocks, s.activityItems, loopLen).takeIf { it > 0L }
            val recoveryStr = s.blocks.mapNotNull { it.recovery.trim().ifBlank { null } }.distinct().joinToString("; ")
            sb.appendLine(
                listOf(
                    esc(s.dateIso),
                    esc(locMap[s.locationId].orEmpty()),
                    loopLen?.toString().orEmpty(),
                    esc(s.type),
                    esc(warmupStr),
                    esc(mainSetStr),
                    esc(activitiesStr),
                    esc(cooldownStr),
                    totalDist?.toString().orEmpty(),
                    esc(recoveryStr),
                    s.times.size.toString(),
                    s.childIds.size.toString(),
                    esc(s.groupNote),
                ).joinToString(",")
            )
        }
        sb.appendLine()
        sb.appendLine("--- PAYMENTS ---")
        sb.appendLine("Date,ParentName,AmountKES,Method,MpesaCode,Reversal,Note")
        payments.forEach { p ->
            sb.appendLine(
                listOf(
                    esc(p.dateIso),
                    esc(p.parentName),
                    p.amountKes.toString(),
                    esc(p.method),
                    esc(p.mpesaCode),
                    if (p.reversal) "Yes" else "No",
                    esc(p.note),
                ).joinToString(",")
            )
        }
        sb.appendLine()
        sb.appendLine("--- RESULTS ---")
        sb.appendLine("Date,Event,Distance,Time,Position")
        results.forEach { r ->
            sb.appendLine(
                listOf(
                    esc(r.dateIso),
                    esc(r.event),
                    esc(r.distance),
                    esc(r.timeDisplay),
                    esc(r.position),
                ).joinToString(",")
            )
        }
        return sb.toString().trim()
    }
}
