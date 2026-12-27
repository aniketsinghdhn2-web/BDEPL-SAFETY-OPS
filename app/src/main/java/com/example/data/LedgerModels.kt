package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class GrnPaymentStatus(val code: String, val label: String) {
    PENDING("PENDING", "Pending GRN"),
    GRN_RECEIVED("GRN_RECEIVED", "GRN Received"),
    INVOICED("INVOICED", "Invoiced"),
    PAID("PAID", "Paid");

    fun nextStep(): GrnPaymentStatus? = when (this) {
        PENDING -> GRN_RECEIVED
        GRN_RECEIVED -> INVOICED
        INVOICED -> PAID
        PAID -> null
    }

    companion object {
        fun fromRaw(raw: String): GrnPaymentStatus =
            entries.firstOrNull { it.code == raw } ?: PENDING
    }
}

@Keep
@IgnoreExtraProperties
data class BlastReport(
    @DocumentId val id: String = "",
    val userId: String = "",
    val reporterName: String = "",
    val blastDate: String = todayIsoDate(),
    val mineSite: String = "",
    val benchCode: String = "",
    val suppliedTonnes: Double = 0.0,
    val blastedTonnes: Double = 0.0,
    val salesTonnes: Double = 0.0,
    val saleAmountInr: Double = 0.0,
    val invoiceNo: String = "",
    val invoiceDate: String = "",
    val grnNo: String = "",
    val paymentStatus: String = GrnPaymentStatus.PENDING.code,
    val paymentRef: String = "",
    val notes: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

enum class EmploymentStatus(val code: String, val label: String) {
    ACTIVE("ACTIVE", "Active"),
    NOTICE("NOTICE", "Notice Period"),
    EXITED("EXITED", "Left · Exited");

    companion object {
        fun fromRaw(raw: String): EmploymentStatus =
            entries.firstOrNull { it.code == raw } ?: ACTIVE
    }
}

enum class PayrollStatus(val code: String, val label: String) {
    PENDING("PENDING", "Pending"),
    PAID("PAID", "Paid"),
    HOLD("HOLD", "On Hold");

    companion object {
        fun fromRaw(raw: String): PayrollStatus =
            entries.firstOrNull { it.code == raw } ?: PENDING
    }
}

enum class FnfStatus(val code: String, val label: String) {
    NA("NA", "N/A"),
    PENDING("PENDING", "FnF Pending"),
    SETTLED("SETTLED", "FnF Settled");

    companion object {
        fun fromRaw(raw: String): FnfStatus =
            entries.firstOrNull { it.code == raw } ?: NA
    }
}

@Keep
@IgnoreExtraProperties
data class ManpowerRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val employeeName: String = "",
    val employeeCode: String = "",
    val designation: String = "",
    val phone: String = "",
    val assignedZone: String = ZoneOption.PLANT_10KM.code,
    val joiningDate: String = "",
    val payMonth: String = currentYearMonth(),
    val uanPfNo: String = "",
    val esicNo: String = "",
    val daysPresent: Long = 26L,
    val totalMonthDays: Long = 30L,
    val grossPayInr: Double = 0.0,
    val pfContributionInr: Double = 0.0,
    val esiContributionInr: Double = 0.0,
    val netPayInr: Double = 0.0,
    val paymentStatus: String = PayrollStatus.PENDING.code,
    val employmentStatus: String = EmploymentStatus.ACTIVE.code,
    val exitDate: String = "",
    val noDuesCleared: Boolean = false,
    val fnfStatus: String = FnfStatus.NA.code,
    val fnfAmountInr: Double = 0.0,
    val remarks: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

fun currentYearMonth(): String {
    val sdf = SimpleDateFormat("yyyy-MM", Locale.US)
    return sdf.format(Date())
}

fun formatInr(amount: Double): String =
    String.format(Locale("en", "IN"), "₹%,.0f", amount)

enum class TaskFrequency(val code: String, val label: String) {
    DAILY("DAILY", "Daily"),
    WEEKLY("WEEKLY", "Weekly"),
    ONE_TIME("ONE_TIME", "One-Time");

    companion object {
        fun fromRaw(raw: String): TaskFrequency =
            entries.firstOrNull { it.code == raw } ?: DAILY
    }
}

enum class TaskPriority(val code: String, val label: String) {
    NORMAL("NORMAL", "Normal"),
    HIGH("HIGH", "High"),
    URGENT("URGENT", "Urgent");

    companion object {
        fun fromRaw(raw: String): TaskPriority =
            entries.firstOrNull { it.code == raw } ?: NORMAL
    }
}

enum class TaskStatus(val code: String, val label: String) {
    OPEN("OPEN", "Assigned"),
    IN_PROGRESS("IN_PROGRESS", "Working"),
    DONE("DONE", "Completed");

    companion object {
        fun fromRaw(raw: String): TaskStatus =
            entries.firstOrNull { it.code == raw } ?: OPEN
    }
}

@Keep
@IgnoreExtraProperties
data class WorkTask(
    @DocumentId val id: String = "",
    val userId: String = "",
    val assignedByName: String = "",
    val assigneeName: String = "",
    val assigneeEmail: String = "",
    val title: String = "",
    val instructions: String = "",
    val frequency: String = TaskFrequency.DAILY.code,
    val priority: String = TaskPriority.NORMAL.code,
    val dueDate: String = todayIsoDate(),
    val noticeFlag: Boolean = true,
    val status: String = TaskStatus.OPEN.code,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

