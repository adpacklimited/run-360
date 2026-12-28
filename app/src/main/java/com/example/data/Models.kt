package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class CoachProfile(
    @DocumentId val id: String = "settings",
    val userId: String = "",
    val coachName: String = "RUN 360",
    val feeModel: String = FEE_PER_SESSION,
    val defaultFeeKes: Long = 1500L,
    val siblingDiscountType: String = DISCOUNT_NONE,
    val siblingDiscountValue: Long = 0L,
    val termStartDate: String = "2026-09-07",
    val termEndDate: String = "2026-12-04",
    val activeTermsVersionId: String = "",
    val customSessionTypes: List<String> = emptyList(),
    val customWarmupItems: List<String> = emptyList(),
    val customCooldownItems: List<String> = emptyList(),
    val customActivityItems: List<String> = emptyList(),
    val testDataSeeded: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    companion object {
        const val FEE_PER_SESSION = "PER_SESSION"
        const val FEE_MONTHLY = "MONTHLY"
        const val FEE_PER_TERM = "PER_TERM"

        const val DISCOUNT_NONE = "NONE"
        const val DISCOUNT_PERCENT = "PERCENT"
        const val DISCOUNT_FIXED_KES = "FIXED_KES"
    }
}

@Keep
@IgnoreExtraProperties
data class School(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val active: Boolean = true,
    val sampleData: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class TrainingLocation(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val notes: String = "",
    val loopLengthMeters: Long? = null,
    val active: Boolean = true,
    val sampleData: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class Squad(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val description: String = "",
    val feeOverrideKes: Long? = null,
    val feeOverrideModel: String? = null,
    val active: Boolean = true,
    val sampleData: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class ParentContact(
    val name: String = "",
    val phone: String = "",
    val email: String = "",
)

@Keep
@IgnoreExtraProperties
data class Child(
    @DocumentId val id: String = "",
    val userId: String = "",
    val firstName: String = "",
    val lastName: String = "",
    val schoolId: String = "",
    val dobIso: String = "",
    val ageFallback: Long = 0L,
    val squadIds: List<String> = emptyList(),
    val parents: List<ParentContact> = emptyList(),
    val medicalNotes: String = "",
    val emergencyContactName: String = "",
    val emergencyContactPhone: String = "",
    val nameShareAllowed: Boolean = false,
    val termsStatus: String = TERMS_NOT_SENT,
    val termsAcceptedAtIso: String = "",
    val feeOverrideKes: Long? = null,
    val feeOverrideModel: String? = null,
    val active: Boolean = true,
    val sampleData: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val fullName: String
        get() = listOf(firstName.trim(), lastName.trim()).filter { it.isNotBlank() }.joinToString(" ")

    val hasMedicalNotes: Boolean
        get() = medicalNotes.isNotBlank()

    val primaryParent: ParentContact?
        get() = parents.firstOrNull { it.name.isNotBlank() || it.phone.isNotBlank() || it.email.isNotBlank() }

    companion object {
        const val TERMS_NOT_SENT = "not_sent"
        const val TERMS_WAITING = "waiting"
        const val TERMS_ACCEPTED = "accepted"
    }
}

@Keep
@IgnoreExtraProperties
data class Routine(
    @DocumentId val id: String = "",
    val userId: String = "",
    val kind: String = KIND_WARMUP,
    val name: String = "",
    val steps: String = "",
    val sampleData: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    companion object {
        const val KIND_WARMUP = "warmup"
        const val KIND_COOLDOWN = "cooldown"
    }
}

@Keep
@IgnoreExtraProperties
data class RoutineItem(
    val name: String = "",
    val amount: String = "",
    val unit: String = "",
)

@Keep
@IgnoreExtraProperties
data class SessionBlock(
    val id: String = "",
    val category: String = CATEGORY_SPRINTS,
    val label: String = "",
    val reps: Long = 1L,
    val value: String = "",
    val unit: String = UNIT_METERS,
    val recovery: String = RECOVERY_FULL,
    val timed: Boolean = false,
    val note: String = "",
) {
    companion object {
        const val CATEGORY_SPRINTS = "Sprints"
        const val CATEGORY_SHORT = "Short"
        const val CATEGORY_LONG = "Long"
        const val CATEGORY_BIKE = "Bike"
        const val CATEGORY_CUSTOM = "Custom"

        const val UNIT_METERS = "m"
        const val UNIT_KM = "km"
        const val UNIT_LOOPS = "loops"
        const val UNIT_MINUTES = "min"
        const val UNIT_LAPS = "laps"
        const val UNIT_REPS = "reps"

        const val RECOVERY_FULL = "Full"
        val RECOVERY_OPTIONS = listOf("Full", "30 s", "60 s", "90 s", "2 min", "Custom")
    }
}

@Keep
@IgnoreExtraProperties
data class SessionTemplate(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val type: String = TYPE_SPRINTS,
    val warmupId: String = "",
    val warmupItems: List<RoutineItem> = emptyList(),
    val mainSet: String = "",
    val blocks: List<SessionBlock> = emptyList(),
    val activityItems: List<RoutineItem> = emptyList(),
    val cooldownId: String = "",
    val cooldownItems: List<RoutineItem> = emptyList(),
    val loopLengthMeters: Long? = null,
    val distanceMeters: Long? = null,
    val durationMinutes: Long? = null,
    val notes: String = "",
    val sampleData: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    companion object {
        const val TYPE_LONG_DISTANCE = "Long distance"
        const val TYPE_SHORT_DISTANCE = "Short distance"
        const val TYPE_SPRINTS = "Sprints"
        const val TYPE_BIKE = "Bike"
        const val TYPE_OTHER = "Other"

        val DEFAULT_TYPES = listOf(
            TYPE_SPRINTS,
            TYPE_SHORT_DISTANCE,
            TYPE_LONG_DISTANCE,
            TYPE_BIKE,
            TYPE_OTHER,
        )
    }
}

@Keep
@IgnoreExtraProperties
data class TimedEffort(
    val childId: String = "",
    val distance: String = "",
    val timeDisplay: String = "",
    val timeMs: Long = 0L,
    val blockId: String = "",
    val effortLabel: String = "",
    val unit: String = "",
)

@Keep
@IgnoreExtraProperties
data class TrainingSession(
    @DocumentId val id: String = "",
    val userId: String = "",
    val dateIso: String = "",
    val timeText: String = "",
    val locationId: String = "",
    val squadIds: List<String> = emptyList(),
    val childIds: List<String> = emptyList(),
    val warmupId: String = "",
    val warmupText: String = "",
    val warmupItems: List<RoutineItem> = emptyList(),
    val type: String = SessionTemplate.TYPE_SPRINTS,
    val mainSet: String = "",
    val blocks: List<SessionBlock> = emptyList(),
    val activityItems: List<RoutineItem> = emptyList(),
    val loopLengthMeters: Long? = null,
    val distanceMeters: Long? = null,
    val distanceOverrideMeters: Long? = null,
    val durationMinutes: Long? = null,
    val cooldownId: String = "",
    val cooldownText: String = "",
    val cooldownItems: List<RoutineItem> = emptyList(),
    val groupNote: String = "",
    val childNotes: Map<String, String> = emptyMap(),
    val times: List<TimedEffort> = emptyList(),
    val sampleData: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class PlanDay(
    val dateIso: String = "",
    val timeText: String = "16:00",
    val locationId: String = "",
    val templateId: String = "",
    val summary: String = "",
    val notes: String = "",
    val completed: Boolean = false,
    // Optional copied workout contents stored inside the existing `days` list
    val type: String = "",
    val squadIds: List<String> = emptyList(),
    val childIds: List<String> = emptyList(),
    val warmupItems: List<RoutineItem> = emptyList(),
    val warmupText: String = "",
    val blocks: List<SessionBlock> = emptyList(),
    val mainSetText: String = "",
    val activityItems: List<RoutineItem> = emptyList(),
    val cooldownItems: List<RoutineItem> = emptyList(),
    val cooldownText: String = "",
    val loopLengthMeters: Long? = null,
    val distanceMeters: Long? = null,
    val distanceOverrideMeters: Long? = null,
    val durationMinutes: Long? = null,
)

@Keep
@IgnoreExtraProperties
data class TrainingPlan(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val startDateIso: String = "",
    val endDateIso: String = "",
    val squadIds: List<String> = emptyList(),
    val childIds: List<String> = emptyList(),
    val days: List<PlanDay> = emptyList(),
    val sampleData: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class RaceResult(
    @DocumentId val id: String = "",
    val userId: String = "",
    val childId: String = "",
    val event: String = "",
    val dateIso: String = "",
    val distance: String = "",
    val timeDisplay: String = "",
    val timeMs: Long? = null,
    val position: String = "",
    val notes: String = "",
    val sampleData: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class Payment(
    @DocumentId val id: String = "",
    val userId: String = "",
    val childIds: List<String> = emptyList(),
    val parentName: String = "",
    val amountKes: Long = 0L,
    val dateIso: String = "",
    val method: String = METHOD_MPESA,
    val mpesaCode: String = "",
    val note: String = "",
    val reversal: Boolean = false,
    val reversesPaymentId: String = "",
    val sampleData: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    companion object {
        const val METHOD_MPESA = "M-Pesa"
        const val METHOD_CASH = "Cash"
        const val METHOD_BANK = "Bank"
        val METHODS = listOf(METHOD_MPESA, METHOD_CASH, METHOD_BANK)
    }
}

@Keep
@IgnoreExtraProperties
data class TermsVersion(
    @DocumentId val id: String = "",
    val userId: String = "",
    val versionNumber: Long = 1L,
    val text: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class TermsAcceptance(
    @DocumentId val id: String = "",
    val userId: String = "",
    val childId: String = "",
    val parentName: String = "",
    val versionId: String = "",
    val versionNumber: Long = 1L,
    val acceptedAtIso: String = "",
    val nameShareAllowed: Boolean = false,
    val notes: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class MessageLog(
    @DocumentId val id: String = "",
    val userId: String = "",
    val dateIso: String = "",
    val timeText: String = "",
    val type: String = "",
    val recipients: String = "",
    val namesShown: Boolean = false,
    val channel: String = "",
    val preview: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)
