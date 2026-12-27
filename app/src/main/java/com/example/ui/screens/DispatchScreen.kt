package com.example.ui.screens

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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.DispatchStatus
import com.example.data.SmeDispatch
import com.example.data.SmeGrade
import com.example.data.ZoneOption
import com.example.data.formatTimestamp
import com.example.ui.components.BadgeTone
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.ErrorBannerCard
import com.example.ui.components.FormSheetHeader
import com.example.ui.components.StatusBadge
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.StatusOpsBlue
import com.example.ui.theme.StatusSafeGreen
import com.example.viewmodel.UiState
import java.util.Locale

private val MINE_SITES = listOf("Noamundi Mine", "Joda East Mine", "Katamati Mine", "West Bokaro", "Khondbond")

@Composable
fun DispatchScreen(
    currentUserId: String,
    isSupervisor: Boolean,
    isSubmitting: Boolean,
    state: UiState<List<SmeDispatch>>,
    onAddDispatch: (String, String, String, String, String, SmeGrade, Double, Boolean, String) -> Unit,
    onAdvanceStatus: (String, DispatchStatus) -> Unit,
    onDeleteDispatch: (String) -> Unit,
) {
    var statusFilter by remember { mutableStateOf<DispatchStatus?>(null) }
    var showAddSheet by remember { mutableStateOf(false) }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        when (state) {
            is UiState.Loading -> CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
            is UiState.Error -> ErrorBannerCard(
                message = state.message,
                modifier = Modifier.padding(16.dp).widthIn(max = 840.dp)
            )
            is UiState.Success -> {
                val trips = state.data
                val filtered = if (statusFilter == null) trips else trips.filter { it.status == statusFilter!!.code }
                val totalTonnes = trips.sumOf { it.quantityTonnes }
                val activeCount = trips.count { it.status != DispatchStatus.DELIVERED.code }

                LazyColumn(
                    modifier = Modifier.fillMaxSize().widthIn(max = 840.dp),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 92.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        DispatchSummaryCard(
                            totalTonnes = totalTonnes,
                            totalTrips = trips.size,
                            activeTrips = activeCount
                        )
                    }
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FilterChip(
                                selected = statusFilter == null,
                                onClick = { statusFilter = null },
                                label = { Text("All (${trips.size})") },
                                modifier = Modifier.heightIn(min = 48.dp)
                            )
                            DispatchStatus.entries.forEach { st ->
                                val count = trips.count { it.status == st.code }
                                FilterChip(
                                    selected = statusFilter == st,
                                    onClick = { statusFilter = st },
                                    label = { Text("${st.label} ($count)") },
                                    modifier = Modifier.heightIn(min = 48.dp)
                                )
                            }
                        }
                    }
                    if (filtered.isEmpty()) {
                        item {
                            EmptyStateCard(
                                icon = Icons.Filled.LocalShipping,
                                title = stringResource(R.string.empty_dispatch_title),
                                body = stringResource(R.string.empty_dispatch_body),
                                ctaLabel = "Log SME Dispatch",
                                onCtaClick = { showAddSheet = true },
                                ctaTestTag = "empty_add_dispatch_button"
                            )
                        }
                    } else {
                        items(filtered, key = { it.id }) { trip ->
                            DispatchTripCard(
                                trip = trip,
                                canAdvance = (trip.userId == currentUserId && trip.status != DispatchStatus.DELIVERED.code) || isSupervisor,
                                canDelete = (trip.userId == currentUserId && trip.status != DispatchStatus.DELIVERED.code) || isSupervisor,
                                isSubmitting = isSubmitting,
                                onAdvance = { next -> onAdvanceStatus(trip.id, next) },
                                onDelete = { onDeleteDispatch(trip.id) }
                            )
                        }
                    }
                }
            }
        }

        FloatingActionButton(
            onClick = { showAddSheet = true },
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(16.dp)
                .testTag("add_dispatch_fab")
        ) {
            Icon(Icons.Filled.Add, contentDescription = "Log SME dispatch")
        }
    }

    if (showAddSheet) {
        AddDispatchSheet(
            suggestedTripNum = ((state as? UiState.Success)?.data?.size ?: 0) + 1,
            isSubmitting = isSubmitting,
            onDismiss = { showAddSheet = false },
            onSubmit = { trip, veh, mine, bench, drv, grade, qty, escort, notes ->
                onAddDispatch(trip, veh, mine, bench, drv, grade, qty, escort, notes)
                showAddSheet = false
            }
        )
    }
}

@Composable
private fun DispatchSummaryCard(
    totalTonnes: Double,
    totalTrips: Int,
    activeTrips: Int
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = MaterialTheme.shapes.large,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "PLANT (10 KM)",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
                Icon(
                    Icons.AutoMirrored.Filled.ArrowForward,
                    contentDescription = null,
                    modifier = Modifier.size(14.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "CUSTOMER SITES",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                Column {
                    Text(
                        text = String.format(Locale.US, "%.2f MT", totalTonnes),
                        fontFamily = JetBrainsMonoFamily,
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.displaySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "SME Bulk Emulsion Supplied · Kul Supply",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    StatusBadge(
                        label = "$activeTrips Active",
                        tone = if (activeTrips > 0) BadgeTone.INFO else BadgeTone.SAFE
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "$totalTrips total trips",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun DispatchTripCard(
    trip: SmeDispatch,
    canAdvance: Boolean,
    canDelete: Boolean,
    isSubmitting: Boolean,
    onAdvance: (DispatchStatus) -> Unit,
    onDelete: () -> Unit
) {
    val grade = SmeGrade.fromRaw(trip.productGrade)
    val status = DispatchStatus.fromRaw(trip.status)
    val nextStep = status.nextStep()
    val tone = when (status) {
        DispatchStatus.DELIVERED -> BadgeTone.SAFE
        DispatchStatus.CHARGING_DONE -> BadgeTone.CAUTION
        DispatchStatus.AT_MINE, DispatchStatus.DISPATCHED -> BadgeTone.INFO
    }

    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = trip.tripCode,
                        fontFamily = JetBrainsMonoFamily,
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = trip.vehicleNo,
                        fontFamily = JetBrainsMonoFamily,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                StatusBadge(label = status.label, tone = tone)
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${trip.mineSite}${if (trip.benchCode.isNotBlank()) " · ${trip.benchCode}" else ""}",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${grade.label}${if (trip.driverName.isNotBlank()) " · ${trip.driverName}" else ""}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text(
                    text = String.format(Locale.US, "%.1f MT", trip.quantityTonnes),
                    fontFamily = JetBrainsMonoFamily,
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.titleLarge,
                    color = StatusOpsBlue
                )
            }

            // 4-step visual trip timeline
            DispatchProgressRow(currentStatus = status)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    if (trip.escortVerified) {
                        Icon(
                            Icons.Filled.VerifiedUser,
                            contentDescription = "Escort verified",
                            tint = StatusSafeGreen,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                    Text(
                        text = "${trip.operatorName} · ${formatTimestamp(trip.createdAt)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (canAdvance && nextStep != null) {
                        Button(
                            onClick = { onAdvance(nextStep) },
                            enabled = !isSubmitting,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("advance_dispatch_${trip.id}")
                        ) {
                            Text(nextStep.label)
                        }
                    }
                    if (canDelete) {
                        IconButton(onClick = onDelete, enabled = !isSubmitting) {
                            Icon(
                                Icons.Filled.Delete,
                                contentDescription = "Delete dispatch",
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DispatchProgressRow(currentStatus: DispatchStatus) {
    val steps = DispatchStatus.entries
    val currentIndex = steps.indexOf(currentStatus)
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        steps.forEachIndexed { idx, step ->
            val reached = idx <= currentIndex
            val dotColor = if (reached) {
                if (currentStatus == DispatchStatus.DELIVERED) StatusSafeGreen else MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.outlineVariant
            }
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .background(dotColor, CircleShape)
            )
            if (idx < steps.lastIndex) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(3.dp)
                        .background(
                            if (idx < currentIndex) dotColor else MaterialTheme.colorScheme.outlineVariant,
                            RoundedCornerShape(999.dp)
                        )
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddDispatchSheet(
    suggestedTripNum: Int,
    isSubmitting: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (String, String, String, String, String, SmeGrade, Double, Boolean, String) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var tripCode by remember { mutableStateOf(String.format(Locale.US, "SME-%04d", suggestedTripNum)) }
    var vehicleNo by remember { mutableStateOf("JH05-") }
    var mineSite by remember { mutableStateOf(MINE_SITES.first()) }
    var benchCode by remember { mutableStateOf("") }
    var driverName by remember { mutableStateOf("") }
    var grade by remember { mutableStateOf(SmeGrade.SME_MATRIX) }
    var qtyText by remember { mutableStateOf("12.0") }
    var escortVerified by remember { mutableStateOf(true) }
    var notes by remember { mutableStateOf("") }

    val qtyVal = qtyText.toDoubleOrNull() ?: 0.0
    val canSave = tripCode.trim().length >= 2 &&
        vehicleNo.trim().length >= 3 &&
        mineSite.trim().length >= 2 &&
        qtyVal > 0.0 && qtyVal <= 100.0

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
                title = "New SME Explosives Dispatch",
                subtitle = "Log bulk emulsion dispatch from BDEPL plant to any customer site"
            )
            HorizontalDivider()
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = tripCode,
                    onValueChange = { if (it.length <= 40) tripCode = it.uppercase() },
                    label = { Text("Trip Code*") },
                    singleLine = true,
                    modifier = Modifier.weight(1f).testTag("dispatch_trip_input")
                )
                OutlinedTextField(
                    value = vehicleNo,
                    onValueChange = { if (it.length <= 30) vehicleNo = it.uppercase() },
                    label = { Text("BMU / Truck No.*") },
                    singleLine = true,
                    modifier = Modifier.weight(1f).testTag("dispatch_vehicle_input")
                )
            }
            Text("Destination Mine", style = MaterialTheme.typography.titleSmall)
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                MINE_SITES.forEach { site ->
                    FilterChip(
                        selected = mineSite == site,
                        onClick = { mineSite = site },
                        label = { Text(site) },
                        modifier = Modifier.heightIn(min = 48.dp)
                    )
                }
            }
            Text("Product Grade", style = MaterialTheme.typography.titleSmall)
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SmeGrade.entries.forEach { g ->
                    FilterChip(
                        selected = grade == g,
                        onClick = { grade = g },
                        label = { Text(g.label) },
                        modifier = Modifier.heightIn(min = 48.dp)
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = qtyText,
                    onValueChange = { qtyText = it },
                    label = { Text("Qty (MT)*") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.weight(1f).testTag("dispatch_qty_input")
                )
                OutlinedTextField(
                    value = benchCode,
                    onValueChange = { if (it.length <= 40) benchCode = it },
                    label = { Text("Bench / Face") },
                    placeholder = { Text("Bench-B4") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }
            OutlinedTextField(
                value = driverName,
                onValueChange = { if (it.length <= 80) driverName = it },
                label = { Text("Driver / Shotfirer (optional)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                shape = MaterialTheme.shapes.medium,
                onClick = { escortVerified = !escortVerified }
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(
                        checked = escortVerified,
                        onCheckedChange = { escortVerified = it }
                    )
                    Text(
                        text = "Safety escort, spark arrestor, fire extinguisher & manifest verified",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
            OutlinedTextField(
                value = notes,
                onValueChange = { if (it.length <= 500) notes = it },
                label = { Text("Dispatch remarks (optional)") },
                maxLines = 2,
                modifier = Modifier.fillMaxWidth()
            )
            Button(
                onClick = {
                    onSubmit(tripCode, vehicleNo, mineSite, benchCode, driverName, grade, qtyVal, escortVerified, notes)
                },
                enabled = canSave && !isSubmitting,
                modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).testTag("submit_dispatch_button")
            ) {
                Icon(Icons.Filled.LocalShipping, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Log SME Dispatch Trip")
            }
        }
    }
}
