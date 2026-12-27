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
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.ReportProblem
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.ReportStatus
import com.example.data.SafetyReport
import com.example.data.SafetyReportType
import com.example.data.SeverityLevel
import com.example.data.ZoneOption
import com.example.data.formatTimestamp
import com.example.ui.components.BadgeTone
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.ErrorBannerCard
import com.example.ui.components.FormSheetHeader
import com.example.ui.components.StatusBadge
import com.example.ui.theme.Obsidian950
import com.example.ui.theme.SafetyAmber
import com.example.ui.theme.StatusCautionAmber
import com.example.ui.theme.StatusDangerRed
import com.example.ui.theme.StatusSafeGreen
import com.example.util.PhotoProofPickerSection
import com.example.util.PhotoProofThumbnail
import com.example.util.PhotoProofViewerDialog
import com.example.viewmodel.UiState

private enum class SafetyViewScope { MINE, SHARED_ALERTS }

@Composable
fun SafetyScreen(
    currentUserId: String,
    isSupervisor: Boolean,
    isSubmitting: Boolean,
    state: UiState<List<SafetyReport>>,
    sharedAlertsState: UiState<List<SafetyReport>>,
    onAddReport: (SafetyReportType, SeverityLevel, String, String, String, String, String, String) -> Unit,
    onUpdateStatus: (String, ReportStatus, String) -> Unit,
    onDeleteReport: (String) -> Unit,
    onExportSafetyCsv: () -> Unit = {},
) {
    var scope by remember { mutableStateOf(SafetyViewScope.MINE) }
    var statusFilter by remember { mutableStateOf<ReportStatus?>(null) }
    var typeFilter by remember { mutableStateOf<SafetyReportType?>(null) }
    var showAddSheet by remember { mutableStateOf(false) }
    var viewerPhoto by remember { mutableStateOf<Pair<String, String>?>(null) }

    val activeState = if (!isSupervisor && scope == SafetyViewScope.SHARED_ALERTS) sharedAlertsState else state

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        when (activeState) {
            is UiState.Loading -> CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
            is UiState.Error -> ErrorBannerCard(
                message = activeState.message,
                modifier = Modifier.padding(16.dp).widthIn(max = 840.dp)
            )
            is UiState.Success -> {
                val reports = activeState.data
                val myDataCount = (state as? UiState.Success)?.data?.size ?: 0
                val sharedOpenCount = (sharedAlertsState as? UiState.Success)?.data?.size ?: 0
                val filtered = reports.filter { r ->
                    val statusOk = (!isSupervisor && scope == SafetyViewScope.SHARED_ALERTS) ||
                        statusFilter == null || r.status == statusFilter!!.code
                    val typeOk = typeFilter == null || r.reportType == typeFilter!!.code
                    statusOk && typeOk
                }
                val openCount = reports.count { it.status == ReportStatus.OPEN.code }
                val highCount = reports.count {
                    it.status != ReportStatus.CLOSED.code &&
                        (it.severity == SeverityLevel.HIGH.code || it.severity == SeverityLevel.CRITICAL.code)
                }
                val uaCount = reports.count { it.reportType == SafetyReportType.UNSAFE_ACT.code }
                val ucCount = reports.count { it.reportType == SafetyReportType.UNSAFE_CONDITION.code }
                val nmCount = reports.count { it.reportType == SafetyReportType.NEAR_MISS.code }
                val jccCount = reports.count { it.reportType == SafetyReportType.JCC.code }
                val mmCount = reports.count { it.reportType == SafetyReportType.MASS_MEETING.code }

                LazyColumn(
                    modifier = Modifier.fillMaxSize().widthIn(max = 840.dp),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 92.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        SafetyHeroStrip(
                            openCount = openCount,
                            highCount = highCount,
                            totalCount = reports.size,
                            label = if (!isSupervisor && scope == SafetyViewScope.SHARED_ALERTS) {
                                "TEAM OPEN ALERTS · SABHI KE LIYE"
                            } else {
                                "SAFETY DATA LOG · UA · UC · NM · JCC · MEETING"
                            }
                        )
                    }

                    // Dedicated Safety Logged Data breakdown strip
                    item {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = MaterialTheme.shapes.medium,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState())
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                SafetyCountPill("Unsafe Act", uaCount)
                                SafetyCountPill("Condition", ucCount)
                                SafetyCountPill("Near Miss", nmCount)
                                SafetyCountPill("JCC", jccCount)
                                SafetyCountPill("Mass Mtg", mmCount)
                            }
                        }
                    }

                    // Operator toggle between My Logs and Team Shared Open Alerts
                    if (!isSupervisor) {
                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                FilterChip(
                                    selected = scope == SafetyViewScope.MINE,
                                    onClick = { scope = SafetyViewScope.MINE },
                                    label = { Text("My Reports ($myDataCount)") },
                                    leadingIcon = { Icon(Icons.Filled.Shield, contentDescription = null, modifier = Modifier.size(16.dp)) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("safety_scope_mine")
                                )
                                FilterChip(
                                    selected = scope == SafetyViewScope.SHARED_ALERTS,
                                    onClick = { scope = SafetyViewScope.SHARED_ALERTS },
                                    label = { Text("Team Alerts ($sharedOpenCount)") },
                                    leadingIcon = { Icon(Icons.Filled.Campaign, contentDescription = null, modifier = Modifier.size(16.dp)) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("safety_scope_shared")
                                )
                            }
                        }
                    }

                    // Dedicated Safety Category Filter (Unsafe Act, Condition, Near Miss, JCC, Mass Meeting)
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FilterChip(
                                selected = typeFilter == null,
                                onClick = { typeFilter = null },
                                label = { Text("All Types") },
                                modifier = Modifier.heightIn(min = 48.dp)
                            )
                            SafetyReportType.entries.forEach { t ->
                                val c = reports.count { it.reportType == t.code }
                                FilterChip(
                                    selected = typeFilter == t,
                                    onClick = { typeFilter = if (typeFilter == t) null else t },
                                    label = { Text("${t.label} ($c)") },
                                    modifier = Modifier.heightIn(min = 48.dp).testTag("safety_type_${t.code.lowercase()}")
                                )
                            }
                        }
                    }

                    if (isSupervisor || scope == SafetyViewScope.MINE) {
                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    modifier = Modifier.weight(1f).horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    FilterChip(
                                        selected = statusFilter == null,
                                        onClick = { statusFilter = null },
                                        label = { Text("All (${reports.size})") },
                                        modifier = Modifier.heightIn(min = 48.dp)
                                    )
                                    ReportStatus.entries.forEach { st ->
                                        val count = reports.count { it.status == st.code }
                                        FilterChip(
                                            selected = statusFilter == st,
                                            onClick = { statusFilter = st },
                                            label = { Text("${st.label} ($count)") },
                                            modifier = Modifier.heightIn(min = 48.dp)
                                        )
                                    }
                                }
                                OutlinedButton(
                                    onClick = onExportSafetyCsv,
                                    modifier = Modifier.padding(start = 8.dp).heightIn(min = 48.dp).testTag("safety_export_csv_button")
                                ) {
                                    Text("CSV")
                                }
                            }
                        }
                    }

                    if (filtered.isEmpty()) {
                        item {
                            EmptyStateCard(
                                icon = if (!isSupervisor && scope == SafetyViewScope.SHARED_ALERTS) Icons.Filled.Campaign else Icons.Filled.Shield,
                                title = if (!isSupervisor && scope == SafetyViewScope.SHARED_ALERTS) {
                                    "No open team safety alerts"
                                } else {
                                    stringResource(R.string.empty_safety_title)
                                },
                                body = stringResource(R.string.empty_safety_body),
                                ctaLabel = "Log Safety Entry",
                                onCtaClick = { showAddSheet = true },
                                ctaTestTag = "empty_add_safety_button"
                            )
                        }
                    } else {
                        items(filtered, key = { it.id }) { report ->
                            val isMine = report.userId == currentUserId
                            SafetyReportCard(
                                report = report,
                                isSharedReadOnly = !isSupervisor && !isMine,
                                canDelete = (isMine && report.status == ReportStatus.OPEN.code) || isSupervisor,
                                isSupervisor = isSupervisor,
                                isSubmitting = isSubmitting,
                                onViewPhoto = { viewerPhoto = report.photoBase64 to report.photoCaption },
                                onStatusChange = { next -> onUpdateStatus(report.id, next, "") },
                                onDelete = { onDeleteReport(report.id) }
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
                .testTag("add_safety_fab")
        ) {
            Icon(Icons.Filled.Add, contentDescription = "Log safety report")
        }
    }

    if (showAddSheet) {
        AddSafetyReportSheet(
            isSubmitting = isSubmitting,
            onDismiss = { showAddSheet = false },
            onSubmit = { type, sev, loc, title, desc, action, photo, caption ->
                onAddReport(type, sev, loc, title, desc, action, photo, caption)
                showAddSheet = false
            }
        )
    }

    viewerPhoto?.let { (b64, caption) ->
        PhotoProofViewerDialog(
            photoBase64 = b64,
            caption = caption,
            onDismiss = { viewerPhoto = null }
        )
    }
}

@Composable
private fun SafetyHeroStrip(openCount: Int, highCount: Int, totalCount: Int, label: String) {
    Surface(
        shape = MaterialTheme.shapes.large,
        color = Obsidian950,
        modifier = Modifier.fillMaxWidth()
    ) {
        Box(modifier = Modifier.fillMaxWidth().aspectRatio(16f / 6.2f)) {
            val preview = if (LocalInspectionMode.current) painterResource(R.drawable.img_safety_gear) else null
            AsyncImage(
                model = R.drawable.img_safety_gear,
                contentDescription = "Industrial mining PPE safety gear",
                placeholder = preview,
                error = preview,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier.fillMaxSize().background(
                    Brush.horizontalGradient(
                        0.0f to Obsidian950.copy(alpha = 0.94f),
                        0.65f to Obsidian950.copy(alpha = 0.72f),
                        1.0f to Obsidian950.copy(alpha = 0.40f)
                    )
                )
            )
            Column(
                modifier = Modifier.fillMaxSize().padding(16.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Text(text = label, style = MaterialTheme.typography.labelMedium, color = SafetyAmber)
                Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                    HeroStat(value = "$openCount", label = "Open")
                    HeroStat(value = "$highCount", label = "High/Crit")
                    HeroStat(value = "$totalCount", label = "Total")
                }
            }
        }
    }
}

@Composable
private fun HeroStat(value: String, label: String) {
    Column {
        Text(text = value, style = MaterialTheme.typography.headlineMedium, color = Color.White, fontWeight = FontWeight.Bold)
        Text(text = label, style = MaterialTheme.typography.bodySmall, color = Color(0xFFCBD5E1))
    }
}

@Composable
private fun SafetyCountPill(label: String, count: Int) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = count.toString(),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun SafetyReportCard(
    report: SafetyReport,
    isSharedReadOnly: Boolean,
    canDelete: Boolean,
    isSupervisor: Boolean,
    isSubmitting: Boolean,
    onViewPhoto: () -> Unit,
    onStatusChange: (ReportStatus) -> Unit,
    onDelete: () -> Unit
) {
    val type = SafetyReportType.fromRaw(report.reportType)
    val severity = SeverityLevel.fromRaw(report.severity)
    val status = ReportStatus.fromRaw(report.status)

    val stripeColor = when (severity) {
        SeverityLevel.CRITICAL, SeverityLevel.HIGH -> StatusDangerRed
        SeverityLevel.MEDIUM -> StatusCautionAmber
        SeverityLevel.LOW -> StatusSafeGreen
    }
    val statusTone = when (status) {
        ReportStatus.OPEN -> BadgeTone.DANGER
        ReportStatus.IN_REVIEW -> BadgeTone.CAUTION
        ReportStatus.CLOSED -> BadgeTone.SAFE
    }

    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(modifier = Modifier.fillMaxWidth()) {
            Box(modifier = Modifier.width(5.dp).height(if (report.photoBase64.isNotBlank()) 200.dp else 140.dp).background(stripeColor))
            Column(
                modifier = Modifier.weight(1f).padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        StatusBadge(label = type.label, tone = BadgeTone.INFO)
                        StatusBadge(
                            label = severity.label,
                            tone = when (severity) {
                                SeverityLevel.CRITICAL, SeverityLevel.HIGH -> BadgeTone.DANGER
                                SeverityLevel.MEDIUM -> BadgeTone.CAUTION
                                SeverityLevel.LOW -> BadgeTone.SAFE
                            }
                        )
                    }
                    StatusBadge(
                        label = if (isSharedReadOnly) "Team Alert" else status.label,
                        tone = if (isSharedReadOnly) BadgeTone.CAUTION else statusTone
                    )
                }

                Text(text = report.title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                Text(
                    text = report.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )

                if (report.photoBase64.isNotBlank()) {
                    PhotoProofThumbnail(
                        photoBase64 = report.photoBase64,
                        caption = report.photoCaption,
                        onClick = onViewPhoto
                    )
                }

                if (report.immediateAction.isNotBlank()) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Action · Karwai: ${report.immediateAction}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Outlined.LocationOn, contentDescription = null, modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            text = "${report.location} · ${report.reporterName} · ${formatTimestamp(report.createdAt)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (canDelete) {
                        IconButton(
                            onClick = onDelete,
                            enabled = !isSubmitting,
                            modifier = Modifier.testTag("delete_safety_${report.id}")
                        ) {
                            Icon(Icons.Filled.Delete, contentDescription = "Delete report", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                        }
                    }
                }

                if (isSupervisor && status != ReportStatus.CLOSED) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (status == ReportStatus.OPEN) {
                            OutlinedButton(
                                onClick = { onStatusChange(ReportStatus.IN_REVIEW) },
                                enabled = !isSubmitting,
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Text("Reviewing")
                            }
                        }
                        Button(
                            onClick = { onStatusChange(ReportStatus.CLOSED) },
                            enabled = !isSubmitting,
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Close Report")
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddSafetyReportSheet(
    isSubmitting: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (SafetyReportType, SeverityLevel, String, String, String, String, String, String) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var reportType by remember { mutableStateOf(SafetyReportType.NEAR_MISS) }
    var severity by remember { mutableStateOf(SeverityLevel.MEDIUM) }
    var location by remember { mutableStateOf(ZoneOption.PLANT_10KM.label) }
    var title by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var immediateAction by remember { mutableStateOf("") }
    var photoBase64 by remember { mutableStateOf("") }
    var photoCaption by remember { mutableStateOf("") }

    val canSave = title.trim().length >= 3 && description.trim().length >= 5 && location.trim().length >= 2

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
                title = "Log Safety Observation / Near Miss",
                subtitle = "Open reports are shared instantly as alerts with the whole team"
            )
            HorizontalDivider()
            Text("Type · Prakar", style = MaterialTheme.typography.titleSmall)
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SafetyReportType.entries.forEach { t ->
                    FilterChip(
                        selected = reportType == t,
                        onClick = { reportType = t },
                        label = { Text(t.label) },
                        modifier = Modifier.heightIn(min = 48.dp)
                    )
                }
            }
            Text("Severity · Gambhirta", style = MaterialTheme.typography.titleSmall)
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SeverityLevel.entries.forEach { s ->
                    FilterChip(
                        selected = severity == s,
                        onClick = { severity = s },
                        label = { Text(s.label) },
                        modifier = Modifier.heightIn(min = 48.dp)
                    )
                }
            }
            Text("Site · Jagah", style = MaterialTheme.typography.titleSmall)
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ZoneOption.entries.forEach { z ->
                    FilterChip(
                        selected = location == z.label,
                        onClick = { location = z.label },
                        label = { Text(z.label) },
                        modifier = Modifier.heightIn(min = 48.dp)
                    )
                }
            }
            OutlinedTextField(
                value = title,
                onValueChange = { if (it.length <= 100) title = it },
                label = { Text("Headline · Mukhya baat (min 3 chars)*") },
                placeholder = { Text("e.g., Slippery oil spill near loading bay") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("safety_title_input")
            )
            OutlinedTextField(
                value = description,
                onValueChange = { if (it.length <= 1000) description = it },
                label = { Text("Observation · Kya dekha*") },
                minLines = 2,
                maxLines = 4,
                modifier = Modifier.fillMaxWidth().testTag("safety_desc_input")
            )
            OutlinedTextField(
                value = immediateAction,
                onValueChange = { if (it.length <= 500) immediateAction = it },
                label = { Text("Immediate Action Taken (Optional)") },
                placeholder = { Text("Barricaded area & alerted shift lead") },
                maxLines = 2,
                modifier = Modifier.fillMaxWidth()
            )
            PhotoProofPickerSection(
                photoBase64 = photoBase64,
                photoCaption = photoCaption,
                onPhotoChanged = { photoBase64 = it },
                onCaptionChanged = { photoCaption = it }
            )
            Button(
                onClick = { onSubmit(reportType, severity, location, title, description, immediateAction, photoBase64, photoCaption) },
                enabled = canSave && !isSubmitting,
                modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).testTag("submit_safety_button")
            ) {
                Icon(Icons.Filled.ReportProblem, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Submit Safety Report")
            }
        }
    }
}
