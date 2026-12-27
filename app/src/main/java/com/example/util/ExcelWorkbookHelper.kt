package com.example.util

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import com.example.data.BlastReport
import com.example.data.ComplianceCategory
import com.example.data.ComplianceCheck
import com.example.data.ComplianceStatus
import com.example.data.DispatchStatus
import com.example.data.EmploymentStatus
import com.example.data.FnfStatus
import com.example.data.GrnPaymentStatus
import com.example.data.ManpowerRecord
import com.example.data.MasterRegisterRow
import com.example.data.PayrollStatus
import com.example.data.ReportStatus
import com.example.data.SafetyReport
import com.example.data.SafetyReportType
import com.example.data.SeverityLevel
import com.example.data.ShiftLog
import com.example.data.ShiftOption
import com.example.data.SmeDispatch
import com.example.data.SmeGrade
import com.example.data.TaskFrequency
import com.example.data.TaskPriority
import com.example.data.TaskStatus
import com.example.data.ToolAsset
import com.example.data.ToolCategory
import com.example.data.ToolTagStatus
import com.example.data.WorkTask
import com.example.data.ZoneOption
import com.example.data.buildMasterRegisterRows
import com.example.data.formatTimestamp
import com.example.data.todayIsoDate
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * Generates a real multi-sheet Microsoft Excel (.xlsx) workbook in pure Kotlin
 * with zero external dependencies, plus a single unified Excel-ready CSV (UTF-8 BOM).
 */
object ExcelWorkbookHelper {

    const val MIME_XLSX = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
    const val MIME_CSV = "text/csv"

    private data class SheetSpec(
        val name: String,
        val headers: List<String>,
        val rows: List<List<String>>,
        val colWidths: List<Int>,
    )

    fun defaultXlsxFileName(): String = "BD_SafetyOps_Master_DB_${todayIsoDate()}.xlsx"
    fun defaultMasterCsvFileName(): String = "BD_SafetyOps_Master_Table_${todayIsoDate()}.csv"

    fun buildWorkbookBytes(
        shifts: List<ShiftLog>,
        safety: List<SafetyReport>,
        compliance: List<ComplianceCheck>,
        tools: List<ToolAsset>,
        dispatches: List<SmeDispatch>,
        blastReports: List<BlastReport> = emptyList(),
        manpowerRecords: List<ManpowerRecord> = emptyList(),
        workTasks: List<WorkTask> = emptyList(),
    ): ByteArray {
        val masterRows = buildMasterRegisterRows(shifts, safety, compliance, tools, dispatches, blastReports, manpowerRecords, workTasks)
        val sheets = listOf(
            SheetSpec(
                name = "Master Register",
                headers = listOf(
                    "Record ID", "Module", "Date", "Member / Operator",
                    "Zone / Site", "Ref / Title", "Status", "Tag / Priority",
                    "Details / Notes", "Photo Proof", "Updated At"
                ),
                rows = masterRows.map { r ->
                    listOf(
                        r.id, r.module.label, r.recordDate, r.memberName,
                        r.zoneSite, r.refTitle, r.status, r.priorityOrTag,
                        r.detailsNotes, if (r.photoAttached) "YES" else "NO", r.updatedAtLabel
                    )
                },
                colWidths = listOf(22, 12, 13, 20, 20, 28, 15, 16, 40, 12, 18)
            ),
            SheetSpec(
                name = "Shift Attendance",
                headers = listOf("Date", "Member", "Emp Code", "Shift", "Zone", "PPE", "Status", "Notes", "Check-In"),
                rows = shifts.map {
                    listOf(
                        it.shiftDate, it.memberName, it.employeeCode,
                        ShiftOption.fromRaw(it.shift).label, ZoneOption.fromRaw(it.zone).label,
                        if (it.ppeConfirmed) "YES" else "NO", it.status, it.notes, formatTimestamp(it.createdAt)
                    )
                },
                colWidths = listOf(13, 20, 12, 12, 20, 8, 14, 30, 18)
            ),
            SheetSpec(
                name = "Safety & Near-Miss",
                headers = listOf("Type", "Severity", "Status", "Location", "Title", "Description", "Action", "Photo", "Reporter", "Supervisor Note", "Logged At"),
                rows = safety.map {
                    listOf(
                        SafetyReportType.fromRaw(it.reportType).label,
                        SeverityLevel.fromRaw(it.severity).label,
                        ReportStatus.fromRaw(it.status).label,
                        it.location, it.title, it.description, it.immediateAction,
                        if (it.photoBase64.isNotBlank()) "YES" else "NO",
                        it.reporterName, it.supervisorNote, formatTimestamp(it.createdAt)
                    )
                },
                colWidths = listOf(16, 12, 12, 20, 26, 34, 26, 8, 18, 24, 18)
            ),
            SheetSpec(
                name = "Compliance Audits",
                headers = listOf("Category", "Site", "Permit Ref", "Passed", "Total", "Status", "Inspector", "Notes", "Logged At"),
                rows = compliance.map {
                    listOf(
                        ComplianceCategory.fromRaw(it.category).label,
                        it.siteLocation, it.permitRef, it.passedCount.toString(),
                        it.totalCount.toString(), ComplianceStatus.fromRaw(it.status).label,
                        it.inspectorName, it.notes, formatTimestamp(it.createdAt)
                    )
                },
                colWidths = listOf(20, 20, 16, 10, 10, 16, 18, 30, 18)
            ),
            SheetSpec(
                name = "Tools & Tags",
                headers = listOf("Asset Code", "Tool Name", "Category", "Tag Status", "Site", "Assigned To", "Inspected By", "Next Due", "Condition", "Photo", "Updated"),
                rows = tools.map {
                    listOf(
                        it.assetCode, it.toolName, ToolCategory.fromRaw(it.category).label,
                        ToolTagStatus.fromRaw(it.tagStatus).label, it.assignedSite, it.assignedTo,
                        it.lastInspectedBy, it.nextDueDate, it.conditionNote,
                        if (it.photoBase64.isNotBlank()) "YES" else "NO", formatTimestamp(it.updatedAt)
                    )
                },
                colWidths = listOf(15, 22, 18, 16, 18, 16, 16, 13, 30, 8, 18)
            ),
            SheetSpec(
                name = "SME Dispatch",
                headers = listOf("Trip Code", "Vehicle", "Mine Site", "Bench", "Driver", "Grade", "Qty (MT)", "Escort", "Status", "Operator", "Notes", "Dispatched At"),
                rows = dispatches.map {
                    listOf(
                        it.tripCode, it.vehicleNo, it.mineSite, it.benchCode,
                        it.driverName, SmeGrade.fromRaw(it.productGrade).label,
                        it.quantityTonnes.toString(), if (it.escortVerified) "YES" else "NO",
                        DispatchStatus.fromRaw(it.status).label, it.operatorName, it.notes, formatTimestamp(it.createdAt)
                    )
                },
                colWidths = listOf(14, 15, 18, 12, 18, 16, 10, 9, 13, 18, 28, 18)
            ),
            SheetSpec(
                name = "Blast & GRN",
                headers = listOf(
                    "Blast Date", "Mine Site", "Bench", "Supplied (MT)", "Blasted (MT)",
                    "Sales (MT)", "Sale Amt (INR)", "Invoice No", "Invoice Date",
                    "Customer GRN No", "Payment Status", "Payment Ref", "Reporter", "Notes"
                ),
                rows = blastReports.map { b ->
                    listOf(
                        b.blastDate, b.mineSite, b.benchCode,
                        b.suppliedTonnes.toString(), b.blastedTonnes.toString(),
                        b.salesTonnes.toString(), b.saleAmountInr.toString(),
                        b.invoiceNo, b.invoiceDate, b.grnNo,
                        GrnPaymentStatus.fromRaw(b.paymentStatus).label,
                        b.paymentRef, b.reporterName, b.notes
                    )
                },
                colWidths = listOf(13, 18, 12, 14, 13, 12, 15, 18, 13, 18, 16, 18, 16, 28)
            ),
            SheetSpec(
                name = "Manpower & PF-ESI",
                headers = listOf(
                    "Emp Name", "Emp Code", "Designation", "Phone", "Zone", "Join Date",
                    "Pay Month", "UAN / PF No", "ESIC No", "Days Present", "Total Days",
                    "Gross Pay (INR)", "PF Contrib (INR)", "ESI Contrib (INR)", "Net Pay (INR)",
                    "Pay Status", "Emp Status", "Exit Date", "No-Dues Cleared",
                    "FnF Status", "FnF Amt (INR)", "Remarks"
                ),
                rows = manpowerRecords.map { m ->
                    listOf(
                        m.employeeName, m.employeeCode, m.designation, m.phone,
                        ZoneOption.fromRaw(m.assignedZone).label, m.joiningDate,
                        m.payMonth, m.uanPfNo, m.esicNo,
                        m.daysPresent.toString(), m.totalMonthDays.toString(),
                        m.grossPayInr.toString(), m.pfContributionInr.toString(),
                        m.esiContributionInr.toString(), m.netPayInr.toString(),
                        PayrollStatus.fromRaw(m.paymentStatus).label,
                        EmploymentStatus.fromRaw(m.employmentStatus).label,
                        m.exitDate, if (m.noDuesCleared) "YES" else "NO",
                        FnfStatus.fromRaw(m.fnfStatus).label,
                        m.fnfAmountInr.toString(), m.remarks
                    )
                },
                colWidths = listOf(20, 13, 18, 14, 18, 13, 11, 16, 15, 12, 11, 15, 15, 15, 14, 12, 14, 13, 14, 13, 14, 28)
            ),
            SheetSpec(
                name = "Work & Notices",
                headers = listOf(
                    "Title", "Assignee", "Assignee Email", "Schedule", "Priority",
                    "Due Date", "Notice Flag", "Status", "Assigned By", "Instructions", "Updated At"
                ),
                rows = workTasks.map { w ->
                    listOf(
                        w.title, w.assigneeName, w.assigneeEmail,
                        TaskFrequency.fromRaw(w.frequency).label,
                        TaskPriority.fromRaw(w.priority).label,
                        w.dueDate, if (w.noticeFlag) "FLAGGED" else "NO",
                        TaskStatus.fromRaw(w.status).label,
                        w.assignedByName, w.instructions, formatTimestamp(w.updatedAt ?: w.createdAt)
                    )
                },
                colWidths = listOf(28, 20, 24, 13, 12, 13, 12, 14, 18, 36, 18)
            )
        )

        val baos = ByteArrayOutputStream()
        ZipOutputStream(baos).use { zip ->
            zip.putText("[Content_Types].xml", buildContentTypesXml(sheets.size))
            zip.putText("_rels/.rels", ROOT_RELS_XML)
            zip.putText("xl/workbook.xml", buildWorkbookXml(sheets))
            zip.putText("xl/_rels/workbook.xml.rels", buildWorkbookRelsXml(sheets.size))
            zip.putText("xl/styles.xml", STYLES_XML)
            sheets.forEachIndexed { idx, spec ->
                zip.putText("xl/worksheets/sheet${idx + 1}.xml", buildSheetXml(spec))
            }
        }
        return baos.toByteArray()
    }

    fun buildMasterSingleCsv(rows: List<MasterRegisterRow>): String = buildString {
        // UTF-8 BOM so Microsoft Excel on Windows displays Hinglish/symbols cleanly
        append('\uFEFF')
        appendLine(
            csvRow(
                "Record ID", "Module", "Date", "Member / Operator",
                "Zone / Site", "Ref / Title", "Status", "Tag / Priority",
                "Details / Notes", "Photo Proof", "Updated At"
            )
        )
        rows.forEach { r ->
            appendLine(
                csvRow(
                    r.id, r.module.label, r.recordDate, r.memberName,
                    r.zoneSite, r.refTitle, r.status, r.priorityOrTag,
                    r.detailsNotes, if (r.photoAttached) "YES" else "NO", r.updatedAtLabel
                )
            )
        }
    }

    fun writeBytesToUri(context: Context, uri: Uri, bytes: ByteArray): Result<Unit> = runCatching {
        val stream: OutputStream = context.contentResolver.openOutputStream(uri)
            ?: error("Could not open target file")
        stream.use { it.write(bytes) }
    }

    fun shareWorkbook(
        context: Context,
        shifts: List<ShiftLog>,
        safety: List<SafetyReport>,
        compliance: List<ComplianceCheck>,
        tools: List<ToolAsset>,
        dispatches: List<SmeDispatch>,
        blastReports: List<BlastReport> = emptyList(),
        manpowerRecords: List<ManpowerRecord> = emptyList(),
        workTasks: List<WorkTask> = emptyList(),
    ): Result<Unit> = runCatching {
        val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val file = File(exportDir, defaultXlsxFileName())
        val bytes = buildWorkbookBytes(shifts, safety, compliance, tools, dispatches, blastReports, manpowerRecords, workTasks)
        file.writeBytes(bytes)

        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = MIME_XLSX
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "BD SafetyOps Master Excel Database (${todayIsoDate()})")
            putExtra(
                Intent.EXTRA_TEXT,
                "Black Diamond Explosives — Master Excel Workbook (.xlsx) with 9 sheets (Master Register, Work & Notices, Blast & GRN, Manpower & PF-ESI, + all ops modules)."
            )
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(
            Intent.createChooser(sendIntent, "Share Excel (.xlsx) via WhatsApp, Email or Drive").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        )
    }

    fun shareMasterCsv(context: Context, rows: List<MasterRegisterRow>): Result<Unit> = runCatching {
        val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val file = File(exportDir, defaultMasterCsvFileName())
        file.writeText(buildMasterSingleCsv(rows), Charsets.UTF_8)

        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = MIME_CSV
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "BD SafetyOps Single Master Table CSV (${todayIsoDate()})")
            putExtra(Intent.EXTRA_TEXT, "All BD SafetyOps logs & inquiries combined in one single table CSV.")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(
            Intent.createChooser(sendIntent, "Share Master Table CSV").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        )
    }

    private fun ZipOutputStream.putText(entryName: String, content: String) {
        putNextEntry(ZipEntry(entryName))
        write(content.toByteArray(Charsets.UTF_8))
        closeEntry()
    }

    private fun buildContentTypesXml(sheetCount: Int): String = buildString {
        append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
        append("""<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">""")
        append("""<Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>""")
        append("""<Default Extension="xml" ContentType="application/xml"/>""")
        append("""<Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>""")
        append("""<Override PartName="/xl/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml"/>""")
        for (i in 1..sheetCount) {
            append("""<Override PartName="/xl/worksheets/sheet$i.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>""")
        }
        append("</Types>")
    }

    private fun buildWorkbookXml(sheets: List<SheetSpec>): String = buildString {
        append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
        append("""<workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">""")
        append("<sheets>")
        sheets.forEachIndexed { idx, spec ->
            val safeName = xmlEscape(spec.name.take(31))
            append("""<sheet name="$safeName" sheetId="${idx + 1}" r:id="rId${idx + 1}"/>""")
        }
        append("</sheets></workbook>")
    }

    private fun buildWorkbookRelsXml(sheetCount: Int): String = buildString {
        append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
        append("""<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">""")
        for (i in 1..sheetCount) {
            append("""<Relationship Id="rId$i" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet$i.xml"/>""")
        }
        append("""<Relationship Id="rId${sheetCount + 1}" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles" Target="styles.xml"/>""")
        append("</Relationships>")
    }

    private fun buildSheetXml(spec: SheetSpec): String = buildString {
        val lastCol = colRef(spec.headers.size - 1)
        val lastRow = (spec.rows.size + 1).coerceAtLeast(1)

        append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
        append("""<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">""")
        // Freeze header row
        append("""<sheetViews><sheetView workbookViewId="0"><pane ySplit="1" topLeftCell="A2" activePane="bottomLeft" state="frozen"/></sheetView></sheetViews>""")
        // Column widths
        append("<cols>")
        spec.colWidths.forEachIndexed { idx, width ->
            append("""<col min="${idx + 1}" max="${idx + 1}" width="$width" customWidth="1"/>""")
        }
        append("</cols>")
        append("<sheetData>")

        // Header row (style 1 = bold white on slate header)
        append("""<row r="1" ht="24" customHeight="1">""")
        spec.headers.forEachIndexed { c, header ->
            val ref = "${colRef(c)}1"
            append("""<c r="$ref" s="1" t="inlineStr"><is><t>${xmlEscape(header)}</t></is></c>""")
        }
        append("</row>")

        // Data rows (style 0 = regular wrapped text)
        spec.rows.forEachIndexed { rIdx, cols ->
            val rowNum = rIdx + 2
            append("""<row r="$rowNum">""")
            cols.forEachIndexed { cIdx, raw ->
                val ref = "${colRef(cIdx)}$rowNum"
                val safe = sanitizeFormula(raw.replace("\r\n", " ").replace("\n", " ").replace("\r", " "))
                append("""<c r="$ref" s="2" t="inlineStr"><is><t xml:space="preserve">${xmlEscape(safe)}</t></is></c>""")
            }
            append("</row>")
        }

        append("</sheetData>")
        append("""<autoFilter ref="A1:$lastCol$lastRow"/>""")
        append("</worksheet>")
    }

    private fun colRef(index: Int): String {
        var i = index
        val sb = StringBuilder()
        while (i >= 0) {
            sb.insert(0, ('A' + (i % 26)))
            i = (i / 26) - 1
        }
        return sb.toString()
    }

    private fun sanitizeFormula(value: String): String =
        if (value.isNotEmpty() && value[0] in charArrayOf('=', '+', '-', '@', '\t')) "'$value" else value

    private fun xmlEscape(raw: String): String = buildString(raw.length) {
        for (ch in raw) {
            // Strip illegal XML 1.0 control characters
            if (ch == '\t' || ch == '\n' || ch == '\r' || ch.code in 0x20..0xD7FF || ch.code in 0xE000..0xFFFD) {
                when (ch) {
                    '&' -> append("&amp;")
                    '<' -> append("&lt;")
                    '>' -> append("&gt;")
                    '"' -> append("&quot;")
                    '\'' -> append("&apos;")
                    else -> append(ch)
                }
            }
        }
    }

    private fun csvRow(vararg cols: String): String = cols.joinToString(",") { raw ->
        val clean = sanitizeFormula(raw.replace("\r\n", " ").replace("\n", " ").replace("\r", " "))
        "\"${clean.replace("\"", "\"\"")}\""
    }

    private const val ROOT_RELS_XML =
        """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""" +
            """<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">""" +
            """<Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/>""" +
            """</Relationships>"""

    private const val STYLES_XML =
        """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""" +
            """<styleSheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">""" +
            """<fonts count="2">""" +
            """<font><sz val="10"/><color rgb="FF0F172A"/><name val="Calibri"/></font>""" +
            """<font><b/><sz val="11"/><color rgb="FFFFFFFF"/><name val="Calibri"/></font>""" +
            """</fonts>""" +
            """<fills count="3">""" +
            """<fill><patternFill patternType="none"/></fill>""" +
            """<fill><patternFill patternType="gray125"/></fill>""" +
            """<fill><patternFill patternType="solid"><fgColor rgb="FF141D26"/><bgColor indexed="64"/></patternFill></fill>""" +
            """</fills>""" +
            """<borders count="2">""" +
            """<border><left/><right/><top/><bottom/><diagonal/></border>""" +
            """<border><left style="thin"><color rgb="FFCBD5E1"/></left><right style="thin"><color rgb="FFCBD5E1"/></right><top style="thin"><color rgb="FFCBD5E1"/></top><bottom style="thin"><color rgb="FFCBD5E1"/></bottom><diagonal/></border>""" +
            """</borders>""" +
            """<cellStyleXfs count="1"><xf numFmtId="0" fontId="0" fillId="0" borderId="0"/></cellStyleXfs>""" +
            """<cellXfs count="3">""" +
            """<xf numFmtId="0" fontId="0" fillId="0" borderId="0" xfId="0"/>""" +
            """<xf numFmtId="0" fontId="1" fillId="2" borderId="1" xfId="0" applyFont="1" applyFill="1" applyBorder="1" applyAlignment="1"><alignment vertical="center" wrapText="1"/></xf>""" +
            """<xf numFmtId="0" fontId="0" fillId="0" borderId="1" xfId="0" applyBorder="1" applyAlignment="1"><alignment vertical="top" wrapText="1"/></xf>""" +
            """</cellXfs>""" +
            """</styleSheet>"""
}
