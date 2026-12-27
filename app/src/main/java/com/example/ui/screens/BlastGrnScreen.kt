package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.BlastReport
import com.example.data.GrnPaymentStatus
import com.example.data.formatInr
import com.example.data.todayIsoDate
import com.example.ui.components.BadgeTone
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.FormSheetHeader
import com.example.ui.components.StatusBadge
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.viewmodel.UiState
import java.util.Locale

@Composable
fun BlastGrnScreen(
    isSubmitting: Boolean,
    state: UiState<List<BlastReport>>,
    onBack: () -> Unit,
    onAddBlastReport: (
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
    ) -> Unit,
    onUpdateGrn: (String, String, String, GrnPaymentStatus, String) -> Unit,
    onDeleteReport: (String) -> Unit,
) {
    BackHandler(onBack = onBack)

    var showAddSheet by remember { mutableStateOf(false) }
    var editingReport by remember { mutableStateOf<BlastReport?>(null) }

    val reports = (state as? UiState.Success)?.data.orEmpty()
    val totalBlasted = reports.sumOf { it.blastedTonnes }
    val totalSalesInr = reports.sumOf { it.saleAmountInr }
    val pendingGrn = reports.count { it.paymentStatus == GrnPaymentStatus.PENDING.code }
    val paidCount = reports.count { it.paymentStatus == GrnPaymentStatus.PAID.code }

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 860.dp)
                .align(Alignment.TopCenter),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 92.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("blast_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                    Column {
                        Text(
                            text = "Daily Blast, Sales & Client GRN",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Supply vs Blast, Invoice & GRN payment tracker",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            item {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = MaterialTheme.shapes.medium,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        MiniStat("Blasted", String.format(Locale.US, "%.1f MT", totalBlasted))
                        MiniStat("Sales", formatInr(totalSalesInr))
                        MiniStat("Pending GRN", pendingGrn.toString())
                        MiniStat("Paid", paidCount.toString())
                    }
                }
            }

            if (reports.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Filled.ReceiptLong,
                        title = "No blast reports recorded yet",
                        body = "Record daily supply vs. blasted MT, sales value, invoice number, and customer GRN status here.",
                        ctaLabel = "Add Blast Report",
                        onCtaClick = { showAddSheet = true },
                        ctaTestTag = "blast_empty_add_button"
                    )
                }
            } else {
                items(reports, key = { it.id.ifBlank { "${it.blastDate}_${it.invoiceNo}_${it.hashCode()}" } }) { report ->
                    BlastReportCard(
                        report = report,
                        onUpdateGrn = { editingReport = report },
                        onDelete = { onDeleteReport(report.id) }
                    )
                }
            }

            item { Spacer(modifier = Modifier.height(12.dp)) }
        }

        ExtendedFloatingActionButton(
            onClick = { showAddSheet = true },
            icon = { Icon(Icons.Filled.Add, contentDescription = null) },
            text = { Text("Add Blast / GRN") },
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(16.dp)
                .testTag("fab_add_blast")
        )
    }

    if (showAddSheet) {
        AddBlastReportSheet(
            isSubmitting = isSubmitting,
            onDismiss = { showAddSheet = false },
            onSubmit = { date, mine, bench, sup, blst, saleMt, saleAmt, invNo, invDate, grn, status, ref, notes ->
                onAddBlastReport(date, mine, bench, sup, blst, saleMt, saleAmt, invNo, invDate, grn, status, ref, notes)
                showAddSheet = false
            }
        )
    }

    val target = editingReport
    if (target != null) {
        UpdateGrnSheet(
            report = target,
            isSubmitting = isSubmitting,
            onDismiss = { editingReport = null },
            onSave = { grnNo, invNo, status, ref ->
                onUpdateGrn(target.id, grnNo, invNo, status, ref)
                editingReport = null
            }
        )
    }
}

@Composable
private fun MiniStat(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            fontFamily = JetBrainsMonoFamily,
            color = MaterialTheme.colorScheme.onSurface
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun BlastReportCard(
    report: BlastReport,
    onUpdateGrn: () -> Unit,
    onDelete: () -> Unit,
) {
    val payStatus = GrnPaymentStatus.fromRaw(report.paymentStatus)
    val badgeTone = when (payStatus) {
        GrnPaymentStatus.PENDING -> BadgeTone.CAUTION
        GrnPaymentStatus.GRN_RECEIVED -> BadgeTone.INFO
        GrnPaymentStatus.INVOICED -> BadgeTone.INFO
        GrnPaymentStatus.PAID -> BadgeTone.SAFE
    }

    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${report.mineSite}${if (report.benchCode.isNotBlank()) " · ${report.benchCode}" else ""}",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = report.blastDate,
                        fontFamily = JetBrainsMonoFamily,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                StatusBadge(label = payStatus.label, tone = badgeTone)
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("Supplied: ${report.suppliedTonnes} MT", style = MaterialTheme.typography.bodySmall)
                Text("Blasted: ${report.blastedTonnes} MT", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                Text("Sale: ${report.salesTonnes} MT", style = MaterialTheme.typography.bodySmall)
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))

            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "Sale Value: ${formatInr(report.saleAmountInr)}  ·  Inv: ${report.invoiceNo.ifBlank { "Pending" }}",
                    style = MaterialTheme.typography.bodySmall,
                    fontFamily = JetBrainsMonoFamily
                )
                Text(
                    text = "Customer GRN: ${report.grnNo.ifBlank { "Not Received Yet" }}${if (report.paymentRef.isNotBlank()) " · Ref: ${report.paymentRef}" else ""}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold
                )
                if (report.notes.isNotBlank()) {
                    Text(report.notes, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = onUpdateGrn,
                    modifier = Modifier.heightIn(min = 48.dp).testTag("blast_update_grn_${report.id}")
                ) {
                    Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Update GRN / Pay")
                }
                IconButton(onClick = onDelete, modifier = Modifier.testTag("blast_delete_${report.id}")) {
                    Icon(Icons.Filled.DeleteOutline, contentDescription = "Delete report", tint = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddBlastReportSheet(
    isSubmitting: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (String, String, String, Double, Double, Double, Double, String, String, String, GrnPaymentStatus, String, String) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var blastDate by remember { mutableStateOf(todayIsoDate()) }
    var mineSite by remember { mutableStateOf("Noamundi Mine") }
    var benchCode by remember { mutableStateOf("") }
    var supplied by remember { mutableStateOf("") }
    var blasted by remember { mutableStateOf("") }
    var salesMt by remember { mutableStateOf("") }
    var saleAmt by remember { mutableStateOf("") }
    var invoiceNo by remember { mutableStateOf("") }
    var invoiceDate by remember { mutableStateOf(todayIsoDate()) }
    var grnNo by remember { mutableStateOf("") }
    var status by remember { mutableStateOf(GrnPaymentStatus.PENDING) }
    var paymentRef by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            FormSheetHeader(
                title = "Add Daily Blast & GRN",
                subtitle = "Supply vs. Blast tonnage, Invoice, and Customer GRN number"
            )
            HorizontalDivider()
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = blastDate, onValueChange = { blastDate = it },
                    label = { Text("Date (YYYY-MM-DD)*") }, singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = benchCode, onValueChange = { benchCode = it },
                    label = { Text("Bench Code") }, placeholder = { Text("B-14") }, singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }
            OutlinedTextField(
                value = mineSite, onValueChange = { mineSite = it },
                label = { Text("Mine Site*") }, singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("blast_mine_input")
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = supplied, onValueChange = { supplied = it },
                    label = { Text("Supplied MT") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true, modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = blasted, onValueChange = { blasted = it },
                    label = { Text("Blasted MT") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true, modifier = Modifier.weight(1f)
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = salesMt, onValueChange = { salesMt = it },
                    label = { Text("Sales MT") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true, modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = saleAmt, onValueChange = { saleAmt = it },
                    label = { Text("Sale Amt (₹)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true, modifier = Modifier.weight(1f)
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = invoiceNo, onValueChange = { invoiceNo = it.uppercase() },
                    label = { Text("Invoice No") }, placeholder = { Text("BDE/INV/01") },
                    singleLine = true, modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = grnNo, onValueChange = { grnNo = it.uppercase() },
                    label = { Text("Customer GRN No") }, placeholder = { Text("GRN-...") },
                    singleLine = true, modifier = Modifier.weight(1f)
                )
            }
            Text("GRN / Payment Stage", style = MaterialTheme.typography.titleSmall)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(GrnPaymentStatus.entries) { opt ->
                    FilterChip(
                        selected = status == opt,
                        onClick = { status = opt },
                        label = { Text(opt.label) },
                        modifier = Modifier.heightIn(min = 48.dp)
                    )
                }
            }
            OutlinedTextField(
                value = paymentRef, onValueChange = { paymentRef = it },
                label = { Text("Payment Ref / UTR (optional)") }, singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = notes, onValueChange = { notes = it },
                label = { Text("Notes / Remarks") }, maxLines = 2,
                modifier = Modifier.fillMaxWidth()
            )
            Button(
                onClick = {
                    onSubmit(
                        blastDate.trim(), mineSite.trim(), benchCode.trim(),
                        supplied.toDoubleOrNull() ?: 0.0,
                        blasted.toDoubleOrNull() ?: 0.0,
                        salesMt.toDoubleOrNull() ?: (blasted.toDoubleOrNull() ?: 0.0),
                        saleAmt.toDoubleOrNull() ?: 0.0,
                        invoiceNo.trim(), invoiceDate.trim(), grnNo.trim(),
                        status, paymentRef.trim(), notes.trim()
                    )
                },
                enabled = mineSite.trim().length >= 2 && !isSubmitting,
                modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).testTag("blast_submit_button")
            ) {
                Text("Save Blast & GRN Record")
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun UpdateGrnSheet(
    report: BlastReport,
    isSubmitting: Boolean,
    onDismiss: () -> Unit,
    onSave: (String, String, GrnPaymentStatus, String) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var grnNo by remember(report) { mutableStateOf(report.grnNo) }
    var invoiceNo by remember(report) { mutableStateOf(report.invoiceNo) }
    var status by remember(report) { mutableStateOf(GrnPaymentStatus.fromRaw(report.paymentStatus)) }
    var paymentRef by remember(report) { mutableStateOf(report.paymentRef) }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            FormSheetHeader(
                title = "Update GRN & Payment",
                subtitle = "${report.mineSite} · ${report.blastDate}"
            )
            HorizontalDivider()
            OutlinedTextField(
                value = grnNo, onValueChange = { grnNo = it.uppercase() },
                label = { Text("Customer GRN No") }, singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = invoiceNo, onValueChange = { invoiceNo = it.uppercase() },
                label = { Text("Invoice No") }, singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(GrnPaymentStatus.entries) { opt ->
                    FilterChip(
                        selected = status == opt,
                        onClick = { status = opt },
                        label = { Text(opt.label) },
                        modifier = Modifier.heightIn(min = 48.dp)
                    )
                }
            }
            OutlinedTextField(
                value = paymentRef, onValueChange = { paymentRef = it },
                label = { Text("Payment Ref / UTR") }, singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Button(
                onClick = { onSave(grnNo.trim(), invoiceNo.trim(), status, paymentRef.trim()) },
                enabled = !isSubmitting,
                modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).testTag("blast_grn_save_button")
            ) {
                Text("Save GRN / Payment Update")
            }
        }
    }
}
