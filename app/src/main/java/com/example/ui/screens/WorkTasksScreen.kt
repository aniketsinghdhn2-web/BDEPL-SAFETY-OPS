package com.example.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Assignment
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.NotificationsNone
import androidx.compose.material.icons.filled.PlayArrow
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.TaskFrequency
import com.example.data.TaskPriority
import com.example.data.TaskStatus
import com.example.data.UserProfile
import com.example.data.WorkTask
import com.example.data.todayIsoDate
import com.example.ui.components.BadgeTone
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.FormSheetHeader
import com.example.ui.components.StatusBadge
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.util.WorkNotificationHelper
import com.example.viewmodel.UiState

private enum class TaskFilter(val label: String) {
    ALL("All"),
    NOTICES("Flagged Notice"),
    DAILY("Daily"),
    WEEKLY("Weekly"),
    OPEN("Pending"),
    DONE("Done"),
}

@Composable
fun WorkTasksScreen(
    currentUserId: String,
    isSupervisor: Boolean,
    isSubmitting: Boolean,
    tasksState: UiState<List<WorkTask>>,
    roster: List<UserProfile>,
    onBack: () -> Unit,
    onAddTask: (
        assigneeName: String,
        assigneeEmail: String,
        title: String,
        instructions: String,
        frequency: TaskFrequency,
        priority: TaskPriority,
        dueDate: String,
        noticeFlag: Boolean,
        onCreated: () -> Unit
    ) -> Unit,
    onUpdateStatus: (String, TaskStatus) -> Unit,
    onDeleteTask: (String) -> Unit,
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    var hasNotifPermission by remember { mutableStateOf(WorkNotificationHelper.hasNotificationPermission(context)) }
    val notifPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasNotifPermission = granted
        if (granted) {
            WorkNotificationHelper.ensureChannel(context)
        }
    }

    var filter by rememberSaveable { mutableStateOf(TaskFilter.ALL) }
    var showAssignSheet by remember { mutableStateOf(false) }

    val tasks = (tasksState as? UiState.Success)?.data.orEmpty()
    val filtered = remember(tasks, filter) {
        when (filter) {
            TaskFilter.ALL -> tasks
            TaskFilter.NOTICES -> tasks.filter { it.noticeFlag && it.status != TaskStatus.DONE.code }
            TaskFilter.DAILY -> tasks.filter { it.frequency == TaskFrequency.DAILY.code }
            TaskFilter.WEEKLY -> tasks.filter { it.frequency == TaskFrequency.WEEKLY.code }
            TaskFilter.OPEN -> tasks.filter { it.status != TaskStatus.DONE.code }
            TaskFilter.DONE -> tasks.filter { it.status == TaskStatus.DONE.code }
        }
    }

    val pendingCount = tasks.count { it.status != TaskStatus.DONE.code }
    val flaggedCount = tasks.count { it.noticeFlag && it.status != TaskStatus.DONE.code }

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
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        IconButton(onClick = onBack, modifier = Modifier.testTag("work_back_button")) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                        }
                        Column {
                            Text(
                                text = "Work Notices & Tasks",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "$pendingCount pending · $flaggedCount flagged notices",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            if (!hasNotifPermission && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                item {
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Filled.NotificationsNone, contentDescription = null, tint = MaterialTheme.colorScheme.onSecondaryContainer)
                                Text(
                                    text = "Enable phone notifications for work alerts",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                            }
                            OutlinedButton(
                                onClick = { notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) },
                                modifier = Modifier.heightIn(min = 48.dp).testTag("enable_notif_button")
                            ) {
                                Text("Allow")
                            }
                        }
                    }
                }
            }

            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(TaskFilter.entries) { f ->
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
                        icon = Icons.Filled.Assignment,
                        title = "No work notices assigned yet",
                        body = "Assign daily or weekly tasks to any colleague or officer and flag them with instant app notifications.",
                        ctaLabel = "Assign Work",
                        onCtaClick = { showAssignSheet = true },
                        ctaTestTag = "work_empty_assign_button"
                    )
                }
            } else {
                items(filtered, key = { it.id.ifBlank { "${it.title}_${it.dueDate}_${it.hashCode()}" } }) { task ->
                    val canDelete = isSupervisor || task.userId == currentUserId
                    WorkTaskCard(
                        task = task,
                        canDelete = canDelete,
                        onStart = { onUpdateStatus(task.id, TaskStatus.IN_PROGRESS) },
                        onComplete = { onUpdateStatus(task.id, TaskStatus.DONE) },
                        onNotifyNow = {
                            if (!hasNotifPermission && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            } else {
                                WorkNotificationHelper.postWorkNotice(
                                    context = context,
                                    notificationId = task.id.hashCode(),
                                    title = "${if (task.noticeFlag) "FLAGGED NOTICE" else "Assigned Work"} · ${task.assigneeName}",
                                    body = "${task.title} (${TaskFrequency.fromRaw(task.frequency).label}, due ${task.dueDate})",
                                    isUrgent = task.priority == TaskPriority.URGENT.code
                                )
                            }
                        },
                        onDelete = { onDeleteTask(task.id) }
                    )
                }
            }

            item { Spacer(modifier = Modifier.height(12.dp)) }
        }

        ExtendedFloatingActionButton(
            onClick = { showAssignSheet = true },
            icon = { Icon(Icons.Filled.Add, contentDescription = null) },
            text = { Text("Assign Work") },
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(16.dp)
                .testTag("fab_assign_work")
        )
    }

    if (showAssignSheet) {
        AssignWorkSheet(
            roster = roster,
            isSubmitting = isSubmitting,
            onDismiss = { showAssignSheet = false },
            onSubmit = { assigneeName, assigneeEmail, title, instructions, freq, prio, due, noticeFlag ->
                onAddTask(assigneeName, assigneeEmail, title, instructions, freq, prio, due, noticeFlag) {
                    if (noticeFlag) {
                        WorkNotificationHelper.postWorkNotice(
                            context = context,
                            notificationId = (title + due).hashCode(),
                            title = "Notice Assigned · $assigneeName",
                            body = "$title (${freq.label}, due $due)",
                            isUrgent = prio == TaskPriority.URGENT
                        )
                    }
                }
                showAssignSheet = false
            }
        )
    }
}

@Composable
private fun WorkTaskCard(
    task: WorkTask,
    canDelete: Boolean,
    onStart: () -> Unit,
    onComplete: () -> Unit,
    onNotifyNow: () -> Unit,
    onDelete: () -> Unit,
) {
    val freq = TaskFrequency.fromRaw(task.frequency)
    val prio = TaskPriority.fromRaw(task.priority)
    val status = TaskStatus.fromRaw(task.status)

    Surface(
        color = if (task.noticeFlag && status != TaskStatus.DONE) {
            MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f)
        } else {
            MaterialTheme.colorScheme.surface
        },
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(
            width = 1.dp,
            color = if (task.noticeFlag && status != TaskStatus.DONE) MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
            else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (task.noticeFlag) {
                        StatusBadge(label = "Notice", tone = BadgeTone.DANGER, icon = Icons.Filled.Campaign)
                    }
                    StatusBadge(label = freq.label, tone = BadgeTone.INFO)
                    StatusBadge(
                        label = prio.label,
                        tone = when (prio) {
                            TaskPriority.URGENT -> BadgeTone.DANGER
                            TaskPriority.HIGH -> BadgeTone.CAUTION
                            TaskPriority.NORMAL -> BadgeTone.NEUTRAL
                        }
                    )
                }
                StatusBadge(
                    label = status.label,
                    tone = when (status) {
                        TaskStatus.OPEN -> BadgeTone.CAUTION
                        TaskStatus.IN_PROGRESS -> BadgeTone.INFO
                        TaskStatus.DONE -> BadgeTone.SAFE
                    }
                )
            }

            Text(
                text = task.title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "Assigned to: ${task.assigneeName}${if (task.assigneeEmail.isNotBlank()) " (${task.assigneeEmail})" else ""} · Due ${task.dueDate}",
                style = MaterialTheme.typography.bodySmall,
                fontFamily = JetBrainsMonoFamily,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (task.instructions.isNotBlank()) {
                Text(task.instructions, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface)
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (status == TaskStatus.OPEN) {
                        OutlinedButton(
                            onClick = onStart,
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Start")
                        }
                    }
                    if (status != TaskStatus.DONE) {
                        Button(
                            onClick = onComplete,
                            modifier = Modifier.heightIn(min = 48.dp).testTag("work_done_${task.id}")
                        ) {
                            Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Done")
                        }
                    }
                }
                Row {
                    IconButton(onClick = onNotifyNow, modifier = Modifier.testTag("work_alert_${task.id}")) {
                        Icon(Icons.Filled.NotificationsActive, contentDescription = "Send notification alert", tint = MaterialTheme.colorScheme.primary)
                    }
                    if (canDelete) {
                        IconButton(onClick = onDelete, modifier = Modifier.testTag("work_delete_${task.id}")) {
                            Icon(Icons.Filled.DeleteOutline, contentDescription = "Delete work task", tint = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AssignWorkSheet(
    roster: List<UserProfile>,
    isSubmitting: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (String, String, String, String, TaskFrequency, TaskPriority, String, Boolean) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var assigneeName by remember { mutableStateOf("") }
    var assigneeEmail by remember { mutableStateOf("") }
    var title by remember { mutableStateOf("") }
    var instructions by remember { mutableStateOf("") }
    var freq by remember { mutableStateOf(TaskFrequency.DAILY) }
    var prio by remember { mutableStateOf(TaskPriority.HIGH) }
    var dueDate by remember { mutableStateOf(todayIsoDate()) }
    var noticeFlag by remember { mutableStateOf(true) }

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
                title = "Assign Work · Notice Flag",
                subtitle = "Assign daily or weekly task to any colleague or officer"
            )
            HorizontalDivider()

            if (roster.isNotEmpty()) {
                Text("Select Team Member (optional)", style = MaterialTheme.typography.labelLarge)
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    roster.forEach { member ->
                        FilterChip(
                            selected = assigneeEmail == member.email && member.email.isNotBlank(),
                            onClick = {
                                assigneeName = member.displayName
                                assigneeEmail = member.email
                            },
                            label = { Text(member.displayName.substringBefore(" ")) },
                            modifier = Modifier.heightIn(min = 48.dp)
                        )
                    }
                }
            }

            OutlinedTextField(
                value = assigneeName, onValueChange = { assigneeName = it },
                label = { Text("Officer / Colleague Name*") }, singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("work_assignee_input")
            )
            OutlinedTextField(
                value = assigneeEmail, onValueChange = { assigneeEmail = it },
                label = { Text("Officer Email (optional)") }, singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = title, onValueChange = { title = it },
                label = { Text("Work / Task Headline*") },
                placeholder = { Text("e.g., Check all BMU earthing kits") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("work_title_input")
            )
            OutlinedTextField(
                value = instructions, onValueChange = { instructions = it },
                label = { Text("Details / Instructions") }, maxLines = 3,
                modifier = Modifier.fillMaxWidth()
            )
            Text("Schedule · Frequency", style = MaterialTheme.typography.titleSmall)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(TaskFrequency.entries) { opt ->
                    FilterChip(selected = freq == opt, onClick = { freq = opt }, label = { Text(opt.label) }, modifier = Modifier.heightIn(min = 48.dp))
                }
            }
            Text("Priority · Mahatva", style = MaterialTheme.typography.titleSmall)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(TaskPriority.entries) { opt ->
                    FilterChip(selected = prio == opt, onClick = { prio = opt }, label = { Text(opt.label) }, modifier = Modifier.heightIn(min = 48.dp))
                }
            }
            OutlinedTextField(
                value = dueDate, onValueChange = { dueDate = it },
                label = { Text("Due Date (YYYY-MM-DD)*") }, singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = noticeFlag, onCheckedChange = { noticeFlag = it })
                Text("Flag in App Notice Board & send alert", style = MaterialTheme.typography.bodySmall)
            }
            Button(
                onClick = {
                    onSubmit(
                        assigneeName.trim(), assigneeEmail.trim(), title.trim(),
                        instructions.trim(), freq, prio, dueDate.trim(), noticeFlag
                    )
                },
                enabled = assigneeName.trim().length >= 2 && title.trim().length >= 3 && !isSubmitting,
                modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).testTag("work_submit_button")
            ) {
                Icon(Icons.Filled.Campaign, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Assign & Flag Notice")
            }
        }
    }
}
