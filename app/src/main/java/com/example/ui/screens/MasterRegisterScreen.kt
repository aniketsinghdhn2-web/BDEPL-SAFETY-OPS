package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.SaveAlt
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material.icons.filled.ViewAgenda
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.BlastReport
import com.example.data.ComplianceCheck
import com.example.data.ManpowerRecord
import com.example.data.MasterModule
import com.example.data.MasterRegisterRow
import com.example.data.SafetyReport
import com.example.data.ShiftLog
import com.example.data.SmeDispatch
import com.example.data.ToolAsset
import com.example.data.WorkTask
import com.example.data.buildMasterRegisterRows
import com.example.ui.components.BadgeTone
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.StatusBadge
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.util.ExcelWorkbookHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun MasterRegisterScreen(
    shifts: List<ShiftLog>,
    safety: List<SafetyReport>,
    compliance: List<ComplianceCheck>,
    tools: List<ToolAsset>,
    dispatches: List<SmeDispatch>,
    blastReports: List<BlastReport> = emptyList(),
    manpowerRecords: List<ManpowerRecord> = emptyList(),
    workTasks: List<WorkTask> = emptyList(),
    onBack: () -> Unit,
    onFeedback: (String) -> Unit,
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var selectedModule by rememberSaveable { mutableStateOf(MasterModule.ALL) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var tableMode by rememberSaveable { mutableStateOf(true) }

    val allRows = remember(shifts, safety, compliance, tools, dispatches, blastReports, manpowerRecords, workTasks) {
        buildMasterRegisterRows(shifts, safety, compliance, tools, dispatches, blastReports, manpowerRecords, workTasks)
    }

    val filteredRows = remember(allRows, selectedModule, searchQuery) {
        val q = searchQuery.trim().lowercase()
        allRows.filter { row ->
            val moduleMatches = selectedModule == MasterModule.ALL || row.module == selectedModule
            val queryMatches = q.isEmpty() ||
                row.memberName.lowercase().contains(q) ||
                row.refTitle.lowercase().contains(q) ||
                row.zoneSite.lowercase().contains(q) ||
                row.status.lowercase().contains(q) ||
                row.detailsNotes.lowercase().contains(q) ||
                row.recordDate.lowercase().contains(q)
            moduleMatches && queryMatches
        }
    }

    val saveXlsxLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument(ExcelWorkbookHelper.MIME_XLSX)
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val result = withContext(Dispatchers.IO) {
                    val bytes = ExcelWorkbookHelper.buildWorkbookBytes(
                        shifts, safety, compliance, tools, dispatches, blastReports, manpowerRecords, workTasks
                    )
                    ExcelWorkbookHelper.writeBytesToUri(context, uri, bytes)
                }
                result.onSuccess {
                    onFeedback("Excel file saved (.xlsx) · System par khol sakte hain")
                }.onFailure {
                    onFeedback("Save failed: ${it.localizedMessage}")
                }
            }
        }
    }

    val saveCsvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument(ExcelWorkbookHelper.MIME_CSV)
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val result = withContext(Dispatchers.IO) {
                    val csv = ExcelWorkbookHelper.buildMasterSingleCsv(allRows)
                    ExcelWorkbookHelper.writeBytesToUri(context, uri, csv.toByteArray(Charsets.UTF_8))
                }
                result.onSuccess {
                    onFeedback("Single Master CSV saved · Excel ready")
                }.onFailure {
                    onFeedback("Save failed: ${it.localizedMessage}")
                }
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 1040.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Top Header & Export Actions
            item {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = MaterialTheme.shapes.large,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                IconButton(
                                    onClick = onBack,
                                    modifier = Modifier.testTag("master_back_button")
                                ) {
                                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                                }
                                Column {
                                    Text(
                                        text = "Master Sheet · Ek Database",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "${allRows.size} total records · Ready for Excel / PC",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            IconButton(
                                onClick = { tableMode = !tableMode },
                                modifier = Modifier.testTag("master_toggle_view_button")
                            ) {
                                Icon(
                                    imageVector = if (tableMode) Icons.Filled.ViewAgenda else Icons.Filled.TableChart,
                                    contentDescription = if (tableMode) "Switch to card view" else "Switch to table view",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = { saveXlsxLauncher.launch(ExcelWorkbookHelper.defaultXlsxFileName()) },
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("master_save_xlsx_button")
                            ) {
                                Icon(Icons.Filled.SaveAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Save .xlsx", maxLines = 1)
                            }
                            OutlinedButton(
                                onClick = {
                                    ExcelWorkbookHelper.shareWorkbook(
                                        context, shifts, safety, compliance, tools, dispatches, blastReports, manpowerRecords, workTasks
                                    ).onFailure { onFeedback("Share failed: ${it.localizedMessage}") }
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("master_share_xlsx_button")
                            ) {
                                Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Share .xlsx", maxLines = 1)
                            }
                        }
                        OutlinedButton(
                            onClick = { saveCsvLauncher.launch(ExcelWorkbookHelper.defaultMasterCsvFileName()) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("master_save_csv_button")
                        ) {
                            Icon(Icons.Filled.TableChart, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Save Single Table CSV · Ek Sheet File")
                        }
                    }
                }
            }

            // Search Box
            item {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Search member, title, mine, status, date...") },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(Icons.Filled.Close, contentDescription = "Clear search")
                            }
                        }
                    },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("master_search_input")
                )
            }

            // Filter Chips
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(MasterModule.entries) { module ->
                        val count = if (module == MasterModule.ALL) allRows.size else allRows.count { it.module == module }
                        FilterChip(
                            selected = selectedModule == module,
                            onClick = { selectedModule = module },
                            label = { Text("${module.label} ($count)") },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("master_filter_${module.code.lowercase()}")
                        )
                    }
                }
            }

            // Data Content
            if (filteredRows.isEmpty()) {
                item {
                    val hasFilter = searchQuery.isNotBlank() || selectedModule != MasterModule.ALL
                    EmptyStateCard(
                        icon = Icons.Filled.TableChart,
                        title = "No matching records found",
                        body = "Entries from Shifts, Safety, Audits, Tools, Dispatch, Blast, Manpower, and Work Notices appear here automatically in one table.",
                        ctaLabel = if (hasFilter) "Clear Filters" else "Back to Home",
                        onCtaClick = {
                            if (hasFilter) {
                                searchQuery = ""
                                selectedModule = MasterModule.ALL
                            } else {
                                onBack()
                            }
                        },
                        ctaTestTag = "master_empty_cta"
                    )
                }
            } else if (tableMode) {
                item {
                    MasterSpreadsheetTable(rows = filteredRows)
                }
            } else {
                items(filteredRows, key = { it.id }) { row ->
                    MasterRowCard(row = row)
                }
            }

            item { Spacer(modifier = Modifier.height(16.dp)) }
        }
    }
}

@Composable
private fun MasterSpreadsheetTable(rows: List<MasterRegisterRow>) {
    val hScroll = rememberScrollState()
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.horizontalScroll(hScroll)) {
            // Sticky-style Header Row
            Row(
                modifier = Modifier
                    .background(MaterialTheme.colorScheme.primaryContainer)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                HeaderCell("Module", 90.dp)
                HeaderCell("Date", 104.dp)
                HeaderCell("Member", 140.dp)
                HeaderCell("Site / Zone", 140.dp)
                HeaderCell("Ref / Title", 200.dp)
                HeaderCell("Status", 120.dp)
                HeaderCell("Tag / Qty", 110.dp)
                HeaderCell("Details / Notes", 260.dp)
                HeaderCell("Updated", 140.dp)
            }
            HorizontalDivider()

            rows.forEachIndexed { idx, row ->
                val bg = if (idx % 2 == 0) MaterialTheme.colorScheme.surface
                else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                Row(
                    modifier = Modifier
                        .background(bg)
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(modifier = Modifier.width(90.dp)) {
                        StatusBadge(label = row.module.label, tone = moduleTone(row.module))
                    }
                    DataCell(row.recordDate, 104.dp, mono = true)
                    DataCell(row.memberName, 140.dp)
                    DataCell(row.zoneSite, 140.dp)
                    DataCell(row.refTitle, 200.dp, bold = true)
                    DataCell(row.status, 120.dp)
                    DataCell(row.priorityOrTag, 110.dp, mono = true)
                    DataCell(row.detailsNotes, 260.dp)
                    DataCell(row.updatedAtLabel, 140.dp, mono = true)
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
            }
        }
    }
}

@Composable
private fun HeaderCell(text: String, width: androidx.compose.ui.unit.Dp) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.onPrimaryContainer,
        maxLines = 1,
        modifier = Modifier
            .width(width)
            .padding(end = 8.dp)
    )
}

@Composable
private fun DataCell(
    text: String,
    width: androidx.compose.ui.unit.Dp,
    bold: Boolean = false,
    mono: Boolean = false,
) {
    Text(
        text = text.ifBlank { "—" },
        style = MaterialTheme.typography.bodySmall,
        fontWeight = if (bold) FontWeight.SemiBold else FontWeight.Normal,
        fontFamily = if (mono) JetBrainsMonoFamily else null,
        color = MaterialTheme.colorScheme.onSurface,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier
            .width(width)
            .padding(end = 8.dp)
    )
}

@Composable
private fun MasterRowCard(row: MasterRegisterRow) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    StatusBadge(label = row.module.label, tone = moduleTone(row.module))
                    StatusBadge(label = row.status, tone = BadgeTone.NEUTRAL)
                }
                Text(
                    text = row.recordDate,
                    fontFamily = JetBrainsMonoFamily,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(
                text = row.refTitle,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "${row.memberName} · ${row.zoneSite}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (row.detailsNotes.isNotBlank()) {
                Text(
                    text = row.detailsNotes,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

private fun moduleTone(module: MasterModule): BadgeTone = when (module) {
    MasterModule.SHIFT -> BadgeTone.SAFE
    MasterModule.SAFETY -> BadgeTone.DANGER
    MasterModule.COMPLIANCE -> BadgeTone.INFO
    MasterModule.TOOLS -> BadgeTone.CAUTION
    MasterModule.DISPATCH -> BadgeTone.INFO
    MasterModule.BLAST -> BadgeTone.CAUTION
    MasterModule.MANPOWER -> BadgeTone.SAFE
    MasterModule.WORK -> BadgeTone.CAUTION
    MasterModule.ALL -> BadgeTone.NEUTRAL
}
