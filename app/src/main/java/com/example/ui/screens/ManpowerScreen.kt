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
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.EmploymentStatus
import com.example.data.FnfStatus
import com.example.data.ManpowerRecord
import com.example.data.PayrollStatus
import com.example.data.ZoneOption
import com.example.data.currentYearMonth
import com.example.data.formatInr
import com.example.ui.components.BadgeTone
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.FormSheetHeader
import com.example.ui.components.StatusBadge
import com.example.ui.components.ZoneSelectorRow
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.viewmodel.UiState

private enum class ManpowerFilter(val label: String) {
    ALL("All"),
    ACTIVE("Active"),
    EXITED("Left / Exit"),
    FNF_PENDING("FnF Pending"),
}

@Composable
fun ManpowerScreen(
    isSubmitting: Boolean,
    state: UiState<List<ManpowerRecord>>,
    onBack: () -> Unit,
    onAddRecord: (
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
    ) -> Unit,
    onUpdateSettlement: (String, PayrollStatus, EmploymentStatus, String, Boolean, FnfStatus, Double, String) -> Unit,
    onDeleteRecord: (String) -> Unit,
) {
    BackHandler(onBack = onBack)

    var filter by rememberSaveable { mutableStateOf(ManpowerFilter.ALL) }
    var showAddSheet by remember { mutableStateOf(false) }
    var editingRecord by remember { mutableStateOf<ManpowerRecord?>(null) }

    val records = (state as? UiState.Success)?.data.orEmpty()
    val filtered = remember(records, filter) {
        when (filter) {
            ManpowerFilter.ALL -> records
            ManpowerFilter.ACTIVE -> records.filter { it.employmentStatus == EmploymentStatus.ACTIVE.code }
            ManpowerFilter.EXITED -> records.filter { it.employmentStatus != EmploymentStatus.ACTIVE.code }
            ManpowerFilter.FNF_PENDING -> records.filter { it.fnfStatus == FnfStatus.PENDING.code }
        }
    }

    val activeCount = records.count { it.employmentStatus == EmploymentStatus.ACTIVE.code }
    val totalNetPay = records.sumOf { it.netPayInr }
    val totalPfEsi = records.sumOf { it.pfContributionInr + it.esiContributionInr }
    val fnfPendingCount = records.count { it.fnfStatus == FnfStatus.PENDING.code }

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
                    IconButton(onClick = onBack, modifier = Modifier.testTag("manpower_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                    Column {
                        Text(
                            text = "Manpower, PF/ESI & FnF",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Attendance, salary, PF/ESI & exit No-Dues register",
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
                        StaffStat("Active", activeCount.toString())
                        StaffStat("Net Pay", formatInr(totalNetPay))
                        StaffStat("PF + ESI", formatInr(totalPfEsi))
                        StaffStat("FnF Due", fnfPendingCount.toString())
                    }
                }
            }

            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(ManpowerFilter.entries) { f ->
                        FilterChip(
                            selected = filter == f,
                            onClick = { filter = f },
                            label = { Text(f.label) },
                            modifier = Modifier.heightIn(min = 48.dp)
                        )
                    }
                }
            }

            if (filtered.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Filled.Badge,
                        title = "No manpower records yet",
                        body = "Track employee details, attendance, salary, PF/ESI contributions, exit No-Dues, and Full & Final settlements here.",
                        ctaLabel = "Add Staff Record",
                        onCtaClick = { showAddSheet = true },
                        ctaTestTag = "manpower_empty_add_button"
                    )
                }
            } else {
                items(filtered, key = { it.id.ifBlank { "${it.employeeCode}_${it.payMonth}_${it.hashCode()}" } }) { record ->
                    ManpowerCard(
                        record = record,
                        onEditSettlement = { editingRecord = record },
                        onDelete = { onDeleteRecord(record.id) }
                    )
                }
            }

            item { Spacer(modifier = Modifier.height(12.dp)) }
        }

        ExtendedFloatingActionButton(
            onClick = { showAddSheet = true },
            icon = { Icon(Icons.Filled.Add, contentDescription = null) },
            text = { Text("Add Staff") },
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(16.dp)
                .testTag("fab_add_manpower")
        )
    }

    if (showAddSheet) {
        AddManpowerSheet(
            isSubmitting = isSubmitting,
            onDismiss = { showAddSheet = false },
            onSubmit = { name, code, role, phone, zone, join, month, uan, esic, present, total, gross, pf, esi, net, paySt, empSt, exit, noDues, fnfSt, fnfAmt, rem ->
                onAddRecord(name, code, role, phone, zone, join, month, uan, esic, present, total, gross, pf, esi, net, paySt, empSt, exit, noDues, fnfSt, fnfAmt, rem)
                showAddSheet = false
            }
        )
    }

    val target = editingRecord
    if (target != null) {
        UpdateSettlementSheet(
            record = target,
            isSubmitting = isSubmitting,
            onDismiss = { editingRecord = null },
            onSave = { paySt, empSt, exit, noDues, fnfSt, fnfAmt, rem ->
                onUpdateSettlement(target.id, paySt, empSt, exit, noDues, fnfSt, fnfAmt, rem)
                editingRecord = null
            }
        )
    }
}

@Composable
private fun StaffStat(label: String, value: String) {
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
private fun ManpowerCard(
    record: ManpowerRecord,
    onEditSettlement: () -> Unit,
    onDelete: () -> Unit,
) {
    val empSt = EmploymentStatus.fromRaw(record.employmentStatus)
    val paySt = PayrollStatus.fromRaw(record.paymentStatus)
    val fnfSt = FnfStatus.fromRaw(record.fnfStatus)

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
                        text = "${record.employeeName}${if (record.employeeCode.isNotBlank()) " · ${record.employeeCode}" else ""}",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "${record.designation.ifBlank { "Operator" }} · ${ZoneOption.fromRaw(record.assignedZone).label} · ${record.payMonth}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                StatusBadge(
                    label = empSt.label,
                    tone = when (empSt) {
                        EmploymentStatus.ACTIVE -> BadgeTone.SAFE
                        EmploymentStatus.NOTICE -> BadgeTone.CAUTION
                        EmploymentStatus.EXITED -> BadgeTone.DANGER
                    }
                )
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Att: ${record.daysPresent}/${record.totalMonthDays} days", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                Text("Pay: ${paySt.label}", style = MaterialTheme.typography.bodySmall)
                Text("Net: ${formatInr(record.netPayInr)}", style = MaterialTheme.typography.bodySmall, fontFamily = JetBrainsMonoFamily, fontWeight = FontWeight.Bold)
            }

            Text(
                text = "Gross: ${formatInr(record.grossPayInr)}  ·  PF: ${formatInr(record.pfContributionInr)}  ·  ESI: ${formatInr(record.esiContributionInr)}",
                style = MaterialTheme.typography.labelSmall,
                fontFamily = JetBrainsMonoFamily,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (record.uanPfNo.isNotBlank() || record.esicNo.isNotBlank()) {
                Text(
                    text = "UAN/PF: ${record.uanPfNo.ifBlank { "—" }}  ·  ESIC: ${record.esicNo.ifBlank { "—" }}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (empSt != EmploymentStatus.ACTIVE || record.exitDate.isNotBlank() || fnfSt != FnfStatus.NA) {
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.55f),
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Exit: ${record.exitDate.ifBlank { "TBD" }} · No-Dues: ${if (record.noDuesCleared) "CLEARED" else "PENDING"} · ${fnfSt.label} (${formatInr(record.fnfAmountInr)})",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.padding(8.dp)
                    )
                }
            }

            if (record.remarks.isNotBlank()) {
                Text(record.remarks, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = onEditSettlement,
                    modifier = Modifier.heightIn(min = 48.dp).testTag("manpower_edit_${record.id}")
                ) {
                    Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Pay / No-Dues / FnF")
                }
                IconButton(onClick = onDelete, modifier = Modifier.testTag("manpower_delete_${record.id}")) {
                    Icon(Icons.Filled.DeleteOutline, contentDescription = "Delete record", tint = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddManpowerSheet(
    isSubmitting: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (String, String, String, String, ZoneOption, String, String, String, String, Long, Long, Double, Double, Double, Double, PayrollStatus, EmploymentStatus, String, Boolean, FnfStatus, Double, String) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var name by remember { mutableStateOf("") }
    var empCode by remember { mutableStateOf("") }
    var designation by remember { mutableStateOf("SME Operator") }
    var phone by remember { mutableStateOf("") }
    var zone by remember { mutableStateOf(ZoneOption.PLANT_10KM) }
    var joinDate by remember { mutableStateOf("") }
    var payMonth by remember { mutableStateOf(currentYearMonth()) }
    var uanPfNo by remember { mutableStateOf("") }
    var esicNo by remember { mutableStateOf("") }
    var daysPresent by remember { mutableStateOf("26") }
    var totalDays by remember { mutableStateOf("30") }
    var gross by remember { mutableStateOf("") }
    var pf by remember { mutableStateOf("") }
    var esi by remember { mutableStateOf("") }
    var payStatus by remember { mutableStateOf(PayrollStatus.PENDING) }
    var empStatus by remember { mutableStateOf(EmploymentStatus.ACTIVE) }
    var exitDate by remember { mutableStateOf("") }
    var noDues by remember { mutableStateOf(false) }
    var fnfStatus by remember { mutableStateOf(FnfStatus.NA) }
    var fnfAmt by remember { mutableStateOf("") }
    var remarks by remember { mutableStateOf("") }

    val grossVal = gross.toDoubleOrNull() ?: 0.0
    val pfVal = pf.toDoubleOrNull() ?: 0.0
    val esiVal = esi.toDoubleOrNull() ?: 0.0
    val computedNet = (grossVal - pfVal - esiVal).coerceAtLeast(0.0)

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
                title = "Add Manpower · Staff Entry",
                subtitle = "Attendance, salary, PF/ESI & exit No-Dues / FnF"
            )
            HorizontalDivider()
            OutlinedTextField(
                value = name, onValueChange = { name = it },
                label = { Text("Employee Name*") }, singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("manpower_name_input")
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = empCode, onValueChange = { empCode = it.uppercase() },
                    label = { Text("Emp Code") }, placeholder = { Text("BDE-001") },
                    singleLine = true, modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = designation, onValueChange = { designation = it },
                    label = { Text("Designation") }, singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = phone, onValueChange = { phone = it },
                    label = { Text("Phone") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true, modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = payMonth, onValueChange = { payMonth = it },
                    label = { Text("Month (YYYY-MM)*") }, singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }
            ZoneSelectorRow(selected = zone, onSelect = { zone = it })
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = uanPfNo, onValueChange = { uanPfNo = it },
                    label = { Text("UAN / PF No") }, singleLine = true, modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = esicNo, onValueChange = { esicNo = it },
                    label = { Text("ESIC No") }, singleLine = true, modifier = Modifier.weight(1f)
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = daysPresent, onValueChange = { daysPresent = it },
                    label = { Text("Days Present") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true, modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = totalDays, onValueChange = { totalDays = it },
                    label = { Text("Total Days") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true, modifier = Modifier.weight(1f)
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = gross, onValueChange = { gross = it },
                    label = { Text("Gross ₹") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true, modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = pf, onValueChange = { pf = it },
                    label = { Text("PF ₹") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true, modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = esi, onValueChange = { esi = it },
                    label = { Text("ESI ₹") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true, modifier = Modifier.weight(1f)
                )
            }
            Text(
                text = "Net Payable: ${formatInr(computedNet)}",
                style = MaterialTheme.typography.titleSmall,
                fontFamily = JetBrainsMonoFamily,
                color = MaterialTheme.colorScheme.primary
            )
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(PayrollStatus.entries) { opt ->
                    FilterChip(selected = payStatus == opt, onClick = { payStatus = opt }, label = { Text("Pay: ${opt.label}") }, modifier = Modifier.heightIn(min = 48.dp))
                }
            }
            Text("Employment Status (Exit / No-Dues)", style = MaterialTheme.typography.titleSmall)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(EmploymentStatus.entries) { opt ->
                    FilterChip(selected = empStatus == opt, onClick = { empStatus = opt }, label = { Text(opt.label) }, modifier = Modifier.heightIn(min = 48.dp))
                }
            }
            if (empStatus != EmploymentStatus.ACTIVE) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = exitDate, onValueChange = { exitDate = it },
                        label = { Text("Exit Date (YYYY-MM-DD)") }, singleLine = true, modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = fnfAmt, onValueChange = { fnfAmt = it },
                        label = { Text("FnF Amt ₹") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true, modifier = Modifier.weight(1f)
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = noDues, onCheckedChange = { noDues = it })
                    Text("No-Dues Cleared (Tools / Uniform / Gate Pass returned)", style = MaterialTheme.typography.bodySmall)
                }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(FnfStatus.entries) { opt ->
                        FilterChip(selected = fnfStatus == opt, onClick = { fnfStatus = opt }, label = { Text(opt.label) }, modifier = Modifier.heightIn(min = 48.dp))
                    }
                }
            }
            OutlinedTextField(
                value = remarks, onValueChange = { remarks = it },
                label = { Text("Remarks / Notes") }, maxLines = 2, modifier = Modifier.fillMaxWidth()
            )
            Button(
                onClick = {
                    val tot = (totalDays.toLongOrNull() ?: 30L).coerceIn(1L, 31L)
                    val pres = (daysPresent.toLongOrNull() ?: 0L).coerceIn(0L, tot)
                    onSubmit(
                        name.trim(), empCode.trim(), designation.trim(), phone.trim(), zone,
                        joinDate.trim(), payMonth.trim(), uanPfNo.trim(), esicNo.trim(),
                        pres, tot, grossVal, pfVal, esiVal, computedNet,
                        payStatus, empStatus, exitDate.trim(), noDues,
                        if (empStatus == EmploymentStatus.ACTIVE) FnfStatus.NA else fnfStatus,
                        fnfAmt.toDoubleOrNull() ?: 0.0, remarks.trim()
                    )
                },
                enabled = name.trim().length >= 2 && !isSubmitting,
                modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).testTag("manpower_submit_button")
            ) {
                Text("Save Staff Record")
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun UpdateSettlementSheet(
    record: ManpowerRecord,
    isSubmitting: Boolean,
    onDismiss: () -> Unit,
    onSave: (PayrollStatus, EmploymentStatus, String, Boolean, FnfStatus, Double, String) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var payStatus by remember(record) { mutableStateOf(PayrollStatus.fromRaw(record.paymentStatus)) }
    var empStatus by remember(record) { mutableStateOf(EmploymentStatus.fromRaw(record.employmentStatus)) }
    var exitDate by remember(record) { mutableStateOf(record.exitDate) }
    var noDues by remember(record) { mutableStateOf(record.noDuesCleared) }
    var fnfStatus by remember(record) { mutableStateOf(FnfStatus.fromRaw(record.fnfStatus)) }
    var fnfAmt by remember(record) { mutableStateOf(if (record.fnfAmountInr > 0) record.fnfAmountInr.toInt().toString() else "") }
    var remarks by remember(record) { mutableStateOf(record.remarks) }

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
                title = "Payroll / Exit Settlement",
                subtitle = "${record.employeeName} · ${record.payMonth}"
            )
            HorizontalDivider()
            Text("Salary Payment Status", style = MaterialTheme.typography.titleSmall)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(PayrollStatus.entries) { opt ->
                    FilterChip(selected = payStatus == opt, onClick = { payStatus = opt }, label = { Text(opt.label) }, modifier = Modifier.heightIn(min = 48.dp))
                }
            }
            Text("Employment Status", style = MaterialTheme.typography.titleSmall)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(EmploymentStatus.entries) { opt ->
                    FilterChip(selected = empStatus == opt, onClick = { empStatus = opt }, label = { Text(opt.label) }, modifier = Modifier.heightIn(min = 48.dp))
                }
            }
            OutlinedTextField(
                value = exitDate, onValueChange = { exitDate = it },
                label = { Text("Exit Date (YYYY-MM-DD)") }, singleLine = true, modifier = Modifier.fillMaxWidth()
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = noDues, onCheckedChange = { noDues = it })
                Text("No-Dues Cleared", style = MaterialTheme.typography.bodySmall)
            }
            Text("Full & Final (FnF) Status", style = MaterialTheme.typography.titleSmall)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(FnfStatus.entries) { opt ->
                    FilterChip(selected = fnfStatus == opt, onClick = { fnfStatus = opt }, label = { Text(opt.label) }, modifier = Modifier.heightIn(min = 48.dp))
                }
            }
            OutlinedTextField(
                value = fnfAmt, onValueChange = { fnfAmt = it },
                label = { Text("FnF Amount (₹)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true, modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = remarks, onValueChange = { remarks = it },
                label = { Text("Remarks") }, maxLines = 2, modifier = Modifier.fillMaxWidth()
            )
            Button(
                onClick = {
                    onSave(payStatus, empStatus, exitDate.trim(), noDues, fnfStatus, fnfAmt.toDoubleOrNull() ?: 0.0, remarks.trim())
                },
                enabled = !isSubmitting,
                modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).testTag("manpower_settlement_save")
            ) {
                Text("Save Settlement Update")
            }
        }
    }
}
