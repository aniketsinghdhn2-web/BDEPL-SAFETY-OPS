package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FactCheck
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.ComplianceCategory
import com.example.data.ComplianceCheck
import com.example.data.ComplianceStatus
import com.example.data.ZoneOption
import com.example.data.formatTimestamp
import com.example.ui.components.BadgeTone
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.ErrorBannerCard
import com.example.ui.components.FormSheetHeader
import com.example.ui.components.StatusBadge
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.StatusCautionAmber
import com.example.ui.theme.StatusDangerRed
import com.example.ui.theme.StatusSafeGreen
import com.example.viewmodel.UiState

@Composable
fun ComplianceScreen(
    currentUserId: String,
    isSupervisor: Boolean,
    isSubmitting: Boolean,
    state: UiState<List<ComplianceCheck>>,
    onAddCheck: (ComplianceCategory, String, String, Int, Int, ComplianceStatus, String) -> Unit,
    onDeleteCheck: (String) -> Unit,
) {
    var categoryFilter by remember { mutableStateOf<ComplianceCategory?>(null) }
    var showAddSheet by remember { mutableStateOf(false) }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        when (state) {
            is UiState.Loading -> CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
            is UiState.Error -> ErrorBannerCard(
                message = state.message,
                modifier = Modifier.padding(16.dp).widthIn(max = 840.dp)
            )
            is UiState.Success -> {
                val checks = state.data
                val filtered = if (categoryFilter == null) checks else checks.filter { it.category == categoryFilter!!.code }
                val totalPassed = checks.sumOf { it.passedCount }
                val totalItems = checks.sumOf { it.totalCount }.coerceAtLeast(1L)
                val avgPct = if (checks.isEmpty()) 0 else ((totalPassed * 100L) / totalItems).toInt()

                LazyColumn(
                    modifier = Modifier.fillMaxSize().widthIn(max = 840.dp),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 92.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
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
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column {
                                        Text(
                                            text = "PESO & Client Site Audits",
                                            style = MaterialTheme.typography.titleLarge,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = "${checks.size} audits logged · $totalPassed/$totalItems checkpoints passed",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Text(
                                        text = if (checks.isEmpty()) "—" else "$avgPct%",
                                        fontFamily = JetBrainsMonoFamily,
                                        fontWeight = FontWeight.Bold,
                                        style = MaterialTheme.typography.headlineMedium,
                                        color = when {
                                            checks.isEmpty() -> MaterialTheme.colorScheme.onSurfaceVariant
                                            avgPct >= 90 -> StatusSafeGreen
                                            avgPct >= 70 -> StatusCautionAmber
                                            else -> StatusDangerRed
                                        }
                                    )
                                }
                                LinearProgressIndicator(
                                    progress = { if (checks.isEmpty()) 0f else (totalPassed.toFloat() / totalItems.toFloat()).coerceIn(0f, 1f) },
                                    color = if (avgPct >= 90) StatusSafeGreen else if (avgPct >= 70) StatusCautionAmber else StatusDangerRed,
                                    trackColor = MaterialTheme.colorScheme.surfaceVariant,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(8.dp)
                                        .clip(RoundedCornerShape(999.dp))
                                )
                            }
                        }
                    }

                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FilterChip(
                                selected = categoryFilter == null,
                                onClick = { categoryFilter = null },
                                label = { Text("All") },
                                modifier = Modifier.heightIn(min = 48.dp)
                            )
                            ComplianceCategory.entries.forEach { cat ->
                                FilterChip(
                                    selected = categoryFilter == cat,
                                    onClick = { categoryFilter = cat },
                                    label = { Text(cat.label) },
                                    modifier = Modifier.heightIn(min = 48.dp)
                                )
                            }
                        }
                    }

                    if (filtered.isEmpty()) {
                        item {
                            EmptyStateCard(
                                icon = Icons.Filled.FactCheck,
                                title = stringResource(R.string.empty_compliance_title),
                                body = stringResource(R.string.empty_compliance_body),
                                ctaLabel = "New Compliance Audit",
                                onCtaClick = { showAddSheet = true },
                                ctaTestTag = "empty_add_compliance_button"
                            )
                        }
                    } else {
                        items(filtered, key = { it.id }) { check ->
                            ComplianceCard(
                                check = check,
                                canDelete = check.userId == currentUserId || isSupervisor,
                                isSubmitting = isSubmitting,
                                onDelete = { onDeleteCheck(check.id) }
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
                .testTag("add_compliance_fab")
        ) {
            Icon(Icons.Filled.Add, contentDescription = "Add compliance audit")
        }
    }

    if (showAddSheet) {
        AddComplianceSheet(
            isSubmitting = isSubmitting,
            onDismiss = { showAddSheet = false },
            onSubmit = { cat, site, ref, passed, total, status, notes ->
                onAddCheck(cat, site, ref, passed, total, status, notes)
                showAddSheet = false
            }
        )
    }
}

@Composable
private fun ComplianceCard(
    check: ComplianceCheck,
    canDelete: Boolean,
    isSubmitting: Boolean,
    onDelete: () -> Unit
) {
    val category = ComplianceCategory.fromRaw(check.category)
    val status = ComplianceStatus.fromRaw(check.status)
    val ratio = if (check.totalCount > 0) (check.passedCount.toFloat() / check.totalCount.toFloat()).coerceIn(0f, 1f) else 0f
    val tone = when (status) {
        ComplianceStatus.COMPLIANT -> BadgeTone.SAFE
        ComplianceStatus.ACTION_REQUIRED -> BadgeTone.CAUTION
        ComplianceStatus.NON_COMPLIANT -> BadgeTone.DANGER
    }
    val barColor = when (status) {
        ComplianceStatus.COMPLIANT -> StatusSafeGreen
        ComplianceStatus.ACTION_REQUIRED -> StatusCautionAmber
        ComplianceStatus.NON_COMPLIANT -> StatusDangerRed
    }

    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = category.label,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                StatusBadge(label = status.label, tone = tone)
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${check.siteLocation}${if (check.permitRef.isNotBlank()) " · ${check.permitRef}" else ""}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = "${check.passedCount}/${check.totalCount}",
                    fontFamily = JetBrainsMonoFamily,
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.titleSmall,
                    color = barColor
                )
            }
            LinearProgressIndicator(
                progress = { ratio },
                color = barColor,
                trackColor = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(999.dp))
            )
            if (check.notes.isNotBlank()) {
                Text(
                    text = check.notes,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${check.inspectorName} · ${formatTimestamp(check.createdAt)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (canDelete) {
                    IconButton(onClick = onDelete, enabled = !isSubmitting) {
                        Icon(
                            Icons.Filled.Delete,
                            contentDescription = "Delete audit",
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddComplianceSheet(
    isSubmitting: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (ComplianceCategory, String, String, Int, Int, ComplianceStatus, String) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var category by remember { mutableStateOf(ComplianceCategory.PESO_EXPLOSIVES) }
    var site by remember { mutableStateOf(ZoneOption.PLANT_10KM.label) }
    var permitRef by remember { mutableStateOf("") }
    var totalCount by remember { mutableIntStateOf(category.defaultTotalItems) }
    var passedCount by remember { mutableIntStateOf(category.defaultTotalItems) }
    var notes by remember { mutableStateOf("") }

    val derivedStatus = when {
        passedCount == totalCount -> ComplianceStatus.COMPLIANT
        passedCount >= (totalCount * 0.7f).toInt() -> ComplianceStatus.ACTION_REQUIRED
        else -> ComplianceStatus.NON_COMPLIANT
    }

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
                title = "New Compliance Audit",
                subtitle = "Log statutory explosives, magazine, vehicle, or client site checklist results"
            )
            HorizontalDivider()
            Text("Checklist Category", style = MaterialTheme.typography.titleSmall)
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ComplianceCategory.entries.forEach { c ->
                    FilterChip(
                        selected = category == c,
                        onClick = {
                            category = c
                            totalCount = c.defaultTotalItems
                            passedCount = c.defaultTotalItems
                        },
                        label = { Text(c.label) },
                        modifier = Modifier.heightIn(min = 48.dp)
                    )
                }
            }
            Text("Site", style = MaterialTheme.typography.titleSmall)
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ZoneOption.entries.forEach { z ->
                    FilterChip(
                        selected = site == z.label,
                        onClick = { site = z.label },
                        label = { Text(z.label) },
                        modifier = Modifier.heightIn(min = 48.dp)
                    )
                }
            }
            OutlinedTextField(
                value = permitRef,
                onValueChange = { if (it.length <= 60) permitRef = it },
                label = { Text("Permit / License / Ref # (optional)") },
                placeholder = { Text("e.g., PESO/SME/2026-14") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("Checkpoints Passed", style = MaterialTheme.typography.titleSmall)
                        Text(
                            text = "Status: ${derivedStatus.label}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = { if (passedCount > 0) passedCount-- }) {
                            Icon(Icons.Filled.Remove, contentDescription = "Decrease passed count")
                        }
                        Text(
                            text = "$passedCount / $totalCount",
                            fontFamily = JetBrainsMonoFamily,
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.titleMedium
                        )
                        IconButton(onClick = { if (passedCount < totalCount) passedCount++ }) {
                            Icon(Icons.Filled.Add, contentDescription = "Increase passed count")
                        }
                    }
                }
            }
            OutlinedTextField(
                value = notes,
                onValueChange = { if (it.length <= 600) notes = it },
                label = { Text("Observations / Non-conformance notes") },
                maxLines = 3,
                modifier = Modifier.fillMaxWidth()
            )
            Button(
                onClick = { onSubmit(category, site, permitRef, passedCount, totalCount, derivedStatus, notes) },
                enabled = site.trim().length >= 2 && !isSubmitting,
                modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).testTag("submit_compliance_button")
            ) {
                Icon(Icons.Filled.FactCheck, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Save Compliance Audit")
            }
        }
    }
}
