package com.example.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.Child
import com.example.data.CoachProfile
import com.example.data.CoachRepository
import com.example.data.MessageLog
import com.example.data.Payment
import com.example.data.RaceResult
import com.example.data.Routine
import com.example.data.School
import com.example.data.SessionTemplate
import com.example.data.Squad
import com.example.data.TermsAcceptance
import com.example.data.TermsVersion
import com.example.data.TrainingLocation
import com.example.data.TrainingPlan
import com.example.data.TrainingSession
import com.example.domain.ChildBalance
import com.example.domain.CoachFormat
import com.example.domain.FeeCalculator
import com.example.domain.MessageComposer
import com.example.domain.ParentBalanceRow
import com.example.domain.SessionBuilder
import com.example.domain.SessionDraftState
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class CoachDataState(
    val isLoading: Boolean = true,
    val errorMessage: String? = null,
    val profile: CoachProfile = CoachProfile(),
    val schools: List<School> = emptyList(),
    val locations: List<TrainingLocation> = emptyList(),
    val squads: List<Squad> = emptyList(),
    val children: List<Child> = emptyList(),
    val routines: List<Routine> = emptyList(),
    val templates: List<SessionTemplate> = emptyList(),
    val sessions: List<TrainingSession> = emptyList(),
    val plans: List<TrainingPlan> = emptyList(),
    val results: List<RaceResult> = emptyList(),
    val payments: List<Payment> = emptyList(),
    val termsVersions: List<TermsVersion> = emptyList(),
    val termsAcceptances: List<TermsAcceptance> = emptyList(),
    val messageLogs: List<MessageLog> = emptyList(),
) {
    val activeChildren: List<Child> get() = children.filter { it.active }.sortedBy { it.firstName.lowercase() }
    val activeSchools: List<School> get() = schools.filter { it.active }.sortedBy { it.name.lowercase() }
    val activeLocations: List<TrainingLocation> get() = locations.filter { it.active }.sortedBy { it.name.lowercase() }
    val activeSquads: List<Squad> get() = squads.filter { it.active }.sortedBy { it.name.lowercase() }
    val warmups: List<Routine> get() = routines.filter { it.kind == Routine.KIND_WARMUP }.sortedBy { it.name.lowercase() }
    val cooldowns: List<Routine> get() = routines.filter { it.kind == Routine.KIND_COOLDOWN }.sortedBy { it.name.lowercase() }
    val schoolsById: Map<String, String> get() = schools.associate { it.id to it.name }
    val locationsById: Map<String, TrainingLocation> get() = locations.associateBy { it.id }
    val squadsById: Map<String, Squad> get() = squads.associateBy { it.id }
    val childrenById: Map<String, Child> get() = children.associateBy { it.id }
    val templatesById: Map<String, SessionTemplate> get() = templates.associateBy { it.id }
    val warmupsById: Map<String, Routine> get() = warmups.associateBy { it.id }
    val cooldownsById: Map<String, Routine> get() = cooldowns.associateBy { it.id }
    val allSessionTypes: List<String> get() = (SessionTemplate.DEFAULT_TYPES + profile.customSessionTypes).distinct()
    val allWarmupItems: List<String> get() = (SessionBuilder.DEFAULT_WARMUP_ITEMS + profile.customWarmupItems).distinct()
    val allCooldownItems: List<String> get() = (SessionBuilder.DEFAULT_COOLDOWN_ITEMS + profile.customCooldownItems).distinct()
    val allActivityItems: List<String> get() = (SessionBuilder.DEFAULT_ACTIVITY_ITEMS + profile.customActivityItems).distinct()
    val currentTermsVersion: TermsVersion?
        get() = termsVersions.firstOrNull { it.id == profile.activeTermsVersionId }
            ?: termsVersions.maxByOrNull { it.versionNumber }

    val childBalances: List<ChildBalance>
        get() = FeeCalculator.calculateChildBalances(children, squads, sessions, payments, profile)

    val parentBalances: List<ParentBalanceRow>
        get() = FeeCalculator.groupByParent(childBalances)

    val todayPlannedSession: Pair<TrainingPlan, Pair<Int, com.example.data.PlanDay>>?
        get() {
            val today = CoachFormat.todayIso()
            plans.forEach { plan ->
                plan.days.forEachIndexed { idx, day ->
                    if (day.dateIso == today && !day.completed) return plan to (idx to day)
                }
            }
            return null
        }

    fun nextPlannedSessionText(afterDateIso: String = CoachFormat.todayIso()): String {
        val nextDay = plans
            .flatMap { it.days }
            .filter { !it.completed && it.dateIso > afterDateIso }
            .minByOrNull { it.dateIso }
            ?: plans.flatMap { it.days }.filter { !it.completed && it.dateIso >= CoachFormat.todayIso() }.minByOrNull { it.dateIso }
            ?: return ""
        val date = CoachFormat.formatDateIso(nextDay.dateIso)
        val time = CoachFormat.formatTime12(nextDay.timeText)
        val place = locationsById[nextDay.locationId]?.name.orEmpty()
        val summary = nextDay.summary.ifBlank { templatesById[nextDay.templateId]?.name.orEmpty() }
        return listOfNotNull(
            listOf(date, time).filter { it.isNotBlank() }.joinToString(" ").ifBlank { null },
            place.ifBlank { null },
            summary.ifBlank { null },
        ).joinToString(" · ")
    }
}

data class MessageDraftRequest(
    val type: String = MessageComposer.TYPE_SESSION_UPDATE,
    val sessionId: String? = null,
    val planId: String? = null,
    val childId: String? = null,
    val parentPhone: String = "",
    val parentEmail: String = "",
    val recipientLabel: String = "Parents group",
    val prefilledText: String? = null,
)

data class SessionPrefill(
    val dateIso: String = CoachFormat.todayIso(),
    val timeText: String = CoachFormat.nowTimeText(),
    val locationId: String = "",
    val squadIds: List<String> = emptyList(),
    val childIds: List<String> = emptyList(),
    val templateId: String = "",
    val sourcePlanId: String = "",
    val sourcePlanDayIndex: Int = -1,
    val resolvedPlanDay: com.example.data.PlanDay? = null,
)

data class SnackNotice(
    val message: String,
    val undoLabel: String? = null,
    val onUndo: (() -> Unit)? = null,
)

class CoachViewModel(
    private val repository: CoachRepository,
    val currentUserId: String,
) : ViewModel() {

    private val _notices = MutableSharedFlow<SnackNotice>(extraBufferCapacity = 8)
    val notices = _notices.asSharedFlow()

    private val _pendingMessage = MutableStateFlow<MessageDraftRequest?>(null)
    val pendingMessage = _pendingMessage.asStateFlow()

    private val _pendingSessionPrefill = MutableStateFlow<SessionPrefill?>(null)
    val pendingSessionPrefill = _pendingSessionPrefill.asStateFlow()

    private val _sessionDraft = MutableStateFlow(SessionDraftState())
    val sessionDraft = _sessionDraft.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy = _isBusy.asStateFlow()

    init {
        viewModelScope.launch {
            repository.ensureInitializedAndSeeded(currentUserId).onFailure { err ->
                Log.w(TAG, "Init seed warning", err)
                emitNotice("Offline mode — changes will sync when signal returns.")
            }
        }
    }

    private fun <T> Flow<List<T>>.safeList(label: String): Flow<List<T>> =
        catch { error ->
            val fsError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (fsError == null && error is CancellationException) throw error
            Log.w(TAG, "Error observing $label", fsError ?: error)
            emit(emptyList())
        }

    private val coreGroupA = combine(
        repository.observeProfile(currentUserId).catch { error ->
            val fsError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (fsError == null && error is CancellationException) throw error
            Log.w(TAG, "Error observing profile", fsError ?: error)
            emit(null)
        },
        repository.observeSchools(currentUserId).safeList("schools"),
        repository.observeLocations(currentUserId).safeList("locations"),
        repository.observeSquads(currentUserId).safeList("squads"),
        repository.observeChildren(currentUserId).safeList("children"),
    ) { profile, schools, locations, squads, children ->
        CoreA(profile, schools, locations, squads, children)
    }

    private val coreGroupB = combine(
        repository.observeRoutines(currentUserId).safeList("routines"),
        repository.observeTemplates(currentUserId).safeList("templates"),
        repository.observeSessions(currentUserId).safeList("sessions"),
        repository.observePlans(currentUserId).safeList("plans"),
        repository.observeResults(currentUserId).safeList("results"),
    ) { routines, templates, sessions, plans, results ->
        CoreB(routines, templates, sessions, plans, results)
    }

    private val coreGroupC = combine(
        repository.observePayments(currentUserId).safeList("payments"),
        repository.observeTermsVersions(currentUserId).safeList("termsVersions"),
        repository.observeTermsAcceptances(currentUserId).safeList("termsAcceptances"),
        repository.observeMessageLogs(currentUserId).safeList("messageLogs"),
    ) { payments, termsVersions, termsAcceptances, messageLogs ->
        CoreC(payments, termsVersions, termsAcceptances, messageLogs)
    }

    val state: StateFlow<CoachDataState> = combine(coreGroupA, coreGroupB, coreGroupC) { a, b, c ->
        CoachDataState(
            isLoading = false,
            profile = a.profile ?: CoachProfile(userId = currentUserId),
            schools = a.schools,
            locations = a.locations,
            squads = a.squads,
            children = a.children,
            routines = b.routines,
            templates = b.templates,
            sessions = b.sessions.sortedWith(compareByDescending<TrainingSession> { it.dateIso }.thenByDescending { it.timeText }),
            plans = b.plans.sortedByDescending { it.startDateIso },
            results = b.results.sortedByDescending { it.dateIso },
            payments = c.payments.sortedByDescending { it.dateIso },
            termsVersions = c.termsVersions.sortedByDescending { it.versionNumber },
            termsAcceptances = c.termsAcceptances.sortedByDescending { it.acceptedAtIso },
            messageLogs = c.messageLogs.sortedWith(compareByDescending<MessageLog> { it.dateIso }.thenByDescending { it.timeText }),
        )
    }.catch { error ->
        val fsError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (fsError == null && error is CancellationException) throw error
        emit(CoachDataState(isLoading = false, errorMessage = (fsError ?: error).localizedMessage ?: "Could not load data"))
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = CoachDataState(isLoading = true),
    )

    private fun emitNotice(message: String, undoLabel: String? = null, onUndo: (() -> Unit)? = null) {
        _notices.tryEmit(SnackNotice(message, undoLabel, onUndo))
    }

    fun requestMessageDraft(request: MessageDraftRequest) {
        _pendingMessage.value = request
    }

    fun consumeMessageDraft(): MessageDraftRequest? {
        val current = _pendingMessage.value
        _pendingMessage.value = null
        return current
    }

    fun requestSessionPrefill(prefill: SessionPrefill) {
        _pendingSessionPrefill.value = prefill
    }

    fun consumeSessionPrefill(): SessionPrefill? {
        val current = _pendingSessionPrefill.value
        _pendingSessionPrefill.value = null
        return current
    }

    fun updateSessionDraft(transform: (SessionDraftState) -> SessionDraftState) {
        _sessionDraft.value = transform(_sessionDraft.value)
    }

    fun resetSessionDraft(defaultLocationId: String = "", defaultLoopMeters: String = "") {
        _sessionDraft.value = SessionDraftState(
            initialized = true,
            dateIso = CoachFormat.todayIso(),
            timeText = CoachFormat.nowTimeText(),
            locationId = defaultLocationId,
            loopLengthMetersText = defaultLoopMeters,
        )
    }

    private fun runMutation(
        successMsg: String? = null,
        errorPrefix: String = "Could not save",
        block: suspend () -> Result<*>,
        onSuccess: (() -> Unit)? = null,
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = block()
            _isBusy.value = false
            result.onSuccess {
                if (!successMsg.isNullOrBlank()) emitNotice(successMsg)
                onSuccess?.invoke()
            }.onFailure { err ->
                emitNotice("$errorPrefix: ${err.localizedMessage ?: "Please try again"}")
            }
        }
    }

    fun saveSchool(name: String, onSaved: (String) -> Unit = {}) {
        if (name.isBlank()) return
        viewModelScope.launch {
            repository.saveSchool(currentUserId, name).onSuccess { id ->
                emitNotice("Added school: $name")
                onSaved(id)
            }.onFailure { emitNotice("Could not add school.") }
        }
    }

    fun saveLocation(
        name: String,
        notes: String = "",
        loopLengthMeters: Long? = null,
        onSaved: (String) -> Unit = {},
    ) {
        if (name.isBlank()) return
        viewModelScope.launch {
            repository.saveLocation(currentUserId, name, notes, loopLengthMeters).onSuccess { id ->
                emitNotice("Added location: $name")
                onSaved(id)
            }.onFailure { emitNotice("Could not add location.") }
        }
    }

    fun updateLocation(
        locationId: String,
        name: String,
        notes: String,
        loopLengthMeters: Long?,
        onSaved: () -> Unit = {},
    ) {
        if (locationId.isBlank() || name.isBlank()) return
        runMutation(
            successMsg = "Location updated",
            block = { repository.updateLocation(currentUserId, locationId, name, notes, loopLengthMeters) },
            onSuccess = onSaved,
        )
    }

    fun addCustomWarmupItem(item: String) {
        val clean = item.trim()
        if (clean.isBlank()) return
        val next = (state.value.profile.customWarmupItems + clean).distinct().take(60)
        updateProfile(mapOf("customWarmupItems" to next), successMsg = "Added \"$clean\" to warm-up")
    }

    fun removeCustomWarmupItem(item: String) {
        val next = state.value.profile.customWarmupItems.filterNot { it.equals(item, ignoreCase = true) }
        updateProfile(mapOf("customWarmupItems" to next), successMsg = "Removed \"$item\"")
    }

    fun addCustomCooldownItem(item: String) {
        val clean = item.trim()
        if (clean.isBlank()) return
        val next = (state.value.profile.customCooldownItems + clean).distinct().take(60)
        updateProfile(mapOf("customCooldownItems" to next), successMsg = "Added \"$clean\" to cool-down")
    }

    fun removeCustomCooldownItem(item: String) {
        val next = state.value.profile.customCooldownItems.filterNot { it.equals(item, ignoreCase = true) }
        updateProfile(mapOf("customCooldownItems" to next), successMsg = "Removed \"$item\"")
    }

    fun addCustomActivityItem(item: String) {
        val clean = item.trim()
        if (clean.isBlank()) return
        val next = (state.value.profile.customActivityItems + clean).distinct().take(60)
        updateProfile(mapOf("customActivityItems" to next), successMsg = "Added \"$clean\" to activities")
    }

    fun removeCustomActivityItem(item: String) {
        val next = state.value.profile.customActivityItems.filterNot { it.equals(item, ignoreCase = true) }
        updateProfile(mapOf("customActivityItems" to next), successMsg = "Removed \"$item\"")
    }

    fun saveSquad(
        squadId: String?,
        name: String,
        description: String,
        feeOverrideKes: Long?,
        feeOverrideModel: String?,
        active: Boolean = true,
        onSaved: () -> Unit = {},
    ) {
        runMutation(
            successMsg = if (squadId.isNullOrBlank()) "Squad created" else "Squad updated",
            block = { repository.saveSquad(currentUserId, squadId, name, description, feeOverrideKes, feeOverrideModel, active) },
            onSuccess = onSaved,
        )
    }

    fun saveChild(child: Child, onSaved: (String) -> Unit = {}) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.saveChild(currentUserId, child).onSuccess { id ->
                _isBusy.value = false
                emitNotice("${child.firstName} saved")
                onSaved(id)
            }.onFailure { err ->
                _isBusy.value = false
                emitNotice("Could not save athlete: ${err.localizedMessage ?: "Try again"}")
            }
        }
    }

    fun archiveChildWithUndo(child: Child) {
        viewModelScope.launch {
            repository.archiveChild(currentUserId, child.id, false).onSuccess {
                emitNotice(
                    message = "${child.firstName} archived (history kept)",
                    undoLabel = "Undo",
                    onUndo = {
                        viewModelScope.launch {
                            repository.archiveChild(currentUserId, child.id, true)
                        }
                    },
                )
            }.onFailure { emitNotice("Could not archive athlete.") }
        }
    }

    fun restoreChild(child: Child) {
        runMutation(
            successMsg = "${child.firstName} restored",
            block = { repository.archiveChild(currentUserId, child.id, true) },
        )
    }

    fun markTermsWaiting(childId: String) {
        viewModelScope.launch { repository.markTermsWaiting(currentUserId, childId) }
    }

    fun recordTermsAcceptance(
        childId: String,
        parentName: String,
        nameShareAllowed: Boolean,
        notes: String,
        onDone: () -> Unit = {},
    ) {
        val version = state.value.currentTermsVersion
        val versionId = version?.id ?: "terms_v1"
        val versionNum = version?.versionNumber ?: 1L
        runMutation(
            successMsg = "Consent recorded",
            block = {
                repository.recordTermsAcceptance(
                    currentUserId, childId, parentName, versionId, versionNum, nameShareAllowed, notes
                )
            },
            onSuccess = onDone,
        )
    }

    fun saveNewTermsVersion(text: String) {
        val nextNum = (state.value.termsVersions.maxOfOrNull { it.versionNumber } ?: 0L) + 1L
        runMutation(
            successMsg = "Saved terms version $nextNum",
            block = { repository.createNewTermsVersion(currentUserId, nextNum, text) },
        )
    }

    fun saveRoutine(kind: String, name: String, steps: String, onSaved: (String) -> Unit = {}) {
        viewModelScope.launch {
            repository.saveRoutine(currentUserId, kind, name, steps).onSuccess { id ->
                emitNotice("Saved $name")
                onSaved(id)
            }.onFailure { emitNotice("Could not save routine.") }
        }
    }

    fun saveTemplate(template: SessionTemplate, onSaved: () -> Unit = {}) {
        val msg = if (template.id.isBlank()) "Saved standard plan: ${template.name}" else "Updated standard plan: ${template.name}"
        runMutation(
            successMsg = msg,
            block = { repository.saveTemplate(currentUserId, template) },
            onSuccess = onSaved,
        )
    }

    fun deleteTemplate(template: SessionTemplate, onDeleted: () -> Unit = {}) {
        runMutation(
            successMsg = "Removed \"${template.name}\"",
            errorPrefix = "Could not delete",
            block = { repository.deleteTemplate(currentUserId, template.id) },
            onSuccess = onDeleted,
        )
    }

    fun saveSession(
        session: TrainingSession,
        sourcePlanId: String = "",
        sourcePlanDayIndex: Int = -1,
        onSaved: (String) -> Unit = {},
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.saveSession(currentUserId, session).onSuccess { id ->
                // Save each non-blank timed effort to the child's results history
                val isNew = session.id.isBlank()
                if (isNew) {
                    val locName = state.value.locationsById[session.locationId]?.name.orEmpty()
                    session.times
                        .filter { it.childId.isNotBlank() && it.timeDisplay.isNotBlank() && it.timeMs > 0L }
                        .forEach { effort ->
                            val label = effort.effortLabel.ifBlank { effort.distance }.ifBlank { "Timed effort" }
                            val eventName = if (locName.isNotBlank()) "Training: $label ($locName)" else "Training: $label"
                            repository.saveResult(
                                currentUserId,
                                RaceResult(
                                    childId = effort.childId,
                                    event = eventName,
                                    dateIso = session.dateIso.ifBlank { CoachFormat.todayIso() },
                                    distance = effort.distance.ifBlank { label },
                                    timeDisplay = effort.timeDisplay,
                                    timeMs = effort.timeMs,
                                    notes = session.type,
                                ),
                            )
                        }
                }
                if (sourcePlanId.isNotBlank() && sourcePlanDayIndex >= 0) {
                    val plan = state.value.plans.firstOrNull { it.id == sourcePlanId }
                    if (plan != null) {
                        repository.markPlanDayCompleted(currentUserId, plan, sourcePlanDayIndex)
                    }
                }
                _sessionDraft.value = SessionDraftState()
                _isBusy.value = false
                emitNotice("Session saved")
                onSaved(id)
            }.onFailure { err ->
                _isBusy.value = false
                emitNotice("Could not save session: ${err.localizedMessage ?: "Try again"}")
            }
        }
    }

    fun savePlan(plan: TrainingPlan, successMsg: String = "Plan saved", onSaved: () -> Unit = {}) {
        runMutation(
            successMsg = successMsg,
            block = { repository.savePlan(currentUserId, plan) },
            onSuccess = onSaved,
        )
    }

    fun deletePlanDay(plan: TrainingPlan, dayIndex: Int, onDone: () -> Unit = {}) {
        val remaining = plan.days.filterIndexed { idx, _ -> idx != dayIndex }
        if (remaining.isEmpty()) {
            runMutation(
                successMsg = "Plan removed",
                errorPrefix = "Could not remove plan",
                block = { repository.deletePlan(currentUserId, plan.id) },
                onSuccess = onDone,
            )
        } else {
            val updated = plan.copy(
                days = remaining,
                startDateIso = remaining.minOf { it.dateIso },
                endDateIso = remaining.maxOf { it.dateIso },
            )
            runMutation(
                successMsg = "Removed day from plan",
                block = { repository.savePlan(currentUserId, updated) },
                onSuccess = onDone,
            )
        }
    }

    fun saveResult(result: RaceResult, onSaved: () -> Unit = {}) {
        runMutation(
            successMsg = "Result saved",
            block = { repository.saveResult(currentUserId, result) },
            onSuccess = onSaved,
        )
    }

    fun recordPayment(payment: Payment, onSaved: () -> Unit = {}) {
        runMutation(
            successMsg = if (payment.reversal) "Reversing entry saved" else "Payment saved",
            block = { repository.recordPayment(currentUserId, payment) },
            onSuccess = onSaved,
        )
    }

    fun reversePayment(original: Payment) {
        val reversal = Payment(
            childIds = original.childIds,
            parentName = original.parentName,
            amountKes = -kotlin.math.abs(original.amountKes),
            dateIso = CoachFormat.todayIso(),
            method = original.method,
            mpesaCode = original.mpesaCode,
            note = "Reversal of entry from ${CoachFormat.formatDateIso(original.dateIso)}",
            reversal = true,
            reversesPaymentId = original.id,
        )
        recordPayment(reversal)
    }

    fun logMessage(type: String, recipients: String, namesShown: Boolean, channel: String, preview: String) {
        viewModelScope.launch {
            repository.logMessage(currentUserId, type, recipients, namesShown, channel, preview)
        }
    }

    fun updateProfile(updates: Map<String, Any?>, successMsg: String = "Settings saved") {
        runMutation(
            successMsg = successMsg,
            block = { repository.updateProfile(currentUserId, updates) },
        )
    }

    fun clearTestData() {
        runMutation(
            successMsg = "Test data cleared",
            block = { repository.clearTestData(currentUserId) },
        )
    }

    fun reloadTestData() {
        runMutation(
            successMsg = "Test data reloaded",
            block = { repository.reloadTestData(currentUserId) },
        )
    }

    private data class CoreA(
        val profile: CoachProfile?,
        val schools: List<School>,
        val locations: List<TrainingLocation>,
        val squads: List<Squad>,
        val children: List<Child>,
    )

    private data class CoreB(
        val routines: List<Routine>,
        val templates: List<SessionTemplate>,
        val sessions: List<TrainingSession>,
        val plans: List<TrainingPlan>,
        val results: List<RaceResult>,
    )

    private data class CoreC(
        val payments: List<Payment>,
        val termsVersions: List<TermsVersion>,
        val termsAcceptances: List<TermsAcceptance>,
        val messageLogs: List<MessageLog>,
    )

    private companion object {
        const val TAG = "CoachViewModel"
    }
}
