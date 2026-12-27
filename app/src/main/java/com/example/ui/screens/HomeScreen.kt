package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.FactCheck
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.Login
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.ReportProblem
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.ComplianceCheck
import com.example.data.ReportStatus
import com.example.data.SafetyReport
import com.example.data.ShiftLog
import com.example.data.ShiftOption
import com.example.data.SmeDispatch
import com.example.data.ToolAsset
import com.example.data.ToolTagStatus
import com.example.data.UserProfile
import com.example.data.ZoneOption
import com.example.data.formatTimestamp
import com.example.data.todayIsoDate
import com.example.ui.components.BadgeTone
import com.example.ui.components.FormSheetHeader
import com.example.ui.components.KpiMetricTile
import com.example.ui.components.SectionHeaderRow
import com.example.ui.components.ShiftSelectorRow
import com.example.ui.components.StatusBadge
import com.example.ui.components.ZoneSelectorRow
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.Obsidian950
import com.example.ui.theme.SafetyAmber
import com.example.ui.theme.StatusDangerRed
import com.example.ui.theme.StatusOpsBlue
import com.example.ui.theme.StatusSafeGreen
import com.example.viewmodel.UiState
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    currentUserId: String,
    memberName: String,
    isSupervisor: Boolean,
    isSubmitting: Boolean,
    profileState: UiState<UserProfile?>,
    rosterState: UiState<List<UserProfile>>,
    shiftLogsState: UiState<List<ShiftLog>>,
    safetyState: UiState<List<SafetyReport>>,
    complianceState: UiState<List<ComplianceCheck>>,
    toolsState: UiState<List<ToolAsset>>,
    dispatchState: UiState<List<SmeDispatch>>,
    sharedAlertsState: UiState<List<SafetyReport>>,
    onCheckIn: (ShiftOption, ZoneOption, Boolean, String) -> Unit,
    onCheckOut: (String) -> Unit,
    onNavigateTab: (Int) -> Unit,
    onOpenRoster: () -> Unit,
    onOpenMasterSheet: () -> Unit,
    blastCount: Int = 0,
    manpowerCount: Int = 0,
    workTaskCount: Int = 0,
    flaggedNoticeCount: Int = 0,
    latestNoticeTitle: String = "",
    pendingAccessCount: Int = 0,
    chatMessageCount: Int = 0,
    openComplaintCount: Int = 0,
    onOpenBlastGrn: () -> Unit = {},
    onOpenManpower: () -> Unit = {},
    onOpenWorkTasks: () -> Unit = {},
    onOpenTeamAccess: () -> Unit = {},
    onOpenTeamChat: () -> Unit = {},
) {
    var showCheckInSheet by remember { mutableStateOf(false) }

    val shiftLogs = (shiftLogsState as? UiState.Success)?.data.orEmpty()
    val safetyReports = (safetyState as? UiState.Success)?.data.orEmpty()
    val complianceChecks = (complianceState as? UiState.Success)?.data.orEmpty()
    val tools = (toolsState as? UiState.Success)?.data.orEmpty()
    val dispatches = (dispatchState as? UiState.Success)?.data.orEmpty()
    val roster = (rosterState as? UiState.Success)?.data.orEmpty()
    val profile = (profileState as? UiState.Success)?.data

    val today = todayIsoDate()
    val myActiveShift = shiftLogs.firstOrNull {
        it.userId == currentUserId && it.shiftDate == today && it.status == "CHECKED_IN"
    }
    val todayTeamCheckIns = shiftLogs.filter { it.shiftDate == today }

    val openSafetyCount = safetyReports.count { it.status != ReportStatus.CLOSED.code }
    val totalTonnes = dispatches.sumOf { it.quantityTonnes }
    val compliancePct = if (complianceChecks.isEmpty()) 0 else {
        val passed = complianceChecks.sumOf { it.passedCount }
        val total = complianceChecks.sumOf { it.totalCount }.coerceAtLeast(1L)
        ((passed * 100L) / total).toInt()
    }
    val toolsGreen = tools.count { it.tagStatus == ToolTagStatus.TAG_OK_GREEN.code }
    val toolsRed = tools.count { it.tagStatus == ToolTagStatus.LOCKED_OUT_RED.code }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 840.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Plant Hero Banner
            item {
                PlantHeroBanner(
                    memberName = profile?.displayName?.ifBlank { memberName } ?: memberName,
                    isSupervisor = isSupervisor,
                    activeZone = ZoneOption.fromRaw(profile?.assignedZone ?: ZoneOption.PLANT_10KM.code),
                    teamCount = if (isSupervisor) roster.size.coerceAtLeast(todayTeamCheckIns.map { it.userId }.distinct().size) else 1
                )
            }

            // Daily Shift Check-In Card
            item {
                DailyShiftCard(
                    activeShift = myActiveShift,
                    isSubmitting = isSubmitting,
                    onOpenCheckIn = { showCheckInSheet = true },
                    onCheckOut = { logId -> onCheckOut(logId) }
                )
            }

            // Flagged Work Notice & Task Assignment Banner
            item {
                val hasFlag = flaggedNoticeCount > 0
                Surface(
                    onClick = onOpenWorkTasks,
                    color = if (hasFlag) MaterialTheme.colorScheme.tertiaryContainer else MaterialTheme.colorScheme.surface,
                    shape = MaterialTheme.shapes.medium,
                    border = BorderStroke(
                        1.dp,
                        if (hasFlag) SafetyAmber.copy(alpha = 0.7f) else MaterialTheme.colorScheme.outlineVariant
                    ),
                    modifier = Modifier.fillMaxWidth().testTag("open_work_notices_card")
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .background(
                                        if (hasFlag) SafetyAmber.copy(alpha = 0.22f) else MaterialTheme.colorScheme.primaryContainer,
                                        CircleShape
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Campaign,
                                    contentDescription = null,
                                    tint = if (hasFlag) SafetyAmber else MaterialTheme.colorScheme.primary
                                )
                            }
                            Column {
                                Text(
                                    text = if (hasFlag) "$flaggedNoticeCount Active Work Notices" else "Work Notices & Tasks",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = if (hasFlag) MaterialTheme.colorScheme.onTertiaryContainer else MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = if (latestNoticeTitle.isNotBlank()) {
                                        latestNoticeTitle
                                    } else {
                                        "Assign daily or weekly tasks with instant alerts"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (hasFlag) MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.85f) else MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        StatusBadge(
                            label = if (hasFlag) "Notice" else "$workTaskCount",
                            tone = if (hasFlag) BadgeTone.CAUTION else BadgeTone.INFO
                        )
                    }
                }
            }

            // Team Chat & Complaints Card (Separate from daily working logs)
            item {
                val hasComplaints = openComplaintCount > 0
                Surface(
                    onClick = onOpenTeamChat,
                    color = if (hasComplaints) MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.7f) else MaterialTheme.colorScheme.surface,
                    shape = MaterialTheme.shapes.medium,
                    border = BorderStroke(
                        1.dp,
                        if (hasComplaints) StatusDangerRed.copy(alpha = 0.55f) else MaterialTheme.colorScheme.outlineVariant
                    ),
                    modifier = Modifier.fillMaxWidth().testTag("open_team_chat_card")
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .background(
                                        if (hasComplaints) StatusDangerRed.copy(alpha = 0.16f) else MaterialTheme.colorScheme.secondaryContainer,
                                        CircleShape
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Forum,
                                    contentDescription = null,
                                    tint = if (hasComplaints) StatusDangerRed else MaterialTheme.colorScheme.primary
                                )
                            }
                            Column {
                                Text(
                                    text = "Team Chat & Complaints",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = if (hasComplaints) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = if (hasComplaints) {
                                        "$openComplaintCount open complaint(s) · Tap to discuss or reply"
                                    } else {
                                        "Team discussion, quick updates & grievance box"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (hasComplaints) MaterialTheme.colorScheme.onErrorContainer.copy(alpha = 0.85f) else MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        StatusBadge(
                            label = if (hasComplaints) "$openComplaintCount Open" else if (chatMessageCount > 0) "$chatMessageCount" else "Chat",
                            tone = if (hasComplaints) BadgeTone.DANGER else BadgeTone.SAFE
                        )
                    }
                }
            }

            // Supervisor Live Team Roster Entry
            if (isSupervisor) {
                item {
                    val onDutyCount = todayTeamCheckIns.count { it.status == "CHECKED_IN" }
                    val pendingRoster = (roster.size - todayTeamCheckIns.map { it.userId }.distinct().size).coerceAtLeast(0)
                    Surface(
                        onClick = onOpenRoster,
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        shape = MaterialTheme.shapes.medium,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
                        modifier = Modifier.fillMaxWidth().testTag("open_roster_card")
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Box(
                                    modifier = Modifier.size(40.dp).background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Filled.Groups, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                }
                                Column {
                                    Text(
                                        text = "Team Roster & Attendance",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "$onDutyCount on duty · $pendingRoster pending · ${roster.size} total",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            StatusBadge(label = "View", tone = BadgeTone.INFO)
                        }
                    }
                }
                item {
                    val hasPending = pendingAccessCount > 0
                    Surface(
                        onClick = onOpenTeamAccess,
                        color = if (hasPending) MaterialTheme.colorScheme.tertiaryContainer else MaterialTheme.colorScheme.surface,
                        shape = MaterialTheme.shapes.medium,
                        border = BorderStroke(
                            1.dp,
                            if (hasPending) SafetyAmber.copy(alpha = 0.7f) else MaterialTheme.colorScheme.outlineVariant
                        ),
                        modifier = Modifier.fillMaxWidth().testTag("open_team_access_card")
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .background(
                                            if (hasPending) SafetyAmber.copy(alpha = 0.22f) else MaterialTheme.colorScheme.primaryContainer,
                                            CircleShape
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        Icons.Filled.Security,
                                        contentDescription = null,
                                        tint = if (hasPending) SafetyAmber else MaterialTheme.colorScheme.primary
                                    )
                                }
                                Column {
                                    Text(
                                        text = "Team Access Control",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = if (hasPending) {
                                            "$pendingAccessCount account(s) awaiting approval"
                                        } else {
                                            "Approve, pre-authorize, or block user accounts"
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            StatusBadge(
                                label = if (hasPending) "$pendingAccessCount Pending" else "Manage",
                                tone = if (hasPending) BadgeTone.CAUTION else BadgeTone.INFO
                            )
                        }
                    }
                }
            } else {
                val sharedAlertCount = (sharedAlertsState as? UiState.Success)?.data?.size ?: 0
                if (sharedAlertCount > 0) {
                    item {
                        Surface(
                            onClick = { onNavigateTab(1) },
                            color = MaterialTheme.colorScheme.errorContainer,
                            shape = MaterialTheme.shapes.medium,
                            border = BorderStroke(1.dp, StatusDangerRed.copy(alpha = 0.45f)),
                            modifier = Modifier.fillMaxWidth().testTag("shared_alert_banner")
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Filled.ReportProblem, contentDescription = null, tint = StatusDangerRed)
                                    Column {
                                        Text(
                                            text = "$sharedAlertCount Open Safety Alerts",
                                            style = MaterialTheme.typography.titleSmall,
                                            color = MaterialTheme.colorScheme.onErrorContainer
                                        )
                                        Text(
                                            text = "Tap to review active hazards in Safety",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onErrorContainer
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Unified Master Excel Database Entry
            item {
                val totalDbRows = shiftLogs.size + safetyReports.size + complianceChecks.size +
                    tools.size + dispatches.size + blastCount + manpowerCount + workTaskCount
                Surface(
                    onClick = onOpenMasterSheet,
                    color = MaterialTheme.colorScheme.surface,
                    shape = MaterialTheme.shapes.medium,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth().testTag("open_master_sheet_card")
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                modifier = Modifier.size(40.dp).background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Filled.TableChart, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            }
                            Column {
                                Text(
                                    text = "Master Sheet · Excel Database",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "$totalDbRows total records · 9-sheet Excel (.xlsx)",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        StatusBadge(label = "Excel", tone = BadgeTone.SAFE)
                    }
                }
            }

            // Blast/GRN & Manpower/PF-ESI Hub Row
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        onClick = onOpenBlastGrn,
                        color = MaterialTheme.colorScheme.surface,
                        shape = MaterialTheme.shapes.medium,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.weight(1f).heightIn(min = 76.dp).testTag("open_blast_grn_card")
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Filled.ReceiptLong, contentDescription = null, tint = SafetyAmber, modifier = Modifier.size(20.dp))
                                StatusBadge(label = "$blastCount", tone = BadgeTone.CAUTION)
                            }
                            Text("Blast & GRN", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                            Text("Sales · Invoice · Client GRN", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                    Surface(
                        onClick = onOpenManpower,
                        color = MaterialTheme.colorScheme.surface,
                        shape = MaterialTheme.shapes.medium,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.weight(1f).heightIn(min = 76.dp).testTag("open_manpower_card")
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Filled.Badge, contentDescription = null, tint = StatusSafeGreen, modifier = Modifier.size(20.dp))
                                StatusBadge(label = "$manpowerCount", tone = BadgeTone.SAFE)
                            }
                            Text("Manpower · PF/ESI", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                            Text("Salary · No-Dues · FnF", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }

            // 2x2 Operational KPIs
            item {
                SectionHeaderRow(title = "Operations Summary")
            }
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        KpiMetricTile(
                            title = "SME Dispatch",
                            value = String.format(Locale.US, "%.1f MT", totalTonnes),
                            subtitle = "${dispatches.size} trips logged",
                            icon = Icons.Filled.LocalShipping,
                            accentColor = StatusOpsBlue,
                            onClick = { onNavigateTab(4) },
                            tag = "kpi_dispatch",
                            modifier = Modifier.weight(1f)
                        )
                        KpiMetricTile(
                            title = "Open Safety",
                            value = openSafetyCount.toString(),
                            subtitle = "${safetyReports.size} total logs",
                            icon = Icons.Filled.ReportProblem,
                            accentColor = if (openSafetyCount > 0) StatusDangerRed else StatusSafeGreen,
                            onClick = { onNavigateTab(1) },
                            tag = "kpi_safety",
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        KpiMetricTile(
                            title = "Compliance",
                            value = if (complianceChecks.isEmpty()) "—" else "$compliancePct%",
                            subtitle = "${complianceChecks.size} audits",
                            icon = Icons.Filled.FactCheck,
                            accentColor = StatusSafeGreen,
                            onClick = { onNavigateTab(2) },
                            tag = "kpi_compliance",
                            modifier = Modifier.weight(1f)
                        )
                        KpiMetricTile(
                            title = "Tools Ready",
                            value = "${toolsGreen}/${tools.size}",
                            subtitle = if (toolsRed > 0) "$toolsRed locked out" else "All fit",
                            icon = Icons.Filled.Build,
                            accentColor = if (toolsRed > 0) StatusDangerRed else SafetyAmber,
                            onClick = { onNavigateTab(3) },
                            tag = "kpi_tools",
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // Quick Actions Row
            item {
                SectionHeaderRow(title = "Quick Actions")
            }
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    QuickActionTile("Near Miss", Icons.Filled.Shield, Modifier.weight(1f), "quick_safety") {
                        onNavigateTab(1)
                    }
                    QuickActionTile("Audit", Icons.Filled.FactCheck, Modifier.weight(1f), "quick_compliance") {
                        onNavigateTab(2)
                    }
                    QuickActionTile("Tag Tool", Icons.Filled.Build, Modifier.weight(1f), "quick_tools") {
                        onNavigateTab(3)
                    }
                    QuickActionTile("SME Trip", Icons.Filled.LocalShipping, Modifier.weight(1f), "quick_dispatch") {
                        onNavigateTab(4)
                    }
                }
            }

            // Today's Attendance / Shift Feed
            item {
                SectionHeaderRow(
                    title = if (isSupervisor) "Today's Team Logins (${todayTeamCheckIns.size})" else "My Recent Shifts",
                    trailing = {
                        StatusBadge(
                            label = today,
                            tone = BadgeTone.NEUTRAL,
                            icon = Icons.Outlined.Schedule
                        )
                    }
                )
            }

            val visibleShifts = if (isSupervisor) todayTeamCheckIns.take(12) else shiftLogs.take(5)
            if (visibleShifts.isEmpty()) {
                item {
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        shape = MaterialTheme.shapes.medium,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Groups,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "No shift logins yet today. Tap Check In above to confirm PPE & start tracking.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else {
                items(visibleShifts, key = { it.id.ifBlank { "${it.userId}_${it.shiftDate}_${it.createdAt?.seconds}" } }) { log ->
                    ShiftLogRowCard(log = log)
                }
            }

            item { Spacer(modifier = Modifier.height(12.dp)) }
        }
    }

    if (showCheckInSheet) {
        val defaultShift = ShiftOption.fromRaw(profile?.shiftPreference ?: ShiftOption.SHIFT_A.code)
        val defaultZone = ZoneOption.fromRaw(profile?.assignedZone ?: ZoneOption.PLANT_10KM.code)
        ShiftCheckInSheet(
            initialShift = defaultShift,
            initialZone = defaultZone,
            isSubmitting = isSubmitting,
            onDismiss = { showCheckInSheet = false },
            onSubmit = { shift, zone, ppe, notes ->
                onCheckIn(shift, zone, ppe, notes)
                showCheckInSheet = false
            }
        )
    }
}

@Composable
private fun PlantHeroBanner(
    memberName: String,
    isSupervisor: Boolean,
    activeZone: ZoneOption,
    teamCount: Int
) {
    Surface(
        shape = MaterialTheme.shapes.large,
        color = Obsidian950,
        modifier = Modifier.fillMaxWidth()
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 7.6f)
        ) {
            val previewPainter = if (LocalInspectionMode.current) {
                painterResource(R.drawable.img_sme_plant)
            } else null
            AsyncImage(
                model = R.drawable.img_sme_plant,
                contentDescription = "Black Diamond SME manufacturing plant",
                placeholder = previewPainter,
                error = previewPainter,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0.0f to Obsidian950.copy(alpha = 0.35f),
                            0.55f to Obsidian950.copy(alpha = 0.80f),
                            1.0f to Obsidian950.copy(alpha = 0.95f)
                        )
                    )
            )
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        color = Obsidian950.copy(alpha = 0.78f),
                        shape = RoundedCornerShape(999.dp),
                        border = BorderStroke(1.dp, SafetyAmber.copy(alpha = 0.6f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                Icons.Filled.VerifiedUser,
                                contentDescription = null,
                                tint = SafetyAmber,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = if (isSupervisor) "BDEPL ADMIN · $teamCount MEMBERS" else "BDEPL · SAFETY & OPS",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White
                            )
                        }
                    }
                    Surface(
                        color = Obsidian950.copy(alpha = 0.78f),
                        shape = RoundedCornerShape(999.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                Icons.Outlined.LocationOn,
                                contentDescription = null,
                                tint = SafetyAmber,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = "Multi-Site",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White
                            )
                        }
                    }
                }
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "Welcome, ${memberName.substringBefore(" ")}",
                        style = MaterialTheme.typography.headlineSmall,
                        color = Color.White,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "BDEPL Safety Portal · Zone: ${activeZone.label}",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFFD6E0EA),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun DailyShiftCard(
    activeShift: ShiftLog?,
    isSubmitting: Boolean,
    onOpenCheckIn: () -> Unit,
    onCheckOut: (String) -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(
            width = 1.dp,
            color = if (activeShift != null) StatusSafeGreen.copy(alpha = 0.5f)
            else MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
        ),
        tonalElevation = 1.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .background(
                            color = if (activeShift != null) StatusSafeGreen.copy(alpha = 0.14f)
                            else MaterialTheme.colorScheme.primaryContainer,
                            shape = CircleShape
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (activeShift != null) Icons.Filled.CheckCircle else Icons.Filled.Login,
                        contentDescription = null,
                        tint = if (activeShift != null) StatusSafeGreen else MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    if (activeShift != null) {
                        val shiftOpt = ShiftOption.fromRaw(activeShift.shift)
                        val zoneOpt = ZoneOption.fromRaw(activeShift.zone)
                        Text(
                            text = "On Duty · ${shiftOpt.label}",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "${zoneOpt.label} · PPE Confirmed",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    } else {
                        Text(
                            text = "Daily Shift Check-In",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Confirm PPE and site to begin your shift",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.width(8.dp))
            if (activeShift != null) {
                OutlinedButton(
                    onClick = { onCheckOut(activeShift.id) },
                    enabled = !isSubmitting,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("shift_check_out_button")
                ) {
                    Icon(
                        Icons.AutoMirrored.Filled.Logout,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Out")
                }
            } else {
                Button(
                    onClick = onOpenCheckIn,
                    enabled = !isSubmitting,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("shift_check_in_button")
                ) {
                    Text("Check In")
                }
            }
        }
    }
}

@Composable
private fun QuickActionTile(
    label: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    testTag: String,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        color = MaterialTheme.colorScheme.surface,
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
            .heightIn(min = 72.dp)
            .testTag(testTag)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .background(MaterialTheme.colorScheme.primaryContainer, RoundedCornerShape(8.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun ShiftLogRowCard(log: ShiftLog) {
    val shift = ShiftOption.fromRaw(log.shift)
    val zone = ZoneOption.fromRaw(log.zone)
    val isActive = log.status == "CHECKED_IN"
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = buildString {
                        append(log.memberName)
                        if (log.employeeCode.isNotBlank()) append(" · ${log.employeeCode}")
                    },
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${shift.label} · ${zone.label} · ${formatTimestamp(log.createdAt)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            StatusBadge(
                label = if (isActive) "Active" else "Out",
                tone = if (isActive) BadgeTone.SAFE else BadgeTone.NEUTRAL
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ShiftCheckInSheet(
    initialShift: ShiftOption,
    initialZone: ZoneOption,
    isSubmitting: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (ShiftOption, ZoneOption, Boolean, String) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var selectedShift by remember { mutableStateOf(initialShift) }
    var selectedZone by remember { mutableStateOf(initialZone) }
    var ppeConfirmed by remember { mutableStateOf(true) }
    var notes by remember { mutableStateOf("") }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            FormSheetHeader(
                title = "Daily Shift Check-In",
                subtitle = "Attendance & PPE verification synced to central cloud log"
            )
            HorizontalDivider()
            Text("Select Shift", style = MaterialTheme.typography.titleSmall)
            ShiftSelectorRow(selected = selectedShift, onSelect = { selectedShift = it })
            Text("Duty Zone", style = MaterialTheme.typography.titleSmall)
            ZoneSelectorRow(selected = selectedZone, onSelect = { selectedZone = it })
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                shape = MaterialTheme.shapes.medium,
                onClick = { ppeConfirmed = !ppeConfirmed }
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(
                        checked = ppeConfirmed,
                        onCheckedChange = { ppeConfirmed = it },
                        modifier = Modifier.testTag("shift_ppe_checkbox")
                    )
                    Text(
                        text = "Helmet, Safety Shoes, Goggles, Gloves & High-Vis Vest verified",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
            OutlinedTextField(
                value = notes,
                onValueChange = { if (it.length <= 300) notes = it },
                label = { Text("Handover note (optional)") },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("shift_notes_input"),
                maxLines = 2
            )
            Button(
                onClick = { onSubmit(selectedShift, selectedZone, ppeConfirmed, notes) },
                enabled = ppeConfirmed && !isSubmitting,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 52.dp)
                    .testTag("submit_shift_check_in")
            ) {
                Text("Confirm Shift Login")
            }
        }
    }
}
