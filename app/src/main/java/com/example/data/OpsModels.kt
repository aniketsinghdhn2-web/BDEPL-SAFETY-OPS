package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

const val SUPERVISOR_EMAIL = "aniketsinghdhn2@gmail.com"

enum class JobRole(val code: String, val label: String) {
    OPERATOR("OPERATOR", "Operator"),
    ENGINEER("ENGINEER", "Engineer"),
    SUPERVISOR("SUPERVISOR", "Supervisor"),
    MANAGER("MANAGER", "Manager"),
    SAFETY_OFFICER("SAFETY_OFFICER", "Safety Officer");

    companion object {
        fun fromRaw(raw: String): JobRole =
            entries.firstOrNull { it.code == raw } ?: OPERATOR
    }
}

enum class IdProofType(val code: String, val label: String, val hint: String) {
    SP_CARD("SP_CARD", "SP Card / Gate Pass", "e.g., SP-2048"),
    WORK_ORDER("WORK_ORDER", "Work Order Copy", "e.g., WO/TSL/2026/089"),
    AADHAAR_MASKED("AADHAAR_MASKED", "Aadhaar Card (Masked)", "Last 4 digits only, e.g., XXXX-1234"),
    COMPANY_ID("COMPANY_ID", "Company ID / Photo ID", "e.g., BDE-014");

    companion object {
        fun fromRaw(raw: String): IdProofType =
            entries.firstOrNull { it.code == raw } ?: SP_CARD
    }
}

enum class AccessStatus(val code: String, val label: String) {
    PENDING("PENDING", "Pending Approval"),
    APPROVED("APPROVED", "Approved"),
    BLOCKED("BLOCKED", "Blocked");

    companion object {
        fun fromRaw(raw: String): AccessStatus =
            entries.firstOrNull { it.code == raw } ?: PENDING
    }
}

fun normalizeEmailId(email: String): String = email.trim().lowercase(Locale.US)

enum class ZoneOption(val code: String, val label: String) {
    PLANT_10KM("PLANT_10KM", "Plant Bay (10 km)"),
    NOAMUNDI("NOAMUNDI", "Noamundi Mine"),
    JODA_EAST("JODA_EAST", "Joda East Mine"),
    KATAMATI("KATAMATI", "Katamati Mine"),
    WEST_BOKARO("WEST_BOKARO", "West Bokaro");

    companion object {
        fun fromRaw(raw: String): ZoneOption =
            entries.firstOrNull { it.code == raw } ?: PLANT_10KM
    }
}

enum class ShiftOption(val code: String, val label: String, val hours: String) {
    SHIFT_A("SHIFT_A", "Shift A", "06:00–14:00"),
    SHIFT_B("SHIFT_B", "Shift B", "14:00–22:00"),
    SHIFT_C("SHIFT_C", "Shift C", "22:00–06:00"),
    GENERAL("GENERAL", "General", "08:30–17:30");

    companion object {
        fun fromRaw(raw: String): ShiftOption =
            entries.firstOrNull { it.code == raw } ?: SHIFT_A
    }
}

enum class SafetyReportType(val code: String, val label: String) {
    NEAR_MISS("NEAR_MISS", "Near Miss"),
    UNSAFE_CONDITION("UNSAFE_CONDITION", "Unsafe Condition"),
    UNSAFE_ACT("UNSAFE_ACT", "Unsafe Act"),
    JCC("JCC", "JCC"),
    MASS_MEETING("MASS_MEETING", "Mass Meeting"),
    INCIDENT("INCIDENT", "Incident");

    companion object {
        fun fromRaw(raw: String): SafetyReportType =
            entries.firstOrNull { it.code == raw } ?: NEAR_MISS
    }
}

enum class SeverityLevel(val code: String, val label: String) {
    LOW("LOW", "Low"),
    MEDIUM("MEDIUM", "Medium"),
    HIGH("HIGH", "High"),
    CRITICAL("CRITICAL", "Critical");

    companion object {
        fun fromRaw(raw: String): SeverityLevel =
            entries.firstOrNull { it.code == raw } ?: MEDIUM
    }
}

enum class ReportStatus(val code: String, val label: String) {
    OPEN("OPEN", "Open"),
    IN_REVIEW("IN_REVIEW", "In Review"),
    CLOSED("CLOSED", "Closed");

    companion object {
        fun fromRaw(raw: String): ReportStatus =
            entries.firstOrNull { it.code == raw } ?: OPEN
    }
}

enum class ComplianceCategory(val code: String, val label: String, val defaultTotalItems: Int) {
    PESO_EXPLOSIVES("PESO_EXPLOSIVES", "PESO Explosives", 10),
    TATA_STEEL_MINES("TATA_STEEL_MINES", "Client Site Safety", 12),
    VEHICLE_FITNESS("VEHICLE_FITNESS", "BMU Vehicle Check", 8),
    MAGAZINE_AUDIT("MAGAZINE_AUDIT", "Magazine Audit", 9),
    PPE_SURVEY("PPE_SURVEY", "PPE Survey", 6);

    companion object {
        fun fromRaw(raw: String): ComplianceCategory =
            entries.firstOrNull { it.code == raw } ?: PESO_EXPLOSIVES
    }
}

enum class ComplianceStatus(val code: String, val label: String) {
    COMPLIANT("COMPLIANT", "Compliant"),
    ACTION_REQUIRED("ACTION_REQUIRED", "Action Req."),
    NON_COMPLIANT("NON_COMPLIANT", "Non-Compliant");

    companion object {
        fun fromRaw(raw: String): ComplianceStatus =
            entries.firstOrNull { it.code == raw } ?: ACTION_REQUIRED
    }
}

enum class ToolCategory(val code: String, val label: String) {
    CHARGING_HOSE("CHARGING_HOSE", "Charging Hose"),
    PUMP_UNIT("PUMP_UNIT", "Pump Unit"),
    GAS_DETECTOR("GAS_DETECTOR", "Gas Detector"),
    EARTHING_KIT("EARTHING_KIT", "Earthing Kit"),
    PPE_KIT("PPE_KIT", "PPE Kit"),
    TESTING_GAUGE("TESTING_GAUGE", "Testing Gauge"),
    VEHICLE_GEAR("VEHICLE_GEAR", "Vehicle Gear");

    companion object {
        fun fromRaw(raw: String): ToolCategory =
            entries.firstOrNull { it.code == raw } ?: CHARGING_HOSE
    }
}

enum class ToolTagStatus(val code: String, val label: String) {
    TAG_OK_GREEN("TAG_OK_GREEN", "Green · Fit"),
    INSPECTION_DUE_AMBER("INSPECTION_DUE_AMBER", "Amber · Due"),
    LOCKED_OUT_RED("LOCKED_OUT_RED", "Red · LOTO");

    fun nextTag(): ToolTagStatus = when (this) {
        TAG_OK_GREEN -> INSPECTION_DUE_AMBER
        INSPECTION_DUE_AMBER -> LOCKED_OUT_RED
        LOCKED_OUT_RED -> TAG_OK_GREEN
    }

    companion object {
        fun fromRaw(raw: String): ToolTagStatus =
            entries.firstOrNull { it.code == raw } ?: TAG_OK_GREEN
    }
}

enum class SmeGrade(val code: String, val label: String) {
    SME_MATRIX("SME_MATRIX", "SME Matrix"),
    BULK_EMULSION("BULK_EMULSION", "Bulk Emulsion"),
    SENSITIZED_SME("SENSITIZED_SME", "Sensitized SME");

    companion object {
        fun fromRaw(raw: String): SmeGrade =
            entries.firstOrNull { it.code == raw } ?: SME_MATRIX
    }
}

enum class DispatchStatus(val code: String, val label: String) {
    DISPATCHED("DISPATCHED", "Dispatched"),
    AT_MINE("AT_MINE", "At Mine"),
    CHARGING_DONE("CHARGING_DONE", "Charged"),
    DELIVERED("DELIVERED", "Delivered");

    fun nextStep(): DispatchStatus? = when (this) {
        DISPATCHED -> AT_MINE
        AT_MINE -> CHARGING_DONE
        CHARGING_DONE -> DELIVERED
        DELIVERED -> null
    }

    companion object {
        fun fromRaw(raw: String): DispatchStatus =
            entries.firstOrNull { it.code == raw } ?: DISPATCHED
    }
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val email: String = "",
    val role: String = "OPERATOR",
    val jobRole: String = JobRole.OPERATOR.code,
    val employeeCode: String = "",
    val spNumber: String = "",
    val workOrderNo: String = "",
    val idProofType: String = "",
    val idProofNumber: String = "",
    val profilePhotoBase64: String = "",
    val idProofPhotoBase64: String = "",
    val onboardingCompleted: Boolean = false,
    val accessStatus: String = AccessStatus.PENDING.code,
    val accessNote: String = "",
    val assignedZone: String = ZoneOption.PLANT_10KM.code,
    val shiftPreference: String = ShiftOption.SHIFT_A.code,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class TeamAllowlistEntry(
    @DocumentId val id: String = "",
    val email: String = "",
    val displayName: String = "",
    val jobRole: String = JobRole.OPERATOR.code,
    val status: String = AccessStatus.APPROVED.code,
    val note: String = "",
    val updatedBy: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class ShiftLog(
    @DocumentId val id: String = "",
    val userId: String = "",
    val memberName: String = "",
    val employeeCode: String = "",
    val shift: String = ShiftOption.SHIFT_A.code,
    val zone: String = ZoneOption.PLANT_10KM.code,
    val shiftDate: String = todayIsoDate(),
    val ppeConfirmed: Boolean = true,
    val status: String = "CHECKED_IN",
    val notes: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class SafetyReport(
    @DocumentId val id: String = "",
    val userId: String = "",
    val reporterName: String = "",
    val reportType: String = SafetyReportType.NEAR_MISS.code,
    val severity: String = SeverityLevel.MEDIUM.code,
    val location: String = "",
    val title: String = "",
    val description: String = "",
    val immediateAction: String = "",
    val supervisorNote: String = "",
    val targetDate: String = "",
    val photoBase64: String = "",
    val photoCaption: String = "",
    val status: String = ReportStatus.OPEN.code,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class ComplianceCheck(
    @DocumentId val id: String = "",
    val userId: String = "",
    val inspectorName: String = "",
    val category: String = ComplianceCategory.PESO_EXPLOSIVES.code,
    val siteLocation: String = "",
    val permitRef: String = "",
    val passedCount: Long = 0L,
    val totalCount: Long = 10L,
    val status: String = ComplianceStatus.COMPLIANT.code,
    val notes: String = "",
    val verifierNote: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class ToolAsset(
    @DocumentId val id: String = "",
    val userId: String = "",
    val assetCode: String = "",
    val toolName: String = "",
    val category: String = ToolCategory.CHARGING_HOSE.code,
    val tagStatus: String = ToolTagStatus.TAG_OK_GREEN.code,
    val assignedSite: String = "",
    val assignedTo: String = "",
    val lastInspectedBy: String = "",
    val conditionNote: String = "",
    val nextDueDate: String = "",
    val photoBase64: String = "",
    val photoCaption: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class SmeDispatch(
    @DocumentId val id: String = "",
    val userId: String = "",
    val operatorName: String = "",
    val tripCode: String = "",
    val vehicleNo: String = "",
    val mineSite: String = "",
    val benchCode: String = "",
    val driverName: String = "",
    val productGrade: String = SmeGrade.SME_MATRIX.code,
    val quantityTonnes: Double = 0.0,
    val escortVerified: Boolean = true,
    val status: String = DispatchStatus.DISPATCHED.code,
    val notes: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

fun todayIsoDate(): String {
    val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
    return sdf.format(Date())
}

fun formatTimestamp(ts: Timestamp?): String {
    val date = ts?.toDate() ?: return "Syncing..."
    val sdf = SimpleDateFormat("dd MMM · HH:mm", Locale.US)
    return sdf.format(date)
}

fun formatShortDate(ts: Timestamp?): String {
    val date = ts?.toDate() ?: return "Just now"
    val sdf = SimpleDateFormat("dd MMM", Locale.US)
    return sdf.format(date)
}

enum class ChatMessageType(val code: String, val label: String) {
    GENERAL("GENERAL", "Chat"),
    UPDATE("UPDATE", "Update"),
    COMPLAINT("COMPLAINT", "Complaint");

    companion object {
        fun fromRaw(raw: String): ChatMessageType =
            entries.firstOrNull { it.code == raw } ?: GENERAL
    }
}

@Keep
@IgnoreExtraProperties
data class TeamChatMessage(
    @DocumentId val id: String = "",
    val userId: String = "",
    val senderName: String = "",
    val senderJobRole: String = JobRole.OPERATOR.code,
    val messageType: String = ChatMessageType.GENERAL.code,
    val messageText: String = "",
    val photoBase64: String = "",
    val resolved: Boolean = false,
    val adminReply: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)
