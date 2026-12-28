package com.example.domain

import com.example.data.Child
import com.example.data.CoachProfile
import com.example.data.Payment
import com.example.data.Squad
import com.example.data.TrainingSession

enum class PaymentStatus(val label: String) {
    PAID("Paid"),
    PART_PAID("Part paid"),
    DUE("Due"),
}

data class ChildBalance(
    val child: Child,
    val sessionsAttendedThisMonth: Int,
    val feeModelLabel: String,
    val feeDueKes: Long,
    val discountKes: Long,
    val paidKes: Long,
    val balanceKes: Long,
    val status: PaymentStatus,
    val siblingGroupKey: String,
)

data class ParentBalanceRow(
    val groupKey: String,
    val parentName: String,
    val parentPhone: String,
    val parentEmail: String,
    val children: List<Child>,
    val sessionsAttendedThisMonth: Int,
    val totalDueKes: Long,
    val totalDiscountKes: Long,
    val totalPaidKes: Long,
    val balanceKes: Long,
    val status: PaymentStatus,
)

data class MonthlySummaryData(
    val monthPrefix: String,
    val sessionsRun: Int,
    val childSessionsAttended: Int,
    val feesDueKes: Long,
    val collectedKes: Long,
    val outstandingKes: Long,
    val bySchool: List<SchoolBreakdown>,
    val byParent: List<ParentBalanceRow>,
)

data class SchoolBreakdown(
    val schoolName: String,
    val childCount: Int,
    val childSessions: Int,
    val dueKes: Long,
    val paidKes: Long,
    val outstandingKes: Long,
)

object FeeCalculator {

    private fun resolveRule(
        child: Child,
        squadsById: Map<String, Squad>,
        profile: CoachProfile,
    ): Pair<String, Long> {
        if (child.feeOverrideKes != null && child.feeOverrideKes >= 0L) {
            return (child.feeOverrideModel ?: profile.feeModel) to child.feeOverrideKes
        }
        val squadOverride = child.squadIds.mapNotNull { squadsById[it] }
            .firstOrNull { it.feeOverrideKes != null && it.feeOverrideKes >= 0L }
        if (squadOverride != null) {
            return (squadOverride.feeOverrideModel ?: profile.feeModel) to (squadOverride.feeOverrideKes ?: profile.defaultFeeKes)
        }
        return profile.feeModel to profile.defaultFeeKes
    }

    private fun siblingKey(child: Child): String {
        val phone = child.primaryParent?.phone?.let { CoachFormat.phoneForWaMe(it) }.orEmpty()
        if (phone.isNotBlank()) return "phone:$phone"
        val pName = child.primaryParent?.name?.trim()?.lowercase().orEmpty()
        if (pName.isNotBlank()) return "parent:$pName"
        return "child:${child.id}"
    }

    fun calculateChildBalances(
        children: List<Child>,
        squads: List<Squad>,
        sessions: List<TrainingSession>,
        payments: List<Payment>,
        profile: CoachProfile,
        monthPrefix: String = CoachFormat.currentMonthPrefix(),
    ): List<ChildBalance> {
        val activeChildren = children.filter { it.active }
        val squadsById = squads.associateBy { it.id }

        // Group siblings to apply sibling discount to 2nd+ active child in the same household
        val siblingCounts = activeChildren.groupingBy { siblingKey(it) }.eachCount()
        val siblingSeenIndex = mutableMapOf<String, Int>()

        // Allocate each payment proportionally or evenly across its listed childIds
        val paidByChild = mutableMapOf<String, Long>()
        payments.forEach { payment ->
            val relevantIds = payment.childIds.filter { it.isNotBlank() }
            if (relevantIds.isEmpty()) return@forEach
            val baseShare = payment.amountKes / relevantIds.size
            val remainder = payment.amountKes % relevantIds.size
            relevantIds.forEachIndexed { idx, cid ->
                val share = baseShare + if (idx == 0) remainder else 0L
                paidByChild[cid] = (paidByChild[cid] ?: 0L) + share
            }
        }

        val monthSessions = sessions.filter { it.dateIso.startsWith(monthPrefix) }
        val termSessions = sessions.filter { session ->
            val start = profile.termStartDate.ifBlank { "0000-01-01" }
            val end = profile.termEndDate.ifBlank { "9999-12-31" }
            session.dateIso in start..end
        }

        return activeChildren.sortedBy { it.firstName.lowercase() }.map { child ->
            val (model, rate) = resolveRule(child, squadsById, profile)
            val attendedThisMonth = monthSessions.count { child.id in it.childIds }
            val attendedThisTerm = termSessions.count { child.id in it.childIds }
            val relevantSessions = if (model == CoachProfile.FEE_PER_TERM) attendedThisTerm else attendedThisMonth

            val grossDue = when (model) {
                CoachProfile.FEE_PER_SESSION -> relevantSessions * rate
                CoachProfile.FEE_MONTHLY -> rate
                CoachProfile.FEE_PER_TERM -> rate
                else -> relevantSessions * rate
            }

            val key = siblingKey(child)
            val indexInFamily = siblingSeenIndex.getOrDefault(key, 0)
            siblingSeenIndex[key] = indexInFamily + 1
            val hasSiblings = (siblingCounts[key] ?: 1) > 1

            val discount = if (hasSiblings && indexInFamily >= 1 && grossDue > 0L) {
                when (profile.siblingDiscountType) {
                    CoachProfile.DISCOUNT_PERCENT -> (grossDue * profile.siblingDiscountValue.coerceIn(0, 100)) / 100L
                    CoachProfile.DISCOUNT_FIXED_KES -> profile.siblingDiscountValue.coerceAtMost(grossDue)
                    else -> 0L
                }
            } else {
                0L
            }

            val netDue = (grossDue - discount).coerceAtLeast(0L)
            val paid = paidByChild[child.id] ?: 0L
            val balance = netDue - paid
            val status = when {
                balance <= 0L -> PaymentStatus.PAID
                paid > 0L -> PaymentStatus.PART_PAID
                else -> PaymentStatus.DUE
            }

            val modelLabel = when (model) {
                CoachProfile.FEE_MONTHLY -> "Monthly (${CoachFormat.formatKes(rate)})"
                CoachProfile.FEE_PER_TERM -> "Per term (${CoachFormat.formatKes(rate)})"
                else -> "Per session (${CoachFormat.formatKes(rate)})"
            }

            ChildBalance(
                child = child,
                sessionsAttendedThisMonth = attendedThisMonth,
                feeModelLabel = modelLabel,
                feeDueKes = netDue,
                discountKes = discount,
                paidKes = paid,
                balanceKes = balance,
                status = status,
                siblingGroupKey = key,
            )
        }
    }

    fun groupByParent(childBalances: List<ChildBalance>): List<ParentBalanceRow> {
        return childBalances.groupBy { it.siblingGroupKey }
            .map { (groupKey, rows) ->
                val firstChild = rows.first().child
                val parent = firstChild.primaryParent
                val totalDue = rows.sumOf { it.feeDueKes }
                val totalDiscount = rows.sumOf { it.discountKes }
                val totalPaid = rows.sumOf { it.paidKes }
                val balance = totalDue - totalPaid
                val status = when {
                    balance <= 0L -> PaymentStatus.PAID
                    totalPaid > 0L -> PaymentStatus.PART_PAID
                    else -> PaymentStatus.DUE
                }
                ParentBalanceRow(
                    groupKey = groupKey,
                    parentName = parent?.name?.ifBlank { "${firstChild.firstName}'s parent" }
                        ?: "${firstChild.firstName}'s parent",
                    parentPhone = parent?.phone.orEmpty(),
                    parentEmail = parent?.email.orEmpty(),
                    children = rows.map { it.child },
                    sessionsAttendedThisMonth = rows.sumOf { it.sessionsAttendedThisMonth },
                    totalDueKes = totalDue,
                    totalDiscountKes = totalDiscount,
                    totalPaidKes = totalPaid,
                    balanceKes = balance,
                    status = status,
                )
            }
            .sortedWith(compareByDescending<ParentBalanceRow> { it.balanceKes }.thenBy { it.parentName.lowercase() })
    }

    fun buildMonthlySummary(
        monthPrefix: String,
        schoolsById: Map<String, String>,
        childBalances: List<ChildBalance>,
        parentRows: List<ParentBalanceRow>,
        sessions: List<TrainingSession>,
        payments: List<Payment>,
    ): MonthlySummaryData {
        val monthSessions = sessions.filter { it.dateIso.startsWith(monthPrefix) }
        val monthCollected = payments.filter { it.dateIso.startsWith(monthPrefix) }.sumOf { it.amountKes }
        val totalDue = childBalances.sumOf { it.feeDueKes }
        val totalOutstanding = parentRows.sumOf { it.balanceKes.coerceAtLeast(0L) }

        val bySchool = childBalances.groupBy { it.child.schoolId }
            .map { (schoolId, rows) ->
                SchoolBreakdown(
                    schoolName = schoolsById[schoolId] ?: "Unknown school",
                    childCount = rows.size,
                    childSessions = rows.sumOf { it.sessionsAttendedThisMonth },
                    dueKes = rows.sumOf { it.feeDueKes },
                    paidKes = rows.sumOf { it.paidKes },
                    outstandingKes = rows.sumOf { it.balanceKes.coerceAtLeast(0L) },
                )
            }
            .sortedByDescending { it.outstandingKes }

        return MonthlySummaryData(
            monthPrefix = monthPrefix,
            sessionsRun = monthSessions.size,
            childSessionsAttended = monthSessions.sumOf { it.childIds.size },
            feesDueKes = totalDue,
            collectedKes = monthCollected,
            outstandingKes = totalOutstanding,
            bySchool = bySchool,
            byParent = parentRows,
        )
    }
}
