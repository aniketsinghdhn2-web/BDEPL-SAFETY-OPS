package com.example.util

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import com.example.data.ComplianceCategory
import com.example.data.ComplianceCheck
import com.example.data.ComplianceStatus
import com.example.data.DispatchStatus
import com.example.data.ReportStatus
import com.example.data.SafetyReport
import com.example.data.SafetyReportType
import com.example.data.SeverityLevel
import com.example.data.ShiftLog
import com.example.data.ShiftOption
import com.example.data.SmeDispatch
import com.example.data.SmeGrade
import com.example.data.ToolAsset
import com.example.data.ToolCategory
import com.example.data.ToolTagStatus
import com.example.data.ZoneOption
import com.example.data.formatTimestamp
import com.example.data.todayIsoDate
import java.io.File

object CsvExportHelper {

    private fun csvEscape(raw: String): String {
        val trimmed = raw.replace("\r\n", " ").replace("\n", " ").replace("\r", " ")
        // Neutralize spreadsheet formula injection (CSV injection)
        val safe = if (trimmed.isNotEmpty() && trimmed[0] in charArrayOf('=', '+', '-', '@', '\t')) {
            "'$trimmed"
        } else {
            trimmed
        }
        return "\"${safe.replace("\"", "\"\"")}\""
    }

    private fun row(vararg cols: String): String = cols.joinToString(",") { csvEscape(it) }

    fun buildShiftCsv(logs: List<ShiftLog>): String = buildString {
        appendLine(row("Date", "Member", "EmpCode", "Shift", "Zone", "PPE Confirmed", "Status", "Notes", "Check-In Time"))
        logs.forEach {
            appendLine(
                row(
                    it.shiftDate,
                    it.memberName,
                    it.employeeCode,
                    ShiftOption.fromRaw(it.shift).label,
                    ZoneOption.fromRaw(it.zone).label,
                    if (it.ppeConfirmed) "YES" else "NO",
                    it.status,
                    it.notes,
                    formatTimestamp(it.createdAt)
                )
            )
        }
    }

    fun buildSafetyCsv(reports: List<SafetyReport>): String = buildString {
        appendLine(row("Type", "Severity", "Status", "Location", "Title", "Description", "Immediate Action", "Photo Attached", "Photo Note", "Reporter", "Supervisor Note", "Logged At"))
        reports.forEach {
            appendLine(
                row(
                    SafetyReportType.fromRaw(it.reportType).label,
                    SeverityLevel.fromRaw(it.severity).label,
                    ReportStatus.fromRaw(it.status).label,
                    it.location,
                    it.title,
                    it.description,
                    it.immediateAction,
                    if (it.photoBase64.isNotBlank()) "YES" else "NO",
                    it.photoCaption,
                    it.reporterName,
                    it.supervisorNote,
                    formatTimestamp(it.createdAt)
                )
            )
        }
    }

    fun buildComplianceCsv(checks: List<ComplianceCheck>): String = buildString {
        appendLine(row("Category", "Site", "Permit Ref", "Passed", "Total", "Status", "Inspector", "Notes", "Logged At"))
        checks.forEach {
            appendLine(
                row(
                    ComplianceCategory.fromRaw(it.category).label,
                    it.siteLocation,
                    it.permitRef,
                    it.passedCount.toString(),
                    it.totalCount.toString(),
                    ComplianceStatus.fromRaw(it.status).label,
                    it.inspectorName,
                    it.notes,
                    formatTimestamp(it.createdAt)
                )
            )
        }
    }

    fun buildToolsCsv(tools: List<ToolAsset>): String = buildString {
        appendLine(row("Asset Code", "Tool Name", "Category", "Tag Status", "Site", "Assigned To", "Last Inspected By", "Next Due", "Condition Note", "Photo Attached", "Updated At"))
        tools.forEach {
            appendLine(
                row(
                    it.assetCode,
                    it.toolName,
                    ToolCategory.fromRaw(it.category).label,
                    ToolTagStatus.fromRaw(it.tagStatus).label,
                    it.assignedSite,
                    it.assignedTo,
                    it.lastInspectedBy,
                    it.nextDueDate,
                    it.conditionNote,
                    if (it.photoBase64.isNotBlank()) "YES" else "NO",
                    formatTimestamp(it.updatedAt)
                )
            )
        }
    }

    fun buildDispatchCsv(dispatches: List<SmeDispatch>): String = buildString {
        appendLine(row("Trip Code", "Vehicle No", "Mine Site", "Bench", "Driver", "Grade", "Quantity (MT)", "Escort Verified", "Status", "Operator", "Notes", "Dispatched At"))
        dispatches.forEach {
            appendLine(
                row(
                    it.tripCode,
                    it.vehicleNo,
                    it.mineSite,
                    it.benchCode,
                    it.driverName,
                    SmeGrade.fromRaw(it.productGrade).label,
                    it.quantityTonnes.toString(),
                    if (it.escortVerified) "YES" else "NO",
                    DispatchStatus.fromRaw(it.status).label,
                    it.operatorName,
                    it.notes,
                    formatTimestamp(it.createdAt)
                )
            )
        }
    }

    fun buildFullPackCsv(
        shifts: List<ShiftLog>,
        safety: List<SafetyReport>,
        compliance: List<ComplianceCheck>,
        tools: List<ToolAsset>,
        dispatches: List<SmeDispatch>
    ): String = buildString {
        appendLine("Black Diamond Explosives Pvt. Ltd. (BDEPL) - Safety & SME Operations Pack (${todayIsoDate()})")
        appendLine()
        appendLine("=== SHIFT ATTENDANCE ===")
        append(buildShiftCsv(shifts))
        appendLine()
        appendLine("=== SAFETY & NEAR MISS REPORTS ===")
        append(buildSafetyCsv(safety))
        appendLine()
        appendLine("=== COMPLIANCE AUDITS ===")
        append(buildComplianceCsv(compliance))
        appendLine()
        appendLine("=== TOOLS & EQUIPMENT TAGGING ===")
        append(buildToolsCsv(tools))
        appendLine()
        appendLine("=== SME EXPLOSIVES DISPATCH ===")
        append(buildDispatchCsv(dispatches))
    }

    fun shareCsv(context: Context, fileNamePrefix: String, subject: String, csvContent: String): Result<Unit> {
        return try {
            val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
            val safePrefix = fileNamePrefix.replace(Regex("[^a-zA-Z0-9_-]"), "_")
            val file = File(exportDir, "${safePrefix}_${todayIsoDate()}.csv")
            file.writeText(csvContent, Charsets.UTF_8)

            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )
            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                type = "text/csv"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, subject)
                putExtra(Intent.EXTRA_TEXT, "$subject — Black Diamond Explosives (BD SafetyOps)")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = Intent.createChooser(sendIntent, "Share CSV via WhatsApp or Email").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
