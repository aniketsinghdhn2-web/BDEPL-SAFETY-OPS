package com.example.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AccessStatus
import com.example.data.BlastReport
import com.example.data.ComplianceCategory
import com.example.data.ComplianceCheck
import com.example.data.ComplianceStatus
import com.example.data.DispatchStatus
import com.example.data.EmploymentStatus
import com.example.data.FnfStatus
import com.example.data.GrnPaymentStatus
import com.example.data.JobRole
import com.example.data.ManpowerRecord
import com.example.data.OpsRepository
import com.example.data.PayrollStatus
import com.example.data.ReportStatus
import com.example.data.SUPERVISOR_EMAIL
import com.example.data.SafetyReport
import com.example.data.SafetyReportType
import com.example.data.SeverityLevel
import com.example.data.ShiftLog
import com.example.data.ShiftOption
import com.example.data.SmeDispatch
import com.example.data.SmeGrade
import com.example.data.SupabaseClient
import com.example.data.SupabaseConnectionState
import com.example.data.SupabasePayload
import com.example.data.SupabaseProjectInfo
import com.example.data.ChatMessageType
import com.example.data.TaskFrequency
import com.example.data.TaskPriority
import com.example.data.TaskStatus
import com.example.data.TeamAllowlistEntry
import com.example.data.TeamChatMessage
import com.example.data.ToolAsset
import com.example.data.ToolCategory
import com.example.data.ToolTagStatus
import com.example.data.UserProfile
import com.example.data.WorkTask
import com.example.data.ZoneOption
import com.example.data.userFriendlyMessage
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

data class OpsEvent(val message: String, val isError: Boolean = false)

class OpsViewModel(
    private val repository: OpsRepository,
    val currentUserId: String,
    val currentUserName: String,
    val currentUserEmail: String,
    private val emailVerified: Boolean,
    private val supabaseClient: SupabaseClient = SupabaseClient(),
) : ViewModel() {

    val supabaseProjectInfo: SupabaseProjectInfo = supabaseClient.projectInfo

    private val _supabaseState = MutableStateFlow<SupabaseConnectionState>(
        if (supabaseClient.isConfigured()) SupabaseConnectionState.Idle
        else SupabaseConnectionState.NotConfigured
    )
    val supabaseState: StateFlow<SupabaseConnectionState> = _supabaseState.asStateFlow()

    val isSupervisor: Boolean =
        emailVerified && currentUserEmail.equals(SUPERVISOR_EMAIL, ignoreCase = true)

    private val _events = MutableSharedFlow<OpsEvent>(extraBufferCapacity = 8)
    val events: SharedFlow<OpsEvent> = _events.asSharedFlow()

    private val _isSubmitting = MutableStateFlow(false)
    val isSubmitting: StateFlow<Boolean> = _isSubmitting.asStateFlow()

    val myProfile: StateFlow<UiState<UserProfile?>> =
        repository.observeMyProfile(currentUserId).asUiState("Failed to load profile")

    val teamRoster: StateFlow<UiState<List<UserProfile>>> =
        repository.observeTeamRoster(currentUserId, isSupervisor).asUiState("Failed to load team roster")

    val teamAllowlist: StateFlow<UiState<List<TeamAllowlistEntry>>> =
        repository.observeTeamAllowlist(currentUserId, isSupervisor).asUiState("Failed to load team access list")

    val shiftLogs: StateFlow<UiState<List<ShiftLog>>> =
        repository.observeShiftLogs(currentUserId, isSupervisor).asUiState("Failed to load shift logs")

    val safetyReports: StateFlow<UiState<List<SafetyReport>>> =
        repository.observeSafetyReports(currentUserId, isSupervisor).asUiState("Failed to load safety reports")

    val sharedOpenAlerts: StateFlow<UiState<List<SafetyReport>>> =
        repository.observeSharedOpenSafetyAlerts(currentUserId).asUiState("Failed to load shared safety alerts")

    val complianceChecks: StateFlow<UiState<List<ComplianceCheck>>> =
        repository.observeComplianceChecks(currentUserId, isSupervisor).asUiState("Failed to load compliance records")

    val tools: StateFlow<UiState<List<ToolAsset>>> =
        repository.observeTools(currentUserId, isSupervisor).asUiState("Failed to load tools")

    val dispatches: StateFlow<UiState<List<SmeDispatch>>> =
        repository.observeDispatches(currentUserId, isSupervisor).asUiState("Failed to load dispatches")

    val blastReports: StateFlow<UiState<List<BlastReport>>> =
        repository.observeBlastReports(currentUserId, isSupervisor).asUiState("Failed to load blast reports")

    val manpowerRecords: StateFlow<UiState<List<ManpowerRecord>>> =
        repository.observeManpowerRecords(currentUserId, isSupervisor).asUiState("Failed to load manpower records")

    val workTasks: StateFlow<UiState<List<WorkTask>>> =
        repository.observeWorkTasks(currentUserId, isSupervisor).asUiState("Failed to load work notices")

    val teamChat: StateFlow<UiState<List<TeamChatMessage>>> =
        repository.observeTeamChat(currentUserId).asUiState("Failed to load team chat")

    init {
        viewModelScope.launch {
            val result = repository.ensureUserProfile(
                uid = currentUserId,
                displayName = currentUserName,
                email = currentUserEmail
            )
            result.onFailure {
                _events.tryEmit(OpsEvent(it.userFriendlyMessage("Could not initialize profile"), isError = true))
            }
        }
        if (supabaseClient.isConfigured()) {
            checkSupabaseConnection(emitToast = false)
        }
    }

    private suspend fun fetchFirebaseJwt(): String? = try {
        Firebase.auth.currentUser?.getIdToken(false)?.await()?.token
    } catch (_: Exception) {
        null
    }

    fun checkSupabaseConnection(emitToast: Boolean = true) {
        viewModelScope.launch {
            _supabaseState.value = SupabaseConnectionState.Checking
            val jwt = fetchFirebaseJwt()
            val result = supabaseClient.checkConnection(firebaseJwt = jwt)
            _supabaseState.value = result
            if (emitToast) {
                when (result) {
                    is SupabaseConnectionState.Connected ->
                        _events.tryEmit(
                            OpsEvent(
                                if (result.storageReady) "Supabase DB & Storage connected"
                                else "Supabase DB connected · Storage setup pending",
                                isError = false
                            )
                        )
                    is SupabaseConnectionState.NotConfigured ->
                        _events.tryEmit(OpsEvent("Add SUPABASE_PUBLISHABLE_KEY in AI Studio Secrets", isError = true))
                    is SupabaseConnectionState.SchemaNeeded ->
                        _events.tryEmit(OpsEvent(result.message, isError = true))
                    is SupabaseConnectionState.Error ->
                        _events.tryEmit(OpsEvent(result.message, isError = true))
                    else -> Unit
                }
            }
        }
    }

    fun syncAllToSupabase() {
        viewModelScope.launch {
            _supabaseState.value = SupabaseConnectionState.Syncing
            val jwt = fetchFirebaseJwt()
            val payload = SupabasePayload(
                profile = (myProfile.value as? UiState.Success)?.data,
                roster = (teamRoster.value as? UiState.Success)?.data.orEmpty(),
                shiftLogs = (shiftLogs.value as? UiState.Success)?.data.orEmpty(),
                safetyReports = (safetyReports.value as? UiState.Success)?.data.orEmpty(),
                complianceChecks = (complianceChecks.value as? UiState.Success)?.data.orEmpty(),
                tools = (tools.value as? UiState.Success)?.data.orEmpty(),
                dispatches = (dispatches.value as? UiState.Success)?.data.orEmpty(),
                blastReports = (blastReports.value as? UiState.Success)?.data.orEmpty(),
                manpowerRecords = (manpowerRecords.value as? UiState.Success)?.data.orEmpty(),
                workTasks = (workTasks.value as? UiState.Success)?.data.orEmpty(),
                teamChat = (teamChat.value as? UiState.Success)?.data.orEmpty(),
            )
            val result = supabaseClient.syncAll(payload, firebaseJwt = jwt)
            _supabaseState.value = result
            when (result) {
                is SupabaseConnectionState.Synced ->
                    _events.tryEmit(OpsEvent(result.summary, isError = false))
                is SupabaseConnectionState.NotConfigured ->
                    _events.tryEmit(OpsEvent("Add SUPABASE_PUBLISHABLE_KEY in AI Studio Secrets", isError = true))
                is SupabaseConnectionState.SchemaNeeded ->
                    _events.tryEmit(OpsEvent(result.message, isError = true))
                is SupabaseConnectionState.Error ->
                    _events.tryEmit(OpsEvent(result.message, isError = true))
                else -> Unit
            }
        }
    }

    private fun <T> Flow<T>.asUiState(fallbackError: String): StateFlow<UiState<T>> =
        this.map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                emit(UiState.Error(rootError.userFriendlyMessage(fallbackError)))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )

    private fun runMutation(successMessage: String, block: suspend () -> Result<Unit>) {
        viewModelScope.launch {
            _isSubmitting.value = true
            try {
                val result = block()
                result.onSuccess {
                    _events.tryEmit(OpsEvent(successMessage, isError = false))
                }.onFailure { err ->
                    _events.tryEmit(OpsEvent(err.userFriendlyMessage(), isError = true))
                }
            } finally {
                _isSubmitting.value = false
            }
        }
    }

    private fun resolvedMemberName(): String {
        val profile = (myProfile.value as? UiState.Success)?.data
        return profile?.displayName?.takeIf { it.isNotBlank() }
            ?: currentUserName.takeIf { it.isNotBlank() }
            ?: currentUserEmail.substringBefore("@").ifBlank { "Team Member" }
    }

    private fun resolvedEmployeeCode(): String =
        (myProfile.value as? UiState.Success)?.data?.employeeCode.orEmpty()

    // Profile
    fun updateProfile(
        displayName: String,
        employeeCode: String,
        assignedZone: ZoneOption,
        shiftPreference: ShiftOption
    ) = runMutation("Profile updated") {
        repository.updateUserProfile(currentUserId, displayName, employeeCode, assignedZone, shiftPreference)
    }

    // Shift Attendance
    fun checkInShift(
        shift: ShiftOption,
        zone: ZoneOption,
        ppeConfirmed: Boolean,
        notes: String
    ) = runMutation("Shift check-in recorded") {
        repository.checkInShift(
            uid = currentUserId,
            memberName = resolvedMemberName(),
            employeeCode = resolvedEmployeeCode(),
            shift = shift,
            zone = zone,
            ppeConfirmed = ppeConfirmed,
            notes = notes
        )
    }

    fun checkOutShift(logId: String, notes: String = "") =
        runMutation("Checked out of shift") {
            repository.checkOutShift(currentUserId, logId, notes)
        }

    // Safety / Near Miss
    fun addSafetyReport(
        reportType: SafetyReportType,
        severity: SeverityLevel,
        location: String,
        title: String,
        description: String,
        immediateAction: String,
        photoBase64: String = "",
        photoCaption: String = ""
    ) = runMutation("Safety report saved") {
        repository.addSafetyReport(
            uid = currentUserId,
            reporterName = resolvedMemberName(),
            reportType = reportType,
            severity = severity,
            location = location,
            title = title,
            description = description,
            immediateAction = immediateAction,
            photoBase64 = photoBase64,
            photoCaption = photoCaption
        )
    }

    fun updateSafetyStatus(reportId: String, newStatus: ReportStatus, note: String) =
        runMutation("Report marked ${newStatus.label}") {
            repository.updateSafetyReportStatus(currentUserId, reportId, newStatus, note)
        }

    fun deleteSafetyReport(reportId: String) =
        runMutation("Report deleted") {
            repository.deleteSafetyReport(currentUserId, reportId)
        }

    // Compliance
    fun addComplianceCheck(
        category: ComplianceCategory,
        siteLocation: String,
        permitRef: String,
        passedCount: Int,
        totalCount: Int,
        status: ComplianceStatus,
        notes: String
    ) = runMutation("Compliance audit saved") {
        repository.addComplianceCheck(
            uid = currentUserId,
            inspectorName = resolvedMemberName(),
            category = category,
            siteLocation = siteLocation,
            permitRef = permitRef,
            passedCount = passedCount,
            totalCount = totalCount,
            status = status,
            notes = notes
        )
    }

    fun deleteComplianceCheck(checkId: String) =
        runMutation("Compliance record removed") {
            repository.deleteComplianceCheck(currentUserId, checkId)
        }

    // Tools Tagging
    fun addToolAsset(
        assetCode: String,
        toolName: String,
        category: ToolCategory,
        tagStatus: ToolTagStatus,
        assignedSite: String,
        assignedTo: String,
        conditionNote: String,
        nextDueDate: String,
        photoBase64: String = "",
        photoCaption: String = ""
    ) = runMutation("Tool tagged and saved") {
        repository.addToolAsset(
            uid = currentUserId,
            assetCode = assetCode,
            toolName = toolName,
            category = category,
            tagStatus = tagStatus,
            assignedSite = assignedSite,
            assignedTo = assignedTo,
            inspectedBy = resolvedMemberName(),
            conditionNote = conditionNote,
            nextDueDate = nextDueDate,
            photoBase64 = photoBase64,
            photoCaption = photoCaption
        )
    }

    fun updateToolTag(toolId: String, newTag: ToolTagStatus, conditionNote: String) =
        runMutation("Tag updated to ${newTag.label}") {
            repository.updateToolTag(currentUserId, toolId, newTag, resolvedMemberName(), conditionNote)
        }

    fun deleteToolAsset(toolId: String) =
        runMutation("Tool removed") {
            repository.deleteToolAsset(currentUserId, toolId)
        }

    // SME Dispatch
    fun addDispatch(
        tripCode: String,
        vehicleNo: String,
        mineSite: String,
        benchCode: String,
        driverName: String,
        productGrade: SmeGrade,
        quantityTonnes: Double,
        escortVerified: Boolean,
        notes: String
    ) = runMutation("SME dispatch logged") {
        repository.addDispatch(
            uid = currentUserId,
            operatorName = resolvedMemberName(),
            tripCode = tripCode,
            vehicleNo = vehicleNo,
            mineSite = mineSite,
            benchCode = benchCode,
            driverName = driverName,
            productGrade = productGrade,
            quantityTonnes = quantityTonnes,
            escortVerified = escortVerified,
            notes = notes
        )
    }

    fun advanceDispatch(dispatchId: String, nextStatus: DispatchStatus) =
        runMutation("Trip status: ${nextStatus.label}") {
            repository.advanceDispatchStatus(currentUserId, dispatchId, nextStatus)
        }

    fun deleteDispatch(dispatchId: String) =
        runMutation("Dispatch removed") {
            repository.deleteDispatch(currentUserId, dispatchId)
        }

    // Daily Blast Report, Sales, Invoice & Tata Steel GRN
    fun addBlastReport(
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
    ) = runMutation("Blast & GRN report saved") {
        repository.addBlastReport(
            uid = currentUserId,
            reporterName = resolvedMemberName(),
            blastDate = blastDate,
            mineSite = mineSite,
            benchCode = benchCode,
            suppliedTonnes = suppliedTonnes,
            blastedTonnes = blastedTonnes,
            salesTonnes = salesTonnes,
            saleAmountInr = saleAmountInr,
            invoiceNo = invoiceNo,
            invoiceDate = invoiceDate,
            grnNo = grnNo,
            paymentStatus = paymentStatus,
            paymentRef = paymentRef,
            notes = notes
        )
    }

    fun updateBlastGrnAndPayment(
        reportId: String,
        grnNo: String,
        invoiceNo: String,
        paymentStatus: GrnPaymentStatus,
        paymentRef: String
    ) = runMutation("GRN / Payment updated: ${paymentStatus.label}") {
        repository.updateBlastGrnAndPayment(currentUserId, reportId, grnNo, invoiceNo, paymentStatus, paymentRef)
    }

    fun deleteBlastReport(reportId: String) =
        runMutation("Blast report removed") {
            repository.deleteBlastReport(currentUserId, reportId)
        }

    // Manpower, Attendance, Payroll, PF/ESI & Exit No-Dues / FnF
    fun addManpowerRecord(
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
    ) = runMutation("Manpower record saved · Staff register update hua") {
        repository.addManpowerRecord(
            uid = currentUserId,
            employeeName = employeeName,
            employeeCode = employeeCode,
            designation = designation,
            phone = phone,
            assignedZone = assignedZone,
            joiningDate = joiningDate,
            payMonth = payMonth,
            uanPfNo = uanPfNo,
            esicNo = esicNo,
            daysPresent = daysPresent,
            totalMonthDays = totalMonthDays,
            grossPayInr = grossPayInr,
            pfContributionInr = pfContributionInr,
            esiContributionInr = esiContributionInr,
            netPayInr = netPayInr,
            paymentStatus = paymentStatus,
            employmentStatus = employmentStatus,
            exitDate = exitDate,
            noDuesCleared = noDuesCleared,
            fnfStatus = fnfStatus,
            fnfAmountInr = fnfAmountInr,
            remarks = remarks
        )
    }

    fun updateManpowerSettlement(
        recordId: String,
        paymentStatus: PayrollStatus,
        employmentStatus: EmploymentStatus,
        exitDate: String,
        noDuesCleared: Boolean,
        fnfStatus: FnfStatus,
        fnfAmountInr: Double,
        remarks: String
    ) = runMutation("Payroll / FnF status updated") {
        repository.updateManpowerSettlement(
            uid = currentUserId,
            recordId = recordId,
            paymentStatus = paymentStatus,
            employmentStatus = employmentStatus,
            exitDate = exitDate,
            noDuesCleared = noDuesCleared,
            fnfStatus = fnfStatus,
            fnfAmountInr = fnfAmountInr,
            remarks = remarks
        )
    }

    fun deleteManpowerRecord(recordId: String) =
        runMutation("Manpower record removed") {
            repository.deleteManpowerRecord(currentUserId, recordId)
        }

    // Work Assignments & Notice Flags
    fun addWorkTask(
        assigneeName: String,
        assigneeEmail: String,
        title: String,
        instructions: String,
        frequency: TaskFrequency,
        priority: TaskPriority,
        dueDate: String,
        noticeFlag: Boolean,
        onCreated: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _isSubmitting.value = true
            try {
                val result = repository.addWorkTask(
                    uid = currentUserId,
                    assignedByName = resolvedMemberName(),
                    assigneeName = assigneeName,
                    assigneeEmail = assigneeEmail,
                    title = title,
                    instructions = instructions,
                    frequency = frequency,
                    priority = priority,
                    dueDate = dueDate,
                    noticeFlag = noticeFlag
                )
                result.onSuccess {
                    _events.tryEmit(OpsEvent("Work assigned and notice sent", isError = false))
                    onCreated()
                }.onFailure { err ->
                    _events.tryEmit(OpsEvent(err.userFriendlyMessage(), isError = true))
                }
            } finally {
                _isSubmitting.value = false
            }
        }
    }

    fun updateWorkTaskStatus(taskId: String, nextStatus: TaskStatus) =
        runMutation("Work status: ${nextStatus.label}") {
            repository.updateWorkTaskStatus(currentUserId, taskId, nextStatus)
        }

    fun deleteWorkTask(taskId: String) =
        runMutation("Work notice deleted") {
            repository.deleteWorkTask(currentUserId, taskId)
        }

    // Team Access Control (Admin only)
    fun setMemberAccessStatus(
        targetEmail: String,
        displayName: String,
        jobRole: JobRole,
        status: AccessStatus,
        note: String,
        targetUserId: String = "",
    ) = runMutation(
        when (status) {
            AccessStatus.APPROVED -> "Access approved for $targetEmail"
            AccessStatus.BLOCKED -> "Access blocked for $targetEmail"
            AccessStatus.PENDING -> "Updated status to Pending for $targetEmail"
        }
    ) {
        repository.upsertAllowlistEntry(
            uid = currentUserId,
            targetEmail = targetEmail,
            displayName = displayName,
            jobRole = jobRole,
            status = status,
            note = note,
            adminEmail = currentUserEmail,
            targetUserId = targetUserId,
        )
    }

    fun removeAllowlistEntry(targetEmail: String) =
        runMutation("Removed $targetEmail from access list") {
            repository.deleteAllowlistEntry(currentUserId, targetEmail)
        }

    // Team Chat & Complaints
    fun sendChatMessage(
        messageType: ChatMessageType,
        messageText: String,
        photoBase64: String,
        onSent: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _isSubmitting.value = true
            try {
                val role = JobRole.fromRaw(
                    (myProfile.value as? UiState.Success)?.data?.jobRole ?: JobRole.OPERATOR.code
                )
                val result = repository.sendChatMessage(
                    uid = currentUserId,
                    senderName = resolvedMemberName(),
                    senderJobRole = role,
                    messageType = messageType,
                    messageText = messageText,
                    photoBase64 = photoBase64
                )
                result.onSuccess {
                    onSent()
                }.onFailure { err ->
                    _events.tryEmit(OpsEvent(err.userFriendlyMessage(), isError = true))
                }
            } finally {
                _isSubmitting.value = false
            }
        }
    }

    fun resolveChatComplaint(messageId: String, resolved: Boolean, adminReply: String) =
        runMutation(if (resolved) "Complaint marked resolved" else "Complaint reopened") {
            repository.resolveChatComplaint(currentUserId, messageId, resolved, adminReply)
        }

    fun deleteChatMessage(messageId: String) =
        runMutation("Message deleted") {
            repository.deleteChatMessage(currentUserId, messageId)
        }

    private companion object {
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
