package com.example.data

import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot.ServerTimestampBehavior
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class OpsRepository(private val db: FirebaseFirestore) {

    private val auth get() = Firebase.auth

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("Please sign in with Google before accessing cloud records.")

    private fun requireMatchingUid(expectedUid: String): String {
        val uid = requireUserId()
        check(uid == expectedUid) { "Signed-in account changed; refusing cross-user write." }
        return uid
    }

    private fun <T> observeQuery(
        path: String,
        expectedUid: String,
        query: Query,
        mapper: (com.google.firebase.firestore.QuerySnapshot) -> List<T>
    ): Flow<List<T>> = flow {
        requireMatchingUid(expectedUid)
        emitAll(
            query.snapshots()
                .map(mapper)
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == expectedUid) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    // --- User Profile & Team Roster ---

    fun observeMyProfile(uid: String): Flow<UserProfile?> = flow {
        requireMatchingUid(uid)
        val docRef = db.collection(COL_USERS).document(uid)
        emitAll(
            docRef.snapshots()
                .map { snap -> snap.toObject(UserProfile::class.java, ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.GET, docRef.path)
                    }
                    throw error
                }
        )
    }

    fun observeTeamRoster(uid: String, isSupervisor: Boolean): Flow<List<UserProfile>> {
        if (!isSupervisor) return flow { emit(emptyList()) }
        return observeQuery(
            path = COL_USERS,
            expectedUid = uid,
            query = db.collection(COL_USERS)
        ) { snap ->
            snap.toObjects(UserProfile::class.java, ServerTimestampBehavior.ESTIMATE)
                .sortedBy { it.displayName.lowercase() }
        }
    }

    suspend fun ensureUserProfile(
        uid: String,
        displayName: String,
        email: String
    ): Result<Unit> {
        val docPath = "$COL_USERS/$uid"
        return try {
            requireMatchingUid(uid)
            val docRef = db.collection(COL_USERS).document(uid)
            val existingSnap = docRef.get().await()
            if (!existingSnap.exists()) {
                val safeName = displayName.trim().ifBlank { email.substringBefore("@") }
                    .take(80).padEnd(2, '_')
                val safeEmail = email.trim().ifBlank { "$uid@local.invalid" }.take(160)
                val payload = mapOf<String, Any?>(
                    "userId" to uid,
                    "displayName" to safeName,
                    "email" to safeEmail,
                    "role" to "OPERATOR",
                    "assignedZone" to ZoneOption.PLANT_10KM.code,
                    "shiftPreference" to ShiftOption.SHIFT_A.code,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ).filterValues { it != null }
                docRef.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateUserProfile(
        uid: String,
        displayName: String,
        employeeCode: String,
        assignedZone: ZoneOption,
        shiftPreference: ShiftOption
    ): Result<Unit> {
        val docPath = "$COL_USERS/$uid"
        return try {
            requireMatchingUid(uid)
            val cleanName = displayName.trim()
            require(cleanName.length in 2..80) { "Name must be 2–80 characters." }
            val cleanCode = employeeCode.trim()
            require(cleanCode.length <= 32) { "Employee code max 32 characters." }
            val updates = mutableMapOf<String, Any>(
                "displayName" to cleanName,
                "assignedZone" to assignedZone.code,
                "shiftPreference" to shiftPreference.code,
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            if (cleanCode.isNotEmpty()) updates["employeeCode"] = cleanCode
            db.collection(COL_USERS).document(uid).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun completeOnboardingProfile(
        uid: String,
        displayName: String,
        email: String,
        jobRole: JobRole,
        spNumber: String,
        workOrderNo: String,
        idProofType: IdProofType,
        idProofNumber: String,
        profilePhotoBase64: String,
        idProofPhotoBase64: String,
        assignedZone: ZoneOption,
        shiftPreference: ShiftOption,
    ): Result<Unit> {
        val docPath = "$COL_USERS/$uid"
        return try {
            requireMatchingUid(uid)
            val cleanName = displayName.trim()
            require(cleanName.length in 2..80) { "Full name must be between 2 and 80 characters." }
            val cleanSp = spNumber.trim().take(48)
            val cleanWo = workOrderNo.trim().take(64)
            val cleanIdNum = idProofNumber.trim().take(48)
            require(profilePhotoBase64.length <= 80000) { "Profile photo is too large." }
            require(idProofPhotoBase64.length <= 80000) { "ID proof image is too large." }

            val docRef = db.collection(COL_USERS).document(uid)
            val existingSnap = docRef.get().await()
            if (existingSnap.exists()) {
                val updates = mapOf<String, Any>(
                    "displayName" to cleanName,
                    "jobRole" to jobRole.code,
                    "spNumber" to cleanSp,
                    "workOrderNo" to cleanWo,
                    "employeeCode" to cleanSp.take(32),
                    "idProofType" to idProofType.code,
                    "idProofNumber" to cleanIdNum,
                    "profilePhotoBase64" to profilePhotoBase64,
                    "idProofPhotoBase64" to idProofPhotoBase64,
                    "onboardingCompleted" to true,
                    "assignedZone" to assignedZone.code,
                    "shiftPreference" to shiftPreference.code,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                docRef.update(updates).await()
            } else {
                val safeEmail = email.trim().ifBlank { "$uid@local.invalid" }.take(160)
                val payload = mapOf<String, Any>(
                    "userId" to uid,
                    "displayName" to cleanName,
                    "email" to safeEmail,
                    "role" to "OPERATOR",
                    "jobRole" to jobRole.code,
                    "employeeCode" to cleanSp.take(32),
                    "spNumber" to cleanSp,
                    "workOrderNo" to cleanWo,
                    "idProofType" to idProofType.code,
                    "idProofNumber" to cleanIdNum,
                    "profilePhotoBase64" to profilePhotoBase64,
                    "idProofPhotoBase64" to idProofPhotoBase64,
                    "onboardingCompleted" to true,
                    "accessStatus" to AccessStatus.PENDING.code,
                    "assignedZone" to assignedZone.code,
                    "shiftPreference" to shiftPreference.code,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                docRef.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    // --- Team Access Control (Allowlist / Approve / Block) ---

    fun observeMyAllowlistEntry(uid: String, email: String): Flow<TeamAllowlistEntry?> = flow {
        requireMatchingUid(uid)
        val emailId = normalizeEmailId(email)
        if (emailId.length < 3 || emailId.contains("/")) {
            emit(null)
            return@flow
        }
        val docRef = db.collection(COL_ALLOWLIST).document(emailId)
        emitAll(
            docRef.snapshots()
                .map { snap -> snap.toObject(TeamAllowlistEntry::class.java, ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.GET, docRef.path)
                    }
                    throw error
                }
        )
    }

    fun observeTeamAllowlist(uid: String, isSupervisor: Boolean): Flow<List<TeamAllowlistEntry>> {
        if (!isSupervisor) return flow { emit(emptyList()) }
        return observeQuery(
            path = COL_ALLOWLIST,
            expectedUid = uid,
            query = db.collection(COL_ALLOWLIST)
        ) { snap ->
            snap.toObjects(TeamAllowlistEntry::class.java, ServerTimestampBehavior.ESTIMATE)
                .sortedWith(compareBy<TeamAllowlistEntry> { it.status }.thenBy { it.email.lowercase() })
        }
    }

    suspend fun upsertAllowlistEntry(
        uid: String,
        targetEmail: String,
        displayName: String,
        jobRole: JobRole,
        status: AccessStatus,
        note: String,
        adminEmail: String,
        targetUserId: String = "",
    ): Result<Unit> {
        val emailId = normalizeEmailId(targetEmail)
        val docPath = "$COL_ALLOWLIST/$emailId"
        return try {
            requireMatchingUid(uid)
            require(emailId.length in 3..160 && emailId.contains("@") && !emailId.contains("/")) {
                "Please enter a valid email address."
            }
            val cleanName = displayName.trim().take(80)
            val cleanNote = note.trim().take(300)
            val docRef = db.collection(COL_ALLOWLIST).document(emailId)
            val existingSnap = docRef.get().await()
            if (existingSnap.exists()) {
                docRef.update(
                    mapOf(
                        "displayName" to cleanName,
                        "jobRole" to jobRole.code,
                        "status" to status.code,
                        "note" to cleanNote,
                        "updatedBy" to adminEmail.take(160),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "email" to emailId,
                        "displayName" to cleanName,
                        "jobRole" to jobRole.code,
                        "status" to status.code,
                        "note" to cleanNote,
                        "updatedBy" to adminEmail.take(160),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            }
            // Mirror status onto user profile if we know the user's UID
            if (targetUserId.isNotBlank()) {
                db.collection(COL_USERS).document(targetUserId).update(
                    mapOf(
                        "accessStatus" to status.code,
                        "accessNote" to cleanNote,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteAllowlistEntry(uid: String, targetEmail: String): Result<Unit> {
        val emailId = normalizeEmailId(targetEmail)
        val docPath = "$COL_ALLOWLIST/$emailId"
        return try {
            requireMatchingUid(uid)
            require(emailId.length in 3..160 && !emailId.contains("/")) { "Invalid email address." }
            db.collection(COL_ALLOWLIST).document(emailId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    // --- Daily Shift Logs (Attendance) ---

    fun observeShiftLogs(uid: String, isSupervisor: Boolean): Flow<List<ShiftLog>> {
        val query = if (isSupervisor) {
            db.collection(COL_SHIFT_LOGS)
        } else {
            db.collection(COL_SHIFT_LOGS).whereEqualTo("userId", uid)
        }
        return observeQuery(COL_SHIFT_LOGS, uid, query) { snap ->
            snap.toObjects(ShiftLog::class.java, ServerTimestampBehavior.ESTIMATE)
                .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
        }
    }

    suspend fun checkInShift(
        uid: String,
        memberName: String,
        employeeCode: String,
        shift: ShiftOption,
        zone: ZoneOption,
        ppeConfirmed: Boolean,
        notes: String
    ): Result<Unit> {
        var docPath = COL_SHIFT_LOGS
        return try {
            requireMatchingUid(uid)
            val cleanName = memberName.trim().ifBlank { "Operator" }
            require(cleanName.length in 2..80) { "Member name must be 2–80 characters." }
            require(ppeConfirmed) { "Confirm PPE kit before checking in for shift." }
            val cleanNotes = notes.trim()
            require(cleanNotes.length <= 300) { "Notes max 300 characters." }
            val cleanCode = employeeCode.trim()
            require(cleanCode.length <= 32) { "Employee code max 32 characters." }

            val docRef = db.collection(COL_SHIFT_LOGS).document()
            docPath = docRef.path
            val payload = mutableMapOf<String, Any>(
                "userId" to uid,
                "memberName" to cleanName,
                "shift" to shift.code,
                "zone" to zone.code,
                "shiftDate" to todayIsoDate(),
                "ppeConfirmed" to ppeConfirmed,
                "status" to "CHECKED_IN",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            if (cleanCode.isNotEmpty()) payload["employeeCode"] = cleanCode
            if (cleanNotes.isNotEmpty()) payload["notes"] = cleanNotes
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun checkOutShift(uid: String, logId: String, notes: String = ""): Result<Unit> {
        val docPath = "$COL_SHIFT_LOGS/$logId"
        return try {
            requireMatchingUid(uid)
            require(logId.isNotBlank()) { "Invalid shift log ID." }
            val updates = mutableMapOf<String, Any>(
                "status" to "CHECKED_OUT",
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            if (notes.isNotBlank()) updates["notes"] = notes.trim().take(300)
            db.collection(COL_SHIFT_LOGS).document(logId).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    // --- Safety & Near Miss Reports ---

    fun observeSafetyReports(uid: String, isSupervisor: Boolean): Flow<List<SafetyReport>> {
        val query = if (isSupervisor) {
            db.collection(COL_SAFETY_REPORTS)
        } else {
            db.collection(COL_SAFETY_REPORTS).whereEqualTo("userId", uid)
        }
        return observeQuery(COL_SAFETY_REPORTS, uid, query) { snap ->
            snap.toObjects(SafetyReport::class.java, ServerTimestampBehavior.ESTIMATE)
                .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
        }
    }

    fun observeSharedOpenSafetyAlerts(uid: String): Flow<List<SafetyReport>> {
        // Matches firestore.rules allow list predicate: existing().status == 'OPEN'
        val query = db.collection(COL_SAFETY_REPORTS).whereEqualTo("status", ReportStatus.OPEN.code)
        return observeQuery(COL_SAFETY_REPORTS, uid, query) { snap ->
            snap.toObjects(SafetyReport::class.java, ServerTimestampBehavior.ESTIMATE)
                .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
        }
    }

    suspend fun addSafetyReport(
        uid: String,
        reporterName: String,
        reportType: SafetyReportType,
        severity: SeverityLevel,
        location: String,
        title: String,
        description: String,
        immediateAction: String,
        photoBase64: String = "",
        photoCaption: String = ""
    ): Result<Unit> {
        var docPath = COL_SAFETY_REPORTS
        return try {
            requireMatchingUid(uid)
            val cleanTitle = title.trim()
            val cleanDesc = description.trim()
            val cleanLoc = location.trim()
            val cleanName = reporterName.trim().ifBlank { "Operator" }
            require(cleanTitle.length in 3..100) { "Title must be 3–100 characters." }
            require(cleanDesc.length in 5..1000) { "Description must be 5–1000 characters." }
            require(cleanLoc.length in 2..100) { "Location must be 2–100 characters." }
            val cleanAction = immediateAction.trim()
            require(cleanAction.length <= 500) { "Immediate action max 500 characters." }
            require(photoBase64.length <= 80000) { "Photo is too large after compression." }

            val docRef = db.collection(COL_SAFETY_REPORTS).document()
            docPath = docRef.path
            val payload = mutableMapOf<String, Any>(
                "userId" to uid,
                "reporterName" to cleanName.take(80),
                "reportType" to reportType.code,
                "severity" to severity.code,
                "location" to cleanLoc,
                "title" to cleanTitle,
                "description" to cleanDesc,
                "status" to ReportStatus.OPEN.code,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            if (cleanAction.isNotEmpty()) payload["immediateAction"] = cleanAction
            if (photoBase64.isNotBlank()) payload["photoBase64"] = photoBase64
            if (photoCaption.isNotBlank()) payload["photoCaption"] = photoCaption.trim().take(140)
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateSafetyReportStatus(
        uid: String,
        reportId: String,
        newStatus: ReportStatus,
        supervisorNote: String
    ): Result<Unit> {
        val docPath = "$COL_SAFETY_REPORTS/$reportId"
        return try {
            requireMatchingUid(uid)
            require(reportId.isNotBlank()) { "Invalid report ID." }
            val updates = mutableMapOf<String, Any>(
                "status" to newStatus.code,
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            val cleanNote = supervisorNote.trim()
            if (cleanNote.isNotEmpty()) updates["supervisorNote"] = cleanNote.take(500)
            db.collection(COL_SAFETY_REPORTS).document(reportId).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteSafetyReport(uid: String, reportId: String): Result<Unit> {
        val docPath = "$COL_SAFETY_REPORTS/$reportId"
        return try {
            requireMatchingUid(uid)
            require(reportId.isNotBlank()) { "Invalid report ID." }
            db.collection(COL_SAFETY_REPORTS).document(reportId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    // --- Compliance Checks ---

    fun observeComplianceChecks(uid: String, isSupervisor: Boolean): Flow<List<ComplianceCheck>> {
        val query = if (isSupervisor) {
            db.collection(COL_COMPLIANCE_CHECKS)
        } else {
            db.collection(COL_COMPLIANCE_CHECKS).whereEqualTo("userId", uid)
        }
        return observeQuery(COL_COMPLIANCE_CHECKS, uid, query) { snap ->
            snap.toObjects(ComplianceCheck::class.java, ServerTimestampBehavior.ESTIMATE)
                .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
        }
    }

    suspend fun addComplianceCheck(
        uid: String,
        inspectorName: String,
        category: ComplianceCategory,
        siteLocation: String,
        permitRef: String,
        passedCount: Int,
        totalCount: Int,
        status: ComplianceStatus,
        notes: String
    ): Result<Unit> {
        var docPath = COL_COMPLIANCE_CHECKS
        return try {
            requireMatchingUid(uid)
            val cleanSite = siteLocation.trim()
            val cleanName = inspectorName.trim().ifBlank { "Inspector" }
            require(cleanSite.length in 2..100) { "Site location must be 2–100 characters." }
            require(totalCount in 1..50) { "Total items must be 1–50." }
            require(passedCount in 0..totalCount) { "Passed items must be between 0 and $totalCount." }
            val cleanRef = permitRef.trim()
            require(cleanRef.length <= 60) { "Permit reference max 60 characters." }
            val cleanNotes = notes.trim()
            require(cleanNotes.length <= 600) { "Notes max 600 characters." }

            val docRef = db.collection(COL_COMPLIANCE_CHECKS).document()
            docPath = docRef.path
            val payload = mutableMapOf<String, Any>(
                "userId" to uid,
                "inspectorName" to cleanName.take(80),
                "category" to category.code,
                "siteLocation" to cleanSite,
                "passedCount" to passedCount.toLong(),
                "totalCount" to totalCount.toLong(),
                "status" to status.code,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            if (cleanRef.isNotEmpty()) payload["permitRef"] = cleanRef
            if (cleanNotes.isNotEmpty()) payload["notes"] = cleanNotes
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteComplianceCheck(uid: String, checkId: String): Result<Unit> {
        val docPath = "$COL_COMPLIANCE_CHECKS/$checkId"
        return try {
            requireMatchingUid(uid)
            require(checkId.isNotBlank()) { "Invalid compliance ID." }
            db.collection(COL_COMPLIANCE_CHECKS).document(checkId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    // --- Tools Tagging & Equipment Inspection ---

    fun observeTools(uid: String, isSupervisor: Boolean): Flow<List<ToolAsset>> {
        val query = if (isSupervisor) {
            db.collection(COL_TOOLS)
        } else {
            db.collection(COL_TOOLS).whereEqualTo("userId", uid)
        }
        return observeQuery(COL_TOOLS, uid, query) { snap ->
            snap.toObjects(ToolAsset::class.java, ServerTimestampBehavior.ESTIMATE)
                .sortedByDescending { it.updatedAt?.toDate()?.time ?: 0L }
        }
    }

    suspend fun addToolAsset(
        uid: String,
        assetCode: String,
        toolName: String,
        category: ToolCategory,
        tagStatus: ToolTagStatus,
        assignedSite: String,
        assignedTo: String,
        inspectedBy: String,
        conditionNote: String,
        nextDueDate: String,
        photoBase64: String = "",
        photoCaption: String = ""
    ): Result<Unit> {
        var docPath = COL_TOOLS
        return try {
            requireMatchingUid(uid)
            val cleanCode = assetCode.trim().uppercase()
            val cleanName = toolName.trim()
            val cleanSite = assignedSite.trim()
            val cleanInspector = inspectedBy.trim().ifBlank { "Inspector" }
            require(cleanCode.length in 2..40) { "Asset code must be 2–40 characters." }
            require(cleanName.length in 2..100) { "Tool name must be 2–100 characters." }
            require(cleanSite.length in 2..80) { "Site must be 2–80 characters." }
            require(photoBase64.length <= 80000) { "Photo is too large after compression." }

            val docRef = db.collection(COL_TOOLS).document()
            docPath = docRef.path
            val payload = mutableMapOf<String, Any>(
                "userId" to uid,
                "assetCode" to cleanCode,
                "toolName" to cleanName,
                "category" to category.code,
                "tagStatus" to tagStatus.code,
                "assignedSite" to cleanSite,
                "lastInspectedBy" to cleanInspector.take(80),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            if (assignedTo.isNotBlank()) payload["assignedTo"] = assignedTo.trim().take(80)
            if (conditionNote.isNotBlank()) payload["conditionNote"] = conditionNote.trim().take(500)
            if (nextDueDate.isNotBlank()) payload["nextDueDate"] = nextDueDate.trim().take(20)
            if (photoBase64.isNotBlank()) payload["photoBase64"] = photoBase64
            if (photoCaption.isNotBlank()) payload["photoCaption"] = photoCaption.trim().take(140)
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateToolTag(
        uid: String,
        toolId: String,
        newTag: ToolTagStatus,
        inspectedBy: String,
        conditionNote: String
    ): Result<Unit> {
        val docPath = "$COL_TOOLS/$toolId"
        return try {
            requireMatchingUid(uid)
            require(toolId.isNotBlank()) { "Invalid tool ID." }
            val updates = mutableMapOf<String, Any>(
                "tagStatus" to newTag.code,
                "lastInspectedBy" to inspectedBy.trim().ifBlank { "Inspector" }.take(80),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            if (conditionNote.isNotBlank()) {
                updates["conditionNote"] = conditionNote.trim().take(500)
            }
            db.collection(COL_TOOLS).document(toolId).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteToolAsset(uid: String, toolId: String): Result<Unit> {
        val docPath = "$COL_TOOLS/$toolId"
        return try {
            requireMatchingUid(uid)
            require(toolId.isNotBlank()) { "Invalid tool ID." }
            db.collection(COL_TOOLS).document(toolId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    // --- SME Explosives Dispatch ---

    fun observeDispatches(uid: String, isSupervisor: Boolean): Flow<List<SmeDispatch>> {
        val query = if (isSupervisor) {
            db.collection(COL_DISPATCHES)
        } else {
            db.collection(COL_DISPATCHES).whereEqualTo("userId", uid)
        }
        return observeQuery(COL_DISPATCHES, uid, query) { snap ->
            snap.toObjects(SmeDispatch::class.java, ServerTimestampBehavior.ESTIMATE)
                .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
        }
    }

    suspend fun addDispatch(
        uid: String,
        operatorName: String,
        tripCode: String,
        vehicleNo: String,
        mineSite: String,
        benchCode: String,
        driverName: String,
        productGrade: SmeGrade,
        quantityTonnes: Double,
        escortVerified: Boolean,
        notes: String
    ): Result<Unit> {
        var docPath = COL_DISPATCHES
        return try {
            requireMatchingUid(uid)
            val cleanTrip = tripCode.trim().uppercase()
            val cleanVehicle = vehicleNo.trim().uppercase()
            val cleanMine = mineSite.trim()
            val cleanOp = operatorName.trim().ifBlank { "Operator" }
            require(cleanTrip.length in 2..40) { "Trip code must be 2–40 characters." }
            require(cleanVehicle.length in 3..30) { "Vehicle number must be 3–30 characters." }
            require(cleanMine.length in 2..80) { "Mine site must be 2–80 characters." }
            require(quantityTonnes > 0.0 && quantityTonnes <= 100.0) { "Quantity must be 0.1–100.0 MT." }

            val docRef = db.collection(COL_DISPATCHES).document()
            docPath = docRef.path
            val payload = mutableMapOf<String, Any>(
                "userId" to uid,
                "operatorName" to cleanOp.take(80),
                "tripCode" to cleanTrip,
                "vehicleNo" to cleanVehicle,
                "mineSite" to cleanMine,
                "productGrade" to productGrade.code,
                "quantityTonnes" to quantityTonnes,
                "escortVerified" to escortVerified,
                "status" to DispatchStatus.DISPATCHED.code,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            if (benchCode.isNotBlank()) payload["benchCode"] = benchCode.trim().take(40)
            if (driverName.isNotBlank()) payload["driverName"] = driverName.trim().take(80)
            if (notes.isNotBlank()) payload["notes"] = notes.trim().take(500)
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun advanceDispatchStatus(
        uid: String,
        dispatchId: String,
        nextStatus: DispatchStatus
    ): Result<Unit> {
        val docPath = "$COL_DISPATCHES/$dispatchId"
        return try {
            requireMatchingUid(uid)
            require(dispatchId.isNotBlank()) { "Invalid dispatch ID." }
            db.collection(COL_DISPATCHES).document(dispatchId).update(
                mapOf(
                    "status" to nextStatus.code,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteDispatch(uid: String, dispatchId: String): Result<Unit> {
        val docPath = "$COL_DISPATCHES/$dispatchId"
        return try {
            requireMatchingUid(uid)
            require(dispatchId.isNotBlank()) { "Invalid dispatch ID." }
            db.collection(COL_DISPATCHES).document(dispatchId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    // --- Daily Blast Report, Sales, Invoice & Tata Steel GRN ---

    fun observeBlastReports(uid: String, isSupervisor: Boolean): Flow<List<BlastReport>> {
        val query = if (isSupervisor) {
            db.collection(COL_BLAST_REPORTS)
        } else {
            db.collection(COL_BLAST_REPORTS).whereEqualTo("userId", uid)
        }
        return observeQuery(COL_BLAST_REPORTS, uid, query) { snap ->
            snap.toObjects(BlastReport::class.java, ServerTimestampBehavior.ESTIMATE)
                .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
        }
    }

    suspend fun addBlastReport(
        uid: String,
        reporterName: String,
        blastDate: String,
        mineSite: String,
        benchCode: String,
        suppliedTonnes: Double,
        blastedTonnes: Double,
        salesTonnes: Double,
        saleAmountInr: Double,
        invoiceNo: String,
        invoiceDate: String,
        grnNo: String,
        paymentStatus: GrnPaymentStatus,
        paymentRef: String,
        notes: String
    ): Result<Unit> {
        var docPath = COL_BLAST_REPORTS
        return try {
            requireMatchingUid(uid)
            val cleanMine = mineSite.trim()
            val cleanDate = blastDate.trim().ifBlank { todayIsoDate() }
            require(cleanMine.length in 2..80) { "Mine site must be 2–80 characters." }
            require(cleanDate.matches(Regex("^\\d{4}-\\d{2}-\\d{2}$"))) { "Date must be YYYY-MM-DD." }
            require(suppliedTonnes in 0.0..500.0 && blastedTonnes in 0.0..500.0 && salesTonnes in 0.0..500.0) {
                "Tonnes must be between 0 and 500 MT."
            }
            require(saleAmountInr >= 0.0 && saleAmountInr <= 100_000_000.0) { "Invalid sale amount." }

            val docRef = db.collection(COL_BLAST_REPORTS).document()
            docPath = docRef.path
            val payload = mutableMapOf<String, Any>(
                "userId" to uid,
                "reporterName" to reporterName.trim().ifBlank { "Operator" }.take(80),
                "blastDate" to cleanDate,
                "mineSite" to cleanMine,
                "suppliedTonnes" to suppliedTonnes,
                "blastedTonnes" to blastedTonnes,
                "salesTonnes" to salesTonnes,
                "saleAmountInr" to saleAmountInr,
                "paymentStatus" to paymentStatus.code,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            if (benchCode.isNotBlank()) payload["benchCode"] = benchCode.trim().take(40)
            if (invoiceNo.isNotBlank()) payload["invoiceNo"] = invoiceNo.trim().uppercase().take(60)
            if (invoiceDate.isNotBlank()) payload["invoiceDate"] = invoiceDate.trim().take(20)
            if (grnNo.isNotBlank()) payload["grnNo"] = grnNo.trim().uppercase().take(60)
            if (paymentRef.isNotBlank()) payload["paymentRef"] = paymentRef.trim().take(80)
            if (notes.isNotBlank()) payload["notes"] = notes.trim().take(500)
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateBlastGrnAndPayment(
        uid: String,
        reportId: String,
        grnNo: String,
        invoiceNo: String,
        paymentStatus: GrnPaymentStatus,
        paymentRef: String
    ): Result<Unit> {
        val docPath = "$COL_BLAST_REPORTS/$reportId"
        return try {
            requireMatchingUid(uid)
            require(reportId.isNotBlank()) { "Invalid blast report ID." }
            val updates = mutableMapOf<String, Any>(
                "paymentStatus" to paymentStatus.code,
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            if (grnNo.isNotBlank()) updates["grnNo"] = grnNo.trim().uppercase().take(60)
            if (invoiceNo.isNotBlank()) updates["invoiceNo"] = invoiceNo.trim().uppercase().take(60)
            if (paymentRef.isNotBlank()) updates["paymentRef"] = paymentRef.trim().take(80)
            db.collection(COL_BLAST_REPORTS).document(reportId).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteBlastReport(uid: String, reportId: String): Result<Unit> {
        val docPath = "$COL_BLAST_REPORTS/$reportId"
        return try {
            requireMatchingUid(uid)
            require(reportId.isNotBlank()) { "Invalid blast report ID." }
            db.collection(COL_BLAST_REPORTS).document(reportId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    // --- Manpower, Attendance, Payroll, PF/ESI & Exit FnF ---

    fun observeManpowerRecords(uid: String, isSupervisor: Boolean): Flow<List<ManpowerRecord>> {
        val query = if (isSupervisor) {
            db.collection(COL_MANPOWER_RECORDS)
        } else {
            db.collection(COL_MANPOWER_RECORDS).whereEqualTo("userId", uid)
        }
        return observeQuery(COL_MANPOWER_RECORDS, uid, query) { snap ->
            snap.toObjects(ManpowerRecord::class.java, ServerTimestampBehavior.ESTIMATE)
                .sortedBy { it.employeeName.lowercase() }
        }
    }

    suspend fun addManpowerRecord(
        uid: String,
        employeeName: String,
        employeeCode: String,
        designation: String,
        phone: String,
        assignedZone: ZoneOption,
        joiningDate: String,
        payMonth: String,
        uanPfNo: String,
        esicNo: String,
        daysPresent: Long,
        totalMonthDays: Long,
        grossPayInr: Double,
        pfContributionInr: Double,
        esiContributionInr: Double,
        netPayInr: Double,
        paymentStatus: PayrollStatus,
        employmentStatus: EmploymentStatus,
        exitDate: String,
        noDuesCleared: Boolean,
        fnfStatus: FnfStatus,
        fnfAmountInr: Double,
        remarks: String
    ): Result<Unit> {
        var docPath = COL_MANPOWER_RECORDS
        return try {
            requireMatchingUid(uid)
            val cleanName = employeeName.trim()
            val cleanMonth = payMonth.trim().ifBlank { currentYearMonth() }
            require(cleanName.length in 2..80) { "Employee name must be 2–80 characters." }
            require(cleanMonth.matches(Regex("^\\d{4}-\\d{2}$"))) { "Pay month must be YYYY-MM." }
            require(totalMonthDays in 1..31 && daysPresent in 0..totalMonthDays) {
                "Days present must be 0–$totalMonthDays."
            }
            require(grossPayInr >= 0 && pfContributionInr >= 0 && esiContributionInr >= 0 && netPayInr >= 0 && fnfAmountInr >= 0) {
                "Amounts cannot be negative."
            }

            val docRef = db.collection(COL_MANPOWER_RECORDS).document()
            docPath = docRef.path
            val payload = mutableMapOf<String, Any>(
                "userId" to uid,
                "employeeName" to cleanName,
                "assignedZone" to assignedZone.code,
                "payMonth" to cleanMonth,
                "daysPresent" to daysPresent,
                "totalMonthDays" to totalMonthDays,
                "grossPayInr" to grossPayInr,
                "pfContributionInr" to pfContributionInr,
                "esiContributionInr" to esiContributionInr,
                "netPayInr" to netPayInr,
                "paymentStatus" to paymentStatus.code,
                "employmentStatus" to employmentStatus.code,
                "noDuesCleared" to noDuesCleared,
                "fnfStatus" to fnfStatus.code,
                "fnfAmountInr" to fnfAmountInr,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            if (employeeCode.isNotBlank()) payload["employeeCode"] = employeeCode.trim().uppercase().take(32)
            if (designation.isNotBlank()) payload["designation"] = designation.trim().take(60)
            if (phone.isNotBlank()) payload["phone"] = phone.trim().take(20)
            if (joiningDate.isNotBlank()) payload["joiningDate"] = joiningDate.trim().take(20)
            if (uanPfNo.isNotBlank()) payload["uanPfNo"] = uanPfNo.trim().take(30)
            if (esicNo.isNotBlank()) payload["esicNo"] = esicNo.trim().take(30)
            if (exitDate.isNotBlank()) payload["exitDate"] = exitDate.trim().take(20)
            if (remarks.isNotBlank()) payload["remarks"] = remarks.trim().take(400)
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateManpowerSettlement(
        uid: String,
        recordId: String,
        paymentStatus: PayrollStatus,
        employmentStatus: EmploymentStatus,
        exitDate: String,
        noDuesCleared: Boolean,
        fnfStatus: FnfStatus,
        fnfAmountInr: Double,
        remarks: String
    ): Result<Unit> {
        val docPath = "$COL_MANPOWER_RECORDS/$recordId"
        return try {
            requireMatchingUid(uid)
            require(recordId.isNotBlank()) { "Invalid record ID." }
            val updates = mutableMapOf<String, Any>(
                "paymentStatus" to paymentStatus.code,
                "employmentStatus" to employmentStatus.code,
                "noDuesCleared" to noDuesCleared,
                "fnfStatus" to fnfStatus.code,
                "fnfAmountInr" to fnfAmountInr.coerceAtLeast(0.0),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            if (exitDate.isNotBlank()) updates["exitDate"] = exitDate.trim().take(20)
            if (remarks.isNotBlank()) updates["remarks"] = remarks.trim().take(400)
            db.collection(COL_MANPOWER_RECORDS).document(recordId).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteManpowerRecord(uid: String, recordId: String): Result<Unit> {
        val docPath = "$COL_MANPOWER_RECORDS/$recordId"
        return try {
            requireMatchingUid(uid)
            require(recordId.isNotBlank()) { "Invalid record ID." }
            db.collection(COL_MANPOWER_RECORDS).document(recordId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    // --- Work Assignments & In-App Notice Flags ---

    fun observeWorkTasks(uid: String, isSupervisor: Boolean): Flow<List<WorkTask>> {
        val query = if (isSupervisor) {
            db.collection(COL_WORK_TASKS)
        } else {
            // Matches firestore.rules allow list predicate: existing().noticeFlag == true
            db.collection(COL_WORK_TASKS).whereEqualTo("noticeFlag", true)
        }
        return observeQuery(COL_WORK_TASKS, uid, query) { snap ->
            snap.toObjects(WorkTask::class.java, ServerTimestampBehavior.ESTIMATE)
                .sortedWith(
                    compareBy<WorkTask> { it.status == TaskStatus.DONE.code }
                        .thenByDescending { it.noticeFlag }
                        .thenByDescending { it.createdAt?.toDate()?.time ?: 0L }
                )
        }
    }

    suspend fun addWorkTask(
        uid: String,
        assignedByName: String,
        assigneeName: String,
        assigneeEmail: String,
        title: String,
        instructions: String,
        frequency: TaskFrequency,
        priority: TaskPriority,
        dueDate: String,
        noticeFlag: Boolean,
    ): Result<Unit> {
        var docPath = COL_WORK_TASKS
        return try {
            requireMatchingUid(uid)
            val cleanTitle = title.trim()
            val cleanAssignee = assigneeName.trim()
            val cleanDue = dueDate.trim().ifBlank { todayIsoDate() }
            require(cleanTitle.length in 3..120) { "Task title must be 3–120 characters." }
            require(cleanAssignee.length in 2..80) { "Assignee name must be 2–80 characters." }
            require(cleanDue.matches(Regex("^\\d{4}-\\d{2}-\\d{2}$"))) { "Due date must be YYYY-MM-DD." }

            val docRef = db.collection(COL_WORK_TASKS).document()
            docPath = docRef.path
            val payload = mutableMapOf<String, Any>(
                "userId" to uid,
                "assignedByName" to assignedByName.trim().ifBlank { "Supervisor" }.take(80),
                "assigneeName" to cleanAssignee,
                "title" to cleanTitle,
                "frequency" to frequency.code,
                "priority" to priority.code,
                "dueDate" to cleanDue,
                "noticeFlag" to noticeFlag,
                "status" to TaskStatus.OPEN.code,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            if (assigneeEmail.isNotBlank()) payload["assigneeEmail"] = assigneeEmail.trim().lowercase().take(160)
            if (instructions.isNotBlank()) payload["instructions"] = instructions.trim().take(600)
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateWorkTaskStatus(uid: String, taskId: String, nextStatus: TaskStatus): Result<Unit> {
        val docPath = "$COL_WORK_TASKS/$taskId"
        return try {
            requireMatchingUid(uid)
            require(taskId.isNotBlank()) { "Invalid task ID." }
            db.collection(COL_WORK_TASKS).document(taskId).update(
                mapOf(
                    "status" to nextStatus.code,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteWorkTask(uid: String, taskId: String): Result<Unit> {
        val docPath = "$COL_WORK_TASKS/$taskId"
        return try {
            requireMatchingUid(uid)
            require(taskId.isNotBlank()) { "Invalid task ID." }
            db.collection(COL_WORK_TASKS).document(taskId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    // --- Real-Time Team Chat & Complaints ---

    fun observeTeamChat(uid: String): Flow<List<TeamChatMessage>> =
        observeQuery(
            path = COL_TEAM_CHAT,
            expectedUid = uid,
            query = db.collection(COL_TEAM_CHAT)
        ) { snap ->
            snap.toObjects(TeamChatMessage::class.java, ServerTimestampBehavior.ESTIMATE)
                .sortedBy { it.createdAt?.toDate()?.time ?: Long.MAX_VALUE }
        }

    suspend fun sendChatMessage(
        uid: String,
        senderName: String,
        senderJobRole: JobRole,
        messageType: ChatMessageType,
        messageText: String,
        photoBase64: String,
    ): Result<Unit> {
        var docPath = COL_TEAM_CHAT
        return try {
            requireMatchingUid(uid)
            val cleanText = messageText.trim().take(1500)
            require(cleanText.isNotEmpty() || photoBase64.isNotBlank()) {
                "Please type a message or attach a photo."
            }
            require(photoBase64.length <= 80000) { "Attached photo is too large." }
            val docRef = db.collection(COL_TEAM_CHAT).document()
            docPath = docRef.path
            val payload = mutableMapOf<String, Any>(
                "userId" to uid,
                "senderName" to senderName.trim().ifBlank { "Member" }.take(80),
                "senderJobRole" to senderJobRole.code,
                "messageType" to messageType.code,
                "messageText" to cleanText,
                "resolved" to false,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            if (photoBase64.isNotBlank()) payload["photoBase64"] = photoBase64
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun resolveChatComplaint(
        uid: String,
        messageId: String,
        resolved: Boolean,
        adminReply: String,
    ): Result<Unit> {
        val docPath = "$COL_TEAM_CHAT/$messageId"
        return try {
            requireMatchingUid(uid)
            require(messageId.isNotBlank()) { "Invalid message ID." }
            val updates = mutableMapOf<String, Any>(
                "resolved" to resolved,
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            if (adminReply.isNotBlank()) updates["adminReply"] = adminReply.trim().take(500)
            db.collection(COL_TEAM_CHAT).document(messageId).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteChatMessage(uid: String, messageId: String): Result<Unit> {
        val docPath = "$COL_TEAM_CHAT/$messageId"
        return try {
            requireMatchingUid(uid)
            require(messageId.isNotBlank()) { "Invalid message ID." }
            db.collection(COL_TEAM_CHAT).document(messageId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    companion object {
        const val COL_USERS = "users"
        const val COL_ALLOWLIST = "team_allowlist"
        const val COL_SHIFT_LOGS = "shift_logs"
        const val COL_SAFETY_REPORTS = "safety_reports"
        const val COL_COMPLIANCE_CHECKS = "compliance_checks"
        const val COL_TOOLS = "tools"
        const val COL_DISPATCHES = "dispatches"
        const val COL_BLAST_REPORTS = "blast_reports"
        const val COL_MANPOWER_RECORDS = "manpower_records"
        const val COL_WORK_TASKS = "work_tasks"
        const val COL_TEAM_CHAT = "team_chat"
    }
}
