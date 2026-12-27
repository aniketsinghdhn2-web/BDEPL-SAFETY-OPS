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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.JobRole
import com.example.data.ShiftLog
import com.example.data.ShiftOption
import com.example.data.UserProfile
import com.example.data.ZoneOption
import com.example.data.formatTimestamp
import com.example.data.todayIsoDate
import com.example.ui.components.BadgeTone
import com.example.ui.components.ErrorBannerCard
import com.example.ui.components.StatusBadge
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.StatusCautionAmber
import com.example.ui.theme.StatusSafeGreen
import com.example.viewmodel.UiState

private enum class RosterFilter(val label: String) {
    ALL("All"),
    ON_DUTY("On Duty"),
    CHECKED_OUT("Out"),
    PENDING("Pending · Baaki")
}

private data class RosterRowItem(
    val profile: UserProfile,
    val todayLog: ShiftLog?,
    val statusKey: RosterFilter
)

@Composable
fun RosterScreen(
    rosterState: UiState<List<UserProfile>>,
    shiftLogsState: UiState<List<ShiftLog>>,
    onBack: () -> Unit,
    onExportAttendanceCsv: () -> Unit,
) {
    var searchQuery by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf(RosterFilter.ALL) }
    val today = todayIsoDate()

    val shiftLogs = (shiftLogsState as? UiState.Success)?.data.orEmpty()
    val todayByUid = remember(shiftLogs, today) {
        shiftLogs.filter { it.shiftDate == today }
            .groupBy { it.userId }
            .mapValues { (_, list) ->
                list.maxByOrNull { it.createdAt?.toDate()?.time ?: 0L }
            }
    }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        when (rosterState) {
            is UiState.Loading -> CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
            is UiState.Error -> ErrorBannerCard(
                message = rosterState.message,
                modifier = Modifier.padding(16.dp).widthIn(max = 840.dp)
            )
            is UiState.Success -> {
                val rows = remember(rosterState.data, todayByUid) {
                    rosterState.data.map { member ->
                        val log = todayByUid[member.userId]
                        val status = when (log?.status) {
                            "CHECKED_IN" -> RosterFilter.ON_DUTY
                            "CHECKED_OUT" -> RosterFilter.CHECKED_OUT
                            else -> RosterFilter.PENDING
                        }
                        RosterRowItem(member, log, status)
                    }.sortedWith(
                        compareBy<RosterRowItem> {
                            when (it.statusKey) {
                                RosterFilter.ON_DUTY -> 0
                                RosterFilter.PENDING -> 1
                                RosterFilter.CHECKED_OUT -> 2
                                RosterFilter.ALL -> 3
                            }
                        }.thenBy { it.profile.displayName.lowercase() }
                    )
                }

                val presentCount = rows.count { it.statusKey == RosterFilter.ON_DUTY }
                val outCount = rows.count { it.statusKey == RosterFilter.CHECKED_OUT }
                val pendingCount = rows.count { it.statusKey == RosterFilter.PENDING }

                val filtered = remember(rows, filter, searchQuery) {
                    val q = searchQuery.trim().lowercase()
                    rows.filter { item ->
                        (filter == RosterFilter.ALL || item.statusKey == filter) &&
                            (q.isEmpty() ||
                                item.profile.displayName.lowercase().contains(q) ||
                                item.profile.employeeCode.lowercase().contains(q) ||
                                ZoneOption.fromRaw(item.profile.assignedZone).label.lowercase().contains(q))
                    }
                }

                LazyColumn(
                    modifier = Modifier.fillMaxSize().widthIn(max = 840.dp),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(
                                    onClick = onBack,
                                    modifier = Modifier.testTag("roster_back_button")
                                ) {
                                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back to Home")
                                }
                                Column {
                                    Text(
                                        text = "Live Team Roster & Attendance",
                                        style = MaterialTheme.typography.titleLarge,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "$today · ${rows.size} registered members",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Button(
                                onClick = onExportAttendanceCsv,
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("roster_export_csv_button")
                            ) {
                                Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("CSV")
                            }
                        }
                    }

                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            RosterStatBox("On Duty", presentCount, StatusSafeGreen, Modifier.weight(1f))
                            RosterStatBox("Checked Out", outCount, MaterialTheme.colorScheme.primary, Modifier.weight(1f))
                            RosterStatBox("Pending", pendingCount, StatusCautionAmber, Modifier.weight(1f))
                        }
                    }

                    item {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                            placeholder = { Text("Search name, ID, or mine zone...") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("roster_search_input")
                        )
                    }

                    item {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            RosterFilter.entries.forEach { f ->
                                val count = when (f) {
                                    RosterFilter.ALL -> rows.size
                                    RosterFilter.ON_DUTY -> presentCount
                                    RosterFilter.CHECKED_OUT -> outCount
                                    RosterFilter.PENDING -> pendingCount
                                }
                                FilterChip(
                                    selected = filter == f,
                                    onClick = { filter = f },
                                    label = { Text("${f.label} ($count)") },
                                    modifier = Modifier.heightIn(min = 48.dp)
                                )
                            }
                        }
                    }

                    if (filtered.isEmpty()) {
                        item {
                            Surface(
                                color = MaterialTheme.colorScheme.surface,
                                shape = MaterialTheme.shapes.medium,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(20.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Icon(Icons.Filled.Groups, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                    Text(
                                        text = "No team members match this filter. Ask members to sign in once so they appear in the live roster.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    } else {
                        items(filtered, key = { it.profile.userId }) { row ->
                            RosterMemberCard(row)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RosterStatBox(
    label: String,
    count: Int,
    accent: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.45f)),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "$count",
                fontFamily = JetBrainsMonoFamily,
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.headlineSmall,
                color = accent
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun RosterMemberCard(item: RosterRowItem) {
    val member = item.profile
    val log = item.todayLog
    val initials = member.displayName
        .split(" ")
        .filter { it.isNotBlank() }
        .take(2)
        .joinToString("") { it.first().uppercaseChar().toString() }
        .ifBlank { "BD" }

    val (statusLabel, tone) = when (item.statusKey) {
        RosterFilter.ON_DUTY -> "On Duty" to BadgeTone.SAFE
        RosterFilter.CHECKED_OUT -> "Checked Out" to BadgeTone.NEUTRAL
        RosterFilter.PENDING -> "Pending" to BadgeTone.CAUTION
        RosterFilter.ALL -> "Pending" to BadgeTone.CAUTION
    }
    val zone = ZoneOption.fromRaw(log?.zone ?: member.assignedZone)
    val shift = ShiftOption.fromRaw(log?.shift ?: member.shiftPreference)

    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = initials,
                    fontFamily = JetBrainsMonoFamily,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = member.displayName,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (member.spNumber.isNotBlank() || member.employeeCode.isNotBlank()) {
                        Text(
                            text = member.spNumber.ifBlank { member.employeeCode },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
                Text(
                    text = JobRole.fromRaw(member.jobRole).label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.secondary
                )
                Text(
                    text = "${shift.label} · ${zone.label}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = if (log != null) {
                        "Logged ${formatTimestamp(log.createdAt)}${if (log.ppeConfirmed) " · PPE OK" else ""}"
                    } else {
                        "Aaj abhi check-in nahi hua"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = if (log != null) MaterialTheme.colorScheme.onSurfaceVariant else StatusCautionAmber
                )
            }
            StatusBadge(label = statusLabel, tone = tone)
        }
    }
}
