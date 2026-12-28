package com.example.data

import com.example.domain.CoachFormat
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.CollectionReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.UUID

class CoachRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
) {
    private fun requireUid(expectedUserId: String): String {
        val current = auth.currentUser?.uid
            ?: throw IllegalStateException("Please sign in with Google to save changes.")
        check(current == expectedUserId) { "Signed-in account changed." }
        return current
    }

    private fun userRoot(userId: String) = db.collection("users").document(userId)

    private fun col(userId: String, name: String): CollectionReference =
        userRoot(userId).collection(name)

    private fun newId(prefix: String): String =
        "${prefix}_${UUID.randomUUID().toString().replace("-", "").take(12)}"

    private fun <T : Any> observeList(
        userId: String,
        collectionName: String,
        clazz: Class<T>,
    ): Flow<List<T>> = col(userId, collectionName)
        .snapshots()
        .map { snapshot ->
            snapshot.toObjects(clazz, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        }
        .catch { error ->
            val fsError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (fsError == null && error is CancellationException) throw error
            if (auth.currentUser?.uid == userId) {
                handleFirestoreError(fsError ?: error, OperationType.LIST, "users/$userId/$collectionName")
            }
            throw error
        }

    fun observeProfile(userId: String): Flow<CoachProfile?> =
        col(userId, "profile").document("settings")
            .snapshots()
            .map { snap ->
                snap.toObject(CoachProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }
            .catch { error ->
                val fsError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (fsError == null && error is CancellationException) throw error
                if (auth.currentUser?.uid == userId) {
                    handleFirestoreError(fsError ?: error, OperationType.GET, "users/$userId/profile/settings")
                }
                throw error
            }

    fun observeSchools(userId: String) = observeList(userId, "schools", School::class.java)
    fun observeLocations(userId: String) = observeList(userId, "locations", TrainingLocation::class.java)
    fun observeSquads(userId: String) = observeList(userId, "squads", Squad::class.java)
    fun observeChildren(userId: String) = observeList(userId, "children", Child::class.java)
    fun observeRoutines(userId: String) = observeList(userId, "routines", Routine::class.java)
    fun observeTemplates(userId: String) = observeList(userId, "sessionTemplates", SessionTemplate::class.java)
    fun observeSessions(userId: String) = observeList(userId, "sessions", TrainingSession::class.java)
    fun observePlans(userId: String) = observeList(userId, "plans", TrainingPlan::class.java)
    fun observeResults(userId: String) = observeList(userId, "results", RaceResult::class.java)
    fun observePayments(userId: String) = observeList(userId, "payments", Payment::class.java)
    fun observeTermsVersions(userId: String) = observeList(userId, "termsVersions", TermsVersion::class.java)
    fun observeTermsAcceptances(userId: String) = observeList(userId, "termsAcceptances", TermsAcceptance::class.java)
    fun observeMessageLogs(userId: String) = observeList(userId, "messageLogs", MessageLog::class.java)

    private suspend fun writeCreate(
        userId: String,
        collectionName: String,
        docId: String,
        fields: Map<String, Any?>,
    ): Result<String> {
        val path = "users/$userId/$collectionName/$docId"
        return try {
            val uid = requireUid(userId)
            val payload = fields.filterValues { it != null }.toMutableMap().apply {
                put("userId", uid)
                put("createdAt", FieldValue.serverTimestamp())
                put("updatedAt", FieldValue.serverTimestamp())
            }
            col(uid, collectionName).document(docId).set(payload).await()
            Result.success(docId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    private suspend fun writeUpdate(
        userId: String,
        collectionName: String,
        docId: String,
        fields: Map<String, Any?>,
    ): Result<Unit> {
        val path = "users/$userId/$collectionName/$docId"
        return try {
            val uid = requireUid(userId)
            require(docId.isNotBlank()) { "Document ID cannot be blank" }
            val payload = fields.filterValues { it != null }.toMutableMap().apply {
                put("updatedAt", FieldValue.serverTimestamp())
            }
            col(uid, collectionName).document(docId).update(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun ensureInitializedAndSeeded(userId: String): Result<Unit> {
        return try {
            val uid = requireUid(userId)
            val profileRef = col(uid, "profile").document("settings")
            val snap = profileRef.get().await()
            if (!snap.exists()) {
                val termsId = "terms_v1"
                val profilePayload = mapOf(
                    "userId" to uid,
                    "coachName" to "RUN 360",
                    "feeModel" to CoachProfile.FEE_PER_SESSION,
                    "defaultFeeKes" to 1500L,
                    "siblingDiscountType" to CoachProfile.DISCOUNT_PERCENT,
                    "siblingDiscountValue" to 10L,
                    "termStartDate" to "2026-09-07",
                    "termEndDate" to "2026-12-04",
                    "activeTermsVersionId" to termsId,
                    "customSessionTypes" to emptyList<String>(),
                    "customWarmupItems" to emptyList<String>(),
                    "customCooldownItems" to emptyList<String>(),
                    "customActivityItems" to emptyList<String>(),
                    "testDataSeeded" to true,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                val termsPayload = mapOf(
                    "userId" to uid,
                    "versionNumber" to 1L,
                    "text" to SeedData.STARTER_TERMS_TEXT,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                val batch = db.batch()
                batch.set(profileRef, profilePayload)
                batch.set(col(uid, "termsVersions").document(termsId), termsPayload)
                addSeedEntriesToBatch(uid, batch)
                batch.commit().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "users/$userId/profile/settings")
            Result.failure(e)
        }
    }

    private fun addSeedEntriesToBatch(uid: String, batch: com.google.firebase.firestore.WriteBatch) {
        fun putAll(name: String, items: List<Pair<String, Map<String, Any>>>) {
            items.forEach { (id, fields) ->
                val data = fields.toMutableMap().apply {
                    put("userId", uid)
                    put("createdAt", FieldValue.serverTimestamp())
                    put("updatedAt", FieldValue.serverTimestamp())
                }
                batch.set(col(uid, name).document(id), data)
            }
        }
        putAll("schools", SeedData.schools())
        putAll("locations", SeedData.locations())
        putAll("squads", SeedData.squads())
        putAll("routines", SeedData.routines())
        putAll("sessionTemplates", SeedData.templates())
        putAll("children", SeedData.children())
        putAll("sessions", SeedData.sessions())
        putAll("plans", SeedData.plans())
        putAll("payments", SeedData.payments())
        putAll("results", SeedData.results())
    }

    suspend fun clearTestData(userId: String): Result<Unit> {
        return try {
            val uid = requireUid(userId)
            val collections = listOf(
                "schools", "locations", "squads", "routines", "sessionTemplates",
                "children", "sessions", "plans", "payments", "results",
            )
            val batch = db.batch()
            collections.forEach { name ->
                val docs = col(uid, name).whereEqualTo("sampleData", true).get().await()
                docs.documents.forEach { doc -> batch.delete(doc.reference) }
            }
            batch.update(
                col(uid, "profile").document("settings"),
                mapOf("testDataSeeded" to false, "updatedAt" to FieldValue.serverTimestamp()),
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "users/$userId")
            Result.failure(e)
        }
    }

    suspend fun reloadTestData(userId: String): Result<Unit> {
        return try {
            val uid = requireUid(userId)
            val batch = db.batch()
            addSeedEntriesToBatch(uid, batch)
            batch.update(
                col(uid, "profile").document("settings"),
                mapOf("testDataSeeded" to true, "updatedAt" to FieldValue.serverTimestamp()),
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "users/$userId")
            Result.failure(e)
        }
    }

    suspend fun updateProfile(userId: String, updates: Map<String, Any?>): Result<Unit> =
        writeUpdate(userId, "profile", "settings", updates)

    suspend fun saveSchool(userId: String, name: String): Result<String> =
        writeCreate(userId, "schools", newId("sch"), mapOf("name" to name.trim().take(100), "active" to true, "sampleData" to false))

    suspend fun saveLocation(
        userId: String,
        name: String,
        notes: String = "",
        loopLengthMeters: Long? = null,
    ): Result<String> {
        val fields = mutableMapOf<String, Any?>(
            "name" to name.trim().take(100),
            "notes" to notes.trim().take(300),
            "active" to true,
            "sampleData" to false,
        )
        if (loopLengthMeters != null && loopLengthMeters > 0L) {
            fields["loopLengthMeters"] = loopLengthMeters.coerceAtMost(50000L)
        }
        return writeCreate(userId, "locations", newId("loc"), fields)
    }

    suspend fun updateLocation(
        userId: String,
        locationId: String,
        name: String,
        notes: String,
        loopLengthMeters: Long?,
    ): Result<Unit> {
        val fields = mutableMapOf<String, Any?>(
            "name" to name.trim().take(100),
            "notes" to notes.trim().take(300),
        )
        if (loopLengthMeters != null && loopLengthMeters > 0L) {
            fields["loopLengthMeters"] = loopLengthMeters.coerceAtMost(50000L)
        } else {
            fields["loopLengthMeters"] = FieldValue.delete()
        }
        return writeUpdate(userId, "locations", locationId, fields)
    }

    suspend fun saveSquad(
        userId: String,
        squadId: String?,
        name: String,
        description: String,
        feeOverrideKes: Long?,
        feeOverrideModel: String?,
        active: Boolean = true,
    ): Result<String> {
        val fields = mutableMapOf<String, Any?>(
            "name" to name.trim().take(100),
            "description" to description.trim().take(300),
            "active" to active,
        )
        if (feeOverrideKes != null && feeOverrideKes >= 0L) {
            fields["feeOverrideKes"] = feeOverrideKes
            if (!feeOverrideModel.isNullOrBlank()) fields["feeOverrideModel"] = feeOverrideModel
        }
        return if (squadId.isNullOrBlank()) {
            fields["sampleData"] = false
            writeCreate(userId, "squads", newId("sqd"), fields)
        } else {
            writeUpdate(userId, "squads", squadId, fields).map { squadId }
        }
    }

    suspend fun saveChild(userId: String, child: Child): Result<String> {
        val parentsList = child.parents.take(2).map {
            mapOf(
                "name" to it.name.trim().take(100),
                "phone" to CoachFormat.normalizeKenyanPhone(it.phone).take(30),
                "email" to it.email.trim().take(120),
            )
        }
        val fields = mutableMapOf<String, Any?>(
            "firstName" to child.firstName.trim().take(80),
            "lastName" to child.lastName.trim().take(80),
            "schoolId" to child.schoolId,
            "dobIso" to child.dobIso.trim().take(20),
            "ageFallback" to child.ageFallback.coerceIn(0L, 30L),
            "squadIds" to child.squadIds.distinct().take(20),
            "parents" to parentsList,
            "medicalNotes" to child.medicalNotes.trim().take(500),
            "emergencyContactName" to child.emergencyContactName.trim().take(100),
            "emergencyContactPhone" to CoachFormat.normalizeKenyanPhone(child.emergencyContactPhone).take(30),
            "nameShareAllowed" to child.nameShareAllowed,
            "termsStatus" to child.termsStatus,
            "termsAcceptedAtIso" to child.termsAcceptedAtIso.take(40),
            "active" to child.active,
        )
        if (child.feeOverrideKes != null && child.feeOverrideKes >= 0L) {
            fields["feeOverrideKes"] = child.feeOverrideKes
            if (!child.feeOverrideModel.isNullOrBlank()) fields["feeOverrideModel"] = child.feeOverrideModel
        }
        return if (child.id.isBlank()) {
            fields["sampleData"] = false
            writeCreate(userId, "children", newId("chd"), fields)
        } else {
            writeUpdate(userId, "children", child.id, fields).map { child.id }
        }
    }

    suspend fun archiveChild(userId: String, childId: String, active: Boolean): Result<Unit> =
        writeUpdate(userId, "children", childId, mapOf("active" to active))

    suspend fun markTermsWaiting(userId: String, childId: String): Result<Unit> =
        writeUpdate(userId, "children", childId, mapOf("termsStatus" to Child.TERMS_WAITING))

    suspend fun recordTermsAcceptance(
        userId: String,
        childId: String,
        parentName: String,
        versionId: String,
        versionNumber: Long,
        nameShareAllowed: Boolean,
        notes: String,
    ): Result<Unit> {
        return try {
            val uid = requireUid(userId)
            val nowIso = CoachFormat.nowIsoTimestamp()
            val accId = newId("acc")
            val batch = db.batch()
            batch.set(
                col(uid, "termsAcceptances").document(accId),
                mapOf(
                    "userId" to uid,
                    "childId" to childId,
                    "parentName" to parentName.trim().take(120),
                    "versionId" to versionId,
                    "versionNumber" to versionNumber,
                    "acceptedAtIso" to nowIso,
                    "nameShareAllowed" to nameShareAllowed,
                    "notes" to notes.trim().take(300),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            )
            batch.update(
                col(uid, "children").document(childId),
                mapOf(
                    "termsStatus" to Child.TERMS_ACCEPTED,
                    "termsAcceptedAtIso" to nowIso,
                    "nameShareAllowed" to nameShareAllowed,
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "users/$userId/termsAcceptances")
            Result.failure(e)
        }
    }

    suspend fun createNewTermsVersion(userId: String, nextVersionNumber: Long, text: String): Result<String> {
        val versionId = "terms_v${nextVersionNumber}_${System.currentTimeMillis() % 10000}"
        return writeCreate(
            userId,
            "termsVersions",
            versionId,
            mapOf("versionNumber" to nextVersionNumber, "text" to text.trim().take(8000)),
        ).also { result ->
            if (result.isSuccess) {
                updateProfile(userId, mapOf("activeTermsVersionId" to versionId))
            }
        }
    }

    suspend fun saveRoutine(userId: String, kind: String, name: String, steps: String): Result<String> =
        writeCreate(
            userId,
            "routines",
            newId("rtn"),
            mapOf("kind" to kind, "name" to name.trim().take(120), "steps" to steps.trim().take(1000), "sampleData" to false),
        )

    private fun serializeRoutineItems(items: List<RoutineItem>): List<Map<String, Any>> =
        items.take(50).map {
            mapOf(
                "name" to it.name.trim().take(120),
                "amount" to it.amount.trim().take(20),
                "unit" to it.unit.trim().take(20),
            )
        }

    private fun serializeBlocks(blocks: List<SessionBlock>): List<Map<String, Any>> =
        blocks.take(50).map {
            mapOf(
                "id" to it.id.take(40),
                "category" to it.category.trim().take(30),
                "label" to it.label.trim().take(80),
                "reps" to it.reps.coerceIn(1L, 200L),
                "value" to it.value.trim().take(20),
                "unit" to it.unit.trim().take(20),
                "recovery" to it.recovery.trim().take(40),
                "timed" to it.timed,
                "note" to it.note.trim().take(200),
            )
        }

    suspend fun saveTemplate(userId: String, template: SessionTemplate): Result<String> {
        val fields = mutableMapOf<String, Any?>(
            "name" to template.name.trim().take(120),
            "type" to template.type.trim().take(60),
            "warmupId" to template.warmupId,
            "warmupItems" to serializeRoutineItems(template.warmupItems),
            "mainSet" to template.mainSet.trim().take(800),
            "blocks" to serializeBlocks(template.blocks),
            "activityItems" to serializeRoutineItems(template.activityItems),
            "cooldownId" to template.cooldownId,
            "cooldownItems" to serializeRoutineItems(template.cooldownItems),
            "distanceMeters" to template.distanceMeters,
            "durationMinutes" to template.durationMinutes,
            "notes" to template.notes.trim().take(500),
        )
        if (template.loopLengthMeters != null && template.loopLengthMeters > 0L) {
            fields["loopLengthMeters"] = template.loopLengthMeters.coerceAtMost(50000L)
        }
        return if (template.id.isBlank()) {
            fields["sampleData"] = false
            writeCreate(userId, "sessionTemplates", newId("tpl"), fields)
        } else {
            fields["sampleData"] = template.sampleData
            writeUpdate(userId, "sessionTemplates", template.id, fields).map { template.id }
        }
    }

    suspend fun deleteTemplate(userId: String, templateId: String): Result<Unit> {
        return try {
            col(userId, "sessionTemplates").document(templateId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "users/$userId/sessionTemplates/$templateId")
            Result.failure(e)
        }
    }

    suspend fun saveSession(userId: String, session: TrainingSession): Result<String> {
        val timesList = session.times.take(400).map {
            mapOf(
                "childId" to it.childId,
                "distance" to it.distance.trim().take(40),
                "timeDisplay" to it.timeDisplay.trim().take(30),
                "timeMs" to it.timeMs,
                "blockId" to it.blockId.take(40),
                "effortLabel" to it.effortLabel.trim().take(60),
                "unit" to it.unit.trim().take(20),
            )
        }
        val fields = mutableMapOf<String, Any?>(
            "dateIso" to session.dateIso.ifBlank { CoachFormat.todayIso() },
            "timeText" to session.timeText.take(20),
            "locationId" to session.locationId.take(128),
            "squadIds" to session.squadIds.distinct().take(20),
            "childIds" to session.childIds.distinct().take(200),
            "warmupId" to session.warmupId.take(128),
            "warmupText" to session.warmupText.trim().take(1000),
            "warmupItems" to serializeRoutineItems(session.warmupItems),
            "type" to session.type.ifBlank { SessionTemplate.TYPE_OTHER }.take(60),
            "mainSet" to session.mainSet.trim().ifBlank { "Training session" }.take(1500),
            "blocks" to serializeBlocks(session.blocks),
            "activityItems" to serializeRoutineItems(session.activityItems),
            "distanceMeters" to session.distanceMeters,
            "durationMinutes" to session.durationMinutes,
            "cooldownId" to session.cooldownId.take(128),
            "cooldownText" to session.cooldownText.trim().take(1000),
            "cooldownItems" to serializeRoutineItems(session.cooldownItems),
            "groupNote" to session.groupNote.trim().take(1000),
            "childNotes" to session.childNotes.filterValues { it.isNotBlank() },
            "times" to timesList,
        )
        if (session.loopLengthMeters != null && session.loopLengthMeters > 0L) {
            fields["loopLengthMeters"] = session.loopLengthMeters.coerceAtMost(50000L)
        }
        if (session.distanceOverrideMeters != null && session.distanceOverrideMeters > 0L) {
            fields["distanceOverrideMeters"] = session.distanceOverrideMeters.coerceAtMost(200000L)
        }
        return if (session.id.isBlank()) {
            fields["sampleData"] = false
            writeCreate(userId, "sessions", newId("ses"), fields)
        } else {
            writeUpdate(userId, "sessions", session.id, fields).map { session.id }
        }
    }

    suspend fun savePlan(userId: String, plan: TrainingPlan): Result<String> {
        val daysList = plan.days.take(31).map { day ->
            val m = mutableMapOf<String, Any>(
                "dateIso" to day.dateIso,
                "timeText" to day.timeText,
                "locationId" to day.locationId,
                "templateId" to day.templateId,
                "summary" to day.summary.trim().take(160),
                "notes" to day.notes.trim().take(300),
                "completed" to day.completed,
            )
            if (day.type.isNotBlank()) m["type"] = day.type.trim().take(60)
            if (day.squadIds.isNotEmpty()) m["squadIds"] = day.squadIds.distinct().take(20)
            if (day.childIds.isNotEmpty()) m["childIds"] = day.childIds.distinct().take(200)
            if (day.warmupItems.isNotEmpty()) m["warmupItems"] = serializeRoutineItems(day.warmupItems)
            if (day.warmupText.isNotBlank()) m["warmupText"] = day.warmupText.trim().take(1000)
            if (day.blocks.isNotEmpty()) m["blocks"] = serializeBlocks(day.blocks)
            if (day.mainSetText.isNotBlank()) m["mainSetText"] = day.mainSetText.trim().take(1500)
            if (day.activityItems.isNotEmpty()) m["activityItems"] = serializeRoutineItems(day.activityItems)
            if (day.cooldownItems.isNotEmpty()) m["cooldownItems"] = serializeRoutineItems(day.cooldownItems)
            if (day.cooldownText.isNotBlank()) m["cooldownText"] = day.cooldownText.trim().take(1000)
            day.loopLengthMeters?.takeIf { it > 0L }?.let { m["loopLengthMeters"] = it.coerceAtMost(50000L) }
            day.distanceMeters?.takeIf { it > 0L }?.let { m["distanceMeters"] = it.coerceAtMost(200000L) }
            day.distanceOverrideMeters?.takeIf { it > 0L }?.let { m["distanceOverrideMeters"] = it.coerceAtMost(200000L) }
            day.durationMinutes?.takeIf { it > 0L }?.let { m["durationMinutes"] = it.coerceAtMost(600L) }
            m
        }
        val fields = mutableMapOf<String, Any?>(
            "title" to plan.title.trim().take(120),
            "startDateIso" to plan.startDateIso.ifBlank { CoachFormat.todayIso() },
            "endDateIso" to plan.endDateIso,
            "squadIds" to plan.squadIds.distinct().take(20),
            "childIds" to plan.childIds.distinct().take(200),
            "days" to daysList,
        )
        return if (plan.id.isBlank()) {
            fields["sampleData"] = false
            writeCreate(userId, "plans", newId("pln"), fields)
        } else {
            fields["sampleData"] = plan.sampleData
            writeUpdate(userId, "plans", plan.id, fields).map { plan.id }
        }
    }

    suspend fun deletePlan(userId: String, planId: String): Result<Unit> {
        return try {
            col(userId, "plans").document(planId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "users/$userId/plans/$planId")
            Result.failure(e)
        }
    }

    suspend fun markPlanDayCompleted(userId: String, plan: TrainingPlan, dayIndex: Int): Result<Unit> {
        val updatedDays = plan.days.mapIndexed { idx, d -> if (idx == dayIndex) d.copy(completed = true) else d }
        return savePlan(userId, plan.copy(days = updatedDays)).map { }
    }

    suspend fun saveResult(userId: String, result: RaceResult): Result<String> {
        val fields = mapOf<String, Any?>(
            "childId" to result.childId,
            "event" to result.event.trim().take(160),
            "dateIso" to result.dateIso.ifBlank { CoachFormat.todayIso() },
            "distance" to result.distance.trim().take(40),
            "timeDisplay" to result.timeDisplay.trim().take(30),
            "timeMs" to result.timeMs,
            "position" to result.position.trim().take(40),
            "notes" to result.notes.trim().take(300),
            "sampleData" to false,
        )
        return writeCreate(userId, "results", newId("res"), fields)
    }

    suspend fun recordPayment(userId: String, payment: Payment): Result<String> {
        val fields = mapOf<String, Any?>(
            "childIds" to payment.childIds.distinct().take(20),
            "parentName" to payment.parentName.trim().take(120),
            "amountKes" to payment.amountKes,
            "dateIso" to payment.dateIso.ifBlank { CoachFormat.todayIso() },
            "method" to payment.method,
            "mpesaCode" to payment.mpesaCode.trim().uppercase().take(40),
            "note" to payment.note.trim().take(300),
            "reversal" to payment.reversal,
            "reversesPaymentId" to payment.reversesPaymentId,
            "sampleData" to false,
        )
        return writeCreate(userId, "payments", newId("pay"), fields)
    }

    suspend fun logMessage(
        userId: String,
        type: String,
        recipients: String,
        namesShown: Boolean,
        channel: String,
        preview: String,
    ): Result<String> = writeCreate(
        userId,
        "messageLogs",
        newId("msg"),
        mapOf(
            "dateIso" to CoachFormat.todayIso(),
            "timeText" to CoachFormat.nowTimeText(),
            "type" to type.take(60),
            "recipients" to recipients.take(300),
            "namesShown" to namesShown,
            "channel" to channel.take(40),
            "preview" to preview.take(500),
        ),
    )
}
