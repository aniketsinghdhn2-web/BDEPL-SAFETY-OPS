package com.example.data

import com.google.firebase.Timestamp
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

enum class MasterModule(val code: String, val label: String) {
    ALL("ALL", "All"),
    SHIFT("SHIFT", "Shift"),
    SAFETY("SAFETY", "Safety"),
    COMPLIANCE("COMPLIANCE", "Audit"),
    TOOLS("TOOLS", "Tools"),
    DISPATCH("DISPATCH", "Dispatch"),
    BLAST("BLAST", "Blast/GRN"),
    MANPOWER("MANPOWER", "Manpower"),
    WORK("WORK", "Work Notice"),
}

/**
 * Unified flat row combining all BD SafetyOps inquiries and operational logs
 * into ONE single spreadsheet/database table (`master_register`).
 */
data class MasterRegisterRow(
    val id: String,
    val userId: String,
    val module: MasterModule,
    val recordDate: String,
    val memberName: String,
    val zoneSite: String,
    val refTitle: String,
    val status: String,
    val priorityOrTag: String,
    val detailsNotes: String,
    val photoAttached: Boolean,
    val sortTimeMs: Long,
    val updatedAtLabel: String,
    val updatedAtIsoUtc: String,
)

private fun isoDateOf(ts: Timestamp?): String {
    val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
    return sdf.format(ts?.toDate() ?: java.util.Date())
}

private fun isoUtcOf(ts: Timestamp?): String {
    val sdf = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).apply {
        timeZone = TimeZone.getTimeZone("UTC")
    }
    return sdf.format(ts?.toDate() ?: java.util.Date())
}

fun buildMasterRegisterRows(
    shifts: List<ShiftLog>,
    safety: List<SafetyReport>,
    compliance: List<ComplianceCheck>,
    tools: List<ToolAsset>,
    dispatches: List<SmeDispatch>,
    blastReports: List<BlastReport> = emptyList(),
    manpowerRecords: List<ManpowerRecord> = emptyList(),
    workTasks: List<WorkTask> = emptyList(),
): List<MasterRegisterRow> {
    val rows = mutableListOf<MasterRegisterRow>()

    shifts.forEach { s ->
        val rawId = s.id.ifBlank { "${s.userId}_${s.shiftDate}_${s.createdAt?.seconds ?: 0L}" }
        val shiftOpt = ShiftOption.fromRaw(s.shift)
        val zoneOpt = ZoneOption.fromRaw(s.zone)
        val ts = s.updatedAt ?: s.createdAt
        rows.add(
            MasterRegisterRow(
                id = "SHIFT_$rawId",
                userId = s.userId,
                module = MasterModule.SHIFT,
                recordDate = s.shiftDate.ifBlank { isoDateOf(ts) },
                memberName = s.memberName.ifBlank { "Member" },
                zoneSite = zoneOpt.label,
                refTitle = "${shiftOpt.label}${if (s.employeeCode.isNotBlank()) " · ${s.employeeCode}" else ""}",
                status = s.status,
                priorityOrTag = if (s.ppeConfirmed) "PPE YES" else "PPE NO",
                detailsNotes = s.notes.ifBlank { "Daily attendance check-in" },
                photoAttached = false,
                sortTimeMs = ts?.toDate()?.time ?: 0L,
                updatedAtLabel = formatTimestamp(ts),
                updatedAtIsoUtc = isoUtcOf(ts),
            )
        )
    }

    safety.forEach { r ->
        val rawId = r.id.ifBlank { "${r.userId}_${r.title.hashCode()}" }
        val ts = r.updatedAt ?: r.createdAt
        val noteParts = buildList {
            if (r.description.isNotBlank()) add(r.description)
            if (r.immediateAction.isNotBlank()) add("Action: ${r.immediateAction}")
            if (r.supervisorNote.isNotBlank()) add("Sup: ${r.supervisorNote}")
            if (r.photoCaption.isNotBlank()) add("Photo: ${r.photoCaption}")
        }
        rows.add(
            MasterRegisterRow(
                id = "SAFETY_$rawId",
                userId = r.userId,
                module = MasterModule.SAFETY,
                recordDate = r.targetDate.ifBlank { isoDateOf(r.createdAt ?: ts) },
                memberName = r.reporterName.ifBlank { "Member" },
                zoneSite = r.location.ifBlank { "Plant / Mine" },
                refTitle = "${SafetyReportType.fromRaw(r.reportType).label}: ${r.title}",
                status = ReportStatus.fromRaw(r.status).label,
                priorityOrTag = SeverityLevel.fromRaw(r.severity).label,
                detailsNotes = noteParts.joinToString(" | "),
                photoAttached = r.photoBase64.isNotBlank(),
                sortTimeMs = ts?.toDate()?.time ?: 0L,
                updatedAtLabel = formatTimestamp(ts),
                updatedAtIsoUtc = isoUtcOf(ts),
            )
        )
    }

    compliance.forEach { c ->
        val rawId = c.id.ifBlank { "${c.userId}_${c.permitRef.hashCode()}" }
        val ts = c.updatedAt ?: c.createdAt
        val noteParts = buildList {
            add("Score: ${c.passedCount}/${c.totalCount}")
            if (c.permitRef.isNotBlank()) add("Ref: ${c.permitRef}")
            if (c.notes.isNotBlank()) add(c.notes)
            if (c.verifierNote.isNotBlank()) add("Verifier: ${c.verifierNote}")
        }
        rows.add(
            MasterRegisterRow(
                id = "AUDIT_$rawId",
                userId = c.userId,
                module = MasterModule.COMPLIANCE,
                recordDate = isoDateOf(c.createdAt ?: ts),
                memberName = c.inspectorName.ifBlank { "Inspector" },
                zoneSite = c.siteLocation.ifBlank { "Plant / Mine" },
                refTitle = ComplianceCategory.fromRaw(c.category).label,
                status = ComplianceStatus.fromRaw(c.status).label,
                priorityOrTag = "${c.passedCount}/${c.totalCount}",
                detailsNotes = noteParts.joinToString(" | "),
                photoAttached = false,
                sortTimeMs = ts?.toDate()?.time ?: 0L,
                updatedAtLabel = formatTimestamp(ts),
                updatedAtIsoUtc = isoUtcOf(ts),
            )
        )
    }

    tools.forEach { t ->
        val rawId = t.id.ifBlank { "${t.userId}_${t.assetCode.hashCode()}" }
        val ts = t.updatedAt ?: t.createdAt
        val noteParts = buildList {
            add(ToolCategory.fromRaw(t.category).label)
            if (t.assignedTo.isNotBlank()) add("With: ${t.assignedTo}")
            if (t.nextDueDate.isNotBlank()) add("Due: ${t.nextDueDate}")
            if (t.conditionNote.isNotBlank()) add(t.conditionNote)
        }
        rows.add(
            MasterRegisterRow(
                id = "TOOL_$rawId",
                userId = t.userId,
                module = MasterModule.TOOLS,
                recordDate = t.nextDueDate.ifBlank { isoDateOf(ts) },
                memberName = t.lastInspectedBy.ifBlank { t.assignedTo.ifBlank { "Team" } },
                zoneSite = t.assignedSite.ifBlank { "Tool Room" },
                refTitle = "${t.assetCode} · ${t.toolName}",
                status = ToolTagStatus.fromRaw(t.tagStatus).label,
                priorityOrTag = ToolTagStatus.fromRaw(t.tagStatus).code.removePrefix("TAG_"),
                detailsNotes = noteParts.joinToString(" | "),
                photoAttached = t.photoBase64.isNotBlank(),
                sortTimeMs = ts?.toDate()?.time ?: 0L,
                updatedAtLabel = formatTimestamp(ts),
                updatedAtIsoUtc = isoUtcOf(ts),
            )
        )
    }

    dispatches.forEach { d ->
        val rawId = d.id.ifBlank { "${d.userId}_${d.tripCode.hashCode()}" }
        val ts = d.updatedAt ?: d.createdAt
        val noteParts = buildList {
            add("${d.quantityTonnes} MT ${SmeGrade.fromRaw(d.productGrade).label}")
            if (d.vehicleNo.isNotBlank()) add("Veh: ${d.vehicleNo}")
            if (d.driverName.isNotBlank()) add("Driver: ${d.driverName}")
            if (d.benchCode.isNotBlank()) add("Bench: ${d.benchCode}")
            add(if (d.escortVerified) "Escort YES" else "Escort NO")
            if (d.notes.isNotBlank()) add(d.notes)
        }
        rows.add(
            MasterRegisterRow(
                id = "DISP_$rawId",
                userId = d.userId,
                module = MasterModule.DISPATCH,
                recordDate = isoDateOf(d.createdAt ?: ts),
                memberName = d.operatorName.ifBlank { "Operator" },
                zoneSite = d.mineSite.ifBlank { "Customer Site" },
                refTitle = "${d.tripCode} · ${d.vehicleNo}",
                status = DispatchStatus.fromRaw(d.status).label,
                priorityOrTag = "${d.quantityTonnes} MT",
                detailsNotes = noteParts.joinToString(" | "),
                photoAttached = false,
                sortTimeMs = ts?.toDate()?.time ?: 0L,
                updatedAtLabel = formatTimestamp(ts),
                updatedAtIsoUtc = isoUtcOf(ts),
            )
        )
    }

    blastReports.forEach { b ->
        val rawId = b.id.ifBlank { "${b.userId}_${b.blastDate}_${b.invoiceNo.hashCode()}" }
        val ts = b.updatedAt ?: b.createdAt
        val noteParts = buildList {
            add("Supplied: ${b.suppliedTonnes} MT | Blasted: ${b.blastedTonnes} MT | Sale: ${b.salesTonnes} MT")
            if (b.saleAmountInr > 0) add("Amt: ${formatInr(b.saleAmountInr)}")
            if (b.invoiceNo.isNotBlank()) add("Inv: ${b.invoiceNo}")
            if (b.grnNo.isNotBlank()) add("GRN: ${b.grnNo}")
            if (b.paymentRef.isNotBlank()) add("PayRef: ${b.paymentRef}")
            if (b.notes.isNotBlank()) add(b.notes)
        }
        rows.add(
            MasterRegisterRow(
                id = "BLAST_$rawId",
                userId = b.userId,
                module = MasterModule.BLAST,
                recordDate = b.blastDate.ifBlank { isoDateOf(ts) },
                memberName = b.reporterName.ifBlank { "Operator" },
                zoneSite = "${b.mineSite}${if (b.benchCode.isNotBlank()) " · ${b.benchCode}" else ""}",
                refTitle = buildString {
                    if (b.invoiceNo.isNotBlank()) append("Inv ${b.invoiceNo}") else append("Blast Report")
                    if (b.grnNo.isNotBlank()) append(" · GRN ${b.grnNo}")
                },
                status = GrnPaymentStatus.fromRaw(b.paymentStatus).label,
                priorityOrTag = "${b.blastedTonnes} MT",
                detailsNotes = noteParts.joinToString(" | "),
                photoAttached = false,
                sortTimeMs = ts?.toDate()?.time ?: 0L,
                updatedAtLabel = formatTimestamp(ts),
                updatedAtIsoUtc = isoUtcOf(ts),
            )
        )
    }

    manpowerRecords.forEach { m ->
        val rawId = m.id.ifBlank { "${m.userId}_${m.employeeCode.hashCode()}_${m.payMonth}" }
        val ts = m.updatedAt ?: m.createdAt
        val noteParts = buildList {
            add("Att: ${m.daysPresent}/${m.totalMonthDays}")
            add("Gross: ${formatInr(m.grossPayInr)} | PF: ${formatInr(m.pfContributionInr)} | ESI: ${formatInr(m.esiContributionInr)} | Net: ${formatInr(m.netPayInr)}")
            if (m.uanPfNo.isNotBlank()) add("UAN: ${m.uanPfNo}")
            if (m.esicNo.isNotBlank()) add("ESIC: ${m.esicNo}")
            if (m.employmentStatus == EmploymentStatus.EXITED.code || m.exitDate.isNotBlank()) {
                add("Exit: ${m.exitDate.ifBlank { "Yes" }} | No-Dues: ${if (m.noDuesCleared) "YES" else "NO"} | FnF: ${FnfStatus.fromRaw(m.fnfStatus).label} (${formatInr(m.fnfAmountInr)})")
            }
            if (m.remarks.isNotBlank()) add(m.remarks)
        }
        rows.add(
            MasterRegisterRow(
                id = "EMP_$rawId",
                userId = m.userId,
                module = MasterModule.MANPOWER,
                recordDate = "${m.payMonth}-01",
                memberName = m.employeeName.ifBlank { "Employee" },
                zoneSite = ZoneOption.fromRaw(m.assignedZone).label,
                refTitle = "${m.employeeCode.ifBlank { "EMP" }} · ${m.designation.ifBlank { "Staff" }}",
                status = "${EmploymentStatus.fromRaw(m.employmentStatus).label} / ${PayrollStatus.fromRaw(m.paymentStatus).label}",
                priorityOrTag = formatInr(m.netPayInr),
                detailsNotes = noteParts.joinToString(" | "),
                photoAttached = false,
                sortTimeMs = ts?.toDate()?.time ?: 0L,
                updatedAtLabel = formatTimestamp(ts),
                updatedAtIsoUtc = isoUtcOf(ts),
            )
        )
    }

    workTasks.forEach { w ->
        val rawId = w.id.ifBlank { "${w.userId}_${w.title.hashCode()}_${w.dueDate}" }
        val ts = w.updatedAt ?: w.createdAt
        val noteParts = buildList {
            add("Schedule: ${TaskFrequency.fromRaw(w.frequency).label}")
            if (w.noticeFlag) add("FLAGGED NOTICE")
            if (w.assigneeEmail.isNotBlank()) add("Email: ${w.assigneeEmail}")
            if (w.assignedByName.isNotBlank()) add("By: ${w.assignedByName}")
            if (w.instructions.isNotBlank()) add(w.instructions)
        }
        rows.add(
            MasterRegisterRow(
                id = "WORK_$rawId",
                userId = w.userId,
                module = MasterModule.WORK,
                recordDate = w.dueDate.ifBlank { isoDateOf(ts) },
                memberName = w.assigneeName.ifBlank { w.assigneeEmail.ifBlank { "Officer" } },
                zoneSite = if (w.noticeFlag) "App Notice" else "Assigned Task",
                refTitle = "${TaskFrequency.fromRaw(w.frequency).label}: ${w.title}",
                status = TaskStatus.fromRaw(w.status).label,
                priorityOrTag = TaskPriority.fromRaw(w.priority).label,
                detailsNotes = noteParts.joinToString(" | "),
                photoAttached = false,
                sortTimeMs = ts?.toDate()?.time ?: 0L,
                updatedAtLabel = formatTimestamp(ts),
                updatedAtIsoUtc = isoUtcOf(ts),
            )
        )
    }

    return rows.sortedByDescending { it.sortTimeMs }
}
